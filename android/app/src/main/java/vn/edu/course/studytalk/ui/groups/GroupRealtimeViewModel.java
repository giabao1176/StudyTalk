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

    public GroupRealtimeViewModel(Application app) {
        super(app);
        connection = GroupRealtime.create(app, state::setValue);
    }

    public LiveData<GroupRealtime.State> state() { return state; }

    public void setActive(boolean active) {
        connection.setActive(active);
        if (!active) state.setValue(null);
    }

    @Override protected void onCleared() {
        connection.setActive(false);
    }
}
