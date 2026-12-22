package vn.edu.course.studytalk.data.chat;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface OutboxDao {
    @Insert void insert(OutboxItem item);

    @Query("SELECT * FROM chat_outbox WHERE accountId=:account AND conversationId=:room ORDER BY createdAt, clientMessageId")
    LiveData<List<OutboxItem>> observe(String account, String room);

    @Query("SELECT * FROM chat_outbox WHERE accountId=:account AND state='QUEUED' ORDER BY createdAt, clientMessageId LIMIT 1")
    OutboxItem next(String account);

    @Query("SELECT * FROM chat_outbox WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id")
    OutboxItem find(String account, String room, String id);

    @Query("UPDATE chat_outbox SET state=:state, errorCode=:code WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id")
    int setState(String account, String room, String id, String state, int code);

    @Query("DELETE FROM chat_outbox WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id")
    int delete(String account, String room, String id);
}
