package vn.edu.course.studytalk.data.groups;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {GroupConversation.class, GroupMembership.class}, version = 1, exportSchema = false)
public abstract class GroupDatabase extends RoomDatabase {
    private static GroupDatabase instance;

    public abstract GroupDao groups();

    public static synchronized GroupDatabase get(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(), GroupDatabase.class,
                    "studytalk-groups.db").build();
        }
        return instance;
    }
}
