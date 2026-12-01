package com.gc.back.push;

import com.gc.back.push.service.CifradoPush;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;

import static com.gc.back.push.service.CifradoPush.base64;
import static org.assertj.core.api.Assertions.assertThat;

class CifradoPushTest {

    /** Vector de prueba del RFC 8291, apéndice A. */
    @Test
    void cifraIgualQueElEjemploDelRfc8291() throws Exception {
        byte[] asPublica = base64("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
        KeyPair efimero = new KeyPair(CifradoPush.publica(asPublica),
                CifradoPush.privada(base64("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        Method cifrar = CifradoPush.class.getDeclaredMethod("cifrar", byte[].class, byte[].class, byte[].class, KeyPair.class, byte[].class);
        cifrar.setAccessible(true);

        byte[] cuerpo = (byte[]) cifrar.invoke(null,
                "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8),
                base64("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4"),
                base64("BTBZMqHH6r4Tts7J_aSIgg"),
                efimero,
                base64("DGv6ra1nlYgDCS1FRnbzlw"));

        assertThat(base64(cuerpo)).isEqualTo("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void elNavegadorPuedeDescifrarLoQueSeManda() throws Exception {
        KeyPair navegador = CifradoPush.parNuevo();
        byte[] auth = base64("BTBZMqHH6r4Tts7J_aSIgg");
        byte[] cuerpo = CifradoPush.cifrar("{\"titulo\":\"Tu pedido va en camino\"}".getBytes(StandardCharsets.UTF_8),
                CifradoPush.punto((ECPublicKey) navegador.getPublic()), auth);

        assertThat(new String(DescifradoPush.descifrar(cuerpo, navegador, auth), StandardCharsets.UTF_8))
                .isEqualTo("{\"titulo\":\"Tu pedido va en camino\"}");
    }

    @Test
    void laCabeceraVapidSeVerificaConLaClavePublica() throws Exception {
        KeyPair vapid = CifradoPush.parNuevo();
        String publica = base64(CifradoPush.punto((ECPublicKey) vapid.getPublic()));
        String cabecera = CifradoPush.autorizacion("https://fcm.googleapis.com/fcm/send/abc123", "mailto:pruebas@prueba.com",
                (java.security.interfaces.ECPrivateKey) vapid.getPrivate(), publica, Instant.now());

        assertThat(cabecera).startsWith("vapid t=").endsWith(", k=" + publica);
        String jwt = cabecera.substring("vapid t=".length(), cabecera.indexOf(','));
        Claims claims = Jwts.parser().verifyWith(CifradoPush.publica(base64(publica))).build()
                .parseSignedClaims(jwt).getPayload();
        assertThat(claims.getAudience()).containsExactly("https://fcm.googleapis.com");
        // Los servicios push esperan "aud" como texto, no como lista.
        String cargaUtil = new String(base64(jwt.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(cargaUtil).contains("\"aud\":\"https://fcm.googleapis.com\"");
        assertThat(claims.getSubject()).isEqualTo("mailto:pruebas@prueba.com");
        assertThat(claims.getExpiration()).isAfter(new java.util.Date());
    }
}
