package vn.edu.course.studytalk.ui.chat;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import vn.edu.course.studytalk.data.chat.ChatRepository.Room;
import static org.junit.Assert.assertEquals;

public class ConversationListTest {
    private Room room(String id, String name, String time) {
        Room room = new Room(); room.id = id; room.name = name; room.lastMessageAt = time;
        return room;
    }

    @Test public void sortsNewestFirstAndFiltersVietnameseNamesWithoutAccents() {
        Room empty = room("a", "Đặng Huy", null);
        Room old = room("b", "Nhóm học", "2026-12-19T10:00:00.000Z");
        Room latest = room("c", "Đặng Hải", "2026-12-20T10:00:00.000Z");
        List<Room> rooms = Arrays.asList(empty, old, latest);
        assertEquals(Arrays.asList(latest, old, empty), ConversationList.filterAndSort(rooms, ""));
        assertEquals(Arrays.asList(latest, empty), ConversationList.filterAndSort(rooms, "dang"));
        assertEquals(0, ConversationList.filterAndSort(rooms, "khong co").size());
        assertEquals(Arrays.asList(empty, old, latest), rooms);
    }
}
