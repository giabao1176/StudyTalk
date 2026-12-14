package vn.edu.course.studytalk.data.groups;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStore;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import vn.edu.course.studytalk.data.groups.GroupRepository.CreateResult;
import vn.edu.course.studytalk.data.groups.GroupRepository.EditResult;
import vn.edu.course.studytalk.ui.groups.SampleGroupsViewModel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class GroupsViewModelTest {
    private static final int GROUP_ID = 40;
    private static final int ANA = 11;
    private static final int BINH = 22;

    private final FakeGroupRepository repository = new FakeGroupRepository();
    private SampleGroupsViewModel model;

    @Before
    public void setUp() {
        // LiveData.setValue cần main thread. Với test JVM, chạy ngay trên luồng JUnit.
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(Runnable runnable) {
                runnable.run();
            }

            @Override
            public void postToMainThread(Runnable runnable) {
                runnable.run();
            }

            @Override
            public boolean isMainThread() {
                return true;
            }
        });
        model = new SampleGroupsViewModel(repository);
    }

    @After
    public void restoreExecutor() {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }

    @Test
    public void readsInitialGroupsAndMembersFromInjectedRepository() {
        assertSame(repository.groups, model.getGroups().getValue());
        assertEquals(Arrays.asList(ANA, BINH), model.getAvailableMemberIds());
        assertSame(repository.groups.get(0), model.getGroup(GROUP_ID));
        assertNull(model.getGroup(GROUP_ID + 1));
    }

    @Test
    public void defaultProviderKeepsGroupsAndDraftWhenActivityStoreIsReused() {
        ViewModelStore store = new ViewModelStore();
        try {
            ViewModelProvider.Factory factory = new ViewModelProvider.NewInstanceFactory();
            SampleGroupsViewModel first = new ViewModelProvider(store, factory).get(SampleGroupsViewModel.class);
            first.setDraftName("Java");
            first.setSelected(1, true);
            assertEquals(CreateResult.CREATED, first.createGroup());
            first.startDraft();
            first.setDraftName("XML");
            first.setSelected(2, true);

            SampleGroupsViewModel restored = new ViewModelProvider(store, factory).get(SampleGroupsViewModel.class);
            assertSame(first, restored);
            assertEquals("Java", restored.getGroups().getValue().get(0).getName());
            assertEquals("XML", restored.getDraftName());
            assertTrue(restored.isSelected(2));
        } finally {
            store.clear();
        }
    }

    @Test
    public void createPassesCurrentDraftAndPublishesNewGroups() {
        model.setDraftName("Ôn Java");
        model.setSelected(ANA, true);
        model.setSelected(BINH, true);
        model.setSelected(ANA, false);
        SampleGroup created = new SampleGroup(GROUP_ID + 1, "Ôn Java", Collections.singletonList(BINH));
        repository.groups = Arrays.asList(created, model.getGroup(GROUP_ID));

        assertEquals(CreateResult.CREATED, model.createGroup());
        assertEquals("Ôn Java", repository.name);
        assertEquals(Collections.singleton(BINH), repository.selection);
        assertSame(repository.groups, model.getGroups().getValue());
    }

    @Test
    public void failedCreationKeepsDraftAndListUntilUserEditsOrStartsAgain() {
        List<SampleGroup> before = model.getGroups().getValue();
        repository.groups = Collections.emptyList();
        repository.createResult = CreateResult.EMPTY_SELECTION;
        model.setDraftName("Java");

        assertEquals(CreateResult.EMPTY_SELECTION, model.createGroup());
        assertSame(before, model.getGroups().getValue());
        assertEquals("Java", model.getDraftName());
        assertEquals(CreateResult.EMPTY_SELECTION, model.getLastResult());
        model.setSelected(ANA, true);
        assertNull(model.getLastResult());
        assertTrue(model.isSelected(ANA));

        model.startDraft();
        assertEquals("", model.getDraftName());
        assertEquals(0, model.getSelectionCount());
        assertFalse(model.isSelected(ANA));
    }

    @Test
    public void successfulEditsForwardIdsAndPublishEachRepositorySnapshot() {
        repository.renameResult = EditResult.UPDATED;
        repository.groups = snapshot("XML", ANA);
        assertEquals(EditResult.UPDATED, model.renameGroup(GROUP_ID, "XML"));
        assertEquals("XML", repository.name);
        assertEquals(GROUP_ID, repository.groupId);
        assertSame(repository.groups, model.getGroups().getValue());

        repository.addResult = EditResult.UPDATED;
        repository.groups = snapshot("XML", ANA, BINH);
        assertEquals(EditResult.UPDATED, model.addMember(GROUP_ID, BINH));
        assertEquals(GROUP_ID, repository.groupId);
        assertEquals(BINH, repository.memberId);
        assertSame(repository.groups, model.getGroups().getValue());

        repository.removeResult = EditResult.UPDATED;
        repository.groups = snapshot("XML", BINH);
        assertEquals(EditResult.UPDATED, model.removeMember(GROUP_ID, ANA));
        assertEquals(GROUP_ID, repository.groupId);
        assertEquals(ANA, repository.memberId);
        assertSame(repository.groups, model.getGroups().getValue());
    }

    @Test
    public void rejectedEditsReturnSpecificErrorsAndKeepPublishedList() {
        List<SampleGroup> before = model.getGroups().getValue();
        repository.groups = Collections.emptyList();
        assertEquals(EditResult.EMPTY_NAME, model.renameGroup(GROUP_ID, ""));
        assertSame(before, model.getGroups().getValue());
        assertEquals(EditResult.ALREADY_MEMBER, model.addMember(GROUP_ID, ANA));
        assertSame(before, model.getGroups().getValue());
        assertEquals(EditResult.NOT_MEMBER, model.removeMember(GROUP_ID, BINH));
        assertSame(before, model.getGroups().getValue());
    }

    private static List<SampleGroup> snapshot(String name, Integer... members) {
        return Collections.singletonList(new SampleGroup(GROUP_ID, name, Arrays.asList(members)));
    }

    // Từng test cấp sẵn kết quả và danh sách để kiểm tra phản ứng của ViewModel.
    private static final class FakeGroupRepository implements GroupRepository {
        private List<SampleGroup> groups = snapshot("Java", ANA);
        private CreateResult createResult = CreateResult.CREATED;
        private EditResult renameResult = EditResult.EMPTY_NAME;
        private EditResult addResult = EditResult.ALREADY_MEMBER;
        private EditResult removeResult = EditResult.NOT_MEMBER;
        private String name;
        private Set<Integer> selection;
        private int groupId;
        private int memberId;

        @Override
        public List<Integer> getMemberIds() {
            return Arrays.asList(ANA, BINH);
        }

        @Override
        public List<SampleGroup> getGroups() {
            return groups;
        }

        @Override
        public SampleGroup getGroup(int id) {
            for (SampleGroup group : groups) {
                if (group.getId() == id) {
                    return group;
                }
            }
            return null;
        }

        @Override
        public CreateResult createGroup(String rawName, Set<Integer> selectedIds) {
            name = rawName;
            selection = new HashSet<>(selectedIds);
            return createResult;
        }

        @Override
        public EditResult renameGroup(int id, String rawName) {
            groupId = id;
            name = rawName;
            return renameResult;
        }

        @Override
        public EditResult addMember(int id, int member) {
            groupId = id;
            memberId = member;
            return addResult;
        }

        @Override
        public EditResult removeMember(int id, int member) {
            groupId = id;
            memberId = member;
            return removeResult;
        }
    }
}
