
package com.lcplayer.music.data.model;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class AudioFormatPolicy {

    private AudioFormatPolicy() {
        // Prevent object creation
    }

    // EDIT THIS LIST ANYTIME TO CHANGE SUPPORTED AUDIO FORMATS.
    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList(
                    "mp3",
                    "m4a"
            ));

    public static boolean isAllowed(String fileName) {

        if (fileName == null || fileName.trim().isEmpty()) {
            return false;
        }

        int dotIndex = fileName.lastIndexOf('.');

        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return false;
        }

        String extension = fileName.substring(dotIndex + 1)
                .toLowerCase(Locale.ROOT);

        return ALLOWED_EXTENSIONS.contains(extension);
    }
}
