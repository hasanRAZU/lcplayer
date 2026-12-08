
package com.lcplayer.music.domain.model;

public class MusicFolder {

    private final String name;
    private final String relativePath;
    private final int songCount;

    public MusicFolder(String name, String relativePath, int songCount) {
        this.name = name;
        this.relativePath = relativePath;
        this.songCount = songCount;
    }

    public String getName() {
        return name;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public int getSongCount() {
        return songCount;
    }
}
