
package com.lcplayer.music.data.download;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DownloadedAudioRepository {

    private static final String DOWNLOAD_FOLDER =
            "Music/LCPlayer/";

    private final Context context;

    public DownloadedAudioRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<DownloadedAudio> getDownloadedAudio() {

        List<DownloadedAudio> audioList = new ArrayList<>();

        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE
        };

        String selection =
                MediaStore.Audio.Media.RELATIVE_PATH + "=?";

        String[] selectionArgs = {
                DOWNLOAD_FOLDER
        };

        String sortOrder =
                MediaStore.Audio.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = context.getContentResolver().query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
        )) {

            if (cursor == null) {
                return audioList;
            }

            int idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media._ID
            );

            int nameColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DISPLAY_NAME
            );

            int titleColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.TITLE
            );

            int artistColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ARTIST
            );

            int mimeColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.MIME_TYPE
            );

            int durationColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DURATION
            );

            int sizeColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.SIZE
            );

            while (cursor.moveToNext()) {

                long id = cursor.getLong(idColumn);

                Uri audioUri = ContentUris.withAppendedId(
                        collection,
                        id
                );

                String displayName =
                        cursor.getString(nameColumn);

                String title = cursor.getString(titleColumn);

                String artist = cursor.getString(artistColumn);

                String mimeType = cursor.getString(mimeColumn);

                long duration = cursor.getLong(durationColumn);

                long size = cursor.getLong(sizeColumn);

                audioList.add(new DownloadedAudio(
                        id,
                        audioUri,
                        displayName,
                        title,
                        artist,
                        mimeType,
                        duration,
                        size
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return Collections.unmodifiableList(audioList);
    }
}
