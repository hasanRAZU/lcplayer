
package com.lcplayer.music.data.remote.drive;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;

import java.util.HashMap;
import java.util.Map;

@UnstableApi
public final class DriveHttpDataSourceFactory
        implements DataSource.Factory {

    private final DataSource.Factory factory;

    public DriveHttpDataSourceFactory(Context context) {

        Map<String, String> headers = new HashMap<>();

        headers.put(
                "X-Android-Package",
                "com.lcplayer.music"
        );

        headers.put(
                "X-Android-Cert",
                "6508B4C6C0AE2AF950E2C9E1BC63925621398229"
        );

        DefaultHttpDataSource.Factory httpFactory =
                new DefaultHttpDataSource.Factory()
                        .setDefaultRequestProperties(headers)
                        .setConnectTimeoutMs(30000)
                        .setReadTimeoutMs(30000)
                        .setAllowCrossProtocolRedirects(true);

        factory = new DefaultDataSource.Factory(
                context.getApplicationContext(),
                httpFactory
        );
    }

    @NonNull
    @Override
    public DataSource createDataSource() {
        return factory.createDataSource();
    }
}
