package uk.org.openseizuredetector;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import uk.org.openseizuredetector.openseizuredetector.alg.SdAlgHr;
import uk.org.openseizuredetector.openseizuredetector.data.SdData;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SdAlgHrTest {
    private SdAlgHr mSdAlgHr;
    private Context mContext;

    @Before
    public void setUp() throws Exception {
        mContext = RuntimeEnvironment.getApplication();
        mSdAlgHr = new SdAlgHr(mContext);
        assertNotNull(mSdAlgHr);
    }

    @Test
    public void testProcessSdData_normalHr_noAlarm() {
        SdData sdData = new SdData();
        sdData.mHR = 70.0;
        int res = mSdAlgHr.processSdData(sdData);
        assertEquals(0, res);
    }
}
