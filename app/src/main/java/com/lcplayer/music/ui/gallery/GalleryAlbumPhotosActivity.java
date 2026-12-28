
package com.lcplayer.music.ui.gallery;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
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

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryPhoto;
import com.lcplayer.music.data.gallery.GalleryRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public class GalleryAlbumPhotosActivity extends AppCompatActivity {

    public static final String EXTRA_ALBUM_ID = "extra_album_id";
    public static final String EXTRA_ALBUM_NAME = "extra_album_name";

    private RecyclerView recyclerPhotos;
    private TextView txtAlbumTitle;
    private TextView txtPhotoCount;
    private TextView txtEmpty;
    private TextView txtSelectedCount;

    private LinearLayout selectionToolbar;

    private Button btnSelectAll;
    private Button btnShareSelected;
    private Button btnDeleteSelected;
    private Button btnCancelSelection;

    private GalleryPhotoAdapter adapter;
    private GalleryRepository repository;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean activityDestroyed = false;
    private int loadOperationId = 0;

    private ActivityResultLauncher<IntentSenderRequest>
            trashRequestLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_gallery_album_photos);

        initializeViews();
        initializeTrashLauncher();
        initializeAdapter();
        initializeBackHandling();

        String albumName = getIntent().getStringExtra(
                EXTRA_ALBUM_NAME
        );

        txtAlbumTitle.setText(
                albumName == null ? "Album" : albumName
        );

        recyclerPhotos.setLayoutManager(
                new GridLayoutManager(this, 3)
        );

        recyclerPhotos.setHasFixedSize(true);

        repository = new GalleryRepository(this);

        loadAlbumPhotos();
    }

    private void initializeViews() {
        txtAlbumTitle = findViewById(R.id.txtAlbumTitle);
        txtPhotoCount = findViewById(R.id.txtAlbumPhotoCount);
        txtEmpty = findViewById(R.id.txtAlbumPhotosEmpty);

        recyclerPhotos = findViewById(R.id.recyclerAlbumPhotos);

        selectionToolbar = findViewById(
                R.id.layoutAlbumSelectionToolbar
        );

        txtSelectedCount = findViewById(
                R.id.txtAlbumSelectedCount
        );

        btnSelectAll = findViewById(
                R.id.btnAlbumSelectAll
        );

        btnShareSelected = findViewById(
                R.id.btnAlbumShareSelected
        );

        btnDeleteSelected = findViewById(
                R.id.btnAlbumDeleteSelected
        );

        btnCancelSelection = findViewById(
                R.id.btnAlbumCancelSelection
        );

        selectionToolbar.setVisibility(View.GONE);

        btnSelectAll.setOnClickListener(
                v -> toggleSelectAll()
        );

        btnShareSelected.setOnClickListener(
                v -> shareSelectedPhotos()
        );

        btnDeleteSelected.setOnClickListener(
                v -> requestDeleteSelected()
        );

        btnCancelSelection.setOnClickListener(
                v -> adapter.clearSelection()
        );
    }

    private void initializeTrashLauncher() {
        trashRequestLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Toast.makeText(
                                this,
                                "Selected photos moved to Trash.",
                                Toast.LENGTH_SHORT
                        ).show();

                        adapter.clearSelection();
                        loadAlbumPhotos();

                    } else {
                        Toast.makeText(
                                this,
                                "Trash operation cancelled.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    private void initializeAdapter() {
        adapter = new GalleryPhotoAdapter(
                this,
                (photo, position) -> openPhotoViewer(position)
        );

        adapter.setOnSelectionChangedListener(
                selectedCount -> updateSelectionToolbar(selectedCount)
        );

        recyclerPhotos.setAdapter(adapter);
    }

    private void initializeBackHandling() {
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (adapter != null
                                && adapter.isSelectionMode()) {

                            adapter.clearSelection();

                        } else {
                            setEnabled(false);
                            getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                }
        );
    }

    private void updateSelectionToolbar(int selectedCount) {
        boolean selectionActive = selectedCount > 0;

        selectionToolbar.setVisibility(
                selectionActive ? View.VISIBLE : View.GONE
        );

        txtSelectedCount.setText(
                selectedCount + " selected"
        );

        btnDeleteSelected.setEnabled(selectedCount > 0);
        btnShareSelected.setEnabled(selectedCount > 0);

        boolean allSelected = !adapter.getPhotos().isEmpty()
                && selectedCount == adapter.getPhotos().size();

        btnSelectAll.setText(
                allSelected ? "Clear all" : "All"
        );
    }

    private void toggleSelectAll() {
        if (adapter == null) {
            return;
        }

        boolean allSelected = !adapter.getPhotos().isEmpty()
                && adapter.getSelectedCount()
                == adapter.getPhotos().size();

        if (allSelected) {
            adapter.clearSelection();
        } else {
            adapter.selectAll();
        }
    }

    // Share selected album photos.
    private void shareSelectedPhotos() {
        if (adapter == null || !hasPhotoPermission()) {
            Toast.makeText(
                    this,
                    "Photo permission is required.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        List<GalleryPhoto> selectedPhotos =
                adapter.getSelectedPhotos();

        if (selectedPhotos.isEmpty()) {
            return;
        }

        ArrayList<Uri> selectedUris = new ArrayList<>();

        for (GalleryPhoto photo : selectedPhotos) {
            if (photo.getUri() != null) {
                selectedUris.add(photo.getUri());
            }
        }

        if (selectedUris.isEmpty()) {
            Toast.makeText(
                    this,
                    "No photos available to share.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        try {
            Intent shareIntent = new Intent(
                    Intent.ACTION_SEND_MULTIPLE
            );

            shareIntent.setType("image/*");

            shareIntent.putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    selectedUris
            );

            // Allow receiving apps to read every selected photo.
            shareIntent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );

            // Add ClipData so URI permissions are granted
            // consistently to receiving applications.
            ClipData clipData = new ClipData(
                    "Selected photos",
                    new String[]{"image/*"},
                    new ClipData.Item(selectedUris.get(0))
            );

            for (int i = 1; i < selectedUris.size(); i++) {
                clipData.addItem(
                        new ClipData.Item(selectedUris.get(i))
                );
            }

            shareIntent.setClipData(clipData);

            Intent chooser = Intent.createChooser(
                    shareIntent,
                    "Share selected photos"
            );

            startActivity(chooser);

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to share selected photos.",
                    Toast.LENGTH_LONG
            ).show();
        }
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

    private void loadAlbumPhotos() {
        if (!hasPhotoPermission()) {
            Toast.makeText(
                    this,
                    "Photo permission is required.",
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        String albumId = getIntent().getStringExtra(
                EXTRA_ALBUM_ID
        );

        if (albumId == null || albumId.trim().isEmpty()) {
            finish();
            return;
        }

        final int operationId = ++loadOperationId;

        txtPhotoCount.setText("Loading photos...");
        txtEmpty.setVisibility(View.GONE);

        executor.execute(() -> {
            List<GalleryPhoto> photos =
                    repository.getPhotosByAlbumId(albumId);

            runOnUiThread(() -> {
                if (activityDestroyed
                        || isFinishing()
                        || operationId != loadOperationId) {
                    return;
                }

                if (!hasPhotoPermission()) {
                    finish();
                    return;
                }

                adapter.setPhotos(photos);

                txtPhotoCount.setText(
                        photos.size()
                                + (photos.size() == 1
                                ? " photo"
                                : " photos")
                );

                txtEmpty.setText("No photos in this album");

                txtEmpty.setVisibility(
                        photos.isEmpty()
                                ? View.VISIBLE
                                : View.GONE
                );
            });
        });
    }

    private void requestDeleteSelected() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(
                    this,
                    "Trash is not supported on this Android version.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        if (!hasPhotoPermission()) {
            Toast.makeText(
                    this,
                    "Photo permission is required.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        List<GalleryPhoto> selectedPhotos =
                adapter.getSelectedPhotos();

        if (selectedPhotos.isEmpty()) {
            return;
        }

        ArrayList<Uri> selectedUris = new ArrayList<>();

        for (GalleryPhoto photo : selectedPhotos) {
            selectedUris.add(photo.getUri());
        }

        try {
            PendingIntent pendingIntent =
                    MediaStore.createTrashRequest(
                            getContentResolver(),
                            selectedUris,
                            true
                    );

            IntentSenderRequest request =
                    new IntentSenderRequest.Builder(
                            pendingIntent.getIntentSender()
                    ).build();

            trashRequestLauncher.launch(request);

        } catch (SecurityException e) {
            Toast.makeText(
                    this,
                    "Unable to request permission to move these photos to Trash.",
                    Toast.LENGTH_LONG
            ).show();

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Could not move selected photos to Trash.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openPhotoViewer(int selectedPosition) {
        if (!hasPhotoPermission()) {
            finish();
            return;
        }

        List<GalleryPhoto> photos = adapter.getPhotos();

        if (selectedPosition < 0
                || selectedPosition >= photos.size()) {
            return;
        }

        ArrayList<String> photoUris = new ArrayList<>();
        ArrayList<String> photoNames = new ArrayList<>();

        for (GalleryPhoto photo : photos) {
            photoUris.add(photo.getUri().toString());
            photoNames.add(photo.getDisplayName());
        }

        Intent intent = new Intent(
                this,
                PhotoViewerActivity.class
        );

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
    protected void onResume() {
        super.onResume();

        if (!hasPhotoPermission()) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        loadOperationId++;

        executor.shutdownNow();

        if (adapter != null) {
            adapter.shutdown();
        }

        super.onDestroy();
    }
}
