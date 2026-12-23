package vn.edu.course.studytalk.ui.feed;

import static org.junit.Assert.assertEquals;

import java.time.ZonedDateTime;
import org.junit.Test;

public class FeedAgeTest {
    private final ZonedDateTime now = ZonedDateTime.parse("2026-12-23T10:30:00+07:00");

    @Test public void minutesAndClockSkew() {
        assertEquals(0, FeedTime.age(now.plusSeconds(25), now));
        assertEquals(0, FeedTime.age(now.minusSeconds(59), now));
        assertEquals(5, FeedTime.age(now.minusMinutes(5), now));
        assertEquals(120, FeedTime.age(now.minusHours(2), now));
        assertEquals(-2, FeedTime.age(now.plusHours(1), now));
    }

    @Test public void midnightFollowsDeviceZone() {
        ZonedDateTime midnight = now.withHour(0).withMinute(0);
        assertEquals(-1, FeedTime.age(ZonedDateTime.parse("2026-12-22T16:59:59Z"), midnight));
        assertEquals(0, FeedTime.age(ZonedDateTime.parse("2026-12-22T17:00:00Z"), midnight));
        assertEquals(-2, FeedTime.age(now.minusDays(2), now));
    }
}
