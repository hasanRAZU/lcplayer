
package com.lcplayer.music.data.download;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

public final class VideoMediaStoreSaver {

    public interface ProgressListener {
        void onProgress(int percentage);
    }

    private static final long MAX_VIDEO_SIZE =
            2L * 1024L * 1024L * 1024L;

    private VideoMediaStoreSaver() {
    }

    public static Uri save(
            Context context,
            InputStream inputStream,
            String fileName,
            String mimeType,
            long totalBytes,
            ProgressListener listener
    ) throws IOException {

        if (context == null || inputStream == null) {
            throw new IllegalArgumentException(
                    "Context and input stream are required."
            );
        }

        if (!VideoFormatPolicy.isSupportedMimeType(mimeType)) {
            throw new IOException("Unsupported video format.");
        }

        String normalizedMime = mimeType
                .toLowerCase(Locale.ROOT)
                .split(";")[0]
                .trim();

        String safeName = sanitizeFileName(fileName);

        int dot = safeName.lastIndexOf('.');
        if (dot > 0) {
            safeName = safeName.substring(0, dot);
        }

        safeName += VideoFormatPolicy.getExtension(normalizedMime);

        ContentResolver resolver = context.getContentResolver();

        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, normalizedMime);
        values.put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_MOVIES + "/LCPlayer"
        );
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri collection = MediaStore.Video.Media.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
        );

        Uri savedUri = resolver.insert(collection, values);

        if (savedUri == null) {
            throw new IOException("Unable to create video file.");
        }

        boolean completed = false;

        try {
            try (OutputStream output = resolver.openOutputStream(
                    savedUri, "w")) {

                if (output == null) {
                    throw new IOException(
                            "Unable to open video output stream."
                    );
                }

                byte[] buffer = new byte[64 * 1024];
                long copied = 0;
                int read;
                int lastProgress = -1;

                while ((read = inputStream.read(buffer)) != -1) {

                    if (Thread.currentThread().isInterrupted()) {
                        throw new IOException("Download cancelled.");
                    }

                    copied += read;

                    if (copied > MAX_VIDEO_SIZE) {
                        throw new IOException(
                                "Video exceeds the 2 GB download limit."
                        );
                    }

                    output.write(buffer, 0, read);

                    if (listener != null && totalBytes > 0) {
                        int percentage = (int) Math.min(
                                99,
                                copied * 100L / totalBytes
                        );

                        if (percentage != lastProgress) {
                            listener.onProgress(percentage);
                            lastProgress = percentage;
                        }
                    }
                }

                output.flush();
            }

            ContentValues publish = new ContentValues();
            publish.put(MediaStore.MediaColumns.IS_PENDING, 0);

            if (resolver.update(savedUri, publish, null, null) <= 0) {
                throw new IOException("Unable to publish video file.");
            }

            completed = true;

            if (listener != null) {
                listener.onProgress(100);
            }

            return savedUri;

        } finally {
            if (!completed) {
                resolver.delete(savedUri, null, null);
            }
        }
    }

    private static String sanitizeFileName(String fileName) {

        String cleaned = fileName == null
                ? ""
                : fileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("[\\p{Cntrl}]", "_");

        cleaned = cleaned.replaceAll("^[. ]+|[. ]+$", "");

        if (cleaned.isEmpty()) {
            cleaned = "LCPlayer_Video";
        }

        if (cleaned.length() > 150) {
            cleaned = cleaned.substring(0, 150);
        }

        return cleaned;
    }
}
