package vn.edu.course.studytalk.ui.contacts;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.ContactCandidate;
import vn.edu.course.studytalk.data.contacts.ContactsDataRepository;
import vn.edu.course.studytalk.data.contacts.DirectConversation;
import vn.edu.course.studytalk.data.contacts.SavedContact;
import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

import static org.junit.Assert.*;

public class ContactsViewModelTest {
    private static final String OWNER = UUID.randomUUID().toString();
    private static final String PEER = UUID.randomUUID().toString();
    private static final String CONV = UUID.randomUUID().toString();

    private static final class StubRepo implements ContactsDataRepository {
        final MutableLiveData<List<SavedContact>> contacts = new MutableLiveData<>(Collections.emptyList());
        final MutableLiveData<List<DirectConversation>> directs = new MutableLiveData<>(Collections.emptyList());
        ContactCandidate lookupResult;
        RuntimeException runtimeFailure;
        IOException ioFailure;
        int lookupCalls;
        int openCalls;
        int refreshCalls;

        @Override public LiveData<List<SavedContact>> contacts(String owner) { return contacts; }
        @Override public LiveData<List<DirectConversation>> directConversations(String owner) { return directs; }
        @Override public String currentAccount() { return OWNER; }

        @Override public void refreshAll(String owner) throws IOException {
            refreshCalls++;
            if (ioFailure != null) throw ioFailure;
        }

        @Override public ContactCandidate lookup(String owner, String phone) throws IOException {
            lookupCalls++;
            if (runtimeFailure != null) throw runtimeFailure;
            if (ioFailure != null) throw ioFailure;
            return lookupResult;
        }

        @Override public void addContact(String owner, String userId) throws IOException {
            if (ioFailure != null) throw ioFailure;
            List<SavedContact> next = new ArrayList<>(contacts.getValue());
            next.add(new SavedContact(owner, userId, "Binh", "0900000002", 100));
            contacts.setValue(next);
        }

        @Override public void removeContact(String owner, String userId) throws IOException {
            if (ioFailure != null) throw ioFailure;
            List<SavedContact> next = new ArrayList<>(contacts.getValue());
            next.removeIf(c -> c.userId.equals(userId));
            contacts.setValue(next);
        }

        @Override public DirectConversation openDirect(String owner, String peerUserId) throws IOException {
            openCalls++;
            if (ioFailure != null) throw ioFailure;
            DirectConversation direct = new DirectConversation(owner, CONV, peerUserId, "Binh", "0900000002", 200);
            directs.setValue(Collections.singletonList(direct));
            return direct;
        }
    }

    private StubRepo repo;
    private AtomicInteger rechecks;
    private ContactsViewModel model;

