package com.sunmiemailprinter.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.EditTextPreference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreferenceCompat;

import com.sunmiemailprinter.R;
import com.sunmiemailprinter.util.PreferencesManager;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.settings_container, new SettingsFragment())
                    .commit();
        }
        
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("Settings");
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        
        private PreferencesManager prefs;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.preferences, rootKey);
            prefs = new PreferencesManager(requireContext());
            
            setupPrintOptions();
            setupFilters();
            setupBodyLength();
        }

        private void setupPrintOptions() {
            SwitchPreferenceCompat printSubject = findPreference("print_subject");
            SwitchPreferenceCompat printSender = findPreference("print_sender");
            SwitchPreferenceCompat printDate = findPreference("print_date");
            SwitchPreferenceCompat printBody = findPreference("print_body");

            if (printSubject != null) {
                printSubject.setChecked(prefs.shouldPrintSubject());
                printSubject.setOnPreferenceChangeListener((pref, newValue) -> {
                    prefs.setPrintSubject((Boolean) newValue);
                    return true;
                });
            }

            if (printSender != null) {
                printSender.setChecked(prefs.shouldPrintSender());
                printSender.setOnPreferenceChangeListener((pref, newValue) -> {
                    prefs.setPrintSender((Boolean) newValue);
                    return true;
                });
            }

            if (printDate != null) {
                printDate.setChecked(prefs.shouldPrintDate());
                printDate.setOnPreferenceChangeListener((pref, newValue) -> {
                    prefs.setPrintDate((Boolean) newValue);
                    return true;
                });
            }

            if (printBody != null) {
                printBody.setChecked(prefs.shouldPrintBody());
                printBody.setOnPreferenceChangeListener((pref, newValue) -> {
                    prefs.setPrintBody((Boolean) newValue);
                    return true;
                });
            }
        }

        private void setupFilters() {
            EditTextPreference filterSender = findPreference("filter_sender");
            EditTextPreference filterSubject = findPreference("filter_subject");

            if (filterSender != null) {
                filterSender.setText(prefs.getFilterSender());
                filterSender.setSummary(getSummaryForFilter(prefs.getFilterSender(), "sender"));
                filterSender.setOnPreferenceChangeListener((pref, newValue) -> {
                    String value = (String) newValue;
                    prefs.setFilterSender(value);
                    filterSender.setSummary(getSummaryForFilter(value, "sender"));
                    return true;
                });
            }

            if (filterSubject != null) {
                filterSubject.setText(prefs.getFilterSubject());
                filterSubject.setSummary(getSummaryForFilter(prefs.getFilterSubject(), "subject"));
                filterSubject.setOnPreferenceChangeListener((pref, newValue) -> {
                    String value = (String) newValue;
                    prefs.setFilterSubject(value);
                    filterSubject.setSummary(getSummaryForFilter(value, "subject"));
                    return true;
                });
            }
        }

        private void setupBodyLength() {
            SeekBarPreference bodyLength = findPreference("max_body_length");
            if (bodyLength != null) {
                bodyLength.setValue(prefs.getMaxBodyLength());
                bodyLength.setMin(100);
                bodyLength.setMax(2000);
                bodyLength.setOnPreferenceChangeListener((pref, newValue) -> {
                    prefs.setMaxBodyLength((Integer) newValue);
                    return true;
                });
            }
        }

        private String getSummaryForFilter(String value, String type) {
            if (value == null || value.isEmpty()) {
                return "Print all emails (no " + type + " filter)";
            } else {
                return "Only print if " + type + " contains: " + value;
            }
        }
    }
}
