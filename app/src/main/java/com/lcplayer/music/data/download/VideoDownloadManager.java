
package com.lcplayer.music.data.download;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.atomic.AtomicBoolean;

public final class VideoDownloadManager {

    public interface Listener {

        void onProgress(int percentage);

        void onSuccess(Uri videoUri);

        void onError(String message);

        void onCancelled();
    }

    private final VideoDownloadProvider provider;
    private final Handler mainHandler;

    private VideoDownloadProvider.DownloadHandle activeHandle;

    public VideoDownloadManager(Context context) {

        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        provider = VideoDownloadProviderFactory.create(context);
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public synchronized boolean isDownloading() {
        return activeHandle != null
                && !activeHandle.isCancelled();
    }

    public synchronized void startDownload(
            String url,
            Listener listener
    ) {

        if (listener == null) {
            throw new IllegalArgumentException("Listener is required.");
        }

        if (isDownloading()) {
            postError(listener, "A video download is already running.");
            return;
        }

        final AtomicBoolean finished = new AtomicBoolean(false);

        VideoDownloadRequest request;

        try {
            request = new VideoDownloadRequest(url);
        } catch (IllegalArgumentException e) {
            postError(listener, e.getMessage());
            return;
        }

        activeHandle = provider.download(
                request,
                new VideoDownloadProvider.DownloadCallback() {

                    @Override
                    public void onProgress(int percentage) {
                        if (!finished.get()) {
                            mainHandler.post(() -> {
                                if (!finished.get()) {
                                    listener.onProgress(percentage);
                                }
                            });
                        }
                    }

                    @Override
                    public void onSuccess(Uri videoUri) {
                        if (finished.compareAndSet(false, true)) {
                            synchronized (VideoDownloadManager.this) {
                                activeHandle = null;
                            }

                            mainHandler.post(() ->
                                    listener.onSuccess(videoUri));
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (finished.compareAndSet(false, true)) {
                            synchronized (VideoDownloadManager.this) {
                                activeHandle = null;
                            }

                            postError(listener, message);
                        }
                    }
                }
        );
    }

    public synchronized void cancelDownload() {

        if (activeHandle == null) {
            return;
        }

        VideoDownloadProvider.DownloadHandle handle = activeHandle;
        activeHandle = null;

        handle.cancel();
    }

    private void postError(Listener listener, String message) {
        mainHandler.post(() -> listener.onError(message));
    }
}
