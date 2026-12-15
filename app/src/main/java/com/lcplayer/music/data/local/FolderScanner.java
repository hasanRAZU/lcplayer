
package com.lcplayer.music.data.local;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;

import com.lcplayer.music.data.model.AudioFormatPolicy;
import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.List;

public class FolderScanner {

    private final Context context;

    public FolderScanner(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<Song> scan() {

        List<Song> songs = new ArrayList<>();

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.RELATIVE_PATH,
                MediaStore.Audio.Media.DURATION
        };

        String sortOrder =
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC";

        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
        )) {

            if (cursor == null) {
                return songs;
            }

            int idIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media._ID);

            int titleIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.TITLE);

            int artistIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ARTIST);

            int displayNameIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DISPLAY_NAME);

            int pathIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.RELATIVE_PATH);

            int durationIndex = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DURATION);

            while (cursor.moveToNext()) {

                String displayName = cursor.getString(displayNameIndex);

                // Allow only formats defined in AudioFormatPolicy.
                if (!AudioFormatPolicy.isAllowed(displayName)) {
                    continue;
                }

                long id = cursor.getLong(idIndex);

                String title = cursor.getString(titleIndex);
                String artist = cursor.getString(artistIndex);
                String path = cursor.getString(pathIndex);

                long duration = cursor.getLong(durationIndex);

                if (path == null) {
                    path = "";
                }

                if (title == null || title.trim().isEmpty()) {
                    title = "Unknown title";
                }

                if (artist == null ||
                        artist.equals("<unknown>") ||
                        artist.trim().isEmpty()) {
                    artist = "Unknown artist";
                }

                android.net.Uri uri =
                        ContentUris.withAppendedId(
                                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                id
                        );

                songs.add(new Song(
                        id,
                        title,
                        artist,
                        path,
                        uri,
                        duration
                ));
            }

        } catch (Exception e) {
            android.util.Log.e(
                    "FolderScanner",
                    "Audio scanning failed",
                    e
            );
        }

        return songs;
    }

    public Context getContext() {
        return context;
    }
}
