
package com.lcplayer.music.ui.drive;

import android.app.AlertDialog;
import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.content.Intent;
import com.lcplayer.music.ui.player.PlayerActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.common.util.concurrent.ListenableFuture;
import com.lcplayer.music.ui.player.PlayerActivity;
import com.lcplayer.music.data.local.LocalMusicRepository;
import com.lcplayer.music.R;
import com.lcplayer.music.data.remote.drive.DriveExecutor;
import com.lcplayer.music.data.remote.drive.DriveFile;
import com.lcplayer.music.data.remote.drive.DriveFolderLinkParser;
import com.lcplayer.music.data.remote.drive.DriveMusicDataSource;
import com.lcplayer.music.data.remote.drive.DriveSavedLinkStore;
import com.lcplayer.music.domain.model.Song;
import com.lcplayer.music.player.PlaybackService;
import com.lcplayer.music.data.remote.drive.DriveDownloadManager;
import com.lcplayer.music.data.remote.drive.DriveFile;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import com.lcplayer.music.data.remote.drive.DriveApiClient;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;

@UnstableApi
public class DriveActivity extends AppCompatActivity {

    private View layoutDriveLibrary;
    private View layoutAddDriveLink;
    private View layoutDriveBrowser;

    private RecyclerView recyclerDriveLinks;
    private MaterialButton btnAddDriveLink;

    private MaterialButton btnCancelAddDrive;
    private MaterialButton btnSaveDriveLink;
    private TextInputEditText edtDriveLabel;
    private TextInputEditText edtDriveLink;
    private TextView txtAddDriveStatus;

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

    private boolean showingHiddenLinks = false;
    private DriveDownloadManager downloadManager;
    private final Map<String, DriveApiClient.DownloadHandle>
            activeDownloads = new HashMap<>();

    private final Deque<FolderEntry> folderStack = new ArrayDeque<>();
    public static final String EXTRA_OPEN_FOLDER_ID =
            "com.lcplayer.music.extra.OPEN_DRIVE_FOLDER_ID";

    public static final String EXTRA_OPEN_FOLDER_NAME =
            "com.lcplayer.music.extra.OPEN_DRIVE_FOLDER_NAME";
    private LocalMusicRepository localMusicRepository;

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

        String targetFolderId =
                getIntent().getStringExtra(EXTRA_OPEN_FOLDER_ID);

        String targetFolderName =
                getIntent().getStringExtra(EXTRA_OPEN_FOLDER_NAME);

        if (targetFolderId != null && !targetFolderId.trim().isEmpty()) {
            String folderName = targetFolderName == null ||
                    targetFolderName.trim().isEmpty()
                    ? "Google Drive"
                    : targetFolderName;

            showBrowser(folderName);
            loadFolderById(targetFolderId, folderName);
        }

