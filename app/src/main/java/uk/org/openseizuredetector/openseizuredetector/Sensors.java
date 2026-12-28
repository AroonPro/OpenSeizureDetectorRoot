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

import android.content.Context;
import android.util.Log;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;

import uk.org.openseizuredetector.openseizuredetector.sensors.AccelerationSensor;
import uk.org.openseizuredetector.openseizuredetector.sensors.HeartRateSensor;
import uk.org.openseizuredetector.openseizuredetector.sensors.SamsungWearSpO2Sensor;
import uk.org.openseizuredetector.openseizuredetector.sensors.OffBodyDetectSensor;

/**
 * Sensors - Hardware Management Hub.
 * GC Policy: Zero-allocation sensor management.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class Sensors {
    private static final String TAG = "Sensors";
    
    // Constants for sampling rates in microseconds
    private static final int ACCEL_SAMPLING_PERIOD_US = 40000; // 25Hz
    private static final int HR_SAMPLING_PERIOD_US = 1000000;   // 1Hz
    private static final int SPO2_SAMPLING_PERIOD_US = 1000000;  // 1Hz
    private static final int OFF_BODY_SAMPLING_PERIOD_US = 5000000; // 0.2Hz
    private static final int SENSOR_LATENCY_US = 0;

    private final Context mContext;
    private final SdData mSdData;
    
    // Optimised: Pre-allocated sensor instances
    private AccelerationSensor mAccel;
    private HeartRateSensor mHr;
    private SamsungWearSpO2Sensor mSpO2;
    private OffBodyDetectSensor mOffBody;

    public Sensors(Context context, SdData sharedData) {
        this.mContext = context.getApplicationContext();
        this.mSdData = sharedData;
        initHardware();
    }

    private void initHardware() {
        Log.i(TAG, "Initialising hardware sensor stack...");
        
        // Setup sensors with fixed sampling rates
        mAccel = new AccelerationSensor(mContext, mSdData, ACCEL_SAMPLING_PERIOD_US, SENSOR_LATENCY_US);
        mHr = new HeartRateSensor(mContext, mSdData, HR_SAMPLING_PERIOD_US, SENSOR_LATENCY_US);
        mSpO2 = new SamsungWearSpO2Sensor(mContext, mSdData, SPO2_SAMPLING_PERIOD_US, SENSOR_LATENCY_US);
        mOffBody = new OffBodyDetectSensor(mContext, OFF_BODY_SAMPLING_PERIOD_US, SENSOR_LATENCY_US);
    }

    public void startAll() {
        Log.i(TAG, "Starting hardware data acquisition.");
        if (mAccel != null) {
            mAccel.startListening();
        }
        if (mHr != null) {
            mHr.startListening();
        }
        if (mSpO2 != null) {
            mSpO2.startListening();
        }
        if (mOffBody != null) {
            mOffBody.startListening();
        }
    }

    public void stopAll() {
        Log.i(TAG, "Terminating hardware data acquisition.");
        if (mAccel != null) {
            mAccel.stopListening();
        }
        if (mHr != null) {
            mHr.stopListening();
        }
        if (mSpO2 != null) {
            mSpO2.stopListening();
        }
        if (mOffBody != null) {
            mOffBody.stopListening();
        }
    }

    /**
     * Use explicit close for forensic memory cleanup.
     */
    public void close() {
        stopAll();
        if (mAccel != null) {
            mAccel.close();
        }
        if (mHr != null) {
            mHr.close();
        }
        if (mSpO2 != null) {
            mSpO2.close();
        }
        if (mOffBody != null) {
            mOffBody.close();
        }
    }
}
