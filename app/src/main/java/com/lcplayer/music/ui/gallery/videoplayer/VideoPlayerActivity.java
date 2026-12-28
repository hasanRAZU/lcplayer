
package com.lcplayer.music.ui.gallery.videoplayer;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryVideo;
import com.lcplayer.music.data.gallery.GalleryVideoFolder;
import com.lcplayer.music.data.gallery.GalleryVideoRepository;
import com.lcplayer.music.ui.gallery.GalleryVideoAdapter;
import com.lcplayer.music.ui.gallery.GalleryVideoFolderAdapter;
import com.lcplayer.music.ui.gallery.GalleryVideoPlayerActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideoPlayerActivity extends AppCompatActivity {

    private RecyclerView recyclerVideoPlayer;

    private TextView txtHeading;
    private TextView txtCount;
    private TextView txtEmpty;
    private TextView txtSelectedVideoCount;

    private ImageButton btnBack;

    private View selectionToolbar;

    private Button btnSelectAll;
    private Button btnShare;
    private Button btnDelete;
    private Button btnCancelSelection;

    private GalleryVideoRepository repository;
    private GalleryVideoFolderAdapter folderAdapter;
    private GalleryVideoAdapter videoAdapter;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private ActivityResultLauncher<IntentSenderRequest> deleteLauncher;

    private boolean destroyed = false;
    private int operationId = 0;

    private String selectedFolderId;
    private String selectedFolderName;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        deleteLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Toast.makeText(
                                this,
                                "Selected videos permanently deleted",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    if (selectedFolderId != null) {
                        loadVideosInFolder(
                                selectedFolderId,
                                selectedFolderName
                        );
                    }
                }
        );

        setContentView(R.layout.activity_video_player);

        recyclerVideoPlayer = findViewById(R.id.recyclerVideoPlayer);

        txtHeading = findViewById(R.id.txtVideoPlayerHeading);
        txtCount = findViewById(R.id.txtVideoPlayerCount);
        txtEmpty = findViewById(R.id.txtVideoPlayerEmpty);
        txtSelectedVideoCount = findViewById(R.id.txtSelectedVideoCount);

        btnBack = findViewById(R.id.btnVideoPlayerBack);

        selectionToolbar = findViewById(R.id.videoSelectionToolbar);

        btnSelectAll = findViewById(R.id.btnSelectAllVideos);
        btnShare = findViewById(R.id.btnShareSelectedVideos);
        btnDelete = findViewById(R.id.btnDeleteSelectedVideos);
        btnCancelSelection = findViewById(R.id.btnCancelVideoSelection);

        repository = new GalleryVideoRepository(this);

        folderAdapter = new GalleryVideoFolderAdapter(
                getContentResolver(),
                this::openFolder
        );

        videoAdapter = new GalleryVideoAdapter(
                getContentResolver(),
                (video, position) -> openVideo(position),
                selectedCount -> updateSelectionToolbar(selectedCount)
        );

        recyclerVideoPlayer.setLayoutManager(
                new GridLayoutManager(this, 2)
        );

        recyclerVideoPlayer.setHasFixedSize(true);

        btnBack.setOnClickListener(v -> handleBack());

        btnSelectAll.setOnClickListener(v -> {
            if (videoAdapter.getSelectedCount()
                    == videoAdapter.getVideos().size()) {
                videoAdapter.clearSelection();
            } else {
                videoAdapter.selectAll();
            }
        });

        btnShare.setOnClickListener(v -> shareSelectedVideos());

        btnDelete.setOnClickListener(v -> confirmPermanentDeletion());

        btnCancelSelection.setOnClickListener(v ->
                videoAdapter.clearSelection()
        );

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

    private void updateSelectionToolbar(int selectedCount) {

        boolean selectionMode = selectedCount > 0;

        selectionToolbar.setVisibility(
                selectionMode ? View.VISIBLE : View.GONE
        );

        txtSelectedVideoCount.setText(
                selectedCount + (selectedCount == 1
                        ? " selected"
                        : " selected")
        );

        int totalCount = videoAdapter.getVideos().size();

        btnSelectAll.setText(
                totalCount > 0 && selectedCount == totalCount
                        ? "Deselect All"
                        : "Select All"
        );
    }

    private void loadFolders() {

        final int id = ++operationId;

        if (videoAdapter != null) {
            videoAdapter.clearSelection();
        }

        selectedFolderId = null;
        selectedFolderName = null;

        txtHeading.setText("Video Player");
        txtCount.setText("Loading video folders...");
        txtEmpty.setVisibility(View.GONE);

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
                        count == 0 ? View.VISIBLE : View.GONE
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

        videoAdapter.clearSelection();

        txtHeading.setText(
                folderName == null ? "Videos" : folderName
        );

        txtCount.setText("Loading videos...");
        txtEmpty.setVisibility(View.GONE);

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
                        count == 0 ? View.VISIBLE : View.GONE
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

    private void shareSelectedVideos() {

        List<GalleryVideo> selectedVideos =
                videoAdapter.getSelectedVideos();

        if (selectedVideos.isEmpty()) {
            return;
        }

        ArrayList<Uri> uris = new ArrayList<>();

        for (GalleryVideo video : selectedVideos) {
            uris.add(video.getUri());
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);

        shareIntent.setType("video/*");
        shareIntent.putParcelableArrayListExtra(
                Intent.EXTRA_STREAM,
                uris
        );

        ClipData clipData = ClipData.newUri(
                getContentResolver(),
                selectedVideos.get(0).getDisplayName(),
                uris.get(0)
        );

        for (int i = 1; i < uris.size(); i++) {
            clipData.addItem(
                    new ClipData.Item(uris.get(i))
            );
        }

        shareIntent.setClipData(clipData);

        shareIntent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
        );

        startActivity(
                Intent.createChooser(
                        shareIntent,
                        "Share videos"
                )
        );
    }

    private void confirmPermanentDeletion() {

        List<GalleryVideo> selectedVideos =
                videoAdapter.getSelectedVideos();

        if (selectedVideos.isEmpty()) {
            return;
        }

        int count = selectedVideos.size();

        new AlertDialog.Builder(this)
                .setTitle("Permanently delete videos?")
                .setMessage(
                        "Are you sure you want to permanently delete "
                                + count
                                + (count == 1 ? " video?" : " videos?")
                                + "\n\nThis action cannot be undone."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        requestPermanentDeletion(selectedVideos)
                )
                .show();
    }

    private void requestPermanentDeletion(
            List<GalleryVideo> selectedVideos
    ) {

        ArrayList<Uri> uris = new ArrayList<>();

        for (GalleryVideo video : selectedVideos) {
            uris.add(video.getUri());
        }

        try {
            IntentSenderRequest request =
                    new IntentSenderRequest.Builder(
                            MediaStore.createDeleteRequest(
                                    getContentResolver(),
                                    uris
                            ).getIntentSender()
                    ).build();

            deleteLauncher.launch(request);

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to request video deletion: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void handleBack() {

        if (videoAdapter != null && videoAdapter.isSelectionMode()) {
            videoAdapter.clearSelection();
            return;
        }

        if (selectedFolderId != null) {
            loadFolders();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {

        if (videoAdapter != null && videoAdapter.isSelectionMode()) {
            videoAdapter.clearSelection();
            return;
        }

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

        if (videoAdapter != null) {
            videoAdapter.shutdown();
        }

        super.onDestroy();
    }
}
