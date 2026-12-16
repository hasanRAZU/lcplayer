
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
import com.lcplayer.music.data.download.AudioDownloadRepository;
import com.lcplayer.music.data.download.AudioDownloadRequest;
import com.lcplayer.music.data.download.AudioPlatformResolver;
import com.lcplayer.music.data.download.DirectAudioDownloadRepository;

@UnstableApi
public class AudioDownloadActivity extends AppCompatActivity {

    private TextInputEditText edtAudioDownloadLink;
    private TextView txtAudioDownloadStatus;
    private MaterialButton btnStartAudioDownload;
    private LinearProgressIndicator audioDownloadProgress;

    private AudioDownloadRepository downloadRepository;
    private AudioDownloadRepository.DownloadHandle downloadHandle;

    private boolean isDownloading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_audio_download);

        edtAudioDownloadLink = findViewById(R.id.edtAudioDownloadLink);
        txtAudioDownloadStatus = findViewById(R.id.txtAudioDownloadStatus);
        audioDownloadProgress = findViewById(R.id.audioDownloadProgress);

        audioDownloadProgress.setProgressCompat(0, false);
        audioDownloadProgress.setVisibility(View.GONE);

        MaterialButton btnPasteAudioLink =
                findViewById(R.id.btnPasteAudioLink);

        btnStartAudioDownload =
                findViewById(R.id.btnStartAudioDownload);

        downloadRepository =
                new DirectAudioDownloadRepository(getApplicationContext());

        btnPasteAudioLink.setOnClickListener(v -> pasteClipboardLink());

        btnStartAudioDownload.setOnClickListener(v -> {
            if (isDownloading && downloadHandle != null) {
                cancelDownload();
            } else {
                startDownload();
            }
        });

        setupBottomNavigation();
    }

    private void startDownload() {

        String url = edtAudioDownloadLink.getText() == null
                ? ""
                : edtAudioDownloadLink.getText().toString().trim();

        if (url.isEmpty()) {
            edtAudioDownloadLink.setError(
                    getString(R.string.audio_link_empty)
            );
            return;
        }

        AudioDownloadRequest request;

        try {
            request = AudioPlatformResolver.createRequest(url);
        } catch (Exception e) {
            txtAudioDownloadStatus.setText(
                    getString(R.string.audio_invalid_link, e.getMessage())
            );
            return;
        }

        if (request.getPlatform() != AudioDownloadRequest.Platform.UNKNOWN) {
            txtAudioDownloadStatus.setText(
                    R.string.audio_platform_not_supported
            );
            return;
        }

        isDownloading = true;

        btnStartAudioDownload.setText(R.string.audio_cancel_download);
        btnStartAudioDownload.setEnabled(true);

        audioDownloadProgress.setProgressCompat(0, false);
        audioDownloadProgress.setVisibility(View.VISIBLE);

        txtAudioDownloadStatus.setText(R.string.audio_connecting);

        try {
            downloadHandle = downloadRepository.download(
                    request,
                    new AudioDownloadRepository.DownloadCallback() {

                        @Override
                        public void onProgress(int percentage) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            audioDownloadProgress.setProgressCompat(
                                    percentage,
                                    true
                            );

                            txtAudioDownloadStatus.setText(
                                    getString(
                                            R.string.audio_downloading_progress,
                                            percentage
                                    )
                            );
                        }

                        @Override
                        public void onSuccess(Uri audioUri) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            isDownloading = false;
                            downloadHandle = null;

                            audioDownloadProgress.setProgressCompat(100, true);

                            txtAudioDownloadStatus.setText(
                                    R.string.audio_download_success
                            );

                            btnStartAudioDownload.setText(
                                    R.string.audio_download_button
                            );

                            Toast.makeText(
                                    AudioDownloadActivity.this,
                                    R.string.audio_saved_to_music,
                                    Toast.LENGTH_LONG
                            ).show();
                        }

                        @Override
                        public void onError(String message) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            isDownloading = false;
                            downloadHandle = null;

                            audioDownloadProgress.setVisibility(View.GONE);
                            audioDownloadProgress.setProgressCompat(0, false);

                            btnStartAudioDownload.setText(
                                    R.string.audio_download_button
                            );

                            txtAudioDownloadStatus.setText(
                                    getString(
                                            R.string.audio_download_failed,
                                            message
                                    )
                            );
                        }
                    }
            );

        } catch (Exception e) {
            isDownloading = false;
            downloadHandle = null;

            audioDownloadProgress.setVisibility(View.GONE);

            btnStartAudioDownload.setText(
                    R.string.audio_download_button
            );

            txtAudioDownloadStatus.setText(
                    getString(
                            R.string.audio_download_failed,
                            e.getMessage()
                    )
            );
        }
    }

    private void cancelDownload() {

        if (downloadHandle != null) {
            downloadHandle.cancel();
            downloadHandle = null;
        }

        isDownloading = false;

        audioDownloadProgress.setVisibility(View.GONE);
        audioDownloadProgress.setProgressCompat(0, false);

        btnStartAudioDownload.setText(
                R.string.audio_download_button
        );

        txtAudioDownloadStatus.setText(
                R.string.audio_download_cancelled
        );
    }

    private void pasteClipboardLink() {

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
                    R.string.audio_clipboard_no_link,
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        CharSequence copiedText =
                clip.getItemAt(0).coerceToText(this);

        if (copiedText == null || copiedText.toString().trim().isEmpty()) {
            Toast.makeText(
                    this,
                    R.string.audio_clipboard_no_link,
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String link = copiedText.toString().trim();

        edtAudioDownloadLink.setText(link);
        edtAudioDownloadLink.setSelection(link.length());
    }

    private void setupBottomNavigation() {

        BottomNavigationView navigation =
                findViewById(R.id.bottomNavigation);

        navigation.setSelectedItemId(R.id.nav_download);

        navigation.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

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

            if (id == R.id.nav_download) {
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
                getString(R.string.feature_will_be_available_soon, feature),
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {

        if (downloadHandle != null) {
            downloadHandle.cancel();
            downloadHandle = null;
        }

        super.onDestroy();
    }
}
