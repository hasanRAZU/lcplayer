
package com.lcplayer.music.ui.playlists;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.local.PlaylistRepository;
import com.lcplayer.music.domain.model.MusicPlaylist;
import com.lcplayer.music.domain.model.Song;
import com.lcplayer.music.player.PlaybackController;
import com.lcplayer.music.ui.player.PlayerActivity;

import java.util.List;

public class PlaylistSongsActivity extends AppCompatActivity {

    public static final String EXTRA_PLAYLIST_ID =
            "extra_playlist_id";

    private PlaylistRepository repository;

    private String playlistId;

    private LinearLayout songsContainer;

    private TextView txtHeading;
    private TextView txtCount;
    private TextView txtEmpty;
    private TextView btnPlay;

    private List<Song> loadedSongs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_playlist_songs);

        playlistId = getIntent().getStringExtra(EXTRA_PLAYLIST_ID);

        if (playlistId == null) {
            finish();
            return;
        }

        repository = new PlaylistRepository(this);

        songsContainer = findViewById(R.id.playlistSongsContainer);

        txtHeading = findViewById(R.id.txtPlaylistSongsHeading);
        txtCount = findViewById(R.id.txtPlaylistSongCount);
        txtEmpty = findViewById(R.id.txtPlaylistSongsEmpty);
        btnPlay = findViewById(R.id.btnPlayPlaylist);

        findViewById(R.id.btnPlaylistSongsBack).setOnClickListener(v ->
                finish()
        );

        btnPlay.setOnClickListener(v -> playPlaylist(0));

        refreshSongs();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (repository != null && playlistId != null) {
            refreshSongs();
        }
    }

    private void refreshSongs() {

        MusicPlaylist playlist = null;

        for (MusicPlaylist item : repository.getPlaylists()) {

            if (playlistId.equals(item.getId())) {
                playlist = item;
                break;
            }
        }

        if (playlist == null) {
            finish();
            return;
        }

        txtHeading.setText(playlist.getName());

        loadedSongs = repository.getSongs(playlistId);

        txtCount.setText(
                loadedSongs.size() +
                        (loadedSongs.size() == 1 ? " song" : " songs")
        );

        boolean empty = loadedSongs.isEmpty();

        txtEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        btnPlay.setEnabled(!empty);
        btnPlay.setAlpha(empty ? 0.5f : 1f);

        displaySongs();
    }

    private void displaySongs() {

        songsContainer.removeAllViews();

        for (int i = 0; i < loadedSongs.size(); i++) {

            final int index = i;

            Song song = loadedSongs.get(i);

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
                    getColor(R.color.lc_surface)
            );

            LinearLayout row = new LinearLayout(this);

            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(14), dp(8), dp(14));

            LinearLayout information = new LinearLayout(this);

            information.setOrientation(LinearLayout.VERTICAL);

            LinearLayout.LayoutParams infoParams =
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    );

            TextView title = new TextView(this);

            title.setText(song.getTitle());
            title.setTextSize(14);
            title.setMaxLines(1);
            title.setEllipsize(
                    android.text.TextUtils.TruncateAt.END
            );
            title.setTextColor(getColor(R.color.lc_text_primary));
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView artist = new TextView(this);

            artist.setText(song.getArtist());
            artist.setTextSize(12);
            artist.setMaxLines(1);
            artist.setEllipsize(
                    android.text.TextUtils.TruncateAt.END
            );
            artist.setTextColor(getColor(R.color.lc_text_secondary));

            LinearLayout.LayoutParams artistParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            artistParams.topMargin = dp(5);

            information.addView(title);
            information.addView(artist, artistParams);

            row.addView(information, infoParams);

            TextView remove = new TextView(this);

            remove.setText("×");
            remove.setTextSize(25);
            remove.setTextColor(getColor(R.color.lc_text_secondary));
            remove.setGravity(Gravity.CENTER);
            remove.setMinWidth(dp(42));
            remove.setMinHeight(dp(42));
            remove.setContentDescription("Remove song from playlist");

            remove.setOnClickListener(v -> {

                repository.removeSong(
                        playlistId,
                        song.getStableKey()
                );

                refreshSongs();
            });

            row.addView(remove);

            card.addView(row);

            card.setClickable(true);
            card.setFocusable(true);

            card.setOnClickListener(v ->
                    playPlaylist(index)
            );

            songsContainer.addView(card);
        }
    }

    private void playPlaylist(int startIndex) {

        if (loadedSongs == null ||
                loadedSongs.isEmpty() ||
                startIndex < 0 ||
                startIndex >= loadedSongs.size()) {
            return;
        }

        for (Song song : loadedSongs) {

            if (song.getUri() == null) {

                Toast.makeText(
                        this,
                        "A song in this playlist has an invalid location",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }
        }

        PlaybackController.playQueue(
                this,
                loadedSongs,
                startIndex,
                new PlaybackController.Callback() {

                    @Override
                    public void onStarted() {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        startActivity(
                                new Intent(
                                        PlaylistSongsActivity.this,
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
                                PlaylistSongsActivity.this,
                                "Unable to start playlist: " +
                                        error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }
}



