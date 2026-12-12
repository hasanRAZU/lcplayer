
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
    private static final String KEY_PRESET_HIDDEN = "preset_hidden";

    public static final String PRESET_LABEL = "Raju Favourite Songs";

    public static final String PRESET_URL =
            "https://drive.google.com/drive/folders/1ygYFnC57pb9DE7av6LludCBeBJRX8jme";

    private DriveSavedLinkStore() {
    }

    public static class SavedLink {

        private final String label;
        private final String url;
        private final boolean permanent;
        private final boolean hidden;

        public SavedLink(
                String label,
                String url,
                boolean permanent,
                boolean hidden
        ) {
            this.label = label;
            this.url = url;
            this.permanent = permanent;
            this.hidden = hidden;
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

        public boolean isHidden() {
            return hidden;
        }
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    // Returns all links, including hidden links.
    public static List<SavedLink> getAllLinks(Context context) {

        List<SavedLink> links = new ArrayList<>();

        SharedPreferences preferences = getPreferences(context);

        boolean presetHidden = preferences.getBoolean(
                KEY_PRESET_HIDDEN,
                false
        );

        links.add(new SavedLink(
                PRESET_LABEL,
                PRESET_URL,
                true,
                presetHidden
        ));

        JSONArray array = getCustomLinksJson(context);

        for (int i = 0; i < array.length(); i++) {

            JSONObject object = array.optJSONObject(i);

            if (object == null) {
                continue;
            }

            String label = object.optString("label", "");
            String url = object.optString("url", "");

            if (label.trim().isEmpty()
                    || url.trim().isEmpty()
                    || PRESET_URL.equals(url)) {
                continue;
            }

            links.add(new SavedLink(
                    label,
                    url,
                    false,
                    object.optBoolean("hidden", false)
            ));
        }

        return links;
    }

    // Returns only visible links.
    public static List<SavedLink> getSavedLinks(Context context) {

        List<SavedLink> visibleLinks = new ArrayList<>();

        for (SavedLink link : getAllLinks(context)) {
            if (!link.isHidden()) {
                visibleLinks.add(link);
            }
        }

        return visibleLinks;
    }

    // Returns only hidden links.
    public static List<SavedLink> getHiddenLinks(Context context) {

        List<SavedLink> hiddenLinks = new ArrayList<>();

        for (SavedLink link : getAllLinks(context)) {
            if (link.isHidden()) {
                hiddenLinks.add(link);
            }
        }

        return hiddenLinks;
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

        // Prevent duplicate URLs, including hidden links.
        for (SavedLink link : getAllLinks(context)) {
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
            object.put("hidden", false);

            array.put(object);

        } catch (JSONException e) {
            return false;
        }

        return getPreferences(context)
                .edit()
                .putString(KEY_LINKS, array.toString())
                .commit();
    }

    // Hide or restore a link.
    public static boolean setLinkHidden(
            Context context,
            String url,
            boolean hidden
    ) {

        if (url == null || url.trim().isEmpty()) {
            return false;
        }

        String cleanUrl = url.trim();

        // The permanent preset has its own preference.
        if (PRESET_URL.equals(cleanUrl)) {

            return getPreferences(context)
                    .edit()
                    .putBoolean(KEY_PRESET_HIDDEN, hidden)
                    .commit();
        }

        JSONArray oldArray = getCustomLinksJson(context);
        JSONArray newArray = new JSONArray();

        boolean found = false;

        for (int i = 0; i < oldArray.length(); i++) {

            JSONObject object = oldArray.optJSONObject(i);

            if (object == null) {
                continue;
            }

            if (cleanUrl.equals(object.optString("url", ""))) {

                try {
                    object.put("hidden", hidden);
                    found = true;
                } catch (JSONException e) {
                    return false;
                }
            }

            newArray.put(object);
        }

        if (!found) {
            return false;
        }

        return getPreferences(context)
                .edit()
                .putString(KEY_LINKS, newArray.toString())
                .commit();
    }

    public static boolean hideLink(Context context, String url) {
        return setLinkHidden(context, url, true);
    }

    public static boolean restoreLink(Context context, String url) {
        return setLinkHidden(context, url, false);
    }

    // Permanently removes custom links only.
    public static boolean removeLink(Context context, String url) {

        if (url == null || PRESET_URL.equals(url.trim())) {
            return false;
        }

        String cleanUrl = url.trim();

        JSONArray oldArray = getCustomLinksJson(context);
        JSONArray newArray = new JSONArray();

        boolean found = false;

        for (int i = 0; i < oldArray.length(); i++) {

            JSONObject object = oldArray.optJSONObject(i);

            if (object == null) {
                continue;
            }

            if (cleanUrl.equals(object.optString("url", ""))) {
                found = true;
            } else {
                newArray.put(object);
            }
        }

        if (!found) {
            return false;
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
