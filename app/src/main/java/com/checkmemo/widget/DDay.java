package com.checkmemo.widget;

import org.json.JSONObject;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Target dates: an item's "due" (yyyy-MM-dd), and "autoDelete" to delete it from the next day on. */
final class DDay {
    private DDay() {}

    /** The item's date, or null. */
    static LocalDate due(JSONObject it) {
        try {
            return it.has("due") ? LocalDate.parse(it.optString("due")) : null;
        } catch (DateTimeException e) {
            return null;
        }
    }

    static String label(LocalDate due, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, due);
        return days == 0 ? "D-DAY" : days > 0 ? "D-" + days : "D+" + -days;
    }

    static boolean expired(JSONObject it, LocalDate today) {
        LocalDate due = due(it);
        return due != null && it.optBoolean("autoDelete") && today.isAfter(due);
    }

    static LocalDate dateOf(long now) {
        return Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate();
    }
}
