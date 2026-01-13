package com.baccalaureatplus.network;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Enumeration;

/**
 * Utilitaires pour générer/decoder un "code de rejoindre" partageable.
 *
 * Format: Base64 URL-safe sans padding de la chaîne: host|port|sessionId
 * Exemple: 192.168.1.10|5556|A1B2C3D4
 */
public final class JoinCodeUtil {

    private JoinCodeUtil() {
    }

    public record JoinInfo(String host, int port, String sessionId) {
    }

    public static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * Essaie de trouver une adresse IPv4 locale non-loopback.
     * Peut retourner localhost si aucune autre n'est trouvée.
     */
    public static String getBestLocalHostAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                try {
                    if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                        continue;
                    }
                } catch (Exception ignored) {
                    // si on ne peut pas lire l'état, on ignore cette interface
                    continue;
                }

                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        String ip = addr.getHostAddress();
                        if (ip != null && !ip.isBlank()) {
                            return ip;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        try {
            String fallback = InetAddress.getLocalHost().getHostAddress();
            if (fallback != null && !fallback.isBlank()) {
                return fallback;
            }
        } catch (Exception ignored) {
        }

        return "localhost";
    }

    public static String encodeJoinCode(String host, int port, String sessionId) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host vide");
        }
        if (port <= 0) {
            throw new IllegalArgumentException("port invalide");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId vide");
        }

        String payload = host.trim() + "|" + port + "|" + sessionId.trim().toUpperCase();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    public static JoinInfo decodeJoinCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code vide");
        }

        byte[] decoded;
        try {
            decoded = Base64.getUrlDecoder().decode(code.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Code invalide (Base64)");
        }

        String payload = new String(decoded, StandardCharsets.UTF_8);
        String[] parts = payload.split("\\|", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Code invalide (format)");
        }

        String host = parts[0].trim();
        String portRaw = parts[1].trim();
        String sessionId = parts[2].trim().toUpperCase();

        if (host.isBlank()) {
            throw new IllegalArgumentException("Code invalide (host)");
        }

        int port;
        try {
            port = Integer.parseInt(portRaw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Code invalide (port)");
        }

        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException("Code invalide (port)");
        }

        if (sessionId.isBlank()) {
            throw new IllegalArgumentException("Code invalide (session)");
        }

        return new JoinInfo(host, port, sessionId);
    }
}
