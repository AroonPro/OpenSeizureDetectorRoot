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

import org.jtransforms.fft.DoubleFFT_1D;

import java.util.Arrays;

import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;

/**
 * OpenSeizureDetector (OSD) algorithm - frequency-based seizure detection.
 * Optimised for GC: Reuses FFT instances and buffers to eliminate heap churn in hot paths.
 */
public class SdAlgOsd extends SdAlgBase {
    private static final String TAG = "SdAlgOsd";

    // Constants to avoid magic numbers
    private static final int ACCEL_SCALE_FACTOR = 1000;
    private static final int SIMPLE_SPEC_FMAX = 10;
    private static final short DEFAULT_SAMPLE_FREQ = 25;
    private static final short DEFAULT_FREQ_CUTOFF = 12;
    private static final short RATIO_MULTIPLIER = 10;

    private static final String PREF_ALARM_THRESH = "AlarmThresh";
    private static final String PREF_ALARM_RATIO_THRESH = "AlarmRatioThresh";
    private static final String PREF_ALARM_FREQ_MIN = "AlarmFreqMin";
    private static final String PREF_ALARM_FREQ_MAX = "AlarmFreqMax";

    private static final String DEFAULT_ALARM_THRESH = "500";
    private static final String DEFAULT_ALARM_RATIO_THRESH = "57";
    private static final String DEFAULT_ALARM_FREQ_MIN = "3";
    private static final String DEFAULT_ALARM_FREQ_MAX = "8";

    private short mAlarmThresh;
    private short mAlarmRatioThresh;
    private short mAlarmFreqMin;
    private short mAlarmFreqMax;
    private short mFreqCutoff = DEFAULT_FREQ_CUTOFF;
    private short mSampleFreq = DEFAULT_SAMPLE_FREQ;

    // Optimised members for GC
    private DoubleFFT_1D mFftEngine;
    private double[] mFftBuffer;
    private int mCachedNSamp = -1;

    public SdAlgOsd(Context context) {
        super(context);
        Log.d(TAG, "SdAlgOsd Constructor - Initialising Forensic Engine");
        updatePrefs();
    }

    private void updatePrefs() {
        try {
            mAlarmThresh = Short.parseShort(mSP.getString(PREF_ALARM_THRESH, DEFAULT_ALARM_THRESH));
            mAlarmRatioThresh = Short.parseShort(mSP.getString(PREF_ALARM_RATIO_THRESH, DEFAULT_ALARM_RATIO_THRESH));
            mAlarmFreqMin = Short.parseShort(mSP.getString(PREF_ALARM_FREQ_MIN, DEFAULT_ALARM_FREQ_MIN));
            mAlarmFreqMax = Short.parseShort(mSP.getString(PREF_ALARM_FREQ_MAX, DEFAULT_ALARM_FREQ_MAX));
        } catch (Exception ex) {
            mAlarmThresh = Short.parseShort(DEFAULT_ALARM_THRESH);
            mAlarmRatioThresh = Short.parseShort(DEFAULT_ALARM_RATIO_THRESH);
            mAlarmFreqMin = Short.parseShort(DEFAULT_ALARM_FREQ_MIN);
            mAlarmFreqMax = Short.parseShort(DEFAULT_ALARM_FREQ_MAX);
        }
    }

    private double getMagnitude(double[] fft, int i) {
        // Correct magnitude calculation for realForward FFT
        return (fft[2 * i] * fft[2 * i] + fft[2 * i + 1] * fft[2 * i + 1]);
    }

    private int freq2FftBin(double freqHz, double sampleFreq, int nSamp) {
        return (int)(nSamp * freqHz / sampleFreq);
    }

    @Override public String getAlarmCause() { return "OsdAlg"; }

    @Override
    public int processSdData(SdData sdData) {
        if (sdData.mNsamp <= 0) return AlarmState.OK;

        try {
            // RECYCLING: Only re-allocate FFT engine if sample size changed
            if (sdData.mNsamp != mCachedNSamp) {
                Log.i(TAG, "Re-allocating FFT engine for nSamp: " + sdData.mNsamp);
                mFftEngine = new DoubleFFT_1D(sdData.mNsamp);
                mFftBuffer = new double[sdData.mNsamp * 2];
                mCachedNSamp = sdData.mNsamp;
            }

            mSampleFreq = DEFAULT_SAMPLE_FREQ;
            double freqRes = 1.0 * mSampleFreq / sdData.mNsamp;

            int nMin = freq2FftBin(mAlarmFreqMin, mSampleFreq, sdData.mNsamp);
            int nMax = freq2FftBin(mAlarmFreqMax, mSampleFreq, sdData.mNsamp);
            int nFreqCutoff = freq2FftBin(mFreqCutoff, mSampleFreq, sdData.mNsamp);

            // Clean buffer and copy data without 'new'
            Arrays.fill(mFftBuffer, 0.0);
            System.arraycopy(sdData.rawData, 0, mFftBuffer, 0, sdData.mNsamp);
            
            mFftEngine.realForward(mFftBuffer);

            double specPower = 0;
            double maxMag = 0;
            int maxBin = 0;

            for (int i = 1; i < sdData.mNsamp / 2; i++) {
                double mag = getMagnitude(mFftBuffer, i);
                if (i <= nFreqCutoff) {
                    specPower += mag;
                    if (mag > maxMag) { maxMag = mag; maxBin = i; }
                } else {
                    mFftBuffer[2 * i] = 0.; mFftBuffer[2 * i + 1] = 0.;
                }
            }
            specPower = specPower / sdData.mNsamp / 2;

            double roiPower = 0;
            for (int i = nMin; i < nMax; i++) {
                roiPower += getMagnitude(mFftBuffer, i);
            }
            roiPower = roiPower / (nMax - nMin);
            
            // Simplified spectrum (1Hz bins) - No allocations in loop
            for (int ifreq = 0; ifreq < SIMPLE_SPEC_FMAX; ifreq++) {
                int binMin = (int) (1 + ifreq / freqRes);
                int binMax = (int) (1 + (ifreq + 1) / freqRes);
                double binPower = 0;
                if (binMax > binMin) {
                    for (int i = binMin; i < binMax; i++) binPower += getMagnitude(mFftBuffer, i);
                    binPower /= (binMax - binMin);
                }
                sdData.simpleSpec[ifreq] = (int) (binPower / ACCEL_SCALE_FACTOR);
            }

            sdData.specPower = (long) (specPower / ACCEL_SCALE_FACTOR);
            sdData.roiPower = (long) (roiPower / ACCEL_SCALE_FACTOR);
            sdData.maxVal = (long) (maxMag / ACCEL_SCALE_FACTOR);
            sdData.maxFreq = (long) (maxBin * freqRes);
            
            // Metadata sync
            sdData.alarmThresh = mAlarmThresh;
            sdData.alarmRatioThresh = mAlarmRatioThresh;

            if (sdData.specPower == 0) sdData.specPower = 1;

            boolean inAlarm = (sdData.roiPower > mAlarmThresh) && 
                              ((RATIO_MULTIPLIER * sdData.roiPower / sdData.specPower) > mAlarmRatioThresh);

            return inAlarm ? AlarmState.ALARM : AlarmState.OK;
        } catch (Exception e) {
            Log.e(TAG, "Analysis failure: " + e.getMessage());
            return AlarmState.OK;
        }
    }

    @Override
    public void close() {
        mFftBuffer = null;
        mFftEngine = null;
        super.close();
    }
}
