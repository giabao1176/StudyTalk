package vn.edu.course.studytalk.ui.chat;

import org.junit.Test;
import vn.edu.course.studytalk.data.chat.ChatRepository;
import vn.edu.course.studytalk.data.feed.FeedRepository;
import static org.junit.Assert.*;

public class FileAcknowledgementTest {
    @Test public void retryIsOfferedForTransientFailuresOnly() {
        for (int code : new int[]{0, 408, 429, 500, 503}) assertTrue(ChatViewModel.retryableFileFailure(code));
        for (int code : new int[]{400, 401, 403, 404, 409, 413}) assertFalse(ChatViewModel.retryableFileFailure(code));
    }
    @Test public void onlySameAccountAndRequestAcknowledgePendingFile() {
        ChatRepository.FileDraft pending = new ChatRepository.FileDraft(
                new FeedRepository.AttachmentPayload("notes.txt", "text/plain", "bm90ZXM="));
        ChatRepository.Message message = new ChatRepository.Message();
        message.senderId = "other";
        message.clientMessageId = pending.clientMessageId;
        assertFalse(ChatViewModel.acknowledgesFile(pending, message, "me"));
        message.senderId = "me";
        message.clientMessageId = "another-request";
        assertFalse(ChatViewModel.acknowledgesFile(pending, message, "me"));
        message.clientMessageId = pending.clientMessageId;
        assertTrue(ChatViewModel.acknowledgesFile(pending, message, "me"));
        assertFalse(ChatViewModel.acknowledgesFile(null, message, "me"));
    }
}
