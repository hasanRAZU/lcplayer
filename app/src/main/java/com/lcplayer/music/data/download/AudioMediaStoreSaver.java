package com.lcplayer.music.data.download;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class AudioMediaStoreSaver {

    public interface ProgressListener {
        void onProgress(int percentage);
    }

    private AudioMediaStoreSaver() {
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
            throw new IllegalArgumentException("Context and input stream are required.");
        }

        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("File name is required.");
        }


        if (mimeType == null
                || !mimeType.trim().toLowerCase(java.util.Locale.ROOT)
                .startsWith("audio/")) {
            throw new IllegalArgumentException(
                    "A valid audio MIME type is required."
            );
        }


        ContentResolver resolver = context.getContentResolver();

        ContentValues values = new ContentValues();
        String normalizedMimeType = mimeType
                .toLowerCase(java.util.Locale.ROOT)
                .split(";")[0]
                .trim();

        if (!AudioFormatPolicy.isSupportedMimeType(normalizedMimeType)) {
            throw new IOException("Unsupported audio format.");
        }

        String safeFileName = sanitizeFileName(fileName);

        String expectedExtension =
                AudioFormatPolicy.getExtension(normalizedMimeType);

        int dotIndex = safeFileName.lastIndexOf('.');

        if (dotIndex > 0) {
            safeFileName = safeFileName.substring(0, dotIndex);
        }

        safeFileName += expectedExtension;

        values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeFileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, normalizedMimeType);
        values.put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_MUSIC + "/LCPlayer"
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }

        Uri collection = MediaStore.Audio.Media.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
        );

        Uri savedUri = resolver.insert(collection, values);

        if (savedUri == null) {
            throw new IOException("Unable to create audio file.");
        }

        boolean completed = false;

        try (OutputStream outputStream = resolver.openOutputStream(savedUri, "w")) {

            if (outputStream == null) {
                throw new IOException("Unable to open audio output stream.");
            }

            byte[] buffer = new byte[32 * 1024];
            long copiedBytes = 0;
            int bytesRead;
            int lastReportedProgress = -1;

            while ((bytesRead = inputStream.read(buffer)) != -1) {

                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("Download cancelled.");
                }

                copiedBytes += bytesRead;

                if (copiedBytes > 200L * 1024L * 1024L) {
                    throw new IOException("Audio file exceeds the 200 MB download limit.");
                }

                outputStream.write(buffer, 0, bytesRead);

                if (listener != null && totalBytes > 0) {
                    int percentage = (int) Math.min(
                            99,
                            (copiedBytes * 100L) / totalBytes
                    );

                    if (percentage != lastReportedProgress) {
                        listener.onProgress(percentage);
                        lastReportedProgress = percentage;
                    }
                }
            }

            outputStream.flush();
        } catch (IOException | RuntimeException e) {
            resolver.delete(savedUri, null, null);
            throw e;
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues publishValues = new ContentValues();
                publishValues.put(MediaStore.MediaColumns.IS_PENDING, 0);

                if (resolver.update(savedUri, publishValues, null, null) <= 0) {
                    throw new IOException("Unable to publish audio file.");
                }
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

        String cleaned = fileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("[\\p{Cntrl}]", "_");

        // Remove leading and trailing dots or spaces.
        cleaned = cleaned.replaceAll("^[. ]+|[. ]+$", "");

        if (cleaned.isEmpty()) {
            cleaned = "LCPlayer_Audio";
        }

        // Keep filenames within a reasonable length.
        if (cleaned.length() > 150) {
            cleaned = cleaned.substring(0, 150);
        }

        return cleaned;
    }
}