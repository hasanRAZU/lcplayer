
package com.lcplayer.music.data.remote.drive;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DriveExecutor {

    private static final ExecutorService EXECUTOR =
            Executors.newSingleThreadExecutor();

    private DriveExecutor() {
    }

    public static ExecutorService get() {
        return EXECUTOR;
    }
}
