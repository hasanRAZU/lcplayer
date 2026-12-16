
package com.lcplayer.music.data.download;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import android.app.PendingIntent;


public class VideoDownloadService extends Service {

    public static final String CHANNEL_ID =
            "video_download_channel";

    public static final int NOTIFICATION_ID = 2001;

    public static final String ACTION_START =
            "com.lcplayer.music.action.START_VIDEO_DOWNLOAD";

    public static final String ACTION_CANCEL =
            "com.lcplayer.music.action.CANCEL_VIDEO_DOWNLOAD";

    public static final String EXTRA_URL = "extra_video_url";

    public static final String EXTRA_DOWNLOAD_ID =
            "extra_download_id";

    public static final String ACTION_STATUS =
            "com.lcplayer.music.action.VIDEO_DOWNLOAD_STATUS";

    public static final String EXTRA_STATUS =
            "extra_status";

    public static final String EXTRA_PROGRESS =
            "extra_progress";

    public static final String EXTRA_MESSAGE =
            "extra_message";

    public static final String EXTRA_VIDEO_URI =
            "extra_video_uri";

    public static final String STATUS_PROGRESS = "progress";
    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_ERROR = "error";
    public static final String STATUS_CANCELLED = "cancelled";
    public static final String ACTION_GET_STATUS =
            "com.lcplayer.music.action.GET_VIDEO_DOWNLOAD_STATUS";
    public static final String STATUS_IDLE = "idle";


    private static final int STATE_IDLE = 0;
    private static final int STATE_DOWNLOADING = 1;
    private static final int STATE_COMPLETED = 2;

    private int downloadState = STATE_IDLE;
    private int currentProgress = -1;

    private String currentDownloadId;

    private VideoDownloadProvider downloadProvider;

    private VideoDownloadProvider.DownloadHandle downloadHandle;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        String action = intent.getAction();

        if (ACTION_GET_STATUS.equals(action)) {

            boolean isDownloading =
                    downloadState == STATE_DOWNLOADING;

            sendStatus(
                    isDownloading ? STATUS_PROGRESS : STATUS_IDLE,
                    isDownloading ? currentProgress : -1,
                    isDownloading
                            ? "Downloading video..."
                            : "No active video download.",
                    null
            );

            if (!isDownloading) {
                stopSelf(startId);
            }

            return START_NOT_STICKY;
        }

        if (ACTION_CANCEL.equals(action)) {
            cancelCurrentDownload();
            return START_NOT_STICKY;
        }

        if (!ACTION_START.equals(action)) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        if (downloadState == STATE_DOWNLOADING) {

            sendStatus(
                    STATUS_PROGRESS,
                    currentProgress,
                    "A video download is already running.",
                    null
            );

            return START_NOT_STICKY;
        }


        String url = intent.getStringExtra(EXTRA_URL);

        currentDownloadId =
                intent.getStringExtra(EXTRA_DOWNLOAD_ID);

        if (url == null || url.trim().isEmpty()) {
            sendStatus(
                    STATUS_ERROR,
                    -1,
                    "Video URL is required.",
                    null
            );

            stopSelf(startId);
            return START_NOT_STICKY;
        }

// Validate the URL.
        VideoDownloadRequest request;

        try {
            request = new VideoDownloadRequest(url);

        } catch (Exception e) {

            sendStatus(
                    STATUS_ERROR,
                    -1,
                    e.getMessage() == null
                            ? "Invalid video URL."
                            : e.getMessage(),
                    null
            );

            stopSelf(startId);
            return START_NOT_STICKY;
        }

// Detect the video platform.
        VideoPlatformResolver.Platform platform;

        try {
            platform = VideoPlatformResolver.resolve(url);

        } catch (Exception e) {

            sendStatus(
                    STATUS_ERROR,
                    -1,
                    "Invalid video URL.",
                    null
            );

            stopSelf(startId);
            return START_NOT_STICKY;
        }

// Reject unsupported platform downloads.
        if (platform == VideoPlatformResolver.Platform.YOUTUBE) {

            sendStatus(
                    STATUS_ERROR,
                    -1,
                    "YouTube video detected. This video cannot be "
                            + "downloaded through an authorized method. "
                            + "Please use an available official download option.",
                    null
            );

            stopSelf(startId);
            return START_NOT_STICKY;
        }

        if (platform == VideoPlatformResolver.Platform.FACEBOOK) {

            sendStatus(
                    STATUS_ERROR,
                    -1,
                    "Facebook video detected. This video cannot be "
                            + "downloaded through an authorized method. "
                            + "Please use an available official download option.",
                    null
            );

            stopSelf(startId);
            return START_NOT_STICKY;
        }

// Direct video URL: continue normal download.
        currentProgress = -1;
        downloadState = STATE_DOWNLOADING;



        startForegroundNotification(
                "Preparing video download...",
                -1
        );

