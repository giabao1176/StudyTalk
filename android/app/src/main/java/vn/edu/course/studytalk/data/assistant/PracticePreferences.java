package vn.edu.course.studytalk.data.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;

/** Only local flags and the latest score. No copy of the history, prompt or authentication data. */
public final class PracticePreferences {
    private final SharedPreferences file;

    public PracticePreferences(Context context, String owner) {
        file = context.getSharedPreferences("ai.practice." + owner, Context.MODE_PRIVATE);
        file.getAll(); // Warm the file on the assistant worker before the UI can access it.
    }

    private static String key(Entry row, String field) {
        return row.id + "." + row.createdAt + "." + field;
    }

    public int get(Entry row, String field) {
        return file.getInt(key(row, field), -1);
    }

    public void set(Entry row, String field, int value) {
        SharedPreferences.Editor edit = file.edit();
        if (value < 0) edit.remove(key(row, field));
        else edit.putInt(key(row, field), value);
        edit.apply();
    }

    public void clear() { file.edit().clear().apply(); }
}
