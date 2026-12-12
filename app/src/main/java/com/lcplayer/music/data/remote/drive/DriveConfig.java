
package com.lcplayer.music.data.remote.drive;

public final class DriveConfig {

    private DriveConfig() {
    }

    public static String getApiKey() {
        return com.lcplayer.music.BuildConfig.DRIVE_API_KEY;
    }

    public static boolean isConfigured() {
        return getApiKey() != null
                && !getApiKey().trim().isEmpty();
    }
}
