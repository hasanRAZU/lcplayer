
package com.lcplayer.music.data.remote.drive;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.OutputStream;

public final class DriveDownloadManager {

    private static final String DOWNLOAD_FOLDER =
            Environment.DIRECTORY_MUSIC + "/LCPlayer";

    private final Context context;
    private final GoogleDriveRepository repository;
    private final DriveDownloadStore downloadStore;

    public interface DownloadProgressListener {
        // Percentage: 0-100, or -1 when total size is unknown.
        void onProgress(int percentage);
    }

    public DriveDownloadManager(Context context) {
        this.context = context.getApplicationContext();
        this.repository = new GoogleDriveRepository();
        this.downloadStore = new DriveDownloadStore(context);
    }

    public Uri download(
            DriveFile file,
            DownloadProgressListener progressListener,
            DriveApiClient.DownloadHandle downloadHandle
    ) throws IOException {

        if (file == null || !file.isAudio()) {
            throw new IOException("Invalid audio file.");
        }

        if (downloadHandle == null) {
            throw new IOException("Download handle is unavailable.");
        }

        if (downloadHandle.isCancelled()) {
            throw new IOException("Download cancelled.");
        }

        ContentResolver resolver = context.getContentResolver();

        ContentValues values = new ContentValues();

        values.put(
                MediaStore.Audio.Media.DISPLAY_NAME,
                sanitizeFileName(file.getName())
        );

        values.put(
                MediaStore.Audio.Media.MIME_TYPE,
                file.getMimeType() != null
                        ? file.getMimeType()
                        : "audio/mpeg"
        );

        values.put(
                MediaStore.Audio.Media.RELATIVE_PATH,
                DOWNLOAD_FOLDER
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Audio.Media.IS_PENDING, 1);
        }

        Uri downloadUri = resolver.insert(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                values
        );

        if (downloadUri == null) {
            throw new IOException(
                    "Unable to create local music file."
            );
        }

        boolean completed = false;

        try {

            if (downloadHandle.isCancelled()) {
                throw new IOException("Download cancelled.");
            }

            OutputStream outputStream =
                    resolver.openOutputStream(downloadUri, "w");

            if (outputStream == null) {
                throw new IOException(
                        "Unable to open local music file."
                );
            }

            try (OutputStream stream = outputStream) {

                repository.downloadFile(
                        file.getId(),
                        stream,
                        (downloadedBytes, totalBytes) -> {

                            if (progressListener != null) {

                                int percentage = -1;

                                if (totalBytes > 0) {
                                    percentage = (int) Math.min(
                                            100,
                                            (downloadedBytes * 100L)
                                                    / totalBytes
                                    );
                                }

                                progressListener.onProgress(percentage);
                            }
                        },
                        downloadHandle
                );
            }

            if (downloadHandle.isCancelled()) {
                throw new IOException("Download cancelled.");
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

                ContentValues completedValues = new ContentValues();

                completedValues.put(
                        MediaStore.Audio.Media.IS_PENDING,
                        0
                );

                int updated = resolver.update(
                        downloadUri,
                        completedValues,
                        null,
                        null
                );

                if (updated <= 0) {
                    throw new IOException(
                            "Unable to finalize downloaded song."
                    );
                }
            }

            if (downloadHandle.isCancelled()) {
                throw new IOException("Download cancelled.");
            }

            downloadStore.save(file.getId(), downloadUri);

            completed = true;

            if (progressListener != null) {
                progressListener.onProgress(100);
            }

            return downloadUri;

        } finally {

            if (!completed) {

                // Remove any incomplete or cancelled local file.
                resolver.delete(downloadUri, null, null);

                // Do not leave an old or invalid mapping.
                downloadStore.remove(file.getId());
            }
        }
    }

    public Uri getDownloadedUri(String driveFileId) {

        Uri localUri = downloadStore.getLocalUri(driveFileId);

        if (localUri == null) {
            return null;
        }

        try (AssetFileDescriptor descriptor =
                     context.getContentResolver()
                             .openAssetFileDescriptor(localUri, "r")) {

            if (descriptor == null) {
                downloadStore.remove(driveFileId);
                return null;
            }

            if (descriptor.getLength() == 0) {
                downloadStore.remove(driveFileId);
                return null;
            }

            return localUri;

        } catch (Exception e) {

            downloadStore.remove(driveFileId);
            return null;
        }
    }

    public boolean isDownloaded(String driveFileId) {
        return getDownloadedUri(driveFileId) != null;
    }

    private String sanitizeFileName(String name) {

        if (name == null || name.trim().isEmpty()) {
            return "Downloaded song.mp3";
        }

        return name.replace("/", "_")
                .replace("\\", "_")
                .trim();
    }
}
