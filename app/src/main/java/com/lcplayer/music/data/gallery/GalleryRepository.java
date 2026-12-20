
package com.lcplayer.music.data.gallery;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

public final class GalleryRepository {

    private final ContentResolver contentResolver;

    public GalleryRepository(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        contentResolver = context.getApplicationContext()
                .getContentResolver();
    }

    public List<GalleryPhoto> getPhotos() {
        return queryPhotos(null, null);
    }

    public List<GalleryPhoto> getPhotosByAlbumId(String albumId) {

        if (albumId == null || albumId.trim().isEmpty()) {
            return new ArrayList<>();
        }

        return queryPhotos(
                MediaStore.Images.Media.BUCKET_ID + " = ?",
                new String[]{albumId}
        );
    }

    private List<GalleryPhoto> queryPhotos(
            String selection,
            String[] selectionArgs
    ) {

        List<GalleryPhoto> photos = new ArrayList<>();

        String[] projection = {
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_MODIFIED
        };

        String sortOrder =
                MediaStore.Images.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
        )) {

            if (cursor == null) {
                return photos;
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

            while (cursor.moveToNext()) {

                long id = cursor.getLong(idColumn);

                String displayName =
                        cursor.getString(nameColumn);

                long dateAdded =
                        cursor.getLong(dateAddedColumn);

                long dateModified =
                        cursor.getLong(dateModifiedColumn);

                Uri photoUri = Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        String.valueOf(id)
                );

                photos.add(new GalleryPhoto(
                        id,
                        photoUri,
                        displayName,
                        dateAdded,
                        dateModified
                ));
            }

        } catch (SecurityException e) {
            // Permission may have been revoked while querying.
        }

        return photos;
    }
}
