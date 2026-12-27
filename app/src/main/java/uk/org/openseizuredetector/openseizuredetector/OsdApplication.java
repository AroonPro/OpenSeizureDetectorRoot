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

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.rohitss.uceh.UCEHandler;
import uk.org.openseizuredetector.openseizuredetector.utils.OsdUtil;

/**
 * OsdApplication - Root context for OpenSeizureDetector.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public class OsdApplication extends Application {
    private static final String TAG = "OsdApplication";
    private static final String CRASH_REPORT_EMAIL = "crashreports@openseizuredetector.org.uk";
    
    private static OsdUtil sUtils;
    private static OsdApplication sInstance;

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        
        Log.i(TAG, "Forensic startup initialised.");
        
        // Root utility engine
        sUtils = new OsdUtil(this, new Handler(Looper.getMainLooper()));
        
        // Forensic theme management
        OsdUtil.applyTheme(this);

        // Global error handling
        new UCEHandler.Builder(this)
                .addCommaSeparatedEmailAddresses(CRASH_REPORT_EMAIL)
                .build();
    }

    public static Context getContext() {
        return sInstance.getApplicationContext();
    }

    public static OsdUtil getUtils() {
        return sUtils;
    }
}
