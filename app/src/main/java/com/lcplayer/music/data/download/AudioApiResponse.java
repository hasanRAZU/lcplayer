
package com.lcplayer.music.data.download;

public final class AudioApiResponse {

    private final boolean success;
    private final String downloadUrl;
    private final String fileName;
    private final String mimeType;
    private final String message;

    public AudioApiResponse(
            boolean success,
            String downloadUrl,
            String fileName,
            String mimeType,
            String message
    ) {
        this.success = success;
        this.downloadUrl = clean(downloadUrl);
        this.fileName = clean(fileName);
        this.mimeType = clean(mimeType);
        this.message = clean(message);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public String getMimeType() {
        return mimeType;
    }

    public String getMessage() {
        return message;
    }

    public boolean hasValidDownloadUrl() {
        return success
                && AudioDownloadUrlValidator.isValidHttpsUrl(downloadUrl);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
