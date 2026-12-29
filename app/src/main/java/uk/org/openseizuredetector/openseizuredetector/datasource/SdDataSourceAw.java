package uk.org.openseizuredetector.openseizuredetector.datasource;

import android.content.Context;
import android.os.Handler;
import uk.org.openseizuredetector.openseizuredetector.data.logging.Log;

import java.util.ArrayList;
import java.util.List;

import uk.org.openseizuredetector.openseizuredetector.sensors.AccelerationSensor;
import uk.org.openseizuredetector.openseizuredetector.sensors.HeartRateSensor;
import uk.org.openseizuredetector.openseizuredetector.AndroidSensor;

/**
 * SdDataSourceAw - Watch-side sensor datasource.
 * Manages accelerometer/heart-rate sensors and feeds SdData for analysis.
 */
public class SdDataSourceAw extends SdDataSource {
    private static final String TAG = "SdDataSourceAw";
    private static final int ACCEL_SAMPLING_PERIOD_US = 40000;   // ~25Hz
    private static final int ACCEL_MAX_LATENCY_US = 1000000;
    private static final int HR_SAMPLING_PERIOD_US = 1000000;
    private static final int HR_MAX_LATENCY_US = 5000000;
    private static final int ANALYSIS_INTERVAL_MS = 1000;

    private final List<AndroidSensor> mActiveSensors = new ArrayList<>();
    private final Runnable mAnalysisRunnable = new Runnable() {
        @Override
        public void run() {
            if (mSdData != null && mSdData.mNsamp > 0) {
                doAnalysis();
            }
            mHandler.postDelayed(this, ANALYSIS_INTERVAL_MS);
        }
    };

    public SdDataSourceAw(Context context, Handler handler, SdDataReceiver sdDataReceiver) {
        super(context, handler, sdDataReceiver);
        mName = "AndroidWear";
        initialiseSensors(context);
    }

    private void initialiseSensors(Context context) {
        mActiveSensors.clear();
        mActiveSensors.add(new AccelerationSensor(context, mSdData, ACCEL_SAMPLING_PERIOD_US, ACCEL_MAX_LATENCY_US));
        mActiveSensors.add(new HeartRateSensor(context, mSdData, HR_SAMPLING_PERIOD_US, HR_MAX_LATENCY_US));
    }

    @Override
    public void start() {
        super.start();
        for (AndroidSensor sensor : mActiveSensors) {
            try {
                sensor.startListening();
            } catch (Exception e) {
                Log.e(TAG, "Sensor start failed: " + e.getMessage());
            }
        }
        mHandler.removeCallbacks(mAnalysisRunnable);
        mHandler.postDelayed(mAnalysisRunnable, ANALYSIS_INTERVAL_MS);
        Log.i(TAG, "WearOS sensor datasource started");
    }

    @Override
    public void stop() {
        mHandler.removeCallbacks(mAnalysisRunnable);
        for (AndroidSensor sensor : mActiveSensors) {
            try {
                sensor.stopListening();
            } catch (Exception e) {
                Log.e(TAG, "Sensor stop failed: " + e.getMessage());
            }
        }
        super.stop();
    }

    public void startPebbleApp() {}

    @Override
    protected void faultCheck() {}

    @Override
    public void updatePrefs() {
        super.updatePrefs();
    }
}
