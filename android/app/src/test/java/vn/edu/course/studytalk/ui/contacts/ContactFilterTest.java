package vn.edu.course.studytalk.ui.contacts;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import vn.edu.course.studytalk.data.contacts.SavedContact;

import static org.junit.Assert.*;

public class ContactFilterTest {
    private static final List<SavedContact> SAMPLE = Arrays.asList(
            new SavedContact("acc", "1", "Nguyễn Bình", "0900000001", 10),
            new SavedContact("acc", "2", "Đặng Gia Huy", "0900000002", 20),
            new SavedContact("acc", "3", "An", "0912345678", 30)
    );

    @Test public void filtersByAccentInsensitiveNameAndPhoneDigits() {
        assertEquals(3, ContactFilter.matching(SAMPLE, "").size());
        assertEquals(3, ContactFilter.matching(SAMPLE, null).size());
        assertTrue(ContactFilter.matching(Collections.emptyList(), "an").isEmpty());

        List<SavedContact> byAccentlessName = ContactFilter.matching(SAMPLE, "binh");
        assertEquals(1, byAccentlessName.size());
        assertEquals("1", byAccentlessName.get(0).userId);

        List<SavedContact> byVietnameseD = ContactFilter.matching(SAMPLE, "dang");
        assertEquals(1, byVietnameseD.size());
        assertEquals("2", byVietnameseD.get(0).userId);

        List<SavedContact> byPhone = ContactFilter.matching(SAMPLE, "09123");
        assertEquals(1, byPhone.size());
        assertEquals("3", byPhone.get(0).userId);
    }

    @Test public void extractsUppercaseAvatarInitialSafely() {
        assertEquals("N", ContactFilter.initialOf("Nguyễn Bình"));
        assertEquals("Đ", ContactFilter.initialOf("  đặng huy"));
        assertEquals("?", ContactFilter.initialOf("   "));
        assertEquals("?", ContactFilter.initialOf(null));
    }
}
