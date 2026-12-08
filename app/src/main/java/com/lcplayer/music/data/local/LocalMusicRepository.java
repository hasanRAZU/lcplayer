
package com.lcplayer.music.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.lcplayer.music.domain.model.MusicFolder;
import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LocalMusicRepository {

    private static final String PREFS_NAME =
            "lcplayer_folder_preferences";

    private static final String KEY_HIDDEN_PREFIX =
            "hidden_folder_";

    private final FolderScanner scanner;
    private final SharedPreferences preferences;

    public LocalMusicRepository(Context context) {

        Context appContext = context.getApplicationContext();

        scanner = new FolderScanner(appContext);

        preferences = appContext.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
        );
    }

    // Returns only folders that are currently visible.
    public List<MusicFolder> getFolders() {

        List<MusicFolder> allFolders = buildAllFolders();
        List<MusicFolder> visibleFolders = new ArrayList<>();

        for (MusicFolder folder : allFolders) {

            if (!isFolderHidden(folder.getRelativePath())) {
                visibleFolders.add(folder);
            }
        }

        return visibleFolders;
    }

    // Returns folders currently hidden by the user.
    public List<MusicFolder> getHiddenFolders() {

        List<MusicFolder> allFolders = buildAllFolders();
        List<MusicFolder> hiddenFolders = new ArrayList<>();

        for (MusicFolder folder : allFolders) {

            if (isFolderHidden(folder.getRelativePath())) {
                hiddenFolders.add(folder);
            }
        }

        return hiddenFolders;
    }

    // Saves the hidden state of a folder.
    public void hideFolder(String relativePath) {

        if (relativePath == null) {
            return;
        }

        preferences.edit()
                .putBoolean(
                        KEY_HIDDEN_PREFIX + relativePath,
                        true
                )
                .apply();
    }

    // Restores a hidden folder.
    public void unhideFolder(String relativePath) {

        if (relativePath == null) {
            return;
        }

        preferences.edit()
                .remove(KEY_HIDDEN_PREFIX + relativePath)
                .apply();
    }

    public boolean isFolderHidden(String relativePath) {

        if (relativePath == null) {
            return false;
        }

        return preferences.getBoolean(
                KEY_HIDDEN_PREFIX + relativePath,
                false
        );
    }

    public List<Song> getSongsInFolder(String relativePath) {

        List<Song> result = new ArrayList<>();

        for (Song song : scanner.scan()) {

            if (relativePath.equals(song.getRelativePath())) {
                result.add(song);
            }
        }

        return result;
    }

    private List<MusicFolder> buildAllFolders() {

        List<Song> songs = scanner.scan();

        Map<String, Integer> folderCounts = new LinkedHashMap<>();

        for (Song song : songs) {

            String path = song.getRelativePath();

            folderCounts.put(
                    path,
                    folderCounts.containsKey(path)
                            ? folderCounts.get(path) + 1
                            : 1
            );
        }

        List<MusicFolder> folders = new ArrayList<>();

        for (Map.Entry<String, Integer> entry :
                folderCounts.entrySet()) {

            String path = entry.getKey();

            folders.add(new MusicFolder(
                    getFolderName(path),
                    path,
                    entry.getValue()
            ));
        }

        Collections.sort(
                folders,
                Comparator.comparing(
                        MusicFolder::getName,
                        String.CASE_INSENSITIVE_ORDER
                )
        );

        return folders;
    }

    private String getFolderName(String path) {

        if (path == null || path.isEmpty()) {
            return "Unknown folder";
        }

        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        int index = cleanPath.lastIndexOf('/');

        return index >= 0
                ? cleanPath.substring(index + 1)
                : cleanPath;
    }
}
