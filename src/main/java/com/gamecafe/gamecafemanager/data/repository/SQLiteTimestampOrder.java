package com.gamecafe.gamecafemanager.data.repository;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Compares persisted UTC ISO timestamps without losing fractional precision. */
public final class SQLiteTimestampOrder {
    private static final DateTimeFormatter KEY=DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSSSS").withZone(ZoneOffset.UTC);
    private SQLiteTimestampOrder() { }
    public static String key(Instant value) { return KEY.format(value); }
    public static String expression(String column) {
        return "substr(" + column + ",1,19)||substr((CASE WHEN instr(" + column
                + ",'.')>0 THEN substr(" + column + ",instr(" + column
                + ",'.')+1,instr(" + column + ",'Z')-instr(" + column
                + ",'.')-1) ELSE '' END)||'000000000',1,9)";
    }
}
