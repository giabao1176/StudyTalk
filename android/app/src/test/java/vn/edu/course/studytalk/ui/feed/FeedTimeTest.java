package vn.edu.course.studytalk.ui.feed;

import org.junit.Test;
import java.time.ZoneId;
import java.util.Locale;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotEquals;

public class FeedTimeTest {
    @Test public void displaysTheSameInstantInTheUsersTimeZone() {
        String utc = FeedTime.format("2026-12-21T13:45:19.415Z", Locale.US, ZoneId.of("UTC"));
        String vietnam = FeedTime.format("2026-12-21T13:45:19.415Z", Locale.US, ZoneId.of("Asia/Ho_Chi_Minh"));
        // Locale providers may separate AM/PM with a narrow non-breaking space.
        assertEquals("12/21/26, 1:45 PM", normalizeSpace(utc));
        assertEquals("12/21/26, 8:45 PM", normalizeSpace(vietnam));
        assertNotEquals(utc, vietnam);
    }

    @Test public void rejectsMissingOrMalformedDatesWithoutCrashing() {
        assertNull(FeedTime.format(null, Locale.US, ZoneId.of("UTC")));
        assertNull(FeedTime.format("not-a-time", Locale.US, ZoneId.of("UTC")));
    }

    private static String normalizeSpace(String value) {
        return value.replace('\u202f', ' ').replace('\u00a0', ' ');
    }
}
