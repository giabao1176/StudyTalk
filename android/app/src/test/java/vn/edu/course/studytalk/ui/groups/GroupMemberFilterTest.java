package vn.edu.course.studytalk.ui.groups;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GroupMemberFilterTest {
    private final List<Integer> ids = Arrays.asList(2, 4);

    @Test
    public void findsVietnameseNameWithOrWithoutAccents() {
        for (String query : Arrays.asList("HỌC VIÊN 4", "  hoc vien 4 ")) {
            assertEquals(Collections.singletonList(4),
                    GroupMemberFilter.matching(ids, query, id -> "Học viên " + id));
        }
    }

    @Test
    public void pastedUnicodeSpacesMatchVietnameseNamesWithOrWithoutAccents() {
        for (String query : Arrays.asList("\u00a0HỌC\u202f\u00a0VIÊN 4\u202f", "hoc\u00a0vien\u202f4")) {
            assertEquals(Collections.singletonList(4),
                    GroupMemberFilter.matching(ids, query, id -> "Học viên " + id));
        }
    }

    @Test
    public void normalizesDisplayNamesAndTreatsWhitespaceOnlyPasteAsEmpty() {
        assertEquals(Collections.singletonList(2),
                GroupMemberFilter.matching(ids, "learner 2", id -> "Learner\u202f" + id));
        assertEquals(ids, GroupMemberFilter.matching(ids, "\u00a0\u202f\t\u0085", id -> "Learner " + id));
    }

    @Test
    public void matchesEnglishOrNumberAndKeepsSourceOrder() {
        assertEquals(ids, GroupMemberFilter.matching(ids, "LEARN", id -> "Learner " + id));
        assertEquals(Collections.singletonList(2), GroupMemberFilter.matching(ids, "2", id -> "Learner " + id));
        assertEquals(ids, GroupMemberFilter.matching(ids, " ", id -> "Learner " + id));
    }

    @Test
    public void cannotReturnLearnerOutsideTheSourceList() {
        assertTrue(GroupMemberFilter.matching(ids, "1", id -> "Learner " + id).isEmpty());
        assertTrue(GroupMemberFilter.matching(Collections.emptyList(), "", id -> "Learner " + id).isEmpty());
    }
}
