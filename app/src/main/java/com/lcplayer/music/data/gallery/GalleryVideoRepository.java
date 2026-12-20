
package com.lcplayer.music.data.gallery;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.util.Log;

public final class GalleryVideoRepository {

    private final ContentResolver contentResolver;
    private final Context appContext;

    public GalleryVideoRepository(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        appContext = context.getApplicationContext();
        contentResolver = appContext.getContentResolver();
    }

    public List<GalleryVideo> getVideos() {

        List<GalleryVideo> result = new ArrayList<>();

        Set<String> volumes = getVolumes();

        Log.d("LC_GALLERY_DEBUG",
                "External volumes: " + volumes);

        for (String volume : volumes) {

            Uri collection =
                    MediaStore.Video.Media.getContentUri(volume);

            List<GalleryVideo> volumeVideos =
                    queryVideos(collection, null, null);

            Log.d("LC_GALLERY_DEBUG",
                    "Volume: " + volume
                            + ", videos found: " + volumeVideos.size());

            result.addAll(volumeVideos);
        }

        Log.d("LC_GALLERY_DEBUG",
                "TOTAL VIDEOS FOUND: " + result.size());

        return result;
    }

    public List<GalleryVideo> getVideosByFolderId(String folderId) {

        if (folderId == null || folderId.trim().isEmpty()) {
            return new ArrayList<>();
        }

        String[] parts = folderId.split(":", 3);

        if (parts.length == 3
                && ("bucket".equals(parts[0])
                || "path".equals(parts[0]))) {

            String volume = Uri.decode(parts[1]);
            String value = Uri.decode(parts[2]);

            Uri collection = MediaStore.Video.Media.getContentUri(volume);

            if ("bucket".equals(parts[0])) {
                return queryVideos(
                        collection,
                        MediaStore.Video.Media.BUCKET_ID + " = ?",
                        new String[]{value}
                );
            }

            return queryVideos(
                    collection,
                    MediaStore.MediaColumns.RELATIVE_PATH + " = ?",
                    new String[]{value}
            );
        }

        // Backward compatibility with previously generated folder IDs.
        List<GalleryVideo> result = new ArrayList<>();

        for (String volume : getVolumes()) {
            result.addAll(queryVideos(
                    MediaStore.Video.Media.getContentUri(volume),
                    MediaStore.Video.Media.BUCKET_ID + " = ?",
                    new String[]{folderId}
            ));
        }

        return result;
    }

    public List<GalleryVideoFolder> getVideoFolders() {

        Map<String, GalleryVideoFolder> folders =
                new LinkedHashMap<>();

        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.BUCKET_ID,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH
        };

        String sortOrder =
                MediaStore.Video.Media.DATE_ADDED + " DESC";

        for (String volume : getVolumes()) {

            Uri collection =
                    MediaStore.Video.Media.getContentUri(volume);

            try (Cursor cursor = contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    sortOrder
            )) {

                if (cursor == null) {
                    continue;
                }

                Log.d(
                        "LC_GALLERY_DEBUG",
                        "MediaStore video rows on " + volume
                                + ": " + cursor.getCount()
                );

                int idColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Video.Media._ID
                );

                int bucketIdColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Video.Media.BUCKET_ID
                );

                int bucketNameColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Video.Media.BUCKET_DISPLAY_NAME
                );

                int pathColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.MediaColumns.RELATIVE_PATH
                );

                Log.d("LC_GALLERY_DEBUG",
                        "Scanning video folders on volume: " + volume);

                while (cursor.moveToNext()) {

                    long videoId = cursor.getLong(idColumn);

                    String bucketId =
                            cursor.getString(bucketIdColumn);

                    String bucketName =
                            cursor.getString(bucketNameColumn);

                    String relativePath =
                            cursor.getString(pathColumn);

                    String folderId;
                    String folderName;

                    if (bucketId != null && !bucketId.trim().isEmpty()) {

                        folderId = "bucket:"
                                + Uri.encode(volume)
                                + ":"
                                + Uri.encode(bucketId);

                        folderName = bucketName;

                    } else if (relativePath != null
                            && !relativePath.trim().isEmpty()) {

                        folderId = "path:"
                                + Uri.encode(volume)
                                + ":"
                                + Uri.encode(relativePath);

                        folderName = getFolderName(relativePath);

                    } else {
                        folderId = "path:"
                                + Uri.encode(volume)
                                + ":"
                                + Uri.encode("Unknown folder");

                        folderName = "Unknown folder";
                    }

                    if (folderName == null
                            || folderName.trim().isEmpty()) {
                        folderName = getFolderName(relativePath);
                    }

                    if (folderName == null
                            || folderName.trim().isEmpty()) {
                        folderName = "Unknown folder";
                    }

                    Uri videoUri = Uri.withAppendedPath(
                            collection,
                            String.valueOf(videoId)
                    );

                    GalleryVideoFolder existing =
                            folders.get(folderId);

                    if (existing == null) {

                        folders.put(
                                folderId,
                                new GalleryVideoFolder(
                                        folderId,
                                        folderName,
                                        1,
                                        videoUri
                                )
                        );

                    } else {

                        folders.put(
                                folderId,
                                new GalleryVideoFolder(
                                        folderId,
                                        existing.getName(),
                                        existing.getVideoCount() + 1,
                                        existing.getCoverUri()
                                )
                        );
                    }
                }

            } catch (SecurityException e) {
                Log.e(
                        "LC_GALLERY_DEBUG",
                        "Video folder query permission error: " + volume,
                        e
                );
            }
        }

        Log.d("LC_GALLERY_DEBUG",
                "TOTAL VIDEO FOLDERS FOUND: " + folders.size());


        return new ArrayList<>(folders.values());
    }

    private List<GalleryVideo> queryVideos(
            Uri collection,
            String selection,
            String[] selectionArgs
    ) {

        List<GalleryVideo> videos = new ArrayList<>();

        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATE_ADDED
        };

        String sortOrder =
                MediaStore.Video.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
        )) {

            if (cursor == null) {
                return videos;
            }

            int idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media._ID
            );

            int nameColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.DISPLAY_NAME
            );

            int durationColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.DURATION
            );

            int dateAddedColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.DATE_ADDED
            );

            while (cursor.moveToNext()) {

                long id = cursor.getLong(idColumn);

                String displayName =
                        cursor.getString(nameColumn);

                long duration =
                        cursor.getLong(durationColumn);

                long dateAdded =
                        cursor.getLong(dateAddedColumn);

                Uri videoUri = Uri.withAppendedPath(
                        collection,
                        String.valueOf(id)
                );

                videos.add(new GalleryVideo(
                        id,
                        videoUri,
                        displayName,
                        duration,
                        dateAdded
                ));
            }

        } catch (SecurityException ignored) {
            // Permission may have been revoked during the query.
        }

        return videos;
    }

    private Set<String> getVolumes() {
        return MediaStore.getExternalVolumeNames(appContext);
    }

    private String getFolderName(String relativePath) {

        if (relativePath == null || relativePath.trim().isEmpty()) {
            return "Unknown folder";
        }

        String path = relativePath;

        while (path.endsWith("/") && !path.isEmpty()) {
            path = path.substring(0, path.length() - 1);
        }

        int separator = path.lastIndexOf('/');

        if (separator >= 0) {
            path = path.substring(separator + 1);
        }

        return path.isEmpty() ? "Unknown folder" : path;
    }
}
