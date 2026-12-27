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

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:₹|rs\\.?|inr|rupees?)[\\s\\u00A0]*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern AMOUNT_AFTER_PATTERN = Pattern.compile(
            "([0-9,]+(?:\\.[0-9]{1,2})?)[\\s\\u00A0]*(?:₹|rs\\.?|inr|rupees?)",
            Pattern.CASE_INSENSITIVE);

    public static String getSupportedAppName(String packageName) {
        if (packageName == null) return null;
        String pkg = packageName.toLowerCase(Locale.ROOT);
        if (pkg.contains("phonepe")) return "PhonePe";
        if (pkg.contains("nbu.paisa")) return "Google Pay";
        if (pkg.contains("paytm")) return "Paytm";
        if (pkg.contains("npci.upiapp")) return "BHIM";
        if (pkg.contains("naviapp")) return "Navi";
        return null;
    }

    public static ParsedPayment parse(String packageName, String title, String text) {
        String appName = getSupportedAppName(packageName);
        if (appName == null) return null;

        String combined = ((title == null ? "" : title) + " " + (text == null ? "" : text)).trim();
        if (combined.isEmpty()) return null;

        String lower = combined.toLowerCase(Locale.ROOT);

        // Ignore debit / sent / failed / request notifications
        if (lower.contains("debited") || lower.contains("failed") || lower.contains("declined")
                || lower.contains("requested") || lower.contains("you paid") || lower.contains("paid to")
                || lower.contains("you sent") || lower.contains("sent to") || lower.contains("payment to")
                || lower.contains("money sent") || lower.contains("otp") || lower.contains("offer")
                || lower.contains("cashback upto") || lower.contains("win ") || lower.contains("scratch card")) {
            return null;
        }

        // Accept all real credit / received wordings
        boolean isReceived = lower.contains("received") || lower.contains("credited")
                || lower.contains("credit") || lower.contains("paid you") || lower.contains("sent you")
                || lower.contains("to you") || lower.contains("deposited") || lower.contains("money added")
                || lower.contains("received from") || lower.contains("from ")
                || lower.contains("praapt") || lower.contains("mila") || lower.contains("aaye");
        if (!isReceived) return null;

        Matcher m = AMOUNT_PATTERN.matcher(combined);
        if (!m.find()) {
            m = AMOUNT_AFTER_PATTERN.matcher(combined);
            if (!m.find()) return null;
        }

        try {
            String num = m.group(1).replace(",", "");
            double amount = Double.parseDouble(num);
            if (amount > 0) {
                return new ParsedPayment(appName, amount);
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return null;
    }
}
