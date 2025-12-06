package com.sunmiemailprinter.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

public class PreferencesManager {

    private static final String PREFS_NAME = "email_printer_prefs";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_APP_PASSWORD = "app_password";
    private static final String KEY_SERVICE_ENABLED = "service_enabled";
    private static final String KEY_PRINT_SUBJECT = "print_subject";
    private static final String KEY_PRINT_SENDER = "print_sender";
    private static final String KEY_PRINT_DATE = "print_date";
    private static final String KEY_PRINT_BODY = "print_body";
    private static final String KEY_MAX_BODY_LENGTH = "max_body_length";
    private static final String KEY_FILTER_SENDER = "filter_sender";
    private static final String KEY_FILTER_SUBJECT = "filter_subject";

    private final SharedPreferences prefs;

    public PreferencesManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // Email credentials
    public void setEmail(String email) {
        prefs.edit().putString(KEY_EMAIL, email).apply();
    }

    public String getEmail() {
        return prefs.getString(KEY_EMAIL, "");
    }

    public void setAppPassword(String password) {
        prefs.edit().putString(KEY_APP_PASSWORD, password).apply();
    }

    public String getAppPassword() {
        return prefs.getString(KEY_APP_PASSWORD, "");
    }

    public boolean hasCredentials() {
        return !getEmail().isEmpty() && !getAppPassword().isEmpty();
    }

    // Service state
    public void setServiceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SERVICE_ENABLED, enabled).apply();
    }

    public boolean isServiceEnabled() {
        return prefs.getBoolean(KEY_SERVICE_ENABLED, false);
    }

    // Print options
    public void setPrintSubject(boolean print) {
        prefs.edit().putBoolean(KEY_PRINT_SUBJECT, print).apply();
    }

    public boolean shouldPrintSubject() {
        return prefs.getBoolean(KEY_PRINT_SUBJECT, true);
    }

    public void setPrintSender(boolean print) {
        prefs.edit().putBoolean(KEY_PRINT_SENDER, print).apply();
    }

    public boolean shouldPrintSender() {
        return prefs.getBoolean(KEY_PRINT_SENDER, true);
    }

    public void setPrintDate(boolean print) {
        prefs.edit().putBoolean(KEY_PRINT_DATE, print).apply();
    }

    public boolean shouldPrintDate() {
        return prefs.getBoolean(KEY_PRINT_DATE, true);
    }

    public void setPrintBody(boolean print) {
        prefs.edit().putBoolean(KEY_PRINT_BODY, print).apply();
    }

    public boolean shouldPrintBody() {
        return prefs.getBoolean(KEY_PRINT_BODY, true);
    }

    public void setMaxBodyLength(int length) {
        prefs.edit().putInt(KEY_MAX_BODY_LENGTH, length).apply();
    }

    public int getMaxBodyLength() {
        return prefs.getInt(KEY_MAX_BODY_LENGTH, 500); // Default 500 chars
    }

    // Filters
    public void setFilterSender(String filter) {
        prefs.edit().putString(KEY_FILTER_SENDER, filter).apply();
    }

    public String getFilterSender() {
        return prefs.getString(KEY_FILTER_SENDER, "");
    }

    public void setFilterSubject(String filter) {
        prefs.edit().putString(KEY_FILTER_SUBJECT, filter).apply();
    }

    public String getFilterSubject() {
        return prefs.getString(KEY_FILTER_SUBJECT, "");
    }

    public void clearAll() {
        prefs.edit().clear().apply();
    }
}
