/*
 * Copyright (C) 2026 AroonPro (https://github.com/AroonPro)
 *
 * This programme is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This programme is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this programme.  If not, see <https://www.gnu.org/licenses/>.
 */

package uk.org.openseizuredetector.openseizuredetector.datasource;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.util.Log;
import androidx.preference.PreferenceManager;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Timer;
import java.util.TimerTask;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;
import uk.org.openseizuredetector.openseizuredetector.utils.BackgroundTaskExecutor;

/**
 * SdDataSourceNetwork - Fetches OSD data from a remote instance.
 * Optimised to prevent memory churn during high-frequency polling.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class SdDataSourceNetwork extends SdDataSource {
    private static final String TAG = "SdDataSourceNet";

    // Constants for magic numbers
    private static final int DEFAULT_POLL_PERIOD_MS = 2000;
    private static final int HTTP_TIMEOUT_MS = 5000;
    private static final int BUFFER_SIZE = 2048;
    private static final String DEFAULT_SERVER_IP = "127.0.0.1";
    private static final String DATA_ENDPOINT = ":8080/data";

    private static final String PREF_SERVER_IP = "ServerIP";
    private static final String PREF_UPDATE_PERIOD = "DataUpdatePeriod";

    private Timer mDataUpdateTimer;
    private String mServerIP = DEFAULT_SERVER_IP;
    private int mDataUpdatePeriod = DEFAULT_POLL_PERIOD_MS;

    // Optimised buffers to prevent heap churn
    private final char[] mReadBuffer = new char[BUFFER_SIZE];
    private final StringBuilder mResponseBuilder = new StringBuilder(BUFFER_SIZE);
    private final SdData mWorkBuffer = new SdData();

    public SdDataSourceNetwork(Context context, Handler handler, SdDataReceiver sdDataReceiver) {
        super(context, handler, sdDataReceiver);
        mName = "Network";
    }

    @Override
    public void start() {
        if (mRunning) return;
        updatePrefs();
        setRunning(true);
        mDataStatusTimeMillis = System.currentTimeMillis();
        
        if (mDataUpdateTimer == null) {
            mDataUpdateTimer = new Timer();
            mDataUpdateTimer.schedule(new TimerTask() {
                @Override public void run() { pollRemoteServer(); }
            }, 0, mDataUpdatePeriod);
        }
    }

    @Override
    public void stop() {
        setRunning(false);
        if (mDataUpdateTimer != null) {
            mDataUpdateTimer.cancel();
            mDataUpdateTimer.purge();
            mDataUpdateTimer = null;
        }
    }

    /**
     * pollRemoteServer - Optimised polling routine.
     * Uses BackgroundTaskExecutor to prevent UI jank.
     */
    private void pollRemoteServer() {
        if (!isRunning()) return;

        BackgroundTaskExecutor.execute(() -> {
            try {
                String url = "http://" + mServerIP + DATA_ENDPOINT;
                String result = fetchUrl(url);
                
                if (result != null && !result.startsWith("Error")) {
                    synchronized (mWorkBuffer) {
                        mWorkBuffer.fromJSON(result);
                        mWorkBuffer.serverOK = true;
                    }
                    return mWorkBuffer;
                }
            } catch (Exception e) {
                Log.w(TAG, "Forensic network fault detected");
            }
            return null;
        }, new BackgroundTaskExecutor.Callback<SdData>() {
            @Override
            public void onSuccess(SdData result) {
                if (result != null && isRunning()) {
                    // Signal data reception to SdServer (Backend Core)
                    mSdDataReceiver.onSdDataReceived(result);
                } else if (isRunning()) {
                    mSdData.alarmState = AlarmState.NETFAULT;
                    mSdDataReceiver.onSdDataFault(mSdData);
                }
            }
            @Override public void onError(Exception e) {
                Log.e(TAG, "Polling error", e);
            }
        });
    }

    private String fetchUrl(String myUrl) throws Exception {
        mResponseBuilder.setLength(0);
        InputStream is = null;
        try {
            URL url = new URL(myUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setReadTimeout(HTTP_TIMEOUT_MS);
            conn.setConnectTimeout(HTTP_TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.connect();
            
            is = conn.getInputStream();
            Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
            int n;
            while ((n = reader.read(mReadBuffer)) != -1) {
                mResponseBuilder.append(mReadBuffer, 0, n);
            }
            return mResponseBuilder.toString();
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (Exception ignored) {}
            }
        }
    }

    @Override public void startWatchApp() {}
    @Override public void getStatus() { mSdData.watchConnected = true; }
    
    @Override
    public void updatePrefs() {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(mContext);
        mServerIP = sp.getString(PREF_SERVER_IP, DEFAULT_SERVER_IP);
        try {
            mDataUpdatePeriod = Integer.parseInt(sp.getString(PREF_UPDATE_PERIOD, String.valueOf(DEFAULT_POLL_PERIOD_MS)));
        } catch (NumberFormatException e) {
            mDataUpdatePeriod = DEFAULT_POLL_PERIOD_MS;
        }
    }

    @Override protected void faultCheck() {}
}
