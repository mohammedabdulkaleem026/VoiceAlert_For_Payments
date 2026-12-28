package com.myalert.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "voicealert.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "payments";

    public static class PaymentRecord {
        public final long id;
        public final String appName;
        public final double amount;
        public final String rawText;
        public final long timestamp;

        public PaymentRecord(long id, String appName, double amount, String rawText, long timestamp) {
            this.id = id;
            this.appName = appName;
            this.amount = amount;
            this.rawText = rawText;
            this.timestamp = timestamp;
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "app_name TEXT, " +
                "amount REAL, " +
                "raw_text TEXT, " +
                "timestamp INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }

    public void insertPayment(String appName, double amount, String rawText, long timestamp) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("app_name", appName);
        cv.put("amount", amount);
        cv.put("raw_text", rawText);
        cv.put("timestamp", timestamp);
        db.insert(TABLE, null, cv);
    }

    public long getStartOfToday() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public long getStartOfWeek() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public long getStartOfMonth() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public double getTotalSince(long sinceMillis) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT SUM(amount) FROM " + TABLE + " WHERE timestamp >= ?",
                new String[]{String.valueOf(sinceMillis)});
        double total = 0;
        if (c.moveToFirst() && !c.isNull(0)) {
            total = c.getDouble(0);
        }
        c.close();
        return total;
    }

    public double getTodayTotal() {
        return getTotalSince(getStartOfToday());
    }

    public double getWeekTotal() {
        return getTotalSince(getStartOfWeek());
    }

    public double getMonthTotal() {
        return getTotalSince(getStartOfMonth());
    }

    public double getAllTimeTotal() {
        return getTotalSince(0);
    }

    public List<PaymentRecord> getPaymentsSince(long sinceMillis) {
        List<PaymentRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, app_name, amount, raw_text, timestamp FROM " + TABLE +
                        " WHERE timestamp >= ? ORDER BY timestamp DESC",
                new String[]{String.valueOf(sinceMillis)});
        while (c.moveToNext()) {
            list.add(new PaymentRecord(
                    c.getLong(0),
                    c.getString(1),
                    c.getDouble(2),
                    c.getString(3),
                    c.getLong(4)
            ));
        }
        c.close();
        return list;
    }

    public List<PaymentRecord> getRecentPayments(int limit) {
        List<PaymentRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, app_name, amount, raw_text, timestamp FROM " + TABLE +
                        " ORDER BY timestamp DESC LIMIT ?",
                new String[]{String.valueOf(limit)});
        while (c.moveToNext()) {
            list.add(new PaymentRecord(
                    c.getLong(0),
                    c.getString(1),
                    c.getDouble(2),
                    c.getString(3),
                    c.getLong(4)
            ));
        }
        c.close();
        return list;
    }

    public void clearAll() {
        getWritableDatabase().delete(TABLE, null, null);
    }
}
