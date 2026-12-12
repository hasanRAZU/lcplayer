
package com.lcplayer.music.ui.folders;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.lcplayer.music.R;
import com.lcplayer.music.data.local.FavouritesRepository;
import com.lcplayer.music.data.local.LocalMusicRepository;
import com.lcplayer.music.domain.model.Song;
import com.lcplayer.music.player.PlaybackController;
import com.lcplayer.music.ui.player.PlayerActivity;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.text.InputType;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import com.lcplayer.music.data.local.PlaylistRepository;
import com.lcplayer.music.domain.model.MusicPlaylist;


public class FolderSongsActivity extends AppCompatActivity {

    public static final String EXTRA_FOLDER_NAME = "extra_folder_name";
    public static final String EXTRA_FOLDER_PATH = "extra_folder_path";

    private LinearLayout songContainer;

    private TextView txtCurrentFolder;
    private TextView txtSongTotal;
    private TextView txtEmptySongs;

    private ProgressBar progressSongs;

    private LocalMusicRepository repository;
    private FavouritesRepository favouritesRepository;
    private PlaylistRepository playlistRepository;

    private List<Song> loadedSongs;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_folder_songs);

        repository = new LocalMusicRepository(this);
        favouritesRepository = new FavouritesRepository(this);
        playlistRepository = new PlaylistRepository(this);
        songContainer = findViewById(R.id.songContainer);

        txtCurrentFolder = findViewById(R.id.txtCurrentFolder);
        txtSongTotal = findViewById(R.id.txtSongTotal);
        txtEmptySongs = findViewById(R.id.txtEmptySongs);

        progressSongs = findViewById(R.id.progressSongs);

        String folderName = getIntent().getStringExtra(
                EXTRA_FOLDER_NAME
        );

        String folderPath = getIntent().getStringExtra(
                EXTRA_FOLDER_PATH
        );

        if (folderName == null || folderPath == null) {
            finish();
            return;
        }

        txtCurrentFolder.setText(folderName);

        loadSongs(folderPath);
    }

    private void loadSongs(String folderPath) {

        progressSongs.setVisibility(View.VISIBLE);
        txtEmptySongs.setVisibility(View.GONE);

        executor.execute(() -> {

            List<Song> songs =
                    repository.getSongsInFolder(folderPath);

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                progressSongs.setVisibility(View.GONE);

                txtSongTotal.setText(songs.size() + " songs");

                if (songs.isEmpty()) {
                    txtEmptySongs.setVisibility(View.VISIBLE);
                    return;
                }

                loadedSongs = songs;
                displaySongs(songs);
            });
        });
    }

    private void displaySongs(List<Song> songs) {

        songContainer.removeAllViews();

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
            content.setGravity(android.view.Gravity.CENTER_VERTICAL);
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

            heart.setTextSize(25);
            heart.setGravity(android.view.Gravity.CENTER);
            heart.setMinWidth(dp(42));
            heart.setMinHeight(dp(42));
            heart.setFocusable(true);
            heart.setClickable(true);

            updateHeart(heart, song);

            heart.setOnClickListener(v -> {

                favouritesRepository.toggleFavourite(song);
                updateHeart(heart, song);
            });

            content.addView(textContainer, textParams);
            content.addView(heart);

            TextView addToPlaylist = new TextView(this);

            addToPlaylist.setText("+");
            addToPlaylist.setTextSize(25);
            addToPlaylist.setGravity(android.view.Gravity.CENTER);
            addToPlaylist.setTextColor(getColor(R.color.lc_primary));
            addToPlaylist.setMinWidth(dp(42));
            addToPlaylist.setMinHeight(dp(42));
            addToPlaylist.setClickable(true);
            addToPlaylist.setFocusable(true);
            addToPlaylist.setContentDescription("Add to playlist");

            addToPlaylist.setOnClickListener(v ->
                    showAddToPlaylistDialog(song)
            );

            content.addView(addToPlaylist);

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
                                                FolderSongsActivity.this,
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
                                        FolderSongsActivity.this,
                                        "Unable to start playback: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                );
            });

            songContainer.addView(card);
        }
    }



    private void showAddToPlaylistDialog(Song song) {

        List<MusicPlaylist> playlists =
                playlistRepository.getPlaylists();

        if (playlists.isEmpty()) {

            showCreatePlaylistDialog(song);

            return;
        }

        String[] names = new String[playlists.size() + 1];

        for (int i = 0; i < playlists.size(); i++) {
            names[i] = playlists.get(i).getName();
        }

        names[playlists.size()] = "+ Create new playlist";

        new AlertDialog.Builder(this)
                .setTitle("Add to playlist")
                .setItems(names, (dialog, which) -> {

                    if (which == playlists.size()) {

                        showCreatePlaylistDialog(song);

                        return;
                    }

                    MusicPlaylist selected = playlists.get(which);

                    boolean added = playlistRepository.addSong(
                            selected.getId(),
                            song
                    );

                    Toast.makeText(
                            this,
                            added
                                    ? "Added to " + selected.getName()
                                    : "Song is already in this playlist",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .show();
    }

    private void showCreatePlaylistDialog(Song song) {

        EditText input = new EditText(this);

        input.setSingleLine(true);
        input.setHint("Playlist name");

        input.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        int padding = dp(20);

        input.setPadding(
                padding,
                dp(12),
                padding,
                dp(12)
        );

        new AlertDialog.Builder(this)
                .setTitle("Create playlist")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> {

                    String name = input.getText().toString().trim();

                    if (name.isEmpty()) {

                        Toast.makeText(
                                this,
                                "Enter a playlist name",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    String playlistId =
                            playlistRepository.createPlaylist(name);

                    if (playlistId == null) {

                        Toast.makeText(
                                this,
                                "Unable to create playlist",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    boolean added = playlistRepository.addSong(
                            playlistId,
                            song
                    );

                    Toast.makeText(
                            this,
                            added
                                    ? "Playlist created and song added"
                                    : "Playlist created, but song could not be added",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .show();
    }



    private void updateHeart(TextView heart, Song song) {

        boolean favourite =
                favouritesRepository.isFavourite(song);

        heart.setText(favourite ? "♥" : "♡");

        heart.setTextColor(
                getColor(
                        favourite
                                ? R.color.lc_primary
                                : R.color.lc_text_secondary
                )
        );
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density
        );
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (loadedSongs != null) {
            displaySongs(loadedSongs);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
