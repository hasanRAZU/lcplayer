
package com.lcplayer.music.data.download;

import android.net.Uri;

public interface AudioDownloadProvider {

    interface DownloadCallback {

        void onProgress(int percentage);

        void onSuccess(Uri audioUri);

        void onError(String message);
    }

    interface DownloadHandle {

        void cancel();

        boolean isCancelled();
    }

    DownloadHandle download(
            AudioDownloadRequest request,
            DownloadCallback callback
    );
}
