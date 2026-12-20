
package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryVideo {

    private final long id;
    private final Uri uri;
    private final String displayName;
    private final long duration;
    private final long dateAdded;

    public GalleryVideo(
            long id,
            Uri uri,
            String displayName,
            long duration,
            long dateAdded
    ) {
        this.id = id;
        this.uri = uri;
        this.displayName = displayName;
        this.duration = duration;
        this.dateAdded = dateAdded;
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
}
