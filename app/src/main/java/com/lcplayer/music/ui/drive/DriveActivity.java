
package com.lcplayer.music.ui.drive;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.common.util.concurrent.ListenableFuture;

import com.lcplayer.music.R;
import com.lcplayer.music.data.remote.drive.DriveExecutor;
import com.lcplayer.music.data.remote.drive.DriveFile;
import com.lcplayer.music.data.remote.drive.DriveFolderLinkParser;
import com.lcplayer.music.data.remote.drive.DriveMusicDataSource;
import com.lcplayer.music.data.remote.drive.DriveSavedLinkStore;
import com.lcplayer.music.domain.model.Song;
import com.lcplayer.music.player.PlaybackService;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.json.JSONException;

@UnstableApi
public class DriveActivity extends AppCompatActivity {

    // Screen containers
    private View layoutDriveLibrary;
    private View layoutAddDriveLink;
    private View layoutDriveBrowser;

    // Library screen
    private RecyclerView recyclerDriveLinks;
    private MaterialButton btnAddDriveLink;

    // Add link screen
    private MaterialButton btnCancelAddDrive;
    private MaterialButton btnSaveDriveLink;
    private TextInputEditText edtDriveLabel;
    private TextInputEditText edtDriveLink;
    private TextView txtAddDriveStatus;

    // Browser screen
    private MaterialButton btnBackDriveLibrary;
    private TextView txtCurrentDriveFolder;
    private ProgressBar progressDrive;
    private TextView txtDriveStatus;
    private RecyclerView recyclerDriveSongs;

    private DriveSongAdapter songAdapter;
    private DriveMusicDataSource dataSource;

    private DriveLinkAdapter linkAdapter;

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController mediaController;

    private String currentFolderId;
    private String currentFolderName;

    private final Deque<FolderEntry> folderStack =
            new ArrayDeque<>();

    private static class FolderEntry {

        final String id;
        final String name;

        FolderEntry(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drive);

        initializeViews();
        setupLibrary();
        setupBrowser();
        setupClickListeners();
        setupBackNavigation();

        showLibrary();
        connectMediaController();
    }

    private void initializeViews() {

        layoutDriveLibrary =
                findViewById(R.id.layoutDriveLibrary);

        layoutAddDriveLink =
                findViewById(R.id.layoutAddDriveLink);

        layoutDriveBrowser =
                findViewById(R.id.layoutDriveBrowser);

        recyclerDriveLinks =
                findViewById(R.id.recyclerDriveLinks);

        btnAddDriveLink =
                findViewById(R.id.btnAddDriveLink);

        btnCancelAddDrive =
                findViewById(R.id.btnCancelAddDrive);

        btnSaveDriveLink =
                findViewById(R.id.btnSaveDriveLink);

        edtDriveLabel =
                findViewById(R.id.edtDriveLabel);

        edtDriveLink =
                findViewById(R.id.edtDriveLink);

        txtAddDriveStatus =
                findViewById(R.id.txtAddDriveStatus);

        btnBackDriveLibrary =
                findViewById(R.id.btnBackDriveLibrary);

        txtCurrentDriveFolder =
                findViewById(R.id.txtCurrentDriveFolder);

        progressDrive =
                findViewById(R.id.progressDrive);

        txtDriveStatus =
                findViewById(R.id.txtDriveStatus);

        recyclerDriveSongs =
                findViewById(R.id.recyclerDriveSongs);

        dataSource = new DriveMusicDataSource();
    }

    private void setupLibrary() {

        recyclerDriveLinks.setLayoutManager(
                new LinearLayoutManager(this)
        );

        linkAdapter = new DriveLinkAdapter();

        recyclerDriveLinks.setAdapter(linkAdapter);

        refreshSavedLinks();
    }

    private void setupBrowser() {

        recyclerDriveSongs.setLayoutManager(
                new LinearLayoutManager(this)
        );

        songAdapter = new DriveSongAdapter(
                this::playSong,
                this::openFolder
        );

        recyclerDriveSongs.setAdapter(songAdapter);
    }

    private void setupClickListeners() {

        btnAddDriveLink.setOnClickListener(v -> showAddLinkScreen());

        btnCancelAddDrive.setOnClickListener(v -> showLibrary());

        btnSaveDriveLink.setOnClickListener(v -> saveDriveLink());

        btnBackDriveLibrary.setOnClickListener(v -> handleBrowserBack());
    }

