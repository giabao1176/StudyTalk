package vn.edu.course.studytalk.ui.chat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;

/** Owned by the main thread. The server orders ISO UTC timestamps then message UUIDs. */
final class Timeline {
    private static final Pattern BLANK = Pattern.compile("[\\p{IsWhite_Space}\\uFEFF]*");
    private static final Pattern INVALID = Pattern.compile("[\\p{Cs}\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f-\\x9f]");
    final Map<String, Message> sent = new TreeMap<>();
    final Map<String, Draft> failed = new LinkedHashMap<>();
    Draft sending;

    static boolean valid(String text) {
        return text != null && text.codePointCount(0, text.length()) <= 4000
                && !BLANK.matcher(text).matches() && !INVALID.matcher(text).find();
    }

    void accept(Message message, String user) {
        sent.put(message.createdAt + message.id, message);
        if (message.senderId.equals(user)) {
            failed.remove(message.clientMessageId);
            if (sending != null && sending.clientMessageId.equals(message.clientMessageId)) sending = null;
        }
    }

    void fail() {
        if (sending != null) failed.put(sending.clientMessageId, sending);
        sending = null;
    }

    boolean retry(Draft draft) {
        if (sending != null || failed.get(draft.clientMessageId) != draft) return false;
        sending = failed.remove(draft.clientMessageId);
        return true;
    }
}
