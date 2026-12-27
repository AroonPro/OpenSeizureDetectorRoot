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
 * SdAlgFall - Analyses accelerometer data for free-fall and impact patterns.
 * Optimised for zero-allocation policy in sensor loops to prevent object churn.
 */
public class SdAlgFall extends SdAlgBase {
    private static final String TAG = "SdAlgFall";

    private static final double DEFAULT_FALL_THRESH_MIN = 400.0; // 0.4g free-fall
    private static final double DEFAULT_FALL_THRESH_MAX = 2500.0; // 2.5g impact
    private static final String PREF_FALL_ACTIVE = "FallActive";
    private static final String PREF_FALL_THRESH_MIN = "FallThreshMin";
    private static final String PREF_FALL_THRESH_MAX = "FallThreshMax";

    private double mFallThreshMin = DEFAULT_FALL_THRESH_MIN;
    private double mFallThreshMax = DEFAULT_FALL_THRESH_MAX;
    private boolean mFallActive = false;

    public SdAlgFall(Context context) {
        super(context);
        updatePrefs();
    }

    public void updatePrefs() {
        try {
            mFallActive = mSP.getBoolean(PREF_FALL_ACTIVE, false);
            mFallThreshMin = Double.parseDouble(mSP.getString(PREF_FALL_THRESH_MIN, String.valueOf(DEFAULT_FALL_THRESH_MIN)));
            mFallThreshMax = Double.parseDouble(mSP.getString(PREF_FALL_THRESH_MAX, String.valueOf(DEFAULT_FALL_THRESH_MAX)));
        } catch (Exception e) {
            Log.e(TAG, "Fall Prefs Error");
        }
    }

    @Override
    public int processSdData(SdData sdData) {
        if (!mFallActive || sdData.mNsamp <= 0) {
            sdData.fallAlgState = AlarmState.OK;
            return AlarmState.OK;
        }

        double minAcc = Double.MAX_VALUE;
        double maxAcc = Double.MIN_VALUE;

        // Optimised: Direct iteration over pre-allocated rawData
        for (int i = 0; i < sdData.mNsamp; i++) {
            double val = sdData.rawData[i];
            if (val < minAcc) minAcc = val;
            if (val > maxAcc) maxAcc = val;
        }

        sdData.mFallWindowMin = minAcc;
        sdData.mFallWindowMax = maxAcc;

        // Forensic check: Low-G followed by High-G
        if (minAcc < mFallThreshMin && maxAcc > mFallThreshMax) {
            sdData.fallAlgState = AlarmState.ALARM;
            return AlarmState.ALARM;
        }

        sdData.fallAlgState = AlarmState.OK;
        return AlarmState.OK;
    }

    @Override public String getAlarmCause() { return "FALL"; }
}
