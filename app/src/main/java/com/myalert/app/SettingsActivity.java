package com.myalert.app;

import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class SettingsActivity extends AppCompatActivity {

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(PaymentListenerService.PREFS_NAME, MODE_PRIVATE);

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        Spinner spinner = findViewById(R.id.spinnerLanguage);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_dropdown_item, LanguageHelper.NAMES) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) {
                    TextView tv = (TextView) v;
                    tv.setTextColor(Color.WHITE);
                    tv.setTextSize(15f);
                }
                return v;
            }

            @Override
            public View getDropDownView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getDropDownView(position, convertView, parent);
                if (v instanceof TextView) {
                    TextView tv = (TextView) v;
                    tv.setTextColor(Color.WHITE);
                    tv.setBackgroundColor(Color.parseColor("#162438"));
                    tv.setTextSize(15f);
                    tv.setPadding(36, 28, 36, 28);
                }
                return v;
            }
        };
        spinner.setAdapter(adapter);

        String savedLang = prefs.getString("lang", "hi");
        for (int i = 0; i < LanguageHelper.CODES.length; i++) {
            if (LanguageHelper.CODES[i].equals(savedLang)) {
                spinner.setSelection(i);
                break;
            }
        }

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.edit().putString("lang", LanguageHelper.CODES[position]).apply();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        bindAppSwitch(R.id.swPhonePe, "PhonePe");
        bindAppSwitch(R.id.swGPay, "Google Pay");
        bindAppSwitch(R.id.swPaytm, "Paytm");
        bindAppSwitch(R.id.swBhim, "BHIM");
        bindAppSwitch(R.id.swNavi, "Navi");

        Button btnClear = findViewById(R.id.btnClearHistory);
        btnClear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Clear History?")
                .setMessage("All saved payment records will be deleted.")
                .setPositiveButton("Clear", (d, w) -> {
                    new DatabaseHelper(this).clearAll();
                    Toast.makeText(this, "History cleared!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show());

        TextView tvVersion = findViewById(R.id.tvVersion);
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            tvVersion.setText("Version " + pInfo.versionName);
        } catch (Exception e) {
            tvVersion.setText("Version 1.0");
        }

        Button btnPrivacy = findViewById(R.id.btnPrivacyPolicy);
        btnPrivacy.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Privacy Policy")
                .setMessage("VoiceAlert by SS DEVELOPER reads incoming UPI payment notifications locally on your device solely to announce received payment amounts and display your local history.\n\n"
                        + "• We do not collect, upload, or share your bank details, personal messages, or transaction history on any server.\n"
                        + "• All payment history stays inside your phone and can be cleared anytime.\n"
                        + "• Google AdMob is used only when you choose to watch a rewarded ad.")
                .setPositiveButton("Close", null)
                .show());
    }

    private void bindAppSwitch(int viewId, String appName) {
        SwitchCompat sw = findViewById(viewId);
        String key = "app_" + appName;
        sw.setChecked(prefs.getBoolean(key, true));
        sw.setOnCheckedChangeListener((btn, isChecked) ->
                prefs.edit().putBoolean(key, isChecked).apply());
    }
}