    private void setupBackNavigation() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        if (layoutAddDriveLink.getVisibility()
                                == View.VISIBLE) {

                            showLibrary();

                        } else if (layoutDriveBrowser.getVisibility()
                                == View.VISIBLE) {

                            handleBrowserBack();

                        } else {
                            finish();
                        }
                    }
                }
        );
    }

    private void showLibrary() {

        layoutDriveLibrary.setVisibility(View.VISIBLE);
        layoutAddDriveLink.setVisibility(View.GONE);
        layoutDriveBrowser.setVisibility(View.GONE);

        refreshSavedLinks();
    }

    private void showAddLinkScreen() {

        edtDriveLabel.setText("");
        edtDriveLink.setText("");
        txtAddDriveStatus.setText("");

        layoutDriveLibrary.setVisibility(View.GONE);
        layoutAddDriveLink.setVisibility(View.VISIBLE);
        layoutDriveBrowser.setVisibility(View.GONE);

        edtDriveLabel.requestFocus();
    }

    private void showBrowser(String folderName) {

        layoutDriveLibrary.setVisibility(View.GONE);
        layoutAddDriveLink.setVisibility(View.GONE);
        layoutDriveBrowser.setVisibility(View.VISIBLE);

        currentFolderName = folderName;
        txtCurrentDriveFolder.setText(folderName);
    }

    private void refreshSavedLinks() {

        linkAdapter.setLinks(
                DriveSavedLinkStore.getSavedLinks(this)
        );
    }

    private void saveDriveLink() {

        String label = edtDriveLabel.getText() == null
                ? ""
                : edtDriveLabel.getText().toString().trim();

        String url = edtDriveLink.getText() == null
                ? ""
                : edtDriveLink.getText().toString().trim();

        if (label.isEmpty()) {
            edtDriveLabel.setError("Enter a folder label");
            return;
        }

        if (url.isEmpty()) {
            edtDriveLink.setError("Enter a Google Drive folder link");
            return;
        }

        try {
            DriveFolderLinkParser.extractFolderId(url);
        } catch (IllegalArgumentException e) {
            edtDriveLink.setError(e.getMessage());
            return;
        }

        boolean saved = DriveSavedLinkStore.saveLink(
                this,
                label,
                url
        );

        if (saved) {

            showLibrary();

        } else {

            txtAddDriveStatus.setText(
                    "Unable to save link. It may already exist."
            );
        }
    }

    private void openSavedLink(
            DriveSavedLinkStore.SavedLink savedLink
    ) {

        final String folderId;

        try {
            folderId = DriveFolderLinkParser.extractFolderId(
                    savedLink.getUrl()
            );
        } catch (IllegalArgumentException e) {

            txtAddDriveStatus.setText(e.getMessage());
            return;
        }

        folderStack.clear();
        currentFolderId = null;

        showBrowser(savedLink.getLabel());

        loadFolderById(folderId, savedLink.getLabel());
    }

    private void connectMediaController() {

        SessionToken sessionToken = new SessionToken(
                this,
                new ComponentName(this, PlaybackService.class)
        );

        controllerFuture = new MediaController.Builder(
                this,
                sessionToken
        ).buildAsync();

        controllerFuture.addListener(() -> {

            try {
                mediaController = controllerFuture.get();

            } catch (Exception e) {

                runOnUiThread(() -> {

                    if (txtDriveStatus != null) {
                        txtDriveStatus.setText(
                                "Unable to connect to player: "
                                        + e.getMessage()
                        );
                    }
                });
            }

        }, getMainExecutor());
    }

    private void playSong(Song song) {

        if (mediaController == null) {

            txtDriveStatus.setText(
                    "Player is not ready. Please try again."
            );

            return;
        }

        MediaItem mediaItem = new MediaItem.Builder()
                .setUri(song.getUri())
                .setMediaId(song.getStableKey())
                .setMediaMetadata(
                        new MediaMetadata.Builder()
                                .setTitle(song.getTitle())
                                .setArtist(song.getArtist())
                                .setAlbumTitle(song.getRelativePath())
                                .build()
                )
                .build();

        mediaController.setMediaItem(mediaItem);
        mediaController.prepare();
        mediaController.play();

        txtDriveStatus.setText(
                "Playing: " + song.getTitle()
        );
    }

    private void openFolder(
            String folderId,
            String folderName
    ) {

        if (folderId == null || folderId.trim().isEmpty()) {

            txtDriveStatus.setText("Invalid folder ID.");
            return;
        }

        if (currentFolderId == null) {
            return;
        }

        folderStack.push(
                new FolderEntry(
                        currentFolderId,
                        currentFolderName
                )
        );

        loadFolderById(folderId, folderName);
    }

    private void handleBrowserBack() {

        if (!folderStack.isEmpty()) {

            FolderEntry parent = folderStack.pop();

            loadFolderById(parent.id, parent.name);

        } else {

            currentFolderId = null;
            currentFolderName = null;

            showLibrary();
        }
    }

    private void loadFolderById(
            String folderId,
            String folderName
    ) {

        setLoading(true);

        txtCurrentDriveFolder.setText(folderName);
        txtDriveStatus.setText("Loading folder...");

        DriveExecutor.get().execute(() -> {

            try {

                List<DriveFile> files =
                        dataSource.getFolderContentsById(folderId);

                runOnUiThread(() -> {

                    setLoading(false);

                    currentFolderId = folderId;
                    currentFolderName = folderName;

                    txtCurrentDriveFolder.setText(folderName);

                    songAdapter.setFiles(files);

                    showFolderStatus(files);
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

    private void showFolderStatus(List<DriveFile> files) {

        int audioCount = 0;
        int folderCount = 0;

        for (DriveFile file : files) {

            if (file.isAudio()) {
                audioCount++;
            } else if (file.isFolder()) {
                folderCount++;
            }
        }

        txtDriveStatus.setText(
                audioCount + " audio files • "
                        + folderCount + " folders"
        );
    }

    private void setLoading(boolean loading) {

        progressDrive.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnBackDriveLibrary.setEnabled(!loading);
        recyclerDriveSongs.setEnabled(!loading);
    }

    @Override
    protected void onDestroy() {

        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }

        mediaController = null;

        super.onDestroy();
    }

    // Simple adapter for the saved Drive Library links.
    private class DriveLinkAdapter
            extends RecyclerView.Adapter<DriveLinkAdapter.LinkViewHolder> {

        private List<DriveSavedLinkStore.SavedLink> links =
                new java.util.ArrayList<>();

        void setLinks(
                List<DriveSavedLinkStore.SavedLink> newLinks
        ) {

            links = newLinks;
            notifyDataSetChanged();
        }

        @SuppressLint("ResourceType")
        @Override
        public LinkViewHolder onCreateViewHolder(
                android.view.ViewGroup parent,
                int viewType
        ) {

            TextView textView = new TextView(
                    DriveActivity.this
            );

            int padding = (int) (
                    16 * getResources().getDisplayMetrics().density
            );

            textView.setPadding(
                    padding,
                    padding,
                    padding,
                    padding
            );

            textView.setTextSize(16);
            android.util.TypedValue typedValue = new android.util.TypedValue();

            getTheme().resolveAttribute(
                    com.google.android.material.R.attr.colorOnSurface,
                    typedValue,
                    true
            );

            textView.setTextColor(typedValue.data);

            textView.setBackgroundResource(
                    android.R.drawable.list_selector_background
            );

            RecyclerView.LayoutParams params =
                    new RecyclerView.LayoutParams(
                            RecyclerView.LayoutParams.MATCH_PARENT,
                            RecyclerView.LayoutParams.WRAP_CONTENT
                    );

            params.bottomMargin = padding / 2;

            textView.setLayoutParams(params);

            return new LinkViewHolder(textView);
        }

        @Override
        public void onBindViewHolder(
                LinkViewHolder holder,
                int position
        ) {

            DriveSavedLinkStore.SavedLink link =
                    links.get(position);

            String subtitle = link.isPermanent()
                    ? "Permanent folder"
                    : "Google Drive folder";

            holder.textView.setText(
                    link.getLabel() + "\n" + subtitle
            );

            holder.textView.setOnClickListener(v ->
                    openSavedLink(link)
            );
        }

        @Override
        public int getItemCount() {
            return links.size();
        }

        class LinkViewHolder extends RecyclerView.ViewHolder {

            final TextView textView;

            LinkViewHolder(TextView itemView) {
                super(itemView);
                textView = itemView;
            }
        }
    }
}
