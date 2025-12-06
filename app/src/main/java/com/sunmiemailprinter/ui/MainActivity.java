package com.sunmiemailprinter.ui;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.sunmiemailprinter.R;
import com.sunmiemailprinter.service.EmailMonitorService;
import com.sunmiemailprinter.util.GmailImapClient;
import com.sunmiemailprinter.util.PreferencesManager;
import com.sunmiemailprinter.util.SunmiPrinterHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_NOTIFICATION_PERMISSION = 1001;

    private PreferencesManager prefs;
    private SunmiPrinterHelper printerHelper;
    private ExecutorService executor;

    // UI Elements
    private EditText etEmail;
    private EditText etPassword;
    private Button btnSaveCredentials;
    private Button btnTestConnection;
    private Button btnStartStop;
    private Button btnTestPrint;
    private TextView tvStatus;
    private TextView tvPrinterStatus;
    private TextView tvEmailCount;
    private View progressBar;

    // Service binding
    private EmailMonitorService monitorService;
    private boolean isServiceBound = false;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            EmailMonitorService.LocalBinder binder = (EmailMonitorService.LocalBinder) service;
            monitorService = binder.getService();
            isServiceBound = true;
            updateUI();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            monitorService = null;
            isServiceBound = false;
        }
    };

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (EmailMonitorService.ACTION_STATUS_UPDATE.equals(intent.getAction())) {
                String status = intent.getStringExtra(EmailMonitorService.EXTRA_STATUS);
                String message = intent.getStringExtra(EmailMonitorService.EXTRA_MESSAGE);
                
                runOnUiThread(() -> {
                    tvStatus.setText("Status: " + status + (message != null ? " - " + message : ""));
                    updateUI();
                });
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = new PreferencesManager(this);
        printerHelper = SunmiPrinterHelper.getInstance();
        printerHelper.init(this);
        executor = Executors.newSingleThreadExecutor();

        initViews();
        loadSavedCredentials();
        requestNotificationPermission();
    }

    private void initViews() {
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        btnSaveCredentials = findViewById(R.id.btn_save_credentials);
        btnTestConnection = findViewById(R.id.btn_test_connection);
        btnStartStop = findViewById(R.id.btn_start_stop);
        btnTestPrint = findViewById(R.id.btn_test_print);
        tvStatus = findViewById(R.id.tv_status);
        tvPrinterStatus = findViewById(R.id.tv_printer_status);
        tvEmailCount = findViewById(R.id.tv_email_count);
        progressBar = findViewById(R.id.progress_bar);

        btnSaveCredentials.setOnClickListener(v -> saveCredentials());
        btnTestConnection.setOnClickListener(v -> testConnection());
        btnStartStop.setOnClickListener(v -> toggleService());
        btnTestPrint.setOnClickListener(v -> testPrint());

        // Update printer status
        updatePrinterStatus();
    }

    private void loadSavedCredentials() {
        etEmail.setText(prefs.getEmail());
        String password = prefs.getAppPassword();
        if (!password.isEmpty()) {
            etPassword.setText("••••••••••••••••"); // Masked
            etPassword.setTag(password); // Store actual password in tag
        }
    }

    private void saveCredentials() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        
        // If password shows masked value, use the stored one
        if (password.equals("••••••••••••••••") && etPassword.getTag() != null) {
            password = (String) etPassword.getTag();
        }

        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            return;
        }

        if (!email.contains("@gmail.com") && !email.contains("@googlemail.com")) {
            etEmail.setError("Must be a Gmail address");
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("App password is required");
            return;
        }

        // Remove spaces from app password
        password = password.replace(" ", "");

        if (password.length() != 16) {
            etPassword.setError("App password should be 16 characters");
            return;
        }

        prefs.setEmail(email);
        prefs.setAppPassword(password);
        
        Toast.makeText(this, "Credentials saved", Toast.LENGTH_SHORT).show();
        updateUI();
    }

    private void testConnection() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        
        if (password.equals("••••••••••••••••") && etPassword.getTag() != null) {
            password = (String) etPassword.getTag();
        }

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter email and app password first", Toast.LENGTH_SHORT).show();
            return;
        }

        final String finalPassword = password.replace(" ", "");
        
        showProgress(true);
        tvStatus.setText("Testing connection...");

        executor.execute(() -> {
            boolean success = GmailImapClient.testConnection(email, finalPassword);
            
            runOnUiThread(() -> {
                showProgress(false);
                if (success) {
                    tvStatus.setText("Connection successful!");
                    Toast.makeText(this, "Connection successful!", Toast.LENGTH_SHORT).show();
                } else {
                    tvStatus.setText("Connection failed");
                    showConnectionErrorDialog();
                }
            });
        });
    }

    private void showConnectionErrorDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Connection Failed")
                .setMessage("Could not connect to Gmail. Please check:\n\n" +
                        "1. Your email address is correct\n" +
                        "2. You're using an App Password (not your regular password)\n" +
                        "3. IMAP is enabled in Gmail settings\n" +
                        "4. 2-Step Verification is enabled on your Google account\n\n" +
                        "To create an App Password:\n" +
                        "1. Go to Google Account > Security\n" +
                        "2. Enable 2-Step Verification\n" +
                        "3. Go to App Passwords\n" +
                        "4. Create a new app password for 'Mail'")
                .setPositiveButton("OK", null)
                .show();
    }

    private void toggleService() {
        if (!prefs.hasCredentials()) {
            Toast.makeText(this, "Please save your credentials first", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!printerHelper.isPrinterReady()) {
            Toast.makeText(this, "Printer not ready: " + printerHelper.getPrinterStatus(), Toast.LENGTH_LONG).show();
            return;
        }

        Intent serviceIntent = new Intent(this, EmailMonitorService.class);
        
        if (isServiceRunning()) {
            // Stop service
            serviceIntent.setAction(EmailMonitorService.ACTION_STOP);
            startService(serviceIntent);
            prefs.setServiceEnabled(false);
            tvStatus.setText("Stopping...");
        } else {
            // Start service
            serviceIntent.setAction(EmailMonitorService.ACTION_START);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            prefs.setServiceEnabled(true);
            tvStatus.setText("Starting...");
        }

        // Update UI after a short delay
        btnStartStop.postDelayed(this::updateUI, 500);
    }

    private void testPrint() {
        printerHelper.printTestPage(new SunmiPrinterHelper.PrintCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> 
                    Toast.makeText(MainActivity.this, "Test print successful!", Toast.LENGTH_SHORT).show()
                );
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() ->
                    Toast.makeText(MainActivity.this, "Print error: " + message, Toast.LENGTH_LONG).show()
                );
            }
        });
    }

    private void updatePrinterStatus() {
        String status = printerHelper.getPrinterStatus();
        tvPrinterStatus.setText("Printer: " + status);
        
        boolean isReady = printerHelper.isPrinterReady();
        tvPrinterStatus.setTextColor(getColor(isReady ? android.R.color.holo_green_dark : android.R.color.holo_red_dark));
    }

    private void updateUI() {
        boolean hasCredentials = prefs.hasCredentials();
        boolean isRunning = isServiceRunning();
        
        btnTestConnection.setEnabled(hasCredentials);
        btnStartStop.setEnabled(hasCredentials && printerHelper.isPrinterReady());
        btnStartStop.setText(isRunning ? "Stop Monitoring" : "Start Monitoring");
        
        if (isServiceBound && monitorService != null) {
            tvStatus.setText("Status: " + monitorService.getCurrentStatus());
            tvEmailCount.setText("Emails printed: " + monitorService.getEmailsPrintedCount());
        } else if (!isRunning) {
            tvStatus.setText("Status: Stopped");
        }
        
        updatePrinterStatus();
    }

    private boolean isServiceRunning() {
        return isServiceBound && monitorService != null && monitorService.isMonitoring();
    }

    private void showProgress(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        btnTestConnection.setEnabled(!show);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 
                        REQUEST_NOTIFICATION_PERMISSION);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Notification permission is required for the service to run properly", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onStart() {
        super.onStart();
        
        // Bind to service if running
        Intent intent = new Intent(this, EmailMonitorService.class);
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        
        // Register for status updates
        LocalBroadcastManager.getInstance(this).registerReceiver(
                statusReceiver, 
                new IntentFilter(EmailMonitorService.ACTION_STATUS_UPDATE)
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
    }

    @Override
    protected void onStop() {
        super.onStop();
        
        if (isServiceBound) {
            unbindService(serviceConnection);
            isServiceBound = false;
        }
        
        LocalBroadcastManager.getInstance(this).unregisterReceiver(statusReceiver);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
