
package com.lcplayer.music.data.download;

import java.util.Locale;

public final class AudioFormatPolicy {

    private AudioFormatPolicy() {
    }

    public static boolean isSupportedMimeType(String mimeType) {

        if (mimeType == null) {
            return false;
        }

        String normalized = normalize(mimeType);

        return normalized.equals("audio/mpeg")
                || normalized.equals("audio/mp3")
                || normalized.equals("audio/mp4")
                || normalized.equals("audio/aac")
                || normalized.equals("audio/flac")
                || normalized.equals("audio/ogg")
                || normalized.equals("audio/opus")
                || normalized.equals("audio/wav")
                || normalized.equals("audio/x-wav")
                || normalized.equals("audio/webm")
                || normalized.equals("audio/x-m4a");
    }

    public static String getExtension(String mimeType) {

        if (mimeType == null) {
            throw new IllegalArgumentException("MIME type is required.");
        }

        String normalized = normalize(mimeType);

        switch (normalized) {

            case "audio/mpeg":
            case "audio/mp3":
                return ".mp3";

            case "audio/mp4":
            case "audio/x-m4a":
                return ".m4a";

            case "audio/aac":
                return ".aac";

            case "audio/flac":
                return ".flac";

            case "audio/ogg":
                return ".ogg";

            case "audio/opus":
                return ".opus";

            case "audio/wav":
            case "audio/x-wav":
                return ".wav";

            case "audio/webm":
                return ".webm";

            default:
                throw new IllegalArgumentException(
                        "Unsupported audio MIME type: " + mimeType
                );
        }
    }

    private static String normalize(String mimeType) {
        return mimeType.toLowerCase(Locale.ROOT)
                .split(";")[0]
                .trim();
    }
}
