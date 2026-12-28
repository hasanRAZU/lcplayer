
package com.lcplayer.music;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.common.util.concurrent.ListenableFuture;

import com.lcplayer.music.player.PlaybackService;
import com.lcplayer.music.ui.download.DownloadActivity;
import com.lcplayer.music.ui.favourites.FavouritesActivity;
import com.lcplayer.music.ui.folders.FoldersActivity;
import com.lcplayer.music.ui.gallery.GalleryActivity;
import com.lcplayer.music.ui.gallery.videoplayer.VideoPlayerActivity;
import com.lcplayer.music.ui.player.PlayerActivity;
import com.lcplayer.music.ui.playlists.PlaylistActivity;
import com.lcplayer.music.ui.drive.DriveActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

@UnstableApi
public class MainActivity extends AppCompatActivity {

    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;

    private TextView txtMiniPlayerTitle;
    private TextView txtMiniPlayerArtist;
    private TextView btnMiniPlayerPlayPause;

    private ActivityResultLauncher<String[]> startupPermissionLauncher;

    private final Player.Listener miniPlayerListener =
            new Player.Listener() {
                @Override
                public void onEvents(
                        @NonNull Player player,
                        @NonNull Player.Events events) {
                    updateMiniPlayer();
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Register permission launcher before the Activity is started.
        startupPermissionLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.RequestMultiplePermissions(),
                        result -> {
                            // Permission denial never blocks the home screen.
                            // Individual features can request their permissions
                            // again when the user opens them.
                        }
                );

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_main);

        setupWindowInsets();
        setupHomeCards();
        setupBottomNavigation();
        setupMiniPlayer();

