package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryPhoto {

    private final long id;
    private final Uri uri;
    private final String displayName;
    private final long dateAdded;
    private final long dateModified;
    private final String folderName;

    public GalleryPhoto(
            long id,
            Uri uri,
            String displayName,
            long dateAdded,
            long dateModified
    ) {
        this(id, uri, displayName, dateAdded, dateModified, "Pictures");
    }

    public GalleryPhoto(
            long id,
            Uri uri,
            String displayName,
            long dateAdded,
            long dateModified,
            String folderName
    ) {
        this.id = id;
        this.uri = uri;
        this.displayName = displayName;
        this.dateAdded = dateAdded;
        this.dateModified = dateModified;
        this.folderName = folderName == null || folderName.trim().isEmpty()
                ? "Pictures"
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

    public long getDateAdded() {
        return dateAdded;
    }

    public long getDateModified() {
        return dateModified;
    }

    public String getFolderName() {
        return folderName;
    }
}