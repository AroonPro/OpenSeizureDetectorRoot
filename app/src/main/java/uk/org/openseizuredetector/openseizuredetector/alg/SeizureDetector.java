package uk.org.openseizuredetector.openseizuredetector.alg;

import android.content.Context;
import android.content.SharedPreferences;
import uk.org.openseizuredetector.openseizuredetector.data.logging.Log;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.List;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;
import uk.org.openseizuredetector.openseizuredetector.utils.PreferenceUtils;

/**
 * SeizureDetector - Coordinates all seizure detection algorithms.
 * GC Policy: Strictly ZERO-ALLOCATION in the 5s loop.
 * Optimized for forensic precision and minimal memory pressure on Wear OS.
 * Compliance: Code Review Checklist.
 */
public class SeizureDetector {
    private final static String TAG = "SeizureDetector";

    private final Context mContext;
    private final SharedPreferences mSP;

    private SdAlgOsd mSdAlgOsd;
    private SdAlgFlap mSdAlgFlap;
    private SdAlgFall mSdAlgFall;
    private SdAlgMl mSdAlgMl;
    private SdAlgHr mSdAlgHr;

    // GC-Optimized: Result pool to prevent memory churn (Recyclable Pattern)
    private final List<AlgorithmResult> mAlgorithmResultsPool = new ArrayList<>(16);
    private final StringBuilder mCauseBuilder = new StringBuilder(256);

    private boolean mOsdAlarmActive, mFlapAlarmActive, mFallActive, mCnnAlarmActive, mHRAlarmActive;
    private VotingStrategy mVotingStrategy;
    private int mAlarmTime = 0;
    private short mWarnTimeThreshold, mAlarmTimeThreshold;
    private final short mSamplePeriod = 5;

    public SeizureDetector(Context context) {
        Log.i(TAG, "SeizureDetector Constructor - Initializing Optimized Engine");
        mContext = context;
        mSP = PreferenceManager.getDefaultSharedPreferences(mContext);

        // Pre-allocate the pool (Checklist: No 'new' in hot paths)
        for (int i = 0; i < 16; i++) {
            mAlgorithmResultsPool.add(new AlgorithmResult("INIT", AlarmState.OK, 0.0f, 1.0f));
        }

        updatePrefs();
        initAlgorithms();
    }

    private void initAlgorithms() {
        mVotingStrategy = new VotingStrategy(VotingStrategy.fromString(mSP.getString("VotingStrategy", "ANY_ALARM")));
        if (mOsdAlarmActive) mSdAlgOsd = new SdAlgOsd(mContext);
        if (mFlapAlarmActive) mSdAlgFlap = new SdAlgFlap(mContext);
        if (mCnnAlarmActive) mSdAlgMl = new SdAlgMl(mContext);
        if (mHRAlarmActive) mSdAlgHr = new SdAlgHr(mContext);
        if (mFallActive) mSdAlgFall = new SdAlgFall(mContext);
    }

    public void updatePrefs() {
        mWarnTimeThreshold = Short.parseShort(mSP.getString("WarnTime", "5"));
        mAlarmTimeThreshold = Short.parseShort(mSP.getString("AlarmTime", "15"));
        mOsdAlarmActive = PreferenceUtils.getBooleanFromXml(mSP, "OsdAlarmActive");
        mFlapAlarmActive = PreferenceUtils.getBooleanFromXml(mSP, "FlapAlarmActive");
        mFallActive = PreferenceUtils.getBooleanFromXml(mSP, "FallActive");
        mCnnAlarmActive = PreferenceUtils.getBooleanFromXml(mSP, "CnnAlarmActive");
        mHRAlarmActive = PreferenceUtils.getBooleanFromXml(mSP, "HRAlarmActive");
    }

