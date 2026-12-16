
package com.lcplayer.music.data.download;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class VideoApiClient {

    public interface Callback {
        void onSuccess(VideoApiResponse response);
        void onError(String message);
    }

    public interface ApiHandle {
        void cancel();
        boolean isCancelled();
    }

    private static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");

    private static final int MAX_RESPONSE_SIZE = 1024 * 1024;

    private final VideoDownloadConfig config;
    private final OkHttpClient client;
    private final Handler mainHandler;

    public VideoApiClient(VideoDownloadConfig config) {

        if (config == null || !config.canUseApi()) {
            throw new IllegalArgumentException(
                    "Valid video API configuration is required."
            );
        }

        this.config = config;

        client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build();

        mainHandler = new Handler(Looper.getMainLooper());
    }

    public ApiHandle requestDownload(
            VideoDownloadRequest downloadRequest,
            Callback callback
    ) {

        if (downloadRequest == null || callback == null) {
            throw new IllegalArgumentException(
                    "Request and callback are required."
            );
        }

        ApiTask task = new ApiTask(callback);
        task.start(downloadRequest);

        return task;
    }

    private final class ApiTask implements ApiHandle {

        private final Callback callback;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final AtomicBoolean completed = new AtomicBoolean(false);

        private volatile Call call;

        ApiTask(Callback callback) {
            this.callback = callback;
        }

        void start(VideoDownloadRequest downloadRequest) {

            if (cancelled.get()) {
                return;
            }

            try {
                JSONObject json = new JSONObject();
                json.put("url", downloadRequest.getUrl());
                json.put("platform", "UNKNOWN");

                RequestBody body = RequestBody.create(
                        JSON,
                        json.toString()
                );

                Request request = new Request.Builder()
                        .url(config.getEndpoint())
                        .post(body)
                        .header("Accept", "application/json")
                        .build();

                call = client.newCall(request);

                call.enqueue(new CallbackAdapter());

            } catch (Exception e) {
                fail("Unable to prepare video API request.");
            }
        }

        private final class CallbackAdapter implements okhttp3.Callback {

            @Override
            public void onFailure(Call call, IOException e) {
                fail(e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) {

                try (Response closeable = response) {

                    if (cancelled.get()) {
                        return;
                    }

                    if (!closeable.isSuccessful()) {
                        throw new IOException(
                                "Video API returned HTTP "
                                        + closeable.code()
                        );
                    }

                    if (closeable.body() == null) {
                        throw new IOException("Empty API response.");
                    }

                    long size = closeable.body().contentLength();

                    if (size > MAX_RESPONSE_SIZE) {
                        throw new IOException("API response is too large.");
                    }

                    String responseText = closeable.body().string();

                    if (responseText.length() > MAX_RESPONSE_SIZE) {
                        throw new IOException("API response is too large.");
                    }

                    JSONObject object = new JSONObject(responseText);

                    VideoApiResponse result = new VideoApiResponse(
                            object.optBoolean("success", false),
                            object.optString("downloadUrl", ""),
                            object.optString("fileName", ""),
                            object.optString("mimeType", ""),
                            object.optString("message", "")
                    );

                    if (!result.hasValidDownloadUrl()) {
                        throw new IOException(
                                result.getMessage().isEmpty()
                                        ? "API returned an invalid video URL."
                                        : result.getMessage()
                        );
                    }

                    succeed(result);

                } catch (Exception e) {
                    fail(e.getMessage());
                }
            }
        }

        private void succeed(VideoApiResponse response) {

            if (cancelled.get()) {
                return;
            }

            if (completed.compareAndSet(false, true)) {
                mainHandler.post(() -> {
                    if (!cancelled.get()) {
                        callback.onSuccess(response);
                    }
                });
            }
        }

        private void fail(String message) {

            if (cancelled.get()) {
                return;
            }

            if (completed.compareAndSet(false, true)) {
                mainHandler.post(() -> {
                    if (!cancelled.get()) {
                        callback.onError(
                                message == null || message.trim().isEmpty()
                                        ? "Video API request failed."
                                        : message
                        );
                    }
                });
            }
        }

        @Override
        public void cancel() {
            if (cancelled.compareAndSet(false, true)) {
                Call activeCall = call;

                if (activeCall != null) {
                    activeCall.cancel();
                }
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
