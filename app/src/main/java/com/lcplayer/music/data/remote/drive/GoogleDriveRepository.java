
package com.lcplayer.music.data.remote.drive;

import java.io.IOException;
import java.io.OutputStream;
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

        return getFolderContentsById(folderId);
    }

    public List<DriveFile> getFolderContentsById(String folderId)
            throws IOException, JSONException {

        if (folderId == null || folderId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Google Drive folder ID is empty"
            );
        }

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

    public void downloadFile(
            String fileId,
            OutputStream outputStream,
            DriveApiClient.DownloadProgressListener progressListener,
            DriveApiClient.DownloadHandle downloadHandle
    ) throws IOException {

        apiClient.downloadFile(
                fileId,
                outputStream,
                progressListener,
                downloadHandle
        );
    }
}
