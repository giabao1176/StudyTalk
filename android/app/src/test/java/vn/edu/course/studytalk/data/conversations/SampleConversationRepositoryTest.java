package vn.edu.course.studytalk.data.conversations;

import org.junit.Test;
import static org.junit.Assert.*;
import vn.edu.course.studytalk.data.contacts.Contact;

public class SampleConversationRepositoryTest {
    @Test public void reuseDirectConversationForSameContact() {
        SampleConversationRepository repo = new SampleConversationRepository();
        Contact contact = new Contact("one", "Minh", "0900000001");
        Conversation first = repo.getOrCreateDirect(contact);
        assertSame(first, repo.getOrCreateDirect(contact));
        assertEquals(1, repo.getConversations().size());
        assertEquals("one", first.contactId);
    }

    @Test public void differentContactsHaveDifferentConversations() {
        SampleConversationRepository repo = new SampleConversationRepository();
        Conversation first = repo.getOrCreateDirect(new Contact("one", "Minh", "1"));
        Conversation second = repo.getOrCreateDirect(new Contact("two", "An", "2"));
        assertNotEquals(first.id, second.id);
        assertEquals(2, repo.getConversations().size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectMissingContact() {
        new SampleConversationRepository().getOrCreateDirect(null);
    }

    @Test public void earlierSnapshotsDoNotChange() {
        SampleConversationRepository repo = new SampleConversationRepository();
        java.util.List<Conversation> snapshot = repo.getConversations();
        repo.getOrCreateDirect(new Contact("one", "Minh", "1"));
        assertTrue(snapshot.isEmpty());
    }
}
