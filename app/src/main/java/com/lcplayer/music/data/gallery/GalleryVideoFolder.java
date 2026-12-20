
package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryVideoFolder {

    private final String id;
    private final String name;
    private final int videoCount;
    private final Uri coverUri;

    public GalleryVideoFolder(
            String id,
            String name,
            int videoCount,
            Uri coverUri
    ) {
        this.id = id;
        this.name = name;
        this.videoCount = videoCount;
        this.coverUri = coverUri;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getVideoCount() {
        return videoCount;
    }

    public Uri getCoverUri() {
        return coverUri;
    }
}
