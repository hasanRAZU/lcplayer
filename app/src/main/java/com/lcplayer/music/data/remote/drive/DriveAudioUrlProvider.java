
package com.lcplayer.music.data.remote.drive;

import android.net.Uri;

public final class DriveAudioUrlProvider {

    private DriveAudioUrlProvider() {
    }

    public static String getStreamingUrl(DriveFile file) {

        if (file == null || !file.isAudio()) {
            throw new IllegalArgumentException(
                    "Invalid Google Drive audio file"
            );
        }

        String apiKey = DriveConfig.getApiKey();

        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException(
                    "Google Drive API key is not configured"
            );
        }

        return new Uri.Builder()
                .scheme("https")
                .authority("www.googleapis.com")
                .appendPath("drive")
                .appendPath("v3")
                .appendPath("files")
                .appendPath(file.getId())
                .appendQueryParameter("alt", "media")
                .appendQueryParameter("key", apiKey)
                .build()
                .toString();
    }
}
