package com.myalert.app;

import java.util.Locale;

public class LanguageHelper {

    public static final String[] CODES = {"en", "hi", "te", "ta", "mr", "kn", "bn", "gu"};
    public static final String[] NAMES = {
            "English", "हिंदी (Hindi)", "తెలుగు (Telugu)", "தமிழ் (Tamil)",
            "मराठी (Marathi)", "ಕನ್ನಡ (Kannada)", "বাংলা (Bengali)", "ગુજરાતી (Gujarati)"
    };

    public static Locale getLocale(String code) {
        switch (code) {
            case "hi": return new Locale("hi", "IN");
            case "te": return new Locale("te", "IN");
            case "ta": return new Locale("ta", "IN");
            case "mr": return new Locale("mr", "IN");
            case "kn": return new Locale("kn", "IN");
            case "bn": return new Locale("bn", "IN");
            case "gu": return new Locale("gu", "IN");
            default:   return new Locale("en", "IN");
        }
    }

    public static String formatAmount(double amount) {
        if (amount == (long) amount) {
            return String.valueOf((long) amount);
        }
        return String.format(Locale.US, "%.2f", amount);
    }

    private static String spokenAppName(String appName) {
        if ("PhonePe".equalsIgnoreCase(appName)) return "Phone Pay";
        if ("BHIM".equalsIgnoreCase(appName)) return "Bheem";
        return appName;
    }

    public static String buildMessage(String code, String appName, double amount) {
        String name = spokenAppName(appName);
        String amt = formatAmount(amount);
        switch (code) {
            case "hi": return name + " par " + amt + " rupaye praapt hue";
            case "te": return name + " lo " + amt + " rupaayalu vachaayi";
            case "ta": return name + " il " + amt + " roobaai perappattathu";
            case "mr": return name + " var " + amt + " rupaye milaale";
            case "kn": return name + " nalli " + amt + " roopaayi bandaide";
            case "bn": return name + " e " + amt + " taka pawa geche";
            case "gu": return name + " par " + amt + " rupiya malya chhe";
            default:   return "Received " + amt + " rupees on " + name;
        }
    }
}
