package vn.edu.course.studytalk.data.conversations;

import java.util.List;
import vn.edu.course.studytalk.data.contacts.Contact;

public interface ConversationRepository {
    Conversation getOrCreateDirect(Contact contact);
    List<Conversation> getConversations();
}
