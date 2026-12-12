
package com.lcplayer.music.data.remote.drive;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DriveFolderLinkParser {

    private static final Pattern FOLDER_PATTERN =
            Pattern.compile(
                    "/folders/([a-zA-Z0-9_-]+)"
            );

    private DriveFolderLinkParser() {
    }

    public static String extractFolderId(String link) {

        if (link == null || link.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Google Drive folder link is empty"
            );
        }

        Matcher matcher = FOLDER_PATTERN.matcher(link.trim());

        if (!matcher.find()) {
            throw new IllegalArgumentException(
                    "Invalid Google Drive folder link"
            );
        }

        return matcher.group(1);
    }
}
