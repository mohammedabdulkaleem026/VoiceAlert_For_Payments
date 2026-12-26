package com.myalert.app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PaymentParser {

    public static class ParsedPayment {
        public final String appName;
        public final double amount;

        public ParsedPayment(String appName, double amount) {
            this.appName = appName;
            this.amount = amount;
        }
    }

    private static final Pattern AMOUNT_PATTERN =
            Pattern.compile("(?:₹|rs\\.?|inr)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE);

    public static String getSupportedAppName(String packageName) {
        if (packageName == null) return null;
        switch (packageName) {
            case "com.phonepe.app":
            case "com.phonepe.app.business":
                return "PhonePe";
            case "com.google.android.apps.nbu.paisa.user":
            case "com.google.android.apps.nbu.paisa.merchant":
                return "Google Pay";
            case "net.one97.paytm":
            case "com.paytm.business":
                return "Paytm";
            case "in.org.npci.upiapp":
                return "BHIM";
            case "com.naviapp":
                return "Navi";
            default:
                return null;
        }
    }

    public static ParsedPayment parse(String packageName, String title, String text) {
        String appName = getSupportedAppName(packageName);
        if (appName == null) return null;

        String combined = ((title == null ? "" : title) + " " + (text == null ? "" : text)).trim();
        if (combined.isEmpty()) return null;

        String lower = combined.toLowerCase(Locale.ROOT);

        // Ignore debit / failed / request notifications
        if (lower.contains("debited") || lower.contains("failed") || lower.contains("declined")
                || lower.contains("requested") || lower.contains("you paid") || lower.contains("paid to")
                || lower.contains("you sent") || lower.contains("sent to")) {
            return null;
        }

        // Only accept credit / received notifications
        boolean isReceived = lower.contains("received") || lower.contains("credited")
                || lower.contains("paid you") || lower.contains("sent you") || lower.contains("deposited");
        if (!isReceived) return null;

        Matcher m = AMOUNT_PATTERN.matcher(combined);
        if (m.find()) {
            try {
                String num = m.group(1).replace(",", "");
                double amount = Double.parseDouble(num);
                if (amount > 0) {
                    return new ParsedPayment(appName, amount);
                }
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}

