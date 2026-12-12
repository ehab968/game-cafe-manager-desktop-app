package com.gamecafe.gamecafemanager.presentation.format;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatting only; report values and database timestamps are never changed. */
public final class CashierReportFormatter {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Africa/Cairo");
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("dd/MM/yyyy",Locale.ENGLISH).withZone(BUSINESS_ZONE);
    private static final DateTimeFormatter TIME = DateTimeFormatter
            .ofPattern("hh:mm:ss a",Locale.ENGLISH).withZone(BUSINESS_ZONE);

    public String date(Instant value) { return DATE.format(value); }
    public String time(Instant value) { return TIME.format(value); }
    public String dateTime(Instant value) { return date(value) + "  " + time(value); }

    public String duration(Duration value) {
        long seconds=Math.max(0,value.getSeconds());
        long hours=seconds/3600;
        long minutes=(seconds%3600)/60;
        long remainder=seconds%60;
        return hours + "h " + minutes + "m " + remainder + "s";
    }

    public String money(BigDecimal value) {
        return value.setScale(2,RoundingMode.HALF_UP).toPlainString() + " EGP";
    }

    public String label(String storedValue) {
        if(storedValue==null) { return "—"; }
        String spaced=storedValue.replace('_',' ').toLowerCase(Locale.ENGLISH);
        StringBuilder result=new StringBuilder();
        for(String word:spaced.split(" ")) {
            if(word.isEmpty()) { continue; }
            if(result.length()>0) { result.append(' '); }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    public String value(Object value) {
        if(value==null) { return "—"; }
        if(value instanceof Instant) { return dateTime((Instant)value); }
        if(value instanceof Duration) { return duration((Duration)value); }
        if(value instanceof BigDecimal) { return money((BigDecimal)value); }
        return value.toString();
    }
}
