package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryVideo {

    private final long id;
    private final Uri uri;
    private final String displayName;
    private final long duration;
    private final long dateAdded;
    private final String folderName;

    public GalleryVideo(
            long id,
            Uri uri,
            String displayName,
            long duration,
            long dateAdded
    ) {
        this(id, uri, displayName, duration, dateAdded, "Videos");
    }

    public GalleryVideo(
            long id,
            Uri uri,
            String displayName,
            long duration,
            long dateAdded,
            String folderName
    ) {
        this.id = id;
        this.uri = uri;
        this.displayName = displayName;
        this.duration = duration;
        this.dateAdded = dateAdded;
        this.folderName = folderName == null || folderName.trim().isEmpty()
                ? "Videos"
                : folderName;
    }

    public long getId() {
        return id;
    }

    public Uri getUri() {
        return uri;
    }

    public String getDisplayName() {
        return displayName;
    }

    public long getDuration() {
        return duration;
    }

    public long getDateAdded() {
        return dateAdded;
    }

    public String getFolderName() {
        return folderName;
    }
}