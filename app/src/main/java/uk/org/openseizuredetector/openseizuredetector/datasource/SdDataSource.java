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
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import androidx.preference.PreferenceManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Timer;
import java.util.TimerTask;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.utils.OsdUtil;

/**
 * Abstract class for a seizure detector data source.
 * Optimised for GC: Pre-allocates buffers and recyclers to avoid 'new' in hot paths.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public abstract class SdDataSource {

    // Compat: BLE datasource fields (from upstream skel/base)
    protected String mBleDeviceAddr = "";
    protected String mBleDeviceName = "";

    // Compat: legacy UI access to HR alg (nullable)
    public uk.org.openseizuredetector.openseizuredetector.alg.SdAlgHr mSdAlgHr = null;
    private static final String TAG = "SdDataSource";
    
    // Constants for magic numbers
    private static final int DEFAULT_N_SAMPLES = 125;
    private static final int MS_PER_SEC = 1000;
    private static final float SEC_PER_MS = 1000f;
    private static final double PERCENT_CONVERSION = 100.0;
    private static final double ACCEL_SCALE_FACTOR = 1000.0;
    private static final int ACCEL_3D_CHANNELS = 3;
    
    private static final int EXPECTED_DATA_PERIOD_SEC = 5;
    private static final int DATA_PERIOD_TOLERANCE_SEC = 1;
    private static final int MIN_ACCEPTABLE_PERIOD_SEC = EXPECTED_DATA_PERIOD_SEC - DATA_PERIOD_TOLERANCE_SEC;
    private static final int MAX_ACCEPTABLE_PERIOD_SEC = EXPECTED_DATA_PERIOD_SEC + DATA_PERIOD_TOLERANCE_SEC;

    private static final String RESP_ERROR = "ERROR";
    private static final String RESP_OK = "OK";
    private static final String RESP_SEND_SETTINGS = "sendSettings";
    private static final String KEY_DATA_TYPE = "dataType";
    private static final String DATA_TYPE_RAW = "raw";
    private static final String DATA_TYPE_SETTINGS = "settings";
    private static final String KEY_HR = "HR";
    private static final String KEY_O2SAT = "O2sat";
    private static final String KEY_MUTE = "Mute";
    private static final String KEY_DATA_3D = "data3D";
    private static final String KEY_DATA = "data";
    private static final String KEY_ANALYSIS_PERIOD = "analysisPeriod";
    private static final String KEY_SAMPLE_FREQ = "sampleFreq";
    private static final String KEY_BATTERY = "battery";
    private static final int DEFAULT_SAMPLE_FREQ = 25;
    private static final int DEFAULT_BATTERY_PC = 0;
    private static final double DEFAULT_HR = -1.0;
    private static final double DEFAULT_O2SAT = -1.0;
    private static final int DEFAULT_MUTE = 0;

    protected final Handler mHandler;
    private Timer mStatusTimer;
    private Timer mSettingsTimer;
    private Timer mFaultCheckTimer;
    protected long mDataStatusTimeMillis;
    protected boolean mWatchAppRunningCheck = false;
    
    // Preference defaults and keys
    private static final String PREF_RESTART_TIMEOUT = "AppRestartTimeout";
    private static final String PREF_FAULT_PERIOD = "FaultTimerPeriod";
    private static final String PREF_UPDATE_PERIOD = "PebbleUpdatePeriod";
    private static final String DEFAULT_RESTART_TIMEOUT = "10";
    private static final String DEFAULT_FAULT_PERIOD = "30";
    private static final String DEFAULT_UPDATE_PERIOD = "5";
    
    private int mAppRestartTimeout = Integer.parseInt(DEFAULT_RESTART_TIMEOUT);
    private int mFaultTimerPeriod = Integer.parseInt(DEFAULT_FAULT_PERIOD);
    private int mSettingsPeriod = 60; // seconds
    
    public SdData mSdData;
    public String mName = "undefined";
    protected OsdUtil mUtil;
    protected Context mContext;
    protected SdDataReceiver mSdDataReceiver;

    private short mDataUpdatePeriod = Short.parseShort(DEFAULT_UPDATE_PERIOD);
    
    public boolean mIsWear = false;

    // Optimised: Pre-allocated buffers to prevent heap churn
    private final double[] mMagBuf = new double[DEFAULT_N_SAMPLES];
    private final IntentFilter mBatteryFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);

    private boolean mDataFrequencyCheckEnabled = true;
    private long mTimingFaultStartMillis = 0;
    private boolean mTimingFaultActive = false;

    protected volatile boolean mRunning = false;

    public boolean isRunning() { return mRunning; }
    protected void setRunning(boolean running) { mRunning = running; }

    public SdDataSource(Context context, Handler handler, SdDataReceiver sdDataReceiver) {
        this.mContext = context.getApplicationContext();
        this.mHandler = handler != null ? handler : new Handler(Looper.getMainLooper());
        this.mUtil = new OsdUtil(mContext, mHandler);
        this.mSdDataReceiver = sdDataReceiver;
        
        // Recycling rule: Reuse the receiver's data object if possible
        if (sdDataReceiver instanceof uk.org.openseizuredetector.openseizuredetector.SdServer) {
            this.mSdData = ((uk.org.openseizuredetector.openseizuredetector.SdServer) sdDataReceiver).mSdData;
        } else {
            this.mSdData = new SdData();
        }
        this.mIsWear = mContext.getPackageName().contains(".aw");
    }

    public void start() {
        Log.i(TAG, "Starting data source: " + mName);
        updatePrefs();
        setRunning(true);
        mTimingFaultStartMillis = 0;
        mTimingFaultActive = false;

        mDataStatusTimeMillis = System.currentTimeMillis();
        if (mStatusTimer == null) {
            mStatusTimer = new Timer();
            mStatusTimer.schedule(new TimerTask() {
                @Override public void run() { getStatus(); }
            }, 0, mDataUpdatePeriod * MS_PER_SEC);
        }

        if (mFaultCheckTimer == null) {
            mFaultCheckTimer = new Timer();
            mFaultCheckTimer.schedule(new TimerTask() {
                @Override public void run() { faultCheck(); }
            }, 0, MS_PER_SEC);
        }

        if (mSettingsTimer == null) {
            mSettingsTimer = new Timer();
            mSettingsTimer.schedule(new TimerTask() {
                @Override public void run() { mSdData.haveSettings = false; }
            }, 0, (long) mSettingsPeriod * MS_PER_SEC);
        }
    }

    public void stop() {
        Log.i(TAG, "Stopping data source: " + mName);
        try {
            if (mStatusTimer != null) { mStatusTimer.cancel(); mStatusTimer = null; }
            if (mSettingsTimer != null) { mSettingsTimer.cancel(); mSettingsTimer = null; }
            if (mFaultCheckTimer != null) { mFaultCheckTimer.cancel(); mFaultCheckTimer = null; }
            setRunning(false);
        } catch (Exception e) { Log.e(TAG, "Error stopping data source", e); }
    }

    /** Compat: default no-op; subclasses may override. */
    public void startWatchApp() { }

    public String updateFromJSON(String jsonStr) {
        if (jsonStr == null || jsonStr.isEmpty()) return RESP_ERROR;
        try {
            // TODO(GC hot-path): JSONObject allocates per call; replace with reusable parser/buffer on data path.
            JSONObject dataObject = new JSONObject(jsonStr);
            String dataTypeStr = dataObject.getString(KEY_DATA_TYPE);
            if (DATA_TYPE_RAW.equals(dataTypeStr)) {
                mSdData.mHR = dataObject.optDouble(KEY_HR, DEFAULT_HR);
                mSdData.mO2Sat = dataObject.optDouble(KEY_O2SAT, DEFAULT_O2SAT);
                mSdData.mMute = dataObject.optInt(KEY_MUTE, DEFAULT_MUTE);
                
                JSONArray accelVals3D = dataObject.optJSONArray(KEY_DATA_3D);
                if (accelVals3D != null) {
                    for (int i = 0; i < accelVals3D.length() && i < mSdData.rawData3D.length; i++) {
                        mSdData.rawData3D[i] = accelVals3D.getDouble(i);
                    }
                }
                
                JSONArray accelVals = dataObject.optJSONArray(KEY_DATA);
                if (accelVals != null) {
                    for (int i = 0; i < accelVals.length() && i < mSdData.rawData.length; i++) {
                        mSdData.rawData[i] = accelVals.getDouble(i);
                    }
                    mSdData.mNsamp = accelVals.length();
                }

                mWatchAppRunningCheck = true;
                doAnalysis();
                return mSdData.haveSettings ? RESP_OK : RESP_SEND_SETTINGS;
            } else if (DATA_TYPE_SETTINGS.equals(dataTypeStr)) {
                mSdData.analysisPeriod = (short) dataObject.optInt(KEY_ANALYSIS_PERIOD, EXPECTED_DATA_PERIOD_SEC);
                mSdData.mSampleFreq = dataObject.optInt(KEY_SAMPLE_FREQ, DEFAULT_SAMPLE_FREQ);
                mSdData.batteryPc = (short) dataObject.optInt(KEY_BATTERY, DEFAULT_BATTERY_PC);
                mSdData.haveSettings = true;
                mWatchAppRunningCheck = true;
                return RESP_OK;
            }
        } catch (Exception e) { Log.e(TAG, "JSON parsing error"); }
        return RESP_ERROR;
    }

    protected void doAnalysis() {
        updateBatteryInfo();
        try {
            mDataStatusTimeMillis = System.currentTimeMillis();
            long tnow = System.currentTimeMillis();
            if (mSdData.dataTimeMillis != 0) {
                mSdData.timeDiff = (tnow - mSdData.dataTimeMillis) / SEC_PER_MS;
                checkTimingFault(tnow);
            }
            mSdData.dataTimeMillis = tnow;
            mSdData.haveData = true;
            mWatchAppRunningCheck = true;
            mSdData.mAccelMagStdDev = calcAccelMagStdDev(mSdData);
        } catch (Exception e) { 
            mWatchAppRunningCheck = false; 
            Log.e(TAG, "Analysis error", e);
        }
        mSdDataReceiver.onSdDataReceived(mSdData);
    }

    private void checkTimingFault(long tnow) {
        if (mDataFrequencyCheckEnabled && (mSdData.timeDiff < MIN_ACCEPTABLE_PERIOD_SEC || mSdData.timeDiff > MAX_ACCEPTABLE_PERIOD_SEC)) {
            if (!mTimingFaultActive) { 
                mTimingFaultStartMillis = tnow; 
                mTimingFaultActive = true; 
            }
            if ((tnow - mTimingFaultStartMillis) >= ((long) mFaultTimerPeriod * MS_PER_SEC)) {
                mSdData.faultCause = "Data frequency timing error";
                mSdDataReceiver.onSdDataFault(mSdData);
            }
        } else {
            mTimingFaultActive = false; 
            mTimingFaultStartMillis = 0;
        }
    }

    private void updateBatteryInfo() {
        Intent batteryStatus = mContext.registerReceiver(null, mBatteryFilter);
        if (batteryStatus != null) {
            int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int pct = (int) (level * (int) PERCENT_CONVERSION / (float) scale);
            if (mIsWear) {
                mSdData.batteryPc = pct;
            } else {
                mSdData.phoneBatteryPc = pct;
            }
        }
    }

    private double calcAccelMagStdDev(SdData sdData) {
        int n = DEFAULT_N_SAMPLES;
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            if (sdData.rawData3D == null || (i * ACCEL_3D_CHANNELS + 2) >= sdData.rawData3D.length) break;
            double x = sdData.rawData3D[i * ACCEL_3D_CHANNELS];
            double y = sdData.rawData3D[i * ACCEL_3D_CHANNELS + 1];
            double z = sdData.rawData3D[i * ACCEL_3D_CHANNELS + 2];
            mMagBuf[i] = Math.sqrt(x * x + y * y + z * z);
            sum += mMagBuf[i];
        }
        double mean = sum / n;
        if (mean == 0) return 0.0;
        double sumSq = 0.0;
        for (int i = 0; i < n; i++) {
            sumSq += Math.pow(mMagBuf[i] - mean, 2);
        }
        return PERCENT_CONVERSION * Math.sqrt(sumSq / n) / mean;
    }

    public void getStatus() {
        long tnow = System.currentTimeMillis();
        long tdiff = tnow - mDataStatusTimeMillis;
        mSdData.watchConnected = true;
        if (!mWatchAppRunningCheck && (tdiff > (long) (mDataUpdatePeriod + mAppRestartTimeout) * MS_PER_SEC)) {
            mSdData.watchAppRunning = false;
            if (tdiff > (long) (mDataUpdatePeriod + mFaultTimerPeriod) * MS_PER_SEC) {
                mSdDataReceiver.onSdDataFault(mSdData);
            }
        } else { 
            mSdData.watchAppRunning = true; 
        }
        
        if (mWatchAppRunningCheck) { 
            mWatchAppRunningCheck = false; 
            mDataStatusTimeMillis = System.currentTimeMillis(); 
        }
    }

    protected void faultCheck() {
        // Implement sensor-specific fault checking in subclasses
    }

    public void updatePrefs() {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(mContext);
        mAppRestartTimeout = Integer.parseInt(sp.getString(PREF_RESTART_TIMEOUT, DEFAULT_RESTART_TIMEOUT));
        mFaultTimerPeriod = Integer.parseInt(sp.getString(PREF_FAULT_PERIOD, DEFAULT_FAULT_PERIOD));
        mDataUpdatePeriod = (short) Integer.parseInt(sp.getString(PREF_UPDATE_PERIOD, DEFAULT_UPDATE_PERIOD));
    }

    protected void showToast(String msg) {
        mHandler.post(() -> Toast.makeText(mContext, msg, Toast.LENGTH_LONG).show());
    }

    /**
     * Central datasource factory (single source of truth).
     * Frontend selects DataSource pref; root creates matching datasource.
     */
    public static SdDataSource createFromName(Context context, Handler handler, SdDataReceiver receiver, String dataSourceName) {
        if (dataSourceName == null) dataSourceName = "Phone";
        String className;
        switch (dataSourceName) {
            case "AndroidWear":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourceAwReceiver";
                break;
            case "Garmin":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourceGarmin";
                break;
            case "BLE":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourceBLE";
                break;
            case "BLE2":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourceBLE2";
                break;
            case "Pebble":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourcePebble";
                break;
            case "Network":
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourceNetwork";
                break;
            case "Phone":
            default:
                className = "uk.org.openseizuredetector.openseizuredetector.datasource.SdDataSourcePhone";
                break;
        }
        try {
            return (SdDataSource) Class.forName(className)
                    .getConstructor(Context.class, Handler.class, SdDataReceiver.class)
                    .newInstance(context, handler, receiver);
        } catch (Exception e) {
            Log.e(TAG, "createFromName failed for " + dataSourceName + ", falling back to Phone: " + e.getMessage());
            return new SdDataSourcePhone(context, handler, receiver);
        }
    }
}
