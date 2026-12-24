
package com.lcplayer.music.ui.gallery;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryPhoto;
import com.lcplayer.music.data.gallery.GalleryRepository;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.app.PendingIntent;
import android.content.IntentSender;
import android.net.Uri;
import android.provider.MediaStore;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import android.os.Build;


public class GalleryTrashActivity extends AppCompatActivity {

    private RecyclerView recyclerTrashPhotos;
    private TextView txtTrashEmpty;

    private GalleryRepository repository;
    private GalleryPhotoAdapter adapter;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private volatile boolean activityDestroyed = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gallery_trash);

        recyclerTrashPhotos =
                findViewById(R.id.recyclerTrashPhotos);

        txtTrashEmpty =
                findViewById(R.id.txtTrashEmpty);

        ImageButton btnTrashBack =
                findViewById(R.id.btnTrashBack);

        btnTrashBack.setOnClickListener(v -> finish());

        repository = new GalleryRepository(this);

        adapter = new GalleryPhotoAdapter(
                this,
                (photo, position) -> confirmRestore(photo)
        );

        recyclerTrashPhotos.setLayoutManager(
                new GridLayoutManager(this, 3)
        );

        recyclerTrashPhotos.setAdapter(adapter);

        loadTrashPhotos();
    }
    private void confirmRestore(GalleryPhoto photo) {

        new AlertDialog.Builder(this)
                .setTitle("Restore Photo")
                .setMessage(
                        "Restore \"" + photo.getDisplayName() + "\"?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (dialog, which) -> {
                    restorePhoto(photo);
                })
                .show();
    }

    private void restorePhoto(GalleryPhoto photo) {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }

        try {
            ArrayList<Uri> uris = new ArrayList<>();
            uris.add(photo.getUri());

            PendingIntent pendingIntent =
                    MediaStore.createTrashRequest(
                            getContentResolver(),
                            uris,
                            false
                    );

            IntentSenderRequest request =
                    new IntentSenderRequest.Builder(
                            pendingIntent.getIntentSender()
                    ).build();

            restoreLauncher.launch(request);

        } catch (Exception e) {
            android.util.Log.e(
                    "GalleryTrashActivity",
                    "Unable to request photo restoration",
                    e
            );
        }
    }


    private void loadTrashPhotos() {

        executor.execute(() -> {

            List<GalleryPhoto> photos =
                    repository.getTrashPhotos();

            runOnUiThread(() -> {

                if (activityDestroyed || isFinishing()) {
                    return;
                }

                adapter.setPhotos(photos);

                boolean empty = photos.isEmpty();

                recyclerTrashPhotos.setVisibility(
                        empty ? View.GONE : View.VISIBLE
                );

                txtTrashEmpty.setVisibility(
                        empty ? View.VISIBLE : View.GONE
                );
            });
        });
    }

    private final ActivityResultLauncher<IntentSenderRequest>
            restoreLauncher = registerForActivityResult(
            new ActivityResultContracts.StartIntentSenderForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadTrashPhotos();
                }
            }
    );

    @Override
    protected void onDestroy() {
        activityDestroyed = true;

        executor.shutdownNow();

        if (adapter != null) {
            adapter.shutdown();
        }

        super.onDestroy();
    }
}
