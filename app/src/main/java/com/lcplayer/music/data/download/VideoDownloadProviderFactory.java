
package com.lcplayer.music.data.download;

import android.content.Context;

public final class VideoDownloadProviderFactory {

    private VideoDownloadProviderFactory() {
    }

    public static VideoDownloadProvider create(Context context) {

        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        return new DirectVideoDownloadRepository(
                context.getApplicationContext()
        );
    }
}
