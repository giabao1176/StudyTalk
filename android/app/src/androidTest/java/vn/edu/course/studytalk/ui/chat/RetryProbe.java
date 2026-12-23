package vn.edu.course.studytalk.ui.chat;

import androidx.recyclerview.widget.RecyclerView;

/** Read the actual failed row without exposing a production accessor or message contents. */
public final class RetryProbe {
    private RetryProbe() {}

    public static String failedId(RecyclerView messages) {
        ChatAdapter adapter = (ChatAdapter) messages.getAdapter();
        for (ChatAdapter.Row row : adapter.getCurrentList()) {
            if (row.retry != null) return row.retry.clientMessageId;
        }
        throw new AssertionError("No retryable message");
    }
}
