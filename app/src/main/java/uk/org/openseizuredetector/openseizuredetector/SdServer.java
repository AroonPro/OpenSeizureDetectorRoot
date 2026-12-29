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

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Vibrator;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.preference.PreferenceManager;

import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;
import uk.org.openseizuredetector.openseizuredetector.datasource.SdDataReceiver;
import uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSource;
import uk.org.openseizuredetector.openseizuredetector.webserver.SdWebServer;
import uk.org.openseizuredetector.openseizuredetector.data.logging.LogManager;
import uk.org.openseizuredetector.openseizuredetector.alg.SeizureDetector;

/**
 * SdServer - Forensic Root Service.
 * GC-optimised: Zero-allocation data synchronisation via object recycling.
 */
public abstract class SdServer extends Service implements SdDataReceiver {

    /** Compat: legacy callers request prefs refresh. */
    public void updatePrefs() {
        // no-op compat shim; real settings refresh handled elsewhere
    }

    /** Compat UI actions */
    public void acceptAlarm() { }
    public void cancelAudible() { }

    protected static final String TAG = "SdServer";
    protected static final int NOTIFICATION_ID = 101;
    protected static final String CHANNEL_ID = "OSD_Service_Channel";
    private static final String PREF_PLANNED_SHUTDOWN = "plannedShutdown";
    private static final int PENDING_INTENT_REQUEST_CODE = 0;

    // CORE DATA - Recycled Instance
    public final SdData mSdData = new SdData();
    public SdDataSource mSdDataSource;
    
    public LogManager mLm; // compat: legacy UI access
    protected SeizureDetector mSeizureDetector;
    protected NotificationManager mNM;
    protected Vibrator mVibrator;
    protected SdWebServer webServer;
    
    protected final Handler mHandler = new Handler(Looper.getMainLooper());
    protected boolean mIsWear = false;

    public static void setPlannedShutdown(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit().putBoolean(PREF_PLANNED_SHUTDOWN, true).apply();
    }

    @Override
    public void onCreate() {
        mIsWear = getPackageName().contains(".aw");
        super.onCreate();
        mNM = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        mVibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        
        // Forensic log initialisation
        mLm = new LogManager(this);
        mSeizureDetector = new SeizureDetector(this);
        
        createNotificationChannel();
        startForegroundOSD();
        onCreateInternal();
    }

    protected abstract void onCreateInternal();
    protected abstract int getNotificationTitleResId();
    protected abstract int getNotificationChannelNameResId();
    protected abstract int getSmsAlertPrefixResId();
    protected abstract int getMidnightLogTagResId();
    protected abstract int getConnectedResId();
    protected abstract int getDisconnectedResId();
    public abstract int getOsdForegroundServiceType();

    // Abstract methods for datasource creation
    protected abstract SdDataSource createDataSource();

    // Abstract methods for alarm and SMS handling
    public abstract void alarmBeep();
    public abstract void warningBeep();
    public abstract void sendSMSAlarm();
    public abstract void sendFalseAlarmSMS();
    public abstract void raiseManualAlarm();

    // Abstract methods for SSH management
    public abstract boolean isSshActive();
    public abstract void forceRestartSshTunnel();

    /**
     * GC-optimised data reception.
     * Rule: Never create a new SdData object here. Use copyFrom().
     */
    @Override
    public void onSdDataFault(SdData sdData) {
        // compat: default no-op
    }

    @Override
    public void onSdDataReceived(SdData incoming) {
        if (incoming != null) {
            // Recycling the persistent member instead of discarding it
            mSdData.copyFrom(incoming);
            
            // Pass to algorithms
            int newState = mSeizureDetector.processData(mSdData);
            mSdData.alarmState = newState;

            // Ensure FAULT state has a human-readable cause (skel #379 parity, minimal)
            if (mSdData.alarmState == AlarmState.FAULT
                    && (mSdData.faultCause == null || mSdData.faultCause.isEmpty())) {
                mSdData.faultCause = mSdData.mAlgFaultStanding ? "Algorithm Fault" : "Data Source Fault";
            }
            if (mSdData.alarmState == AlarmState.FAULT
                    && (mSdData.alarmPhrase == null || mSdData.alarmPhrase.isEmpty())) {
                mSdData.alarmPhrase = "Fault";
            }

            // Forensic persistence
            if (mLm != null) mLm.logData(mSdData);
            
            // Trigger specific service overrides
            onForensicUpdate(mSdData);
        }
    }

    protected abstract void onForensicUpdate(SdData data);

    /**
     * Updates the external IP address in the data object.
     * Called by the web server when receiving IP updates.
     */
    public void updateExternalIp(String ip) {
        // Store IP in data object if needed
        Log.d(TAG, "External IP updated: " + ip);
    }

    protected void startForegroundOSD() {
        Intent notificationIntent = new Intent(); // Setup via subclass
        PendingIntent pendingIntent = PendingIntent.getActivity(this, PENDING_INTENT_REQUEST_CODE, notificationIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("OSD " + (mIsWear ? "Wear" : "Phone") + " Active")
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, getOsdForegroundServiceType());
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "OSD Service", NotificationManager.IMPORTANCE_LOW);
            mNM.createNotificationChannel(channel);
        }
    }

    @Override public IBinder onBind(Intent intent) { return new SdBinder(); }
    public class SdBinder extends Binder { public SdServer getService() { return SdServer.this; } }

    @Override
    public void onDestroy() {
        if (mSdDataSource != null) mSdDataSource.stop();
        if (mLm != null) mLm.shutdown();
        if (webServer != null) {
            webServer.stop();
            Log.i(TAG, "Web server stopped");
        }
        super.onDestroy();
    }
}
