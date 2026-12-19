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

public class ContactsSessionTest {
    private static final String USER_A = UUID.randomUUID().toString();
    private static final String USER_B = UUID.randomUUID().toString();
    private static final String PEER_1 = UUID.randomUUID().toString();
    private static final String DIRECT_1 = UUID.randomUUID().toString();

    private static final class FakeRepository implements ContactsDataRepository {
        String current = USER_A;
        final MutableLiveData<List<SavedContact>> contactsA = new MutableLiveData<>(Collections.emptyList());
        final MutableLiveData<List<DirectConversation>> directsA = new MutableLiveData<>(Collections.emptyList());
        final MutableLiveData<List<SavedContact>> contactsB = new MutableLiveData<>(Collections.emptyList());
        final MutableLiveData<List<DirectConversation>> directsB = new MutableLiveData<>(Collections.emptyList());
        boolean failNetwork;

        @Override public LiveData<List<SavedContact>> contacts(String owner) {
            return USER_A.equals(owner) ? contactsA : contactsB;
        }

        @Override public LiveData<List<DirectConversation>> directConversations(String owner) {
            return USER_A.equals(owner) ? directsA : directsB;
        }

        @Override public String currentAccount() { return current; }

        @Override public void refreshAll(String owner) throws IOException {
            if (failNetwork) throw new IOException("offline");
        }

        @Override public ContactCandidate lookup(String owner, String phone) {
            return new ContactCandidate(PEER_1, "Minh", phone, false);
        }

        @Override public void addContact(String owner, String userId) {
            List<SavedContact> next = new ArrayList<>(contacts(owner).getValue());
            next.add(new SavedContact(owner, userId, "Minh", "0900000001", 100));
            (USER_A.equals(owner) ? contactsA : contactsB).setValue(next);
        }

        @Override public void removeContact(String owner, String userId) {
            List<SavedContact> next = new ArrayList<>(contacts(owner).getValue());
            next.removeIf(c -> c.userId.equals(userId));
            (USER_A.equals(owner) ? contactsA : contactsB).setValue(next);
        }

        @Override public DirectConversation openDirect(String owner, String peerUserId) {
            DirectConversation direct = new DirectConversation(owner, DIRECT_1, peerUserId, "Minh", "0900000001", 200);
            (USER_A.equals(owner) ? directsA : directsB).setValue(Collections.singletonList(direct));
            return direct;
        }
    }

    private FakeRepository repo;
    private ContactsViewModel model;
    private AtomicInteger rechecks;

    @Before public void setup() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override public void executeOnDiskIO(Runnable task) { task.run(); }
            @Override public void postToMainThread(Runnable task) { task.run(); }
            @Override public boolean isMainThread() { return true; }
        });
        repo = new FakeRepository();
        rechecks = new AtomicInteger();
        model = new ContactsViewModel(repo, Runnable::run, Runnable::run, rechecks::incrementAndGet);
        model.getContacts().observeForever(ignored -> {});
        model.getConversations().observeForever(ignored -> {});
    }

    @After public void finish() { ArchTaskExecutor.getInstance().setDelegate(null); }

    private void addAndOpen() {
        model.editPhone("0900000001");
        model.search();
        model.addCandidate();
        model.openDirectConversation(PEER_1);
    }

    @Test public void signingOutAndSwitchingAccountIsolatesContactsAndConversations() {
        model.onSessionChanged(Session.VALID);
        addAndOpen();
        assertEquals(1, model.getContacts().getValue().size());
        assertEquals(1, model.getConversations().getValue().size());

        int before = model.getResetVersion().getValue();
        repo.current = null;
        model.onSessionChanged(Session.SIGNED_OUT);
        assertTrue(model.getContacts().getValue().isEmpty());
        assertTrue(model.getConversations().getValue().isEmpty());
        assertNull(model.getState().getValue().found);
        assertNull(model.getOpenedConversation().getValue());
        assertEquals(ContactsViewModel.Status.SIGN_IN, model.getState().getValue().status);
        assertTrue(model.getResetVersion().getValue() > before);

        repo.current = USER_B;
        model.onSessionChanged(Session.VALID);
        assertTrue(model.getContacts().getValue().isEmpty());
        assertTrue(model.getConversations().getValue().isEmpty());
    }

    @Test public void offlineKeepsScopedCacheWhileRejectedClearsAndLocks() {
        model.onSessionChanged(Session.VALID);
        addAndOpen();
        int version = model.getResetVersion().getValue();
        repo.failNetwork = true;
        model.onSessionChanged(Session.OFFLINE);
        assertEquals(version, (int) model.getResetVersion().getValue());
        assertEquals(1, model.getContacts().getValue().size());
        assertEquals(1, model.getConversations().getValue().size());

        repo.failNetwork = false;
        model.onSessionChanged(Session.VALID);
        assertEquals(version, (int) model.getResetVersion().getValue());
        assertEquals(1, model.getConversations().getValue().size());

        model.onSessionChanged(Session.REJECTED);
        assertTrue(model.getContacts().getValue().isEmpty());
        assertTrue(model.getConversations().getValue().isEmpty());
        assertEquals(ContactsViewModel.Status.EXPIRED, model.getState().getValue().status);
        assertTrue(model.getResetVersion().getValue() > version);
        assertEquals(R.string.ac_expired, model.getState().getValue().status.messageRes);
    }
}
