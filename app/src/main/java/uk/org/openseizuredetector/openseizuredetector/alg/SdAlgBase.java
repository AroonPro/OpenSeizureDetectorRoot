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

package uk.org.openseizuredetector.openseizuredetector.alg;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;

/**
 * SdAlgBase - Base class for all seizure detection algorithms.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public abstract class SdAlgBase {
    private static final String TAG = "SdAlgBase";

    protected Context mContext;
    protected Handler mHandler;
    protected SharedPreferences mSP;

    public SdAlgBase(Context context) {
        Log.d(TAG, "SdAlgBase constructor - Initialising");
        this.mContext = context.getApplicationContext();
        this.mHandler = new Handler(Looper.getMainLooper());
        this.mSP = PreferenceManager.getDefaultSharedPreferences(mContext);
    }

    /**
     * Process seizure detector data and return alarm state.
     * @param sdData The seizure detector data to analyse.
     * @return alarm state code from AlarmState constants.
     */
    public abstract int processSdData(SdData sdData);

    /**
     * Get a string describing the cause if this algorithm is in alarm state.
     * @return Alarm cause string (e.g., "OsdAlg", "HR", "FALL") or empty string.
     */
    public abstract String getAlarmCause();

    /**
     * Close and cleanup any resources used by the algorithm.
     */
    public void close() {
        Log.d(TAG, "close()");
        if (mHandler != null) {
            mHandler.removeCallbacksAndMessages(null);
        }
    }

    /**
     * Helper method to read a double preference value.
     */
    protected double readDoublePref(String prefName, String defVal) {
        double retVal = -1.0;
        try {
            String prefValStr = mSP.getString(prefName, defVal);
            if (prefValStr != null) {
                retVal = Double.parseDouble(prefValStr);
            }
        } catch (Exception ex) {
            Log.e(TAG, "readDoublePref() - Problem with preference " + prefName, ex);
        }
        return retVal;
    }

    /**
     * Helper method to show Toast on the main thread safely.
     */
    protected void showToast(String message) {
        if (mHandler != null) {
            mHandler.post(() -> Toast.makeText(mContext, message, Toast.LENGTH_LONG).show());
        }
    }
}
