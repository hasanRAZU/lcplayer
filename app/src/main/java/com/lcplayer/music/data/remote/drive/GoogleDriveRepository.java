
package com.lcplayer.music.data.remote.drive;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONException;

public class GoogleDriveRepository {

    private final DriveApiClient apiClient;

    public GoogleDriveRepository() {
        this.apiClient = new DriveApiClient();
    }

    public List<DriveFile> getFolderContents(String folderLink)
            throws IOException, JSONException {

        String folderId =
                DriveFolderLinkParser.extractFolderId(folderLink);

        List<DriveFile> allFiles = new ArrayList<>();

        String pageToken = null;

        do {
            String response =
                    apiClient.listFolderFiles(folderId, pageToken);

            allFiles.addAll(DriveFileParser.parse(response));

            pageToken =
                    DriveFileParser.getNextPageToken(response);

        } while (pageToken != null && !pageToken.isEmpty());

        return allFiles;
    }
}
