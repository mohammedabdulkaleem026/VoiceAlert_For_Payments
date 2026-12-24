java
  package com.myalert.app;
import java.util.Locale;
public class LanguageHelper {
  public static final String[] CODES = {"en", "hi", "te", "ta", "mr", "kn", "bn", "gu"};
  public static final String[] NAMES = {
    "ENGLISH", "HINDI" , "TELUGU" ,"TAMIL" ,
    "MARATHI" , "KANNADA" , "BENGALI" ,"GUJARATI"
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
      return String.valueOf((Long) amount);
    }
    return String.format(Locale.US, "%.2f", amount);
  }
  public static String buildMessage(String code, String appName, double amount) {
    String amt = formatAmount(amount);
    switch (code) {
      case "hi": return appName + " par " + amt + " rupaye praapt hue";
      case "te": return appName + " lo " + amt + " rupaayalu vachaayi";
      case "ta": return appName + " il " + amt + " roobaai perappattathu";
      case "mr": return appName + " var " + amt + " rupaye milaale";
      case "kn": return appName + " nalli " + amt + " roopaayi bandaide";
      case "bn": return appName + " e " + amt + " taka pawa geche";
      case "gu": return appName + " par " + amt + " rupiya malya chhe";
      default:   return "Received " + amt + " rupees on " + appName;
    }
  }
}



