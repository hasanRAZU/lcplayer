
package com.lcplayer.music.data.remote.drive;

import java.io.IOException;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import java.io.InputStream;
import java.io.OutputStream;
public final class DriveApiClient {

    private static final String BASE_URL =
            "https://www.googleapis.com/drive/v3/";

    private final OkHttpClient httpClient;

    public DriveApiClient() {
        this.httpClient = new OkHttpClient();
    }

    public String get(String endpoint) throws IOException {

        HttpUrl url = HttpUrl.parse(BASE_URL + endpoint);

        if (url == null) {
            throw new IOException("Invalid Google Drive API URL");
        }

        HttpUrl requestUrl = url.newBuilder()
                .addQueryParameter("key", DriveConfig.getApiKey())
                .build();

        return executeRequest(requestUrl);
    }

    public String listFolderFiles(String folderId)
            throws IOException {

        return listFolderFiles(folderId, null);
    }

    public String listFolderFiles(String folderId, String pageToken)
            throws IOException {

        if (folderId == null || folderId.trim().isEmpty()) {
            throw new IOException("Folder ID is empty");
        }

        HttpUrl url = HttpUrl.parse(BASE_URL + "files");

        if (url == null) {
            throw new IOException("Invalid Google Drive API URL");
        }

        HttpUrl.Builder builder = url.newBuilder()
                .addQueryParameter(
                        "q",
                        "'" + folderId + "' in parents and trashed = false"
                )
                .addQueryParameter(
                        "fields",
                        "files(id,name,mimeType,webContentLink,thumbnailLink),nextPageToken"
                )
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("key", DriveConfig.getApiKey());

        if (pageToken != null && !pageToken.isEmpty()) {
            builder.addQueryParameter("pageToken", pageToken);
        }

        return executeRequest(builder.build());
    }



    public void downloadFile(
            String fileId,
            OutputStream outputStream
    ) throws IOException {

        if (fileId == null || fileId.trim().isEmpty()) {
            throw new IOException("Drive file ID is empty");
        }

        if (outputStream == null) {
            throw new IOException("Download output is unavailable");
        }

        HttpUrl url = HttpUrl.parse(BASE_URL + "files");

        if (url == null) {
            throw new IOException("Invalid Google Drive API URL");
        }

        HttpUrl requestUrl = url.newBuilder()
                .addPathSegment(fileId)
                .addQueryParameter("alt", "media")
                .addQueryParameter("key", DriveConfig.getApiKey())
                .build();

        Request request = new Request.Builder()
                .url(requestUrl)
                .header("X-Android-Package", "com.lcplayer.music")
                .header("X-Android-Cert",
                        "6508B4C6C0AE2AF950E2C9E1BC63925621398229")
                .get()
                .build();

        try (Response response =
                     httpClient.newCall(request).execute()) {

            if (!response.isSuccessful()) {
                String error = response.body() != null
                        ? response.body().string()
                        : "Unknown error";

                throw new IOException(
                        "Download failed: HTTP "
                                + response.code()
                                + " - "
                                + error
                );
            }

            if (response.body() == null) {
                throw new IOException("Empty download response");
            }

            try (InputStream input =
                         response.body().byteStream()) {

                byte[] buffer = new byte[8192];
                int bytesRead;

                while ((bytesRead = input.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }

                outputStream.flush();
            }
        }
    }
    private String executeRequest(HttpUrl url)
            throws IOException {

        Request request = new Request.Builder()
                .url(url)
                .header("X-Android-Package", "com.lcplayer.music")
                .header("X-Android-Cert", "6508B4C6C0AE2AF950E2C9E1BC63925621398229")
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {

            if (response.body() == null) {
                throw new IOException("Empty response from Google Drive");
            }

            String responseBody = response.body().string();

            if (!response.isSuccessful()) {
                throw new IOException(
                        "Google Drive API error: HTTP "
                                + response.code()
                                + " - "
                                + responseBody
                );
            }

            return responseBody;
        }
    }

}
