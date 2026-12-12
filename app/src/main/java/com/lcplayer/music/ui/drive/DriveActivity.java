
package com.lcplayer.music.ui.drive;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import com.lcplayer.music.R;
import com.lcplayer.music.data.remote.drive.DriveExecutor;
import com.lcplayer.music.data.remote.drive.DriveMusicDataSource;
import com.lcplayer.music.domain.model.Song;

import java.io.IOException;
import java.util.List;

import org.json.JSONException;

public class DriveActivity extends AppCompatActivity {

    private TextInputEditText edtDriveLink;
    private MaterialButton btnConnectDrive;
    private ProgressBar progressDrive;
    private TextView txtDriveStatus;
    private RecyclerView recyclerDriveSongs;

    private DriveSongAdapter adapter;
    private DriveMusicDataSource dataSource;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drive);

        initializeViews();
        setupRecyclerView();
        setupClickListeners();
    }

    private void initializeViews() {

        edtDriveLink = findViewById(R.id.edtDriveLink);
        btnConnectDrive = findViewById(R.id.btnConnectDrive);
        progressDrive = findViewById(R.id.progressDrive);
        txtDriveStatus = findViewById(R.id.txtDriveStatus);
        recyclerDriveSongs = findViewById(R.id.recyclerDriveSongs);

        dataSource = new DriveMusicDataSource();
    }

    private void setupRecyclerView() {

        recyclerDriveSongs.setLayoutManager(
                new LinearLayoutManager(this)
        );

        adapter = new DriveSongAdapter(song -> {
            txtDriveStatus.setText(
                    "Selected: " + song.getTitle()
            );
        });

        recyclerDriveSongs.setAdapter(adapter);
    }

    private void setupClickListeners() {

        btnConnectDrive.setOnClickListener(v -> connectFolder());
    }

    private void connectFolder() {

        String folderLink = edtDriveLink.getText() == null
                ? ""
                : edtDriveLink.getText().toString().trim();

        if (folderLink.isEmpty()) {
            edtDriveLink.setError("Enter a Google Drive folder link");
            return;
        }

        setLoading(true);
        txtDriveStatus.setText("Connecting to Google Drive...");

        DriveExecutor.get().execute(() -> {

            try {

                List<Song> songs =
                        dataSource.getSongs(folderLink);

                runOnUiThread(() -> {

                    setLoading(false);
                    adapter.setSongs(songs);

                    if (songs.isEmpty()) {
                        txtDriveStatus.setText(
                                "No audio files found in this folder."
                        );
                    } else {
                        txtDriveStatus.setText(
                                songs.size() + " audio files found."
                        );
                    }
                });

            } catch (IOException | JSONException |
                     IllegalArgumentException e) {

                runOnUiThread(() -> {

                    setLoading(false);

                    txtDriveStatus.setText(
                            "Unable to load folder: " + e.getMessage()
                    );
                });
            }
        });
    }

    private void setLoading(boolean loading) {

        progressDrive.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnConnectDrive.setEnabled(!loading);
    }
}