        try {

            downloadProvider =
                    VideoDownloadProviderFactory.create(this);

            downloadHandle = downloadProvider.download(
                    request,
                    new VideoDownloadProvider.DownloadCallback() {

                        @Override
                        public void onProgress(int percentage) {

                            if (downloadState != STATE_DOWNLOADING) {
                                return;
                            }

                            currentProgress = percentage;


                            updateNotification(
                                    percentage < 0
                                            ? "Downloading video..."
                                            : "Downloading video: " + percentage + "%",
                                    percentage
                            );

                            sendStatus(
                                    STATUS_PROGRESS,
                                    percentage,
                                    "Downloading video...",
                                    null
                            );
                        }

                        @Override
                        public void onSuccess(android.net.Uri videoUri) {

                            if (downloadState != STATE_DOWNLOADING) {
                                return;
                            }

                            downloadState = STATE_COMPLETED;
                            currentProgress = 100;
                            downloadHandle = null;

                            sendStatus(
                                    STATUS_SUCCESS,
                                    100,
                                    "Video downloaded successfully.",
                                    videoUri
                            );

                            updateNotification(
                                    "Video downloaded successfully",
                                    100
                            );

                            stopForeground(STOP_FOREGROUND_DETACH);
                            stopSelf();
                        }

                        @Override
                        public void onError(String message) {

                            if (downloadState != STATE_DOWNLOADING) {
                                return;
                            }

                            downloadState = STATE_IDLE;
                            downloadHandle = null;

                            String error = message == null
                                    ? "Video download failed."
                                    : message;

                            sendStatus(
                                    STATUS_ERROR,
                                    -1,
                                    error,
                                    null
                            );

                            updateNotification(error, -2);

                            stopForeground(STOP_FOREGROUND_DETACH);
                            stopSelf();
                        }
                    }
            );

        } catch (Exception e) {

            downloadState = STATE_IDLE;
            currentProgress = -1;
            downloadHandle = null;

            String error = e.getMessage() != null
                    ? e.getMessage()
                    : "Video download failed.";

            sendStatus(
                    STATUS_ERROR,
                    -1,
                    error,
                    null
            );

            updateNotification(error, -2);

            stopForeground(STOP_FOREGROUND_DETACH);
            stopSelf();
        }

        return START_NOT_STICKY;
    }

    private void cancelCurrentDownload() {

        if (downloadState != STATE_DOWNLOADING) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return;
        }

        downloadState = STATE_IDLE;

        sendStatus(
                STATUS_CANCELLED,
                -1,
                "Video download cancelled.",
                null
        );

        if (downloadHandle != null) {
            downloadHandle.cancel();
            downloadHandle = null;
        }

        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void startForegroundNotification(
            String message,
            int progress
    ) {

        Notification notification =
                createNotification(message, progress);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            );

        } else {

            startForeground(
                    NOTIFICATION_ID,
                    notification
            );
        }
    }

    private void createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "Video downloads",
                            NotificationManager.IMPORTANCE_LOW
                    );

            channel.setDescription(
                    "Shows video download progress."
            );

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification createNotification(
            String message,
            int progress
    ) {

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(
                                android.R.drawable.stat_sys_download
                        )
                        .setContentTitle("LCPlayer video download")
                        .setContentText(message)
                        .setOnlyAlertOnce(true)
                        .setPriority(NotificationCompat.PRIORITY_LOW)
                        .setOngoing(
                                progress != 100 && progress != -2
                        );

        // Show Cancel only while a download is active.
        if (progress != 100 && progress != -2) {

            Intent cancelIntent = new Intent(
                    this,
                    VideoDownloadService.class
            );

            cancelIntent.setAction(ACTION_CANCEL);

            PendingIntent cancelPendingIntent =
                    PendingIntent.getService(
                            this,
                            2002,
                            cancelIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE
                    );

            builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Cancel",
                    cancelPendingIntent
            );
        }

        if (progress >= 0) {

            builder.setProgress(100, progress, false);

        } else if (progress == -1) {

            builder.setProgress(0, 0, true);
        }

        return builder.build();
    }

    private void updateNotification(
            String message,
            int progress
    ) {

        NotificationManager manager =
                getSystemService(NotificationManager.class);

        if (manager != null) {

            manager.notify(
                    NOTIFICATION_ID,
                    createNotification(message, progress)
            );
        }
    }

    @Override
    public void onDestroy() {

        if (downloadState == STATE_DOWNLOADING
                && downloadHandle != null) {

            downloadHandle.cancel();
            downloadHandle = null;
        }

        super.onDestroy();
    }

    private void sendStatus(
            String status,
            int progress,
            String message,
            android.net.Uri videoUri
    ) {
        Intent intent = new Intent(ACTION_STATUS);

        intent.setPackage(getPackageName());

        intent.putExtra(EXTRA_STATUS, status);
        intent.putExtra(EXTRA_PROGRESS, progress);
        intent.putExtra(EXTRA_MESSAGE, message);

        if (videoUri != null) {
            intent.putExtra(
                    EXTRA_VIDEO_URI,
                    videoUri.toString()
            );
        }

        sendBroadcast(intent);
    }

}
