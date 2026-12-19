package vn.edu.course.studytalk.ui.chat;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;
import vn.edu.course.studytalk.data.chat.ChatRepository.Page;

import static org.junit.Assert.*;

public class TimelineTest {
    private static Message message(String id, String sender, Draft draft) {
        Message message = new Message();
        message.id = id;
        message.senderId = sender;
        message.createdAt = "2026-12-18T00:00:00.000Z";
        message.body = draft.body;
        message.clientMessageId = draft.clientMessageId;
        return message;
    }

    @Test public void textLimitsCountUnicodeCodePointsAndAllowMultipleLines() {
        assertFalse(Timeline.valid(null));
        assertFalse(Timeline.valid(""));
        assertFalse(Timeline.valid("\n \u00a0\uFEFF"));
        assertFalse(Timeline.valid("a\0"));
        assertFalse(Timeline.valid("\ud800"));
        assertTrue(Timeline.valid("Học Java\ncùng nhóm 🎓"));
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 4000; i++) text.append("🎓");
        assertTrue(Timeline.valid(text.toString()));
        assertFalse(Timeline.valid(text + "a"));
    }

    @Test public void retryKeepsKeyAndResponseCanAlsoArriveInHistory() {
        Timeline timeline = new Timeline();
        Draft draft = new Draft("Hello");
        timeline.sending = draft;
        timeline.fail();
        assertTrue(timeline.retry(draft));
        assertSame(draft, timeline.sending);
        assertFalse(timeline.retry(draft));
        Message message = message("1", "me", draft);
        timeline.accept(message, "me");
        timeline.accept(message, "me");
        assertNull(timeline.sending);
        assertTrue(timeline.failed.isEmpty());
        assertEquals(1, timeline.sent.size());
    }

    @Test public void onlyOwnHistoryCanAcknowledgeFailedDraftAndOrderIsStable() {
        Timeline timeline = new Timeline();
        Draft draft = new Draft("Hello");
        timeline.sending = draft;
        timeline.fail();
        Message other = message("b", "other", draft);
        Message mine = message("a", "me", draft);
        timeline.accept(other, "me");
        assertFalse(timeline.failed.isEmpty());
        timeline.accept(mine, "me");
        assertFalse(timeline.retry(draft));
        assertEquals(Arrays.asList(mine, other), new ArrayList<>(timeline.sent.values()));
    }

    private static Page page(String id, String next) {
        Page page = new Page();
        page.items = Collections.singletonList(message(id, "me", new Draft(id)));
        page.nextCursor = next;
        return page;
    }

    @Test public void reconnectReadsAllMissingPagesAndStopsAtKnownMessage() throws IOException {
        List<String> reads = new ArrayList<>();
        Page result = ChatViewModel.catchUp(cursor -> {
            reads.add(cursor);
            if (cursor == null) return page("3", "3");
            if (cursor.equals("3")) return page("2", "2");
            return page("1", "1");
        }, null, "1");
        assertEquals(Arrays.asList(null, "3", "2"), reads);
        assertEquals(3, result.items.size());
    }

    @Test(expected = IOException.class)
    public void circularServerCursorCannotCauseAnUnboundedRefresh() throws IOException {
        ChatViewModel.catchUp(cursor -> page("2", "2"), null, "1");
    }
}