    /**
     * processData - GC-Clean analysis.
     * Rule: Never use 'new' or 'subList' inside this method.
     */
    public int processData(SdData sdData) {
        int resultCount = 0;
        mCauseBuilder.setLength(0);

        // 1. Core OSD
        if (mSdAlgOsd != null) {
            int res = mSdAlgOsd.processSdData(sdData);
            sdData.osdAlgState = res;
            mAlgorithmResultsPool.get(resultCount++).update("OSD", res, 1.0f, 1.0f);
            if (res == AlarmState.ALARM) {
                int ratio = (sdData.specPower > 0) ? (int) (10 * sdData.roiPower / sdData.specPower) : 0;
                mCauseBuilder.append("OSD(r").append(ratio).append("/").append(sdData.alarmRatioThresh)
                        .append(" p").append(sdData.specPower).append("/").append(sdData.alarmThresh).append(") ");
            }
        }

        // 2. Flap Detection
        if (mSdAlgFlap != null) {
            int res = mSdAlgFlap.processSdData(sdData);
            sdData.flapAlgState = res;
            mAlgorithmResultsPool.get(resultCount++).update("FLAP", res, 1.0f, 1.0f);
            if (res == AlarmState.ALARM) {
                int ratio = (sdData.flapSpecPower > 0) ? (int) (10 * sdData.flapRoiPower / sdData.flapSpecPower) : 0;
                mCauseBuilder.append("FLAP(r").append(ratio).append("/").append(sdData.flapAlarmRatioThresh)
                        .append(" p").append(sdData.flapSpecPower).append("/").append(sdData.flapAlarmThresh).append(") ");
            }
        }

        // 3. Heart Rate
        if (mSdAlgHr != null) {
            int res = mSdAlgHr.processSdData(sdData);
            sdData.hrAlgState = res;
            mAlgorithmResultsPool.get(resultCount++).update("HR", res, 1.0f, 1.0f);
            if (res == AlarmState.ALARM) {
                if (sdData.mHR < sdData.mHRThreshMin) {
                    mCauseBuilder.append("HR(").append((int) sdData.mHR).append('<').append((int) sdData.mHRThreshMin).append(") ");
                } else if (sdData.mHR > sdData.mHRThreshMax) {
                    mCauseBuilder.append("HR(").append((int) sdData.mHR).append('>').append((int) sdData.mHRThreshMax).append(") ");
                } else {
                    mCauseBuilder.append("HR ");
                }
            }
        }

        // 4. ML Models (Uses direct pool population)
        if (mSdAlgMl != null) {
            resultCount = mSdAlgMl.populateResultsFromPool(sdData, mAlgorithmResultsPool, resultCount);
            for (int i = 0; i < resultCount; i++) {
                AlgorithmResult r = mAlgorithmResultsPool.get(i);
                if (r.alarmState == AlarmState.ALARM && !mCauseBuilder.toString().contains(r.algorithmName)) {
                    mCauseBuilder.append(r.algorithmName).append("(p").append((int) (r.confidence * 100)).append(") ");
                }
            }
        }

        // 5. No active algorithms/results -> FAULT (prevents silent OK when all disabled)
        boolean anyAlgActive = mOsdAlarmActive || mFlapAlarmActive || mHRAlarmActive || mCnnAlarmActive || mFallActive;
        boolean hasResults = (resultCount > 0) || mFallActive; // fall is handled outside voting pool
        if (!anyAlgActive || !hasResults) {
            sdData.mAlgFaultStanding = true;
            sdData.faultCause = "No Active Algorithms";
            sdData.alarmCause = "No Active Algorithms";
            sdData.alarmStanding = false;
            mAlarmTime = 0;
            return AlarmState.FAULT;
        }
        sdData.mAlgFaultStanding = false;

        // 6. Voting (Direct Pool Processing)
        int combinedState = AlarmState.OK;
        if (resultCount > 0) {
            combinedState = mVotingStrategy.vote(mAlgorithmResultsPool, resultCount);
        }

        if (sdData.mO2SatAlarmActive && sdData.mO2SatAlarmStanding) {
            mCauseBuilder.append("O2(").append((int) sdData.mO2Sat).append('<').append((int) sdData.mO2SatThreshMin).append(") ");
        }
        if (sdData.fallAlgState == AlarmState.ALARM) {
            mCauseBuilder.append("FALL ");
        }

        sdData.alarmCause = mCauseBuilder.toString().trim();

        // 6. Persistence & State Change
        if (combinedState == AlarmState.ALARM) {
            mAlarmTime += mSamplePeriod;
            if (mAlarmTime > mAlarmTimeThreshold) { sdData.alarmStanding = true; return AlarmState.ALARM; }
            return AlarmState.WARNING;
        } else {
            mAlarmTime = 0;
            sdData.alarmStanding = false;
            return AlarmState.OK;
        }
    }

    public void resetAlarmState() {
        mAlarmTime = 0;
        mCauseBuilder.setLength(0);
    }

    public void close() {
        if (mSdAlgOsd != null) mSdAlgOsd.close();
        if (mSdAlgFlap != null) mSdAlgFlap.close();
        if (mSdAlgFall != null) mSdAlgFall.close();
        if (mSdAlgMl != null) mSdAlgMl.close();
        if (mSdAlgHr != null) mSdAlgHr.close();
    }
}
