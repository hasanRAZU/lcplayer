
package com.lcplayer.music.ui.download;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.media3.common.util.UnstableApi;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

import com.lcplayer.music.MainActivity;
import com.lcplayer.music.R;
import com.lcplayer.music.data.download.AudioDownloadProvider;
import com.lcplayer.music.data.download.AudioDownloadProviderFactory;
import com.lcplayer.music.data.download.AudioDownloadRequest;
import com.lcplayer.music.data.download.AudioPlatformResolver;
import com.lcplayer.music.data.download.VideoDownloadProvider;
import com.lcplayer.music.data.download.VideoDownloadProviderFactory;
import com.lcplayer.music.data.download.VideoDownloadRequest;
import com.lcplayer.music.data.download.VideoDownloadService;
import com.lcplayer.music.data.download.VideoPlatformResolver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;

@UnstableApi
public class DownloadActivity extends AppCompatActivity {

    private TextInputEditText edtAudioDownloadLink;
    private TextInputEditText edtVideoDownloadLink;

    private AudioDownloadProvider downloadProvider;
    private VideoDownloadProvider videoDownloadProvider;

    private AudioDownloadProvider.DownloadHandle audioDownloadHandle;
    private VideoDownloadProvider.DownloadHandle videoDownloadHandle;

    private TextView txtAudioDownloadStatus;
    private TextView txtVideoDownloadStatus;

    private LinearProgressIndicator audioDownloadProgress;
    private LinearProgressIndicator videoDownloadProgress;

    private MaterialButton btnStartAudioDownload;
    private MaterialButton btnStartVideoDownload;

    private boolean activityDestroyed = false;
    private boolean videoServiceDownloadRequested = false;

    private long audioOperationId = 0;
    private long videoOperationId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        downloadProvider = AudioDownloadProviderFactory.create(
                getApplicationContext()
        );

