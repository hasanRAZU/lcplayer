
package com.lcplayer.music.data.remote.drive;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class DriveFileParser {

    private DriveFileParser() {
    }

    public static List<DriveFile> parse(String json)
            throws JSONException {

        List<DriveFile> files = new ArrayList<>();

        JSONObject root = new JSONObject(json);
        JSONArray fileArray = root.optJSONArray("files");

        if (fileArray == null) {
            return files;
        }

        for (int i = 0; i < fileArray.length(); i++) {

            JSONObject item = fileArray.getJSONObject(i);

            DriveFile file = new DriveFile(
                    item.optString("id", ""),
                    item.optString("name", ""),
                    item.optString("mimeType", ""),
                    item.optString("webContentLink", null),
                    item.optString("thumbnailLink", null)
            );

            files.add(file);
        }

        return files;
    }

    public static String getNextPageToken(String json)
            throws JSONException {

        JSONObject root = new JSONObject(json);

        return root.optString("nextPageToken", null);
    }
}
