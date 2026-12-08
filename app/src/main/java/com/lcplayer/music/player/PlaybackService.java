
package com.lcplayer.music.player;

import androidx.annotation.Nullable;

import androidx.media3.common.AudioAttributes;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

public class PlaybackService extends MediaSessionService {

    private ExoPlayer player;
    private MediaSession mediaSession;

    @Override
    public void onCreate() {
        super.onCreate();

        player = new ExoPlayer.Builder(this).build();

        player.setAudioAttributes(
                AudioAttributes.DEFAULT,
                true
        );

        player.setHandleAudioBecomingNoisy(true);

        mediaSession = new MediaSession.Builder(
                this,
                player
        ).build();
    }

    @Nullable
    @Override
    public MediaSession onGetSession(
            MediaSession.ControllerInfo controllerInfo) {

        return mediaSession;
    }

    @Override
    public void onDestroy() {

        if (mediaSession != null) {

            mediaSession.getPlayer().release();

            mediaSession.release();

            mediaSession = null;
        }

        player = null;

        super.onDestroy();
    }
}
