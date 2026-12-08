
package com.lcplayer.music.domain.model;

import android.net.Uri;

public class Song {

    private final String sourceType;
    private final String sourceId;

    private final long id;
    private final String title;
    private final String artist;
    private final String relativePath;
    private final Uri uri;
    private final long duration;

    // Existing constructor: keeps LocalMusicRepository compatible.
    public Song(long id, String title, String artist,
                String relativePath, Uri uri, long duration) {

        this("local", String.valueOf(id), id,
                title, artist, relativePath, uri, duration);
    }

    // Source-aware constructor for local and future remote songs.
    public Song(String sourceType, String sourceId, long id,
                String title, String artist,
                String relativePath, Uri uri, long duration) {

        this.sourceType = sourceType == null ? "local" : sourceType;
        this.sourceId = sourceId == null ? String.valueOf(id) : sourceId;

        this.id = id;
        this.title = title;
        this.artist = artist;
        this.relativePath = relativePath;
        this.uri = uri;
        this.duration = duration;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getSourceId() {
        return sourceId;
    }

    public String getStableKey() {
        return sourceType + ":" + sourceId;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public Uri getUri() {
        return uri;
    }

    public long getDuration() {
        return duration;
    }
}
