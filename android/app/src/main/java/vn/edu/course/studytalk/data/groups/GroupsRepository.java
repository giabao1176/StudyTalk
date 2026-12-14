package vn.edu.course.studytalk.data.groups;

import androidx.lifecycle.LiveData;
import java.io.IOException;
import java.util.List;

/** Only the LiveData factories run on the UI thread. Calls and cache writes run serially on a worker. */
public interface GroupsRepository {
    LiveData<List<GroupConversation>> groups(String owner);
    LiveData<List<GroupMembership>> members(String owner, String id);
    String currentAccount() throws IOException;
    void refresh(String owner, String id) throws IOException;
    void create(String owner, String name, String key) throws IOException;
    void rename(String owner, String id, String name) throws IOException;
    GroupCandidate lookup(String owner, String id, String phone) throws IOException;
    void add(String owner, String id, String userId) throws IOException;
    void remove(String owner, String id, String userId) throws IOException;

    final class Failure extends IOException {
        public final int status;
        public Failure(int status) {
            this.status = status;
        }
    }
}