    @Before public void setup() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override public void executeOnDiskIO(Runnable task) { task.run(); }
            @Override public void postToMainThread(Runnable task) { task.run(); }
            @Override public boolean isMainThread() { return true; }
        });
        repo = new StubRepo();
        rechecks = new AtomicInteger();
        model = new ContactsViewModel(repo, Runnable::run, Runnable::run, rechecks::incrementAndGet);
        model.getContacts().observeForever(ignored -> {});
        model.getConversations().observeForever(ignored -> {});
        model.onSessionChanged(Session.VALID);
    }

    @After public void finish() { ArchTaskExecutor.getInstance().setDelegate(null); }

    @Test public void validatesPhoneBeforeCallingServerAndClearsCandidateOnEdit() {
        model.editPhone("0900");
        model.search();
        assertEquals(0, repo.lookupCalls);
        assertEquals(R.string.contacts_invalid_phone, model.getState().getValue().searchMessageRes);

        repo.lookupResult = new ContactCandidate(PEER, "Binh", "0900000002", false);
        model.editPhone("0900000002");
        model.search();
        assertEquals(1, repo.lookupCalls);
        assertNotNull(model.getState().getValue().found);
        assertFalse(model.getState().getValue().alreadyAdded);
        assertEquals(R.string.contacts_found, model.getState().getValue().searchMessageRes);

        // Re-applying identical text (e.g. view recreation) retains found candidate.
        model.editPhone("0900000002");
        assertNotNull(model.getState().getValue().found);

        // Changing a digit clears the previous candidate.
        model.editPhone("0900000003");
        assertNull(model.getState().getValue().found);
        assertEquals(R.string.contacts_search_hint, model.getState().getValue().searchMessageRes);
    }

    @Test public void handlesRateLimitOfflineAnd401Recheck() {
        repo.ioFailure = new ContactsDataRepository.Failure(429);
        model.editPhone("0900000002");
        model.search();
        assertEquals(ContactsViewModel.Status.LIMITED, model.getState().getValue().status);

        repo.ioFailure = new IOException("timeout");
        model.refresh();
        assertEquals(ContactsViewModel.Status.OFFLINE, model.getState().getValue().status);

        repo.ioFailure = new ContactsDataRepository.Failure(401);
        model.refresh();
        assertEquals(ContactsViewModel.Status.EXPIRED, model.getState().getValue().status);
        assertEquals(1, rechecks.get());
        assertFalse(model.getState().getValue().signedIn);
    }

    @Test public void addsRemovesAndOpensDirectConversation() {
        repo.lookupResult = new ContactCandidate(PEER, "Binh", "0900000002", false);
        model.editPhone("0900000002");
        model.search();
        model.addCandidate();
        assertEquals(1, model.getContacts().getValue().size());
        assertTrue(model.getState().getValue().alreadyAdded);
        assertEquals(R.string.contacts_added, model.getState().getValue().searchMessageRes);

        model.openDirectConversation(PEER);
        assertEquals(1, repo.openCalls);
        assertEquals(CONV, model.getOpenedConversation().getValue().id);
        model.consumeOpenedConversation();
        assertNull(model.getOpenedConversation().getValue());

        model.removeContact(PEER);
        assertTrue(model.getContacts().getValue().isEmpty());
        assertFalse(model.getState().getValue().alreadyAdded);
    }

    @Test public void ignoresStaleWorkerResultAfterSignOut() {
        List<Runnable> queued = new ArrayList<>();
        ContactsViewModel asyncModel = new ContactsViewModel(repo, queued::add, Runnable::run, rechecks::incrementAndGet);
        asyncModel.onSessionChanged(Session.VALID);
        asyncModel.editPhone("0900000002");
        repo.lookupResult = new ContactCandidate(PEER, "Binh", "0900000002", false);
        asyncModel.search();
        assertFalse(queued.isEmpty());

        asyncModel.onSessionChanged(Session.SIGNED_OUT);
        for (Runnable r : queued) r.run();
        assertNull(asyncModel.getState().getValue().found);
        assertEquals(ContactsViewModel.Status.SIGN_IN, asyncModel.getState().getValue().status);
    }

    @Test public void refreshRequestedDuringBusyIsRetriedOnceAfterCurrentRequest() {
        StubRepo fake = new StubRepo();
        List<Runnable> queued = new ArrayList<>();
        ContactsViewModel asyncModel = new ContactsViewModel(fake, queued::add, Runnable::run, () -> {});
        asyncModel.onSessionChanged(Session.VALID);
        asyncModel.refresh();
        asyncModel.refresh();
        assertEquals(1, queued.size());
        queued.remove(0).run();
        assertEquals(1, fake.refreshCalls);
        assertEquals(1, queued.size());
        queued.remove(0).run();
        assertEquals(2, fake.refreshCalls);
        assertTrue(queued.isEmpty());
    }

    @Test public void queuedRefreshIsDiscardedWhenSessionEnds() {
        StubRepo fake = new StubRepo();
        List<Runnable> queued = new ArrayList<>();
        ContactsViewModel asyncModel = new ContactsViewModel(fake, queued::add, Runnable::run, () -> {});
        asyncModel.onSessionChanged(Session.VALID);
        asyncModel.refresh();
        asyncModel.onSessionChanged(Session.SIGNED_OUT);
        queued.remove(0).run();
        assertEquals(0, fake.refreshCalls);
        assertTrue(queued.isEmpty());
        assertEquals(ContactsViewModel.Status.SIGN_IN, asyncModel.getState().getValue().status);
    }

    @Test public void reconnectDuringRefreshSchedulesAnotherSync() {
        StubRepo fake = new StubRepo();
        List<Runnable> queued = new ArrayList<>();
        ContactsViewModel asyncModel = new ContactsViewModel(fake, queued::add, Runnable::run, () -> {});
        asyncModel.onSessionChanged(Session.OFFLINE);
        asyncModel.onSessionChanged(Session.VALID);
        queued.remove(0).run();
        assertEquals(1, queued.size());
        queued.remove(0).run();
        assertEquals(2, fake.refreshCalls);
    }
}
