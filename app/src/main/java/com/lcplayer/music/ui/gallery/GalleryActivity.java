
package com.lcplayer.music.ui.gallery;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.util.UnstableApi;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.lcplayer.music.MainActivity;
import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryAlbum;
import com.lcplayer.music.data.gallery.GalleryAlbumRepository;
import com.lcplayer.music.data.gallery.GalleryPhoto;
import com.lcplayer.music.data.gallery.GalleryRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public class GalleryActivity extends AppCompatActivity {

    private static final int SECTION_PHOTOS = 1;
    private static final int SECTION_ALBUMS = 2;

    private BottomNavigationView galleryNavigation;

    private RecyclerView recyclerGallery;

    private TextView txtPhotoCount;
    private TextView txtGalleryEmpty;

    private View galleryConfirmationPanel;

    private Button btnEnterGallery;
    private Button btnCancelGallery;

    private GalleryPhotoAdapter adapter;
    private GalleryRepository repository;

    private GalleryAlbumRepository albumRepository;
    private GalleryAlbumAdapter albumAdapter;

    private final ExecutorService galleryExecutor =
            Executors.newSingleThreadExecutor();

    private boolean activityDestroyed = false;
    private boolean galleryEntryConfirmed = false;

    private int currentSection = SECTION_PHOTOS;
    private int loadOperationId = 0;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {

                        if (hasPhotoPermission()
                                && galleryEntryConfirmed) {

                            loadCurrentSection();

                        } else {

                            Toast.makeText(
                                    this,
                                    "Photo permission denied. Gallery remains closed.",
                                    Toast.LENGTH_LONG
                            ).show();

                            finish();
                        }
                    }
            );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_gallery);

        galleryNavigation = findViewById(R.id.galleryNavigation);

        recyclerGallery = findViewById(R.id.recyclerGallery);
        txtPhotoCount = findViewById(R.id.txtPhotoCount);
        txtGalleryEmpty = findViewById(R.id.txtGalleryEmpty);

        galleryConfirmationPanel =
                findViewById(R.id.galleryConfirmationPanel);

        btnEnterGallery = findViewById(R.id.btnEnterGallery);
        btnCancelGallery = findViewById(R.id.btnCancelGallery);

        // Keep all personal content hidden until confirmation.
        txtPhotoCount.setVisibility(View.GONE);
        recyclerGallery.setVisibility(View.GONE);
        txtGalleryEmpty.setVisibility(View.GONE);

        galleryConfirmationPanel.setVisibility(View.VISIBLE);

        repository = new GalleryRepository(this);
        albumRepository = new GalleryAlbumRepository(this);

        adapter = new GalleryPhotoAdapter(
                this,
                (photo, position) -> openPhotoViewer(position)
        );

        albumAdapter = new GalleryAlbumAdapter(
                getContentResolver(),
                album -> Toast.makeText(
                        this,
                        album.getName() + " selected",
                        Toast.LENGTH_SHORT
                ).show()
        );

        recyclerGallery.setLayoutManager(
                new GridLayoutManager(this, 3)
        );

        recyclerGallery.setHasFixedSize(true);
        recyclerGallery.setAdapter(adapter);

        setupGalleryNavigation();
        setupConfirmationButtons();
    }

    private void setupConfirmationButtons() {

        btnEnterGallery.setOnClickListener(v -> {

            galleryEntryConfirmed = true;

            if (hasPhotoPermission()) {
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

            if (id == R.id.gallery_home) {

                Intent intent = new Intent(
                        GalleryActivity.this,
                        MainActivity.class
                );

                intent.addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                );

                startActivity(intent);
                finish();

                return true;

            } else if (id == R.id.gallery_photos) {

                currentSection = SECTION_PHOTOS;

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

                Toast.makeText(
                        this,
                        "Videos section is coming next.",
                        Toast.LENGTH_SHORT
                ).show();

                return false;
            }

            return false;
        });

        galleryNavigation.setSelectedItemId(R.id.gallery_photos);
    }

    private void loadCurrentSection() {

        if (currentSection == SECTION_ALBUMS) {
            loadAlbums();
        } else {
            loadPhotos();
        }
    }

    private void hideGalleryContent() {

        loadOperationId++;

        txtPhotoCount.setVisibility(View.GONE);
        recyclerGallery.setVisibility(View.GONE);
        txtGalleryEmpty.setVisibility(View.GONE);

        galleryConfirmationPanel.setVisibility(View.VISIBLE);
    }

    private void requestGalleryPermission() {

        List<String> permissions = new ArrayList<>();

        permissions.add(Manifest.permission.READ_MEDIA_IMAGES);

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

        if (galleryEntryConfirmed && !hasPhotoPermission()) {
            galleryEntryConfirmed = false;
            hideGalleryContent();
        }
    }

    @Override
    protected void onDestroy() {

        activityDestroyed = true;
        loadOperationId++;

        galleryExecutor.shutdownNow();

        super.onDestroy();
    }
}
