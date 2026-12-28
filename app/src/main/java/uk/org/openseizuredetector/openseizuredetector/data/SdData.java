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

package uk.org.openseizuredetector.openseizuredetector.data;

import android.os.Parcel;
import android.os.Parcelable;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;

/**
 * SdData - Represents the full state of the Seizure Detector.
 * Optimised to prevent object churn during high-frequency sensor updates.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class SdData implements Parcelable {
    private static final int N_SAMPLES = 125;
    private static final int SIMPLE_SPEC_SIZE = 10;
    private static final int ACCEL_3D_SIZE = N_SAMPLES * 3;
    private static final int DEFAULT_SAMPLE_FREQ = 25;
    private static final int JSON_BUFFER_CAPACITY = 1024;
    
    // Optimised: ThreadLocal buffer for serialisation to prevent heap churn
    private static final ThreadLocal<StringBuilder> mJsonBuffer = ThreadLocal.withInitial(() -> new StringBuilder(JSON_BUFFER_CAPACITY));

    public long dataTimeMillis = 0;
    public long alarmState = 0;
    public String alarmPhrase = "";
    public String alarmCause = "";
    public String faultCause = "";
    
    public double mHR = 0;
    public double mHr = 0; // Compatibility alias
    public double mO2Sat = 0;
    public long batteryPc = 0;
    public int phoneBatteryPc = 0;
    
    // Final arrays to prevent accidental re-allocation during runtime
    public final double[] rawData = new double[N_SAMPLES];
    public final double[] rawData3D = new double[ACCEL_3D_SIZE];
    public final int[] simpleSpec = new int[SIMPLE_SPEC_SIZE];
    public int mNsamp = 0;

    public boolean watchConnected = false;
    public boolean watchAppRunning = false;
    public boolean serverOK = false;
    public boolean sshActive = false;
    public boolean webServerAlive = false;
    public boolean mPhoneIsCharging = false;
    public boolean mIsCharging = false;

    public double mAccelMagStdDev = 0;
    public double mPseizure = 0;

    // Timing and fault detection
    public float timeDiff = 0;
    public boolean mHrFrozenFaultStanding = false;

    // Heart rate alarm
    public boolean mHRAlarmActive = false;

    // Mute state
    public int mMute = 0;

    // Sample frequency
    public int mSampleFreq = DEFAULT_SAMPLE_FREQ;

    // Network/Gist synchronisation
    public String gistAck = "";

    // OSD specific fields
    public long maxVal = 0;
    public long maxFreq = 0;
    public long specPower = 0;
    public long roiPower = 0;
    public long alarmFreqMin = 0;
    public long alarmFreqMax = 0;
    public long alarmThresh = 0;
    public long alarmRatioThresh = 0;
    public long warnTime = 0;
    public long alarmTime = 0;
    public long nMin = 0;
    public long nMax = 0;
    public long analysisPeriod = 0;

    // Compatibility flags
    public boolean haveData = false;
    public boolean haveSettings = false;
    public long mDataUpdatePeriod = 0;
    public long mMutePeriod = 0;
    public long mManAlarmPeriod = 0;
    public boolean mFallActive = false;
    public long mFallThreshMin = 0;
    public long mFallThreshMax = 0;
    public long mFallWindow = 0;
    
    // Algorithm specific states
    public int fallAlgState = AlarmState.OK;
    public int hrAlgState = AlarmState.OK;
    public boolean mHRAlarmStanding = false;
    public double mFallWindowMin = 0;
    public double mFallWindowMax = 0;

    // Compat fields for legacy callers/UI
    public boolean alarmStanding = false;
    public int osdAlgState = 0;
    public int flapAlgState = 0;
    public float watchSignalStrength = 0f;
    public uk.org.openseizuredetector.openseizuredetector.utils.CircBuf watchSignalStrengthBuff = null;

    public SdData() {
        dataTimeMillis = System.currentTimeMillis();
    }

    /**
     * Resets the object state for reuse in the object pool.
     */
    public void clear() {
        dataTimeMillis = 0;
        alarmState = 0;
        alarmPhrase = "";
        alarmCause = "";
        faultCause = "";
        mHR = 0; 
        mHr = 0; 
        mO2Sat = 0;
        batteryPc = 0; 
        phoneBatteryPc = 0;
        mNsamp = 0;
        watchConnected = false;
        watchAppRunning = false;
        serverOK = false;
        sshActive = false;
        webServerAlive = false;
        mAccelMagStdDev = 0;
        mPseizure = 0;
        timeDiff = 0;
        mHrFrozenFaultStanding = false;
        mHRAlarmActive = false;
        mMute = 0;
        mSampleFreq = DEFAULT_SAMPLE_FREQ;
        gistAck = "";
        maxVal = 0;
        maxFreq = 0;
        specPower = 0;
        roiPower = 0;
        alarmFreqMin = 0;
        alarmFreqMax = 0;
        alarmThresh = 0;
        alarmRatioThresh = 0;
        warnTime = 0;
        alarmTime = 0;
        nMin = 0;
        nMax = 0;
        analysisPeriod = 0;
        haveData = false;
        haveSettings = false;
        mDataUpdatePeriod = 0;
        mMutePeriod = 0;
        mManAlarmPeriod = 0;
        mFallActive = false;
        mFallThreshMin = 0;
        mFallThreshMax = 0;
        mFallWindow = 0;
        fallAlgState = AlarmState.OK;
        hrAlgState = AlarmState.OK;
        mHRAlarmStanding = false;
        mFallWindowMin = 0;
        mFallWindowMax = 0;
        Arrays.fill(rawData, 0.0);
        Arrays.fill(rawData3D, 0.0);
        Arrays.fill(simpleSpec, 0);
    }

    /**
     * Optimised copy: Uses System.arraycopy for maximum performance.
     */
    public void copyFrom(SdData other) {
        if (other == null || other == this) return;
        this.dataTimeMillis = other.dataTimeMillis;
        this.alarmState = other.alarmState;
        this.alarmPhrase = other.alarmPhrase;
        this.alarmCause = other.alarmCause;
        this.faultCause = other.faultCause;
        this.mHR = other.mHR;
        this.mHr = other.mHr;
        this.mO2Sat = other.mO2Sat;
        this.batteryPc = other.batteryPc;
        this.phoneBatteryPc = other.phoneBatteryPc;
        this.watchConnected = other.watchConnected;
        this.watchAppRunning = other.watchAppRunning;
        this.serverOK = other.serverOK;
        this.sshActive = other.sshActive;
        this.webServerAlive = other.webServerAlive;
        this.mAccelMagStdDev = other.mAccelMagStdDev;
        this.mPseizure = other.mPseizure;
        this.timeDiff = other.timeDiff;
        this.mHrFrozenFaultStanding = other.mHrFrozenFaultStanding;
        this.mHRAlarmActive = other.mHRAlarmActive;
        this.mMute = other.mMute;
        this.mSampleFreq = other.mSampleFreq;
        this.mNsamp = other.mNsamp;

        this.maxVal = other.maxVal;
        this.maxFreq = other.maxFreq;
        this.specPower = other.specPower;
        this.roiPower = other.roiPower;
        this.alarmFreqMin = other.alarmFreqMin;
        this.alarmFreqMax = other.alarmFreqMax;
        this.alarmThresh = other.alarmThresh;
        this.alarmRatioThresh = other.alarmRatioThresh;
        this.warnTime = other.warnTime;
        this.alarmTime = other.alarmTime;
        this.nMin = other.nMin;
        this.nMax = other.nMax;
        this.analysisPeriod = other.analysisPeriod;
        this.haveData = other.haveData;
        this.haveSettings = other.haveSettings;
        this.mDataUpdatePeriod = other.mDataUpdatePeriod;
        this.mMutePeriod = other.mMutePeriod;
        this.mManAlarmPeriod = other.mManAlarmPeriod;
        this.mFallActive = other.mFallActive;
        this.mFallThreshMin = other.mFallThreshMin;
        this.mFallThreshMax = other.mFallThreshMax;
        this.mFallWindow = other.mFallWindow;
        
        this.fallAlgState = other.fallAlgState;
        this.hrAlgState = other.hrAlgState;
        this.mHRAlarmStanding = other.mHRAlarmStanding;
        this.mFallWindowMin = other.mFallWindowMin;
        this.mFallWindowMax = other.mFallWindowMax;

        System.arraycopy(other.rawData, 0, this.rawData, 0, N_SAMPLES);
        System.arraycopy(other.rawData3D, 0, this.rawData3D, 0, ACCEL_3D_SIZE);
        System.arraycopy(other.simpleSpec, 0, this.simpleSpec, 0, SIMPLE_SPEC_SIZE);
    }

    /**
     * toDatapointJSON - Fast StringBuilder serialisation to prevent heap churn.
     */
    public String toDatapointJSON() {
        StringBuilder sb = mJsonBuffer.get();
        sb.setLength(0);
        sb.append("{\"dt\":").append(dataTimeMillis)
          .append(",\"as\":").append(alarmState)
          .append(",\"hr\":").append(mHR)
          .append(",\"bp\":").append(batteryPc)
          .append(",\"ps\":").append(mPseizure)
          .append("}");
        return sb.toString();
    }

    public void fromJSON(String jsonStr) throws JSONException {
        JSONObject jo = new JSONObject(jsonStr);
        this.alarmState = jo.optLong("alarmState", 0);
        this.mHR = jo.optDouble("hr", 0);
        this.mHr = this.mHR;
        this.batteryPc = jo.optLong("batteryPc", 0);
        this.dataTimeMillis = System.currentTimeMillis();
    }

    protected SdData(Parcel in) {
        dataTimeMillis = in.readLong();
        alarmState = in.readLong();
        alarmPhrase = in.readString();
        mHR = in.readDouble();
        mNsamp = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeLong(dataTimeMillis);
        dest.writeLong(alarmState);
        dest.writeString(alarmPhrase);
        dest.writeDouble(mHR);
        dest.writeInt(mNsamp);
    }

    @Override public int describeContents() { return 0; }

    public static final Creator<SdData> CREATOR = new Creator<SdData>() {
        @Override public SdData createFromParcel(Parcel in) { return new SdData(in); }
        @Override public SdData[] newArray(int size) { return new SdData[size]; }
    };
}
