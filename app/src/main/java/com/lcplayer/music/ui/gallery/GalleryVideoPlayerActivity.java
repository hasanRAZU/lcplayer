
package com.lcplayer.music.ui.gallery;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.lcplayer.music.R;

import java.util.ArrayList;

public class GalleryVideoPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_VIDEO_URIS = "extra_video_uris";
    public static final String EXTRA_VIDEO_NAMES = "extra_video_names";
    public static final String EXTRA_SELECTED_POSITION =
            "extra_selected_video_position";

    private PlayerView playerView;
    private TextView txtVideoTitle;


    private View btnBack;
    private View btnFullscreen;

    private ExoPlayer player;

    private ArrayList<String> videoUris;
    private ArrayList<String> videoNames;

    private int currentPosition;
    private long playbackPosition = 0L;

    private boolean isFullscreen;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_gallery_video_player);

        playerView = findViewById(R.id.playerView);
        txtVideoTitle = findViewById(R.id.txtVideoTitle);


        btnBack = findViewById(R.id.btnVideoBack);
        btnFullscreen = findViewById(R.id.btnFullscreen);

        videoUris = getIntent().getStringArrayListExtra(
                EXTRA_VIDEO_URIS
        );

        videoNames = getIntent().getStringArrayListExtra(
                EXTRA_VIDEO_NAMES
        );

        currentPosition = getIntent().getIntExtra(
                EXTRA_SELECTED_POSITION, 0
        );

        if (videoUris == null || videoUris.isEmpty()) {
            Toast.makeText(
                    this,
                    "No video available.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        if (videoNames == null
                || videoNames.size() != videoUris.size()) {

            videoNames = new ArrayList<>();

            for (int i = 0; i < videoUris.size(); i++) {
                videoNames.add("Video " + (i + 1));
            }
        }

        if (currentPosition < 0
                || currentPosition >= videoUris.size()) {
            currentPosition = 0;
        }

        setupControls();
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (player == null
                && videoUris != null
                && !videoUris.isEmpty()) {

            initializePlayer();
        }
    }

    private void setupControls() {

        btnBack.setOnClickListener(v -> finish());


        btnFullscreen.setOnClickListener(v -> toggleFullscreen());

        updateNavigationButtons();
    }

    private void initializePlayer() {

        player = new ExoPlayer.Builder(this).build();

        playerView.setPlayer(player);

        player.addListener(new Player.Listener() {

            @Override
            public void onMediaItemTransition(
                    @Nullable MediaItem mediaItem,
                    int reason
            ) {

                currentPosition = player.getCurrentMediaItemIndex();

                if (currentPosition >= 0
                        && currentPosition < videoNames.size()) {

                    txtVideoTitle.setText(
                            videoNames.get(currentPosition)
                    );
                }

                updateNavigationButtons();
            }

            @Override
            public void onTimelineChanged(
                    androidx.media3.common.Timeline timeline,
                    int reason
            ) {
                updateNavigationButtons();
            }
        });

        ArrayList<MediaItem> mediaItems = new ArrayList<>();

        for (int i = 0; i < videoUris.size(); i++) {

            MediaMetadata metadata = new MediaMetadata.Builder()
                    .setTitle(videoNames.get(i))
                    .build();

            MediaItem item = new MediaItem.Builder()
                    .setUri(Uri.parse(videoUris.get(i)))
                    .setMediaMetadata(metadata)
                    .build();

            mediaItems.add(item);
        }

        player.setMediaItems(
                mediaItems,
                currentPosition,
                playbackPosition
        );

        player.prepare();
        player.play();

        txtVideoTitle.setText(videoNames.get(currentPosition));

        updateNavigationButtons();
    }

    private void updateNavigationButtons() {

        boolean hasPrevious = currentPosition > 0;
        boolean hasNext = currentPosition < videoUris.size() - 1;
    }

    private void toggleFullscreen() {

        isFullscreen = !isFullscreen;

        int visibility = isFullscreen
                ? View.GONE
                : View.VISIBLE;

        txtVideoTitle.setVisibility(visibility);
        btnBack.setVisibility(visibility);

        if (getSupportActionBar() != null) {

            if (isFullscreen) {
                getSupportActionBar().hide();
            } else {
                getSupportActionBar().show();
            }
        }
    }

    @Override
    protected void onStop() {

        if (player != null) {

            currentPosition = player.getCurrentMediaItemIndex();
            playbackPosition = player.getCurrentPosition();
        }

        releasePlayer();

        super.onStop();
    }

    private void releasePlayer() {

        if (player != null) {

            playerView.setPlayer(null);

            player.release();
            player = null;
        }
    }
}
