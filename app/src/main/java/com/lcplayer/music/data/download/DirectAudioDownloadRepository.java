
package com.lcplayer.music.data.download;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class DirectAudioDownloadRepository
        implements AudioDownloadRepository {

    private static final long MAX_DOWNLOAD_SIZE =
            200L * 1024L * 1024L;

    private final Context context;
    private final OkHttpClient client;
    private final ExecutorService executor;
    private final Handler mainHandler;

    public DirectAudioDownloadRepository(Context context) {

        this.context = context.getApplicationContext();

        this.client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build();

        this.executor = Executors.newCachedThreadPool();

        this.mainHandler = new Handler(
                Looper.getMainLooper()
        );
    }

    @Override
    public DownloadHandle download(
            AudioDownloadRequest request,
            DownloadCallback callback
    ) {

        if (request == null || callback == null) {
            throw new IllegalArgumentException(
                    "Download request and callback are required."
            );
        }

        DownloadTask task = new DownloadTask();

        Future<?> future = executor.submit(() -> {

            Uri savedUri = null;

            try {

                if (!task.isActive()) {
                    return;
                }

                Request httpRequest = new Request.Builder()
                        .url(request.getUrl())
                        .get()
                        .build();

                Call call = client.newCall(httpRequest);

                task.setCall(call);

                if (!task.isActive()) {
                    return;
                }

                try (Response response = call.execute()) {

                    if (response.code() != 200) {
                        throw new IOException(
                                "Server response: HTTP "
                                        + response.code()
                        );
                    }

                    ResponseBody body = response.body();

                    if (body == null) {
                        throw new IOException(
                                "The server returned an empty response."
                        );
                    }

                    long contentLength = body.contentLength();

                    if (contentLength > MAX_DOWNLOAD_SIZE) {
                        throw new IOException(
                                "Audio file exceeds the 200 MB limit."
                        );
                    }

                    String mimeType = body.contentType() == null
                            ? null
                            : body.contentType().type()
                            + "/" + body.contentType().subtype();

                    if (!AudioFormatPolicy.isSupportedMimeType(mimeType)) {
                        throw new IOException(
                                "Unsupported audio format. Supported formats: "
                                        + "MP3, M4A, AAC, FLAC, OGG, OPUS and WAV."
                        );
                    }

                    String fileName = getFileName(
                            response.header("Content-Disposition"),
                            request.getUrl(),
                            mimeType
                    );

                    if (!task.isActive()) {
                        return;
                    }

                    savedUri = AudioMediaStoreSaver.save(
                            context,
                            body.byteStream(),
                            fileName,
                            mimeType,
                            contentLength,
                            percentage -> mainHandler.post(() -> {

                                if (task.isActive()) {
                                    callback.onProgress(percentage);
                                }
                            })
                    );

                    if (savedUri == null) {
                        throw new IOException(
                                "Could not save the audio file."
                        );
                    }

                    // Register the saved file before checking cancellation.
                    // If cancellation already happened, this deletes it.
                    if (!task.setSavedUri(savedUri)) {
                        return;
                    }

                    Uri completedUri = savedUri;

                    mainHandler.post(() ->
                            task.deliverSuccess(
                                    completedUri,
                                    callback
                            )
                    );
                }

            } catch (Exception e) {

                if (savedUri != null) {
                    task.setSavedUri(savedUri);
                }

                if (task.isCancelled()) {
                    return;
                }

                String message = e.getMessage() == null
                        ? "Audio download failed."
                        : e.getMessage();

                mainHandler.post(() ->
                        task.deliverError(message, callback)
                );
            }
        });

        task.setFuture(future);

        return task;
    }

    private String getFileName(
            String contentDisposition,
            String url,
            String mimeType
    ) {

        String fileName = extractServerFileName(
                contentDisposition
        );

        if (fileName == null || fileName.trim().isEmpty()) {
            fileName = Uri.parse(url).getLastPathSegment();
        }

        String extension = AudioFormatPolicy.getExtension(
                mimeType
        );

        if (fileName == null || fileName.trim().isEmpty()) {
            return "LCPlayer_Audio" + extension;
        }

        fileName = fileName.trim();

        int slashIndex = Math.max(
                fileName.lastIndexOf('/'),
                fileName.lastIndexOf('\\')
        );

        if (slashIndex >= 0) {
            fileName = fileName.substring(slashIndex + 1);
        }

        int dotIndex = fileName.lastIndexOf('.');

        if (dotIndex > 0) {
            fileName = fileName.substring(0, dotIndex);
        }

        if (fileName.isEmpty()) {
            fileName = "LCPlayer_Audio";
        }

        return fileName + extension;
    }

    private String extractServerFileName(String header) {

        if (header == null || header.trim().isEmpty()) {
            return null;
        }

        try {

            Pattern encodedPattern = Pattern.compile(
                    "filename\\*\\s*=\\s*UTF-8''([^;]+)",
                    Pattern.CASE_INSENSITIVE
            );

            Matcher encodedMatcher =
                    encodedPattern.matcher(header);

            if (encodedMatcher.find()) {

                String encoded = encodedMatcher.group(1).trim();

                if (encoded.startsWith("\"")
                        && encoded.endsWith("\"")) {
                    encoded = encoded.substring(
                            1,
                            encoded.length() - 1
                    );
                }

                return URLDecoder.decode(
                        encoded.replace("+", "%2B"),
                        StandardCharsets.UTF_8.name()
                );
            }

            Pattern normalPattern = Pattern.compile(
                    "filename\\s*=\\s*\"?([^\";]+)\"?",
                    Pattern.CASE_INSENSITIVE
            );

            Matcher normalMatcher =
                    normalPattern.matcher(header);

            if (normalMatcher.find()) {
                return normalMatcher.group(1).trim();
            }

        } catch (Exception ignored) {
            return null;
        }

        return null;
    }

    private void deleteSavedFile(Uri uri) {

        if (uri == null) {
            return;
        }

        try {
            context.getContentResolver().delete(
                    uri,
                    null,
                    null
            );
        } catch (Exception ignored) {
            // Best-effort cleanup.
        }
    }

    private final class DownloadTask implements DownloadHandle {

        private final Object lock = new Object();

        private volatile boolean cancelled;
        private boolean completed;

        private Call call;
        private Future<?> future;
        private Uri savedUri;

        boolean isActive() {

            synchronized (lock) {
                return !cancelled && !completed;
            }
        }

        boolean setSavedUri(Uri uri) {

            synchronized (lock) {

                if (cancelled || completed) {
                    deleteSavedFile(uri);
                    return false;
                }

                savedUri = uri;
                return true;
            }
        }

        void setCall(Call call) {

            synchronized (lock) {

                this.call = call;

                if (cancelled || completed) {
                    call.cancel();
                }
            }
        }

        void setFuture(Future<?> future) {

            synchronized (lock) {

                this.future = future;

                if (cancelled || completed) {
                    future.cancel(true);
                }
            }
        }

        void deliverSuccess(
                Uri uri,
                DownloadCallback callback
        ) {

            synchronized (lock) {

                if (cancelled || completed) {
                    deleteSavedFile(uri);
                    return;
                }

                completed = true;

                // Ownership transfers to the completed download.
                savedUri = null;
            }

            callback.onSuccess(uri);
        }

        void deliverError(
                String message,
                DownloadCallback callback
        ) {

            synchronized (lock) {

                if (cancelled || completed) {
                    return;
                }

                completed = true;
            }

            callback.onError(message);
        }

        @Override
        public void cancel() {

            Call currentCall;
            Future<?> currentFuture;
            Uri currentUri;

            synchronized (lock) {

                if (cancelled || completed) {
                    return;
                }

                cancelled = true;

                currentCall = call;
                currentFuture = future;
                currentUri = savedUri;

                savedUri = null;
            }

            if (currentCall != null) {
                currentCall.cancel();
            }

            if (currentFuture != null) {
                currentFuture.cancel(true);
            }

            deleteSavedFile(currentUri);
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }
}
