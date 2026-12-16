
package com.lcplayer.music.data.download;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VideoApiTransfer {

    public interface Callback {
        void onProgress(int percentage);
        void onSuccess(Uri videoUri);
        void onError(String message);
    }

    public interface TransferHandle {
        void cancel();
        boolean isCancelled();
    }

    private static final long MAX_VIDEO_SIZE = 2L * 1024L * 1024L * 1024L;

    private final Context context;
    private final ExecutorService executor;
    private final Handler mainHandler;

    public VideoApiTransfer(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        this.context = context.getApplicationContext();
        this.executor = Executors.newCachedThreadPool();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public TransferHandle download(
            VideoApiResponse response,
            Callback callback
    ) {
        if (response == null || callback == null) {
            throw new IllegalArgumentException(
                    "Response and callback are required."
            );
        }

        TransferTask task = new TransferTask(response, callback);
        task.start();

        return task;
    }

    private final class TransferTask implements TransferHandle {

        private final VideoApiResponse response;
        private final Callback callback;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final AtomicBoolean completed = new AtomicBoolean(false);

        private volatile HttpURLConnection connection;
        private volatile Future<?> future;
        private volatile Uri pendingUri;

        TransferTask(VideoApiResponse response, Callback callback) {
            this.response = response;
            this.callback = callback;
        }

        void start() {
            future = executor.submit(this::performDownload);
        }

        private void performDownload() {

            OutputStream output = null;
            InputStream input = null;
            Uri savedUri = null;

            try {
                if (!response.hasValidDownloadUrl()) {
                    throw new IOException("Invalid video download URL.");
                }

                String mimeType = normalizeMimeType(response.getMimeType());

                if (!isSupportedVideoMimeType(mimeType)) {
                    throw new IOException("Unsupported video format.");
                }

                URL url = new URL(response.getDownloadUrl());

                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("GET");

                connection.connect();

                checkCancelled();

                int status = connection.getResponseCode();

                if (status != HttpURLConnection.HTTP_OK) {
                    throw new IOException(
                            "Server returned HTTP " + status
                    );
                }

                long contentLength = connection.getContentLengthLong();

                if (contentLength > MAX_VIDEO_SIZE) {
                    throw new IOException("Video exceeds the 2 GB limit.");
                }

                String serverMime = connection.getContentType();

                if (serverMime != null) {
                    String normalizedServerMime =
                            normalizeMimeType(serverMime);

                    if (!isSupportedVideoMimeType(normalizedServerMime)) {
                        throw new IOException(
                                "Server returned an unsupported video format."
                        );
                    }

                    mimeType = normalizedServerMime;
                }

                String fileName = createFileName(
                        response.getFileName(),
                        mimeType
                );

                ContentValues values = new ContentValues();
                values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Video.Media.MIME_TYPE, mimeType);
                values.put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_MOVIES + "/LCPlayer"
                );

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.put(
                            MediaStore.Video.Media.IS_PENDING,
                            1
                    );
                }

                Uri collection =
                        MediaStore.Video.Media.getContentUri(
                                MediaStore.VOLUME_EXTERNAL_PRIMARY
                        );

                pendingUri = context.getContentResolver().insert(
                        collection,
                        values
                );

                if (pendingUri == null) {
                    throw new IOException(
                            "Could not create the video file."
                    );
                }

                output = context.getContentResolver()
                        .openOutputStream(pendingUri, "w");

                if (output == null) {
                    throw new IOException(
                            "Could not open the video file."
                    );
                }

                input = new BufferedInputStream(
                        connection.getInputStream()
                );

                byte[] buffer = new byte[64 * 1024];
                long totalBytes = 0;
                int bytesRead;
                int lastProgress = -1;

                while ((bytesRead = input.read(buffer)) != -1) {

                    checkCancelled();

                    totalBytes += bytesRead;

                    if (totalBytes > MAX_VIDEO_SIZE) {
                        throw new IOException(
                                "Video exceeds the 2 GB limit."
                        );
                    }

                    output.write(buffer, 0, bytesRead);

                    if (contentLength > 0) {
                        int progress = (int) Math.min(
                                99,
                                (totalBytes * 100L) / contentLength
                        );

                        if (progress != lastProgress) {
                            lastProgress = progress;
                            notifyProgress(progress);
                        }
                    }
                }

                output.flush();

                checkCancelled();

                input.close();
                input = null;

                output.close();
                output = null;

                if (contentLength > 0 && totalBytes != contentLength) {
                    throw new IOException("Video download was incomplete.");
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues completedValues = new ContentValues();
                    completedValues.put(
                            MediaStore.Video.Media.IS_PENDING,
                            0
                    );

                    int updated = context.getContentResolver().update(
                            pendingUri,
                            completedValues,
                            null,
                            null
                    );

                    if (updated <= 0) {
                        throw new IOException(
                                "Could not finalize the video file."
                        );
                    }
                }

                savedUri = pendingUri;
                pendingUri = null;

                checkCancelled();

                if (completed.compareAndSet(false, true)) {
                    Uri result = savedUri;
                    mainHandler.post(() -> callback.onSuccess(result));
                } else {
                    deleteFile(savedUri);
                }

            } catch (Exception e) {

                if (savedUri != null) {
                    deleteFile(savedUri);
                }

                if (!cancelled.get()
                        && completed.compareAndSet(false, true)) {

                    String message = e.getMessage();

                    mainHandler.post(() -> callback.onError(
                            message == null
                                    ? "Video download failed."
                                    : message
                    ));
                }

            } finally {

                closeQuietly(input);
                closeQuietly(output);

                if (pendingUri != null) {
                    deleteFile(pendingUri);
                    pendingUri = null;
                }

                HttpURLConnection current = connection;

                if (current != null) {
                    current.disconnect();
                }
            }
        }

        private void notifyProgress(int percentage) {
            if (cancelled.get() || completed.get()) {
                return;
            }

            mainHandler.post(() -> {
                if (!cancelled.get() && !completed.get()) {
                    callback.onProgress(percentage);
                }
            });
        }

        private void checkCancelled() throws IOException {
            if (cancelled.get()
                    || Thread.currentThread().isInterrupted()) {
                throw new IOException("Download cancelled.");
            }
        }

        @Override
        public void cancel() {
            if (!cancelled.compareAndSet(false, true)) {
                return;
            }

            HttpURLConnection current = connection;

            if (current != null) {
                current.disconnect();
            }

            Future<?> currentFuture = future;

            if (currentFuture != null) {
                currentFuture.cancel(true);
            }

            Uri currentUri = pendingUri;

            if (currentUri != null) {
                deleteFile(currentUri);
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private void deleteFile(Uri uri) {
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
        }
    }

    private static String normalizeMimeType(String mimeType) {
        if (mimeType == null) {
            return "";
        }

        int separator = mimeType.indexOf(';');

        if (separator >= 0) {
            mimeType = mimeType.substring(0, separator);
        }

        return mimeType.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isSupportedVideoMimeType(String mimeType) {
        return mimeType.equals("video/mp4")
                || mimeType.equals("video/webm")
                || mimeType.equals("video/3gpp")
                || mimeType.equals("video/quicktime")
                || mimeType.equals("video/x-matroska")
                || mimeType.equals("video/x-msvideo")
                || mimeType.equals("video/mpeg");
    }

    private static String createFileName(
            String requestedName,
            String mimeType
    ) {
        String name = requestedName == null
                ? ""
                : requestedName.trim();

        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");

        if (name.isEmpty()) {
            name = "LCPlayer_Video";
        }

        if (!name.toLowerCase(Locale.ROOT).endsWith(extensionFor(mimeType))) {
            name += extensionFor(mimeType);
        }

        if (name.length() > 150) {
            name = name.substring(0, 140) + extensionFor(mimeType);
        }

        return name;
    }

    private static String extensionFor(String mimeType) {
        switch (mimeType) {
            case "video/webm":
                return ".webm";
            case "video/3gpp":
                return ".3gp";
            case "video/quicktime":
                return ".mov";
            case "video/x-matroska":
                return ".mkv";
            case "video/x-msvideo":
                return ".avi";
            case "video/mpeg":
                return ".mpeg";
            default:
                return ".mp4";
        }
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }

        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }
}
