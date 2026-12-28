
package com.lcplayer.music.data.remote.drive;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.HttpDataSource;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public final class DrivePlaybackDiagnostics {

    private static final String PREFS = "drive_playback_diagnostics";
    private static final String KEY_REPORT = "last_error";

    private DrivePlaybackDiagnostics() {
    }

    public static void capture(
            @NonNull Context context,
            @NonNull PlaybackException error
    ) {
        StringBuilder report = new StringBuilder();

        report.append("LCPlayer - Drive Playback Diagnostic\n\n");

        report.append("Time: ")
                .append(new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss",
                        Locale.getDefault()
                ).format(new Date()))
                .append("\n");

        report.append("Device: ")
                .append(Build.MANUFACTURER)
                .append(" ")
                .append(Build.MODEL)
                .append("\n");

        report.append("Android: ")
                .append(Build.VERSION.RELEASE)
                .append(" (API ")
                .append(Build.VERSION.SDK_INT)
                .append(")\n");

        report.append("Media3 error code: ")
                .append(error.errorCode)
                .append("\n");

        report.append("Error: ")
                .append(safeMessage(error.getMessage()))
                .append("\n");

        Throwable current = error;
        int depth = 0;

        while (current != null && depth < 15) {

            report.append("\nCause ")
                    .append(depth + 1)
                    .append(": ")
                    .append(current.getClass().getName())
                    .append("\n");

            if (current instanceof
                    HttpDataSource.InvalidResponseCodeException) {

                HttpDataSource.InvalidResponseCodeException httpError =
                        (HttpDataSource.InvalidResponseCodeException) current;

                report.append("HTTP status: ")
                        .append(httpError.responseCode)
                        .append("\n");

                report.append("HTTP message: ")
                        .append(safeMessage(httpError.responseMessage))
                        .append("\n");



                byte[] body = httpError.responseBody;

                if (body != null && body.length > 0) {

                    String responseBody = new String(
                            body,
                            StandardCharsets.UTF_8
                    );

                    report.append("Response body:\n")
                            .append(safeMessage(responseBody))
                            .append("\n");
                }
            }

            current = current.getCause();
            depth++;
        }

        SharedPreferences preferences =
                context.getApplicationContext()
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        preferences.edit()
                .putString(KEY_REPORT, report.toString())
                .apply();
    }

    private static String safeMessage(String value) {

        if (value == null) {
            return "Not available";
        }

        String safe = value
                .replaceAll(
                        "(?i)(access_token|refresh_token|api_key|key|authorization)"
                                + "\\s*[=:]\\s*[^\\s,}\"&]+",
                        "$1=[REDACTED]"
                );

        if (safe.length() > 6000) {
            safe = safe.substring(0, 6000) + "\n[Truncated]";
        }

        return safe;
    }

    public static String getLastReport(Context context) {

        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_REPORT, null);
    }
}
