
package com.lcplayer.music.data.local;

import android.net.Uri;
import android.os.Bundle;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class PlaybackQueueSerializer {

    private PlaybackQueueSerializer() {
    }

    public static String serialize(List<MediaItem> items) {

        JSONArray array = new JSONArray();

        for (MediaItem item : items) {

            JSONObject object = new JSONObject();

            try {

                String mediaId = item.mediaId;

                boolean isDriveItem =
                        mediaId.startsWith("google_drive:");

                object.put("mediaId", mediaId);

                object.put(
                        "uri",
                        !isDriveItem
                                && item.localConfiguration != null
                                ? item.localConfiguration.uri.toString()
                                : ""
                );

                MediaMetadata metadata = item.mediaMetadata;

                object.put(
                        "title",
                        metadata.title != null
                                ? metadata.title.toString()
                                : ""
                );

                object.put(
                        "artist",
                        metadata.artist != null
                                ? metadata.artist.toString()
                                : ""
                );

                object.put(
                        "albumTitle",
                        metadata.albumTitle != null
                                ? metadata.albumTitle.toString()
                                : ""
                );

                Bundle extras = metadata.extras;

                if (extras != null) {

                    JSONObject extrasJson = new JSONObject();

                    for (String key : extras.keySet()) {

                        Object value = extras.get(key);

                        if (value instanceof String
                                || value instanceof Boolean
                                || value instanceof Integer
                                || value instanceof Long) {

                            extrasJson.put(key, value);
                        }
                    }

                    object.put("extras", extrasJson);
                }

                array.put(object);

            } catch (JSONException e) {

                throw new IllegalStateException(
                        "Unable to serialize playback queue",
                        e
                );
            }
        }

        return array.toString();
    }

    public static List<MediaItem> deserialize(String json)
            throws JSONException {

        List<MediaItem> items = new ArrayList<>();

        if (json == null || json.trim().isEmpty()) {
            return items;
        }

        JSONArray array = new JSONArray(json);

        for (int i = 0; i < array.length(); i++) {

            JSONObject object = array.getJSONObject(i);

            String mediaId = object.optString("mediaId", "");
            String uriString = object.optString("uri", "");

            MediaMetadata.Builder metadataBuilder =
                    new MediaMetadata.Builder()
                            .setTitle(object.optString("title", ""))
                            .setArtist(object.optString("artist", ""))
                            .setAlbumTitle(object.optString("albumTitle", ""));

            JSONObject extrasJson = object.optJSONObject("extras");

            if (extrasJson != null) {

                Bundle extras = new Bundle();

                Iterator<String> keys = extrasJson.keys();

                while (keys.hasNext()) {

                    String key = keys.next();
                    Object value = extrasJson.opt(key);

                    if (value instanceof String) {
                        extras.putString(key, (String) value);
                    } else if (value instanceof Boolean) {
                        extras.putBoolean(key, (Boolean) value);
                    } else if (value instanceof Integer) {
                        extras.putInt(key, (Integer) value);
                    } else if (value instanceof Long) {
                        extras.putLong(key, (Long) value);
                    }
                }

                metadataBuilder.setExtras(extras);
            }

            MediaItem.Builder itemBuilder =
                    new MediaItem.Builder()
                            .setMediaId(mediaId)
                            .setMediaMetadata(metadataBuilder.build());

            if (!uriString.isEmpty()) {
                itemBuilder.setUri(Uri.parse(uriString));
            }

            items.add(itemBuilder.build());
        }

        return items;
    }
}
