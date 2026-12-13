package vn.edu.course.studytalk.data.contacts;

import org.junit.Test;
import static org.junit.Assert.*;

public class SampleContactRepositoryTest {
    @Test public void searchFindsOnlyMatchingPhone() {
        SampleContactRepository repo = new SampleContactRepository();
        assertEquals("Minh", repo.findByPhone("0900000001").name);
        assertNull(repo.findByPhone("0900000999"));
    }

    @Test public void duplicateContactIsNotAddedAgain() {
        SampleContactRepository repo = new SampleContactRepository();
        Contact contact = repo.findByPhone("0900000001");
        assertTrue(repo.addContact(contact));
        assertFalse(repo.addContact(contact));
        assertFalse(repo.addContact(null));
        assertEquals(1, repo.getContacts().size());
    }
}
