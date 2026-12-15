package vn.edu.course.studytalk.data.contacts;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {SavedContact.class, DirectConversation.class}, version = 1, exportSchema = false)
public abstract class ContactsDatabase extends RoomDatabase {
    private static ContactsDatabase instance;

    public abstract ContactsDao contacts();

    public static synchronized ContactsDatabase get(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(), ContactsDatabase.class,
                    "studytalk-contacts.db").build();
        }
        return instance;
    }
}
