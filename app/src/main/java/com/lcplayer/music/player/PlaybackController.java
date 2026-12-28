
package com.lcplayer.music.player;

import android.content.ComponentName;
import android.content.Context;

import androidx.annotation.OptIn;
import androidx.core.content.ContextCompat;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;

import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.List;

public class PlaybackController {

    public interface Callback {
        void onStarted();
        void onError(Exception error);
    }

    @OptIn(markerClass = UnstableApi.class)
    public static void playQueue(
            Context context,
            List<Song> songs,
            int startIndex,
            Callback callback) {

        if (songs == null ||
                songs.isEmpty() ||
                startIndex < 0 ||
                startIndex >= songs.size()) {

            callback.onError(
                    new IllegalArgumentException("Invalid music queue")
            );

            return;
        }

        Context appContext = context.getApplicationContext();

        SessionToken sessionToken = new SessionToken(
                appContext,
                new ComponentName(
                        appContext,
                        PlaybackService.class
                )
        );

        ListenableFuture<MediaController> controllerFuture =
                new MediaController.Builder(
                        appContext,
                        sessionToken
                ).buildAsync();

        controllerFuture.addListener(() -> {

            try {

                MediaController controller =
                        controllerFuture.get();

                List<MediaItem> mediaItems = new ArrayList<>();

                for (Song song : songs) {

                    MediaMetadata metadata =
                            new MediaMetadata.Builder()
                                    .setTitle(song.getTitle())
                                    .setArtist(song.getArtist())
                                    .build();

                    MediaItem item =
                            new MediaItem.Builder()
                                    .setMediaId(
                                            String.valueOf(song.getId())
                                    )
                                    .setUri(song.getUri())
                                    .setMediaMetadata(metadata)
                                    .build();

                    mediaItems.add(item);
                }

                controller.setMediaItems(
                        mediaItems,
                        startIndex,
                        0L
                );

                controller.prepare();
                controller.play();

                callback.onStarted();

            } catch (Exception e) {

                callback.onError(e);

            } finally {

                MediaController.releaseFuture(controllerFuture);
            }

        }, ContextCompat.getMainExecutor(appContext));
    }
}
