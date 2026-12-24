
package com.lcplayer.music.data.gallery;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class GalleryRepository {

    private final ContentResolver contentResolver;
    private final Context appContext;

    public GalleryRepository(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        appContext = context.getApplicationContext();
        contentResolver = appContext.getContentResolver();
    }

    public List<GalleryPhoto> getPhotos() {
        return queryPhotos(false, null, null);
    }

    public List<GalleryPhoto> getTrashPhotos() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return queryPhotos(true, null, null);
        }

        return new ArrayList<>();
    }

    public List<GalleryPhoto> getPhotosByAlbumId(String albumId) {
        if (albumId == null || albumId.trim().isEmpty()) {
            return new ArrayList<>();
        }

        return queryPhotos(
                false,
                MediaStore.Images.Media.BUCKET_ID + " = ?",
                new String[]{albumId}
        );
    }

    private List<GalleryPhoto> queryPhotos(
            boolean includeTrashed,
            String selection,
            String[] selectionArgs
    ) {
        List<GalleryPhoto> photos = new ArrayList<>();

        String[] projection = {
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        };

        String actualSelection = selection;
        String[] actualSelectionArgs = selectionArgs;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {

            String trashCondition =
                    MediaStore.Images.Media.IS_TRASHED + " = ?";

            if (actualSelection == null) {
                actualSelection = trashCondition;
                actualSelectionArgs = new String[]{
                        includeTrashed ? "1" : "0"
                };
            } else {
                actualSelection += " AND " + trashCondition;

                String[] combinedArgs =
                        new String[actualSelectionArgs.length + 1];

                System.arraycopy(
                        actualSelectionArgs,
                        0,
                        combinedArgs,
                        0,
                        actualSelectionArgs.length
                );

                combinedArgs[actualSelectionArgs.length] =
                        includeTrashed ? "1" : "0";

                actualSelectionArgs = combinedArgs;
            }
        }

        Bundle queryArgs = new Bundle();

        if (actualSelection != null) {
            queryArgs.putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    actualSelection
            );
        }

        if (actualSelectionArgs != null) {
            queryArgs.putStringArray(
                    ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    actualSelectionArgs
            );
        }

        queryArgs.putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                new String[]{
                        MediaStore.Images.Media.DATE_ADDED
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

        for (String volume : getVolumes()) {

            Uri collection = MediaStore.Images.Media.getContentUri(volume);

            try (Cursor cursor = contentResolver.query(
                    collection,
                    projection,
                    queryArgs,
                    null
            )) {

                if (cursor == null) {
                    continue;
                }

                int idColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media._ID
                );

                int nameColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media.DISPLAY_NAME
                );

                int dateAddedColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media.DATE_ADDED
                );

                int dateModifiedColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media.DATE_MODIFIED
                );

                int folderColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media.BUCKET_DISPLAY_NAME
                );

                while (cursor.moveToNext()) {

                    long id = cursor.getLong(idColumn);

                    String displayName = cursor.getString(nameColumn);

                    long dateAdded = cursor.getLong(dateAddedColumn);

                    long dateModified = cursor.getLong(dateModifiedColumn);

                    String folderName = cursor.getString(folderColumn);

                    if (folderName == null || folderName.trim().isEmpty()) {
                        folderName = "Pictures";
                    }

                    Uri photoUri = Uri.withAppendedPath(
                            collection,
                            String.valueOf(id)
                    );

                    photos.add(new GalleryPhoto(
                            id,
                            photoUri,
                            displayName,
                            dateAdded,
                            dateModified,
                            folderName
                    ));
                }

            } catch (SecurityException e) {
                // Permission may have been revoked for this volume.
            }
        }

        return photos;
    }

    private Set<String> getVolumes() {
        return MediaStore.getExternalVolumeNames(appContext);
    }

    public void moveToTrash(Uri photoUri) throws Exception {
        if (photoUri == null) {
            throw new IllegalArgumentException("Photo URI is required.");
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            throw new UnsupportedOperationException(
                    "MediaStore trash requires Android 11 or newer."
            );
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.IS_TRASHED, 1);

        contentResolver.update(photoUri, values, null, null);
    }

    public void restoreFromTrash(Uri photoUri) throws Exception {
        if (photoUri == null) {
            throw new IllegalArgumentException("Photo URI is required.");
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            throw new UnsupportedOperationException(
                    "MediaStore restore requires Android 11 or newer."
            );
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.IS_TRASHED, 0);

        contentResolver.update(photoUri, values, null, null);
    }
}
