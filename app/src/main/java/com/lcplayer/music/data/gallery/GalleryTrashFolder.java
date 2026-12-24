
package com.lcplayer.music.data.gallery;

public final class GalleryTrashFolder {

    private final String folderName;
    private final int photoCount;
    private final int videoCount;

    public GalleryTrashFolder(
            String folderName,
            int photoCount,
            int videoCount
    ) {
        this.folderName = folderName;
        this.photoCount = photoCount;
        this.videoCount = videoCount;
    }

    public String getFolderName() {
        return folderName;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public int getVideoCount() {
        return videoCount;
    }

    public int getTotalCount() {
        return photoCount + videoCount;
    }

    public String getDisplayCount() {
        return photoCount + " photos • " + videoCount + " videos";
    }
}