        connectMediaController();
    }

    private void initializeViews() {

        layoutDriveLibrary = findViewById(R.id.layoutDriveLibrary);
        layoutAddDriveLink = findViewById(R.id.layoutAddDriveLink);
        layoutDriveBrowser = findViewById(R.id.layoutDriveBrowser);

        recyclerDriveLinks = findViewById(R.id.recyclerDriveLinks);
        btnAddDriveLink = findViewById(R.id.btnAddDriveLink);

        btnCancelAddDrive = findViewById(R.id.btnCancelAddDrive);
        btnSaveDriveLink = findViewById(R.id.btnSaveDriveLink);
        edtDriveLabel = findViewById(R.id.edtDriveLabel);
        edtDriveLink = findViewById(R.id.edtDriveLink);
        txtAddDriveStatus = findViewById(R.id.txtAddDriveStatus);

        btnBackDriveLibrary = findViewById(R.id.btnBackDriveLibrary);
        txtCurrentDriveFolder = findViewById(R.id.txtCurrentDriveFolder);
        progressDrive = findViewById(R.id.progressDrive);
        txtDriveStatus = findViewById(R.id.txtDriveStatus);
        recyclerDriveSongs = findViewById(R.id.recyclerDriveSongs);
        downloadManager = new DriveDownloadManager(this);

        dataSource = new DriveMusicDataSource();
        localMusicRepository = new LocalMusicRepository(this);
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
                this::openFolder,
                localMusicRepository,
                this::downloadSong
        );

        recyclerDriveSongs.setAdapter(songAdapter);
    }

    private void downloadSong(DriveFile file) {

        if (file == null || downloadManager == null) {
            return;
        }

        String fileId = file.getId();

        // If already downloading, clicking again cancels it.
        DriveApiClient.DownloadHandle existingHandle =
                activeDownloads.get(fileId);

        if (existingHandle != null) {

            existingHandle.cancel();

            txtDriveStatus.setText(
                    "Cancelling download: " + file.getName()
            );

            return;
        }

        // Start a new download.
        DriveApiClient.DownloadHandle downloadHandle =
                new DriveApiClient.DownloadHandle();

        activeDownloads.put(fileId, downloadHandle);

        songAdapter.setDownloading(fileId, true);

        txtDriveStatus.setText(
                "Downloading: " + file.getName()
        );

        DriveExecutor.get().execute(() -> {

            try {

                downloadManager.download(
                        file,

                        percentage -> runOnUiThread(() -> {

                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            songAdapter.setDownloadProgress(
                                    fileId,
                                    percentage
                            );

                            if (percentage >= 0) {
                                txtDriveStatus.setText(
                                        "Downloading " + file.getName()
                                                + " — " + percentage + "%"
                                );
                            }
                        }),

                        downloadHandle
                );

                runOnUiThread(() ->
                        finishDownload(
                                file,
                                downloadHandle,
                                true,
                                null
                        )
                );

            } catch (Exception e) {

                runOnUiThread(() ->
                        finishDownload(
                                file,
                                downloadHandle,
                                false,
                                e.getMessage()
                        )
                );
            }
        });
    }

    private void finishDownload(
            DriveFile file,
            DriveApiClient.DownloadHandle handle,
            boolean success,
            String errorMessage
    ) {

        String fileId = file.getId();

        // Remove only the handle belonging to this download.
        if (activeDownloads.get(fileId) == handle) {
            activeDownloads.remove(fileId);
        }

        if (isFinishing() || isDestroyed()) {
            return;
        }

        songAdapter.setDownloading(fileId, false);

        if (success) {

            songAdapter.refreshLocalStatus();

            txtDriveStatus.setText(
                    "Downloaded: " + file.getName()
            );

        } else if (handle.isCancelled()) {

            txtDriveStatus.setText(
                    "Download cancelled: " + file.getName()
            );

        } else {

            txtDriveStatus.setText(
                    "Download failed: "
                            + (errorMessage == null
                            ? "Unknown error"
                            : errorMessage)
            );
        }
    }

    private void setupClickListeners() {

        btnAddDriveLink.setOnClickListener(v -> showAddLinkScreen());
        btnCancelAddDrive.setOnClickListener(v -> showLibrary());
        btnSaveDriveLink.setOnClickListener(v -> saveDriveLink());
        //btnBackDriveLibrary.setOnClickListener(v -> handleBrowserBack());
    }

    private void setupBackNavigation() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        if (layoutAddDriveLink.getVisibility() == View.VISIBLE) {
                            showLibrary();

                        } else if (layoutDriveBrowser.getVisibility() == View.VISIBLE) {
                            handleBrowserBack();

                        } else if (showingHiddenLinks) {
                            showingHiddenLinks = false;
                            refreshSavedLinks();

                        } else {
                            finish();
                        }
                    }
                }
        );
    }

    private void showLibrary() {

        showingHiddenLinks = false;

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

        if (showingHiddenLinks) {
            linkAdapter.setLinks(
                    DriveSavedLinkStore.getHiddenLinks(this)
            );
        } else {
            linkAdapter.setLinks(
                    DriveSavedLinkStore.getSavedLinks(this)
            );
        }
    }

    private void toggleHiddenLinks() {

        showingHiddenLinks = !showingHiddenLinks;
        refreshSavedLinks();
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

        if (currentFolderId == null ||
                currentFolderId.trim().isEmpty()) {
            txtDriveStatus.setText("Drive folder is not available.");
            return;
        }

        final String folderId = currentFolderId;
        final String folderName = currentFolderName;

        txtDriveStatus.setText("Preparing playback queue...");

        DriveExecutor.get().execute(() -> {

            try {
                List<Song> songs =
                        dataSource.getSongsByFolderId(folderId);

                if (songs == null || songs.isEmpty()) {
                    runOnUiThread(() ->
                            txtDriveStatus.setText(
                                    "No playable audio files in this folder."
                            )
                    );
                    return;
                }

                List<MediaItem> mediaItems = new ArrayList<>();
                int selectedIndex = -1;
                boolean selectedSongIsLocal = false;

                for (int i = 0; i < songs.size(); i++) {

                    Song currentSong = songs.get(i);

                    android.net.Uri playbackUri = currentSong.getUri();
                    boolean isLocal = false;

                    // Resolve the downloaded copy using the original Drive ID.
                    if (downloadManager != null) {

                        android.net.Uri localUri =
                                downloadManager.getDownloadedUri(
                                        currentSong.getSourceId()
                                );

                        if (localUri != null) {
                            playbackUri = localUri;
                            isLocal = true;
                        }
                    }

                    Bundle extras = new Bundle();

                    extras.putString(
                            EXTRA_OPEN_FOLDER_ID,
                            folderId
                    );

                    extras.putString(
                            EXTRA_OPEN_FOLDER_NAME,
                            folderName
                    );

                    extras.putBoolean(
                            "com.lcplayer.music.extra.IS_LOCAL_PLAYBACK",
                            isLocal
                    );

                    MediaMetadata metadata =
                            new MediaMetadata.Builder()
                                    .setTitle(currentSong.getTitle())
                                    .setArtist(currentSong.getArtist())
                                    .setAlbumTitle(currentSong.getRelativePath())
                                    .setExtras(extras)
                                    .build();

                    MediaItem item =
                            new MediaItem.Builder()
                                    .setUri(playbackUri)
                                    .setMediaId(currentSong.getStableKey())
                                    .setMediaMetadata(metadata)
                                    .build();

                    mediaItems.add(item);

                    if (java.util.Objects.equals(
                            song.getStableKey(),
                            currentSong.getStableKey()
                    )) {
                        selectedIndex = i;
                        selectedSongIsLocal = isLocal;
                    }
                }

                if (selectedIndex == -1) {
                    runOnUiThread(() ->
                            txtDriveStatus.setText(
                                    "Selected song was not found in the folder."
                            )
                    );
                    return;
                }

                final int startIndex = selectedIndex;
                final boolean playingLocally = selectedSongIsLocal;

                runOnUiThread(() -> {

                    if (isFinishing() || mediaController == null) {
                        return;
                    }

                    mediaController.setMediaItems(
                            mediaItems,
                            startIndex,
                            0L
                    );

                    mediaController.prepare();
                    mediaController.play();

                    String sourceMessage = playingLocally
                            ? "Playing from local storage"
                            : "Streaming from Google Drive";

                    txtDriveStatus.setText(sourceMessage);

                    android.widget.Toast.makeText(
                            DriveActivity.this,
                            sourceMessage,
                            android.widget.Toast.LENGTH_LONG
                    ).show();

                    Intent intent = new Intent(
                            DriveActivity.this,
                            PlayerActivity.class
                    );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                    );

                    startActivity(intent);
                    finish();
                });

            } catch (IOException | JSONException e) {

                runOnUiThread(() ->
                        txtDriveStatus.setText(
                                "Unable to prepare playback: " + e.getMessage()
                        )
                );
            }
        });
    }




    private void openFolder(String folderId, String folderName) {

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

    private void loadFolderById(String folderId, String folderName) {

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


    // Drive Library adapter with card-based link rows.
    private class DriveLinkAdapter
            extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private static final int TYPE_LINK = 0;
        private static final int TYPE_FOOTER = 1;

        private List<DriveSavedLinkStore.SavedLink> links =
                new ArrayList<>();

        void setLinks(List<DriveSavedLinkStore.SavedLink> newLinks) {
            links = new ArrayList<>(newLinks);
            notifyDataSetChanged();
        }

        @Override
        public int getItemViewType(int position) {
            return position == links.size() ? TYPE_FOOTER : TYPE_LINK;
        }

        @Override
        public int getItemCount() {
            return links.size() + 1;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(
                ViewGroup parent,
                int viewType
        ) {

            if (viewType == TYPE_FOOTER) {

                TextView footer = new TextView(DriveActivity.this);

                int padding = dp(16);
                footer.setPadding(padding, padding, padding, padding);
                footer.setTextSize(14);
                footer.setGravity(Gravity.CENTER);
                footer.setTextColor(
                        resolveThemeColor(
                                androidx.appcompat.R.attr.colorPrimary
                        )
                );
                footer.setBackgroundResource(
                        android.R.drawable.list_selector_background
                );

                return new FooterViewHolder(footer);
            }

            View itemView = getLayoutInflater().inflate(
                    R.layout.item_drive_link,
                    parent,
                    false
            );

            TextView label = itemView.findViewById(
                    R.id.txtDriveLinkLabel
            );

            TextView subtitle = itemView.findViewById(
                    R.id.txtDriveLinkSubtitle
            );

            ImageButton menuButton = itemView.findViewById(
                    R.id.btnDriveLinkMenu
            );

            return new LinkViewHolder(
                    itemView,
                    label,
                    subtitle,
                    menuButton
            );
        }

        @Override
        public void onBindViewHolder(
                RecyclerView.ViewHolder holder,
                int position
        ) {

            if (holder instanceof FooterViewHolder) {

                FooterViewHolder footerHolder =
                        (FooterViewHolder) holder;

                if (showingHiddenLinks) {
                    footerHolder.textView.setVisibility(View.GONE);
                    return;
                }

                int hiddenCount =
                        DriveSavedLinkStore.getHiddenLinks(
                                DriveActivity.this
                        ).size();

                if (hiddenCount == 0) {
                    footerHolder.textView.setVisibility(View.GONE);
                    return;
                }

                footerHolder.textView.setVisibility(View.VISIBLE);
                footerHolder.textView.setText(
                        "Show hidden links (" + hiddenCount + ")"
                );

                footerHolder.textView.setOnClickListener(
                        v -> toggleHiddenLinks()
                );

                return;
            }

            LinkViewHolder linkHolder = (LinkViewHolder) holder;

            DriveSavedLinkStore.SavedLink link = links.get(position);

            linkHolder.label.setText(link.getLabel());

            String subtitle = link.isPermanent()
                    ? "Permanent folder"
                    : "Google Drive folder";

            if (link.isHidden()) {
                subtitle += " • Hidden";
            }

            linkHolder.subtitle.setText(subtitle);

            linkHolder.itemView.setOnClickListener(v -> {
                if (!link.isHidden()) {
                    openSavedLink(link);
                }
            });

            linkHolder.menuButton.setOnClickListener(
                    v -> showLinkMenu(link, linkHolder.menuButton)
            );
        }

        private void showLinkMenu(
                DriveSavedLinkStore.SavedLink link,
                View anchor
        ) {

            PopupMenu popupMenu = new PopupMenu(
                    DriveActivity.this,
                    anchor
            );

            if (link.isHidden()) {
                popupMenu.getMenu().add("Restore");
            } else {
                popupMenu.getMenu().add("Hide");
            }

            if (!link.isPermanent()) {
                popupMenu.getMenu().add("Remove");
            }

            popupMenu.setOnMenuItemClickListener(item -> {

                String action = item.getTitle().toString();

                if ("Hide".equals(action)) {

                    boolean success =
                            DriveSavedLinkStore.hideLink(
                                    DriveActivity.this,
                                    link.getUrl()
                            );

                    if (success) {
                        refreshSavedLinks();
                    }

                    return true;
                }

                if ("Restore".equals(action)) {

                    boolean success =
                            DriveSavedLinkStore.restoreLink(
                                    DriveActivity.this,
                                    link.getUrl()
                            );

                    if (success) {
                        refreshSavedLinks();
                    }

                    return true;
                }

                if ("Remove".equals(action)) {
                    confirmRemoveLink(link);
                    return true;
                }

                return false;
            });

            popupMenu.show();
        }

        private void confirmRemoveLink(
                DriveSavedLinkStore.SavedLink link
        ) {

            new AlertDialog.Builder(DriveActivity.this)
                    .setTitle("Remove Drive link?")
                    .setMessage(
                            "Are you sure you want to permanently remove \""
                                    + link.getLabel()
                                    + "\" from your Drive Library?"
                    )
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (dialog, which) -> {

                        boolean removed =
                                DriveSavedLinkStore.removeLink(
                                        DriveActivity.this,
                                        link.getUrl()
                                );

                        if (removed) {
                            refreshSavedLinks();
                        }
                    })
                    .show();
        }

        private int dp(int value) {
            return (int) (
                    value * getResources()
                            .getDisplayMetrics().density
            );
        }

        private int resolveThemeColor(int attribute) {

            android.util.TypedValue value =
                    new android.util.TypedValue();

            getTheme().resolveAttribute(attribute, value, true);

            return value.data;
        }

        class LinkViewHolder extends RecyclerView.ViewHolder {

            final TextView label;
            final TextView subtitle;
            final ImageButton menuButton;

            LinkViewHolder(
                    View itemView,
                    TextView label,
                    TextView subtitle,
                    ImageButton menuButton
            ) {
                super(itemView);
                this.label = label;
                this.subtitle = subtitle;
                this.menuButton = menuButton;
            }
        }

        class FooterViewHolder extends RecyclerView.ViewHolder {

            final TextView textView;

            FooterViewHolder(TextView itemView) {
                super(itemView);
                textView = itemView;
            }
        }
    }

}
