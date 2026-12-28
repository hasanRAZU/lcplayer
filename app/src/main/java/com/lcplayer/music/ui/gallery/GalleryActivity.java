package com.lcplayer.music.ui.gallery;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.util.UnstableApi;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryAlbum;
import com.lcplayer.music.data.gallery.GalleryAlbumRepository;
import com.lcplayer.music.data.gallery.GalleryPhoto;
import com.lcplayer.music.data.gallery.GalleryRepository;
import com.lcplayer.music.data.gallery.GalleryTrashFolder;
import com.lcplayer.music.data.gallery.GalleryTrashItem;
import com.lcplayer.music.data.gallery.GalleryTrashRepository;
import com.lcplayer.music.data.gallery.GalleryVideo;
import com.lcplayer.music.data.gallery.GalleryVideoFolder;
import com.lcplayer.music.data.gallery.GalleryVideoRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public class GalleryActivity extends AppCompatActivity {

    private static final int SECTION_PHOTOS = 1;
    private static final int SECTION_ALBUMS = 2;
    private static final int SECTION_VIDEOS = 3;
    private static final int SECTION_TRASH = 4;

    private static final String STATE_GALLERY_CONFIRMED =
            "state_gallery_confirmed";
    private static final String STATE_CURRENT_SECTION =
            "state_current_section";
    private static final String STATE_VIDEO_FOLDER_ID =
            "state_video_folder_id";
    private static final String STATE_VIDEO_FOLDER_NAME =
            "state_video_folder_name";
    private static final String STATE_TRASH_FOLDER_NAME =
            "state_trash_folder_name";

    private BottomNavigationView galleryNavigation;
    private RecyclerView recyclerGallery;
    private TextView txtPhotoCount;
    private TextView txtGalleryEmpty;

    private View photoSelectionToolbar;
    private TextView txtSelectedPhotoCount;
    private Button btnSelectAllPhotos;
    private Button btnShareSelectedPhotos;
    private Button btnMoveToTrashPhotos;
    private Button btnCancelPhotoSelection;

    private View videoSelectionToolbar;
    private TextView txtSelectedVideoCount;
    private Button btnSelectAllVideos;
    private Button btnMoveToTrashVideos;
    private Button btnCancelVideoSelection;

    private View trashSelectionToolbar;
    private TextView txtSelectedTrashCount;
    private Button btnSelectAllTrash;
    private Button btnDeleteSelectedTrash;
    private Button btnCancelTrashSelection;

    private View galleryConfirmationPanel;
    private Button btnEnterGallery;
    private Button btnCancelGallery;
    private Button btnRecoverSelectedTrash;

    private GalleryPhotoAdapter adapter;
    private GalleryRepository repository;

    private GalleryAlbumRepository albumRepository;
    private GalleryAlbumAdapter albumAdapter;

    private GalleryVideoRepository videoRepository;
    private GalleryVideoAdapter videoAdapter;
    private GalleryVideoFolderAdapter videoFolderAdapter;

    private GalleryTrashRepository trashRepository;
    private GalleryTrashFolderAdapter trashFolderAdapter;
    private GalleryTrashMediaAdapter trashMediaAdapter;

    private final ExecutorService galleryExecutor =
            Executors.newSingleThreadExecutor();

    private boolean activityDestroyed = false;
    private boolean galleryEntryConfirmed = false;

    private int currentSection = SECTION_PHOTOS;
    private int loadOperationId = 0;

    private String selectedVideoFolderId;
    private String selectedVideoFolderName;
    private String selectedTrashFolderName;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (galleryEntryConfirmed
                                && hasPermissionForCurrentSection()) {
                            loadCurrentSection();
                        } else {
                            Toast.makeText(
                                    this,
                                    "Media permission denied. Gallery remains closed.",
                                    Toast.LENGTH_LONG
                            ).show();
                            finish();
                        }
                    }
            );

    private final ActivityResultLauncher<IntentSenderRequest>
            trashRestoreLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            Toast.makeText(
                                    this,
                                    "Media recovered successfully",
                                    Toast.LENGTH_SHORT
                            ).show();

                            if (selectedTrashFolderName != null) {
                                loadTrashItems(selectedTrashFolderName);
                            } else {
                                loadTrashFolders();
                            }
                        }
                    }
            );

    private final ActivityResultLauncher<IntentSenderRequest>
            trashPermanentDeleteLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            Toast.makeText(
                                    this,
                                    "Selected items permanently deleted",
                                    Toast.LENGTH_SHORT
                            ).show();

                            if (selectedTrashFolderName != null) {
                                loadTrashItems(selectedTrashFolderName);
                            } else {
                                loadTrashFolders();
                            }
                        } else {
                            Toast.makeText(
                                    this,
                                    "Permanent deletion cancelled",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }
            );

    private final ActivityResultLauncher<IntentSenderRequest>
            trashMoveLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            adapter.clearSelection();

                            Toast.makeText(
                                    this,
                                    "Selected photos moved to Trash",
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadPhotos();
                        }
                    }
            );

    private final ActivityResultLauncher<IntentSenderRequest>
            videoTrashMoveLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            videoAdapter.clearSelection();

                            Toast.makeText(
                                    this,
                                    "Selected videos moved to Trash",
                                    Toast.LENGTH_SHORT
                            ).show();

                            if (selectedVideoFolderId != null) {
                                loadVideosInFolder(
                                        selectedVideoFolderId,
                                        selectedVideoFolderName
                                );
                            } else {
                                loadVideos();
                            }
                        }
                    }
            );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gallery);

        if (savedInstanceState != null) {
            galleryEntryConfirmed = savedInstanceState.getBoolean(
                    STATE_GALLERY_CONFIRMED, false
            );
            currentSection = savedInstanceState.getInt(
                    STATE_CURRENT_SECTION, SECTION_PHOTOS
            );
            selectedVideoFolderId = savedInstanceState.getString(
                    STATE_VIDEO_FOLDER_ID
            );
            selectedVideoFolderName = savedInstanceState.getString(
                    STATE_VIDEO_FOLDER_NAME
            );
            selectedTrashFolderName = savedInstanceState.getString(
                    STATE_TRASH_FOLDER_NAME
            );
        }

        galleryNavigation = findViewById(R.id.galleryNavigation);
        recyclerGallery = findViewById(R.id.recyclerGallery);
        txtPhotoCount = findViewById(R.id.txtPhotoCount);
        txtGalleryEmpty = findViewById(R.id.txtGalleryEmpty);

        photoSelectionToolbar = findViewById(R.id.photoSelectionToolbar);
        txtSelectedPhotoCount = findViewById(R.id.txtSelectedPhotoCount);
        btnSelectAllPhotos = findViewById(R.id.btnSelectAllPhotos);
        btnShareSelectedPhotos = findViewById(R.id.btnShareSelectedPhotos);
        btnCancelPhotoSelection = findViewById(R.id.btnCancelPhotoSelection);
        btnMoveToTrashPhotos = findViewById(R.id.btnMoveToTrashPhotos);

        videoSelectionToolbar = findViewById(R.id.videoSelectionToolbar);
        txtSelectedVideoCount = findViewById(R.id.txtSelectedVideoCount);
        btnSelectAllVideos = findViewById(R.id.btnSelectAllVideos);
        btnMoveToTrashVideos = findViewById(R.id.btnMoveToTrashVideos);
        btnCancelVideoSelection = findViewById(R.id.btnCancelVideoSelection);

        trashSelectionToolbar = findViewById(R.id.trashSelectionToolbar);
        txtSelectedTrashCount = findViewById(R.id.txtSelectedTrashCount);
        btnSelectAllTrash = findViewById(R.id.btnSelectAllTrash);
        btnDeleteSelectedTrash = findViewById(R.id.btnDeleteSelectedTrash);
        btnCancelTrashSelection = findViewById(R.id.btnCancelTrashSelection);

        galleryConfirmationPanel = findViewById(R.id.galleryConfirmationPanel);
        btnEnterGallery = findViewById(R.id.btnEnterGallery);
        btnCancelGallery = findViewById(R.id.btnCancelGallery);
        btnRecoverSelectedTrash = findViewById(R.id.btnRecoverSelectedTrash);

        // Never expose personal media before explicit confirmation.
        txtPhotoCount.setVisibility(View.GONE);
        recyclerGallery.setVisibility(View.GONE);
        txtGalleryEmpty.setVisibility(View.GONE);
        galleryConfirmationPanel.setVisibility(View.VISIBLE);
        trashSelectionToolbar.setVisibility(View.GONE);
        videoSelectionToolbar.setVisibility(View.GONE);
        photoSelectionToolbar.setVisibility(View.GONE);

        repository = new GalleryRepository(this);
        albumRepository = new GalleryAlbumRepository(this);
        videoRepository = new GalleryVideoRepository(this);
        trashRepository = new GalleryTrashRepository(this);

        adapter = new GalleryPhotoAdapter(
                this,
                (photo, position) -> openPhotoViewer(position)
        );
        adapter.setOnSelectionChangedListener(
                selectedCount -> updatePhotoSelectionToolbar()
        );

        albumAdapter = new GalleryAlbumAdapter(
                getContentResolver(),
                album -> {
                    if (!galleryEntryConfirmed || !hasPhotoPermission()) {
                        return;
                    }

                    Intent intent = new Intent(
                            GalleryActivity.this,
                            GalleryAlbumPhotosActivity.class
                    );
                    intent.putExtra(
                            GalleryAlbumPhotosActivity.EXTRA_ALBUM_ID,
                            album.getId()
                    );
                    intent.putExtra(
                            GalleryAlbumPhotosActivity.EXTRA_ALBUM_NAME,
                            album.getName()
                    );
                    startActivity(intent);
                }
        );

        videoFolderAdapter = new GalleryVideoFolderAdapter(
                getContentResolver(),
                this::openVideoFolder
        );

        videoAdapter = new GalleryVideoAdapter(
                getContentResolver(),
                (video, position) -> openVideoFromCurrentFolder(position)
        );
        videoAdapter.setOnSelectionChangedListener(
                selectedCount -> updateVideoSelectionToolbar()
        );

        trashFolderAdapter = new GalleryTrashFolderAdapter(
                folder -> openTrashFolder(folder)
        );

        trashMediaAdapter = new GalleryTrashMediaAdapter(
                getContentResolver(),
                this::recoverTrashItem,
                selectedCount -> updateTrashSelectionToolbar()
        );

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 3)
        );
        recyclerGallery.setHasFixedSize(true);
        recyclerGallery.setAdapter(adapter);

        setupGalleryNavigation();
        setupConfirmationButtons();
        setupPhotoSelectionControls();
        setupVideoSelectionControls();
        setupTrashSelectionControls();
        setupGalleryBackHandling();

        if (galleryEntryConfirmed) {
            if (hasPermissionForCurrentSection()) {
                loadCurrentSection();
            } else {
                galleryEntryConfirmed = false;
                selectedVideoFolderId = null;
                selectedVideoFolderName = null;
                selectedTrashFolderName = null;
                hideGalleryContent();
            }
        }
    }

    private void setupTrashSelectionControls() {
                btnSelectAllTrash.setOnClickListener(v -> {
            if (trashMediaAdapter == null) {
                return;
            }

            if (trashMediaAdapter.isAllSelected()) {
                trashMediaAdapter.clearSelection();
            } else {
                trashMediaAdapter.selectAll();
            }

            updateTrashSelectionToolbar();
        });

        btnCancelTrashSelection.setOnClickListener(v -> {
            if (trashMediaAdapter != null) {
                trashMediaAdapter.exitSelectionMode();
            }
            updateTrashSelectionToolbar();
        });

        btnDeleteSelectedTrash.setOnClickListener(
                v -> permanentlyDeleteSelectedTrashItems()
        );

        btnRecoverSelectedTrash.setOnClickListener(v ->
                recoverSelectedTrashItems()
        );

    }

    private void updateTrashSelectionToolbar() {
        if (trashSelectionToolbar == null) {
            return;
        }

        boolean visible =
                currentSection == SECTION_TRASH
                        && selectedTrashFolderName != null
                        && trashMediaAdapter != null
                        && trashMediaAdapter.isSelectionMode();

        trashSelectionToolbar.setVisibility(
                visible ? View.VISIBLE : View.GONE
        );

        if (!visible) {
            return;
        }

        int selectedCount = trashMediaAdapter.getSelectedCount();
        txtSelectedTrashCount.setText(selectedCount + " selected");

        btnSelectAllTrash.setText(
                trashMediaAdapter.isAllSelected()
                        ? "Deselect All"
                        : "Select All"
        );

        btnDeleteSelectedTrash.setEnabled(selectedCount > 0);
        btnRecoverSelectedTrash.setEnabled(selectedCount > 0);
    }

    /**
     * Permanently deletes only the selected media from the currently opened
     * Trash folder. Android displays its own system confirmation request.
     */


    private void recoverSelectedTrashItems() {
        if (trashMediaAdapter == null || !galleryEntryConfirmed) {
            return;
        }

        List<GalleryTrashItem> selectedItems =
                trashMediaAdapter.getSelectedItems();

        if (selectedItems.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select media to recover",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        ArrayList<Uri> selectedUris = new ArrayList<>();

        for (GalleryTrashItem item : selectedItems) {
            if (item != null && item.getUri() != null) {
                selectedUris.add(item.getUri());
            }
        }

        if (selectedUris.isEmpty()) {
            return;
        }

        try {
            PendingIntent pendingIntent =
                    MediaStore.createTrashRequest(
                            getContentResolver(),
                            selectedUris,
                            false
                    );

            IntentSenderRequest request =
                    new IntentSenderRequest.Builder(
                            pendingIntent.getIntentSender()
                    ).build();

            trashRestoreLauncher.launch(request);

        } catch (Exception e) {
            Log.e(
                    "GalleryActivity",
                    "Could not create bulk media restore request",
                    e
            );

            Toast.makeText(
                    this,
                    "Unable to recover selected items",
                    Toast.LENGTH_LONG
            ).show();
        }
    }
    private void permanentlyDeleteSelectedTrashItems() {
        if (!galleryEntryConfirmed
                || currentSection != SECTION_TRASH
                || selectedTrashFolderName == null
                || trashMediaAdapter == null) {
            return;
        }

        List<GalleryTrashItem> selectedItems =
                trashMediaAdapter.getSelectedItems();

        if (selectedItems.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select items first",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Permanently delete")
                .setMessage(
                        "Permanently delete "
                                + selectedItems.size()
                                + (selectedItems.size() == 1
                                ? " selected item?"
                                : " selected items?")
                                + "\n\nThis action cannot be undone."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (dialog, which) -> {
                    try {
                        List<Uri> uris = new ArrayList<>();

                        for (GalleryTrashItem item : selectedItems) {
                            if (item != null && item.getUri() != null) {
                                uris.add(item.getUri());
                            }
                        }

                        if (uris.isEmpty()) {
                            Toast.makeText(
                                    this,
                                    "No valid items selected",
                                    Toast.LENGTH_SHORT
                            ).show();
                            return;
                        }

                        PendingIntent pendingIntent =
                                MediaStore.createDeleteRequest(
                                        getContentResolver(),
                                        uris
                                );

                        IntentSenderRequest request =
                                new IntentSenderRequest.Builder(
                                        pendingIntent.getIntentSender()
                                ).build();

                        trashPermanentDeleteLauncher.launch(request);

                    } catch (Exception e) {
                        Log.e(
                                "GalleryActivity",
                                "Could not create permanent delete request",
                                e
                        );

                        Toast.makeText(
                                this,
                                "Unable to permanently delete selected items",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .show();
    }

    private void setupVideoSelectionControls() {
        btnSelectAllVideos.setOnClickListener(v -> {
            if (videoAdapter.getVideos().isEmpty()) {
                return;
            }

            if (videoAdapter.getSelectedCount()
                    == videoAdapter.getVideos().size()) {
                videoAdapter.clearSelection();
            } else {
                videoAdapter.selectAll();
            }
        });

        btnCancelVideoSelection.setOnClickListener(v ->
                videoAdapter.clearSelection()
        );

        btnMoveToTrashVideos.setOnClickListener(v ->
                moveSelectedVideosToTrash()
        );
    }

    private void updateVideoSelectionToolbar() {
        if (videoSelectionToolbar == null || videoAdapter == null) {
            return;
        }

        boolean showToolbar =
                currentSection == SECTION_VIDEOS
                        && selectedVideoFolderId != null
                        && videoAdapter.isSelectionMode();

        videoSelectionToolbar.setVisibility(
                showToolbar ? View.VISIBLE : View.GONE
        );

        int selectedCount = videoAdapter.getSelectedCount();
        txtSelectedVideoCount.setText(selectedCount + " selected");

        boolean allSelected =
                !videoAdapter.getVideos().isEmpty()
                        && selectedCount == videoAdapter.getVideos().size();

        btnSelectAllVideos.setText(
                allSelected ? "Deselect All" : "Select All"
        );
    }

    private void moveSelectedVideosToTrash() {
        if (videoAdapter == null
                || !galleryEntryConfirmed
                || selectedVideoFolderId == null) {
            return;
        }

        List<GalleryVideo> selectedVideos =
                videoAdapter.getSelectedVideos();

        if (selectedVideos.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select videos first",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Move to Trash")
                .setMessage(
                        "Move " + selectedVideos.size()
                                + " selected video(s) to Trash?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (dialog, which) -> {
                    try {
                        List<Uri> uris = new ArrayList<>();

                        for (GalleryVideo video : selectedVideos) {
                            uris.add(video.getUri());
                        }

                        PendingIntent pendingIntent =
                                MediaStore.createTrashRequest(
                                        getContentResolver(),
                                        uris,
                                        true
                                );

                        IntentSenderRequest request =
                                new IntentSenderRequest.Builder(
                                        pendingIntent.getIntentSender()
                                ).build();

                        videoTrashMoveLauncher.launch(request);

                    } catch (Exception e) {
                        Log.e(
                                "GalleryActivity",
                                "Could not create video Trash request",
                                e
                        );

                        Toast.makeText(
                                this,
                                "Unable to move videos to Trash",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .show();
    }

    private void setupPhotoSelectionControls() {
        btnShareSelectedPhotos.setOnClickListener(v ->
                shareSelectedPhotos()
        );

        btnSelectAllPhotos.setOnClickListener(v -> {
            if (adapter.getPhotos().isEmpty()) {
                return;
            }

            if (adapter.getSelectedCount() == adapter.getPhotos().size()) {
                adapter.clearSelection();
            } else {
                adapter.selectAll();
            }
        });

        btnCancelPhotoSelection.setOnClickListener(v ->
                adapter.clearSelection()
        );

        btnMoveToTrashPhotos.setOnClickListener(v ->
                moveSelectedPhotosToTrash()
        );
    }

    private void moveSelectedPhotosToTrash() {
        if (adapter == null || !galleryEntryConfirmed) {
            return;
        }

        List<GalleryPhoto> selectedPhotos =
                adapter.getSelectedPhotos();

        if (selectedPhotos.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select photos first",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Move to Trash")
                .setMessage(
                        "Move " + selectedPhotos.size()
                                + " selected photo(s) to Trash?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (dialog, which) -> {
                    try {
                        List<Uri> uris = new ArrayList<>();

                        for (GalleryPhoto photo : selectedPhotos) {
                            uris.add(photo.getUri());
                        }

                        PendingIntent pendingIntent =
                                MediaStore.createTrashRequest(
                                        getContentResolver(),
                                        uris,
                                        true
                                );

                        IntentSenderRequest request =
                                new IntentSenderRequest.Builder(
                                        pendingIntent.getIntentSender()
                                ).build();

                        trashMoveLauncher.launch(request);

                    } catch (Exception e) {
                        Log.e(
                                "GalleryActivity",
                                "Could not create Trash request",
                                e
                        );

                        Toast.makeText(
                                this,
                                "Unable to move photos to Trash",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .show();
    }

    private void shareSelectedPhotos() {
        if (adapter == null) {
            return;
        }

        List<GalleryPhoto> selectedPhotos =
                adapter.getSelectedPhotos();

        if (selectedPhotos.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select at least one photo",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        ArrayList<Uri> imageUris = new ArrayList<>();

        for (GalleryPhoto photo : selectedPhotos) {
            imageUris.add(photo.getUri());
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);
        shareIntent.setType("image/*");
        shareIntent.putParcelableArrayListExtra(
                Intent.EXTRA_STREAM,
                imageUris
        );

        ClipData clipData = ClipData.newUri(
                getContentResolver(),
                "Selected photos",
                imageUris.get(0)
        );

        for (int i = 1; i < imageUris.size(); i++) {
            clipData.addItem(new ClipData.Item(imageUris.get(i)));
        }

        shareIntent.setClipData(clipData);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        try {
            startActivity(
                    Intent.createChooser(shareIntent, "Share photos")
            );
        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to share selected photos",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void updatePhotoSelectionToolbar() {
        if (photoSelectionToolbar == null || adapter == null) {
            return;
        }

        boolean showToolbar =
                currentSection == SECTION_PHOTOS
                        && adapter.isSelectionMode();

        photoSelectionToolbar.setVisibility(
                showToolbar ? View.VISIBLE : View.GONE
        );

        int selectedCount = adapter.getSelectedCount();
        txtSelectedPhotoCount.setText(selectedCount + " selected");

        boolean allSelected =
                !adapter.getPhotos().isEmpty()
                        && selectedCount == adapter.getPhotos().size();

        btnSelectAllPhotos.setText(
                allSelected ? "Deselect All" : "Select All"
        );
    }

    private void setupConfirmationButtons() {
        btnEnterGallery.setOnClickListener(v -> {
            galleryEntryConfirmed = true;

            if (hasPermissionForCurrentSection()) {
                loadCurrentSection();
            } else {
                requestGalleryPermission();
            }
        });

        btnCancelGallery.setOnClickListener(v -> finish());
    }

    private void setupGalleryNavigation() {
        galleryNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.gallery_photos) {
                currentSection = SECTION_PHOTOS;
                updatePhotoSelectionToolbar();
                updateVideoSelectionToolbar();
                updateTrashSelectionToolbar();

                if (trashMediaAdapter != null) {
                    trashMediaAdapter.exitSelectionMode();
                }
                adapter.clearSelection();
                clearSelectedVideoFolder();
                selectedTrashFolderName = null;

                if (!galleryEntryConfirmed) {
                    return true;
                }

                if (hasPhotoPermission()) {
                    loadPhotos();
                } else {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                }
                return true;

            } else if (id == R.id.gallery_albums) {
                currentSection = SECTION_ALBUMS;
                updatePhotoSelectionToolbar();
                updateVideoSelectionToolbar();
                updateTrashSelectionToolbar();

                if (trashMediaAdapter != null) {
                    trashMediaAdapter.exitSelectionMode();
                }
                adapter.clearSelection();
                clearSelectedVideoFolder();
                selectedTrashFolderName = null;

                if (!galleryEntryConfirmed) {
                    return true;
                }

                if (hasPhotoPermission()) {
                    loadAlbums();
                } else {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                }
                return true;

            } else if (id == R.id.gallery_videos) {
                currentSection = SECTION_VIDEOS;
                updatePhotoSelectionToolbar();
                updateVideoSelectionToolbar();
                updateTrashSelectionToolbar();

                if (trashMediaAdapter != null) {
                    trashMediaAdapter.exitSelectionMode();
                }
                adapter.clearSelection();
                clearSelectedVideoFolder();
                selectedTrashFolderName = null;

                if (!galleryEntryConfirmed) {
                    return true;
                }

                if (hasVideoPermission()) {
                    loadVideos();
                } else {
                    requestGalleryPermission();
                }
                return true;

            } else if (id == R.id.gallery_trash) {
                currentSection = SECTION_TRASH;
                updatePhotoSelectionToolbar();
                updateVideoSelectionToolbar();

                if (trashMediaAdapter != null) {
                    trashMediaAdapter.exitSelectionMode();
                }
                updateTrashSelectionToolbar();

                if (adapter != null) {
                    adapter.clearSelection();
                }
                clearSelectedVideoFolder();
                selectedTrashFolderName = null;

                if (!galleryEntryConfirmed) {
                    return true;
                }

                if (hasPhotoPermission() || hasVideoPermission()) {
                    loadTrashFolders();
                } else {
                    requestGalleryPermission();
                }
                return true;
            }

            return false;
        });

        int selectedItemId;

        if (currentSection == SECTION_ALBUMS) {
            selectedItemId = R.id.gallery_albums;
        } else if (currentSection == SECTION_VIDEOS) {
            selectedItemId = R.id.gallery_videos;
        } else if (currentSection == SECTION_TRASH) {
            selectedItemId = R.id.gallery_trash;
        } else {
            selectedItemId = R.id.gallery_photos;
        }

        galleryNavigation.getMenu()
                .findItem(selectedItemId)
                .setChecked(true);
    }

    private void setupGalleryBackHandling() {
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (currentSection == SECTION_TRASH
                                && trashMediaAdapter != null
                                && trashMediaAdapter.isSelectionMode()) {
                            trashMediaAdapter.exitSelectionMode();
                            updateTrashSelectionToolbar();
                            return;
                        }

                        if (adapter != null && adapter.isSelectionMode()) {
                            adapter.clearSelection();
                            return;
                        }

                        if (videoAdapter != null
                                && videoAdapter.isSelectionMode()) {
                            videoAdapter.clearSelection();
                            return;
                        }

                        if (currentSection == SECTION_TRASH
                                && selectedTrashFolderName != null) {
                            loadTrashFolders();
                            return;
                        }

                        if (currentSection == SECTION_VIDEOS
                                && selectedVideoFolderId != null) {
                            loadVideos();
                            return;
                        }

                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                    }
                }
        );
    }

    private void clearSelectedVideoFolder() {
        selectedVideoFolderId = null;
        selectedVideoFolderName = null;
    }

    private void loadCurrentSection() {
        if (currentSection == SECTION_ALBUMS) {
            loadAlbums();
        } else if (currentSection == SECTION_VIDEOS) {
            if (selectedVideoFolderId != null) {
                loadVideosInFolder(
                        selectedVideoFolderId,
                        selectedVideoFolderName
                );
            } else {
                loadVideos();
            }
        } else if (currentSection == SECTION_TRASH) {
            if (selectedTrashFolderName != null) {
                loadTrashItems(selectedTrashFolderName);
            } else {
                loadTrashFolders();
            }
        } else {
            loadPhotos();
        }
    }

    private void openTrashFolder(GalleryTrashFolder folder) {
        if (!galleryEntryConfirmed || folder == null) {
            return;
        }

        selectedTrashFolderName = folder.getFolderName();
        loadTrashItems(selectedTrashFolderName);
    }

    private void loadTrashItems(String folderName) {
        if (!galleryEntryConfirmed
                || activityDestroyed
                || folderName == null) {
            return;
        }

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setText("Loading Trash...");
        txtPhotoCount.setOnClickListener(v -> loadTrashFolders());

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 2)
        );
        recyclerGallery.setAdapter(trashMediaAdapter);

        galleryExecutor.execute(() -> {
            List<GalleryTrashItem> items =
                    trashRepository.getTrashItems(folderName);

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                trashMediaAdapter.setItems(items);
                updateTrashSelectionToolbar();

                int count = items.size();
                txtPhotoCount.setText(
                        "‹ " + folderName + " • "
                                + count
                                + (count == 1 ? " item" : " items")
                );

                txtGalleryEmpty.setText(
                        "No deleted items in this folder"
                );
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void loadTrashFolders() {
        if (!galleryEntryConfirmed || activityDestroyed) {
            return;
        }

        selectedTrashFolderName = null;

        if (trashMediaAdapter != null) {
            trashMediaAdapter.exitSelectionMode();
        }
        updateTrashSelectionToolbar();

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setText("Loading Trash folders...");
        txtPhotoCount.setOnClickListener(null);

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 2)
        );
        recyclerGallery.setAdapter(trashFolderAdapter);

        galleryExecutor.execute(() -> {
            List<GalleryTrashFolder> folders =
                    trashRepository.getTrashFolders();

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                trashFolderAdapter.setFolders(folders);

                int count = folders.size();
                txtPhotoCount.setText(
                        count + (count == 1
                                ? " Trash folder"
                                : " Trash folders")
                );

                txtGalleryEmpty.setText("Trash is empty");
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void recoverTrashItem(GalleryTrashItem item) {
        if (item == null || !galleryEntryConfirmed) {
            return;
        }

        try {
            PendingIntent pendingIntent =
                    MediaStore.createTrashRequest(
                            getContentResolver(),
                            Collections.singletonList(item.getUri()),
                            false
                    );

            IntentSenderRequest request =
                    new IntentSenderRequest.Builder(
                            pendingIntent.getIntentSender()
                    ).build();

            trashRestoreLauncher.launch(request);

        } catch (Exception e) {
            Log.e(
                    "GalleryActivity",
                    "Could not create media restore request",
                    e
            );

            Toast.makeText(
                    this,
                    "Unable to recover this item",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void loadVideos() {
        if (!galleryEntryConfirmed
                || !hasVideoPermission()
                || activityDestroyed) {
            return;
        }

        clearSelectedVideoFolder();
        videoAdapter.clearSelection();
        updateVideoSelectionToolbar();

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setOnClickListener(null);
        txtPhotoCount.setText("Loading video folders...");

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 2)
        );
        recyclerGallery.setAdapter(videoFolderAdapter);

        galleryExecutor.execute(() -> {
            List<GalleryVideoFolder> folders =
                    videoRepository.getVideoFolders();

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                if (!hasVideoPermission()) {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                    return;
                }

                videoFolderAdapter.setFolders(folders);

                int count = folders.size();
                txtPhotoCount.setText(
                        count + (count == 1
                                ? " video folder"
                                : " video folders")
                );
                txtGalleryEmpty.setText("No video folders found");
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void openVideoFolder(GalleryVideoFolder folder) {
        if (!galleryEntryConfirmed
                || !hasVideoPermission()
                || folder == null) {
            return;
        }

        selectedVideoFolderId = folder.getId();
        selectedVideoFolderName = folder.getName();

        loadVideosInFolder(
                selectedVideoFolderId,
                selectedVideoFolderName
        );
    }

    private void loadVideosInFolder(String folderId, String folderName) {
        if (!galleryEntryConfirmed
                || !hasVideoPermission()
                || activityDestroyed
                || folderId == null) {
            return;
        }

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setText("Loading videos...");
        txtPhotoCount.setOnClickListener(v -> loadVideos());

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 2)
        );
        recyclerGallery.setAdapter(videoAdapter);

        galleryExecutor.execute(() -> {
            List<GalleryVideo> videos =
                    videoRepository.getVideosByFolderId(folderId);

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                if (!hasVideoPermission()) {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                    return;
                }

                videoAdapter.setVideos(videos);
                updateVideoSelectionToolbar();

                int count = videos.size();
                String safeFolderName = folderName == null
                        ? "Videos"
                        : folderName;

                txtPhotoCount.setText(
                        "‹ " + safeFolderName + " • "
                                + count
                                + (count == 1 ? " video" : " videos")
                );

                txtGalleryEmpty.setText(
                        "No videos found in this folder"
                );
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void openVideoFromCurrentFolder(int position) {
        if (!galleryEntryConfirmed || !hasVideoPermission()) {
            return;
        }

        List<GalleryVideo> videos = videoAdapter.getVideos();
        if (position < 0 || position >= videos.size()) {
            return;
        }

        ArrayList<String> videoUris = new ArrayList<>();
        ArrayList<String> videoNames = new ArrayList<>();

        for (GalleryVideo item : videos) {
            videoUris.add(item.getUri().toString());
            videoNames.add(item.getDisplayName());
        }

        Intent intent = new Intent(
                GalleryActivity.this,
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

    private void hideGalleryContent() {
        loadOperationId++;

        txtPhotoCount.setVisibility(View.GONE);
        recyclerGallery.setVisibility(View.GONE);
        txtGalleryEmpty.setVisibility(View.GONE);
        galleryConfirmationPanel.setVisibility(View.VISIBLE);

        if (trashSelectionToolbar != null) {
            trashSelectionToolbar.setVisibility(View.GONE);
        }
        if (photoSelectionToolbar != null) {
            photoSelectionToolbar.setVisibility(View.GONE);
        }
        if (videoSelectionToolbar != null) {
            videoSelectionToolbar.setVisibility(View.GONE);
        }
    }

    private void requestGalleryPermission() {
        List<String> permissions = new ArrayList<>();

        if (currentSection == SECTION_VIDEOS) {
            permissions.add(Manifest.permission.READ_MEDIA_VIDEO);
        } else if (currentSection == SECTION_TRASH) {
            permissions.add(Manifest.permission.READ_MEDIA_IMAGES);
            permissions.add(Manifest.permission.READ_MEDIA_VIDEO);
        } else {
            permissions.add(Manifest.permission.READ_MEDIA_IMAGES);
        }

        if (Build.VERSION.SDK_INT >= 34) {
            permissions.add(
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            );
        }

        permissionLauncher.launch(
                permissions.toArray(new String[0])
        );
    }

    private boolean hasPhotoPermission() {
        boolean fullAccess = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_IMAGES
        ) == PackageManager.PERMISSION_GRANTED;

        boolean selectedAccess = Build.VERSION.SDK_INT >= 34
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        ) == PackageManager.PERMISSION_GRANTED;

        return fullAccess || selectedAccess;
    }

    private boolean hasVideoPermission() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasPermissionForCurrentSection() {
        if (currentSection == SECTION_VIDEOS) {
            return hasVideoPermission();
        }

        if (currentSection == SECTION_TRASH) {
            return hasPhotoPermission() || hasVideoPermission();
        }

        return hasPhotoPermission();
    }

    private void loadPhotos() {
        if (!galleryEntryConfirmed
                || !hasPhotoPermission()
                || activityDestroyed) {
            return;
        }

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtPhotoCount.setOnClickListener(null);
        txtPhotoCount.setText("Loading photos...");

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 3)
        );
        recyclerGallery.setAdapter(adapter);

        galleryExecutor.execute(() -> {
            List<GalleryPhoto> photos = repository.getPhotos();

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                if (!hasPhotoPermission()) {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                    return;
                }

                adapter.setPhotos(photos);

                int count = photos.size();
                txtPhotoCount.setText(
                        count + (count == 1 ? " photo" : " photos")
                );
                txtGalleryEmpty.setText("No photos found");
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void loadAlbums() {
        if (!galleryEntryConfirmed
                || !hasPhotoPermission()
                || activityDestroyed) {
            return;
        }

        final int operationId = ++loadOperationId;

        galleryConfirmationPanel.setVisibility(View.GONE);
        txtPhotoCount.setVisibility(View.VISIBLE);
        recyclerGallery.setVisibility(View.VISIBLE);
        txtGalleryEmpty.setVisibility(View.GONE);
        txtPhotoCount.setOnClickListener(null);
        txtPhotoCount.setText("Loading albums...");

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 2)
        );
        recyclerGallery.setAdapter(albumAdapter);

        galleryExecutor.execute(() -> {
            List<GalleryAlbum> albums = albumRepository.getAlbums();

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                if (!hasPhotoPermission()) {
                    galleryEntryConfirmed = false;
                    hideGalleryContent();
                    return;
                }

                albumAdapter.setAlbums(albums);

                int count = albums.size();
                txtPhotoCount.setText(
                        count + (count == 1 ? " album" : " albums")
                );
                txtGalleryEmpty.setText("No albums found");
                txtGalleryEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private void openPhotoViewer(int selectedPosition) {
        if (!galleryEntryConfirmed || !hasPhotoPermission()) {
            return;
        }

        List<GalleryPhoto> photos = adapter.getPhotos();
        if (selectedPosition < 0 || selectedPosition >= photos.size()) {
            return;
        }

        ArrayList<String> photoUris = new ArrayList<>();
        ArrayList<String> photoNames = new ArrayList<>();

        for (GalleryPhoto photo : photos) {
            photoUris.add(photo.getUri().toString());
            photoNames.add(photo.getDisplayName());
        }

        Intent intent = new Intent(this, PhotoViewerActivity.class);
        intent.putStringArrayListExtra(
                PhotoViewerActivity.EXTRA_PHOTO_URIS,
                photoUris
        );
        intent.putStringArrayListExtra(
                PhotoViewerActivity.EXTRA_PHOTO_NAMES,
                photoNames
        );
        intent.putExtra(
                PhotoViewerActivity.EXTRA_SELECTED_POSITION,
                selectedPosition
        );
        startActivity(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean(
                STATE_GALLERY_CONFIRMED,
                galleryEntryConfirmed
        );
        outState.putInt(
                STATE_CURRENT_SECTION,
                currentSection
        );
        outState.putString(
                STATE_VIDEO_FOLDER_ID,
                selectedVideoFolderId
        );
        outState.putString(
                STATE_VIDEO_FOLDER_NAME,
                selectedVideoFolderName
        );
        outState.putString(
                STATE_TRASH_FOLDER_NAME,
                selectedTrashFolderName
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();

        Log.d(
                "LC_GALLERY_DEBUG",
                "VIDEO_PERMISSION = "
                        + ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_MEDIA_VIDEO
                )
        );

        Log.d(
                "LC_GALLERY_DEBUG",
                "SELECTED_MEDIA_PERMISSION = "
                        + ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                )
        );

        if (galleryEntryConfirmed
                && !hasPermissionForCurrentSection()) {
            galleryEntryConfirmed = false;
            clearSelectedVideoFolder();
            selectedTrashFolderName = null;
            hideGalleryContent();
        }
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        loadOperationId++;

        galleryExecutor.shutdownNow();

        if (videoFolderAdapter != null) {
            videoFolderAdapter.shutdown();
        }
        if (adapter != null) {
            adapter.shutdown();
        }
        if (videoAdapter != null) {
            videoAdapter.shutdown();
        }
        if (trashMediaAdapter != null) {
            trashMediaAdapter.shutdown();
        }

        super.onDestroy();
    }
}
