
package com.lcplayer.music.data.download;

import android.net.Uri;

public interface VideoDownloadProvider {

    interface DownloadCallback {

        void onProgress(int percentage);

        void onSuccess(Uri videoUri);

        void onError(String message);
    }

    interface DownloadHandle {

        void cancel();

        boolean isCancelled();
    }

    DownloadHandle download(
            VideoDownloadRequest request,
            DownloadCallback callback
    );
}
