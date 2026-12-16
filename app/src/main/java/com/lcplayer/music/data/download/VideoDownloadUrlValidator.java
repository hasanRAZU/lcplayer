
package com.lcplayer.music.data.download;

import android.net.Uri;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

public final class VideoDownloadUrlValidator {

    private VideoDownloadUrlValidator() {
    }

    public static boolean isValidHttpsUrl(String value) {

        if (value == null || value.trim().isEmpty()) {
            return false;
        }

        try {
            String url = value.trim();

            if (url.matches(".*[\\s\\\\].*")) {
                return false;
            }

            URI uri = new URI(url);

            if (!"https".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }

            if (uri.getUserInfo() != null) {
                return false;
            }

            String host = uri.getHost();

            if (host == null || host.isEmpty()) {
                return false;
            }

            host = host.toLowerCase(Locale.ROOT);

            if (host.endsWith(".") || host.equals("localhost")
                    || host.endsWith(".localhost")
                    || host.endsWith(".local")) {
                return false;
            }

            if (host.matches("[0-9.]+")
                    || host.contains(":")) {
                return isPublicAddress(host);
            }

            String[] labels = host.split("\\.");

            if (labels.length < 2) {
                return false;
            }

            for (String label : labels) {
                if (label.isEmpty()
                        || label.length() > 63
                        || !label.matches(
                        "[a-z0-9](?:[a-z0-9-]*[a-z0-9])?"
                )) {
                    return false;
                }
            }

            int port = uri.getPort();

            return port == -1 || port == 443;

        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isPublicAddress(String host) {

        try {
            InetAddress address = InetAddress.getByName(host);

            return !address.isAnyLocalAddress()
                    && !address.isLoopbackAddress()
                    && !address.isLinkLocalAddress()
                    && !address.isSiteLocalAddress()
                    && !address.isMulticastAddress();

        } catch (UnknownHostException e) {
            return false;
        }
    }
}
