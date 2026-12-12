
package com.lcplayer.music.ui.playlists;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.local.PlaylistRepository;
import com.lcplayer.music.domain.model.MusicPlaylist;

import java.util.List;

public class PlaylistActivity extends AppCompatActivity {

    private PlaylistRepository repository;

    private LinearLayout playlistsContainer;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_playlists);

        repository = new PlaylistRepository(this);

        playlistsContainer = findViewById(R.id.playlistsContainer);
        txtEmpty = findViewById(R.id.txtPlaylistsEmpty);

        findViewById(R.id.btnPlaylistsBack).setOnClickListener(v ->
                finish()
        );

        findViewById(R.id.btnCreatePlaylist).setOnClickListener(v ->
                showCreateDialog()
        );

        refreshPlaylists();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (repository != null) {
            refreshPlaylists();
        }
    }

    private void showCreateDialog() {

        EditText input = new EditText(this);

        input.setSingleLine(true);
        input.setHint("Playlist name");
        input.setInputType(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        int padding = dp(20);

        input.setPadding(padding, dp(12), padding, dp(12));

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

                    String id = repository.createPlaylist(name);

                    if (id == null) {

                        Toast.makeText(
                                this,
                                "Unable to create playlist",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {
                        refreshPlaylists();
                    }
                })
                .show();
    }

    private void refreshPlaylists() {

        playlistsContainer.removeAllViews();

        List<MusicPlaylist> playlists = repository.getPlaylists();

        txtEmpty.setVisibility(
                playlists.isEmpty() ? View.VISIBLE : View.GONE
        );

        for (MusicPlaylist playlist : playlists) {

            MaterialCardView card = new MaterialCardView(this);

            LinearLayout.LayoutParams cardParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            cardParams.bottomMargin = dp(10);

            card.setLayoutParams(cardParams);
            card.setRadius(dp(16));
            card.setCardElevation(0);
            card.setCardBackgroundColor(
                    getColor(R.color.lc_surface)
            );

            LinearLayout row = new LinearLayout(this);

            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(17), dp(12), dp(17));

            TextView icon = new TextView(this);

            icon.setText("♫");
            icon.setTextSize(25);
            icon.setTextColor(getColor(R.color.lc_primary));
            icon.setGravity(Gravity.CENTER);

            LinearLayout.LayoutParams iconParams =
                    new LinearLayout.LayoutParams(dp(45), dp(45));

            row.addView(icon, iconParams);

            LinearLayout details = new LinearLayout(this);

            details.setOrientation(LinearLayout.VERTICAL);

            LinearLayout.LayoutParams detailParams =
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    );

            detailParams.leftMargin = dp(12);

            TextView name = new TextView(this);

            name.setText(playlist.getName());
            name.setTextSize(15);
            name.setMaxLines(1);
            name.setTextColor(getColor(R.color.lc_text_primary));
            name.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView count = new TextView(this);

            count.setText(playlist.getSongCount() + " songs");
            count.setTextSize(12);
            count.setTextColor(getColor(R.color.lc_text_secondary));

            LinearLayout.LayoutParams countParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            countParams.topMargin = dp(5);

            details.addView(name);
            details.addView(count, countParams);

            row.addView(details, detailParams);

            TextView more = new TextView(this);

            more.setText("⋮");
            more.setTextSize(25);
            more.setTextColor(getColor(R.color.lc_text_secondary));
            more.setGravity(Gravity.CENTER);

            more.setMinWidth(dp(36));
            more.setMinHeight(dp(42));

            more.setOnClickListener(v ->
                    showPlaylistOptions(playlist)
            );

            row.addView(more);

            card.addView(row);

            card.setClickable(true);
            card.setFocusable(true);

            card.setOnClickListener(v -> {

                Intent intent = new Intent(
                        this,
                        PlaylistSongsActivity.class
                );

                intent.putExtra(
                        PlaylistSongsActivity.EXTRA_PLAYLIST_ID,
                        playlist.getId()
                );

                startActivity(intent);
            });

            playlistsContainer.addView(card);
        }
    }

    private void showPlaylistOptions(MusicPlaylist playlist) {

        String[] options = {
                "Rename",
                "Delete"
        };

        new AlertDialog.Builder(this)
                .setTitle(playlist.getName())
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        showRenameDialog(playlist);
                    } else {
                        confirmDelete(playlist);
                    }
                })
                .show();
    }

    private void showRenameDialog(MusicPlaylist playlist) {

        EditText input = new EditText(this);

        input.setSingleLine(true);
        input.setText(playlist.getName());
        input.setSelectAllOnFocus(true);

        new AlertDialog.Builder(this)
                .setTitle("Rename playlist")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {

                    boolean success = repository.renamePlaylist(
                            playlist.getId(),
                            input.getText().toString()
                    );

                    if (!success) {

                        Toast.makeText(
                                this,
                                "Enter a valid playlist name",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    refreshPlaylists();
                })
                .show();
    }

    private void confirmDelete(MusicPlaylist playlist) {

        new AlertDialog.Builder(this)
                .setTitle("Delete playlist?")
                .setMessage(
                        "Delete \"" + playlist.getName() +
                                "\" and its saved song list?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {

                    repository.deletePlaylist(playlist.getId());

                    refreshPlaylists();
                })
                .show();
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }
}
