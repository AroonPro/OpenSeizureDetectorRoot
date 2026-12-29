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

package uk.org.openseizuredetector.openseizuredetector.utils;

import android.Manifest;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import java.io.File;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;
import uk.org.openseizuredetector.openseizuredetector.client.SdServiceConnection;

/**
 * OsdUtil - OpenSeizureDetector Utilities.
 * Handles background service lifecycle and data binding.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class OsdUtil {

    /** Compat: Gemini-draft UI used name-based string lookup. */
    public String getStringById(String name) {
        if (mContext == null || name == null) return "";
        int id = mContext.getResources().getIdentifier(name, "string", mContext.getPackageName());
        if (id == 0) return name;
        return mContext.getString(id);
    }

    /** Compat: legacy UI lookup by resource name/type. */
    public int getResId(String name, String defType) {
        if (mContext == null || name == null || defType == null) return 0;
        return mContext.getResources().getIdentifier(name, defType, mContext.getPackageName());
    }

    public int getResId(android.content.Context context, String name, String defType) {
        if (context == null || name == null || defType == null) return 0;
        return context.getResources().getIdentifier(name, defType, context.getPackageName());
    }
    private static final String TAG = "OsdUtil";
    
    public static final String PRIVACY_POLICY_URL = "https://www.openseizuredetector.org.uk/?page_id=1415";
    public static final String DATA_SHARING_URL = "https://www.openseizuredetector.org.uk/?page_id=1818";
    private static final String PREF_DARK_MODE = "darkMode";
    private static final String PREF_THEME_LIGHT = "light";
    private static final String PREF_THEME_DARK = "dark";
    private static final String PREF_THEME_SYSTEM = "system";
    
    private static final int BYTES_PER_MB = 1024 * 1024;
    private static final int STACK_TRACE_LIMIT = 5;
    private static final int IPV4_PARTS = 4;

    @SuppressWarnings("StaticFieldLeak")
    private static Context mContext;
    private final Handler mHandler;
    public boolean mIsWear = false;

    @SuppressWarnings("StaticFieldLeak")
    private static PersistentFileLogger mFileLogger = null;

    private static int mNbound = 0;

    public final String[] BT_PERMISSIONS_API30 = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
    };
    
    public final String[] BT_PERMISSIONS_OLD = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
    };
    
    public String[] BT_PERMISSIONS;

    public final String[] ACTIVITY_PERMISSIONS_API34 = {
            Manifest.permission.FOREGROUND_SERVICE_HEALTH,
            Manifest.permission.ACTIVITY_RECOGNITION
    };

    public final String[] ACTIVITY_PERMISSIONS_OLD = {};
    public String[] ACTIVITY_PERMISSIONS;

    public OsdUtil(Context context, Handler handler) {
        mContext = context.getApplicationContext();
        this.mHandler = handler;
        this.mIsWear = mContext.getPackageName().contains(".aw");

        if (mFileLogger == null) {
            mFileLogger = new PersistentFileLogger(mContext);
        }

        // Wire up the forensic logging
        uk.org.openseizuredetector.openseizuredetector.data.logging.Log.init(mContext, this);
        writeToSysLogFile("OsdUtil initialised - isWear=" + mIsWear);
    }

    public SharedPreferences getPrefs() {
        return PreferenceManager.getDefaultSharedPreferences(mContext);
    }
    
    private Class<?> getServiceClass() {
        if (mIsWear) {
            try {
                return Class.forName("uk.org.openseizuredetector.openseizuredetector.AWSdService");
            } catch (ClassNotFoundException e) {
                Log.e(TAG, "AWSdService class not found: " + e.getMessage());
                return uk.org.openseizuredetector.openseizuredetector.SdServer.class;
            }
        }
        try {
            return Class.forName("uk.org.openseizuredetector.openseizuredetector.AndroidSdService");
        } catch (ClassNotFoundException e) {
            Log.e(TAG, "AndroidSdService class not found: " + e.getMessage());
            return uk.org.openseizuredetector.openseizuredetector.SdServer.class;
        }
    }

    public static void applyTheme(Context context) {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        String themePref = sp.getString(PREF_DARK_MODE, PREF_THEME_SYSTEM);

        Log.i(TAG, "applyTheme(): Setting theme to: " + themePref);
        
        switch (themePref) {
            case PREF_THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case PREF_THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case PREF_THEME_SYSTEM:
            default:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY);
                }
                break;
        }
    }

    public void runOnUiThread(Runnable runnable) {
        mHandler.post(runnable);
    }

    public boolean isServerRunning() {
        int nServers = 0;
        ActivityManager manager = (ActivityManager) mContext.getSystemService(Context.ACTIVITY_SERVICE);
        @SuppressWarnings("deprecation")
        List<ActivityManager.RunningServiceInfo> services = manager.getRunningServices(Integer.MAX_VALUE);
        if (services != null) {
            for (ActivityManager.RunningServiceInfo service : services) {
                String className = service.service.getClassName();
                if (className.contains("SdServer") || className.contains("AWSdService") || className.contains("AndroidSdService")) {
                    nServers++;
                }
            }
        }
        return nServers > 0;
    }

    public void startServer() {
        Log.i(TAG, "startServer() - starting foreground service");
        Intent sdServerIntent = new Intent(mContext, getServiceClass());
        sdServerIntent.setData(Uri.parse("Start"));
        mContext.startForegroundService(sdServerIntent);
    }

    public void stopServer() {
        Log.i(TAG, "stopServer() - stopping service");
        uk.org.openseizuredetector.openseizuredetector.SdServer.setPlannedShutdown(mContext);
        Intent sdServerIntent = new Intent(mContext, getServiceClass());
        sdServerIntent.setData(Uri.parse("Stop"));
        mContext.stopService(sdServerIntent);
    }

    public void bindToServer(Context activity, SdServiceConnection sdServiceConnection) {
        Log.i(TAG, "bindToServer() - binding to service");
        Intent intent = new Intent(mContext, getServiceClass());
        activity.bindService(intent, sdServiceConnection, Context.BIND_AUTO_CREATE);
        mNbound++;
    }

    public void unbindFromServer(Context activity, SdServiceConnection sdServiceConnection) {
        if (sdServiceConnection.mBound) {
            Log.i(TAG, "unbindFromServer() - unbinding");
            try {
                activity.unbindService(sdServiceConnection);
                sdServiceConnection.mBound = false;
                mNbound--;
            } catch (Exception ex) {
                Log.e(TAG, "unbindFromServer() - error unbinding: " + ex.toString());
            }
        }
    }

    public String getAppVersionName() {
        String versionName = "unknown";
        final PackageManager packageManager = mContext.getPackageManager();
        if (packageManager != null) {
            try {
                PackageInfo packageInfo = packageManager.getPackageInfo(mContext.getPackageName(), 0);
                versionName = packageInfo.versionName;
            } catch (PackageManager.NameNotFoundException e) {
                Log.e(TAG, "Failed to find versionName");
            }
        }
        return versionName;
    }

    public String getLocalIpAddress() {
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces(); en.hasMoreElements(); ) {
                NetworkInterface intf = en.nextElement();
                for (Enumeration<InetAddress> enumIpAddr = intf.getInetAddresses(); enumIpAddr.hasMoreElements(); ) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!inetAddress.isLoopbackAddress()) {
                        String ip = inetAddress.getHostAddress();
                        if (ip != null && ip.matches("^(\\d{1,3}\\.){3}\\d{1,3}$")) {
                            return ip;
                        }
                    }
                }
            }
        } catch (Exception ex) {
            Log.e(TAG, "IP Address error: " + ex.toString());
        }
        return null;
    }

    public boolean isMobileDataActive() {
        ConnectivityManager cm = (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        android.net.Network network = cm.getActiveNetwork();
        android.net.NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR);
    }

    public boolean isNetworkConnected() {
        ConnectivityManager cm = (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        android.net.Network network = cm.getActiveNetwork();
        android.net.NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
        return capabilities != null && (
                capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        );
    }

    public void showToast(final String msg) {
        runOnUiThread(() -> Toast.makeText(mContext, msg, Toast.LENGTH_LONG).show());
    }

    public void writeToSysLogFile(String msgStr, String logType) {
        try {
            if (mFileLogger != null) {
                mFileLogger.log(logType.toUpperCase(Locale.UK), msgStr);
            }
        } catch (Exception e) {
            Log.e(TAG, "Syslog write error: " + e.getMessage());
        }
    }

    public void writeToSysLogFile(String msgStr) {
        writeToSysLogFile(msgStr, "INFO");
    }

    public void writeMemoryLog(String reason) {
        try {
            Runtime runtime = Runtime.getRuntime();
            long totalMemory = runtime.totalMemory();
            long freeMemory = runtime.freeMemory();
            long maxMemory = runtime.maxMemory();
            long usedMemory = totalMemory - freeMemory;

            ActivityManager actMgr = (ActivityManager) mContext.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
            if (actMgr != null) {
                actMgr.getMemoryInfo(memInfo);
            }

            String memMsg = String.format(Locale.UK,
                "Used=%dMB, Free=%dMB, Total=%dMB, Max=%dMB, AvailSystemMem=%dMB, LowMemory=%b [Reason: %s, PID=%d]",
                usedMemory / BYTES_PER_MB,
                freeMemory / BYTES_PER_MB,
                totalMemory / BYTES_PER_MB,
                maxMemory / BYTES_PER_MB,
                memInfo.availMem / BYTES_PER_MB,
                memInfo.lowMemory,
                reason,
                android.os.Process.myPid()
            );

            if (mFileLogger != null) {
                mFileLogger.log("MEMORY", memMsg);
            }
        } catch (Exception e) {
            Log.e(TAG, "Memory log error: " + e.getMessage());
        }
    }

    public void writeExceptionLog(String component, String method, Throwable exception) {
        try {
            if (mFileLogger != null) {
                String header = component + "." + method + " - " + exception.getClass().getSimpleName() + ": " + exception.getMessage();
                mFileLogger.log("EXCEPTION", header);
                StackTraceElement[] stackTrace = exception.getStackTrace();
                for (int i = 0; i < Math.min(stackTrace.length, STACK_TRACE_LIMIT); i++) {
                    mFileLogger.log("EXCEPTION", "  at " + stackTrace[i].toString());
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Exception log error: " + e.getMessage());
        }
    }

    private static final String[] DATE_FORMATS = {
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss.SSS"
    };
    private static final ThreadLocal<SimpleDateFormat[]> DATE_FORMATTERS = ThreadLocal.withInitial(() -> {
        SimpleDateFormat[] arr = new SimpleDateFormat[DATE_FORMATS.length];
        for (int i = 0; i < DATE_FORMATS.length; i++) {
            arr[i] = new SimpleDateFormat(DATE_FORMATS[i], Locale.UK);
            arr[i].setLenient(false);
        }
        return arr;
    });
    private static final java.util.regex.Pattern TZ_OFFSET_PATTERN =
            java.util.regex.Pattern.compile("[+-]\\d{2}:\\d{2}$");

    public Date string2date(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) return null;

        try {
            return new Date(Long.parseLong(dateStr));
        } catch (NumberFormatException ignored) {}

        String cleanedDateStr = TZ_OFFSET_PATTERN.matcher(dateStr).replaceAll("");
        SimpleDateFormat[] formatters = DATE_FORMATTERS.get();
        for (SimpleDateFormat dateFormat : formatters) {
            try {
                return dateFormat.parse(cleanedDateStr);
            } catch (ParseException ignored) {}
        }
        return null;
    }

    public String alarmStatusToString(int eventAlarmStatus) {
        switch (eventAlarmStatus) {
            case AlarmState.WARNING: return "WARNING";
            case AlarmState.ALARM: return "ALARM";
            case AlarmState.FALL: return "FALL";
            case AlarmState.MANUAL: return "MANUAL ALARM";
            default: return "UNKNOWN";
        }
    }

    public String[] getRequiredBtPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BT_PERMISSIONS = BT_PERMISSIONS_API30;
        } else {
            BT_PERMISSIONS = BT_PERMISSIONS_OLD;
        }
        return BT_PERMISSIONS;
    }

    public boolean areBtPermissionsOk() {
        for (String permission : getRequiredBtPermissions()) {
            if (ContextCompat.checkSelfPermission(mContext, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    public String[] getRequiredActivityPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ACTIVITY_PERMISSIONS = ACTIVITY_PERMISSIONS_API34;
        } else {
            ACTIVITY_PERMISSIONS = ACTIVITY_PERMISSIONS_OLD;
        }
        return ACTIVITY_PERMISSIONS;
    }

    public boolean areActivityPermissionsOk() {
        for (String permission : getRequiredActivityPermissions()) {
            if (ContextCompat.checkSelfPermission(mContext, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    public double parseToDouble(String userInput) {
        try {
            Locale currentLocale = Locale.UK;
            NumberFormat nf = NumberFormat.getInstance(currentLocale);
            return nf.parse(userInput).doubleValue();
        } catch (ParseException e) {
            return 0.0;
        }
    }

    public File[] getLogFiles() {
        return mFileLogger != null ? mFileLogger.getLogFiles() : new File[0];
    }

    public String getCurrentLogPath() {
        return mFileLogger != null ? mFileLogger.getCurrentLogPath() : null;
    }

    public PersistentFileLogger getFileLogger() {
        return mFileLogger;
    }
}
