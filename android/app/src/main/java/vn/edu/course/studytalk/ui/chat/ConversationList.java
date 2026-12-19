package vn.edu.course.studytalk.ui.chat;

import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import vn.edu.course.studytalk.data.chat.ChatRepository.Room;

final class ConversationList {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private ConversationList() { }

    static List<Room> filterAndSort(List<Room> rooms, String query) {
        String term = normalize(query);
        List<Room> result = new ArrayList<>();
        for (Room room : rooms) if (normalize(room.name).contains(term)) result.add(room);
        result.sort((a, b) -> {
            if (a.lastMessageAt == null && b.lastMessageAt != null) return 1;
            if (a.lastMessageAt != null && b.lastMessageAt == null) return -1;
            if (a.lastMessageAt != null) {
                int time = Instant.parse(b.lastMessageAt).compareTo(Instant.parse(a.lastMessageAt));
                if (time != 0) return time;
            }
            return a.id.compareTo(b.id);
        });
        return result;
    }

    private static String normalize(String input) {
        if (input == null) return "";
        String lower = input.trim().toLowerCase(Locale.ROOT).replace('\u0111', 'd');
        return ACCENTS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }
}
