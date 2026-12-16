
package com.lcplayer.music.data.download;

import android.content.Context;
import android.net.Uri;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class ApiAudioDownloadProvider implements AudioDownloadProvider {

    private final AudioApiConfig config;
    private final AudioApiClient apiClient;
    private final AudioApiTransfer audioTransfer;

    public ApiAudioDownloadProvider(
            Context context,
            AudioApiConfig config
    ) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        this.config = config;
        this.apiClient = new AudioApiClient();
        this.audioTransfer = new AudioApiTransfer(
                context.getApplicationContext()
        );
    }

    @Override
    public DownloadHandle download(
            AudioDownloadRequest request,
            DownloadCallback callback
    ) {
        if (callback == null) {
            return createFinishedHandle();
        }

        if (config == null || !config.canUseApi()) {
            callback.onError(
                    "API provider is disabled or incorrectly configured."
            );
            return createFinishedHandle();
        }

        if (request == null) {
            callback.onError("Download request is missing.");
            return createFinishedHandle();
        }

        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);

        AtomicReference<AudioApiClient.ApiHandle> apiHandle =
                new AtomicReference<>();

        AtomicReference<AudioApiTransfer.TransferHandle> transferHandle =
                new AtomicReference<>();

        AudioApiClient.ApiHandle currentApiHandle =
                apiClient.requestAudio(
                        config,
                        request,
                        new AudioApiClient.ApiCallback() {

                            @Override
                            public void onSuccess(AudioApiResponse response) {
                                if (cancelled.get() || completed.get()) {
                                    return;
                                }

                                if (response == null
                                        || !response.hasValidDownloadUrl()) {
                                    reportError(
                                            "API returned an invalid download URL."
                                    );
                                    return;
                                }

                                AudioApiTransfer.TransferHandle currentTransfer =
                                        audioTransfer.download(
                                                response,
                                                new AudioApiTransfer.TransferCallback() {

                                                    @Override
                                                    public void onProgress(int percentage) {
                                                        if (!cancelled.get()
                                                                && !completed.get()) {
                                                            callback.onProgress(
                                                                    Math.max(
                                                                            0,
                                                                            Math.min(100, percentage)
                                                                    )
                                                            );
                                                        }
                                                    }

                                                    @Override
                                                    public void onSuccess(Uri audioUri) {
                                                        if (audioUri == null) {
                                                            reportError(
                                                                    "Downloaded audio URI is missing."
                                                            );
                                                            return;
                                                        }

                                                        if (!cancelled.get()
                                                                && completed.compareAndSet(false, true)) {
                                                            callback.onSuccess(audioUri);
                                                        }
                                                    }

                                                    @Override
                                                    public void onError(String message) {
                                                        reportError(message);
                                                    }
                                                }
                                        );

                                transferHandle.set(currentTransfer);

                                if (cancelled.get()) {
                                    currentTransfer.cancel();
                                }
                            }

                            @Override
                            public void onError(String message) {
                                reportError(message);
                            }

                            private void reportError(String message) {
                                if (!cancelled.get()
                                        && completed.compareAndSet(false, true)) {
                                    callback.onError(
                                            message == null || message.trim().isEmpty()
                                                    ? "Audio download failed."
                                                    : message
                                    );
                                }
                            }
                        }
                );

        apiHandle.set(currentApiHandle);

        if (cancelled.get()) {
            currentApiHandle.cancel();
        }

        return new DownloadHandle() {

            @Override
            public void cancel() {
                if (completed.get()) {
                    return;
                }

                cancelled.set(true);

                AudioApiClient.ApiHandle api = apiHandle.get();

                if (api != null) {
                    api.cancel();
                }

                AudioApiTransfer.TransferHandle transfer =
                        transferHandle.get();

                if (transfer != null) {
                    transfer.cancel();
                }
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get();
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
