package vn.edu.course.studytalk.ui.account;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import retrofit2.Response;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.chat.OutboxScheduler;

public final class AccountViewModel extends AndroidViewModel {
    public enum Session {
        CHECKING, SIGNED_OUT, VALID, OFFLINE, REJECTED;

        public boolean allowsData() { return this == VALID || this == OFFLINE; }
    }

    private final AccountRepository repo;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    final MutableLiveData<Integer> message = new MutableLiveData<>();
    private final MutableLiveData<Session> session = new MutableLiveData<>(Session.CHECKING);
    private boolean recheckPending;
    AccountRepository.User user;
    boolean registering, busy, retry;
    // Only retained in memory while the Activity is recreated for configuration changes.
    String rotationPhone, rotationName;
    boolean rotationRegistering, hasRotationDraft;

    public AccountViewModel(Application app) {
        super(app);
        repo = new AccountRepository(app);
        run("restore", "", "", "");
    }

    // A protected request returned 401 or the socket closed with 4401. Lock before GET /me.
    public void recheckSession() {
        if (worker.isShutdown() || !session.getValue().allowsData()) return;
        repo.store.setRejected(true);
        user = null;
        retry = true;
        session.setValue(Session.REJECTED);
        // Several screens can report the same rejection while a profile edit is in flight.
        if (busy) {
            recheckPending = true;
            message.setValue(R.string.ac_expired);
            return;
        }
        run("restore", "", "", "");
    }

    // Consumers must still read SessionStore on a worker and authenticate with the server.
    public void profileUpdated(String userId, String displayName) {
        if (user != null && user.id.equals(userId)) user.displayName = displayName;
    }

    public String accountId() { return session.getValue().allowsData() && user != null ? user.id : null; }

    public String displayName() {
        return session.getValue() == Session.VALID && user != null ? user.displayName : null;
    }

    public LiveData<Session> session() { return session; }

    // Worker results are published together on main, only after checking for a newer rejection.
    private static final class Pending {
        AccountRepository.User user;
        boolean retry;
    }

    void run(String action, String phone, String password, String name) {
        if (busy) return;
        busy = true;
        if (action.equals("logout")) session.setValue(Session.SIGNED_OUT);
        message.setValue(R.string.ac_loading);
        Pending pending = new Pending();
        pending.user = user;
        worker.execute(() -> {
            int result;
            try {
                result = perform(action, phone, password, name, pending);
            } catch (Exception failure) {
                if (failure instanceof java.net.ConnectException ||
                        failure instanceof java.net.SocketTimeoutException ||
                        failure instanceof java.net.UnknownHostException ||
                        failure instanceof java.net.NoRouteToHostException) {
                    result = R.string.ac_unreachable;
                } else if (failure instanceof java.security.GeneralSecurityException) {
                    result = R.string.ac_storage;
                } else {
                    result = R.string.ac_network;
                }
                if (action.equals("restore")) pending.retry = true;
                if (action.equals("logout")) result = R.string.ac_local;
            }
            if (action.equals("logout")) {
                repo.store.clear();
                pending.user = null;
            }
            final int notice = result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                busy = false;
                if (worker.isShutdown()) return;
                if (recheckPending && notice != R.string.ac_expired) {
                    // An earlier edit or restore cannot clear a newer rejection.
                    recheckPending = false;
                    user = null;
                    retry = true;
                    run("restore", "", "", "");
                    return;
                }
                recheckPending = false;
                user = pending.user;
                retry = pending.retry;
                if (user != null || action.equals("logout")) registering = false;
                if (action.equals("restore") && notice == 0 && user != null && repo.store.rejected()) {
                    repo.store.setRejected(false);
                }
                Session next = repo.store.rejected() ? Session.REJECTED
                        : user != null ? Session.VALID : retry ? Session.OFFLINE : Session.SIGNED_OUT;
                if (next != session.getValue()) session.setValue(next);
                if (user != null && (action.equals("restore") || action.equals("login") || action.equals("register"))) {
                    try { OutboxScheduler.schedule(getApplication(), user.id); }
                    catch (RuntimeException ignored) { /* queued entries remain on disk */ }
                }
                message.setValue(notice);
            });
        });
    }

    private int perform(String action, String phone, String password, String name, Pending pending) throws Exception {
        Map<String,String> args = new HashMap<>();
        boolean auth = action.equals("register") || action.equals("login");
        if (auth) {
            if (!phone.matches("0[0-9]{9}")) return R.string.ac_bad_phone;
            if (password.length() < 8 || password.length() > 128) return R.string.ac_bad_pass;
            args.put("phone", phone);
            args.put("password", password);
        }
        if (action.equals("register") || action.equals("edit")) {
            if (name.isEmpty() || name.length() > 60) return R.string.ac_bad_name;
            args.put("displayName", name);
        }
        if (action.equals("password")) {
            if (phone.length() < 8 || phone.length() > 128 || password.length() < 8 || password.length() > 128
                    || phone.equals(password)) return R.string.ac_password_invalid;
            args.put("currentPassword", phone);
            args.put("newPassword", password);
        }
        Response<AccountRepository.Result> response = repo.request(action, args);
        if (response == null) {
            pending.user = null;
            return 0;
        }
        if (response.code() == 401) {
            if (auth) return R.string.ac_wrong;
            repo.store.clear();
            pending.user = null;
            return action.equals("logout") ? 0 : R.string.ac_expired;
        }
        if (!response.isSuccessful()) {
            if (action.equals("restore")) pending.retry = true;
            if (action.equals("logout")) return R.string.ac_local;
            if (action.equals("password") && response.code() == 403) return R.string.ac_password_wrong;
            if (action.equals("password") && response.code() == 409) return R.string.ac_password_conflict;
            if (response.code() == 409) return R.string.ac_duplicate;
            if (response.code() == 429) return R.string.ac_limit;
            return R.string.ac_server;
        }
        if (action.equals("logout")) return 0;
        AccountRepository.Result data = response.body();
        if (data == null || data.user == null) throw new java.io.IOException();
        if (auth) repo.store.save(data.token);
        pending.user = data.user;
        return action.equals("edit") ? R.string.ac_saved : action.equals("password") ? R.string.ac_password_changed : 0;
    }

    @Override protected void onCleared() { worker.shutdown(); }
}
