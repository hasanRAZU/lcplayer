
package com.lcplayer.music;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.lcplayer.music.ui.favourites.FavouritesActivity;
import com.lcplayer.music.ui.folders.FoldersActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_main);

        setupWindowInsets();
        setupHomeCards();
        setupBottomNavigation();
    }

    private void setupWindowInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                }
        );
    }

    private void openFolders() {
        startActivity(new Intent(this, FoldersActivity.class));
    }

    private void openFavourites() {
        startActivity(new Intent(this, FavouritesActivity.class));
    }

    private void setupHomeCards() {

        MaterialCardView folders = findViewById(R.id.cardFolders);
        MaterialCardView favourites = findViewById(R.id.cardFavourites);
        MaterialCardView drive = findViewById(R.id.cardDrive);

        folders.setOnClickListener(v -> openFolders());

        favourites.setOnClickListener(v -> openFavourites());

        drive.setOnClickListener(v ->
                showComingSoon("Google Drive")
        );
    }

    private void setupBottomNavigation() {

        BottomNavigationView navigation =
                findViewById(R.id.bottomNavigation);

        navigation.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

            if (id == R.id.nav_folders) {
                openFolders();
                return true;
            }

            if (id == R.id.nav_favourites) {
                openFavourites();
                return true;
            }

            if (id == R.id.nav_drive) {
                showComingSoon("Google Drive");
                return true;
            }

            if (id == R.id.nav_settings) {
                showComingSoon("Settings");
                return true;
            }

            return false;
        });
    }

    private void showComingSoon(String feature) {

        Toast.makeText(
                this,
                feature + " will be available soon",
                Toast.LENGTH_SHORT
        ).show();
    }
}
