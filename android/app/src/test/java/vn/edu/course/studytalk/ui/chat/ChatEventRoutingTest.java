package vn.edu.course.studytalk.ui.chat;

import org.junit.Test;
import static org.junit.Assert.*;

public class ChatEventRoutingTest {
    @Test public void messageUpdatesConversationListOrCurrentRoomOnly() {
        assertTrue(ChatViewModel.shouldRefreshForMessage(null, "room-a"));
        assertTrue(ChatViewModel.shouldRefreshForMessage("room-a", "room-a"));
        assertFalse(ChatViewModel.shouldRefreshForMessage("room-a", "room-b"));
        assertFalse(ChatViewModel.shouldRefreshForMessage(null, null));
    }
}
