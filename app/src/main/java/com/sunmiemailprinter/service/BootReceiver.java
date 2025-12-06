package com.sunmiemailprinter.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.sunmiemailprinter.util.PreferencesManager;

public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || 
            "android.intent.action.QUICKBOOT_POWERON".equals(action)) {
            
            Log.d(TAG, "Boot completed, checking if service should start");
            
            PreferencesManager prefs = new PreferencesManager(context);
            
            // Only start if user had service enabled and has credentials
            if (prefs.isServiceEnabled() && prefs.hasCredentials()) {
                Log.d(TAG, "Starting email monitor service after boot");
                
                Intent serviceIntent = new Intent(context, EmailMonitorService.class);
                serviceIntent.setAction(EmailMonitorService.ACTION_START);
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent);
                } else {
                    context.startService(serviceIntent);
                }
            } else {
                Log.d(TAG, "Service not enabled or no credentials, skipping auto-start");
            }
        }
    }
}
