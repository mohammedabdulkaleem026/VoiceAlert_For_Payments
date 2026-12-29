package com.myalert.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.speech.tts.TextToSpeech;

import androidx.core.app.NotificationCompat;

import java.util.Locale;

public class PaymentListenerService extends NotificationListenerService implements TextToSpeech.OnInitListener {

    public static final String PREFS_NAME = "voicealert_prefs";
    public static final String ACTION_PAYMENT_RECEIVED = "com.myalert.app.PAYMENT_RECEIVED";
    private static final String CHANNEL_ID = "voicealert_service";

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String pendingLang = null;
    private String pendingMsg = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private DatabaseHelper db;
    private SharedPreferences prefs;
    private String lastKey = "";
    private long lastTime = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        db = new DatabaseHelper(this);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        tts = new TextToSpeech(this, this);
        startForegroundNotification();
    }

    private void startForegroundNotification() {
        try {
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
                    .setColor(0xFF0D1B2A)
                    .setOngoing(true)
                    .build();

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(101, notification);
            }
        } catch (Exception ignored) {}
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

            if (pendingMsg != null) {
                String l = pendingLang != null ? pendingLang : "hi";
                String m = pendingMsg;
                pendingLang = null;
                pendingMsg = null;
                speakNow(l, m);
            }
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;

        if (prefs == null) {
            prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        }
        if (!MidnightOffReceiver.isEnabledForToday(this)) return;

        String pkg = sbn.getPackageName();
        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;

        StringBuilder fullText = new StringBuilder();
        appendExtra(fullText, extras.getCharSequence(Notification.EXTRA_TITLE));
        appendExtra(fullText, extras.getCharSequence(Notification.EXTRA_TITLE_BIG));
        appendExtra(fullText, extras.getCharSequence(Notification.EXTRA_TEXT));
        appendExtra(fullText, extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        appendExtra(fullText, extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) {
            for (CharSequence line : lines) {
                appendExtra(fullText, line);
            }
        }

        String title = extras.getCharSequence(Notification.EXTRA_TITLE) != null
                ? extras.getCharSequence(Notification.EXTRA_TITLE).toString() : "";

        PaymentParser.ParsedPayment payment = PaymentParser.parse(pkg, title, fullText.toString());
        if (payment == null) return;

        if (!prefs.getBoolean("app_" + payment.appName, true)) return;

        long now = System.currentTimeMillis();
        String key = pkg + "|" + payment.amount + "|" + fullText;
        if (key.equals(lastKey) && (now - lastTime) < 10000) return;
        lastKey = key;
        lastTime = now;

        db.insertPayment(payment.appName, payment.amount, fullText.toString(), now);

        String lang = prefs.getString("lang", "hi");
        String msg = LanguageHelper.buildMessage(lang, payment.appName, payment.amount);
        mainHandler.post(() -> speak(lang, msg));

        Intent refresh = new Intent(ACTION_PAYMENT_RECEIVED);
        refresh.setPackage(getPackageName());
        sendBroadcast(refresh);
    }

    private void appendExtra(StringBuilder sb, CharSequence cs) {
        if (cs != null && cs.length() > 0) {
            sb.append(cs).append(" ");
        }
    }

    private void speak(String langCode, String message) {
        if (!ttsReady || tts == null) {
            pendingLang = langCode;
            pendingMsg = message;
            if (tts == null) {
                tts = new TextToSpeech(this, this);
            }
            return;
        }
        speakNow(langCode, message);
    }

    private void speakNow(String langCode, String message) {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "voicealert:speak");
                wl.acquire(8000);
            }

            Locale loc = LanguageHelper.getLocale(langCode);
            int res = tts.setLanguage(loc);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(new Locale("en", "IN"));
            }

            tts.setSpeechRate(0.95f);
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            tts.speak(message, TextToSpeech.QUEUE_ADD, params, "payment_" + System.currentTimeMillis());
        } catch (Exception ignored) {}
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
