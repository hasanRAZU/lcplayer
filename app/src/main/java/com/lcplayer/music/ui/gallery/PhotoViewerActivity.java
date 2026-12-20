
package com.lcplayer.music.ui.gallery;

import android.net.Uri;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryPhoto;

import java.util.ArrayList;

public class PhotoViewerActivity extends AppCompatActivity {

    public static final String EXTRA_PHOTO_URIS = "photo_uris";
    public static final String EXTRA_PHOTO_NAMES = "photo_names";
    public static final String EXTRA_SELECTED_POSITION = "selected_position";

    private ImageView imagePhoto;
    private TextView txtPhotoName;

    private ArrayList<String> photoUris;
    private ArrayList<String> photoNames;

    private int currentPosition;

    private float downX;
    private float downY;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photo_viewer);

        imagePhoto = findViewById(R.id.imagePhoto);
        txtPhotoName = findViewById(R.id.txtPhotoName);

        photoUris = getIntent().getStringArrayListExtra(EXTRA_PHOTO_URIS);
        photoNames = getIntent().getStringArrayListExtra(EXTRA_PHOTO_NAMES);

        currentPosition = getIntent().getIntExtra(
                EXTRA_SELECTED_POSITION, 0
        );

        if (photoUris == null || photoUris.isEmpty()
                || photoNames == null
                || photoNames.size() != photoUris.size()) {
            Toast.makeText(this, "Unable to open photo.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (currentPosition < 0 || currentPosition >= photoUris.size()) {
            currentPosition = 0;
        }

        displayPhoto();

        imagePhoto.setOnTouchListener((view, event) -> {

            switch (event.getAction()) {

                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    return true;

                case MotionEvent.ACTION_UP:

                    float differenceX = event.getX() - downX;
                    float differenceY = event.getY() - downY;

                    if (Math.abs(differenceX) > 80
                            && Math.abs(differenceX) > Math.abs(differenceY)) {

                        if (differenceX < 0) {
                            showNextPhoto();
                        } else {
                            showPreviousPhoto();
                        }
                    }

                    return true;
            }

            return true;
        });
    }

    private void displayPhoto() {

        Uri uri = Uri.parse(photoUris.get(currentPosition));

        try {
            imagePhoto.setImageURI(uri);

            txtPhotoName.setText(
                    photoNames.get(currentPosition)
            );

        } catch (Exception e) {
            imagePhoto.setImageDrawable(
                    ContextCompat.getDrawable(this, android.R.drawable.ic_menu_report_image)
            );
        }
    }

    private void showNextPhoto() {

        if (currentPosition < photoUris.size() - 1) {
            currentPosition++;
            displayPhoto();
        }
    }

    private void showPreviousPhoto() {

        if (currentPosition > 0) {
            currentPosition--;
            displayPhoto();
        }
    }
}
