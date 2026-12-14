
package com.lcplayer.music.data.remote.drive;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

public final class DriveDownloadStore {

    private static final String PREF_NAME =
            "drive_download_store";

    private final SharedPreferences preferences;

    public DriveDownloadStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }

    public void save(String driveFileId, Uri localUri) {

        if (driveFileId == null || localUri == null) {
            return;
        }

        preferences.edit()
                .putString(driveFileId, localUri.toString())
                .apply();
    }

    public Uri getLocalUri(String driveFileId) {

        if (driveFileId == null) {
            return null;
        }

        String uri = preferences.getString(
                driveFileId,
                null
        );

        if (uri == null || uri.trim().isEmpty()) {
            return null;
        }

        return Uri.parse(uri);
    }

    public void remove(String driveFileId) {
        preferences.edit()
                .remove(driveFileId)
                .apply();
    }

    public boolean isDownloaded(String driveFileId) {
        return getLocalUri(driveFileId) != null;
    }
}
