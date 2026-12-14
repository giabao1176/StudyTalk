package vn.edu.course.studytalk.data.conversations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import vn.edu.course.studytalk.data.contacts.Contact;

/** Chỉ lưu trong bộ nhớ và không kết nối người dùng thật. */
public final class SampleConversationRepository implements ConversationRepository {
    private final List<Conversation> conversations = new ArrayList<>();

    @Override public Conversation getOrCreateDirect(Contact contact) {
        if (contact == null || contact.id == null || contact.id.trim().isEmpty()) {
            throw new IllegalArgumentException("Contact must have an ID");
        }
        for (Conversation conversation : conversations) {
            if (conversation.contactId.equals(contact.id)) return conversation;
        }
        Conversation conversation = new Conversation("sample-direct-" + contact.id, contact.id, contact.name);
        conversations.add(conversation);
        return conversation;
    }

    @Override public List<Conversation> getConversations() {
        return Collections.unmodifiableList(new ArrayList<>(conversations));
    }
}
