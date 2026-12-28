package uk.org.openseizuredetector.openseizuredetector;

import android.content.Context;
import android.util.Log;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import org.json.JSONObject;

/**
 * ProvisioningManager - Handles the request to create a secure Cloudflare interface 
 * for the user based on their User ID on openseizuredetector.uk.org via the SSH reverse tunnel.
 */
public class ProvisioningManager {
    private static final String TAG = "ProvisioningMgr";
    
    // Configure in local-secrets.env / local build config (do not hardcode). Example:
    // OSD_PROVISIONING_WEBHOOK_URL=https://<homeassistant-host>/api/webhook/<id>
    private static final String PROVISIONING_WEBHOOK_URL = "";

    /**
     * Sends a provisioning request to the configured server webhook.
     * @param context App context
     * @param userId OSD user ID
     * @param remotePort The unique port assigned for the reverse tunnel
     */
    public static void requestInterface(Context context, String userId, int remotePort) {
        // We still detect IPv6 for logging/admin purposes, but it's not used for DNS.
        String ipv6 = IPv6Manager.getPublicIPv6();

        try {
            JSONObject json = new JSONObject();
            json.put("user_id", userId);
            json.put("remote_port", remotePort);
            json.put("watch_ipv6", ipv6);

            String url = PROVISIONING_WEBHOOK_URL;
            if (url == null || url.isEmpty()) {
                Log.w(TAG, "Provisioning webhook URL not configured; skipping request.");
                return;
            }
            
            Log.i(TAG, "Sending provisioning request for User ID: " + userId + " on port: " + remotePort);
            
            JsonObjectRequest request = new JsonObjectRequest(Request.Method.POST, url, json,
                response -> Log.i(TAG, "Provisioning request successful: " + response.toString()),
                error -> Log.e(TAG, "Provisioning request failed: " + error.toString())
            );
            
            Volley.newRequestQueue(context).add(request);
        } catch (Exception e) {
            Log.e(TAG, "Provisioning Error: " + e.getMessage());
        }
    }
}
