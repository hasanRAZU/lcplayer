
package com.lcplayer.music.data.download;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class AudioApiTransfer {

    public interface TransferCallback {
        void onProgress(int percentage);
        void onSuccess(Uri audioUri);
        void onError(String message);
    }

    public interface TransferHandle {
        void cancel();
        boolean isCancelled();
    }

    private static final long MAX_FILE_SIZE =
            200L * 1024L * 1024L;

    private final Context context;
    private final OkHttpClient client;
    private final Handler mainHandler;

    public AudioApiTransfer(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        this.context = context.getApplicationContext();

        this.client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build();

        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public TransferHandle download(
            AudioApiResponse apiResponse,
            TransferCallback callback
    ) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);

        if (callback == null) {
            return createFinishedHandle();
        }

        if (apiResponse == null
                || !apiResponse.hasValidDownloadUrl()) {
            postError(callback, cancelled, completed,
                    "Invalid API download response.");
            return createFinishedHandle();
        }

        String downloadUrl = apiResponse.getDownloadUrl();

        if (!AudioDownloadUrlValidator.isValidHttpsUrl(downloadUrl)) {
            postError(callback, cancelled, completed,
                    "Unsafe download URL.");
            return createFinishedHandle();
        }

        Request request;

        try {
            request = new Request.Builder()
                    .url(downloadUrl)
                    .get()
                    .header("Accept", "audio/*")
                    .build();
        } catch (Exception e) {
            postError(callback, cancelled, completed,
                    "Invalid download request.");
            return createFinishedHandle();
        }

        Call call = client.newCall(request);

        call.enqueue(new Callback() {

            @Override
            public void onFailure(Call call, IOException e) {
                if (cancelled.get() || call.isCanceled()) {
                    return;
                }

                postError(
                        callback,
                        cancelled,
                        completed,
                        "Audio transfer failed: " + e.getMessage()
                );
            }

            @Override
            public void onResponse(Call call, Response response) {
                Uri savedUri = null;

                try (Response responseToClose = response) {

                    if (cancelled.get() || call.isCanceled()) {
                        return;
                    }

                    if (!responseToClose.isSuccessful()) {
                        throw new IOException(
                                "Download server returned HTTP "
                                        + responseToClose.code()
                        );
                    }

                    ResponseBody body = responseToClose.body();

                    if (body == null) {
                        throw new IOException("Audio response is empty.");
                    }

                    String mimeType =
                            responseToClose.header("Content-Type");

                    if (mimeType == null
                            || mimeType.trim().isEmpty()) {
                        mimeType = apiResponse.getMimeType();
                    }

                    if (mimeType == null
                            || mimeType.trim().isEmpty()) {
                        throw new IOException("Audio MIME type is missing.");
                    }

                    mimeType = mimeType.toLowerCase(Locale.ROOT)
                            .split(";")[0]
                            .trim();

                    if (!AudioFormatPolicy.isSupportedMimeType(mimeType)) {
                        throw new IOException(
                                "Unsupported audio format: " + mimeType
                        );
                    }

                    long totalBytes = body.contentLength();

                    if (totalBytes > MAX_FILE_SIZE) {
                        throw new IOException(
                                "Audio file exceeds the 200 MB limit."
                        );
                    }

                    String fileName = apiResponse.getFileName();

                    if (fileName == null || fileName.trim().isEmpty()) {
                        fileName = Uri.parse(downloadUrl)
                                .getLastPathSegment();
                    }

                    if (fileName == null || fileName.trim().isEmpty()) {
                        fileName = "LCPlayer_Audio";
                    }

                    savedUri = AudioMediaStoreSaver.save(
                            context,
                            body.byteStream(),
                            fileName,
                            mimeType,
                            totalBytes,
                            percentage -> {
                                if (!cancelled.get()
                                        && !call.isCanceled()
                                        && !completed.get()) {
                                    mainHandler.post(() -> {
                                        if (!cancelled.get()
                                                && !completed.get()) {
                                            callback.onProgress(
                                                    Math.max(
                                                            0,
                                                            Math.min(100, percentage)
                                                    )
                                            );
                                        }
                                    });
                                }
                            }
                    );

                    if (cancelled.get() || call.isCanceled()) {
                        deleteSavedFile(savedUri);
                        return;
                    }

                    Uri completedUri = savedUri;

                    mainHandler.post(() -> {
                        if (cancelled.get()) {
                            deleteSavedFile(completedUri);
                            return;
                        }

                        if (completed.compareAndSet(false, true)) {
                            callback.onSuccess(completedUri);
                        }
                    });

                } catch (Exception e) {

                    if (savedUri != null) {
                        deleteSavedFile(savedUri);
                    }

                    if (!cancelled.get() && !call.isCanceled()) {
                        postError(
                                callback,
                                cancelled,
                                completed,
                                e.getMessage() == null
                                        ? "Audio transfer failed."
                                        : e.getMessage()
                        );
                    }
                }
            }
        });

        return new TransferHandle() {

            @Override
            public void cancel() {
                if (completed.get()) {
                    return;
                }

                cancelled.set(true);
                call.cancel();
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get() || call.isCanceled();
            }
        };
    }

    private void postError(
            TransferCallback callback,
            AtomicBoolean cancelled,
            AtomicBoolean completed,
            String message
    ) {
        mainHandler.post(() -> {
            if (!cancelled.get()
                    && completed.compareAndSet(false, true)) {
                callback.onError(message);
            }
        });
    }

    private void deleteSavedFile(Uri uri) {
        if (uri == null) {
            return;
        }

        try {
            ContentResolver resolver =
                    context.getContentResolver();

            resolver.delete(uri, null, null);

        } catch (Exception ignored) {
        }
    }

    private TransferHandle createFinishedHandle() {
        return new TransferHandle() {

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
