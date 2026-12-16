
package com.lcplayer.music.data.gallery;

import android.net.Uri;

public final class GalleryAlbum {

    private final String id;
    private final String name;
    private final int photoCount;
    private final Uri coverUri;

    public GalleryAlbum(
            String id,
            String name,
            int photoCount,
            Uri coverUri
    ) {
        this.id = id;
        this.name = name;
        this.photoCount = photoCount;
        this.coverUri = coverUri;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public Uri getCoverUri() {
        return coverUri;
    }
}
