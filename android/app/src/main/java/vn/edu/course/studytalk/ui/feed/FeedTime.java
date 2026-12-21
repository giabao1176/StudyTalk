package vn.edu.course.studytalk.ui.feed;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

final class FeedTime {
    private FeedTime() {}

    static String format(String value, Locale locale, ZoneId zone) {
        if (value == null || locale == null || zone == null) return null;
        try {
            return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                    .withLocale(locale).withZone(zone).format(Instant.parse(value));
        } catch (RuntimeException invalid) {
            return null;
        }
    }
}
