package vn.edu.course.studytalk.ui.groups;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import vn.edu.course.studytalk.data.groups.GroupRealtime;

/** Owned by MainActivity across tab changes and rotations. Holds no Activity or JWT. */
public final class GroupRealtimeViewModel extends AndroidViewModel {
    private final MutableLiveData<GroupRealtime.State> state = new MutableLiveData<>();
    private final GroupRealtime connection;
    private Runnable rejected;
    private final MutableLiveData<String> read = new MutableLiveData<>();
    private final MutableLiveData<String> chat = new MutableLiveData<>();
    private final MutableLiveData<String> removed = new MutableLiveData<>();
    private final MutableLiveData<String> feed = new MutableLiveData<>();
    public static final class Invitation {
        public final String conversationId, callId;
        Invitation(String conversationId, String callId) { this.conversationId = conversationId; this.callId = callId; }
    }
    private final MutableLiveData<Invitation> call = new MutableLiveData<>();

    public LiveData<String> read() { return read; }
    public LiveData<String> chat() { return chat; }
    public LiveData<String> removed() { return removed; }
    public LiveData<String> feed() { return feed; }
    public LiveData<Invitation> call() { return call; }

    public GroupRealtimeViewModel(Application app) {
        super(app);
        connection = GroupRealtime.create(app, update -> {
            // A rejection is an event, not a value to replay after rotation or a new login.
            if (update == GroupRealtime.State.REJECTED) rejected.run();
            else state.setValue(update);
        });
        connection.onRead(id -> { read.setValue(id); read.setValue(null); });
        connection.onChat((id, revoked) -> {
            MutableLiveData<String> event = revoked ? removed : chat;
            event.setValue(id);
            event.setValue(null);
        });
        connection.onFeed(id -> { feed.setValue(id); feed.setValue(null); });
        connection.onCall((id, callId) -> { call.setValue(new Invitation(id, callId)); call.setValue(null); });
    }

    public LiveData<GroupRealtime.State> state() { return state; }

    public void onProfile(java.util.function.BiConsumer<String, Long> callback) {
        connection.onProfile(callback);
    }

    public void onRejected(Runnable callback) { rejected = callback; }

    public void setActive(boolean active) {
        connection.setActive(active);
        if (!active) state.setValue(null);
    }

    @Override protected void onCleared() {
        connection.setActive(false);
    }
}
