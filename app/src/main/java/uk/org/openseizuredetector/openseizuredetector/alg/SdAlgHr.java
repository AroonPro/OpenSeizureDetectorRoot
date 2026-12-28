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
import android.util.Log;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;

/**
 * SdAlgHr - Heart Rate Analysis Algorithm.
 * Optimised for zero-allocation policy in the high-frequency path.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class SdAlgHr extends SdAlgBase {

    /** Compat stub for legacy UI. TODO: return real HR history buffer. */
    public uk.org.openseizuredetector.openseizuredetector.utils.CircBuf getHrHistBuff() { return null; }

    private static final String TAG = "SdAlgHr";

    // Constants for preference keys and defaults
    private static final String PREF_HR_ALARM_ACTIVE = "HRAlarmActive";
    private static final String PREF_HR_THRESH_MIN = "HRThreshMin";
    private static final String PREF_HR_THRESH_MAX = "HRThreshMax";

    private static final double DEFAULT_HR_THRESH_MIN = 40.0;
    private static final double DEFAULT_HR_THRESH_MAX = 150.0;
    private static final double MINIMUM_VALID_HR = 0.0;

    private double mHrThreshMin = DEFAULT_HR_THRESH_MIN;
    private double mHrThreshMax = DEFAULT_HR_THRESH_MAX;
    private boolean mHrAlarmActive = false;

    public SdAlgHr(Context context) {
        super(context);
        updatePrefs();
    }

    public void updatePrefs() {
        try {
            mHrAlarmActive = mSP.getBoolean(PREF_HR_ALARM_ACTIVE, false);
            mHrThreshMin = Double.parseDouble(mSP.getString(PREF_HR_THRESH_MIN, String.valueOf(DEFAULT_HR_THRESH_MIN)));
            mHrThreshMax = Double.parseDouble(mSP.getString(PREF_HR_THRESH_MAX, String.valueOf(DEFAULT_HR_THRESH_MAX)));
        } catch (Exception e) {
            Log.e(TAG, "Heart rate preferences error");
        }
    }

    @Override
    public int processSdData(SdData sdData) {
        if (!mHrAlarmActive || sdData.mHR <= MINIMUM_VALID_HR) {
            sdData.hrAlgState = AlarmState.OK;
            return AlarmState.OK;
        }

        // Forensic check for heart rate limits
        if (sdData.mHR < mHrThreshMin || sdData.mHR > mHrThreshMax) {
            sdData.hrAlgState = AlarmState.ALARM;
            sdData.mHRAlarmStanding = true;
            return AlarmState.ALARM;
        }

        sdData.hrAlgState = AlarmState.OK;
        sdData.mHRAlarmStanding = false;
        return AlarmState.OK;
    }

    @Override public String getAlarmCause() { return "HR"; }
}
