package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import java.util.UUID;

/** Proposed shared argument for group detail and a future, reviewed Chat destination.
 * The argument identifies a conversation. Chat must still verify current membership. */
public final class GroupChatContract {
    public static final String CONVERSATION_ID = "conversationId";

    private GroupChatContract() {}

    static String canonicalId(String id) {
        if (id == null || !UUID.fromString(id).toString().equals(id)) {
            throw new IllegalArgumentException("Expected a canonical conversation UUID");
        }
        return id;
    }

    public static Bundle arguments(String conversationId) {
        Bundle args = new Bundle();
        args.putString(CONVERSATION_ID, canonicalId(conversationId));
        return args;
    }
}
