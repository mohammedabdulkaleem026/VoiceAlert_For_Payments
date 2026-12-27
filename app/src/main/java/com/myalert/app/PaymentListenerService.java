package com.myalert.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.speech.tts.TextToSpeech;

import androidx.core.app.NotificationCompat;

public class PaymentListenerService extends NotificationListenerService implements TextToSpeech.OnInitListener {

    public static final String PREFS_NAME = "voicealert_prefs";
    public static final String ACTION_PAYMENT_RECEIVED = "com.myalert.app.PAYMENT_RECEIVED";
    private static final String CHANNEL_ID = "voicealert_service";

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private DatabaseHelper db;
    private String lastKey = "";
    private long lastTime = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        db = new DatabaseHelper(this);
        tts = new TextToSpeech(this, this);
        startForegroundNotification();
    }

    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "VoiceAlert Listener", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("VoiceAlert Active")
                .setContentText("Listening for incoming UPI payments")
                .setSmallIcon(R.drawable.ic_notif_voice)
                .setColor(0xFF1A237E)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(101, notification);
        }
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
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        if (!prefs.getBoolean("enabled", true)) return;

        String pkg = sbn.getPackageName();
        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;

        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence bigTextCs = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);

        String title = titleCs != null ? titleCs.toString() : "";
        String text = bigTextCs != null ? bigTextCs.toString() : (textCs != null ? textCs.toString() : "");

        PaymentParser.ParsedPayment payment = PaymentParser.parse(pkg, title, text);
        if (payment == null) return;

        if (!prefs.getBoolean("app_" + payment.appName, true)) return;

        long now = System.currentTimeMillis();
        String key = pkg + "|" + payment.amount + "|" + text;
        if (key.equals(lastKey) && (now - lastTime) < 10000) return;
        lastKey = key;
        lastTime = now;

        db.insertPayment(payment.appName, payment.amount, title + " " + text, now);

        String lang = prefs.getString("lang", "hi");
        String msg = LanguageHelper.buildMessage(lang, payment.appName, payment.amount);
        speak(lang, msg);

        Intent refresh = new Intent(ACTION_PAYMENT_RECEIVED);
        refresh.setPackage(getPackageName());
        sendBroadcast(refresh);
    }

    private void speak(String langCode, String message) {
        if (!ttsReady || tts == null) return;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        PowerManager.WakeLock wl = null;
        if (pm != null) {
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "voicealert:speak");
            wl.acquire(5000);
        }
        tts.setLanguage(LanguageHelper.getLocale(langCode));
        tts.setSpeechRate(0.95f);
        tts.speak(message, TextToSpeech.QUEUE_ADD, null, "payment_" + System.currentTimeMillis());
        if (wl != null && wl.isHeld()) {
            wl.release();
        }
    }

    @Override
    public void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}


