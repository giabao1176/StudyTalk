package vn.edu.course.studytalk.ui.feed;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

public final class FeedTime {
    private FeedTime() {}

    static String relative(android.content.Context context, String value) {
        if (value == null) return null;
        try {
            java.time.ZonedDateTime now = java.time.ZonedDateTime.now();
            java.time.ZonedDateTime created = Instant.parse(value).atZone(now.getZone());
            int minutes = age(created, now);
            if (minutes == -1) return context.getString(vn.edu.course.studytalk.R.string.loop_yesterday);
            if (minutes < 0) {
                Locale locale = context.getResources().getConfiguration().getLocales().get(0);
                return DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale).format(created);
            }
            if (minutes == 0) return context.getString(vn.edu.course.studytalk.R.string.loop_just);
            boolean hours = minutes >= 60;
            int count = hours ? minutes / 60 : minutes;
            return context.getResources().getQuantityString(hours
                    ? vn.edu.course.studytalk.R.plurals.loop_hours
                    : vn.edu.course.studytalk.R.plurals.loop_minutes, count, count);
        } catch (java.time.DateTimeException invalid) {
            return null;
        }
    }

    // Minutes today, -1 for the previous local date, -2 for an absolute date.
    static int age(java.time.ZonedDateTime created, java.time.ZonedDateTime now) {
        long days = java.time.temporal.ChronoUnit.DAYS.between(
                created.withZoneSameInstant(now.getZone()).toLocalDate(), now.toLocalDate());
        if (days == 1) return -1;
        if (days != 0 || created.isAfter(now.plusMinutes(1))) return -2;
        return (int) Math.max(0, java.time.Duration.between(created, now).toMinutes());
    }

    public static String format(String value, Locale locale, ZoneId zone) {
        if (value == null || locale == null || zone == null) return null;
        try {
            return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                    .withLocale(locale).withZone(zone).format(Instant.parse(value));
        } catch (RuntimeException invalid) {
            return null;
        }
    }
}
