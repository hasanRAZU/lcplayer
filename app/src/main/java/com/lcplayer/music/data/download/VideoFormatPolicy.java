
package com.lcplayer.music.data.download;

import java.util.Locale;

public final class VideoFormatPolicy {

    private VideoFormatPolicy() {
    }

    public static boolean isSupportedMimeType(String mimeType) {

        if (mimeType == null) {
            return false;
        }

        String normalized = normalize(mimeType);

        return normalized.equals("video/mp4")
                || normalized.equals("video/webm")
                || normalized.equals("video/3gpp")
                || normalized.equals("video/x-matroska")
                || normalized.equals("video/quicktime");
    }

    public static String getExtension(String mimeType) {

        if (mimeType == null) {
            throw new IllegalArgumentException("MIME type is required.");
        }

        String normalized = normalize(mimeType);

        switch (normalized) {

            case "video/mp4":
                return ".mp4";

            case "video/webm":
                return ".webm";

            case "video/3gpp":
                return ".3gp";

            case "video/x-matroska":
                return ".mkv";

            case "video/quicktime":
                return ".mov";

            default:
                throw new IllegalArgumentException(
                        "Unsupported video MIME type: " + mimeType
                );
        }
    }

    private static String normalize(String mimeType) {
        return mimeType.toLowerCase(Locale.ROOT)
                .split(";")[0]
                .trim();
    }
}
