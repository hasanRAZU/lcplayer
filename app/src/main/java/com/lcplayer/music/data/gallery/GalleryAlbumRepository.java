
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

public final class GalleryAlbumRepository {

    private final ContentResolver resolver;

    public GalleryAlbumRepository(Context context) {
        resolver = context.getApplicationContext()
                .getContentResolver();
    }

    public List<GalleryAlbum> getAlbums() {

        Map<String, AlbumBuilder> albumMap =
                new LinkedHashMap<>();

        String[] projection = {
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.BUCKET_ID,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED
        };

        String sortOrder =
                MediaStore.Images.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
        )) {

            if (cursor == null) {
                return new ArrayList<>();
            }

            int idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Images.Media._ID
            );

            int bucketIdColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Images.Media.BUCKET_ID
            );

            int bucketNameColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            );

            while (cursor.moveToNext()) {

                long imageId = cursor.getLong(idColumn);

                String bucketId = cursor.getString(
                        bucketIdColumn
                );

                String bucketName = cursor.getString(
                        bucketNameColumn
                );

                if (bucketId == null || bucketId.isEmpty()) {
                    continue;
                }

                if (bucketName == null || bucketName.trim().isEmpty()) {
                    bucketName = "Unknown album";
                }

                AlbumBuilder album = albumMap.get(bucketId);

                if (album == null) {

                    Uri coverUri = Uri.withAppendedPath(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            String.valueOf(imageId)
                    );

                    album = new AlbumBuilder(
                            bucketId,
                            bucketName,
                            coverUri
                    );

                    albumMap.put(bucketId, album);
                }

                album.photoCount++;
            }

        } catch (SecurityException e) {
            return new ArrayList<>();
        }

        List<GalleryAlbum> albums = new ArrayList<>();

        for (AlbumBuilder album : albumMap.values()) {

            albums.add(new GalleryAlbum(
                    album.id,
                    album.name,
                    album.photoCount,
                    album.coverUri
            ));
        }

        return albums;
    }

    private static final class AlbumBuilder {

        final String id;
        final String name;
        final Uri coverUri;
        int photoCount = 0;

        AlbumBuilder(
                String id,
                String name,
                Uri coverUri
        ) {
            this.id = id;
            this.name = name;
            this.coverUri = coverUri;
        }
    }
}






