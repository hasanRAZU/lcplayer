
package com.lcplayer.music.data.download;

import android.content.Context;
import android.content.SharedPreferences;

public final class VideoDownloadConfigStore {

    private static final String PREFS_NAME =
            "lcplayer_video_download_config";

    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_FREE_ONLY = "free_only";
    private static final String KEY_ENDPOINT = "endpoint";

    private final SharedPreferences preferences;

    public VideoDownloadConfigStore(Context context) {

        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public VideoDownloadConfig getConfig() {

        boolean enabled = preferences.getBoolean(KEY_ENABLED, false);
        boolean freeOnly = preferences.getBoolean(KEY_FREE_ONLY, true);
        String endpoint = preferences.getString(KEY_ENDPOINT, "");

        VideoDownloadConfig config = new VideoDownloadConfig(
                enabled,
                freeOnly,
                endpoint,
                ""
        );

        if (enabled && !config.canUseApi()) {
            disableApi();
            return new VideoDownloadConfig(false, true, "", "");
        }

        return config;
    }

    public boolean saveConfig(VideoDownloadConfig config) {

        if (config == null) {
            return false;
        }

        if (config.isEnabled() && !config.canUseApi()) {
            return false;
        }

        preferences.edit()
                .putBoolean(KEY_ENABLED, config.isEnabled())
                .putBoolean(KEY_FREE_ONLY, config.isFreeOnly())
                .putString(KEY_ENDPOINT, config.getEndpoint())
                .apply();

        return true;
    }

    public void disableApi() {
        preferences.edit()
                .putBoolean(KEY_ENABLED, false)
                .putString(KEY_ENDPOINT, "")
                .apply();
    }
}
