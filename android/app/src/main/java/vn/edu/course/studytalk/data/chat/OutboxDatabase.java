package vn.edu.course.studytalk.data.chat;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/** Separate database avoids changing the schema of group and contact caches. */
@Database(entities = {OutboxItem.class}, version = 1, exportSchema = false)
public abstract class OutboxDatabase extends RoomDatabase {
    private static OutboxDatabase instance;
    public abstract OutboxDao outbox();

    public static synchronized OutboxDatabase get(Context context) {
        if (instance == null) instance = Room.databaseBuilder(context.getApplicationContext(),
                OutboxDatabase.class, "studytalk-chat-outbox.db").build();
        return instance;
    }
}
