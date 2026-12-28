
package com.lcplayer.music.ui.player;

import android.content.ComponentName;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;

import com.google.android.material.card.MaterialCardView;

import com.lcplayer.music.R;
import com.lcplayer.music.player.PlaybackService;

import java.util.concurrent.ExecutionException;

public class QueueActivity extends AppCompatActivity {

    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;

    private LinearLayout queueList;

    private TextView txtQueueCount;
    private TextView txtQueueEmpty;

    private final Player.Listener playerListener =
            new Player.Listener() {

                @Override
                public void onEvents(
                        Player player,
                        Player.Events events) {

                    renderQueue();
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_queue);

        setupWindowInsets();

        queueList = findViewById(R.id.queueList);

        txtQueueCount = findViewById(R.id.txtQueueCount);

        txtQueueEmpty = findViewById(R.id.txtQueueEmpty);

        findViewById(R.id.btnQueueBack).setOnClickListener(v ->
                finish()
        );

        connectToPlaybackService();
    }

    private void setupWindowInsets() {

        View root = findViewById(R.id.queueRoot);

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

    @OptIn(markerClass = UnstableApi.class)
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

                renderQueue();

            } catch (ExecutionException | InterruptedException e) {

                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }

                Toast.makeText(
                        this,
                        "Unable to connect to playback queue",
                        Toast.LENGTH_SHORT
                ).show();
            }

        }, ContextCompat.getMainExecutor(this));
    }

    private void renderQueue() {

        if (controller == null || queueList == null) {
            return;
        }

        queueList.removeAllViews();

        int count = controller.getMediaItemCount();

        int currentIndex = controller.getCurrentMediaItemIndex();

        txtQueueCount.setText(
                count + (count == 1
                        ? " song in queue"
                        : " songs in queue")
        );

        if (count == 0) {

            txtQueueEmpty.setVisibility(View.VISIBLE);

            return;
        }

        txtQueueEmpty.setVisibility(View.GONE);

        for (int i = 0; i < count; i++) {

            final int position = i;

            MediaItem item = controller.getMediaItemAt(i);

            MediaMetadata metadata = item.mediaMetadata;

            String title = metadata.title != null
                    ? metadata.title.toString()
                    : "Unknown title";

            String artist = metadata.artist != null
                    ? metadata.artist.toString()
                    : "Unknown artist";

            boolean isCurrent = i == currentIndex;

            addQueueItem(
                    position,
                    title,
                    artist,
                    isCurrent,
                    currentIndex
            );
        }
    }

    private void addQueueItem(
            int position,
            String title,
            String artist,
            boolean isCurrent,
            int currentIndex) {

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(9);

        card.setLayoutParams(cardParams);

        card.setRadius(dp(14));

        card.setCardElevation(0);

        card.setCardBackgroundColor(
                getColor(R.color.lc_surface_light)
        );

        card.setStrokeWidth(isCurrent ? dp(2) : 0);

        card.setStrokeColor(
                getColor(R.color.lc_primary)
        );

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);

        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setPadding(
                dp(12),
                dp(12),
                dp(8),
                dp(12)
        );

        card.addView(row);

        // Song information

        LinearLayout information = new LinearLayout(this);

        information.setOrientation(LinearLayout.VERTICAL);

        information.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams infoParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        information.setLayoutParams(infoParams);

        TextView txtTitle = new TextView(this);

        txtTitle.setText(title);

        txtTitle.setTextSize(14);

        txtTitle.setMaxLines(1);

        txtTitle.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        txtTitle.setTextColor(
                getColor(
                        isCurrent
                                ? R.color.lc_primary
                                : R.color.lc_text_primary
                )
        );

        txtTitle.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        information.addView(txtTitle);

        TextView txtArtist = new TextView(this);

        txtArtist.setText(
                isCurrent
                        ? "NOW PLAYING · " + artist
                        : artist
        );

        txtArtist.setTextSize(12);

        txtArtist.setMaxLines(1);

        txtArtist.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        txtArtist.setTextColor(
                getColor(R.color.lc_text_secondary)
        );

        LinearLayout.LayoutParams artistParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        artistParams.topMargin = dp(4);

        information.addView(txtArtist, artistParams);

        row.addView(information);

        // Upcoming songs can be reordered.

        if (position > currentIndex) {

            addActionButton(
                    row,
                    "↑",
                    "Move song up",
                    () -> {

                        if (controller != null &&
                                position > controller.getCurrentMediaItemIndex()) {

                            controller.moveMediaItem(
                                    position,
                                    position - 1
                            );

                            renderQueue();
                        }
                    }
            );

            addActionButton(
                    row,
                    "↓",
                    "Move song down",
                    () -> {

                        if (controller != null &&
                                position < controller.getMediaItemCount() - 1) {

                            controller.moveMediaItem(
                                    position,
                                    position + 1
                            );

                            renderQueue();
                        }
                    }
            );
        }

        // Remove song

        addActionButton(
                row,
                "×",
                "Remove song",
                () -> {

                    if (controller != null &&
                            position < controller.getMediaItemCount()) {

                        controller.removeMediaItem(position);

                        renderQueue();
                    }
                }
        );

        // Tap the song to play immediately.

        card.setClickable(true);

        card.setFocusable(true);

        card.setOnClickListener(v -> {

            if (controller != null &&
                    position < controller.getMediaItemCount()) {

                controller.seekTo(position, 0L);

                controller.play();
            }
        });

        queueList.addView(card);
    }

    private void addActionButton(
            LinearLayout parent,
            String symbol,
            String description,
            Runnable action) {

        TextView button = new TextView(this);

        button.setText(symbol);

        button.setTextSize(21);

        button.setGravity(Gravity.CENTER);

        button.setTextColor(
                getColor(R.color.lc_text_secondary)
        );

        button.setContentDescription(description);

        button.setClickable(true);

        button.setFocusable(true);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        dp(34),
                        dp(42)
                );

        button.setLayoutParams(params);

        button.setOnClickListener(v -> action.run());

        parent.addView(button);
    }

    private int dp(float value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    @Override
    protected void onDestroy() {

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
