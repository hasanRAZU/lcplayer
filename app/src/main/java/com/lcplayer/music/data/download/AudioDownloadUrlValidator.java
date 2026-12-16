
package com.lcplayer.music.data.download;

import android.net.Uri;

import java.net.InetAddress;
import java.util.Locale;

public final class AudioDownloadUrlValidator {

    private AudioDownloadUrlValidator() {
    }

    public static boolean isValidHttpsUrl(String value) {

        if (value == null || value.trim().isEmpty()) {
            return false;
        }

        String input = value.trim();

        if (input.contains(" ")
                || input.contains("\n")
                || input.contains("\r")
                || input.contains("\t")
                || input.contains("\\")
                || input.contains("#")) {
            return false;
        }

        try {
            Uri uri = Uri.parse(input);

            String scheme = uri.getScheme();
            String host = uri.getHost();

            if (!"https".equalsIgnoreCase(scheme)
                    || host == null
                    || host.isEmpty()
                    || uri.getUserInfo() != null) {
                return false;
            }

            int port = uri.getPort();

            if (port < -1 || port == 0 || port > 65535) {
                return false;
            }

            String normalizedHost = host.toLowerCase(Locale.ROOT);

            if (normalizedHost.endsWith(".")
                    || normalizedHost.equals("localhost")
                    || normalizedHost.endsWith(".localhost")
                    || normalizedHost.endsWith(".local")) {
                return false;
            }

            if (isIpv4Address(normalizedHost)) {
                return isPublicIpv4(normalizedHost);
            }

            if (normalizedHost.contains(":")) {
                return isPublicIpv6(normalizedHost);
            }

            if (!isValidHostname(normalizedHost)) {
                return false;
            }

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isValidHostname(String host) {

        if (host.length() > 253) {
            return false;
        }

        String[] labels = host.split("\\.");

        if (labels.length < 2) {
            return false;
        }

        for (String label : labels) {

            if (label.isEmpty()
                    || label.length() > 63
                    || label.startsWith("-")
                    || label.endsWith("-")) {
                return false;
            }

            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);

                if (!(c >= 'a' && c <= 'z')
                        && !(c >= '0' && c <= '9')
                        && c != '-') {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean isIpv4Address(String host) {
        return host.matches("[0-9.]+");
    }

    private static boolean isPublicIpv4(String host) {

        String[] parts = host.split("\\.", -1);

        if (parts.length != 4) {
            return false;
        }

        int[] ip = new int[4];

        try {
            for (int i = 0; i < 4; i++) {
                if (parts[i].isEmpty() || parts[i].length() > 3) {
                    return false;
                }

                ip[i] = Integer.parseInt(parts[i]);

                if (ip[i] < 0 || ip[i] > 255) {
                    return false;
                }
            }
        } catch (NumberFormatException e) {
            return false;
        }

        int a = ip[0];
        int b = ip[1];

        if (a == 0
                || a == 10
                || a == 127
                || a >= 224
                || (a == 100 && b >= 64 && b <= 127)
                || (a == 169 && b == 254)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && (b == 0 || b == 168))
                || (a == 198 && (b == 18 || b == 19))) {
            return false;
        }

        return !(a == 255 && b == 255
                && ip[2] == 255 && ip[3] == 255);
    }

    private static boolean isPublicIpv6(String host) {

        try {
            InetAddress address = InetAddress.getByName(host);

            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()) {
                return false;
            }

            // Only accept globally scoped IPv6 unicast addresses.
            byte[] bytes = address.getAddress();

            return bytes.length == 16
                    && (bytes[0] & 0xE0) == 0x20;

        } catch (Exception e) {
            return false;
        }
    }
}
