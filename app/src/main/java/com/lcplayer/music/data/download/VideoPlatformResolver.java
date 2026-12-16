
package com.lcplayer.music.data.download;

import android.net.Uri;

import java.util.Locale;

public final class VideoPlatformResolver {

    public enum Platform {
        YOUTUBE,
        FACEBOOK,
        DIRECT
    }

    private VideoPlatformResolver() {
    }

    public static Platform resolve(String url) {

        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Video URL is required."
            );
        }

        Uri uri = Uri.parse(url.trim());

        String scheme = uri.getScheme();
        String host = uri.getHost();

        if (scheme == null
                || !"https".equalsIgnoreCase(scheme)
                || host == null
                || host.trim().isEmpty()
                || uri.getUserInfo() != null
                || uri.getPort() != -1) {

            throw new IllegalArgumentException(
                    "Enter a valid HTTPS video URL."
            );
        }

        host = host.toLowerCase(Locale.ROOT);

        if (isHost(host, "youtube.com")
                || isHost(host, "youtu.be")
                || isHost(host, "youtube-nocookie.com")) {

            return Platform.YOUTUBE;
        }

        if (isHost(host, "facebook.com")
                || isHost(host, "fb.watch")
                || isHost(host, "fb.com")) {

            return Platform.FACEBOOK;
        }

        return Platform.DIRECT;
    }

    private static boolean isHost(String host, String domain) {
        return host.equals(domain)
                || host.endsWith("." + domain);
    }
}
