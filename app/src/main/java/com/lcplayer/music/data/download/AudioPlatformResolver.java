
package com.lcplayer.music.data.download;

import android.net.Uri;

import java.util.Locale;

public final class AudioPlatformResolver {

    private AudioPlatformResolver() {
    }

    public static AudioDownloadRequest.Platform resolve(String url) {

        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("URL is required.");
        }

        Uri uri = Uri.parse(url.trim());

        String scheme = uri.getScheme();
        String host = uri.getHost();

        if (scheme == null
                || (!scheme.equalsIgnoreCase("https")
                && !scheme.equalsIgnoreCase("http"))
                || host == null
                || host.trim().isEmpty()) {

            throw new IllegalArgumentException("Invalid URL.");
        }

        host = host.toLowerCase(Locale.ROOT);

        if (isHost(host, "youtube.com")
                || isHost(host, "youtu.be")
                || isHost(host, "youtube-nocookie.com")) {

            return AudioDownloadRequest.Platform.YOUTUBE;

        } else if (isHost(host, "facebook.com")
                || isHost(host, "fb.watch")
                || isHost(host, "fb.com")) {

            return AudioDownloadRequest.Platform.FACEBOOK;

        } else if (isHost(host, "instagram.com")) {

            return AudioDownloadRequest.Platform.INSTAGRAM;
        }

        return AudioDownloadRequest.Platform.UNKNOWN;
    }

    public static AudioDownloadRequest createRequest(String url) {
        return new AudioDownloadRequest(url.trim(), resolve(url));
    }

    private static boolean isHost(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }
}
