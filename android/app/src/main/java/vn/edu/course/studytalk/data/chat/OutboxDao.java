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

    @Query("SELECT localFile FROM chat_outbox WHERE localFile IS NOT NULL")
    List<String> localFiles();

    @Query("UPDATE chat_outbox SET state=:state, errorCode=:code WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id")
    int setState(String account, String room, String id, String state, int code);

    @Query("DELETE FROM chat_outbox WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id")
    int delete(String account, String room, String id);

    @Query("UPDATE chat_outbox SET state='SENDING', errorCode=0 WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id AND state='QUEUED'")
    int claim(String account, String room, String id);

    @Query("UPDATE chat_outbox SET state='QUEUED' WHERE accountId=:account AND state='SENDING'")
    int recover(String account);

    @Query("UPDATE chat_outbox SET state=:state, errorCode=:code WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id AND state='SENDING'")
    int finishAttempt(String account, String room, String id, String state, int code);

    @Query("UPDATE chat_outbox SET state='QUEUED', errorCode=0 WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id AND state='FAILED'")
    int retry(String account, String room, String id);

    @Query("DELETE FROM chat_outbox WHERE accountId=:account AND conversationId=:room AND clientMessageId=:id AND state=:expected")
    int deleteIfState(String account, String room, String id, String expected);
}
