package com.checkmemo.widget;

import org.json.JSONObject;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Target dates: an item's "due" (yyyy-MM-dd), "autoDelete" to delete it from the next day on, and "low" to show it below the words. */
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

    static boolean low(JSONObject it) {
        return it.optBoolean("low");
    }

    /** The place decides: the days that are left beside the words, as chosen in the settings, and the date below them. A tap shows the other. */
    static int style(boolean low, int chosen, boolean peeked) {
        return low == peeked ? chosen : DATE;
    }

    /** The empty places before the first day of a month, in weeks that start on Sunday. */
    static int lead(YearMonth month) {
        return month.atDay(1).getDayOfWeek().getValue() % 7;
    }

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
