package com.gc.back.common.util;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * IP del cliente. En producción la petición pasa por dos nginx (el proxy HTTPS y el del front),
 * así que llega desde una IP privada con {@code X-Forwarded-For}. Esa cabecera solo se toma en
 * cuenta si la petición viene de una IP privada o local, y se lee de derecha a izquierda: la
 * primera IP pública es la que agregó nuestro proxy. Lo que el cliente ponga a la izquierda no
 * sirve para cambiar su IP.
 */
public final class IpCliente {

    private IpCliente() {
    }

    public static String de(HttpServletRequest request) {
        String remota = request.getRemoteAddr();
        String cabecera = request.getHeader("X-Forwarded-For");
        if (cabecera == null || cabecera.isBlank() || !esInterna(remota)) {
            return remota;
        }
        String[] partes = cabecera.split(",");
        for (int i = partes.length - 1; i >= 0; i--) {
            String ip = partes[i].trim();
            if (esIp(ip) && !esInterna(ip)) {
                return ip;
            }
        }
        return remota;
    }

    /** Solo dígitos, hex, puntos y dos puntos: así InetAddress nunca consulta el DNS. */
    private static boolean esIp(String ip) {
        return ip != null && ip.matches("[0-9a-fA-F:.]{2,45}") && (ip.contains(".") || ip.contains(":"));
    }

    /** Loopback, privada (10/8, 172.16/12, 192.168/16), enlace local o fc00::/7. */
    private static boolean esInterna(String ip) {
        if (!esIp(ip)) {
            return false;
        }
        try {
            InetAddress dir = InetAddress.getByName(ip);
            return dir.isLoopbackAddress() || dir.isSiteLocalAddress() || dir.isLinkLocalAddress()
                    || (dir.getAddress().length == 16 && (dir.getAddress()[0] & 0xFE) == 0xFC);
        } catch (UnknownHostException ex) {
            return false;
        }
    }
}
