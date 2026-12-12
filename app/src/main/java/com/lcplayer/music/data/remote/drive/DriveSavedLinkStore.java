
package com.lcplayer.music.data.remote.drive;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class DriveSavedLinkStore {

    private static final String PREF_NAME = "drive_saved_links";
    private static final String KEY_LINKS = "custom_links";

    public static final String PRESET_LABEL =
            "Raju Favourite Songs";

    public static final String PRESET_URL =
            "https://drive.google.com/drive/folders/1ygYFnC57pb9DE7av6LludCBeBJRX8jme";

    private DriveSavedLinkStore() {
    }

    public static class SavedLink {

        private final String label;
        private final String url;
        private final boolean permanent;

        public SavedLink(String label, String url, boolean permanent) {
            this.label = label;
            this.url = url;
            this.permanent = permanent;
        }

        public String getLabel() {
            return label;
        }

        public String getUrl() {
            return url;
        }

        public boolean isPermanent() {
            return permanent;
        }
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }

    public static List<SavedLink> getSavedLinks(Context context) {

        List<SavedLink> links = new ArrayList<>();

        // Permanent predefined link.
        links.add(new SavedLink(
                PRESET_LABEL,
                PRESET_URL,
                true
        ));

        String json = getPreferences(context)
                .getString(KEY_LINKS, "[]");

        try {
            JSONArray array = new JSONArray(json);

            for (int i = 0; i < array.length(); i++) {

                JSONObject object = array.getJSONObject(i);

                String label = object.optString("label", "");
                String url = object.optString("url", "");

                if (!label.trim().isEmpty()
                        && !url.trim().isEmpty()
                        && !PRESET_URL.equals(url)) {

                    links.add(new SavedLink(
                            label,
                            url,
                            false
                    ));
                }
            }

        } catch (JSONException ignored) {
            // Keep the permanent link if stored data is invalid.
        }

        return links;
    }

    public static boolean saveLink(
            Context context,
            String label,
            String url
    ) {

        if (label == null || label.trim().isEmpty()
                || url == null || url.trim().isEmpty()) {
            return false;
        }

        String cleanLabel = label.trim();
        String cleanUrl = url.trim();

        final String folderId;

        try {
            folderId = DriveFolderLinkParser.extractFolderId(cleanUrl);
        } catch (IllegalArgumentException e) {
            return false;
        }

        if (PRESET_URL.equals(cleanUrl)) {
            return false;
        }

        List<SavedLink> existing = getSavedLinks(context);

        for (SavedLink link : existing) {
            if (link.getUrl().equals(cleanUrl)) {
                return false;
            }
        }

        JSONArray array = getCustomLinksJson(context);

        JSONObject object = new JSONObject();

        try {
            object.put("label", cleanLabel);
            object.put("url", cleanUrl);
            object.put("folderId", folderId);

            array.put(object);

        } catch (JSONException e) {
            return false;
        }

        return getPreferences(context)
                .edit()
                .putString(KEY_LINKS, array.toString())
                .commit();
    }

    public static boolean removeLink(Context context, String url) {

        if (url == null || PRESET_URL.equals(url.trim())) {
            return false;
        }

        JSONArray oldArray = getCustomLinksJson(context);
        JSONArray newArray = new JSONArray();

        for (int i = 0; i < oldArray.length(); i++) {

            JSONObject object = oldArray.optJSONObject(i);

            if (object == null) {
                continue;
            }

            if (!url.trim().equals(object.optString("url", ""))) {
                newArray.put(object);
            }
        }

        return getPreferences(context)
                .edit()
                .putString(KEY_LINKS, newArray.toString())
                .commit();
    }

    private static JSONArray getCustomLinksJson(Context context) {

        String json = getPreferences(context)
                .getString(KEY_LINKS, "[]");

        try {
            return new JSONArray(json);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}
