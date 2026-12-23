package vn.edu.course.studytalk.ui.profile;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ProfileRulesTest {
    @Test public void optionalHandleHasAsciiPrefixAndBoundaries() {
        assertTrue(ProfileRules.username(""));
        assertTrue(ProfileRules.username("An_012"));
        assertTrue(ProfileRules.username("abcdefghijklmnopqrstuvwx"));
        for (String value : new String[]{"12a", "ábc", "a ", "ab", "_aa", "a@b", "abcdefghijklmnopqrstuvwxy"}) {
            assertFalse(ProfileRules.username(value));
        }
    }

    @Test public void birthdayUsesCalendarDatesIncludingLeapDays() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        for (String value : new String[]{"", "1900-01-01", "2000-02-29", "2026-12-22"}) {
            assertTrue(ProfileRules.date(value, today));
        }
        for (String value : new String[]{"1900-02-29", "1899-12-31", "2026-12-23", "2024-2-9", " "}) {
            assertFalse(ProfileRules.date(value, today));
        }
    }
}
