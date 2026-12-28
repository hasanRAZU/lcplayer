
package com.lcplayer.music.ui.player;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;

import com.lcplayer.music.R;
import com.lcplayer.music.player.PlaybackService;
import com.lcplayer.music.ui.drive.DriveActivity;

import java.util.Locale;
import java.util.concurrent.ExecutionException;
import androidx.activity.OnBackPressedCallback;

import com.lcplayer.music.MainActivity;
import android.content.ClipboardManager;
import android.content.ClipData;

import com.lcplayer.music.data.remote.drive.DrivePlaybackDiagnostics;
import android.content.ClipboardManager;
import android.content.ClipData;

import com.lcplayer.music.data.remote.drive.DrivePlaybackDiagnostics;

@UnstableApi
public class PlayerActivity extends AppCompatActivity {

    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;

    private TextView txtTitle;
    private TextView txtArtist;
    private TextView txtCurrent;
    private TextView txtDuration;

    private TextView btnPlayPause;
    private TextView txtPlaybackError;


    private LinearLayout btnShuffle;
    private LinearLayout btnRepeat;
    private LinearLayout btnSleepTimer;

    private TextView txtShuffleIcon;
    private TextView txtShuffleState;
    private TextView txtRepeatIcon;
    private TextView txtRepeatState;
    private TextView txtSleepTimer;
    private TextView txtSleepTimerIcon;

