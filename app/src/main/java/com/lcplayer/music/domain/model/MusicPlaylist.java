
package com.lcplayer.music.domain.model;

public class MusicPlaylist {

    private final String id;
    private final String name;
    private final int songCount;

    public MusicPlaylist(String id, String name, int songCount) {
        this.id = id;
        this.name = name;
        this.songCount = songCount;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getSongCount() {
        return songCount;
    }
}