        // Check and request missing permissions at app startup.
        requestMissingStartupPermissions();
    }

    private void requestMissingStartupPermissions() {

        List<String> missingPermissions = new ArrayList<>();

        addPermissionIfMissing(
                missingPermissions,
                Manifest.permission.READ_MEDIA_AUDIO
        );

        addPermissionIfMissing(
                missingPermissions,
                Manifest.permission.READ_MEDIA_IMAGES
        );

        addPermissionIfMissing(
                missingPermissions,
                Manifest.permission.READ_MEDIA_VIDEO
        );

        if (Build.VERSION.SDK_INT >= 34) {
            // Supports Android 14+ selected photo/video access.
            // This accompanies the image/video permission request.
            addPermissionIfMissing(
                    missingPermissions,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            );
        }

        if (Build.VERSION.SDK_INT >= 33) {
            addPermissionIfMissing(
                    missingPermissions,
                    Manifest.permission.POST_NOTIFICATIONS
            );
        }

        if (!missingPermissions.isEmpty()) {
            startupPermissionLauncher.launch(
                    missingPermissions.toArray(new String[0])
            );
        }
    }

    private void addPermissionIfMissing(
            List<String> permissions,
            String permission) {

        if (ContextCompat.checkSelfPermission(
                this,
                permission
        ) != PackageManager.PERMISSION_GRANTED) {

            permissions.add(permission);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        connectToPlaybackService();
    }

    @Override
    protected void onStop() {
        disconnectFromPlaybackService();
        super.onStop();
    }

    private void setupWindowInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                }
        );
    }

    private void openFolders() {
        startActivity(new Intent(this, FoldersActivity.class));
    }

    private void openFavourites() {
        startActivity(new Intent(this, FavouritesActivity.class));
    }

    private void openPlaylists() {
        startActivity(new Intent(this, PlaylistActivity.class));
    }

    private void openDrive() {
        startActivity(new Intent(this, DriveActivity.class));
    }

    private void setupHomeCards() {

        MaterialCardView folders = findViewById(R.id.cardFolders);
        MaterialCardView favourites = findViewById(R.id.cardFavourites);
        MaterialCardView playlists = findViewById(R.id.cardPlaylists);
        MaterialCardView drive = findViewById(R.id.cardDrive);

        folders.setOnClickListener(v -> openFolders());
        favourites.setOnClickListener(v -> openFavourites());
        playlists.setOnClickListener(v -> openPlaylists());
        drive.setOnClickListener(v -> openDrive());
    }

    private void setupBottomNavigation() {

        BottomNavigationView navigation =
                findViewById(R.id.bottomNavigation);

        navigation.setSelectedItemId(R.id.nav_home);

        navigation.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

            if (id == R.id.nav_home) {
                return true;
            }

            if (id == R.id.nav_gallery) {
                startActivity(new Intent(this, GalleryActivity.class));
                return true;
            }

            if (id == R.id.nav_video_player) {
                startActivity(new Intent(this, VideoPlayerActivity.class));
                return true;
            }

            if (id == R.id.nav_download) {
                startActivity(new Intent(this, DownloadActivity.class));
                return true;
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
                feature + " will be available soon.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void setupMiniPlayer() {

        MaterialCardView miniPlayerCard =
                findViewById(R.id.miniPlayerCard);

        txtMiniPlayerTitle =
                findViewById(R.id.txtMiniPlayerTitle);

        txtMiniPlayerArtist =
                findViewById(R.id.txtMiniPlayerArtist);

        btnMiniPlayerPlayPause =
                findViewById(R.id.btnMiniPlayerPlayPause);

        miniPlayerCard.setOnClickListener(v ->
                openFullPlayer()
        );

        btnMiniPlayerPlayPause.setOnClickListener(v ->
                toggleMiniPlayerPlayback()
        );

        showNoMusic();
    }

    private void openFullPlayer() {
        startActivity(new Intent(this, PlayerActivity.class));
    }

    private void toggleMiniPlayerPlayback() {

        if (controller == null ||
                controller.getCurrentMediaItem() == null) {
            return;
        }

        if (controller.isPlaying()) {
            controller.pause();
        } else {
            controller.play();
        }

        updateMiniPlayer();
    }

    private void connectToPlaybackService() {

        if (controllerFuture != null) {
            return;
        }

        SessionToken token = new SessionToken(
                this,
                new ComponentName(
                        this,
                        PlaybackService.class
                )
        );

        ListenableFuture<MediaController> future =
                new MediaController.Builder(
                        this,
                        token
                ).buildAsync();

        controllerFuture = future;

        future.addListener(() -> {

            if (controllerFuture != future) {
                return;
            }

            try {

                controller = future.get();

                controller.addListener(miniPlayerListener);

                updateMiniPlayer();

            } catch (ExecutionException | InterruptedException e) {

                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }

                showNoMusic();

                Toast.makeText(
                        this,
                        "Unable to connect to music player",
                        Toast.LENGTH_SHORT
                ).show();
            }

        }, ContextCompat.getMainExecutor(this));
    }

    private void disconnectFromPlaybackService() {

        if (controller != null) {

            controller.removeListener(miniPlayerListener);

            controller = null;
        }

        if (controllerFuture != null) {

            MediaController.releaseFuture(controllerFuture);

            controllerFuture = null;
        }
    }

    private void updateMiniPlayer() {

        if (controller == null ||
                controller.getCurrentMediaItem() == null) {

            showNoMusic();
            return;
        }

        MediaMetadata metadata = controller.getMediaMetadata();

        CharSequence title = metadata.title;
        CharSequence artist = metadata.artist;

        txtMiniPlayerTitle.setText(
                title != null && title.length() > 0
                        ? title
                        : "Unknown title"
        );

        txtMiniPlayerArtist.setText(
                artist != null && artist.length() > 0
                        ? artist
                        : "Unknown artist"
        );

        btnMiniPlayerPlayPause.setText(
                controller.isPlaying() ? "Ⅱ" : "▶"
        );
    }

    private void showNoMusic() {

        if (txtMiniPlayerTitle == null ||
                txtMiniPlayerArtist == null ||
                btnMiniPlayerPlayPause == null) {
            return;
        }

        txtMiniPlayerTitle.setText("Nothing playing");

        txtMiniPlayerArtist.setText(
                "Choose a song to get started"
        );

        btnMiniPlayerPlayPause.setText("▶");
    }

    @Override
    protected void onResume() {
        super.onResume();

        BottomNavigationView navigation =
                findViewById(R.id.bottomNavigation);

        if (navigation != null) {
            navigation.setSelectedItemId(R.id.nav_home);
        }
    }
}
