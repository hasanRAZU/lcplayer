
package com.lcplayer.music.data.local;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

import com.lcplayer.music.data.remote.drive.DriveDownloadManager;
import com.lcplayer.music.data.remote.drive.DriveExecutor;
import com.lcplayer.music.data.remote.drive.DriveMusicDataSource;
import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PlaybackQueueRestorer {

    private static final String DRIVE_PREFIX = "google_drive:";

    private static final String EXTRA_IS_LOCAL_PLAYBACK =
            "com.lcplayer.music.extra.IS_LOCAL_PLAYBACK";

    private final Context context;
    private final DriveMusicDataSource driveDataSource;
    private final DriveDownloadManager downloadManager;
    private final Handler mainHandler;

    public interface Callback {
        void onRestored(
                @NonNull List<MediaItem> queue,
                int currentIndex,
                long position
        );

        void onFailed(@NonNull String message);
    }

    public PlaybackQueueRestorer(@NonNull Context context) {

        this.context = context.getApplicationContext();

        driveDataSource = new DriveMusicDataSource();

        downloadManager = new DriveDownloadManager(this.context);

        mainHandler = new Handler(Looper.getMainLooper());
    }

    public void restore(
            @NonNull PlaybackStateStore stateStore,
            @NonNull Callback callback
    ) {

        if (!stateStore.hasSavedState()) {
            callback.onFailed("No saved playback state.");
            return;
        }

        final List<MediaItem> savedItems;

        try {
            savedItems = PlaybackQueueSerializer.deserialize(
                    stateStore.getQueueJson()
            );
        } catch (Exception e) {
            callback.onFailed("Unable to read saved playback queue.");
            return;
        }

        if (savedItems.isEmpty()) {
            callback.onFailed("Saved playback queue is empty.");
            return;
        }

        final int savedIndex = Math.max(
                0,
                Math.min(
                        stateStore.getCurrentIndex(),
                        savedItems.size() - 1
                )
        );

        final long savedPosition = Math.max(
                0L,
                stateStore.getPosition()
        );

        DriveExecutor.get().execute(() -> {

            try {

                List<MediaItem> restoredQueue =
                        restoreItems(savedItems);

                if (restoredQueue.isEmpty()) {
                    postFailure(
                            callback,
                            "No saved songs are currently available."
                    );
                    return;
                }

                String savedCurrentMediaId =
                        savedItems.get(savedIndex).mediaId;

                int restoredIndex = 0;

                for (int i = 0; i < restoredQueue.size(); i++) {

                    if (savedCurrentMediaId.equals(
                            restoredQueue.get(i).mediaId)) {

                        restoredIndex = i;
                        break;
                    }
                }

                postSuccess(
                        callback,
                        restoredQueue,
                        restoredIndex,
                        savedPosition
                );

            } catch (Exception e) {

                android.util.Log.e(
                        "PlaybackQueueRestorer",
                        "Unable to restore playback queue",
                        e
                );

                postFailure(
                        callback,
                        "Unable to restore playback queue."
                );
            }
        });
    }

    @NonNull
    private List<MediaItem> restoreItems(
            @NonNull List<MediaItem> savedItems
    ) throws Exception {

        List<MediaItem> restored = new ArrayList<>();

        Map<String, Song> driveSongs = loadDriveSongs(savedItems);

        for (MediaItem savedItem : savedItems) {

            String mediaId = savedItem.mediaId;

            if (mediaId == null || mediaId.trim().isEmpty()) {
                continue;
            }

            if (mediaId.startsWith(DRIVE_PREFIX)) {

                String fileId = mediaId.substring(
                        DRIVE_PREFIX.length()
                );

                Song song = driveSongs.get(fileId);

                if (song == null) {
                    continue;
                }

                MediaItem restoredItem = restoreDriveItem(
                        savedItem,
                        song
                );

                if (restoredItem != null) {
                    restored.add(restoredItem);
                }

            } else {

                MediaItem restoredItem = restoreLocalItem(savedItem);

                if (restoredItem != null) {
                    restored.add(restoredItem);
                }
            }
        }

        return restored;
    }

    @NonNull
    private Map<String, Song> loadDriveSongs(
            @NonNull List<MediaItem> savedItems
    ) throws Exception {

        String folderId = null;

        for (MediaItem item : savedItems) {

            if (!item.mediaId.startsWith(DRIVE_PREFIX)) {
                continue;
            }

            folderId = findFolderId(item.mediaMetadata.extras);

            if (folderId != null && !folderId.trim().isEmpty()) {
                break;
            }
        }

        Map<String, Song> result = new HashMap<>();

        if (folderId == null || folderId.trim().isEmpty()) {
            return result;
        }

        List<Song> songs = driveDataSource.getSongsByFolderId(folderId);

        for (Song song : songs) {

            if (song.getSourceId() != null) {
                result.put(song.getSourceId(), song);
            }
        }

        return result;
    }

    @Nullable
    private MediaItem restoreDriveItem(
            @NonNull MediaItem savedItem,
            @NonNull Song song
    ) {

        Uri uri = downloadManager.getDownloadedUri(
                song.getSourceId()
        );

        boolean isLocal = uri != null;

        if (!isLocal) {
            uri = song.getUri();
        }

        if (uri == null) {
            return null;
        }

        Bundle extras = copyExtras(
                savedItem.mediaMetadata.extras
        );

        extras.putBoolean(
                EXTRA_IS_LOCAL_PLAYBACK,
                isLocal
        );

        MediaMetadata metadata = new MediaMetadata.Builder()
                .setTitle(savedItem.mediaMetadata.title)
                .setArtist(savedItem.mediaMetadata.artist)
                .setAlbumTitle(savedItem.mediaMetadata.albumTitle)
                .setExtras(extras)
                .build();

        return new MediaItem.Builder()
                .setMediaId(savedItem.mediaId)
                .setUri(uri)
                .setMediaMetadata(metadata)
                .build();
    }

    @Nullable
    private MediaItem restoreLocalItem(
            @NonNull MediaItem savedItem
    ) {

        Uri uri = savedItem.localConfiguration == null
                ? null
                : savedItem.localConfiguration.uri;

        if (uri == null || !isUriAvailable(uri)) {
            return null;
        }

        return savedItem;
    }

    private boolean isUriAvailable(@NonNull Uri uri) {

        try (android.content.res.AssetFileDescriptor descriptor =
                     context.getContentResolver()
                             .openAssetFileDescriptor(uri, "r")) {

            return descriptor != null;

        } catch (Exception e) {
            return false;
        }
    }

    @Nullable
    private String findFolderId(@Nullable Bundle extras) {

        if (extras == null) {
            return null;
        }

        for (String key : extras.keySet()) {

            if (key == null) {
                continue;
            }

            String normalized = key.toLowerCase();

            if (normalized.contains("folder_id")
                    || normalized.endsWith("folderid")) {

                Object value = extras.get(key);

                if (value instanceof String) {
                    return (String) value;
                }
            }
        }

        return null;
    }

    @NonNull
    private Bundle copyExtras(@Nullable Bundle original) {

        return original == null
                ? new Bundle()
                : new Bundle(original);
    }

    private void postSuccess(
            @NonNull Callback callback,
            @NonNull List<MediaItem> queue,
            int currentIndex,
            long position
    ) {

        mainHandler.post(() ->
                callback.onRestored(
                        queue,
                        currentIndex,
                        position
                )
        );
    }

    private void postFailure(
            @NonNull Callback callback,
            @NonNull String message
    ) {

        mainHandler.post(() ->
                callback.onFailed(message)
        );
    }
}
