
package com.lcplayer.music.data.download;

import android.content.Context;

public final class AudioDownloadProviderFactory {

    public enum ProviderType {
        BUILT_IN,
        API
    }

    private AudioDownloadProviderFactory() {
    }

    public static AudioDownloadProvider create(Context context) {

        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        Context appContext = context.getApplicationContext();

        AudioDownloadProviderSelectionStore selectionStore =
                new AudioDownloadProviderSelectionStore(appContext);

        ProviderType selected = selectionStore.getSelectedProvider();

        return create(appContext, selected);
    }

    public static AudioDownloadProvider create(
            Context context,
            ProviderType providerType
    ) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        Context appContext = context.getApplicationContext();

        if (providerType == ProviderType.API) {

            AudioApiConfigStore configStore =
                    new AudioApiConfigStore(appContext);

            AudioApiConfig config = configStore.getConfig();

            if (config != null
                    && config.canUseApi()
                    && config.isFreeOnly()) {

                return new ApiAudioDownloadProvider(
                        appContext,
                        config
                );
            }

            new AudioDownloadProviderSelectionStore(appContext)
                    .resetToBuiltIn();
        }

        return new BuiltInDownloadProvider(appContext);
    }
}
