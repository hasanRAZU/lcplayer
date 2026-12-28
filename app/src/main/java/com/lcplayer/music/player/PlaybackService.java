
package com.lcplayer.music.player;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.lcplayer.music.data.local.PlaybackQueueSerializer;
import com.lcplayer.music.data.local.PlaybackStateStore;
import com.lcplayer.music.data.remote.drive.DriveHttpDataSourceFactory;
import com.lcplayer.music.data.remote.drive.DrivePlaybackDiagnostics;

import java.util.ArrayList;
import java.util.List;
import com.lcplayer.music.data.local.PlaybackQueueRestorer;

@UnstableApi
public class PlaybackService extends MediaSessionService {

    private static PlaybackService instance;

    private ExoPlayer player;
    private MediaSession mediaSession;

    private PlaybackStateStore playbackStateStore;

    private final Handler timerHandler =
            new Handler(Looper.getMainLooper());

    private long timerEndTime = 0L;

    private boolean sleepTimerActive = false;

    private static final long SAVE_INTERVAL_MS = 5000L;
    private PlaybackQueueRestorer playbackQueueRestorer;


    private final Runnable savePlaybackRunnable = new Runnable() {
        @Override
        public void run() {

            if (player == null) {
                return;
            }

            if (player.isPlaying()) {
                savePlaybackState();
            }

            timerHandler.postDelayed(
                    this,
                    SAVE_INTERVAL_MS
            );
        }
    };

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

        playbackStateStore =
                new PlaybackStateStore(this);

        playbackQueueRestorer =
                new PlaybackQueueRestorer(this);



        DriveHttpDataSourceFactory dataSourceFactory =
                new DriveHttpDataSourceFactory(this);

        DefaultMediaSourceFactory mediaSourceFactory =
                new DefaultMediaSourceFactory(this)
                        .setDataSourceFactory(dataSourceFactory);

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .build();

        player.setAudioAttributes(AudioAttributes.DEFAULT, true);
        player.setHandleAudioBecomingNoisy(true);

        player.addListener(new Player.Listener() {

            @Override
            public void onPlayerError(
                    @NonNull PlaybackException error
            ) {
                DrivePlaybackDiagnostics.capture(
                        PlaybackService.this,
                        error
                );

                savePlaybackState();
            }

            @Override
            public void onTimelineChanged(
                    @NonNull androidx.media3.common.Timeline timeline,
                    int reason
            ) {
                savePlaybackState();
            }

            @Override
            public void onMediaItemTransition(
                    @Nullable MediaItem mediaItem,
                    int reason
            ) {
                savePlaybackState();
            }

            @Override
            public void onShuffleModeEnabledChanged(
                    boolean shuffleModeEnabled
            ) {
                savePlaybackState();
            }

            @Override
            public void onRepeatModeChanged(int repeatMode) {
                savePlaybackState();
            }

            @Override
            public void onPositionDiscontinuity(
                    @NonNull Player.PositionInfo oldPosition,
                    @NonNull Player.PositionInfo newPosition,
                    int reason
            ) {
                savePlaybackState();
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                savePlaybackState();
            }
        });

        mediaSession = new MediaSession.Builder(
                this,
                player
        ).build();
        restoreSavedPlaybackState();

        timerHandler.postDelayed(
                savePlaybackRunnable,
                SAVE_INTERVAL_MS
        );
    }
    private void restoreSavedPlaybackState() {

        if (player == null
                || playbackStateStore == null
                || playbackQueueRestorer == null) {
            return;
        }

        playbackQueueRestorer.restore(
                playbackStateStore,
                new PlaybackQueueRestorer.Callback() {

                    @Override
                    public void onRestored(
                            @NonNull List<MediaItem> queue,
                            int currentIndex,
                            long position
                    ) {

                        // Do not overwrite a queue started by the user
                        // while Drive restoration was running.
                        if (player == null
                                || player.getMediaItemCount() > 0) {
                            return;
                        }

                        try {

                            player.setShuffleModeEnabled(
                                    playbackStateStore.isShuffleEnabled()
                            );

                            player.setRepeatMode(
                                    playbackStateStore.getRepeatMode()
                            );

                            player.setMediaItems(
                                    queue,
                                    currentIndex,
                                    position
                            );

                            // Prepare the restored song, but never autoplay.
                            player.setPlayWhenReady(false);
                            player.prepare();

                            android.util.Log.d(
                                    "PlaybackService",
                                    "Playback queue restored successfully"
                            );

                        } catch (Exception e) {

                            android.util.Log.e(
                                    "PlaybackService",
                                    "Unable to apply restored playback queue",
                                    e
                            );
                        }
                    }

                    @Override
                    public void onFailed(@NonNull String message) {

                        android.util.Log.w(
                                "PlaybackService",
                                "Playback restoration: " + message
                        );
                    }
                }
        );
    }


    private void savePlaybackState() {

        if (player == null
                || playbackStateStore == null
                || player.getMediaItemCount() == 0) {
            return;
        }

        try {

            List<MediaItem> queue = new ArrayList<>();

            int itemCount = player.getMediaItemCount();

            for (int i = 0; i < itemCount; i++) {
                queue.add(player.getMediaItemAt(i));
            }

            String queueJson =
                    PlaybackQueueSerializer.serialize(queue);

            int currentIndex = Math.max(
                    0,
                    player.getCurrentMediaItemIndex()
            );

            long position = Math.max(
                    0L,
                    player.getCurrentPosition()
            );

            playbackStateStore.saveState(
                    queueJson,
                    currentIndex,
                    position,
                    player.getShuffleModeEnabled(),
                    player.getRepeatMode()
            );

        } catch (Exception e) {

            android.util.Log.e(
                    "PlaybackService",
                    "Unable to save playback state",
                    e
            );
        }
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
            MediaSession.ControllerInfo controllerInfo
    ) {
        return mediaSession;
    }

    @Override
    public void onDestroy() {

        savePlaybackState();

        timerHandler.removeCallbacks(savePlaybackRunnable);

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
