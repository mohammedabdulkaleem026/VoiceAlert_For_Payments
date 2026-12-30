package com.myalert.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    private static final String REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917";

    private static final int FILTER_TODAY = 0;
    private static final int FILTER_WEEK = 1;
    private static final int FILTER_MONTH = 2;

    private static final int COLOR_MINT = Color.parseColor("#00E676");
    private static final int COLOR_GRAY = Color.parseColor("#8FA3BF");
    private static final int COLOR_NAV_BG = Color.parseColor("#101C2C");
    private static final int COLOR_CARD_BG = Color.parseColor("#162438");
    private static final int COLOR_CARD_BORDER = Color.parseColor("#243852");

    private DatabaseHelper db;
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    private RewardedAd rewardedAd;
    private boolean isUpdatingSwitch = false;
    private boolean rewardEarnedThisAd = false;
    private int currentFilter = FILTER_TODAY;

    private TextView tvHeaderSubtitle, tvStatus, tvRecentTitle, tvTodayTotal, tvWeekTotal, tvMonthTotal, tvHistoryTitle;
    private TextView tabHomeText, tabHistoryText;
    private ImageView tabHomeIcon, tabHistoryIcon, ivServiceBell;
    private View tabHomeIndicator, tabHistoryIndicator;
    private SwitchCompat switchEnabled;
    private LinearLayout homeContainer, historyContainer, homeListContainer, historyListContainer;
    private MaterialCardView cardToday, cardWeek, cardMonth;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshDashboard();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new DatabaseHelper(this);
        prefs = getSharedPreferences(PaymentListenerService.PREFS_NAME, MODE_PRIVATE);
        tts = new TextToSpeech(this, this);

        MobileAds.initialize(this, status -> loadRewardedAd());

        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle);
        tvStatus = findViewById(R.id.tvStatus);
        ivServiceBell = findViewById(R.id.ivServiceBell);
        tvRecentTitle = findViewById(R.id.tvRecentTitle);
        tvTodayTotal = findViewById(R.id.tvTodayTotal);
        tvWeekTotal = findViewById(R.id.tvWeekTotal);
        tvMonthTotal = findViewById(R.id.tvMonthTotal);
        tvHistoryTitle = findViewById(R.id.tvHistoryTitle);
        switchEnabled = findViewById(R.id.switchEnabled);

        homeContainer = findViewById(R.id.homeContainer);
        historyContainer = findViewById(R.id.historyContainer);
        homeListContainer = findViewById(R.id.homeListContainer);
        historyListContainer = findViewById(R.id.historyListContainer);

        cardToday = findViewById(R.id.cardToday);
        cardWeek = findViewById(R.id.cardWeek);
        cardMonth = findViewById(R.id.cardMonth);

        tabHomeText = findViewById(R.id.tabHomeText);
        tabHistoryText = findViewById(R.id.tabHistoryText);
        tabHomeIcon = findViewById(R.id.tabHomeIcon);
        tabHistoryIcon = findViewById(R.id.tabHistoryIcon);
        tabHomeIndicator = findViewById(R.id.tabHomeIndicator);
        tabHistoryIndicator = findViewById(R.id.tabHistoryIndicator);

        LinearLayout tabHome = findViewById(R.id.tabHome);
        LinearLayout tabHistory = findViewById(R.id.tabHistory);
        LinearLayout tabSettings = findViewById(R.id.tabSettings);

        Button btnNotifPermission = findViewById(R.id.btnNotifPermission);
        Button btnBattery = findViewById(R.id.btnBattery);
        Button btnTestVoice = findViewById(R.id.btnTestVoice);

        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        }

        tabHome.setOnClickListener(v -> showTab(false));
        tabHistory.setOnClickListener(v -> showTab(true));
        tabSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        cardToday.setOnClickListener(v -> {
            currentFilter = FILTER_TODAY;
            refreshHistoryTab();
        });
        cardWeek.setOnClickListener(v -> {
            currentFilter = FILTER_WEEK;
            refreshHistoryTab();
        });
        cardMonth.setOnClickListener(v -> {
            currentFilter = FILTER_MONTH;
            refreshHistoryTab();
        });

        setSwitchProgrammatically(MidnightOffReceiver.isEnabledForToday(this));

        switchEnabled.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isUpdatingSwitch) return;
            if (isChecked) {
                setSwitchProgrammatically(false);
                showWatchAdPopup();
            } else {
                MidnightOffReceiver.disableService(this);
                updateStatusText();
            }
        });

        btnNotifPermission.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            Toast.makeText(this, "Enable VoiceAlert Payment Listener", Toast.LENGTH_LONG).show();
        });

        btnBattery.setOnClickListener(v -> requestBatteryOptimizationExemption());

        btnTestVoice.setOnClickListener(v -> {
            if (!ttsReady) {
                Toast.makeText(this, "Voice engine loading, try again...", Toast.LENGTH_SHORT).show();
                return;
            }
            String lang = prefs.getString("lang", "hi");
            String msg = LanguageHelper.buildMessage(lang, "PhonePe", 500);
            tts.setLanguage(LanguageHelper.getLocale(lang));
            tts.setSpeechRate(0.95f);
            tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "test_voice");
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        });
    }

    private void replayPaymentVoice(String appName, double amount) {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, "Voice engine loading, try again...", Toast.LENGTH_SHORT).show();
            return;
        }
        String lang = prefs.getString("lang", "hi");
        String msg = LanguageHelper.buildMessage(lang, appName, amount);
        tts.setLanguage(LanguageHelper.getLocale(lang));
        tts.setSpeechRate(0.95f);
        tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "replay_" + System.currentTimeMillis());
        Toast.makeText(this, "Replaying: " + msg, Toast.LENGTH_SHORT).show();
    }

    private void showTab(boolean showHistory) {
        if (showHistory) {
            homeContainer.setVisibility(View.GONE);
            historyContainer.setVisibility(View.VISIBLE);
            tvHeaderSubtitle.setText("Payment History");

            tabHomeText.setTextColor(COLOR_GRAY);
            tabHomeIcon.setColorFilter(COLOR_GRAY);
            tabHomeIndicator.setBackgroundColor(COLOR_NAV_BG);
            tabHistoryText.setTextColor(COLOR_MINT);
            tabHistoryIcon.setColorFilter(COLOR_MINT);
            tabHistoryIndicator.setBackgroundColor(COLOR_MINT);
            refreshHistoryTab();
        } else {
            historyContainer.setVisibility(View.GONE);
            homeContainer.setVisibility(View.VISIBLE);
            tvHeaderSubtitle.setText("UPI Soundbox");

            tabHomeText.setTextColor(COLOR_MINT);
            tabHomeIcon.setColorFilter(COLOR_MINT);
            tabHomeIndicator.setBackgroundColor(COLOR_MINT);
            tabHistoryText.setTextColor(COLOR_GRAY);
            tabHistoryIcon.setColorFilter(COLOR_GRAY);
            tabHistoryIndicator.setBackgroundColor(COLOR_NAV_BG);
            refreshDashboard();
        }
    }

    private void setSwitchProgrammatically(boolean checked) {
        isUpdatingSwitch = true;
        switchEnabled.setChecked(checked);
        isUpdatingSwitch = false;
    }

    private void showWatchAdPopup() {
        new AlertDialog.Builder(this)
                .setTitle("Enable Voice Alert")
                .setMessage("Watch a short ad to turn ON Voice Alert until 12:00 AM tonight.")
                .setCancelable(false)
                .setPositiveButton("Watch Ad", (dialog, which) -> showRewardedAdToEnable())
                .setNegativeButton("Cancel", (dialog, which) -> {
                    setSwitchProgrammatically(false);
                    updateStatusText();
                })
                .show();
    }

    private void loadRewardedAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        RewardedAd.load(this, REWARDED_AD_UNIT_ID, adRequest, new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewardedAd = ad;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                rewardedAd = null;
            }
        });
    }

    private void showRewardedAdToEnable() {
        if (rewardedAd == null) {
            Toast.makeText(this, "Ad is loading, please try again in a few seconds.", Toast.LENGTH_SHORT).show();
            loadRewardedAd();
            return;
        }

        rewardEarnedThisAd = false;
        rewardedAd.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                rewardedAd = null;
                loadRewardedAd();
                if (!rewardEarnedThisAd) {
                    setSwitchProgrammatically(false);
                    Toast.makeText(MainActivity.this, "Complete the ad to turn ON Voice Alert.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                rewardedAd = null;
                loadRewardedAd();
                setSwitchProgrammatically(false);
                Toast.makeText(MainActivity.this, "Ad failed to show. Please try again.", Toast.LENGTH_SHORT).show();
            }
        });

        rewardedAd.show(this, rewardItem -> {
            rewardEarnedThisAd = true;
            MidnightOffReceiver.enableForToday(this);
            int count = prefs.getInt("rewards_earned", 0) + 1;
            prefs.edit().putInt("rewards_earned", count).apply();
            setSwitchProgrammatically(true);
            updateStatusText();
            Toast.makeText(this, "Reward granted! Auto-OFF at 12:00 AM.", Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true;
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();
            tts.setAudioAttributes(attrs);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDashboard();
        IntentFilter filter = new IntentFilter(PaymentListenerService.ACTION_PAYMENT_RECEIVED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(refreshReceiver, filter);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(refreshReceiver);
        } catch (IllegalArgumentException ignored) {}
    }

    private void requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                Toast.makeText(this, "Battery optimization already off!", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private boolean isNotificationAccessGranted() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName());
    }

    private void updateStatusText() {
        boolean enabled = MidnightOffReceiver.isEnabledForToday(this);
        if (!isNotificationAccessGranted()) {
            tvStatus.setText("Access Required - Tap Allow Access");
            tvStatus.setTextColor(Color.parseColor("#FF5252"));
            ivServiceBell.setImageResource(R.drawable.ic_bell_off);
        } else if (enabled) {
            tvStatus.setText("Active - Listening");
            tvStatus.setTextColor(COLOR_MINT);
            ivServiceBell.setImageResource(R.drawable.ic_bell_on);
        } else {
            tvStatus.setText("Inactive - Tap to Listening");
            tvStatus.setTextColor(Color.parseColor("#FFB74D"));
            ivServiceBell.setImageResource(R.drawable.ic_bell_off);
        }
    }

    private void refreshDashboard() {
        setSwitchProgrammatically(MidnightOffReceiver.isEnabledForToday(this));
        updateStatusText();
        tvRecentTitle.setText("Recent Payments (Total: ₹" + LanguageHelper.formatAmount(db.getAllTimeTotal()) + ")");
        renderPaymentList(homeListContainer, db.getRecentPayments(10), "No payments received yet.");
        refreshHistoryTab();
    }

    private void refreshHistoryTab() {
        tvTodayTotal.setText("₹" + LanguageHelper.formatAmount(db.getTodayTotal()));
        tvWeekTotal.setText("₹" + LanguageHelper.formatAmount(db.getWeekTotal()));
        tvMonthTotal.setText("₹" + LanguageHelper.formatAmount(db.getMonthTotal()));

        cardToday.setStrokeWidth(currentFilter == FILTER_TODAY ? 5 : 0);
        cardWeek.setStrokeWidth(currentFilter == FILTER_WEEK ? 5 : 0);
        cardMonth.setStrokeWidth(currentFilter == FILTER_MONTH ? 5 : 0);

        List<DatabaseHelper.PaymentRecord> filtered;
        String emptyMsg;
        if (currentFilter == FILTER_WEEK) {
            tvHistoryTitle.setText("Last 7 days collection: ₹" + LanguageHelper.formatAmount(db.getWeekTotal()));
            filtered = db.getPaymentsSince(db.getStartOfWeek());
            emptyMsg = "No payments in the last 7 days.";
        } else if (currentFilter == FILTER_MONTH) {
            tvHistoryTitle.setText("This month's collection: ₹" + LanguageHelper.formatAmount(db.getMonthTotal()));
            filtered = db.getPaymentsSince(db.getStartOfMonth());
            emptyMsg = "No payments this month yet.";
        } else {
            tvHistoryTitle.setText("Today's collection: ₹" + LanguageHelper.formatAmount(db.getTodayTotal()));
            filtered = db.getPaymentsSince(db.getStartOfToday());
            emptyMsg = "No payments received today.";
        }
        renderPaymentList(historyListContainer, filtered, emptyMsg);
    }

    private TextView createAppLogoBadge(String appName) {
        TextView badge = new TextView(this);
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(17f);
        badge.setTypeface(null, Typeface.BOLD);

        int bgColor = Color.parseColor("#37474F");
        int textColor = Color.WHITE;
        String label = "₹";

        if ("PhonePe".equalsIgnoreCase(appName)) {
            bgColor = Color.parseColor("#5F259F");
            label = "पे";
        } else if ("Google Pay".equalsIgnoreCase(appName)) {
            bgColor = Color.WHITE;
            textColor = Color.parseColor("#4285F4");
            label = "G";
        } else if ("Paytm".equalsIgnoreCase(appName)) {
            bgColor = Color.parseColor("#00BAF2");
            label = "P";
        } else if ("BHIM".equalsIgnoreCase(appName)) {
            bgColor = Color.parseColor("#00796B");
            label = "B";
        } else if ("Navi".equalsIgnoreCase(appName)) {
            bgColor = Color.parseColor("#00C853");
            textColor = Color.parseColor("#0D1B2A");
            label = "N";
        }

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(bgColor);
        badge.setBackground(circle);
        badge.setText(label);
        badge.setTextColor(textColor);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(108, 108);
        params.setMargins(0, 0, 30, 0);
        badge.setLayoutParams(params);
        return badge;
    }

    private void renderPaymentList(LinearLayout container, List<DatabaseHelper.PaymentRecord> list, String emptyMsg) {
        container.removeAllViews();
        if (list.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setPadding(16, 180, 16, 180);
            emptyBox.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            ImageView clockIcon = new ImageView(this);
            clockIcon.setImageResource(R.drawable.ic_clock);
            clockIcon.setColorFilter(COLOR_GRAY);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(128, 128);
            iconParams.gravity = Gravity.CENTER_HORIZONTAL;
            iconParams.setMargins(0, 0, 0, 24);
            clockIcon.setLayoutParams(iconParams);

            TextView emptyText = new TextView(this);
            emptyText.setText(emptyMsg);
            emptyText.setTextColor(COLOR_GRAY);
            emptyText.setTextSize(14f);
            emptyText.setGravity(Gravity.CENTER);
            emptyText.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            emptyBox.addView(clockIcon);
            emptyBox.addView(emptyText);
            container.addView(emptyBox);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault());
        for (DatabaseHelper.PaymentRecord r : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(34, 28, 34, 28);
            card.setClickable(true);
            card.setFocusable(true);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(COLOR_CARD_BG);
            bg.setCornerRadius(32f);
            bg.setStroke(2, COLOR_CARD_BORDER);
            card.setBackground(bg);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.setMargins(0, 0, 0, 20);
            card.setLayoutParams(cardParams);

            card.setOnClickListener(v -> replayPaymentVoice(r.appName, r.amount));

            card.addView(createAppLogoBadge(r.appName));

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams midParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            midParams.setMargins(0, 0, 20, 0);
            mid.setLayoutParams(midParams);

            TextView appTv = new TextView(this);
            appTv.setText(r.appName);
            appTv.setTextColor(Color.WHITE);
            appTv.setTextSize(15f);
            appTv.setTypeface(null, Typeface.BOLD);

            TextView timeTv = new TextView(this);
            timeTv.setText(sdf.format(new Date(r.timestamp)) + "  •  Tap to replay");
            timeTv.setTextColor(COLOR_GRAY);
            timeTv.setTextSize(12f);

            mid.addView(appTv);
            mid.addView(timeTv);

            TextView amtTv = new TextView(this);
            amtTv.setText("+₹" + LanguageHelper.formatAmount(r.amount));
            amtTv.setTextColor(COLOR_MINT);
            amtTv.setTextSize(16f);
            amtTv.setTypeface(null, Typeface.BOLD);

            card.addView(mid);
            card.addView(amtTv);
            container.addView(card);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
