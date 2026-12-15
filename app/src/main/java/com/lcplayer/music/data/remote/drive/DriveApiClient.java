
package com.lcplayer.music.data.remote.drive;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import okhttp3.Call;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class DriveApiClient {

    private static final String BASE_URL =
            "https://www.googleapis.com/drive/v3/";

    private final OkHttpClient httpClient;

    public DriveApiClient() {
        this.httpClient = new OkHttpClient();
    }

    public interface DownloadProgressListener {
        void onProgress(long downloadedBytes, long totalBytes);
    }

    public static final class DownloadHandle {

        private volatile Call call;
        private volatile boolean cancelled = false;

        public void cancel() {
            cancelled = true;

            Call currentCall = call;

            if (currentCall != null) {
                currentCall.cancel();
            }
        }

        public boolean isCancelled() {
            return cancelled;
        }

        private void attach(Call newCall) {
            call = newCall;

            if (cancelled) {
                newCall.cancel();
            }
        }

        private void detach() {
            call = null;
        }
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
            OutputStream outputStream,
            DownloadProgressListener progressListener,
            DownloadHandle downloadHandle
    ) throws IOException {

        if (fileId == null || fileId.trim().isEmpty()) {
            throw new IOException("Drive file ID is empty");
        }

        if (outputStream == null) {
            throw new IOException("Download output is unavailable");
        }

        if (downloadHandle == null) {
            throw new IOException("Download handle is unavailable");
        }

        if (downloadHandle.isCancelled()) {
            throw new IOException("Download cancelled");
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
                .header(
                        "X-Android-Cert",
                        "6508B4C6C0AE2AF950E2C9E1BC63925621398229"
                )
                .get()
                .build();

        Call call = httpClient.newCall(request);
        downloadHandle.attach(call);

        try (Response response = call.execute()) {

            if (downloadHandle.isCancelled()) {
                throw new IOException("Download cancelled");
            }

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

            long totalBytes = response.body().contentLength();
            long downloadedBytes = 0L;

            try (InputStream input =
                         response.body().byteStream()) {

                byte[] buffer = new byte[8192];
                int bytesRead;

                while ((bytesRead = input.read(buffer)) != -1) {

                    if (downloadHandle.isCancelled()) {
                        throw new IOException("Download cancelled");
                    }

                    outputStream.write(buffer, 0, bytesRead);

                    downloadedBytes += bytesRead;

                    if (progressListener != null) {
                        progressListener.onProgress(
                                downloadedBytes,
                                totalBytes
                        );
                    }
                }

                if (downloadHandle.isCancelled()) {
                    throw new IOException("Download cancelled");
                }

                outputStream.flush();
            }

        } finally {
            downloadHandle.detach();
        }
    }

    private String executeRequest(HttpUrl url)
            throws IOException {

        Request request = new Request.Builder()
                .url(url)
                .header("X-Android-Package", "com.lcplayer.music")
                .header(
                        "X-Android-Cert",
                        "6508B4C6C0AE2AF950E2C9E1BC63925621398229"
                )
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
