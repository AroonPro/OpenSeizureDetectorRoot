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

/**
 * Constants - Global application constants.
 * Strictly following en_GB standards and AroonPro architecture.
 */
public final class Constants {
    private Constants() {}

    public interface GLOBAL_CONSTANTS {
        int ALARMS_OFF = 6;
        int ALARMS_ON = 0;
        // OSD Architecture Fix: mAppPackageName is now handled dynamically via OsdUtil.getPackageName()
        // to support multi-module deployments (Phone/Wear/AroonPro).
    }

    public interface ACTION {
        String START_FOREGROUND_ACTION = "uk.org.openseizuredetector.startforeground";
        String STOP_FOREGROUND_ACTION = "uk.org.openseizuredetector.stopforeground";
        String BATTERY_UPDATE_ACTION = "uk.org.openseizuredetector.onBatteryUpdate";
        String CONNECTION_UPDATE_ACTION = "uk.org.openseizuredetector.onConnectionUpdate";
        
        // UI Decoupling Action Intents
        String SHOW_MAIN = "uk.org.openseizuredetector.action.SHOW_MAIN";
        String SELECT_BLE_DEVICE = "uk.org.openseizuredetector.action.SELECT_BLE_DEVICE";
        String STARTUP = "uk.org.openseizuredetector.action.STARTUP";
    }

    public interface TAGS {
        String SD_SERVICE = "SdService";
        String AWSD_SERVICE = "AWSDService";
    }

    public interface SD_SERVICE_CONSTANTS {
        short DEFAULT_SAMPLE_RATE = 25; // Hz
        short DEFAULT_SAMPLE_TIME = 10; // seconds for stable FFT
        short DEFAULT_SAMPLE_COUNT = (short) (DEFAULT_SAMPLE_RATE * DEFAULT_SAMPLE_TIME);
    }
}
