
package com.lcplayer.music.player;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.lcplayer.music.data.remote.drive.DriveHttpDataSourceFactory;

@UnstableApi
public class PlaybackService extends MediaSessionService {

    private static PlaybackService instance;

    private ExoPlayer player;
    private MediaSession mediaSession;

    private final Handler timerHandler =
            new Handler(Looper.getMainLooper());

    private long timerEndTime = 0L;

    private boolean sleepTimerActive = false;

    private final Runnable sleepTimerRunnable = new Runnable() {
        @Override
        public void run() {

            if (!sleepTimerActive || player == null) {
                return;
            }

            long remaining = timerEndTime -
                    SystemClock.elapsedRealtime();

            if (remaining <= 0) {

                cancelSleepTimer();

                player.pause();

                return;
            }

            timerHandler.postDelayed(this, 500);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        instance = this;

        DriveHttpDataSourceFactory dataSourceFactory =
                new DriveHttpDataSourceFactory(this);

        DefaultMediaSourceFactory mediaSourceFactory =
                new DefaultMediaSourceFactory(this)
                        .setDataSourceFactory(dataSourceFactory);

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .build();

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

    public static boolean startSleepTimer(long durationMillis) {

        if (instance == null) {
            return false;
        }

        instance.startTimerInternal(durationMillis);

        return instance.sleepTimerActive;
    }

    private void startTimerInternal(long durationMillis) {

        if (durationMillis <= 0 || player == null) {
            return;
        }

        timerHandler.removeCallbacks(sleepTimerRunnable);

        timerEndTime = SystemClock.elapsedRealtime()
                + durationMillis;

        sleepTimerActive = true;

        timerHandler.post(sleepTimerRunnable);
    }

    public static void cancelActiveSleepTimer() {

        if (instance != null) {
            instance.cancelSleepTimer();
        }
    }

    private void cancelSleepTimer() {

        sleepTimerActive = false;
        timerEndTime = 0L;

        timerHandler.removeCallbacks(sleepTimerRunnable);
    }

    public static boolean isSleepTimerActive() {

        return instance != null &&
                instance.sleepTimerActive;
    }

    public static long getSleepTimerRemainingMillis() {

        if (instance == null ||
                !instance.sleepTimerActive) {
            return 0L;
        }

        return Math.max(
                0L,
                instance.timerEndTime -
                        SystemClock.elapsedRealtime()
        );
    }

    @Nullable
    @Override
    public MediaSession onGetSession(
            MediaSession.ControllerInfo controllerInfo) {

        return mediaSession;
    }

    @Override
    public void onDestroy() {

        cancelSleepTimer();

        if (instance == this) {
            instance = null;
        }

        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }

        if (player != null) {
            player.release();
            player = null;
        }

        super.onDestroy();
    }
}
