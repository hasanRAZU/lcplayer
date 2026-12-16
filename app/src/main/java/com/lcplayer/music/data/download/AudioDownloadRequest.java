package com.lcplayer.music.data.download;

public final class AudioDownloadRequest {

    public enum Platform {
        YOUTUBE,
        FACEBOOK,
        INSTAGRAM,
        UNKNOWN
    }

    private final String url;
    private final Platform platform;

    public AudioDownloadRequest(String url, Platform platform) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("URL cannot be empty");
        }

        if (platform == null) {
            throw new IllegalArgumentException("Platform cannot be null");
        }

        this.url = url.trim();
        this.platform = platform;
    }

    public String getUrl() {
        return url;
    }

    public Platform getPlatform() {
        return platform;
    }
}