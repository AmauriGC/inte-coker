package com.gc.back.common;

import com.gc.back.common.util.IpCliente;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class IpClienteTest {

    private static String ip(String remota, String cabecera) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remota);
        if (cabecera != null) {
            request.addHeader("X-Forwarded-For", cabecera);
        }
        return IpCliente.de(request);
    }

    @Test
    void sinProxyUsaLaIpRemota() {
        assertThat(ip("198.51.100.1", null)).isEqualTo("198.51.100.1");
    }

    @Test
    void ignoraLaCabeceraSiNoVieneDeUnProxyInterno() {
        assertThat(ip("198.51.100.1", "203.0.113.5")).isEqualTo("198.51.100.1");
    }

    @Test
    void detrasDeLosDosNginxTomaLaPrimeraIpPublicaDesdeLaDerecha() {
        // cliente -> nginx HTTPS (agrega la IP del cliente) -> nginx del front (agrega la del proxy)
        assertThat(ip("172.18.0.3", "203.0.113.66, 198.51.100.7, 172.17.0.1")).isEqualTo("198.51.100.7");
    }

    @Test
    void siTodasSonInternasUsaLaRemota() {
        assertThat(ip("172.18.0.3", "10.0.0.2, 127.0.0.1")).isEqualTo("172.18.0.3");
        assertThat(ip("172.18.0.3", "no-es-ip")).isEqualTo("172.18.0.3");
    }
}
