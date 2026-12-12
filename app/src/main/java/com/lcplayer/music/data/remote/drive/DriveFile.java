
package com.lcplayer.music.data.remote.drive;

public class DriveFile {

    private final String id;
    private final String name;
    private final String mimeType;
    private final String webContentLink;
    private final String thumbnailLink;

    public DriveFile(
            String id,
            String name,
            String mimeType,
            String webContentLink,
            String thumbnailLink
    ) {
        this.id = id;
        this.name = name;
        this.mimeType = mimeType;
        this.webContentLink = webContentLink;
        this.thumbnailLink = thumbnailLink;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getMimeType() {
        return mimeType;
    }

    public String getWebContentLink() {
        return webContentLink;
    }

    public String getThumbnailLink() {
        return thumbnailLink;
    }

    public boolean isAudio() {
        return mimeType != null
                && mimeType.startsWith("audio/");
    }

    public boolean isFolder() {
        return "application/vnd.google-apps.folder".equals(mimeType);
    }
}
