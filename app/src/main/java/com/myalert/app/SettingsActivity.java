package com.myalert.app;

import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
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

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

public class SettingsActivity extends AppCompatActivity {

    // Google Official Test Rewarded Ad Unit ID (replace with your real ID before Play Store release)
    private static final String REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917";

    private SharedPreferences prefs;
    private RewardedAd rewardedAd;
    private TextView tvRewardStatus;
    private Button btnWatchAd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(PaymentListenerService.PREFS_NAME, MODE_PRIVATE);

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        Spinner spinner = findViewById(R.id.spinnerLanguage);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, LanguageHelper.NAMES);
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

        // Dynamic Version Number
        TextView tvVersion = findViewById(R.id.tvVersion);
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            tvVersion.setText("Version " + pInfo.versionName);
        } catch (Exception e) {
            tvVersion.setText("Version 1.0");
        }

        // Privacy Policy Dialog
        Button btnPrivacy = findViewById(R.id.btnPrivacyPolicy);
        btnPrivacy.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Privacy Policy")
                .setMessage("VoiceAlert by SS DEVELOPER reads incoming UPI payment notifications locally on your device solely to announce received payment amounts and display your local history.\n\n"
                        + "• We do not collect, upload, or share your bank details, personal messages, or transaction history on any server.\n"
                        + "• All payment history stays inside your phone and can be cleared anytime.\n"
                        + "• Google AdMob is used only when you choose to watch a rewarded ad.")
                .setPositiveButton("Close", null)
                .show());

        // Google AdMob Rewarded Ad Setup
        tvRewardStatus = findViewById(R.id.tvRewardStatus);
        btnWatchAd = findViewById(R.id.btnWatchAd);
        updateRewardText();

        MobileAds.initialize(this, status -> loadRewardedAd());

        btnWatchAd.setOnClickListener(v -> {
            if (rewardedAd != null) {
                rewardedAd.show(this, rewardItem -> {
                    int count = prefs.getInt("rewards_earned", 0) + 1;
                    prefs.edit().putInt("rewards_earned", count).apply();
                    updateRewardText();
                    Toast.makeText(this, "Reward granted! Thank you for supporting SS DEVELOPER.", Toast.LENGTH_LONG).show();
                });
            } else {
                Toast.makeText(this, "Ad is loading, please try again in a few seconds.", Toast.LENGTH_SHORT).show();
                loadRewardedAd();
            }
        });
    }

    private void updateRewardText() {
        int count = prefs.getInt("rewards_earned", 0);
        if (count > 0) {
            tvRewardStatus.setText("Rewards granted: " + count + " — Thank you!");
        } else {
            tvRewardStatus.setText("Watch a short ad to support us");
        }
    }

    private void loadRewardedAd() {
        btnWatchAd.setText("Loading Ad...");
        AdRequest adRequest = new AdRequest.Builder().build();
        RewardedAd.load(this, REWARDED_AD_UNIT_ID, adRequest, new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewardedAd = ad;
                btnWatchAd.setText("Watch Ad (Get Reward)");
                rewardedAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdDismissedFullScreenContent() {
                        rewardedAd = null;
                        loadRewardedAd();
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        rewardedAd = null;
                        loadRewardedAd();
                    }
                });
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                rewardedAd = null;
                btnWatchAd.setText("Ad Unavailable (Tap to Retry)");
            }
        });
    }

    private void bindAppSwitch(int viewId, String appName) {
        SwitchCompat sw = findViewById(viewId);
        String key = "app_" + appName;
        sw.setChecked(prefs.getBoolean(key, true));
        sw.setOnCheckedChangeListener((btn, isChecked) ->
                prefs.edit().putBoolean(key, isChecked).apply());
    }
}
