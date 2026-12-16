
package com.lcplayer.music.data.download;

import android.content.Context;
import android.content.SharedPreferences;

public final class VideoDownloadProviderSelectionStore {

    public enum ProviderType {
        BUILT_IN,
        API
    }

    private static final String PREFS_NAME =
            "lcplayer_video_provider_selection";

    private static final String KEY_PROVIDER = "provider";

    private final SharedPreferences preferences;

    public VideoDownloadProviderSelectionStore(Context context) {

        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public ProviderType getSelectedProvider() {

        String value = preferences.getString(
                KEY_PROVIDER,
                ProviderType.BUILT_IN.name()
        );

        try {
            return ProviderType.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            resetToBuiltIn();
            return ProviderType.BUILT_IN;
        }
    }

    public boolean selectProvider(ProviderType provider) {

        if (provider == null || provider == ProviderType.API) {
            return false;
        }

        preferences.edit()
                .putString(KEY_PROVIDER, provider.name())
                .apply();

        return true;
    }

    public boolean selectApiProvider(VideoDownloadConfig config) {

        if (config == null || !config.canUseApi()) {
            return false;
        }

        preferences.edit()
                .putString(KEY_PROVIDER, ProviderType.API.name())
                .apply();

        return true;
    }

    public void resetToBuiltIn() {
        preferences.edit()
                .putString(KEY_PROVIDER, ProviderType.BUILT_IN.name())
                .apply();
    }
}
