
package com.lcplayer.music.data.download;

import android.net.Uri;

public final class DownloadedAudio {

    private final long id;
    private final Uri uri;
    private final String displayName;
    private final String title;
    private final String artist;
    private final String mimeType;
    private final long duration;
    private final long size;

    public DownloadedAudio(
            long id,
            Uri uri,
            String displayName,
            String title,
            String artist,
            String mimeType,
            long duration,
            long size
    ) {
        this.id = id;
        this.uri = uri;
        this.displayName = displayName;
        this.title = title;
        this.artist = artist;
        this.mimeType = mimeType;
        this.duration = duration;
        this.size = size;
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

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getMimeType() {
        return mimeType;
    }

    public long getDuration() {
        return duration;
    }

    public long getSize() {
        return size;
    }
}
