package vn.edu.course.studytalk.ui.account;

import android.app.Application;
import android.app.Instrumentation;
import android.os.SystemClock;

import androidx.lifecycle.Observer;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import vn.edu.course.studytalk.R;

/** Run only on a signed-out emulator against a temporary Account database. */
public final class AccountRecheckTest {
    private final Instrumentation device;
    private final AtomicInteger starts = new AtomicInteger();
    private AccountViewModel model;

    private AccountRecheckTest(Instrumentation device) { this.device = device; }

    public static void run(Instrumentation device) throws Exception {
        new AccountRecheckTest(device).verify();
    }

    private void verify() throws Exception {
        Application app = (Application) device.getTargetContext().getApplicationContext();
        AccountRepository account = new AccountRepository(app);
        check(account.store.readForAccount() == null, "Use a signed-out emulator");
        String phone = "0" + (100000000 + new java.security.SecureRandom().nextInt(900000000));
        String password = UUID.randomUUID().toString();
        Observer<Integer> counter = notice -> {
            if (notice == R.string.ac_loading) starts.incrementAndGet();
        };
        device.runOnMainSync(() -> {
            model = new AccountViewModel(app);
            model.message.observeForever(counter);
        });
        try {
            awaitIdle();
            device.runOnMainSync(() -> model.run("register", phone, password, "Session test"));
            awaitIdle();
            check(model.session().getValue() == AccountViewModel.Session.VALID, "Registration failed");

            // The main thread cannot process the edit completion until all three signals arrive.
            int before = starts.get();
            device.runOnMainSync(() -> {
                model.run("edit", "", "", "Updated");
                model.recheckSession();
                model.recheckSession();
                model.recheckSession();
                check(model.session().getValue() == AccountViewModel.Session.REJECTED,
                        "Busy edit delayed the lock");
            });
            awaitIdle();
            check(starts.get() - before == 2, "Expected one edit and exactly one deferred restore");
            check(model.user != null && "Updated".equals(model.user.displayName), "Profile lost");
            check(model.session().getValue() == AccountViewModel.Session.VALID && account.store.read() != null,
                    "Verified session did not reopen");

            // Revoke server-side only. A local validation failure must not hide the queued 401.
            check(account.request("logout", Collections.emptyMap()).isSuccessful(), "Revocation failed");
            device.runOnMainSync(() -> {
                model.run("edit", "", "", "");
                model.recheckSession();
            });
            awaitIdle();
            check(model.message.getValue() == R.string.ac_expired && account.store.read() == null
                    && model.session().getValue() == AccountViewModel.Session.SIGNED_OUT, "Expired session retained");

            device.runOnMainSync(() -> model.run("login", phone, password, ""));
            awaitIdle();
            check(model.session().getValue() == AccountViewModel.Session.VALID, "Login failed");
            before = starts.get();
            device.runOnMainSync(() -> {
                model.run("logout", "", "", "");
                model.recheckSession();
            });
            awaitIdle();
            check(starts.get() - before == 1 && account.store.read() == null
                    && model.session().getValue() == AccountViewModel.Session.SIGNED_OUT, "Rechecked after logout");
        } finally {
            device.runOnMainSync(() -> {
                model.message.removeObserver(counter);
                if (!model.busy && model.user != null) model.run("logout", "", "", "");
                model.onCleared();
            });
            awaitIdle();
        }
    }

    private void awaitIdle() {
        long deadline = SystemClock.elapsedRealtime() + 15000;
        boolean[] busy = new boolean[1];
        do {
            device.runOnMainSync(() -> busy[0] = model.busy);
            if (!busy[0]) return;
            SystemClock.sleep(20);
        } while (SystemClock.elapsedRealtime() < deadline);
        throw new AssertionError("Account did not become idle");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
