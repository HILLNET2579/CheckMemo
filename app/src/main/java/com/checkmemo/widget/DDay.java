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

    /** How a date is shown: D-3, the days left in words, or the date itself. */
    static final int COUNT = 0, LEFT = 1, DATE = 2;

    static String label(LocalDate due, LocalDate today, int style) {
        long days = ChronoUnit.DAYS.between(today, due);
        if (style == DATE) {
            return (due.getYear() == today.getYear() ? "" : due.getYear() + "년 ") + due.getMonthValue() + "월 " + due.getDayOfMonth() + "일";
        }
        if (style == LEFT) return days == 0 ? "오늘" : days > 0 ? days + "일 남음" : -days + "일 지남";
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