        videoDownloadProvider = VideoDownloadProviderFactory.create(
                getApplicationContext()
        );

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_download);

        initializeViews();
        setupListeners();
        setupBottomNavigation();
    }


    @Override
    protected void onStart() {
        super.onStart();

        IntentFilter filter = new IntentFilter(
                VideoDownloadService.ACTION_STATUS
        );

        androidx.core.content.ContextCompat.registerReceiver(
                this,
                videoDownloadReceiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        );

        requestVideoDownloadStatus();
    }


    @Override
    protected void onStop() {
        try {
            unregisterReceiver(videoDownloadReceiver);
        } catch (IllegalArgumentException ignored) {
        }

        super.onStop();
    }


    private void initializeViews() {

        edtAudioDownloadLink =
                findViewById(R.id.edtAudioDownloadLink);

        edtVideoDownloadLink =
                findViewById(R.id.edtVideoDownloadLink);

        txtAudioDownloadStatus =
                findViewById(R.id.txtAudioDownloadStatus);

        txtVideoDownloadStatus =
                findViewById(R.id.txtVideoDownloadStatus);

        audioDownloadProgress =
                findViewById(R.id.audioDownloadProgress);

        videoDownloadProgress =
                findViewById(R.id.videoDownloadProgress);

        btnStartAudioDownload =
                findViewById(R.id.btnStartAudioDownload);

        btnStartVideoDownload =
                findViewById(R.id.btnStartVideoDownload);
    }

    private void requestVideoDownloadStatus() {

        Intent intent = new Intent(
                this,
                VideoDownloadService.class
        );

        intent.setAction(
                VideoDownloadService.ACTION_GET_STATUS
        );

        startService(intent);
    }
    private void setupListeners() {

        MaterialButton btnPasteAudioLink =
                findViewById(R.id.btnPasteAudioLink);

        MaterialButton btnPasteVideoLink =
                findViewById(R.id.btnPasteVideoLink);

        btnPasteAudioLink.setOnClickListener(
                v -> pasteClipboardLink(edtAudioDownloadLink)
        );

        btnPasteVideoLink.setOnClickListener(
                v -> pasteClipboardLink(edtVideoDownloadLink)
        );

        btnStartAudioDownload.setOnClickListener(
                v -> startAudioDownload()
        );

        btnStartVideoDownload.setOnClickListener(
                v -> startVideoDownload()
        );
    }

    private void startAudioDownload() {

        if (audioDownloadHandle != null) {

            audioOperationId++;

            audioDownloadHandle.cancel();
            audioDownloadHandle = null;

            btnStartAudioDownload.setEnabled(true);
            btnStartAudioDownload.setText(
                    R.string.audio_download_button
            );

            audioDownloadProgress.setVisibility(View.GONE);

            txtAudioDownloadStatus.setText(
                    R.string.audio_download_cancelled
            );

            return;
        }

        String link = edtAudioDownloadLink.getText() == null
                ? ""
                : edtAudioDownloadLink.getText().toString().trim();

        if (link.isEmpty()) {
            edtAudioDownloadLink.setError(
                    getString(R.string.audio_link_empty)
            );
            return;
        }

        AudioDownloadRequest request;

        try {
            AudioDownloadRequest.Platform platform =
                    AudioPlatformResolver.resolve(link);

            request = new AudioDownloadRequest(link, platform);

        } catch (Exception e) {

            txtAudioDownloadStatus.setText(
                    getString(
                            R.string.audio_invalid_link,
                            e.getMessage() == null ? "" : e.getMessage()
                    )
            );
            return;
        }

        final long operationId = ++audioOperationId;

        btnStartAudioDownload.setEnabled(true);
        btnStartAudioDownload.setText(
                R.string.audio_cancel_download
        );

        audioDownloadProgress.setVisibility(View.VISIBLE);
        audioDownloadProgress.setIndeterminate(false);
        audioDownloadProgress.setProgress(0);

        txtAudioDownloadStatus.setText(
                R.string.audio_preparing
        );

        audioDownloadHandle = downloadProvider.download(
                request,
                new AudioDownloadProvider.DownloadCallback() {

                    @Override
                    public void onProgress(int percentage) {

                        runOnUiThread(() -> {

                            if (activityDestroyed
                                    || operationId != audioOperationId) {
                                return;
                            }

                            audioDownloadProgress.setProgress(percentage);

                            txtAudioDownloadStatus.setText(
                                    getString(
                                            R.string.audio_downloading_progress,
                                            percentage
                                    )
                            );
                        });
                    }

                    @Override
                    public void onSuccess(Uri audioUri) {

                        runOnUiThread(() -> {

                            if (activityDestroyed
                                    || operationId != audioOperationId) {
                                return;
                            }

                            audioDownloadHandle = null;

                            btnStartAudioDownload.setEnabled(true);
                            btnStartAudioDownload.setText(
                                    R.string.audio_download_button
                            );

                            audioDownloadProgress.setProgress(100);

                            txtAudioDownloadStatus.setText(
                                    R.string.audio_download_success
                            );

                            Toast.makeText(
                                    DownloadActivity.this,
                                    R.string.audio_saved_to_music,
                                    Toast.LENGTH_LONG
                            ).show();
                        });
                    }

                    @Override
                    public void onError(String message) {

                        runOnUiThread(() -> {

                            if (activityDestroyed
                                    || operationId != audioOperationId) {
                                return;
                            }

                            audioDownloadHandle = null;

                            btnStartAudioDownload.setEnabled(true);
                            btnStartAudioDownload.setText(
                                    R.string.audio_download_button
                            );

                            audioDownloadProgress.setVisibility(View.GONE);

                            txtAudioDownloadStatus.setText(
                                    getString(
                                            R.string.audio_download_failed,
                                            message == null ? "" : message
                                    )
                            );
                        });
                    }
                }
        );
    }


    private void startVideoDownload() {

        if (videoServiceDownloadRequested) {
            cancelVideoDownload();
            return;
        }

        String link = edtVideoDownloadLink.getText() == null
                ? ""
                : edtVideoDownloadLink.getText().toString().trim();

        if (link.isEmpty()) {
            edtVideoDownloadLink.setError(
                    getString(R.string.video_link_empty)
            );
            return;
        }

        try {
            VideoDownloadRequest request =
                    new VideoDownloadRequest(link);

            VideoPlatformResolver.Platform platform =
                    VideoPlatformResolver.resolve(link);

            if (platform == VideoPlatformResolver.Platform.YOUTUBE) {

                videoDownloadProgress.setVisibility(View.GONE);

                txtVideoDownloadStatus.setText(
                        R.string.youtube_download_unavailable
                );

                return;
            }

            if (platform == VideoPlatformResolver.Platform.FACEBOOK) {

                videoDownloadProgress.setVisibility(View.GONE);

                txtVideoDownloadStatus.setText(
                        R.string.facebook_download_unavailable
                );

                return;
            }

        } catch (Exception e) {

            videoDownloadProgress.setVisibility(View.GONE);

            txtVideoDownloadStatus.setText(
                    e.getMessage() == null
                            ? "Invalid video link."
                            : e.getMessage()
            );

            return;
        }

        Intent serviceIntent = new Intent(
                this,
                VideoDownloadService.class
        );

        serviceIntent.setAction(
                VideoDownloadService.ACTION_START
        );

        serviceIntent.putExtra(
                VideoDownloadService.EXTRA_URL,
                link
        );

        serviceIntent.putExtra(
                VideoDownloadService.EXTRA_DOWNLOAD_ID,
                String.valueOf(System.currentTimeMillis())
        );

        try {

            startForegroundService(serviceIntent);

            videoServiceDownloadRequested = true;

            btnStartVideoDownload.setEnabled(true);
            btnStartVideoDownload.setText(
                    R.string.audio_cancel_download
            );

            videoDownloadProgress.setVisibility(View.VISIBLE);
            videoDownloadProgress.setIndeterminate(true);

            txtVideoDownloadStatus.setText(
                    "Direct video link detected. Download started in background."
            );

        } catch (Exception e) {

            videoServiceDownloadRequested = false;

            txtVideoDownloadStatus.setText(
                    e.getMessage() == null
                            ? "Could not start video download."
                            : e.getMessage()
            );
        }
    }

    private void cancelVideoDownload() {

        Intent serviceIntent = new Intent(
                this,
                VideoDownloadService.class
        );

        serviceIntent.setAction(
                VideoDownloadService.ACTION_CANCEL
        );

        try {

            startService(serviceIntent);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Could not cancel video download.",
                    Toast.LENGTH_SHORT
            ).show();
        }

        videoServiceDownloadRequested = false;

        btnStartVideoDownload.setText(
                R.string.video_download_label
        );

        videoDownloadProgress.setVisibility(View.GONE);

        txtVideoDownloadStatus.setText(
                R.string.audio_download_cancelled
        );
    }


    private void pasteClipboardLink(TextInputEditText targetInput) {

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard == null || !clipboard.hasPrimaryClip()) {

            Toast.makeText(
                    this,
                    R.string.audio_clipboard_empty,
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        ClipData clip = clipboard.getPrimaryClip();

        if (clip == null || clip.getItemCount() == 0) {

            Toast.makeText(
                    this,
                    R.string.audio_clipboard_empty,
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        CharSequence copiedText =
                clip.getItemAt(0).coerceToText(this);

        if (copiedText == null
                || copiedText.toString().trim().isEmpty()) {

            Toast.makeText(
                    this,
                    R.string.audio_clipboard_no_link,
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String link = copiedText.toString().trim();

        targetInput.setText(link);
        targetInput.setSelection(link.length());
    }

    private void setupBottomNavigation() {

        BottomNavigationView navigation =
                findViewById(R.id.bottomNavigation);

        navigation.setSelectedItemId(R.id.nav_download);

        navigation.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

            if (id == R.id.nav_download) {
                return true;
            }

            if (id == R.id.nav_home) {

                Intent intent = new Intent(
                        this,
                        MainActivity.class
                );

                intent.addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                );

                startActivity(intent);
                finish();

                return true;
            }

            if (id == R.id.nav_gallery) {
                showComingSoon("Gallery");
                return false;
            }

            if (id == R.id.nav_video_player) {
                showComingSoon("Video Player");
                return false;
            }

            if (id == R.id.nav_settings) {
                showComingSoon("Settings");
                return false;
            }

            return false;
        });
    }

    private void showComingSoon(String feature) {

        Toast.makeText(
                this,
                getString(
                        R.string.feature_will_be_available_soon,
                        feature
                ),
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {

        activityDestroyed = true;

        audioOperationId++;

        if (audioDownloadHandle != null) {
            audioDownloadHandle.cancel();
            audioDownloadHandle = null;
        }

        super.onDestroy();
    }

    private final BroadcastReceiver videoDownloadReceiver =
            new BroadcastReceiver() {

                @Override
                public void onReceive(Context context, Intent intent) {

                    if (!VideoDownloadService.ACTION_STATUS.equals(
                            intent.getAction())) {
                        return;
                    }

                    String status = intent.getStringExtra(
                            VideoDownloadService.EXTRA_STATUS
                    );

                    int progress = intent.getIntExtra(
                            VideoDownloadService.EXTRA_PROGRESS,
                            -1
                    );

                    String message = intent.getStringExtra(
                            VideoDownloadService.EXTRA_MESSAGE
                    );

                    // No active download.
                    if (VideoDownloadService.STATUS_IDLE.equals(status)) {

                        videoServiceDownloadRequested = false;

                        btnStartVideoDownload.setText(
                                R.string.video_download_label
                        );

                        videoDownloadProgress.setVisibility(View.GONE);

                        txtVideoDownloadStatus.setText(
                                "No active video download."
                        );

                        return;
                    }

                    if (VideoDownloadService.STATUS_PROGRESS.equals(status)) {

                        videoServiceDownloadRequested = true;

                        btnStartVideoDownload.setText(
                                R.string.audio_cancel_download
                        );

                        videoDownloadProgress.setVisibility(View.VISIBLE);
                        videoDownloadProgress.setIndeterminate(progress < 0);

                        if (progress >= 0) {
                            videoDownloadProgress.setProgress(progress);

                            txtVideoDownloadStatus.setText(
                                    "Downloading video: " + progress + "%"
                            );
                        } else {
                            txtVideoDownloadStatus.setText(
                                    "Downloading video..."
                            );
                        }

                    } else if (VideoDownloadService.STATUS_SUCCESS.equals(status)) {

                        videoServiceDownloadRequested = false;

                        btnStartVideoDownload.setText(
                                R.string.video_download_label
                        );

                        videoDownloadProgress.setVisibility(View.VISIBLE);
                        videoDownloadProgress.setIndeterminate(false);
                        videoDownloadProgress.setProgress(100);

                        txtVideoDownloadStatus.setText(
                                message == null
                                        ? "Video downloaded successfully."
                                        : message
                        );

                        Toast.makeText(
                                DownloadActivity.this,
                                "Video saved to Movies/LCPlayer",
                                Toast.LENGTH_LONG
                        ).show();

                    } else if (VideoDownloadService.STATUS_ERROR.equals(status)
                            || VideoDownloadService.STATUS_CANCELLED.equals(status)) {

                        videoServiceDownloadRequested = false;

                        btnStartVideoDownload.setText(
                                R.string.video_download_label
                        );

                        videoDownloadProgress.setVisibility(View.GONE);

                        txtVideoDownloadStatus.setText(
                                message == null
                                        ? "Video download stopped."
                                        : message
                        );
                    }
                }
            };

}
