package com.gc.back.push.service;

import io.jsonwebtoken.Jwts;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;

/**
 * Cifrado de los mensajes Web Push (RFC 8291, "aes128gcm") y firma VAPID (RFC 8292), solo con
 * la criptografía del JDK y jjwt. Las claves van en Base64 URL: la pública es el punto P-256 sin
 * comprimir (65 bytes) y la privada el número d (32 bytes).
 */
public final class CifradoPush {

    private static final ECParameterSpec P256;
    private static final SecureRandom AZAR = new SecureRandom();
    private static final int TAMANO_REGISTRO = 4096;

    static {
        try {
            AlgorithmParameters parametros = AlgorithmParameters.getInstance("EC");
            parametros.init(new ECGenParameterSpec("secp256r1"));
            P256 = parametros.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("La JVM no tiene la curva P-256", ex);
        }
    }

    private CifradoPush() {
    }

    public static byte[] base64(String texto) {
        return Base64.getUrlDecoder().decode(texto.trim().replace('+', '-').replace('/', '_').replace("=", ""));
    }

    public static String base64(byte[] datos) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(datos);
    }

    public static ECPublicKey publica(byte[] punto) throws GeneralSecurityException {
        if (punto.length != 65 || punto[0] != 4) {
            throw new GeneralSecurityException("La clave pública debe ser un punto P-256 sin comprimir");
        }
        ECPoint p = new ECPoint(new BigInteger(1, Arrays.copyOfRange(punto, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(punto, 33, 65)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(p, P256));
    }

    public static ECPrivateKey privada(byte[] d) throws GeneralSecurityException {
        return (ECPrivateKey) KeyFactory.getInstance("EC")
                .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, d), P256));
    }

    /** Punto sin comprimir: 0x04 || X || Y. */
    public static byte[] punto(ECPublicKey clave) {
        byte[] salida = new byte[65];
        salida[0] = 4;
        copiarFijo(clave.getW().getAffineX(), salida, 1);
        copiarFijo(clave.getW().getAffineY(), salida, 33);
        return salida;
    }

    public static KeyPair parNuevo() throws GeneralSecurityException {
        KeyPairGenerator generador = KeyPairGenerator.getInstance("EC");
        generador.initialize(P256, AZAR);
        return generador.generateKeyPair();
    }

    /** Cifra el mensaje para una suscripción con un par efímero y una sal nuevos. */
    public static byte[] cifrar(byte[] mensaje, byte[] p256dh, byte[] auth) throws GeneralSecurityException {
        byte[] sal = new byte[16];
        AZAR.nextBytes(sal);
        return cifrar(mensaje, p256dh, auth, parNuevo(), sal);
    }

    /** RFC 8291 sección 3.4 y RFC 8188: cabecera (sal, tamaño de registro, clave) y un registro. */
    static byte[] cifrar(byte[] mensaje, byte[] p256dh, byte[] auth, KeyPair efimero, byte[] sal)
            throws GeneralSecurityException {
        byte[] servidor = punto((ECPublicKey) efimero.getPublic());
        KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
        acuerdo.init(efimero.getPrivate());
        acuerdo.doPhase(publica(p256dh), true);
        byte[] secreto = acuerdo.generateSecret();

        byte[] info = concatenar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), p256dh, servidor);
        byte[] ikm = expandir(hmac(auth, secreto), info, 32);
        byte[] prk = hmac(sal, ikm);
        byte[] cek = expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] cifrado = aes.doFinal(concatenar(mensaje, new byte[]{2}));

        return ByteBuffer.allocate(16 + 4 + 1 + servidor.length + cifrado.length)
                .put(sal).putInt(TAMANO_REGISTRO).put((byte) servidor.length).put(servidor).put(cifrado)
                .array();
    }

    /**
     * Cabecera Authorization de VAPID: JWT ES256 con la audiencia (origen del servicio push),
     * vencimiento de 12 h y el contacto ("mailto:...").
     */
    public static String autorizacion(String endpoint, String asunto, ECPrivateKey privada, String publica, Instant ahora) {
        java.net.URI uri = java.net.URI.create(endpoint);
        String audiencia = uri.getScheme() + "://" + uri.getAuthority();
        String jwt = Jwts.builder()
                .header().add("typ", "JWT").and()
                .audience().single(audiencia)
                .expiration(Date.from(ahora.plus(Duration.ofHours(12))))
                .subject(asunto)
                .signWith(privada, Jwts.SIG.ES256)
                .compact();
        return "vapid t=" + jwt + ", k=" + publica;
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }

    /** HKDF-Expand de un solo bloque (bastan 32 bytes o menos). */
    private static byte[] expandir(byte[] prk, byte[] info, int largo) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, concatenar(info, new byte[]{1})), largo);
    }

    private static byte[] concatenar(byte[]... partes) {
        int total = 0;
        for (byte[] p : partes) {
            total += p.length;
        }
        ByteBuffer buffer = ByteBuffer.allocate(total);
        for (byte[] p : partes) {
            buffer.put(p);
        }
        return buffer.array();
    }

    private static void copiarFijo(BigInteger numero, byte[] destino, int desde) {
        byte[] bytes = numero.toByteArray();
        int largo = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - largo, destino, desde + 32 - largo, largo);
    }
}
