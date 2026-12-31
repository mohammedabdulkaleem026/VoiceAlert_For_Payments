package com.myalert.app;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MidnightOffReceiver extends BroadcastReceiver {

    public static final String KEY_ENABLED_DATE = "enabled_date";
    private static final String CHANNEL_STATUS = "voicealert_inactive";
    private static final int NOTIF_ID_STATUS = 2001;
    private static final int NOTIF_ID_OLD_INACTIVE = 2002;

    @Override
    public void onReceive(Context context, Intent intent) {
        disableService(context);
    }

    public static String getTodayString() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static void enableForToday(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PaymentListenerService.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putBoolean("enabled", true)
                .putString(KEY_ENABLED_DATE, getTodayString())
                .apply();
        scheduleMidnightOff(context);
        showActiveNotification(context);
    }

    public static void disableService(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PaymentListenerService.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putBoolean("enabled", false)
                .remove(KEY_ENABLED_DATE)
                .apply();
        cancelAlarm(context);
        showInactiveNotification(context);

        Intent refresh = new Intent(PaymentListenerService.ACTION_PAYMENT_RECEIVED);
        refresh.setPackage(context.getPackageName());
        context.sendBroadcast(refresh);
    }

    public static boolean isEnabledForToday(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PaymentListenerService.PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("enabled", false)) return false;

        String savedDate = prefs.getString(KEY_ENABLED_DATE, "");
        if (!getTodayString().equals(savedDate)) {
            disableService(context);
            return false;
        }
        return true;
    }

    private static void ensureChannel(NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_STATUS,
                    "VoiceAlert Status",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            ch.setDescription("Shows whether VoiceAlert is active or inactive");
            nm.createNotificationChannel(ch);
        }
    }

    private static PendingIntent getOpenAppPendingIntent(Context context) {
        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(context, NOTIF_ID_STATUS, openApp, flags);
    }

    public static void showActiveNotification(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            ensureChannel(nm);
            nm.cancel(NOTIF_ID_OLD_INACTIVE);

            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_STATUS)
                    .setSmallIcon(R.drawable.ic_notif_voice)
                    .setContentTitle("VoiceAlert Active")
                    .setContentText("Listening for incoming UPI payments")
                    .setContentIntent(getOpenAppPendingIntent(context))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setOngoing(true);

            nm.notify(NOTIF_ID_STATUS, builder.build());
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
    }

    public static void showInactiveNotification(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            ensureChannel(nm);
            nm.cancel(NOTIF_ID_OLD_INACTIVE);

            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_STATUS)
                    .setSmallIcon(R.drawable.ic_notif_voice)
                    .setContentTitle("VoiceAlert Inactive")
                    .setContentText("Tap to start listening for incoming payments")
                    .setContentIntent(getOpenAppPendingIntent(context))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setOngoing(false)
                    .setAutoCancel(true);

            nm.notify(NOTIF_ID_STATUS, builder.build());
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
    }

    public static void cancelNotification(Context context, int id) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(id);
        }
    }

    public static void scheduleMidnightOff(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        PendingIntent pi = getPendingIntent(context);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
            }
        } catch (Exception ignored) {}
    }

    public static void cancelAlarm(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(getPendingIntent(context));
        }
    }

    private static PendingIntent getPendingIntent(Context context) {
        Intent i = new Intent(context, MidnightOffReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, 1200, i, flags);
    }
}