    private SeekBar seekBar;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            updateSleepTimerButton();
            handler.postDelayed(this, 500);
        }
    };

    private final Player.Listener playerListener =
            new Player.Listener() {

                @Override
                public void onEvents(
                        Player player,
                        Player.Events events) {

                    updatePlayerInfo();
                    updateProgress();
                }

                @Override
                public void onPlayerError(
                        @NonNull androidx.media3.common.PlaybackException error) {

                    Toast.makeText(
                            PlayerActivity.this,
                            "Unable to play this song",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            };

    private final ActivityResultLauncher<String>
            notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (!granted) {
                            Toast.makeText(
                                    this,
                                    "Playback notifications are disabled",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_player);

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        returnToMain();
                    }
                }
        );

        setupWindowInsets();
        initializeViews();
        setupControls();
        requestNotificationPermission();
        connectToPlaybackService();

        handler.post(progressRunnable);
    }

    private void returnToMain() {
        Intent intent = new Intent(
                PlayerActivity.this,
                MainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP |
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);
        finish();
    }

    private void setupWindowInsets() {

        View root = findViewById(R.id.playerRoot);

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            initialLeft + systemBars.left,
                            initialTop + systemBars.top,
                            initialRight + systemBars.right,
                            initialBottom + systemBars.bottom
                    );

                    return insets;
                }
        );
    }

    private void initializeViews() {

        txtTitle = findViewById(R.id.txtPlayerTitle);
        txtArtist = findViewById(R.id.txtPlayerArtist);

        txtCurrent = findViewById(R.id.txtCurrentPosition);
        txtDuration = findViewById(R.id.txtTotalDuration);

        btnPlayPause = findViewById(R.id.btnPlayPause);

        btnShuffle = findViewById(R.id.btnShuffle);
        btnRepeat = findViewById(R.id.btnRepeat);
        btnSleepTimer = findViewById(R.id.btnSleepTimer);

        txtShuffleIcon = findViewById(R.id.txtShuffleIcon);
        txtShuffleState = findViewById(R.id.txtShuffleState);

        txtRepeatIcon = findViewById(R.id.txtRepeatIcon);
        txtRepeatState = findViewById(R.id.txtRepeatState);

        txtSleepTimer = findViewById(R.id.txtSleepTimer);
        txtSleepTimerIcon = findViewById(R.id.txtSleepTimerIcon);
        txtPlaybackError = findViewById(R.id.txtPlaybackError);


        seekBar = findViewById(R.id.seekPlayer);
    }

    private void setupControls() {

        txtPlaybackError.setOnLongClickListener(v -> {
            String report = DrivePlaybackDiagnostics.getLastReport(this);

            if (report == null || report.trim().isEmpty()) {
                Toast.makeText(
                        this,
                        "No playback error captured yet",
                        Toast.LENGTH_SHORT
                ).show();
                return true;
            }

            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);

            if (clipboard != null) {
                clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                                "LCPlayer Playback Error",
                                report
                        )
                );

                Toast.makeText(
                        this,
                        "Error details copied",
                        Toast.LENGTH_SHORT
                ).show();
            }

            return true;
        });

        findViewById(R.id.btnBack).setOnClickListener(v ->
                returnToMain()
        );

        btnPlayPause.setOnClickListener(v -> {

            if (controller == null) {
                return;
            }

            if (controller.isPlaying()) {
                controller.pause();
            } else {
                controller.play();
            }

            updatePlayerInfo();
        });

        findViewById(R.id.btnNext).setOnClickListener(v -> {

            if (controller != null &&
                    controller.hasNextMediaItem()) {

                controller.seekToNextMediaItem();
            }
        });

        findViewById(R.id.btnPrevious).setOnClickListener(v -> {

            if (controller != null) {

                if (controller.getCurrentPosition() > 3000) {
                    controller.seekTo(0);
                } else if (controller.hasPreviousMediaItem()) {
                    controller.seekToPreviousMediaItem();
                }
            }
        });

        findViewById(R.id.btnQueue).setOnClickListener(v -> {

            if (controller != null) {

                MediaItem currentItem =
                        controller.getCurrentMediaItem();

                if (currentItem != null) {

                    Bundle extras =
                            currentItem.mediaMetadata.extras;

                    if (extras != null) {

                        String folderId = extras.getString(
                                DriveActivity.EXTRA_OPEN_FOLDER_ID
                        );

                        String folderName = extras.getString(
                                DriveActivity.EXTRA_OPEN_FOLDER_NAME
                        );

                        if (folderId != null &&
                                !folderId.trim().isEmpty()) {

                            Intent intent = new Intent(
                                    PlayerActivity.this,
                                    DriveActivity.class
                            );

                            intent.putExtra(
                                    DriveActivity.EXTRA_OPEN_FOLDER_ID,
                                    folderId
                            );

                            intent.putExtra(
                                    DriveActivity.EXTRA_OPEN_FOLDER_NAME,
                                    folderName
                            );

                            startActivity(intent);
                            return;
                        }
                    }
                }
            }

            startActivity(new Intent(
                    PlayerActivity.this,
                    QueueActivity.class
            ));
        });

        btnShuffle.setOnClickListener(v -> {

            if (controller == null) {
                return;
            }

            controller.setShuffleModeEnabled(
                    !controller.getShuffleModeEnabled()
            );

            updatePlayerInfo();
        });

        btnRepeat.setOnClickListener(v -> {

            if (controller == null) {
                return;
            }

            int currentMode = controller.getRepeatMode();
            int nextMode;

            if (currentMode == Player.REPEAT_MODE_OFF) {
                nextMode = Player.REPEAT_MODE_ALL;
            } else if (currentMode == Player.REPEAT_MODE_ALL) {
                nextMode = Player.REPEAT_MODE_ONE;
            } else {
                nextMode = Player.REPEAT_MODE_OFF;
            }

            controller.setRepeatMode(nextMode);

            updatePlayerInfo();
        });

        btnSleepTimer.setOnClickListener(v ->
                showSleepTimerDialog()
        );

        seekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar bar,
                            int progress,
                            boolean fromUser) {

                        if (fromUser && controller != null) {
                            txtCurrent.setText(formatTime(progress));
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar bar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar bar) {

                        if (controller != null) {
                            controller.seekTo(bar.getProgress());
                        }
                    }
                }
        );
    }


    private void copyPlaybackError() {

        String report =
                DrivePlaybackDiagnostics.getLastReport(this);

        if (report == null || report.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "No playback error has been captured yet",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);

        if (clipboard == null) {
            Toast.makeText(
                    this,
                    "Clipboard unavailable",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        ClipData clip = ClipData.newPlainText(
                "LCPlayer Playback Error",
                report
        );

        clipboard.setPrimaryClip(clip);

        Toast.makeText(
                this,
                "Playback error copied. Paste it here.",
                Toast.LENGTH_LONG
        ).show();
    }

    private void showSleepTimerDialog() {

        boolean active = PlaybackService.isSleepTimerActive();

        String[] options = active
                ? new String[]{
                "30 minutes",
                "45 minutes",
                "1 hour",
                "Custom duration",
                "Cancel active timer"
        }
                : new String[]{
                "30 minutes",
                "45 minutes",
                "1 hour",
                "Custom duration"
        };

        new AlertDialog.Builder(this)
                .setTitle(active
                        ? "Sleep Timer — " + formatRemainingTime(
                        PlaybackService.getSleepTimerRemainingMillis())
                        : "Set Sleep Timer")
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        startSleepTimer(30);
                    } else if (which == 1) {
                        startSleepTimer(45);
                    } else if (which == 2) {
                        startSleepTimer(60);
                    } else if (which == 3) {
                        showCustomTimerDialog();
                    } else if (which == 4 && active) {
                        PlaybackService.cancelActiveSleepTimer();
                        updateSleepTimerButton();

                        Toast.makeText(
                                this,
                                "Sleep timer cancelled",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showCustomTimerDialog() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setPadding(24, 16, 24, 8);

        EditText hoursInput = new EditText(this);
        hoursInput.setHint("Hours");
        hoursInput.setInputType(2);
        hoursInput.setSingleLine(true);

        EditText minutesInput = new EditText(this);
        minutesInput.setHint("Minutes");
        minutesInput.setInputType(2);
        minutesInput.setSingleLine(true);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

        layout.addView(hoursInput, params);
        layout.addView(minutesInput, params);

        new AlertDialog.Builder(this)
                .setTitle("Custom Sleep Timer")
                .setView(layout)
                .setPositiveButton("Start", (dialog, which) -> {

                    int hours = parseInput(hoursInput);
                    int minutes = parseInput(minutesInput);

                    if (hours < 0 || minutes < 0 ||
                            minutes > 59 ||
                            (hours == 0 && minutes == 0)) {

                        Toast.makeText(
                                this,
                                "Enter a valid duration",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    long totalMinutes =
                            (hours * 60L) + minutes;

                    if (totalMinutes > 10080) {
                        Toast.makeText(
                                this,
                                "Maximum timer duration is 7 days",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    startSleepTimer(totalMinutes);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int parseInput(EditText input) {

        String value = input.getText().toString().trim();

        if (value.isEmpty()) {
            return 0;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void startSleepTimer(long minutes) {

        boolean started = PlaybackService.startSleepTimer(
                minutes * 60L * 1000L
        );

        if (started) {

            updateSleepTimerButton();

            Toast.makeText(
                    this,
                    "Sleep timer started",
                    Toast.LENGTH_SHORT
            ).show();

        } else {

            Toast.makeText(
                    this,
                    "Playback service is not ready",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void updateSleepTimerButton() {

        if (txtSleepTimer == null ||
                txtSleepTimerIcon == null ||
                btnSleepTimer == null) {
            return;
        }

        boolean active = PlaybackService.isSleepTimerActive();

        int color = getColor(
                active ? R.color.lc_primary :
                        R.color.lc_text_secondary
        );

        txtSleepTimerIcon.setTextColor(color);
        txtSleepTimer.setTextColor(color);

        if (active) {

            long remaining =
                    PlaybackService.getSleepTimerRemainingMillis();

            txtSleepTimer.setText(
                    formatRemainingTime(remaining)
            );

            txtSleepTimerIcon.setText("◷");

            btnSleepTimer.setBackgroundResource(
                    R.drawable.bg_player_mode_active
            );

        } else {

            txtSleepTimer.setText("TIMER");
            txtSleepTimerIcon.setText("◷");

            btnSleepTimer.setBackgroundResource(
                    R.drawable.bg_player_mode_inactive
            );
        }
    }

    private String formatRemainingTime(long milliseconds) {

        long totalSeconds =
                (milliseconds + 999) / 1000;

        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) {
            return String.format(
                    Locale.getDefault(),
                    "%d:%02d:%02d",
                    hours,
                    minutes,
                    seconds
            );
        }

        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }

    private void connectToPlaybackService() {

        SessionToken token = new SessionToken(
                this,
                new ComponentName(
                        this,
                        PlaybackService.class
                )
        );

        controllerFuture = new MediaController.Builder(
                this,
                token
        ).buildAsync();

        controllerFuture.addListener(() -> {

            try {

                controller = controllerFuture.get();

                controller.addListener(playerListener);

                updatePlayerInfo();
                updateProgress();
                updateSleepTimerButton();

            } catch (ExecutionException | InterruptedException e) {

                Toast.makeText(
                        this,
                        "Unable to connect to music player",
                        Toast.LENGTH_SHORT
                ).show();

                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }

        }, ContextCompat.getMainExecutor(this));
    }

    private void updatePlayerInfo() {

        if (controller == null ||
                controller.getCurrentMediaItem() == null) {
            return;
        }

        MediaMetadata metadata = controller.getMediaMetadata();

        CharSequence title = metadata.title;
        CharSequence artist = metadata.artist;

        txtTitle.setText(
                title != null ? title : "Unknown title"
        );

        txtArtist.setText(
                artist != null ? artist : "Unknown artist"
        );

        btnPlayPause.setText(
                controller.isPlaying() ? "Ⅱ" : "▶"
        );

        updateShuffleButton();
        updateRepeatButton();
    }

    private void updateShuffleButton() {

        boolean enabled = controller != null &&
                controller.getShuffleModeEnabled();

        txtShuffleIcon.setText("⤨");
        txtShuffleState.setText(enabled ? "ON" : "OFF");

        int activeColor = getColor(R.color.lc_primary);
        int inactiveColor = getColor(R.color.lc_text_secondary);

        int color = enabled ? activeColor : inactiveColor;

        txtShuffleIcon.setTextColor(color);
        txtShuffleState.setTextColor(color);

        btnShuffle.setBackgroundResource(
                enabled
                        ? R.drawable.bg_player_mode_active
                        : R.drawable.bg_player_mode_inactive
        );
    }

    private void updateRepeatButton() {

        int repeatMode = controller != null
                ? controller.getRepeatMode()
                : Player.REPEAT_MODE_OFF;

        String state;

        if (repeatMode == Player.REPEAT_MODE_ONE) {
            state = "ONE";
        } else if (repeatMode == Player.REPEAT_MODE_ALL) {
            state = "ALL";
        } else {
            state = "OFF";
        }

        boolean enabled = repeatMode != Player.REPEAT_MODE_OFF;

        txtRepeatIcon.setText("↻");
        txtRepeatState.setText(state);

        int activeColor = getColor(R.color.lc_primary);
        int inactiveColor = getColor(R.color.lc_text_secondary);

        int color = enabled ? activeColor : inactiveColor;

        txtRepeatIcon.setTextColor(color);
        txtRepeatState.setTextColor(color);

        btnRepeat.setBackgroundResource(
                enabled
                        ? R.drawable.bg_player_mode_active
                        : R.drawable.bg_player_mode_inactive
        );
    }

    private void updateProgress() {

        if (controller == null) {
            return;
        }

        long duration = controller.getDuration();
        long position = controller.getCurrentPosition();

        if (duration == C.TIME_UNSET || duration < 0) {
            duration = 0;
        }

        if (position < 0) {
            position = 0;
        }

        seekBar.setMax(
                (int) Math.min(duration, Integer.MAX_VALUE)
        );

        seekBar.setProgress(
                (int) Math.min(position, seekBar.getMax())
        );

        txtCurrent.setText(formatTime(position));
        txtDuration.setText(formatTime(duration));
    }

    private String formatTime(long milliseconds) {

        long totalSeconds = milliseconds / 1000;

        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;

        return String.format(
                Locale.getDefault(),
                "%d:%02d",
                minutes,
                seconds
        );
    }

    private void requestNotificationPermission() {

        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {

            notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
            );
        }
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacks(progressRunnable);

        if (controller != null) {
            controller.removeListener(playerListener);
            controller = null;
        }

        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }

        super.onDestroy();
    }
}
