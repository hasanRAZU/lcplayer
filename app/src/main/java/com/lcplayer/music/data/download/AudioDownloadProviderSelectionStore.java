
package com.lcplayer.music.data.download;

import android.content.Context;
import android.content.SharedPreferences;

public final class AudioDownloadProviderSelectionStore {

    private static final String PREFS_NAME =
            "lcplayer_download_provider";

    private static final String KEY_PROVIDER =
            "selected_provider";

    private final SharedPreferences preferences;

    public AudioDownloadProviderSelectionStore(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );
    }

    public AudioDownloadProviderFactory.ProviderType getSelectedProvider() {

        String selected = preferences.getString(
                KEY_PROVIDER,
                AudioDownloadProviderFactory.ProviderType.BUILT_IN.name()
        );

        if (selected == null) {
            return AudioDownloadProviderFactory.ProviderType.BUILT_IN;
        }

        try {
            return AudioDownloadProviderFactory.ProviderType.valueOf(
                    selected
            );
        } catch (IllegalArgumentException e) {
            resetToBuiltIn();

            return AudioDownloadProviderFactory.ProviderType.BUILT_IN;
        }
    }

    public boolean selectProvider(
            AudioDownloadProviderFactory.ProviderType provider
    ) {
        if (provider == null
                || provider == AudioDownloadProviderFactory.ProviderType.API) {
            return false;
        }

        return preferences.edit()
                .putString(KEY_PROVIDER, provider.name())
                .commit();
    }

    public boolean selectApiProvider(AudioApiConfig config) {

        if (config == null
                || !config.canUseApi()
                || !config.isFreeOnly()) {
            return false;
        }

        return preferences.edit()
                .putString(
                        KEY_PROVIDER,
                        AudioDownloadProviderFactory.ProviderType.API.name()
                )
                .commit();
    }

    public void resetToBuiltIn() {
        preferences.edit()
                .putString(
                        KEY_PROVIDER,
                        AudioDownloadProviderFactory.ProviderType.BUILT_IN.name()
                )
                .apply();
    }
}
