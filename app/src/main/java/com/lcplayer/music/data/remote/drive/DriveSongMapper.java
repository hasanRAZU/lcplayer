
package com.lcplayer.music.data.remote.drive;

import android.net.Uri;

import com.lcplayer.music.domain.model.Song;

public final class DriveSongMapper {

    private DriveSongMapper() {
    }

    public static Song toSong(DriveFile file) {

        if (file == null || !file.isAudio()) {
            throw new IllegalArgumentException(
                    "Invalid Google Drive audio file"
            );
        }

        String streamingUrl =
                DriveAudioUrlProvider.getStreamingUrl(file);

        return new Song(
                "google_drive",
                file.getId(),
                0L,
                file.getName(),
                "Unknown artist",
                "Google Drive",
                Uri.parse(streamingUrl),
                0L
        );
    }
}
