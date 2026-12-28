
package com.lcplayer.music.data.local;

import android.content.Context;
import android.content.SharedPreferences;

public final class PlaybackStateStore {

    private static final String PREFS_NAME =
            "playback_state";

    private static final String KEY_HAS_STATE =
            "has_state";

    private static final String KEY_QUEUE =
            "queue";

    private static final String KEY_CURRENT_INDEX =
            "current_index";

    private static final String KEY_POSITION =
            "position";

    private static final String KEY_SHUFFLE =
            "shuffle";

    private static final String KEY_REPEAT =
            "repeat";

    private final SharedPreferences preferences;

    public PlaybackStateStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );
    }

    public void saveState(
            String queueJson,
            int currentIndex,
            long position,
            boolean shuffleEnabled,
            int repeatMode
    ) {
        preferences.edit()
                .putBoolean(KEY_HAS_STATE, true)
                .putString(KEY_QUEUE, queueJson)
                .putInt(KEY_CURRENT_INDEX, currentIndex)
                .putLong(KEY_POSITION, Math.max(0L, position))
                .putBoolean(KEY_SHUFFLE, shuffleEnabled)
                .putInt(KEY_REPEAT, repeatMode)
                .apply();
    }

    public boolean hasSavedState() {
        return preferences.getBoolean(
                KEY_HAS_STATE,
                false
        );
    }

    public String getQueueJson() {
        return preferences.getString(KEY_QUEUE, null);
    }

    public int getCurrentIndex() {
        return preferences.getInt(KEY_CURRENT_INDEX, 0);
    }

    public long getPosition() {
        return preferences.getLong(KEY_POSITION, 0L);
    }

    public boolean isShuffleEnabled() {
        return preferences.getBoolean(KEY_SHUFFLE, false);
    }

    public int getRepeatMode() {
        return preferences.getInt(KEY_REPEAT, 0);
    }

    public void clear() {
        preferences.edit()
                .clear()
                .apply();
    }
}
