
package com.lcplayer.music.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.lcplayer.music.domain.model.MusicPlaylist;
import com.lcplayer.music.domain.model.Song;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlaylistRepository {

    private static final String PREFS_NAME = "lcplayer_playlists";
    private static final String KEY_PLAYLISTS = "playlists";

    private final SharedPreferences preferences;

    public PlaylistRepository(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public synchronized String createPlaylist(String name) {

        if (name == null || name.trim().isEmpty()) {
            return null;
        }

        JSONArray playlists = readPlaylists();

        String id = UUID.randomUUID().toString();

        JSONObject playlist = new JSONObject();

        try {
            playlist.put("id", id);
            playlist.put("name", name.trim());
            playlist.put("songs", new JSONArray());

            playlists.put(playlist);

            savePlaylists(playlists);

            return id;

        } catch (JSONException e) {
            return null;
        }
    }

    public synchronized List<MusicPlaylist> getPlaylists() {

        List<MusicPlaylist> result = new ArrayList<>();

        JSONArray playlists = readPlaylists();

        for (int i = 0; i < playlists.length(); i++) {

            JSONObject item = playlists.optJSONObject(i);

            if (item == null) {
                continue;
            }

            JSONArray songs = item.optJSONArray("songs");

            result.add(new MusicPlaylist(
                    item.optString("id"),
                    item.optString("name"),
                    songs == null ? 0 : songs.length()
            ));
        }

        return result;
    }

    public synchronized List<Song> getSongs(String playlistId) {

        List<Song> result = new ArrayList<>();

        JSONObject playlist = findPlaylist(readPlaylists(), playlistId);

        if (playlist == null) {
            return result;
        }

        JSONArray songs = playlist.optJSONArray("songs");

        if (songs == null) {
            return result;
        }

        for (int i = 0; i < songs.length(); i++) {

            JSONObject item = songs.optJSONObject(i);

            if (item == null) {
                continue;
            }

            try {

                String uriString = item.optString("uri", "");

                Uri uri = uriString.isEmpty()
                        ? null
                        : Uri.parse(uriString);

                result.add(new Song(
                        item.optString("sourceType", "local"),
                        item.optString("sourceId", ""),
                        item.optLong("id"),
                        item.optString("title", "Unknown title"),
                        item.optString("artist", "Unknown artist"),
                        item.optString("relativePath", ""),
                        uri,
                        item.optLong("duration")
                ));

            } catch (Exception ignored) {
                // Skip invalid saved song entries.
            }
        }

        return result;
    }

    public synchronized boolean addSong(
            String playlistId,
            Song song) {

        if (song == null) {
            return false;
        }

        JSONArray playlists = readPlaylists();

        JSONObject playlist = findPlaylist(playlists, playlistId);

        if (playlist == null) {
            return false;
        }

        JSONArray songs = playlist.optJSONArray("songs");

        if (songs == null) {
            songs = new JSONArray();
        }

        String stableKey = song.getStableKey();

        for (int i = 0; i < songs.length(); i++) {

            JSONObject existing = songs.optJSONObject(i);

            if (existing != null &&
                    stableKey.equals(existing.optString("stableKey"))) {

                return false;
            }
        }

        JSONObject item = new JSONObject();

        try {

            item.put("stableKey", stableKey);
            item.put("sourceType", song.getSourceType());
            item.put("sourceId", song.getSourceId());
            item.put("id", song.getId());
            item.put("title", song.getTitle());
            item.put("artist", song.getArtist());
            item.put("relativePath", song.getRelativePath());
            item.put("uri", song.getUri() == null
                    ? ""
                    : song.getUri().toString());
            item.put("duration", song.getDuration());

            songs.put(item);

            playlist.put("songs", songs);

            savePlaylists(playlists);

            return true;

        } catch (JSONException e) {
            return false;
        }
    }

    public synchronized boolean removeSong(
            String playlistId,
            String stableKey) {

        JSONArray playlists = readPlaylists();

        JSONObject playlist = findPlaylist(playlists, playlistId);

        if (playlist == null) {
            return false;
        }

        JSONArray songs = playlist.optJSONArray("songs");

        if (songs == null) {
            return false;
        }

        JSONArray updatedSongs = new JSONArray();

        boolean removed = false;

        for (int i = 0; i < songs.length(); i++) {

            JSONObject item = songs.optJSONObject(i);

            if (item == null) {
                continue;
            }

            if (!removed &&
                    stableKey.equals(item.optString("stableKey"))) {

                removed = true;
                continue;
            }

            updatedSongs.put(item);
        }

        if (removed) {

            try {
                playlist.put("songs", updatedSongs);
                savePlaylists(playlists);
            } catch (JSONException e) {
                return false;
            }
        }

        return removed;
    }

    public synchronized boolean renamePlaylist(
            String playlistId,
            String newName) {

        if (newName == null || newName.trim().isEmpty()) {
            return false;
        }

        JSONArray playlists = readPlaylists();

        JSONObject playlist = findPlaylist(playlists, playlistId);

        if (playlist == null) {
            return false;
        }

        try {

            playlist.put("name", newName.trim());

            savePlaylists(playlists);

            return true;

        } catch (JSONException e) {
            return false;
        }
    }

    public synchronized boolean deletePlaylist(String playlistId) {

        JSONArray playlists = readPlaylists();

        JSONArray updated = new JSONArray();

        boolean removed = false;

        for (int i = 0; i < playlists.length(); i++) {

            JSONObject item = playlists.optJSONObject(i);

            if (item == null) {
                continue;
            }

            if (!removed &&
                    playlistId.equals(item.optString("id"))) {

                removed = true;
                continue;
            }

            updated.put(item);
        }

        if (removed) {
            savePlaylists(updated);
        }

        return removed;
    }

    private JSONObject findPlaylist(
            JSONArray playlists,
            String playlistId) {

        if (playlistId == null) {
            return null;
        }

        for (int i = 0; i < playlists.length(); i++) {

            JSONObject item = playlists.optJSONObject(i);

            if (item != null &&
                    playlistId.equals(item.optString("id"))) {

                return item;
            }
        }

        return null;
    }

    private JSONArray readPlaylists() {

        String json = preferences.getString(KEY_PLAYLISTS, "[]");

        try {
            return new JSONArray(json);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void savePlaylists(JSONArray playlists) {

        preferences.edit()
                .putString(KEY_PLAYLISTS, playlists.toString())
                .apply();
    }
}
