package vn.edu.course.studytalk.ui.groups;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;

import vn.edu.course.studytalk.data.groups.GroupCandidate;
import vn.edu.course.studytalk.data.groups.GroupConversation;
import vn.edu.course.studytalk.data.groups.GroupMembership;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.data.groups.GroupsRepository;
import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

import static org.junit.Assert.*;

public class LiveGroupsViewModelTest {
    private final Fake fake = new Fake();
    private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
    private GroupsViewModel model;

    @Before public void setup() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override public void executeOnDiskIO(Runnable task) { task.run(); }
            @Override public void postToMainThread(Runnable task) { task.run(); }
            @Override public boolean isMainThread() { return true; }
        });
        model = new GroupsViewModel(fake, tasks::add, Runnable::run);
        model.groups().observeForever(ignored -> {});
        model.members().observeForever(ignored -> {});
        model.session(Session.VALID);
    }

    @After public void finish() { ArchTaskExecutor.getInstance().setDelegate(null); }

    @Test public void showsCachedDataOnNetworkFailureThenEmptyAfterSuccessfulRefresh() {
        fake.failure = new IOException();
        model.refresh(null);
        assertEquals(GroupsViewModel.Status.LOADING, model.state().getValue());
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.OFFLINE, model.state().getValue());
        assertNotNull(model.find("group"));
        assertFalse(model.canManage("group"));
        fake.failure = null;
        fake.first.setValue(Collections.emptyList());
        model.refresh(null);
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.READY, model.state().getValue());
        assertTrue(model.groups().getValue().isEmpty());
    }

    @Test public void unauthorizedAndMissingSessionsDetachCachedData() {
        model.refresh("group");
        tasks.remove().run();
        assertEquals(1, model.members().getValue().size());
        fake.failure = new GroupsRepository.Failure(401);
        model.refresh("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.EXPIRED, model.state().getValue());
        assertTrue(model.members().getValue().isEmpty());
        assertTrue(model.groups().getValue().isEmpty());
        fake.owner = null;
        model.refresh(null);
        assertTrue(tasks.isEmpty());
        model.session(Session.VALID);
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.SIGN_IN, model.state().getValue());
    }

    @Test public void offlineRefreshAfterSocketRejectionCannotReattachRoom() {
        model.refresh("group");
        tasks.remove().run();
        assertEquals(1, model.members().getValue().size());
        model.realtime(GroupRealtime.State.REJECTED);
        assertLockedOffline();
    }

    @Test public void offlineRefreshAfterHttp401CannotReattachRoom() {
        fake.failure = new GroupsRepository.Failure(401);
        model.refresh("group");
        tasks.remove().run();
        assertLockedOffline();
    }

    private void assertLockedOffline() {
        fake.failure = new IOException();
        model.refresh("group");
        while (!tasks.isEmpty()) tasks.remove().run();
        assertTrue(model.groups().getValue().isEmpty());
        assertTrue(model.members().getValue().isEmpty());
        assertFalse(fake.first.hasObservers());
        assertFalse(model.signedIn());
        fake.failure = null;
        model.session(Session.VALID);
        tasks.remove().run();
        assertNotNull(model.find("group"));
        assertEquals(1, model.members().getValue().size());
    }

    @Test public void lateHttpResultAndBindingCannotBypassLockOrOverwriteAnotherAccount() {
        ArrayDeque<Runnable> main = new ArrayDeque<>();
        model = new GroupsViewModel(fake, tasks::add, main::add);
        model.groups().observeForever(ignored -> {});
        model.refresh(null);
        assertTrue(tasks.isEmpty());
        model.session(Session.VALID);
        tasks.remove().run();
        model.session(Session.REJECTED);
        model.refresh(null);
        assertTrue(tasks.isEmpty());
        fake.owner = "B";
        model.session(Session.VALID);
        tasks.remove().run();
        while (!main.isEmpty()) main.remove().run();
        assertFalse(fake.first.hasObservers());
        assertNull(model.find("group"));
        assertEquals(GroupsViewModel.Status.READY, model.state().getValue());
    }

    @Test public void forbiddenActionDoesNotRevokeOfflineAccess() {
        fake.failure = new GroupsRepository.Failure(403);
        model.refresh("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.FORBIDDEN, model.state().getValue());
        assertTrue(model.signedIn());
        fake.failure = new IOException();
        model.refresh(null);
        tasks.remove().run();
        assertNotNull(model.find("group"));
    }

    @Test public void changedAccountStopsReceivingOldRowsAndCannotReuseOldAdminRights() {
        model.refresh(null);
        tasks.remove().run();
        assertTrue(model.canManage("group"));
        fake.owner = "B";
        model.refresh(null);
        tasks.remove().run();
        fake.first.setValue(Collections.singletonList(new GroupConversation("A", "group", "old", "ADMIN", 1)));
        assertNull(model.find("group"));
        assertFalse(model.canManage("group"));
        model.remove("group", "other");
        assertTrue(tasks.isEmpty());
    }

    @Test public void avoidsDuplicateWritesAndMapsAccessErrors() {
        model.refresh("group");
        tasks.remove().run();
        model.remove("group", "A");
        assertTrue(tasks.isEmpty());
        model.rename("group", "Java");
        model.rename("group", "Java");
        assertEquals(1, tasks.size());
        tasks.remove().run();
        assertEquals(1, fake.writes);
        fake.failure = new GroupsRepository.Failure(404);
        model.refresh("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.REMOVED, model.state().getValue());
        assertFalse(model.canManage("group"));
    }

    @Test public void supersededAndClearedScreensIgnoreLateResults() {
        model.refresh(null);
        model.refresh("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.LOADING, model.state().getValue());
        assertFalse(model.signedIn());
        model.onCleared();
        tasks.remove().run();
        assertFalse(model.signedIn());
    }

    @Test public void rotationCoalescesOnlyTheSameReadAndSessionEndDropsQueuedWrites() {
        model.refresh(null);
        model.refresh(null);
        assertEquals(1, tasks.size());
        tasks.remove().run();
        model.refresh("group");
        model.refresh("group");
        assertEquals(1, tasks.size());
        tasks.remove().run();
        model.rename("group", "New name");
        model.sessionEnded();
        tasks.remove().run();
        assertEquals(0, fake.writes);
        assertFalse(model.signedIn());
    }

    @Test public void offlineDialogCannotQueueANewGroup() {
        model.refresh(null);
        tasks.remove().run();
        model.realtime(GroupRealtime.State.DISCONNECTED);
        model.create("Java", "key");
        assertTrue(tasks.isEmpty());
        model.realtime(GroupRealtime.State.SYNCED);
        model.create("Java", "key");
        assertEquals(1, tasks.size());
    }

    @Test public void validatesGroupNamesByCodePoint() {
        assertFalse(GroupsViewModel.validName("\u00a0\t\u3000"));
        assertFalse(GroupsViewModel.validName("a\nb"));
        assertTrue(GroupsViewModel.validName("Ôn Java"));
        assertFalse(GroupsViewModel.validName(String.join("", Collections.nCopies(101, "a"))));
    }

    @Test public void requiresAnExactPhoneAndDiscardsResultWhenEdited() {
        model.refresh("group");
        tasks.remove().run();
        for (String number : new String[]{"", "090", "000000000_", "1234567890"}) {
            model.editPhone(number);
            model.lookup("group");
            assertTrue(tasks.isEmpty());
        }
        model.editPhone("0000000002");
        model.lookup("group");
        tasks.remove().run();
        assertEquals("B", model.candidate("group").userId);
        assertNull(model.candidate("other"));
        model.editPhone("0000000003");
        model.addCandidate("group");
        assertTrue(tasks.isEmpty());
        assertFalse(model.searched());
    }

    @Test public void onlyEligibleCandidateCanBeAddedOnceAndAfterConfirmation() {
        model.refresh("group");
        tasks.remove().run();
        model.editPhone("0000000002");
        fake.match = null;
        model.lookup("group");
        tasks.remove().run();
        assertTrue(model.searched());
        model.addCandidate("group");
        assertTrue(tasks.isEmpty());
        fake.match = new GroupCandidate("A", "An");
        model.lookup("group");
        tasks.remove().run();
        assertNull(model.candidate("group"));
        fake.match = new GroupCandidate("B", "Binh");
        model.lookup("group");
        tasks.remove().run();
        model.addCandidate("group");
        model.addCandidate("group");
        assertFalse(model.added());
        assertEquals(1, tasks.size());
        tasks.remove().run();
        assertTrue(model.added());
        assertEquals(1, fake.writes);
        assertEquals("", model.phone());
    }

    @Test public void invitationHandlesLimitsOfflineServerFailureAndLostAdminRights() {
        model.refresh("group");
        tasks.remove().run();
        model.editPhone("0000000002");
        fake.failure = new GroupsRepository.Failure(429);
        model.lookup("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.LIMITED, model.state().getValue());
        fake.failure = null;
        model.lookup("group");
        tasks.remove().run();
        fake.failure = new IOException();
        model.addCandidate("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.OFFLINE, model.state().getValue());
        assertFalse(model.added());
        model.addCandidate("group");
        assertTrue(tasks.isEmpty());
        fake.failure = null;
        model.refresh("group");
        tasks.remove().run();
        fake.failure = new GroupsRepository.Failure(503);
        model.addCandidate("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.FAILED, model.state().getValue());
        fake.failure = null;
        model.refresh("group");
        tasks.remove().run();
        fake.failure = new GroupsRepository.Failure(403);
        model.addCandidate("group");
        tasks.remove().run();
        assertFalse(model.canManage("group"));
        assertNull(model.candidate("group"));
        assertEquals(0, fake.writes);
    }

    @Test public void expiredLookupAndMemberRoleCannotLeaveAnActiveInvitation() {
        model.refresh("group");
        tasks.remove().run();
        fake.first.setValue(Collections.singletonList(new GroupConversation("A", "group", "Java", "MEMBER", 2)));
        model.editPhone("0000000002");
        model.lookup("group");
        assertTrue(tasks.isEmpty());
        fake.first.setValue(Collections.singletonList(new GroupConversation("A", "group", "Java", "ADMIN", 2)));
        fake.failure = new GroupsRepository.Failure(401);
        model.lookup("group");
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.EXPIRED, model.state().getValue());
        assertEquals("", model.phone());
        assertNull(model.candidate("group"));
    }

    @Test public void automaticSyncRemovesAccessAndSessionEndCancelsPendingWork() {
        model.refresh("group");
        tasks.remove().run();
        model.realtime(GroupRealtime.State.DISCONNECTED);
        assertFalse(model.canManage("group"));
        model.realtime(GroupRealtime.State.SYNCED);
        assertTrue(model.canManage("group"));
        fake.first.setValue(Collections.emptyList());
        assertEquals(GroupsViewModel.Status.REMOVED, model.state().getValue());
        assertNull(model.find("group"));
        model.refresh(null);
        model.realtime(GroupRealtime.State.REJECTED);
        tasks.remove().run();
        assertEquals(GroupsViewModel.Status.EXPIRED, model.state().getValue());
        assertFalse(model.signedIn());
        assertTrue(model.members().getValue().isEmpty());
    }

    @Test public void navigationDuringWriteLoadsOnlyTheLatestRequestedRoster() {
        model.refresh("group");
        tasks.remove().run();
        model.remove("group", "B");
        model.refresh(null);
        model.refresh("other");
        tasks.remove().run();
        assertEquals(1, fake.writes);
        assertEquals(1, tasks.size());
        tasks.remove().run();
        assertEquals("other", model.members().getValue().get(0).conversationId);
        assertTrue(tasks.isEmpty());
    }

    @Test public void navigatingWhileA401IsInFlightCannotRestoreOfflineRows() {
        ArrayDeque<Runnable> main = new ArrayDeque<>();
        model = new GroupsViewModel(fake, tasks::add, main::add);
        model.groups().observeForever(ignored -> {});
        model.members().observeForever(ignored -> {});
        model.session(Session.VALID);
        model.refresh("group");
        fake.failure = new GroupsRepository.Failure(401);
        tasks.remove().run();
        main.remove().run(); // The group is visible while waiting for the server.
        assertNotNull(model.find("group"));
        model.refresh(null);
        fake.failure = new IOException();
        while (!tasks.isEmpty()) tasks.remove().run();
        while (!main.isEmpty()) main.remove().run();
        assertEquals(GroupsViewModel.Status.EXPIRED, model.state().getValue());
        assertFalse(model.signedIn());
        assertNull(model.find("group"));
        assertFalse(fake.first.hasObservers());
    }

    @Test public void delayed401FromBeforeReloginCannotRejectANewSessionForTheSameAccount() {
        ArrayDeque<Runnable> main = new ArrayDeque<>();
        model = new GroupsViewModel(fake, tasks::add, main::add);
        model.groups().observeForever(ignored -> {});
        model.session(Session.VALID);
        model.refresh("group");
        fake.failure = new GroupsRepository.Failure(401);
        tasks.remove().run();
        model.session(Session.SIGNED_OUT);
        model.session(Session.VALID);
        fake.failure = null;
        tasks.remove().run();
        while (!main.isEmpty()) main.remove().run();
        assertEquals(GroupsViewModel.Status.READY, model.state().getValue());
        assertNotNull(model.find("group"));
    }

    @Test public void sameNameGroupsKeepDistinctIdsAndPermissions() {
        String first = java.util.UUID.randomUUID().toString();
        String second = java.util.UUID.randomUUID().toString();
        fake.first.setValue(java.util.Arrays.asList(
                new GroupConversation("A", first, "Java", "ADMIN", 2),
                new GroupConversation("A", second, "Java", "MEMBER", 2)));
        model.refresh(second);
        tasks.remove().run();
        assertEquals(first, GroupChatContract.canonicalId(model.find(first).id));
        assertEquals(second, GroupChatContract.canonicalId(model.find(second).id));
        assertFalse(model.canManage(second));
        assertEquals(second, model.members().getValue().get(0).conversationId);
    }

    @Test public void chatContractOnlyAcceptsCanonicalConversationIds() {
        String id = java.util.UUID.randomUUID().toString();
        assertEquals("conversationId", GroupChatContract.CONVERSATION_ID);
        assertEquals(id, GroupChatContract.canonicalId(id));
        assertThrows(IllegalArgumentException.class, () -> GroupChatContract.canonicalId("sample-1"));
        assertThrows(IllegalArgumentException.class, () -> GroupChatContract.canonicalId("1-2-3-4-5"));
    }

    private static final class Fake implements GroupsRepository {
        String owner = "A";
        int writes;
        GroupCandidate match = new GroupCandidate("B", "Binh");
        IOException failure;
        final MutableLiveData<List<GroupConversation>> first = new MutableLiveData<>(
                Collections.singletonList(new GroupConversation("A", "group", "Java", "ADMIN", 1)));

        @Override public String currentAccount() { return owner; }
        @Override public LiveData<List<GroupConversation>> groups(String account) {
            return account.equals("A") ? first : new MutableLiveData<>(Collections.emptyList());
        }
        @Override public LiveData<List<GroupMembership>> members(String account, String id) {
            return new MutableLiveData<>(Collections.singletonList(
                    new GroupMembership(account, id, account, "An", "ADMIN")));
        }
        @Override public void refresh(String account, String id) throws IOException {
            if (failure != null) throw failure;
        }
        @Override public void create(String account, String name, String key) { writes++; }
        @Override public void rename(String account, String id, String name) { writes++; }
        @Override public void remove(String account, String id, String userId) { writes++; }
        @Override public GroupCandidate lookup(String account, String id, String phone) throws IOException {
            if (failure != null) throw failure;
            return match;
        }
        @Override public void add(String account, String id, String userId) throws IOException {
            if (failure != null) throw failure;
            assertEquals("B", userId);
            writes++;
        }
    }
}
