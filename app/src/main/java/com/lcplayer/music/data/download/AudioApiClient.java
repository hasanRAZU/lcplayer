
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

public final class AudioApiClient {

    public interface ApiCallback {
        void onSuccess(AudioApiResponse response);
        void onError(String message);
    }

    public interface ApiHandle {
        void cancel();
        boolean isCancelled();
    }

    private static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");

    private static final long MAX_RESPONSE_SIZE = 1024 * 1024;

    private final OkHttpClient httpClient;
    private final Handler mainHandler;

    public AudioApiClient() {

        httpClient = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build();

        mainHandler = new Handler(Looper.getMainLooper());
    }

    public ApiHandle requestAudio(
            AudioApiConfig config,
            AudioDownloadRequest downloadRequest,
            ApiCallback callback
    ) {

        if (callback == null) {
            return createFinishedHandle();
        }

        if (config == null || !config.canUseApi()) {
            postError(callback, "API configuration is invalid or disabled.");
            return createFinishedHandle();
        }

        if (downloadRequest == null
                || downloadRequest.getUrl() == null
                || downloadRequest.getUrl().trim().isEmpty()
                || downloadRequest.getPlatform() == null) {

            postError(callback, "Download request is invalid.");
            return createFinishedHandle();
        }

        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);

        try {
            JSONObject json = new JSONObject();

            json.put("url", downloadRequest.getUrl().trim());

            json.put(
                    "platform",
                    downloadRequest.getPlatform().name().toLowerCase(
                            java.util.Locale.ROOT
                    )
            );

            RequestBody body = RequestBody.create(
                    JSON,
                    json.toString()
            );

            Request.Builder requestBuilder = new Request.Builder()
                    .url(config.getEndpoint())
                    .post(body)
                    .header("Accept", "application/json");

            if (!config.getApiKey().isEmpty()) {
                requestBuilder.header(
                        "Authorization",
                        "Bearer " + config.getApiKey()
                );
            }

            Call call = httpClient.newCall(requestBuilder.build());

            ApiHandle handle = new ApiHandle() {

                @Override
                public void cancel() {
                    cancelled.set(true);
                    call.cancel();
                }

                @Override
                public boolean isCancelled() {
                    return cancelled.get() || call.isCanceled();
                }
            };

            call.enqueue(new Callback() {

                @Override
                public void onFailure(Call call, IOException e) {

                    if (cancelled.get() || call.isCanceled()) {
                        return;
                    }

                    postErrorOnce(
                            callback,
                            completed,
                            "API connection failed: " + e.getMessage()
                    );
                }

                @Override
                public void onResponse(Call call, Response response) {

                    try (Response responseToClose = response) {

                        if (cancelled.get() || call.isCanceled()) {
                            return;
                        }

                        if (!responseToClose.isSuccessful()) {
                            postErrorOnce(
                                    callback,
                                    completed,
                                    "API server returned HTTP "
                                            + responseToClose.code()
                            );
                            return;
                        }

                        if (responseToClose.body() == null) {
                            postErrorOnce(
                                    callback,
                                    completed,
                                    "API response is empty."
                            );
                            return;
                        }

                        long contentLength =
                                responseToClose.body().contentLength();

                        if (contentLength > MAX_RESPONSE_SIZE) {
                            postErrorOnce(
                                    callback,
                                    completed,
                                    "API response is too large."
                            );
                            return;
                        }

                        String responseText =
                                responseToClose.body().string();

                        if (responseText.length() > MAX_RESPONSE_SIZE) {
                            postErrorOnce(
                                    callback,
                                    completed,
                                    "API response is too large."
                            );
                            return;
                        }

                        JSONObject object =
                                new JSONObject(responseText);

                        AudioApiResponse apiResponse =
                                new AudioApiResponse(
                                        object.optBoolean("success", false),
                                        object.optString("downloadUrl", ""),
                                        object.optString("fileName", ""),
                                        object.optString("mimeType", ""),
                                        object.optString("message", "")
                                );

                        if (!apiResponse.hasValidDownloadUrl()) {

                            String message = apiResponse.getMessage();

                            postErrorOnce(
                                    callback,
                                    completed,
                                    message == null || message.trim().isEmpty()
                                            ? "API did not provide a valid download URL."
                                            : message
                            );

                            return;
                        }

                        mainHandler.post(() -> {

                            if (!cancelled.get()
                                    && !call.isCanceled()
                                    && completed.compareAndSet(false, true)) {

                                callback.onSuccess(apiResponse);
                            }
                        });

                    } catch (Exception e) {

                        if (!cancelled.get() && !call.isCanceled()) {
                            postErrorOnce(
                                    callback,
                                    completed,
                                    "Invalid API response: " + e.getMessage()
                            );
                        }
                    }
                }
            });

            return handle;

        } catch (Exception e) {

            postError(callback, "Could not create API request: "
                    + e.getMessage());

            return createFinishedHandle();
        }
    }

    private void postErrorOnce(
            ApiCallback callback,
            AtomicBoolean completed,
            String message
    ) {
        mainHandler.post(() -> {
            if (completed.compareAndSet(false, true)) {
                callback.onError(message);
            }
        });
    }

    private void postError(
            ApiCallback callback,
            String message
    ) {
        mainHandler.post(() -> callback.onError(message));
    }

    private ApiHandle createFinishedHandle() {

        return new ApiHandle() {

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
