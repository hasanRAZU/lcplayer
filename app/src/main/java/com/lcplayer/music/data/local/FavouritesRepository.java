
package com.lcplayer.music.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.lcplayer.music.domain.model.Song;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class FavouritesRepository {

    private static final String PREFS_NAME = "lcplayer_favourites";
    private static final String KEY_FAVOURITES = "favourites";

    private final SharedPreferences preferences;

    public FavouritesRepository(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public synchronized boolean isFavourite(Song song) {

        if (song == null) {
            return false;
        }

        for (Song favourite : getFavourites()) {
            if (favourite.getStableKey().equals(song.getStableKey())) {
                return true;
            }
        }

        return false;
    }

    public synchronized void addFavourite(Song song) {

        if (song == null || song.getUri() == null) {
            return;
        }

        List<Song> favourites = getFavourites();

        for (Song favourite : favourites) {
            if (favourite.getStableKey().equals(song.getStableKey())) {
                return;
            }
        }

        favourites.add(song);
        saveFavourites(favourites);
    }

    public synchronized void removeFavourite(Song song) {

        if (song == null) {
            return;
        }

        List<Song> favourites = getFavourites();

        for (int i = 0; i < favourites.size(); i++) {

            if (favourites.get(i).getStableKey()
                    .equals(song.getStableKey())) {

                favourites.remove(i);
                break;
            }
        }

        saveFavourites(favourites);
    }

    public synchronized void toggleFavourite(Song song) {

        if (isFavourite(song)) {
            removeFavourite(song);
        } else {
            addFavourite(song);
        }
    }

    public synchronized List<Song> getFavourites() {

        List<Song> result = new ArrayList<>();

        String savedJson = preferences.getString(
                KEY_FAVOURITES, "[]"
        );

        try {

            JSONArray array = new JSONArray(savedJson);

            for (int i = 0; i < array.length(); i++) {

                JSONObject object = array.getJSONObject(i);

                String sourceType = object.optString("sourceType", "local");
                String sourceId = object.optString("sourceId", "");
                long id = object.optLong("id", -1);

                String title = object.optString("title", "Unknown");
                String artist = object.optString("artist", "Unknown artist");
                String relativePath = object.optString("relativePath", "");
                String uriString = object.optString("uri", "");

                long duration = object.optLong("duration", 0);

                if (uriString.isEmpty()) {
                    continue;
                }

                Song song = new Song(
                        sourceType,
                        sourceId,
                        id,
                        title,
                        artist,
                        relativePath,
                        Uri.parse(uriString),
                        duration
                );

                result.add(song);
            }

        } catch (JSONException e) {
            e.printStackTrace();
        }

        return result;
    }

    private void saveFavourites(List<Song> favourites) {

        JSONArray array = new JSONArray();

        for (Song song : favourites) {

            try {

                JSONObject object = new JSONObject();

                object.put("sourceType", song.getSourceType());
                object.put("sourceId", song.getSourceId());

                object.put("id", song.getId());
                object.put("title", song.getTitle());
                object.put("artist", song.getArtist());
                object.put("relativePath", song.getRelativePath());

                object.put(
                        "uri",
                        song.getUri() == null
                                ? ""
                                : song.getUri().toString()
                );

                object.put("duration", song.getDuration());

                array.put(object);

            } catch (JSONException e) {
                e.printStackTrace();
            }
        }

        preferences.edit()
                .putString(KEY_FAVOURITES, array.toString())
                .apply();
    }
}
