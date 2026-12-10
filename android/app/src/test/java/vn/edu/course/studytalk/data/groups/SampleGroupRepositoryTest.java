package vn.edu.course.studytalk.data.groups;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import vn.edu.course.studytalk.data.groups.SampleGroupRepository.CreateResult;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.EditResult;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class SampleGroupRepositoryTest {
    private final SampleGroupRepository repository = new SampleGroupRepository();
    private final Set<Integer> oneMember = Collections.singleton(1);

    @Test
    public void rejectsMissingAndWhitespaceOnlyNames() {
        for (String name : Arrays.asList(null, "", "  \t\n", "\u00a0\u2003")) {
            assertEquals(CreateResult.EMPTY_NAME, repository.createGroup(name, oneMember));
        }
        assertTrue(repository.getGroups().isEmpty());
    }

    @Test
    public void requiresAtLeastOneSelectedMember() {
        assertEquals(CreateResult.EMPTY_SELECTION, repository.createGroup("Java", null));
        assertEquals(CreateResult.EMPTY_SELECTION, repository.createGroup("Java", Collections.emptySet()));
        assertTrue(repository.getGroups().isEmpty());
    }

    @Test
    public void rejectsWholeGroupIfAnyMemberIsUnknown() {
        Set<Integer> mixed = new HashSet<>(Arrays.asList(1, 99));
        assertEquals(CreateResult.UNKNOWN_MEMBER, repository.createGroup("Java", mixed));
        assertTrue(repository.getGroups().isEmpty());
    }

    @Test
    public void trimsNameAndCopiesSelectedMembersInRosterOrder() {
        Set<Integer> selected = new HashSet<>(Arrays.asList(3, 1));
        assertEquals(CreateResult.CREATED, repository.createGroup(" \u00a0Ôn tập  Java\u2003 ", selected));

        selected.clear();
        SampleGroup group = repository.getGroups().get(0);
        assertEquals("Ôn tập  Java", group.getName());
        assertEquals(Arrays.asList(1, 3), group.getMemberIds());
    }

    @Test
    public void newestGroupComesFirstAndEarlierSnapshotStaysUnchanged() {
        repository.createGroup("Java", oneMember);
        List<SampleGroup> firstSnapshot = repository.getGroups();
        repository.createGroup("XML", oneMember);

        List<SampleGroup> groups = repository.getGroups();
        assertEquals(1, firstSnapshot.size());
        assertEquals(2, groups.size());
        assertEquals("XML", groups.get(0).getName());
        assertEquals(firstSnapshot.get(0), groups.get(1));
        assertNotEquals(groups.get(0).getId(), groups.get(1).getId());
    }

    private int createJavaGroup() {
        assertEquals(CreateResult.CREATED, repository.createGroup("Java", oneMember));
        return repository.getGroups().get(0).getId();
    }

    @Test
    public void renameByIdUpdatesOnlyTargetAndPreservesPreviousList() {
        int javaId = createJavaGroup();
        repository.createGroup("XML", Collections.singleton(2));
        List<SampleGroup> before = repository.getGroups();
        assertEquals(EditResult.UPDATED, repository.renameGroup(javaId, " \u00a0Java  XML\u2003 "));
        List<SampleGroup> after = repository.getGroups();
        assertSame(before.get(0), after.get(0));
        assertEquals("Java", before.get(1).getName());
        assertEquals(javaId, after.get(1).getId());
        assertEquals("Java  XML", after.get(1).getName());
        assertEquals(Collections.singletonList(1), after.get(1).getMemberIds());
    }

    @Test
    public void emptyRenameLeavesGroupUnchanged() {
        int id = createJavaGroup();
        SampleGroup before = repository.getGroup(id);
        for (String invalid : Arrays.asList(null, "", "  \t", "\u00a0\u2003")) {
            assertEquals(EditResult.EMPTY_NAME, repository.renameGroup(id, invalid));
        }
        assertSame(before, repository.getGroup(id));
    }

    @Test
    public void addedMembersUpdateTheListAndCountInRosterOrder() {
        int id = createJavaGroup();
        SampleGroup before = repository.getGroup(id);
        assertEquals(EditResult.UPDATED, repository.addMember(id, 4));
        assertEquals(EditResult.UPDATED, repository.addMember(id, 2));
        SampleGroup after = repository.getGroups().get(0);
        assertEquals(Arrays.asList(1, 2, 4), after.getMemberIds());
        assertEquals(3, after.getMemberIds().size());
        assertEquals(Collections.singletonList(1), before.getMemberIds());
    }

    @Test
    public void repeatAddAndUnknownMemberLeaveMembershipUnchanged() {
        int id = createJavaGroup();
        assertEquals(EditResult.UPDATED, repository.addMember(id, 2));
        SampleGroup before = repository.getGroup(id);
        assertEquals(EditResult.ALREADY_MEMBER, repository.addMember(id, 2));
        assertEquals(EditResult.UNKNOWN_MEMBER, repository.addMember(id, 99));
        assertSame(before, repository.getGroup(id));
        assertEquals(Arrays.asList(1, 2), before.getMemberIds());
    }

    @Test
    public void removingByIdUpdatesOnlyThatGroupEvenWhenNamesMatch() {
        int firstId = createJavaGroup();
        repository.createGroup("Java", new HashSet<>(Arrays.asList(2, 4)));
        List<SampleGroup> before = repository.getGroups();
        int secondId = before.get(0).getId();
        assertEquals(EditResult.UPDATED, repository.removeMember(secondId, 2));
        assertEquals(Collections.singletonList(4), repository.getGroups().get(0).getMemberIds());
        assertEquals(Arrays.asList(2, 4), before.get(0).getMemberIds());
        assertSame(before.get(1), repository.getGroup(firstId));
    }

    @Test
    public void emptyGroupCanBeRepopulatedAndRepeatedRemovalIsRejected() {
        int id = createJavaGroup();
        assertEquals(EditResult.UPDATED, repository.removeMember(id, 1));
        assertTrue(repository.getGroup(id).getMemberIds().isEmpty());
        assertEquals(EditResult.NOT_MEMBER, repository.removeMember(id, 1));
        assertEquals(EditResult.UPDATED, repository.addMember(id, 1));
        assertEquals(Collections.singletonList(1), repository.getGroup(id).getMemberIds());
    }

    @Test
    public void missingGroupIsReportedForAllEdits() {
        int id = createJavaGroup();
        SampleGroup before = repository.getGroup(id);
        assertNull(repository.getGroup(99));
        assertEquals(EditResult.GROUP_NOT_FOUND, repository.renameGroup(99, "XML"));
        assertEquals(EditResult.GROUP_NOT_FOUND, repository.addMember(99, 2));
        assertEquals(EditResult.GROUP_NOT_FOUND, repository.removeMember(99, 1));
        assertSame(before, repository.getGroup(id));
    }
}
