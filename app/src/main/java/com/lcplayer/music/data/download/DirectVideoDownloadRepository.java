
package com.lcplayer.music.data.download;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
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

import java.net.SocketTimeoutException;

public final class DirectVideoDownloadRepository
        implements VideoDownloadProvider {

    private static final long MAX_VIDEO_SIZE =
            2L * 1024L * 1024L * 1024L;

    private static final int MAX_REDIRECTS = 5;

    private static final String RELATIVE_PATH =
            Environment.DIRECTORY_MOVIES + "/LCPlayer";

    private static final ExecutorService EXECUTOR =
            Executors.newFixedThreadPool(2);

    private final Context context;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    public DirectVideoDownloadRepository(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        this.context = context.getApplicationContext();
    }

    @Override
    public VideoDownloadProvider.DownloadHandle download(
            VideoDownloadRequest request,
            VideoDownloadProvider.DownloadCallback callback
    ) {
        if (request == null || callback == null) {
            throw new IllegalArgumentException(
                    "Request and callback are required."
            );
        }

        DownloadTask task = new DownloadTask(request, callback);
        task.start();

        return task;
    }

    private final class DownloadTask
            implements VideoDownloadProvider.DownloadHandle {

        private final VideoDownloadRequest request;
        private final DownloadCallback callback;

        private final AtomicBoolean cancelled =
                new AtomicBoolean(false);

        private final AtomicBoolean completed =
                new AtomicBoolean(false);

        private final Object stateLock = new Object();

        private volatile HttpURLConnection connection;
        private volatile Future<?> future;

        DownloadTask(
                VideoDownloadRequest request,
                DownloadCallback callback
        ) {
            this.request = request;
            this.callback = callback;
        }

        void start() {
            future = EXECUTOR.submit(this::performDownload);
        }

        private void performDownload() {

            Uri outputUri = null;

            try {
                HttpURLConnection currentConnection =
                        openConnection(request.getUrl());

                connection = currentConnection;

                checkCancelled();

                long contentLength =
                        currentConnection.getContentLengthLong();

                if (contentLength > MAX_VIDEO_SIZE) {
                    throw new IOException(
                            "Video exceeds the 2 GB limit."
                    );
                }
                // Tell the UI to use indeterminate progress
                // when the server does not provide a valid file size.
                if (contentLength <= 0) {
                    notifyProgress(-1);
                }

                String responseContentType = currentConnection.getContentType();

                if (responseContentType != null
                        && responseContentType.toLowerCase(Locale.ROOT)
                        .contains("text/html")) {
                    throw new IOException(
                            "The server returned an HTML page instead of a video file."
                    );
                }

                String mimeType = normalizeMimeType(responseContentType);

                if (!isSupportedMimeType(mimeType)) {
                    throw new IOException(
                            "Unsupported video format: " + mimeType
                    );
                }

                String contentDisposition =
                        currentConnection.getHeaderField("Content-Disposition");

                String fileName = createFileName(
                        getFileNameFromContentDisposition(contentDisposition,
                                currentConnection.getURL().getPath()),
                        mimeType
                );

                fileName = getUniqueFileName(fileName);

                ContentValues values = new ContentValues();

                values.put(
                        MediaStore.Video.Media.DISPLAY_NAME,
                        fileName
                );

                values.put(
                        MediaStore.Video.Media.MIME_TYPE,
                        mimeType
                );

                values.put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        RELATIVE_PATH
                );

                values.put(
                        MediaStore.Video.Media.IS_PENDING,
                        1
                );

                Uri collection =
                        MediaStore.Video.Media.getContentUri(
                                MediaStore.VOLUME_EXTERNAL_PRIMARY
                        );

                outputUri = context.getContentResolver().insert(
                        collection,
                        values
                );

                if (outputUri == null) {
                    throw new IOException(
                            "Could not create video file."
                    );
                }

                checkCancelled();

                try (
                        BufferedInputStream input = new BufferedInputStream(
                                currentConnection.getInputStream()
                        );

                        OutputStream output =
                                context.getContentResolver()
                                        .openOutputStream(outputUri, "w")
                ) {

                    if (output == null) {
                        throw new IOException(
                                "Could not open video file."
                        );
                    }
                    input.mark(512);

                    byte[] header = new byte[512];
                    int headerLength = input.read(header);

                    input.reset();

                    if (looksLikeHtml(header, headerLength)) {
                        throw new IOException(
                                "The server returned an HTML page instead of a video file."
                        );
                    }

                    if (!isValidVideoSignature(header, headerLength, mimeType)) {
                        throw new IOException(
                                "The downloaded file is not a valid "
                                        + mimeType + " video."
                        );
                    }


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
                                    totalBytes * 100L / contentLength
                            );

                            if (progress != lastProgress) {
                                lastProgress = progress;
                                notifyProgress(progress);
                            }
                        }
                    }

                    output.flush();

                    if (contentLength > 0
                            && totalBytes != contentLength) {
                        throw new IOException(
                                "Video download was incomplete."
                        );
                    }

                    if (totalBytes < 12) {
                        throw new IOException(
                                "The downloaded video is too small or incomplete."
                        );
                    }
                }

                synchronized (stateLock) {

                    checkCancelled();

                    ContentValues completedValues =
                            new ContentValues();

                    completedValues.put(
                            MediaStore.Video.Media.IS_PENDING,
                            0
                    );

                    int updated = context.getContentResolver().update(
                            outputUri,
                            completedValues,
                            null,
                            null
                    );

                    if (updated <= 0) {
                        throw new IOException(
                                "Could not finalize video file."
                        );
                    }

                    if (!completed.compareAndSet(false, true)) {
                        throw new IOException(
                                "Download was already completed."
                        );
                    }
                }

                Uri result = outputUri;

                mainHandler.post(
                        () -> callback.onSuccess(result)
                );

                notifyProgress(100);

            } catch (Exception e) {

            // Remove the incomplete video from MediaStore.
            if (outputUri != null) {
                deleteFile(outputUri);
            }

            if (!cancelled.get()
                    && completed.compareAndSet(false, true)) {

                String message;



                if (e instanceof SocketTimeoutException) {

                    message = "Connection timed out. Please check your internet and try again.";

                } else if (e instanceof java.io.IOException
                        && isStorageError(e)) {

                    message = "Not enough storage space. Free up some space and try again.";

                } else if (e instanceof java.net.SocketException
                        || e instanceof java.io.EOFException) {

                    message = "Connection was interrupted. Please check your internet and try again.";

                } else if (e.getMessage() != null
                        && e.getMessage().toLowerCase(Locale.ROOT)
                        .contains("incomplete")) {

                    message = "Video download was interrupted or incomplete. Please try again.";

                } else if (e.getMessage() != null) {

                    message = e.getMessage();

                } else {

                    message = "Video download failed. Please try again.";
                }


                String errorMessage = message;

                mainHandler.post(() ->
                        callback.onError(errorMessage)
                );
            }

        }  finally {

                HttpURLConnection current = connection;

                if (current != null) {
                    current.disconnect();
                }

                connection = null;
            }
        }



        private boolean isStorageError(Exception e) {
            if (e == null || e.getMessage() == null) {
                return false;
            }

            String message = e.getMessage().toLowerCase(Locale.ROOT);

            return message.contains("no space left")
                    || message.contains("enospc")
                    || message.contains("disk full")
                    || message.contains("not enough space")
                    || message.contains("storage full");
        }


        private HttpURLConnection openConnection(String address)
                throws IOException {

            URL currentUrl = new URL(address);

            for (int redirects = 0;
                 redirects <= MAX_REDIRECTS;
                 redirects++) {

                checkCancelled();

                if (!"https".equalsIgnoreCase(
                        currentUrl.getProtocol())) {
                    throw new IOException(
                            "Only HTTPS video URLs are supported."
                    );
                }

                HttpURLConnection current =
                        (HttpURLConnection) currentUrl.openConnection();

                current.setConnectTimeout(20000);
                current.setReadTimeout(60000);
                current.setInstanceFollowRedirects(false);
                current.setRequestMethod("GET");

                current.setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) "
                                + "AppleWebKit/537.36 "
                                + "(KHTML, like Gecko) "
                                + "Chrome/131.0.0.0 Mobile Safari/537.36"
                );

                current.setRequestProperty(
                        "Accept",
                        "video/mp4,video/*,application/octet-stream,*/*"
                );

                current.setRequestProperty(
                        "Accept-Encoding",
                        "identity"
                );

                connection = current;
                current.connect();

                int status = current.getResponseCode();

                if (status == HttpURLConnection.HTTP_OK) {
                    return current;
                }

                if (status == 301
                        || status == 302
                        || status == 303
                        || status == 307
                        || status == 308) {

                    String location =
                            current.getHeaderField("Location");

                    current.disconnect();
                    connection = null;

                    if (location == null || location.trim().isEmpty()) {
                        throw new IOException(
                                "Redirect did not provide a destination."
                        );
                    }

                    if (redirects == MAX_REDIRECTS) {
                        throw new IOException(
                                "Too many redirects."
                        );
                    }

                    currentUrl = new URL(currentUrl, location);
                    continue;
                }

                current.disconnect();
                connection = null;

                throw new IOException(
                        "Server returned HTTP " + status
                );
            }

            throw new IOException("Unable to connect to video server.");
        }

        private void notifyProgress(int percentage) {

            if (cancelled.get() || completed.get()) {
                return;
            }

            mainHandler.post(() -> {

                if (!cancelled.get()) {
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

            synchronized (stateLock) {

                if (completed.get()) {
                    return;
                }

                if (!cancelled.compareAndSet(false, true)) {
                    return;
                }
            }

            HttpURLConnection current = connection;

            if (current != null) {
                current.disconnect();
            }

            Future<?> currentFuture = future;

            if (currentFuture != null) {
                currentFuture.cancel(true);
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private static boolean isValidVideoSignature(
            byte[] header,
            int length,
            String mimeType
    ) {
        if (header == null || length < 4) {
            return false;
        }




        // MP4, MOV and 3GP
        if (mimeType.equals("video/mp4")
                || mimeType.equals("video/quicktime")
                || mimeType.equals("video/3gpp")) {

            if (length < 12) {
                return false;
            }

            for (int i = 4; i <= length - 4; i++) {

                if (header[i] == 'f'
                        && header[i + 1] == 't'
                        && header[i + 2] == 'y'
                        && header[i + 3] == 'p') {

                    long boxSize =
                            ((header[i - 4] & 0xFFL) << 24)
                                    | ((header[i - 3] & 0xFFL) << 16)
                                    | ((header[i - 2] & 0xFFL) << 8)
                                    | (header[i - 1] & 0xFFL);

                    return boxSize >= 16;
                }
            }

            return false;
        }


        // WebM and Matroska
        if (mimeType.equals("video/webm")
                || mimeType.equals("video/x-matroska")) {

            return (header[0] & 0xFF) == 0x1A
                    && (header[1] & 0xFF) == 0x45
                    && (header[2] & 0xFF) == 0xDF
                    && (header[3] & 0xFF) == 0xA3;
        }

        // AVI
        if (mimeType.equals("video/x-msvideo")) {
            return length >= 12
                    && header[0] == 'R'
                    && header[1] == 'I'
                    && header[2] == 'F'
                    && header[3] == 'F'
                    && header[8] == 'A'
                    && header[9] == 'V'
                    && header[10] == 'I';
        }

        // MPEG
        if (mimeType.equals("video/mpeg")) {
            return (header[0] & 0xFF) == 0x00
                    && (header[1] & 0xFF) == 0x00
                    && (header[2] & 0xFF) == 0x01;
        }

        return false;
    }

    private static boolean looksLikeHtml(byte[] data, int length) {

        if (data == null || length <= 0) {
            return false;
        }

        String header = new String(
                data,
                0,
                length,
                java.nio.charset.StandardCharsets.UTF_8
        ).trim().toLowerCase(Locale.ROOT);

        // Handle an optional UTF-8 BOM.
        if (header.startsWith("\uFEFF")) {
            header = header.substring(1).trim();
        }

        return header.startsWith("<!doctype html")
                || header.startsWith("<html")
                || header.startsWith("<head")
                || header.startsWith("<body")
                || header.startsWith("<?xml");
    }

    private static String getFileNameFromContentDisposition(
            String contentDisposition,
            String fallbackPath
    ) {
        if (contentDisposition != null) {

            // Modern RFC 5987 filename format
            java.util.regex.Matcher extendedMatcher =
                    java.util.regex.Pattern.compile(
                            "filename\\*\\s*=\\s*UTF-8''([^;]+)",
                            java.util.regex.Pattern.CASE_INSENSITIVE
                    ).matcher(contentDisposition);

            if (extendedMatcher.find()) {
                String encodedName = extendedMatcher.group(1).trim();

                if (!encodedName.isEmpty()) {
                    String decodedName = Uri.decode(
                            encodedName.replace("+", "%2B")
                    );

                    if (!decodedName.isEmpty()) {
                        return decodedName;
                    }
                }
            }

            // Traditional filename format
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern.compile(
                            "filename\\s*=\\s*\"?([^\";]+)\"?",
                            java.util.regex.Pattern.CASE_INSENSITIVE
                    ).matcher(contentDisposition);

            if (matcher.find()) {
                String fileName = matcher.group(1).trim();

                if (!fileName.isEmpty()) {
                    return fileName;
                }
            }
        }

        return fallbackPath;
    }


    private String getUniqueFileName(String originalName) {

        String name = originalName;

        int dot = originalName.lastIndexOf('.');

        String base = dot > 0
                ? originalName.substring(0, dot)
                : originalName;

        String extension = dot > 0
                ? originalName.substring(dot)
                : "";

        int suffix = 1;

        while (fileExists(name)) {
            name = base + "_" + suffix + extension;
            suffix++;
        }

        return name;
    }

    private boolean fileExists(String fileName) {

        String[] projection = {
                MediaStore.Video.Media._ID
        };

        String selection =
                MediaStore.Video.Media.DISPLAY_NAME + "=? AND "
                        + MediaStore.Video.Media.RELATIVE_PATH + "=?";

        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Video.Media.getContentUri(
                        MediaStore.VOLUME_EXTERNAL_PRIMARY
                ),
                projection,
                selection,
                new String[]{fileName, RELATIVE_PATH},
                null
        )) {

            return cursor != null && cursor.moveToFirst();

        } catch (Exception ignored) {
            return false;
        }
    }

    private void deleteFile(Uri uri) {

        if (uri == null) {
            return;
        }

        try {
            int deleted = context.getContentResolver().delete(
                    uri,
                    null,
                    null
            );

            if (deleted <= 0) {
                android.util.Log.e(
                        "DirectVideoDownload",
                        "Could not delete incomplete video: " + uri
                );
            }

        } catch (Exception e) {

            android.util.Log.e(
                    "DirectVideoDownload",
                    "Failed to delete incomplete video.",
                    e
            );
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

    private static boolean isSupportedMimeType(String mimeType) {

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
                : requestedName.substring(
                requestedName.lastIndexOf('/') + 1
        );

        name = name.replaceAll(
                "[\\\\/:*?\"<>|\\p{Cntrl}]",
                "_"
        ).trim();

        if (name.isEmpty()) {
            name = "LCPlayer_Video";
        }

        String extension = extensionFor(mimeType);

        if (!name.toLowerCase(Locale.ROOT).endsWith(extension)) {
            name += extension;
        }

        if (name.length() > 150) {
            name = name.substring(0, 140) + extension;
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
}
