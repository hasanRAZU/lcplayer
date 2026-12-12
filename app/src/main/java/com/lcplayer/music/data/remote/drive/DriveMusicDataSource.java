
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

    public List<DriveFile> getFolderContents(String folderLink)
            throws IOException, JSONException {

        return repository.getFolderContents(folderLink);
    }

    public List<DriveFile> getFolderContentsById(String folderId)
            throws IOException, JSONException {

        return repository.getFolderContentsById(folderId);
    }

    public List<Song> getSongs(String folderLink)
            throws IOException, JSONException {

        List<DriveFile> files =
                repository.getFolderContents(folderLink);

        return convertAudioFiles(files);
    }

    public List<Song> getSongsByFolderId(String folderId)
            throws IOException, JSONException {

        List<DriveFile> files =
                repository.getFolderContentsById(folderId);

        return convertAudioFiles(files);
    }

    private List<Song> convertAudioFiles(List<DriveFile> files) {

        List<Song> songs = new ArrayList<>();

        for (DriveFile file : files) {

            if (file.isAudio()) {
                songs.add(DriveSongMapper.toSong(file));
            }
        }

        return songs;
    }
}
