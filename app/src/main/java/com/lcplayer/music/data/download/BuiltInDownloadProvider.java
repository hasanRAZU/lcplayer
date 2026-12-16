
package com.lcplayer.music.data.download;

import android.content.Context;
import android.net.Uri;

import java.util.concurrent.atomic.AtomicBoolean;

public final class BuiltInDownloadProvider implements AudioDownloadProvider {

    private final DirectAudioDownloadRepository directDownloader;

    public BuiltInDownloadProvider(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        directDownloader = new DirectAudioDownloadRepository(
                context.getApplicationContext()
        );
    }

    @Override
    public DownloadHandle download(
            AudioDownloadRequest request,
            DownloadCallback callback
    ) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);

        if (callback == null) {
            return createFinishedHandle();
        }

        if (request == null) {
            completed.set(true);
            callback.onError("Download request is missing.");
            return createFinishedHandle();
        }

        AudioDownloadRepository.DownloadHandle handle =
                directDownloader.download(
                        request,
                        new AudioDownloadRepository.DownloadCallback() {

                            @Override
                            public void onProgress(int percentage) {
                                if (!cancelled.get() && !completed.get()) {
                                    callback.onProgress(
                                            Math.max(0, Math.min(100, percentage))
                                    );
                                }
                            }

                            @Override
                            public void onSuccess(Uri audioUri) {
                                if (audioUri == null) {
                                    reportError("Downloaded audio URI is missing.");
                                    return;
                                }

                                if (!cancelled.get()
                                        && completed.compareAndSet(false, true)) {
                                    callback.onSuccess(audioUri);
                                }
                            }

                            @Override
                            public void onError(String message) {
                                reportError(
                                        message == null || message.trim().isEmpty()
                                                ? "Audio download failed."
                                                : message
                                );
                            }

                            private void reportError(String message) {
                                if (!cancelled.get()
                                        && completed.compareAndSet(false, true)) {
                                    callback.onError(message);
                                }
                            }
                        }
                );

        return new DownloadHandle() {

            @Override
            public void cancel() {
                if (completed.get()) {
                    return;
                }

                cancelled.set(true);

                if (handle != null) {
                    handle.cancel();
                }
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get()
                        || (handle != null && handle.isCancelled());
            }
        };
    }

    private DownloadHandle createFinishedHandle() {
        return new DownloadHandle() {

            @Override
            public void cancel() {
            }

            @Override
            public boolean isCancelled() {
                return true;
            }
        };
    }
}
