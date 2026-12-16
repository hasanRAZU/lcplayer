
package com.lcplayer.music.data.download;

public final class VideoDownloadRequest {

    private final String url;

    public VideoDownloadRequest(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("Video URL is required.");
        }

        this.url = url.trim();
    }

    public String getUrl() {
        return url;
    }
}
