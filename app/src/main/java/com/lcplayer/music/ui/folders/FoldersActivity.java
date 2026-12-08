
package com.lcplayer.music.ui.folders;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.lcplayer.music.R;
import com.lcplayer.music.data.local.LocalMusicRepository;
import com.lcplayer.music.domain.model.MusicFolder;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FoldersActivity extends AppCompatActivity {

    private LinearLayout folderContainer;
    private TextView txtFolderCount;
    private TextView txtEmptyFolders;
    private ProgressBar progressFolders;

    private LocalMusicRepository repository;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {

                        if (granted) {
                            loadFolders();
                        } else {
                            showPermissionMessage();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_folders);

        repository = new LocalMusicRepository(this);

        folderContainer = findViewById(R.id.folderContainer);
        txtFolderCount = findViewById(R.id.txtFolderCount);
        txtEmptyFolders = findViewById(R.id.txtEmptyFolders);
        progressFolders = findViewById(R.id.progressFolders);

        findViewById(R.id.btnRefresh).setOnClickListener(v ->
                checkPermissionAndLoad()
        );

        findViewById(R.id.btnHiddenFolders).setOnClickListener(v -> {

            Intent intent = new Intent(
                    this,
                    HiddenFoldersActivity.class
            );

            startActivity(intent);
        });

        checkPermissionAndLoad();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (repository != null &&
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED) {

            loadFolders();
        }
    }

    private void checkPermissionAndLoad() {

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_AUDIO
        ) == PackageManager.PERMISSION_GRANTED) {

            loadFolders();

        } else {

            permissionLauncher.launch(
                    Manifest.permission.READ_MEDIA_AUDIO
            );
        }
    }

    private void loadFolders() {

        progressFolders.setVisibility(View.VISIBLE);
        txtEmptyFolders.setVisibility(View.GONE);
        folderContainer.removeAllViews();

        txtFolderCount.setText("Scanning audio...");

        executor.execute(() -> {

            List<MusicFolder> folders =
                    repository.getFolders();

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                progressFolders.setVisibility(View.GONE);

                if (folders.isEmpty()) {

                    txtFolderCount.setText("No visible folders");

                    txtEmptyFolders.setText(
                            "No visible audio folders found. " +
                                    "Check Hidden Folders if you have hidden some."
                    );

                    txtEmptyFolders.setVisibility(View.VISIBLE);

                    return;
                }

                txtFolderCount.setText(
                        folders.size() + " visible folders"
                );

                displayFolders(folders);
            });
        });
    }

    private void displayFolders(List<MusicFolder> folders) {

        folderContainer.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);

        for (MusicFolder folder : folders) {

            View item = inflater.inflate(
                    R.layout.item_music_folder,
                    folderContainer,
                    false
            );

            TextView name = item.findViewById(R.id.txtFolderName);
            TextView count = item.findViewById(R.id.txtSongCount);
            TextView hideButton =
                    item.findViewById(R.id.btnFolderVisibility);

            name.setText(folder.getName());

            count.setText(
                    folder.getSongCount() + " audio files"
            );

            hideButton.setText("Hide");

            hideButton.setOnClickListener(v -> {

                repository.hideFolder(folder.getRelativePath());

                Toast.makeText(
                        this,
                        folder.getName() + " hidden",
                        Toast.LENGTH_SHORT
                ).show();

                loadFolders();
            });

            item.setOnClickListener(v -> {

                Intent intent = new Intent(
                        this,
                        FolderSongsActivity.class
                );

                intent.putExtra(
                        FolderSongsActivity.EXTRA_FOLDER_NAME,
                        folder.getName()
                );

                intent.putExtra(
                        FolderSongsActivity.EXTRA_FOLDER_PATH,
                        folder.getRelativePath()
                );

                startActivity(intent);
            });

            folderContainer.addView(item);
        }
    }

    private void showPermissionMessage() {

        progressFolders.setVisibility(View.GONE);

        txtFolderCount.setText("Audio access is required");

        txtEmptyFolders.setText(
                "Allow audio access to discover audio files on your device."
        );

        txtEmptyFolders.setVisibility(View.VISIBLE);

        Toast.makeText(
                this,
                "Audio permission is required",
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
