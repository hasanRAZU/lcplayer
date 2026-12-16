
package com.lcplayer.music.data.download;

import android.content.Context;
import android.net.Uri;

import java.util.concurrent.atomic.AtomicBoolean;

public final class ApiVideoDownloadProvider
        implements VideoDownloadProvider {

    private final Context context;
    private final VideoDownloadConfig config;
    private final VideoApiClient apiClient;
    private final VideoApiTransfer transfer;

    public ApiVideoDownloadProvider(
            Context context,
            VideoDownloadConfig config
    ) {

        if (context == null || config == null) {
            throw new IllegalArgumentException(
                    "Context and configuration are required."
            );
        }

        if (!config.canUseApi()) {
            throw new IllegalArgumentException(
                    "Video API configuration is invalid."
            );
        }

        this.context = context.getApplicationContext();
        this.config = config;

        this.apiClient = new VideoApiClient(config);
        this.transfer = new VideoApiTransfer(this.context);
    }

    @Override
    public DownloadHandle download(
            VideoDownloadRequest request,
            DownloadCallback callback
    ) {

        if (request == null || callback == null) {
            throw new IllegalArgumentException(
                    "Request and callback are required."
            );
        }

        ApiDownloadTask task = new ApiDownloadTask(callback);
        task.start(request);

        return task;
    }

    private final class ApiDownloadTask implements DownloadHandle {

        private final DownloadCallback callback;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final AtomicBoolean completed = new AtomicBoolean(false);

        private volatile VideoApiClient.ApiHandle apiHandle;
        private volatile VideoApiTransfer.TransferHandle transferHandle;

        ApiDownloadTask(DownloadCallback callback) {
            this.callback = callback;
        }

        void start(VideoDownloadRequest request) {

            if (cancelled.get()) {
                return;
            }

            apiHandle = apiClient.requestDownload(
                    request,
                    new VideoApiClient.Callback() {

                        @Override
                        public void onSuccess(VideoApiResponse response) {

                            if (cancelled.get() || completed.get()) {
                                return;
                            }

                            transferHandle = transfer.download(
                                    response,
                                    new VideoApiTransfer.Callback() {

                                        @Override
                                        public void onProgress(int percentage) {
                                            if (!cancelled.get()
                                                    && !completed.get()) {
                                                callback.onProgress(percentage);
                                            }
                                        }

                                        @Override
                                        public void onSuccess(Uri videoUri) {
                                            if (completed.compareAndSet(
                                                    false, true)) {
                                                callback.onSuccess(videoUri);
                                            }
                                        }

                                        @Override
                                        public void onError(String message) {
                                            fail(message);
                                        }
                                    }
                            );
                        }

                        @Override
                        public void onError(String message) {
                            fail(message);
                        }
                    }
            );
        }

        private void fail(String message) {

            if (cancelled.get()) {
                return;
            }

            if (completed.compareAndSet(false, true)) {
                callback.onError(
                        message == null || message.trim().isEmpty()
                                ? "Video API download failed."
                                : message
                );
            }
        }

        @Override
        public void cancel() {

            if (!cancelled.compareAndSet(false, true)) {
                return;
            }

            VideoApiClient.ApiHandle currentApi = apiHandle;
            if (currentApi != null) {
                currentApi.cancel();
            }

            VideoApiTransfer.TransferHandle currentTransfer = transferHandle;
            if (currentTransfer != null) {
                currentTransfer.cancel();
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
