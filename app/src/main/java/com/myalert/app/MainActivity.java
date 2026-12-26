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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    private DatabaseHelper db;
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    private TextView tvStatus, tvTodayTotal, tvWeekTotal, tvMonthTotal;
    private SwitchCompat switchEnabled;
    private LinearLayout listContainer;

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

        tvStatus = findViewById(R.id.tvStatus);
        tvTodayTotal = findViewById(R.id.tvTodayTotal);
        tvWeekTotal = findViewById(R.id.tvWeekTotal);
        tvMonthTotal = findViewById(R.id.tvMonthTotal);
        switchEnabled = findViewById(R.id.switchEnabled);
        listContainer = findViewById(R.id.listContainer);

        Button btnSettings = findViewById(R.id.btnSettings);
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

        switchEnabled.setChecked(prefs.getBoolean("enabled", true));
        switchEnabled.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.edit().putBoolean("enabled", isChecked).apply();
            updateStatusText();
        });

        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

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
        boolean enabled = prefs.getBoolean("enabled", true);
        if (!isNotificationAccessGranted()) {
            tvStatus.setText("Access Required - Tap Allow Access");
            tvStatus.setTextColor(Color.parseColor("#C62828"));
        } else if (enabled) {
            tvStatus.setText("Active - Listening");
            tvStatus.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            tvStatus.setText("Paused");
            tvStatus.setTextColor(Color.parseColor("#EF6C00"));
        }
    }

    private void refreshDashboard() {
        updateStatusText();
        tvTodayTotal.setText("₹" + LanguageHelper.formatAmount(db.getTodayTotal()));
        tvWeekTotal.setText("₹" + LanguageHelper.formatAmount(db.getWeekTotal()));
        tvMonthTotal.setText("₹" + LanguageHelper.formatAmount(db.getMonthTotal()));

        listContainer.removeAllViews();
        List<DatabaseHelper.PaymentRecord> list = db.getRecentPayments(20);
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No payments received yet.");
            empty.setTextColor(Color.parseColor("#666666"));
            empty.setPadding(8, 24, 8, 24);
            empty.setGravity(Gravity.CENTER);
            listContainer.addView(empty);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault());
        for (DatabaseHelper.PaymentRecord r : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(36, 30, 36, 30);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(28f);
            card.setBackground(bg);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.setMargins(0, 0, 0, 20);
            card.setLayoutParams(cardParams);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView appTv = new TextView(this);
            appTv.setText(r.appName);
            appTv.setTextColor(Color.parseColor("#1C1B1F"));
            appTv.setTextSize(15f);
            appTv.setTypeface(null, Typeface.BOLD);

            TextView timeTv = new TextView(this);
            timeTv.setText(sdf.format(new Date(r.timestamp)));
            timeTv.setTextColor(Color.parseColor("#757575"));
            timeTv.setTextSize(12f);

            left.addView(appTv);
            left.addView(timeTv);

            TextView amtTv = new TextView(this);
            amtTv.setText("+₹" + LanguageHelper.formatAmount(r.amount));
            amtTv.setTextColor(Color.parseColor("#2E7D32"));
            amtTv.setTextSize(16f);
            amtTv.setTypeface(null, Typeface.BOLD);

            card.addView(left);
            card.addView(amtTv);
            listContainer.addView(card);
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




