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

package uk.org.openseizuredetector.openseizuredetector;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.preference.PreferenceManager;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.MutableLiveData;

import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;
import uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSource;
import uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourcePhone;
import uk.org.openseizuredetector.openseizuredetector.webserver.SdWebServer;

/**
 * AndroidSdService - en_GB
 * Phone implementation inheriting robust SdServer logic with forensic optimisations.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class AndroidSdService extends SdServer {
    private static final String TAG = "AndroidSdService";
    private static final int DEFAULT_WEB_SERVER_PORT = 8080;

    // UI signalling channel (same pattern as AWSdService) to remove polling.
    public static final UiLiveData uiSignal = new UiLiveData();
    public static final MutableLiveData<SdData> dataLiveData = new MutableLiveData<>(new SdData());

    @Override
    protected void onCreateInternal() {
        Log.i(TAG, "AndroidSdService initialised.");
        mSdDataSource = createDataSource();
        if (mSdDataSource != null) {
            mSdDataSource.start();
        }
        
        // Start the web server for remote monitoring
        webServer = new SdWebServer(getApplicationContext(), mSdData, this);
        try {
            webServer.start();
            Log.i(TAG, "Web server started on port " + DEFAULT_WEB_SERVER_PORT);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start web server: " + e.getMessage());
        }
    }

    @Override
    protected void onForensicUpdate(SdData data) {
        // Push updates to UI observers (no polling needed).
        dataLiveData.postValue(data);
        uiSignal.signalChangedData();
    }

    @Override
    protected SdDataSource createDataSource() {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        String dataSourceName = sp.getString("DataSource", "Phone");
        return SdDataSource.createFromName(getApplicationContext(), mHandler, this, dataSourceName);
    }

    @Override
    public int getOsdForegroundServiceType() {
        int type = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
            }
        }
        return type;
    }

    @Override public void alarmBeep() {}
    @Override public void warningBeep() {}
    @Override public void sendSMSAlarm() {}
    @Override public void sendFalseAlarmSMS() {}

    @Override
    public void raiseManualAlarm() {
        mSdData.alarmState = AlarmState.ALARM;
        mSdData.alarmPhrase = "MANUAL ALARM";
        onSdDataReceived(mSdData);
    }

    @Override
    public boolean isSshActive() {
        // SSH functionality not currently implemented for phone service
        return false;
    }

    @Override
    public void forceRestartSshTunnel() {
        // SSH functionality not currently implemented for phone service
    }

    // Resource mapping for Phone (strings.xml in app module)
    @Override protected int getNotificationTitleResId() { return android.R.string.dialog_alert_title; }
    @Override protected int getNotificationChannelNameResId() { return android.R.string.ok; }
    @Override protected int getSmsAlertPrefixResId() { return android.R.string.unknownName; }
    @Override protected int getMidnightLogTagResId() { return android.R.string.untitled; }
    @Override protected int getConnectedResId() { return android.R.string.ok; }
    @Override protected int getDisconnectedResId() { return android.R.string.cancel; }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return new SdBinder();
    }
}
