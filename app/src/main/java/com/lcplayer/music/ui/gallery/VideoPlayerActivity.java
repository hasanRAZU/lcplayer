
package com.lcplayer.music.ui.gallery;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryVideo;
import com.lcplayer.music.data.gallery.GalleryVideoFolder;
import com.lcplayer.music.data.gallery.GalleryVideoRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideoPlayerActivity extends AppCompatActivity {

    private RecyclerView recyclerVideoPlayer;
    private TextView txtHeading;
    private TextView txtCount;
    private TextView txtEmpty;
    private ImageButton btnBack;

    private GalleryVideoRepository repository;
    private GalleryVideoFolderAdapter folderAdapter;
    private GalleryVideoAdapter videoAdapter;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean destroyed = false;
    private int operationId = 0;

    private String selectedFolderId;
    private String selectedFolderName;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_video_player);

        recyclerVideoPlayer = findViewById(R.id.recyclerVideoPlayer);
        txtHeading = findViewById(R.id.txtVideoPlayerHeading);
        txtCount = findViewById(R.id.txtVideoPlayerCount);
        txtEmpty = findViewById(R.id.txtVideoPlayerEmpty);
        btnBack = findViewById(R.id.btnVideoPlayerBack);

        repository = new GalleryVideoRepository(this);

        folderAdapter = new GalleryVideoFolderAdapter(
                getContentResolver(),
                this::openFolder
        );

        videoAdapter = new GalleryVideoAdapter(
                getContentResolver(),
                (video, position) -> openVideo(position)
        );

        recyclerVideoPlayer.setLayoutManager(
                new GridLayoutManager(this, 2)
        );

        recyclerVideoPlayer.setHasFixedSize(true);

        btnBack.setOnClickListener(v -> handleBack());

        if (savedInstanceState != null) {
            selectedFolderId = savedInstanceState.getString(
                    "selected_folder_id"
            );

            selectedFolderName = savedInstanceState.getString(
                    "selected_folder_name"
            );
        }

        if (selectedFolderId != null) {
            loadVideosInFolder(
                    selectedFolderId,
                    selectedFolderName
            );
        } else {
            loadFolders();
        }
    }

    private void loadFolders() {

        final int id = ++operationId;

        selectedFolderId = null;
        selectedFolderName = null;

        txtHeading.setText("Video Player");
        txtCount.setText("Loading video folders...");
        txtEmpty.setVisibility(android.view.View.GONE);

        recyclerVideoPlayer.setAdapter(folderAdapter);

        executor.execute(() -> {

            List<GalleryVideoFolder> folders =
                    repository.getGeneralVideoFolders();

            runOnUiThread(() -> {

                if (destroyed || isFinishing() || id != operationId) {
                    return;
                }

                folderAdapter.setFolders(folders);

                int count = folders.size();

                txtCount.setText(
                        count + (count == 1
                                ? " video folder"
                                : " video folders")
                );

                txtEmpty.setText("No video folders found");

                txtEmpty.setVisibility(
                        count == 0
                                ? android.view.View.VISIBLE
                                : android.view.View.GONE
                );
            });
        });
    }

    private void openFolder(GalleryVideoFolder folder) {

        if (folder == null) {
            return;
        }

        selectedFolderId = folder.getId();
        selectedFolderName = folder.getName();

        loadVideosInFolder(
                selectedFolderId,
                selectedFolderName
        );
    }

    private void loadVideosInFolder(
            String folderId,
            String folderName
    ) {

        if (folderId == null) {
            loadFolders();
            return;
        }

        final int id = ++operationId;

        txtHeading.setText(
                folderName == null ? "Videos" : folderName
        );

        txtCount.setText("Loading videos...");
        txtEmpty.setVisibility(android.view.View.GONE);

        recyclerVideoPlayer.setAdapter(videoAdapter);

        executor.execute(() -> {

            List<GalleryVideo> videos =
                    repository.getVideosByFolderId(folderId);

            runOnUiThread(() -> {

                if (destroyed || isFinishing() || id != operationId) {
                    return;
                }

                videoAdapter.setVideos(videos);

                int count = videos.size();

                txtCount.setText(
                        count + (count == 1 ? " video" : " videos")
                );

                txtEmpty.setText("No videos found in this folder");

                txtEmpty.setVisibility(
                        count == 0
                                ? android.view.View.VISIBLE
                                : android.view.View.GONE
                );
            });
        });
    }

    private void openVideo(int position) {

        List<GalleryVideo> videos = videoAdapter.getVideos();

        if (position < 0 || position >= videos.size()) {
            return;
        }

        ArrayList<String> videoUris = new ArrayList<>();
        ArrayList<String> videoNames = new ArrayList<>();

        for (GalleryVideo video : videos) {
            videoUris.add(video.getUri().toString());
            videoNames.add(video.getDisplayName());
        }

        Intent intent = new Intent(
                this,
                GalleryVideoPlayerActivity.class
        );

        intent.putStringArrayListExtra(
                GalleryVideoPlayerActivity.EXTRA_VIDEO_URIS,
                videoUris
        );

        intent.putStringArrayListExtra(
                GalleryVideoPlayerActivity.EXTRA_VIDEO_NAMES,
                videoNames
        );

        intent.putExtra(
                GalleryVideoPlayerActivity.EXTRA_SELECTED_POSITION,
                position
        );

        startActivity(intent);
    }

    private void handleBack() {

        if (selectedFolderId != null) {
            loadFolders();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {

        if (selectedFolderId != null) {
            loadFolders();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        outState.putString("selected_folder_id", selectedFolderId);
        outState.putString("selected_folder_name", selectedFolderName);

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {

        destroyed = true;
        operationId++;

        executor.shutdownNow();

        if (folderAdapter != null) {
            folderAdapter.shutdown();
        }

        super.onDestroy();
    }
}
