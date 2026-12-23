package vn.edu.course.studytalk.ui.profile;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

final class ProfileRules {
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]{2,23}");
    private ProfileRules() {}

    static boolean username(String text) {
        return text.isEmpty() || USERNAME.matcher(text).matches();
    }

    static boolean date(String text, LocalDate today) {
        if (text.isEmpty()) return true;
        try {
            LocalDate value = LocalDate.parse(text);
            return text.length() == 10 && value.getYear() >= 1900 && !value.isAfter(today);
        } catch (DateTimeParseException invalid) { return false; }
    }
}
