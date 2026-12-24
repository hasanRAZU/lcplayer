
package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryTrashItem {

    public static final int TYPE_PHOTO = 1;
    public static final int TYPE_VIDEO = 2;

    private final Uri uri;
    private final String displayName;
    private final String folderName;
    private final int mediaType;
    private final long duration;

    public GalleryTrashItem(
            Uri uri,
            String displayName,
            String folderName,
            int mediaType,
            long duration
    ) {
        this.uri = uri;
        this.displayName = displayName;
        this.folderName = folderName;
        this.mediaType = mediaType;
        this.duration = duration;
    }

    public Uri getUri() {
        return uri;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getFolderName() {
        return folderName;
    }

    public int getMediaType() {
        return mediaType;
    }

    public long getDuration() {
        return duration;
    }

    public boolean isPhoto() {
        return mediaType == TYPE_PHOTO;
    }

    public boolean isVideo() {
        return mediaType == TYPE_VIDEO;
    }
}
