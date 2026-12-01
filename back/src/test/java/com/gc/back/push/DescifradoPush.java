package com.gc.back.push;

import com.gc.back.push.service.CifradoPush;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

/** Lo que hace el navegador al recibir un push (RFC 8291), para comprobar el cifrado en pruebas. */
final class DescifradoPush {

    private DescifradoPush() {
    }

    static byte[] descifrar(byte[] cuerpo, KeyPair navegador, byte[] auth) throws Exception {
        ByteBuffer b = ByteBuffer.wrap(cuerpo);
        byte[] sal = new byte[16];
        b.get(sal);
        b.getInt();
        byte[] servidor = new byte[b.get()];
        b.get(servidor);
        byte[] cifrado = new byte[b.remaining()];
        b.get(cifrado);

        KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
        acuerdo.init(navegador.getPrivate());
        acuerdo.doPhase(CifradoPush.publica(servidor), true);
        byte[] propia = CifradoPush.punto((ECPublicKey) navegador.getPublic());
        byte[] info = unir("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), propia, servidor);
        byte[] ikm = expandir(hmac(auth, acuerdo.generateSecret()), info, 32);
        byte[] prk = hmac(sal, ikm);
        byte[] cek = expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] plano = aes.doFinal(cifrado);
        if (plano[plano.length - 1] != 2) {
            throw new IllegalStateException("Falta el delimitador del último registro");
        }
        return Arrays.copyOf(plano, plano.length - 1);
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }

    private static byte[] expandir(byte[] prk, byte[] info, int largo) throws Exception {
        return Arrays.copyOf(hmac(prk, unir(info, new byte[]{1})), largo);
    }

    private static byte[] unir(byte[]... partes) {
        ByteBuffer b = ByteBuffer.allocate(Arrays.stream(partes).mapToInt(p -> p.length).sum());
        for (byte[] p : partes) {
            b.put(p);
        }
        return b.array();
    }
}
