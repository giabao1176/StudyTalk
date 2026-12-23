package vn.edu.course.studytalk.ui.chat;

import androidx.recyclerview.widget.RecyclerView;

/** Match the queued row to the server acknowledgement, excluding optimistic drafts. */
public final class RetryProbe {
    private RetryProbe() {}

    public static String queuedId(RecyclerView messages, String body) {
        ChatAdapter adapter = (ChatAdapter) messages.getAdapter();
        for (ChatAdapter.Row row : adapter.getCurrentList()) {
            if (row.queued != null && "QUEUED".equals(row.queued.state) && body.equals(row.body)) {
                return row.queued.clientMessageId;
            }
        }
        return null;
    }

    public static boolean delivered(RecyclerView messages, String body, String clientId) {
        ChatAdapter adapter = (ChatAdapter) messages.getAdapter();
        for (ChatAdapter.Row row : adapter.getCurrentList()) {
            if (body.equals(row.body) && row.message != null && row.message.id != null
                    && (clientId == null || clientId.equals(row.message.clientMessageId))) return true;
        }
        return false;
    }
}
