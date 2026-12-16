
package com.lcplayer.music.data.download;

import android.net.Uri;

public final class AudioApiConfig {

    private final boolean enabled;
    private final boolean freeOnly;
    private final String endpoint;
    private final String apiKey;

    public AudioApiConfig(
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

        if (!enabled || !freeOnly || endpoint.isEmpty()) {
            return false;
        }

        return AudioDownloadUrlValidator.isValidHttpsUrl(endpoint);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
