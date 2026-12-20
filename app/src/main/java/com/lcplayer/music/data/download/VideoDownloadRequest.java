
package com.lcplayer.music.data.download;

import android.net.Uri;

public final class VideoDownloadRequest {

    private final String url;

    public VideoDownloadRequest(String url) {

        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Video URL is required."
            );
        }

        String value = url.trim();

        Uri uri = Uri.parse(value);

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getHost().trim().isEmpty()
                || uri.getUserInfo() != null
                || uri.getPort() != -1) {

            throw new IllegalArgumentException(
                    "Enter a valid HTTPS video URL."
            );
        }

        this.url = value;
    }

    public String getUrl() {
        return url;
    }
}
