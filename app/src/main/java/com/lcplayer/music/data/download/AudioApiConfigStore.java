
package com.lcplayer.music.data.download;

import android.content.Context;
import android.content.SharedPreferences;

public final class AudioApiConfigStore {

    private static final String PREFS_NAME =
            "lcplayer_audio_api_config";

    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_FREE_ONLY = "free_only";
    private static final String KEY_ENDPOINT = "endpoint";

    private final SharedPreferences preferences;

    public AudioApiConfigStore(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );
    }

    public AudioApiConfig getConfig() {

        boolean enabled = preferences.getBoolean(
                KEY_ENABLED,
                false
        );

        boolean freeOnly = preferences.getBoolean(
                KEY_FREE_ONLY,
                true
        );

        String endpoint = preferences.getString(
                KEY_ENDPOINT,
                ""
        );

        if (endpoint == null) {
            endpoint = "";
        }

        AudioApiConfig config = new AudioApiConfig(
                enabled,
                freeOnly,
                endpoint,
                ""
        );

        if (enabled && !config.canUseApi()) {
            disableApi();

            return new AudioApiConfig(
                    false,
                    true,
                    endpoint,
                    ""
            );
        }

        return config;
    }

    public boolean saveConfig(
            boolean enabled,
            boolean freeOnly,
            String endpoint
    ) {
        endpoint = endpoint == null ? "" : endpoint.trim();

        if (enabled && !freeOnly) {
            return false;
        }

        if (enabled
                && !AudioDownloadUrlValidator.isValidHttpsUrl(endpoint)) {
            return false;
        }

        return preferences.edit()
                .putBoolean(KEY_ENABLED, enabled)
                .putBoolean(KEY_FREE_ONLY, true)
                .putString(KEY_ENDPOINT, endpoint)
                .commit();
    }

    public void disableApi() {
        preferences.edit()
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_FREE_ONLY, true)
                .apply();
    }

    public boolean isApiEnabled() {
        return preferences.getBoolean(KEY_ENABLED, false);
    }
}
