package vn.edu.course.studytalk.ui.contacts;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import vn.edu.course.studytalk.data.contacts.Contact;
import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;
import static org.junit.Assert.*;

public class ContactsSessionTest {
    private ContactsViewModel model;

    @Before public void setup() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override public void executeOnDiskIO(Runnable task) { task.run(); }
            @Override public void postToMainThread(Runnable task) { task.run(); }
            @Override public boolean isMainThread() { return true; }
        });
        model = new ContactsViewModel();
    }
    @After public void finish() { ArchTaskExecutor.getInstance().setDelegate(null); }

    private void addSample() {
        model.search("0900000001");
        Contact found = model.getState().getValue().found;
        assertNotNull(found);
        model.add();
        model.openDirectConversation(found);
    }
    private void assertEmpty() {
        assertTrue(model.getState().getValue().contacts.isEmpty());
        assertTrue(model.getConversations().isEmpty());
        assertNull(model.getState().getValue().found);
    }

    @Test public void signingOutAndChangingAccountClearsDemoData() {
        model.onSessionChanged(Session.VALID);
        addSample();
        model.onSessionChanged(Session.SIGNED_OUT);
        assertEmpty();
        addSample(); // The demo tab can also be used while signed out.
        model.onSessionChanged(Session.VALID);
        assertEmpty();
    }

    @Test public void revokedSessionClearsDataButOfflineKeepsIt() {
        model.onSessionChanged(Session.VALID);
        addSample();
        int version = model.getResetVersion().getValue();
        model.onSessionChanged(Session.OFFLINE);
        model.onSessionChanged(Session.VALID);
        assertEquals(version, (int) model.getResetVersion().getValue());
        assertEquals(1, model.getConversations().size());
        model.onSessionChanged(Session.REJECTED);
        assertEmpty();
        assertTrue(model.getResetVersion().getValue() > version);
    }
}
