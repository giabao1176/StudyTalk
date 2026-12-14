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

public final class AccountViewModel extends AndroidViewModel {
    private final AccountRepository repo;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    final MutableLiveData<Integer> message = new MutableLiveData<>();
    private final MutableLiveData<Boolean> sessionAvailable = new MutableLiveData<>();
    private boolean recheckPending;
    AccountRepository.User user;
    boolean registering, busy, retry;

    public AccountViewModel(Application app) {
        super(app);
        repo = new AccountRepository(app);
        run("restore", "", "", "");
    }

    // Let Account revalidate the current session after a protected feature reports HTTP 401.
    public void recheckSession() {
        if (worker.isShutdown() || Boolean.FALSE.equals(sessionAvailable.getValue())) return;
        // Several screens can report the same rejection while a profile edit is in flight.
        if (busy) {
            recheckPending = true;
            return;
        }
        run("restore", "", "", "");
    }

    // Consumers must still read SessionStore on a worker and authenticate with the server.
    public LiveData<Boolean> sessionAvailable() { return sessionAvailable; }

    void run(String action, String phone, String password, String name) {
        if (busy) return;
        busy = true;
        if (action.equals("logout")) sessionAvailable.setValue(false);
        message.setValue(R.string.ac_loading);
        worker.execute(() -> {
            int result;
            try {
                result = perform(action, phone, password, name);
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
                if (action.equals("restore")) retry = true;
                if (action.equals("logout")) result = R.string.ac_local;
            }
            if (action.equals("logout")) {
                repo.store.clear();
                user = null;
                retry = false;
                registering = false;
            }
            final int notice = result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                busy = false;
                boolean recheck = recheckPending;
                recheckPending = false;
                boolean available = user != null || retry;
                if (!Boolean.valueOf(available).equals(sessionAvailable.getValue())) {
                    sessionAvailable.setValue(available);
                }
                message.setValue(notice);
                if (recheck && available) recheckSession();
            });
        });
    }

    private int perform(String action, String phone, String password, String name) throws Exception {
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
        Response<AccountRepository.Result> response = repo.request(action, args);
        if (response == null) {
            retry = false;
            user = null;
            return 0;
        }
        if (response.code() == 401) {
            if (auth) return R.string.ac_wrong;
            repo.store.clear();
            user = null;
            retry = false;
            return action.equals("logout") ? 0 : R.string.ac_expired;
        }
        if (!response.isSuccessful()) {
            if (action.equals("restore")) retry = true;
            if (action.equals("logout")) return R.string.ac_local;
            if (response.code() == 409) return R.string.ac_duplicate;
            if (response.code() == 429) return R.string.ac_limit;
            return R.string.ac_server;
        }
        if (action.equals("logout")) return 0;
        AccountRepository.Result data = response.body();
        if (data == null || data.user == null) throw new java.io.IOException();
        if (auth) repo.store.save(data.token);
        user = data.user;
        registering = false;
        retry = false;
        return action.equals("edit") ? R.string.ac_saved : 0;
    }

    @Override protected void onCleared() { worker.shutdown(); }
}
