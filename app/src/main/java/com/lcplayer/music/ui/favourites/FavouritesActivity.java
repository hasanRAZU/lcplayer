
package com.lcplayer.music.ui.favourites;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.lcplayer.music.R;
import com.lcplayer.music.data.local.FavouritesRepository;
import com.lcplayer.music.domain.model.Song;
import com.lcplayer.music.player.PlaybackController;
import com.lcplayer.music.ui.player.PlayerActivity;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FavouritesActivity extends AppCompatActivity {

    private LinearLayout favouritesContainer;

    private TextView txtFavouriteCount;
    private TextView txtEmptyFavourites;

    private ProgressBar progressFavourites;

    private FavouritesRepository repository;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_favourites);

        repository = new FavouritesRepository(this);

        favouritesContainer = findViewById(R.id.favouritesContainer);
        txtFavouriteCount = findViewById(R.id.txtFavouriteCount);
        txtEmptyFavourites = findViewById(R.id.txtEmptyFavourites);
        progressFavourites = findViewById(R.id.progressFavourites);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadFavourites();
    }

    private void loadFavourites() {

        progressFavourites.setVisibility(View.VISIBLE);
        txtEmptyFavourites.setVisibility(View.GONE);

        executor.execute(() -> {

            List<Song> songs = repository.getFavourites();

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                progressFavourites.setVisibility(View.GONE);

                displayFavourites(songs);
            });
        });
    }

    private void displayFavourites(List<Song> songs) {

        favouritesContainer.removeAllViews();

        txtFavouriteCount.setText(songs.size() + " songs");

        if (songs.isEmpty()) {

            txtEmptyFavourites.setVisibility(View.VISIBLE);
            return;
        }

        txtEmptyFavourites.setVisibility(View.GONE);

        for (int i = 0; i < songs.size(); i++) {

            final int songIndex = i;
            Song song = songs.get(i);

            MaterialCardView card = new MaterialCardView(this);

            LinearLayout.LayoutParams cardParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            cardParams.bottomMargin = dp(10);

            card.setLayoutParams(cardParams);
            card.setCardBackgroundColor(getColor(R.color.lc_surface));
            card.setRadius(dp(14));
            card.setCardElevation(0);
            card.setStrokeWidth(0);
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.HORIZONTAL);
            content.setGravity(Gravity.CENTER_VERTICAL);
            content.setPadding(dp(16), dp(15), dp(12), dp(15));

            LinearLayout textContainer = new LinearLayout(this);
            textContainer.setOrientation(LinearLayout.VERTICAL);

            LinearLayout.LayoutParams textParams =
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    );

            TextView title = new TextView(this);
            title.setText(song.getTitle());
            title.setTextColor(getColor(R.color.lc_text_primary));
            title.setTextSize(15);
            title.setMaxLines(1);

            TextView artist = new TextView(this);
            artist.setText(song.getArtist());
            artist.setTextColor(getColor(R.color.lc_text_secondary));
            artist.setTextSize(12);

            LinearLayout.LayoutParams artistParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            artistParams.topMargin = dp(5);

            textContainer.addView(title);
            textContainer.addView(artist, artistParams);

            TextView heart = new TextView(this);
            heart.setText("♥");
            heart.setTextSize(25);
            heart.setGravity(Gravity.CENTER);
            heart.setMinWidth(dp(42));
            heart.setMinHeight(dp(42));
            heart.setTextColor(getColor(R.color.lc_primary));
            heart.setClickable(true);
            heart.setFocusable(true);

            heart.setOnClickListener(v -> {

                repository.removeFavourite(song);

                loadFavourites();
            });

            content.addView(textContainer, textParams);
            content.addView(heart);

            card.addView(content);

            card.setOnClickListener(v -> {

                PlaybackController.playQueue(
                        this,
                        songs,
                        songIndex,
                        new PlaybackController.Callback() {

                            @Override
                            public void onStarted() {

                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }

                                startActivity(
                                        new Intent(
                                                FavouritesActivity.this,
                                                PlayerActivity.class
                                        )
                                );
                            }

                            @Override
                            public void onError(Exception error) {

                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }

                                Toast.makeText(
                                        FavouritesActivity.this,
                                        "Unable to start playback: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                );
            });

            favouritesContainer.addView(card);
        }
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
