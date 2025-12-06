package com.sunmiemailprinter.service;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.sunmiemailprinter.EmailPrinterApp;
import com.sunmiemailprinter.R;
import com.sunmiemailprinter.model.Email;
import com.sunmiemailprinter.ui.MainActivity;
import com.sunmiemailprinter.util.GmailImapClient;
import com.sunmiemailprinter.util.PreferencesManager;
import com.sunmiemailprinter.util.SunmiPrinterHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class EmailMonitorService extends Service implements GmailImapClient.EmailListener {

    private static final String TAG = "EmailMonitorService";
    private static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_START = "com.sunmiemailprinter.action.START";
    public static final String ACTION_STOP = "com.sunmiemailprinter.action.STOP";
    public static final String ACTION_STATUS_UPDATE = "com.sunmiemailprinter.action.STATUS_UPDATE";
    
    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_MESSAGE = "message";

    private final IBinder binder = new LocalBinder();
    private ExecutorService executorService;
    private GmailImapClient imapClient;
    private PreferencesManager prefs;
    private SunmiPrinterHelper printerHelper;
    private Handler mainHandler;
    private AtomicBoolean isRunning = new AtomicBoolean(false);
    
    private String currentStatus = "Stopped";
    private int emailsPrintedCount = 0;

    public class LocalBinder extends Binder {
        public EmailMonitorService getService() {
            return EmailMonitorService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service created");
        
        prefs = new PreferencesManager(this);
        printerHelper = SunmiPrinterHelper.getInstance();
        printerHelper.init(this);
        mainHandler = new Handler(Looper.getMainLooper());
        executorService = Executors.newSingleThreadExecutor();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_STOP.equals(action)) {
                stopMonitoring();
                return START_NOT_STICKY;
            }
        }
        
        // Start as foreground service
        startForeground(NOTIFICATION_ID, createNotification("Starting..."));
        
        if (!isRunning.get()) {
            startMonitoring();
        }
        
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    private void startMonitoring() {
        if (!prefs.hasCredentials()) {
            updateStatus("No credentials configured");
            stopSelf();
            return;
        }

        isRunning.set(true);
        updateStatus("Connecting...");

        executorService.execute(() -> {
            try {
                // Create IMAP client
                imapClient = new GmailImapClient(prefs.getEmail(), prefs.getAppPassword());
                imapClient.setListener(this);
                
                // Connect
                imapClient.connect();
                
                // Start IDLE monitoring (this blocks)
                imapClient.startIdleMonitoring();
                
            } catch (Exception e) {
                Log.e(TAG, "Error in email monitoring", e);
                mainHandler.post(() -> {
                    updateStatus("Error: " + e.getMessage());
                    broadcastStatus("error", e.getMessage());
                });
            } finally {
                isRunning.set(false);
            }
        });
    }

    private void stopMonitoring() {
        Log.d(TAG, "Stopping monitoring");
        
        isRunning.set(false);
        
        if (imapClient != null) {
            imapClient.stop();
            imapClient.disconnect();
            imapClient = null;
        }
        
        updateStatus("Stopped");
        prefs.setServiceEnabled(false);
        
        stopForeground(true);
        stopSelf();
    }

    // GmailImapClient.EmailListener implementation
    
    @Override
    public void onNewEmail(Email email) {
        Log.d(TAG, "New email received: " + email.getSubject());
        
        // Check filters
        if (!shouldPrintEmail(email)) {
            Log.d(TAG, "Email filtered out, not printing");
            return;
        }
        
        // Print the email
        mainHandler.post(() -> {
            printerHelper.printEmail(email, prefs, new SunmiPrinterHelper.PrintCallback() {
                @Override
                public void onSuccess() {
                    emailsPrintedCount++;
                    updateNotification("Monitoring - " + emailsPrintedCount + " emails printed");
                    broadcastStatus("printed", "Printed: " + email.getSubject());
                    Log.d(TAG, "Email printed successfully");
                }

                @Override
                public void onError(String message) {
                    Log.e(TAG, "Print error: " + message);
                    broadcastStatus("print_error", message);
                }
            });
        });
    }

    @Override
    public void onConnected() {
        mainHandler.post(() -> {
            updateStatus("Monitoring");
            updateNotification("Monitoring for new emails...");
            broadcastStatus("connected", "Connected to Gmail");
        });
    }

    @Override
    public void onConnectionLost(String reason) {
        mainHandler.post(() -> {
            updateStatus("Disconnected: " + reason);
            broadcastStatus("disconnected", reason);
        });
    }

    @Override
    public void onError(String error) {
        mainHandler.post(() -> {
            updateStatus("Error: " + error);
            broadcastStatus("error", error);
        });
    }

    /**
     * Check if email passes the configured filters
     */
    private boolean shouldPrintEmail(Email email) {
        String senderFilter = prefs.getFilterSender();
        String subjectFilter = prefs.getFilterSubject();
        
        // Check sender filter
        if (!senderFilter.isEmpty()) {
            String from = email.getFrom();
            if (from == null || !from.toLowerCase().contains(senderFilter.toLowerCase())) {
                return false;
            }
        }
        
        // Check subject filter
        if (!subjectFilter.isEmpty()) {
            String subject = email.getSubject();
            if (subject == null || !subject.toLowerCase().contains(subjectFilter.toLowerCase())) {
                return false;
            }
        }
        
        return true;
    }

    private Notification createNotification(String text) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, notificationIntent, 
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        Intent stopIntent = new Intent(this, EmailMonitorService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 0, stopIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        return new NotificationCompat.Builder(this, EmailPrinterApp.CHANNEL_ID)
                .setContentTitle("Email Printer")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_email)
                .setContentIntent(pendingIntent)
                .addAction(R.drawable.ic_stop, "Stop", stopPendingIntent)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String text) {
        android.app.NotificationManager nm = 
                (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, createNotification(text));
        }
    }

    private void updateStatus(String status) {
        this.currentStatus = status;
        updateNotification(status);
    }

    private void broadcastStatus(String status, String message) {
        Intent intent = new Intent(ACTION_STATUS_UPDATE);
        intent.putExtra(EXTRA_STATUS, status);
        intent.putExtra(EXTRA_MESSAGE, message);
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent);
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public int getEmailsPrintedCount() {
        return emailsPrintedCount;
    }

    public boolean isMonitoring() {
        return isRunning.get();
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "Service destroyed");
        
        if (imapClient != null) {
            imapClient.stop();
            imapClient.disconnect();
        }
        
        if (executorService != null) {
            executorService.shutdownNow();
        }
        
        isRunning.set(false);
        super.onDestroy();
    }
}
