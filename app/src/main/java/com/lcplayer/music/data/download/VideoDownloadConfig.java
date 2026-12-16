
package com.lcplayer.music.data.download;

public final class VideoDownloadConfig {

    private final boolean enabled;
    private final boolean freeOnly;
    private final String endpoint;
    private final String apiKey;

    public VideoDownloadConfig(
            boolean enabled,
            boolean freeOnly,
            String endpoint,
            String apiKey
    ) {
        this.enabled = enabled;
        this.freeOnly = freeOnly;
        this.endpoint = clean(endpoint);
        this.apiKey = clean(apiKey);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isFreeOnly() {
        return freeOnly;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getApiKey() {
        return apiKey;
    }

    public boolean canUseApi() {
        return enabled
                && freeOnly
                && !endpoint.isEmpty()
                && VideoDownloadUrlValidator.isValidHttpsUrl(endpoint);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
