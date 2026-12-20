
package com.lcplayer.music.ui.gallery;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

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

    private GalleryPhotoAdapter adapter;
    private GalleryRepository repository;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean activityDestroyed = false;
    private int loadOperationId = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_gallery_album_photos);

        txtAlbumTitle = findViewById(R.id.txtAlbumTitle);
        txtPhotoCount = findViewById(R.id.txtAlbumPhotoCount);
        txtEmpty = findViewById(R.id.txtAlbumPhotosEmpty);
        recyclerPhotos = findViewById(R.id.recyclerAlbumPhotos);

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

        adapter = new GalleryPhotoAdapter(
                this,
                (photo, position) -> openPhotoViewer(position)
        );

        recyclerPhotos.setAdapter(adapter);

        loadAlbumPhotos();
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

        android.content.Intent intent = new android.content.Intent(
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

        super.onDestroy();
    }
}
