
package com.lcplayer.music.data.gallery;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class GalleryVideoRepository {

    private static final String TAG = "LC_GALLERY_DEBUG";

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

        for (String volume : getVolumes()) {
            Uri collection = MediaStore.Video.Media.getContentUri(volume);
            result.addAll(queryVideos(collection, null, null));
        }

        return result;
    }

    public List<GalleryVideo> getTrashVideos() {
        List<GalleryVideo> result = new ArrayList<>();

        for (String volume : getVolumes()) {
            Uri collection = MediaStore.Video.Media.getContentUri(volume);

            result.addAll(queryVideos(
                    collection,
                    MediaStore.MediaColumns.IS_TRASHED + " = ?",
                    new String[]{"1"},
                    true
            ));
        }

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

        // Backward compatibility.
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

    // Gallery: personal and social-media video folders.
    public List<GalleryVideoFolder> getVideoFolders() {
        return scanVideoFolders(true);
    }

    // Main Video Player: all remaining video folders.
    public List<GalleryVideoFolder> getGeneralVideoFolders() {
        return scanVideoFolders(false);
    }

    private List<GalleryVideoFolder> scanVideoFolders(boolean personalOnly) {

        Map<String, GalleryVideoFolder> folders = new LinkedHashMap<>();

        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.BUCKET_ID,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH
        };

        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";

        for (String volume : getVolumes()) {

            Uri collection = MediaStore.Video.Media.getContentUri(volume);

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

                while (cursor.moveToNext()) {

                    long videoId = cursor.getLong(idColumn);

                    String bucketId = cursor.getString(bucketIdColumn);
                    String bucketName = cursor.getString(bucketNameColumn);
                    String relativePath = cursor.getString(pathColumn);

                    if (isPersonalVideoFolder(relativePath) != personalOnly) {
                        continue;
                    }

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

                    if (folderName == null || folderName.trim().isEmpty()) {
                        folderName = getFolderName(relativePath);
                    }

                    if (folderName == null || folderName.trim().isEmpty()) {
                        folderName = "Unknown folder";
                    }

                    Uri videoUri = Uri.withAppendedPath(
                            collection,
                            String.valueOf(videoId)
                    );

                    GalleryVideoFolder existing = folders.get(folderId);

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
                Log.e(TAG, "Video folder permission error: " + volume, e);
            }
        }

        Log.d(TAG,
                (personalOnly ? "PERSONAL" : "GENERAL")
                        + " VIDEO FOLDERS: " + folders.size());

        return new ArrayList<>(folders.values());
    }

    private boolean isPersonalVideoFolder(String relativePath) {

        if (relativePath == null) {
            return false;
        }

        String path = relativePath
                .replace('\\', '/')
                .toLowerCase(Locale.ROOT);

        if (path.startsWith("dcim/camera/")) {
            return true;
        }

        if (path.contains("whatsapp")) {
            return true;
        }

        if (path.contains("messenger")) {
            return true;
        }

        return false;
    }

    private List<GalleryVideo> queryVideos(
            Uri collection,
            String selection,
            String[] selectionArgs
    ) {
        return queryVideos(collection, selection, selectionArgs, false);
    }

    private List<GalleryVideo> queryVideos(
            Uri collection,
            String selection,
            String[] selectionArgs,
            boolean includeTrashed
    ) {

        List<GalleryVideo> videos = new ArrayList<>();

        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        };

        Bundle queryArgs = new Bundle();

        if (selection != null) {
            queryArgs.putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    selection
            );
        }

        if (selectionArgs != null) {
            queryArgs.putStringArray(
                    ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    selectionArgs
            );
        }

        queryArgs.putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                new String[]{
                        MediaStore.Video.Media.DATE_ADDED
                }
        );

        queryArgs.putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            queryArgs.putInt(
                    MediaStore.QUERY_ARG_MATCH_TRASHED,
                    includeTrashed
                            ? MediaStore.MATCH_INCLUDE
                            : MediaStore.MATCH_EXCLUDE
            );
        }

        try (Cursor cursor = contentResolver.query(
                collection,
                projection,
                queryArgs,
                null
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

            int folderColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.BUCKET_DISPLAY_NAME
            );

            while (cursor.moveToNext()) {

                long id = cursor.getLong(idColumn);
                String displayName = cursor.getString(nameColumn);
                long duration = cursor.getLong(durationColumn);
                long dateAdded = cursor.getLong(dateAddedColumn);

                String folderName = cursor.getString(folderColumn);

                if (folderName == null || folderName.trim().isEmpty()) {
                    folderName = "Videos";
                }

                Uri videoUri = Uri.withAppendedPath(
                        collection,
                        String.valueOf(id)
                );

                videos.add(new GalleryVideo(
                        id,
                        videoUri,
                        displayName,
                        duration,
                        dateAdded,
                        folderName
                ));
            }

        } catch (SecurityException e) {
            Log.e(TAG, "Video query permission error.", e);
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
