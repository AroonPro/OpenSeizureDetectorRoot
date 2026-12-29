package uk.org.openseizuredetector.openseizuredetector.datasource;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import uk.org.openseizuredetector.openseizuredetector.data.logging.Log;
import uk.org.openseizuredetector.openseizuredetector.sensors.HeartRateSensor;
import uk.org.openseizuredetector.openseizuredetector.sensors.OffBodyDetectSensor;

/**
 * SdDataSourceAw - Watch-side sensor datasource.
 * Based on SdDataSourcePhone routine, with full watch sensor input (HR/O2/off-body).
 * GC Policy: no allocations in high-frequency accel callback.
 */
public class SdDataSourceAw extends SdDataSource implements SensorEventListener {
    private static final String TAG = "SdDataSourceAw";

    private SensorManager mSensorManager;
    private Sensor mAccelSensor;
    private HeartRateSensor mHeartRateSensor;
    private OffBodyDetectSensor mOffBodySensor;

    // Same 25Hz downsample routine as phone datasource.
    private static final long TARGET_PERIOD_NS = 40_000_000L; // 40ms = 25Hz
    private long mLastSampleTs = 0;
    private int mSampleCount = 0;
    private static final double MS2_TO_MG = 1000.0 / 9.80665;

    public SdDataSourceAw(Context context, Handler handler, SdDataReceiver sdDataReceiver) {
        super(context, handler, sdDataReceiver);
        mName = "AndroidWear";
        mSdData.mSampleFreq = 25;
        initialiseAuxSensors(context);
    }

    private void initialiseAuxSensors(Context context) {
        // Watch-specific additions over phone datasource.
        mHeartRateSensor = new HeartRateSensor(context, mSdData, 1000000, 5000000);
        mOffBodySensor = new OffBodyDetectSensor(context, 0, 0);
        mOffBodySensor.setOffBodyListener(onBody -> {
            if (mSdData != null) {
                mSdData.mWatchOnBody = onBody;
            }
        });
    }

    @Override
    public void start() {
        Log.i(TAG, "Commencing Watch Sensor Flow: " + mName);
        mSensorManager = (SensorManager) mContext.getSystemService(Context.SENSOR_SERVICE);
        if (mSensorManager != null) {
            mAccelSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (mAccelSensor != null) {
                mSensorManager.registerListener(this, mAccelSensor, SensorManager.SENSOR_DELAY_GAME);
                mSdData.haveSettings = true;
            }
        }

        try {
            if (mHeartRateSensor != null) mHeartRateSensor.startListening();
        } catch (Exception e) {
            Log.e(TAG, "HR sensor start failed: " + e.getMessage());
        }
        try {
            if (mOffBodySensor != null) mOffBodySensor.startListening();
        } catch (Exception e) {
            Log.e(TAG, "Off-body sensor start failed: " + e.getMessage());
        }
        // O2/SpO2 is provided by HealthConnect/other sources into mSdData; no direct sensor here.

        super.start();
    }

    @Override
    public void stop() {
        if (mSensorManager != null) {
            mSensorManager.unregisterListener(this);
        }
        try {
            if (mHeartRateSensor != null) mHeartRateSensor.stopListening();
        } catch (Exception e) {
            Log.e(TAG, "HR sensor stop failed: " + e.getMessage());
        }
        try {
            if (mOffBodySensor != null) mOffBodySensor.stopListening();
        } catch (Exception e) {
            Log.e(TAG, "Off-body sensor stop failed: " + e.getMessage());
        }
        super.stop();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            long ts = event.timestamp;
            if (ts - mLastSampleTs >= TARGET_PERIOD_NS) {
                mLastSampleTs = ts;

                if (mSampleCount < 125) {
                    float x = event.values[0];
                    float y = event.values[1];
                    float z = event.values[2];

                    mSdData.rawData3D[3 * mSampleCount] = x * MS2_TO_MG;
                    mSdData.rawData3D[3 * mSampleCount + 1] = y * MS2_TO_MG;
                    mSdData.rawData3D[3 * mSampleCount + 2] = z * MS2_TO_MG;
                    mSdData.rawData[mSampleCount] = Math.sqrt(x * x + y * y + z * z) * MS2_TO_MG;
                    mSampleCount++;
                }

                if (mSampleCount >= 125) {
                    mSdData.mNsamp = 125;
                    doAnalysis();
                    mSampleCount = 0;
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    public void startPebbleApp() {}

    @Override
    protected void faultCheck() {}

    @Override
    public void updatePrefs() {
        super.updatePrefs();
    }
}
