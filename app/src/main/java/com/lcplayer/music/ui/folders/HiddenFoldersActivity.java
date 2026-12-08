
package com.lcplayer.music.ui.folders;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.lcplayer.music.R;
import com.lcplayer.music.data.local.LocalMusicRepository;
import com.lcplayer.music.domain.model.MusicFolder;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HiddenFoldersActivity extends AppCompatActivity {

    private LinearLayout folderContainer;
    private TextView txtFolderCount;
    private TextView txtEmptyFolders;
    private ProgressBar progressFolders;

    private LocalMusicRepository repository;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_hidden_folders);

        repository = new LocalMusicRepository(this);

        folderContainer = findViewById(R.id.hiddenFolderContainer);
        txtFolderCount = findViewById(R.id.txtHiddenFolderCount);
        txtEmptyFolders = findViewById(R.id.txtEmptyHiddenFolders);
        progressFolders = findViewById(R.id.progressHiddenFolders);

        findViewById(R.id.btnHiddenBack).setOnClickListener(v ->
                finish()
        );

        loadHiddenFolders();
    }

    private void loadHiddenFolders() {

        progressFolders.setVisibility(View.VISIBLE);
        txtEmptyFolders.setVisibility(View.GONE);
        folderContainer.removeAllViews();

        txtFolderCount.setText("Loading hidden folders...");

        executor.execute(() -> {

            List<MusicFolder> folders =
                    repository.getHiddenFolders();

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                progressFolders.setVisibility(View.GONE);

                if (folders.isEmpty()) {

                    txtFolderCount.setText("No hidden folders");

                    txtEmptyFolders.setText(
                            "Folders you hide will appear here."
                    );

                    txtEmptyFolders.setVisibility(View.VISIBLE);

                    return;
                }

                txtFolderCount.setText(
                        folders.size() + " hidden folders"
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
            TextView visibilityButton =
                    item.findViewById(R.id.btnFolderVisibility);

            name.setText(folder.getName());

            count.setText(
                    folder.getSongCount() + " audio files"
            );

            visibilityButton.setText("Show");

            visibilityButton.setOnClickListener(v -> {

                repository.unhideFolder(folder.getRelativePath());

                Toast.makeText(
                        this,
                        folder.getName() + " restored",
                        Toast.LENGTH_SHORT
                ).show();

                loadHiddenFolders();
            });

            folderContainer.addView(item);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
