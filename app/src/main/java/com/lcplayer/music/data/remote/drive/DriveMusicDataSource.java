
package com.lcplayer.music.data.remote.drive;

import com.lcplayer.music.domain.model.Song;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONException;

public class DriveMusicDataSource {

    private final GoogleDriveRepository repository;

    public DriveMusicDataSource() {
        repository = new GoogleDriveRepository();
    }

    public List<Song> getSongs(String folderLink)
            throws IOException, JSONException {

        List<DriveFile> files =
                repository.getFolderContents(folderLink);

        List<Song> songs = new ArrayList<>();

        for (DriveFile file : files) {

            if (file.isAudio()) {
                songs.add(DriveSongMapper.toSong(file));
            }
        }

        return songs;
    }
}
