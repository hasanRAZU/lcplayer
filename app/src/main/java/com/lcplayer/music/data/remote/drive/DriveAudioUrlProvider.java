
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

        String webContentLink = file.getWebContentLink();

        if (webContentLink != null
                && !webContentLink.trim().isEmpty()) {
            return webContentLink;
        }

        return new Uri.Builder()
                .scheme("https")
                .authority("drive.google.com")
                .appendPath("uc")
                .appendQueryParameter("export", "download")
                .appendQueryParameter("id", file.getId())
                .build()
                .toString();
    }
}
