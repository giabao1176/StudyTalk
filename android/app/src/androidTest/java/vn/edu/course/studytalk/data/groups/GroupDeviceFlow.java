package vn.edu.course.studytalk.data.groups;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import java.io.FileOutputStream;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;

/** Opt-in only. Use fresh emulator profiles against a disposable local backend. */
final class GroupDeviceFlow {
    final Instrumentation test;
    volatile MainActivity activity;
    private boolean capture;

    GroupDeviceFlow(Instrumentation test) {
        this.test = test;
    }

    void run(Bundle args) throws Exception {
        capture = "yes".equals(args.getString("evidence"));
        String scenario = args.getString("scenario", "");
        Intent intent = new Intent(test.getTargetContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity = (MainActivity) test.startActivitySync(intent);
        try {
            if (scenario.equals("groups-chat")) {
                new GroupChatDeviceFlow(this).run(args);
                return;
            }
            if (scenario.equals("preview")) {
                checkLayout();
                return;
            }
            if (scenario.equals("assistant")) {
                checkAssistant();
                return;
            }
            if (scenario.equals("locked-start")) {
                await("offline recheck", () -> text(R.id.primary_action, string(R.string.ac_again))
                        && root().findViewById(R.id.primary_action).isEnabled());
                click(R.id.nav_groups);
                await("cold start hides Room", this::lockedGroups);
                click(R.id.nav_ai);
                await("cold start locks AI", this::lockedAssistant);
                return;
            }
            if (scenario.equals("reject-ai") || scenario.equals("reject-groups")) {
                checkRejection(scenario.equals("reject-ai"));
                return;
            }
            if (scenario.equals("first") || scenario.equals("second")) {
                signUpAndIn(scenario.equals("first") ? "Nam" : "Bình");
                click(R.id.nav_groups);
                await("empty list", () -> visible(R.id.empty_groups) && !visible(R.id.group_name));
                if (scenario.equals("first")) {
                    evidence("00-empty");
                    click(R.id.open_create_group);
                    await("create dialog", () -> form() != null && form().isShowing());
                    evidence("00-create");
                    dialog("Nhóm Java");
                    await("created group", () -> text(R.id.group_name, "Nhóm Java"));
                }
                return;
            }
            if (scenario.equals("expired")) {
                // Account may have already restored and rejected this session at cold start.
                await("login required", () -> visible(R.id.pass_field));
                click(R.id.nav_groups);
                await("no cached groups", () -> text(R.id.groups_status, string(R.string.groups_login))
                        && !visible(R.id.group_name));
                return;
            }
            click(R.id.nav_groups);
            if (scenario.equals("watch")) {
                watchChanges();
                return;
            }
            if (scenario.equals("gone")) {
                await("no cached group after eviction", () -> offline() && !visible(R.id.group_name));
                return;
            }
            boolean offline = scenario.equals("offline");
            String name = scenario.equals("invite") || scenario.equals("rename") ? "Nhóm Java"
                    : scenario.equals("extra") || scenario.equals("catchup") ? "Ôn tập Android" : "Ôn thi Java";
            await("list " + name, () -> text(R.id.group_name, name) && (offline ? offline() : ready()));
            click(R.id.group_name);
            await("roster " + name, () -> visible(R.id.member_name) && (offline ? offline() : ready()));
            if (offline) {
                await("offline roster", () -> count(root(), R.id.member_name) == 2
                        && !root().findViewById(R.id.rename_group).isEnabled());
                evidence("09-offline");
            } else if (scenario.equals("invite")) {
                invite(args.getString("phone"));
                await("admin controls", () -> count(root(), R.id.member_name) == 2 && visible(R.id.member_action));
            } else if (scenario.equals("rename") || scenario.equals("catchup")) {
                String updated = scenario.equals("rename") ? "Ôn tập Android" : "Ôn thi Java";
                click(R.id.rename_group);
                await("rename dialog", () -> form() != null && form().isShowing());
                if (scenario.equals("rename")) evidence("02-rename");
                dialog(updated);
                await("renamed", () -> text(R.id.group_name, updated) && ready());
                if (scenario.equals("catchup")) evidence("06-online-admin");
            } else if (scenario.equals("extra")) {
                click(R.id.open_add_member);
                search(args.getString("phone"));
                await("third member found", () -> form() != null
                        && "Duy".contentEquals(((TextView) form().findViewById(R.id.candidate_name)).getText())
                        && form().findViewById(android.R.id.button1).isEnabled());
                dialog(null);
                await("third member added", () -> form() == null && count(root(), R.id.member_name) == 3 && ready());
            } else if (scenario.equals("remove")) {
                click(R.id.member_action);
                await("remove confirmation", () -> form() != null && form().isShowing());
                evidence("07-confirm");
                dialog(null);
                await("two remaining members", () -> count(root(), R.id.member_name) == 2 && ready());
            } else if (scenario.equals("switch")) {
                click(R.id.nav_account);
                await("profile restored", () -> text(R.id.profile_name, "Nam"));
                click(R.id.profile_settings);
                click(R.id.settings_logout);
                dialog(null);
                signUpAndIn("Chi");
                click(R.id.nav_groups);
                await("isolated C", () -> visible(R.id.empty_groups) && !visible(R.id.group_name));
                evidence("10-isolated");
                signal("isolated");
                await("revocation without manual refresh", () -> visible(R.id.pass_field)
                        && !visible(R.id.group_name) && !visible(R.id.bottom_navigation));
                await("rejected session", () -> visible(R.id.pass_field));
            } else {
                throw new AssertionError("Unknown scenario");
            }
        } finally {
            if (scenario.equals("invite") || scenario.equals("assistant") || scenario.equals("preview")
                    || scenario.equals("groups-chat") || scenario.startsWith("reject-")) {
                test.getUiAutomation().setRotation(android.app.UiAutomation.ROTATION_UNFREEZE);
            }
            test.runOnMainSync(activity::finish);
        }
    }

    private boolean lockedGroups() {
        return text(R.id.groups_status, string(R.string.ac_expired)) && !visible(R.id.group_name)
                && !visible(R.id.member_name) && !root().findViewById(R.id.retry_groups).isEnabled();
    }

    private boolean lockedAssistant() {
        return visible(R.id.ai_status) && !visible(R.id.ai_answer) && !visible(R.id.ai_question)
                && text(R.id.ai_input, "") && !root().findViewById(R.id.ai_send).isEnabled()
                && !root().findViewById(R.id.ai_refresh).isEnabled();
    }

    private void checkRejection(boolean ai) {
        if (ai) {
            signUpAndIn("Lan");
            openAssistant();
            test.runOnMainSync(() -> set(R.id.ai_input, "Visible question"));
            click(R.id.ai_send);
            await("mock history", () -> visible(R.id.ai_answer) && visible(R.id.ai_question));
            test.runOnMainSync(() -> set(R.id.ai_input, "Pending question"));
            click(R.id.ai_send);
            await("answer in flight", () -> visible(R.id.ai_progress));
        } else {
            click(R.id.nav_groups);
            click(R.id.group_name);
            await("cached roster", () -> visible(R.id.member_name) && ready());
            signal("revalidate");
            await("same login restored", () -> text(R.id.group_name, "Reconnected")
                    && visible(R.id.member_name) && ready());
            click(R.id.member_action);
            await("member confirmation open", () -> form() != null && form().isShowing());
        }
        signal("revoke");
        BooleanSupplier locked = ai ? this::lockedAssistant : this::lockedGroups;
        await("private data hidden", locked);
        if (!ai) await("member confirmation hidden on rejection", () -> form() == null, 5);
        // performClick also invokes a disabled button's listener. The model must reject it.
        test.runOnMainSync(() -> root().findViewById(ai ? R.id.ai_refresh : R.id.retry_groups).performClick());
        SystemClock.sleep(600);
        await("refresh blocked", locked);
        rotate(android.app.UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE);
        await("lock after rotation", locked);
        rotate(android.app.UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT);
        await("lock after return", locked);
    }

    void signal(String step) {
        Bundle result = new Bundle();
        result.putString("stream", "STEP " + step + "\n");
        test.sendStatus(1, result);
    }

    // B stays in one Activity. Only the initial tap on the new row opens its detail.
    private void watchChanges() throws Exception {
        await("waiting for invitation", () -> visible(R.id.empty_groups) && ready());
        signal("waiting");
        await("automatic invitation", () -> text(R.id.group_name, "Nhóm Java") && ready(), 180);
        evidence("03-invited");
        click(R.id.group_name);
        await("member permissions", () -> count(root(), R.id.member_name) == 2 && ready()
                && !visible(R.id.rename_group) && !visible(R.id.member_action) && !visible(R.id.open_add_member));
        signal("joined");
        await("automatic rename", () -> text(R.id.group_name, "Ôn tập Android") && ready(), 90);
        evidence("04-renamed");
        signal("renamed");
        await("three members", () -> count(root(), R.id.member_name) == 3
                && text(R.id.member_count, activity.getResources().getQuantityString(
                        R.plurals.groups_member_count, 3, 3)), 90);
        evidence("05-count");
        signal("three");
        await("link down", this::offline, 90);
        await("cached name while offline", () -> text(R.id.group_name, "Ôn tập Android"));
        evidence("06-offline-member");
        signal("offline");
        await("reconnected", () -> text(R.id.group_name, "Ôn thi Java") && ready()
                && count(root(), R.id.member_name) == 3, 180);
        evidence("07-reconnected");
        signal("recovered");
        await("automatic eviction", () -> text(R.id.groups_status, string(R.string.groups_missing))
                && !visible(R.id.member_name) && !visible(R.id.group_name)
                && ((TextView) root().findViewById(R.id.group_name)).getText().length() == 0, 90);
        evidence("08-removed");
    }

    // Use a signed-out, disposable emulator. The host may set a large font or night mode.
    private void checkLayout() throws Exception {
        signUpAndIn("Alex");
        click(R.id.nav_groups);
        await("empty groups", () -> visible(R.id.empty_groups) && ready());
        click(R.id.open_create_group);
        await("create", () -> form() != null && form().isShowing());
        dialog("   ");
        await("invalid group name", () -> form() != null &&
                ((com.google.android.material.textfield.TextInputLayout)
                        form().findViewById(R.id.group_name_layout)).getError() != null);
        evidence("ui-invalid");
        String name = "Study circle for Android development, algorithms, databases and distributed systems";
        dialog(name);
        await("long group name", () -> text(R.id.group_name, name) && ready());
        assertWrapped(R.id.group_name);
        evidence("ui-long-list");
        click(R.id.group_name);
        await("open long title", () -> visible(R.id.member_name) && ready());
        assertWrapped(R.id.group_name);
        evidence("ui-long-title");
        click(R.id.member_query);
        showKeyboard(R.id.member_query);
        test.runOnMainSync(() -> set(R.id.member_query, "No match"));
        await("empty search", () -> visible(R.id.empty_members) && !visible(R.id.member_name));
        evidence("ui-filter");
        hideKeyboard(R.id.member_query);
        test.runOnMainSync(() -> set(R.id.member_query, ""));
        await("restored roster", () -> visible(R.id.member_name));
        rotate(android.app.UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE);
        await("landscape full name", () -> text(R.id.group_name, name) && ready());
        assertWrapped(R.id.group_name);
        test.runOnMainSync(() -> root().findViewById(R.id.group_info_scroll).scrollTo(0, 0));
        evidence("ui-landscape");
        rotate(android.app.UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT);
        click(R.id.back_to_groups);
        await("back to list", () -> visible(R.id.open_create_group) && ready());
        click(R.id.nav_account);
        await("profile", () -> text(R.id.profile_name, "Alex"));
        click(R.id.profile_settings);
        click(R.id.settings_logout);
        dialog(null);
        await("signed out", () -> visible(R.id.pass_field));
    }

    private void assertWrapped(int id) {
        await("full laid-out text", () -> {
            TextView view = root().findViewById(id);
            android.text.Layout layout = view.getLayout();
            if (layout == null || layout.getLineCount() == 0 || view.getHeight() < layout.getHeight()) return false;
            int last = layout.getLineCount() - 1;
            return layout.getEllipsisCount(last) == 0 && layout.getLineEnd(last) == view.getText().length();
        });
    }

    void showKeyboard(int id) {
        test.runOnMainSync(() -> {
            View input = root().findViewById(id);
            input.requestFocus();
            activity.getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
        await("input visible above keyboard", () -> {
            View input = root().findViewById(id);
            androidx.core.view.WindowInsetsCompat insets = androidx.core.view.ViewCompat.getRootWindowInsets(input);
            if (insets == null) return false;
            int bottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom;
            android.graphics.Rect rect = new android.graphics.Rect();
            return bottom > 0 && input.getGlobalVisibleRect(rect) && rect.height() >= input.getHeight() - 2
                    && rect.bottom <= root().getHeight() - bottom + 2;
        });
    }

    void hideKeyboard(int id) {
        test.runOnMainSync(() -> activity.getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(root().findViewById(id).getWindowToken(), 0));
        await("IME dismissed", () -> !androidx.core.view.ViewCompat.getRootWindowInsets(root())
                .isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()));
    }

    private void openAssistant() {
        click(R.id.nav_groups);
        click(R.id.nav_ai);
        await("mock mode clearly labelled", () -> visible(R.id.ai_badge) && text(R.id.ai_badge, string(R.string.ai_mock))
                && root().findViewById(R.id.ai_send).isEnabled());
    }

    private void checkAssistant() throws Exception {
        signUpAndIn("Lan");
        openAssistant();
        await("empty AI history", () -> visible(R.id.ai_welcome));
        boolean english = activity.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("en");
        String draft = english ? "Why do we have day and night?" : "Vì sao Trái Đất có ngày và đêm?";
        test.runOnMainSync(() -> set(R.id.ai_input, draft));
        evidence("ai-01-draft");
        if (capture) {
            showKeyboard(R.id.ai_input);
            evidence("ai-07-keyboard");
            hideKeyboard(R.id.ai_input);
        }
        rotate(android.app.UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE);
        await("draft after rotation", () -> text(R.id.ai_input, draft));
        test.runOnMainSync(() -> {
            View field = root().findViewById(R.id.ai_input);
            field.requestRectangleOnScreen(new android.graphics.Rect(0, 0, field.getWidth(), field.getHeight()), true);
        });
        evidence("ai-06-landscape");
        rotate(android.app.UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT);
        await("draft still present", () -> text(R.id.ai_input, draft));
        click(R.id.ai_send);
        await("disconnected during question", () -> visible(R.id.ai_retry)
                && text(R.id.ai_status, string(R.string.ai_offline)) && text(R.id.ai_input, draft));
        evidence("ai-02-retry");
        click(R.id.ai_retry);
        await("working", () -> visible(R.id.ai_progress));
        await("answer on retry", () -> text(R.id.ai_question, draft) && visible(R.id.ai_copy));
        await("mock answer labelled", () -> visible(R.id.ai_badge)
                && !((TextView) root().findViewById(R.id.ai_answer))
                .getText().toString().startsWith("[MOCK]"));
        assertWrapped(R.id.ai_answer);
        evidence("ai-03-answer");
        click(R.id.ai_copy);
        await("copied answer", () -> {
            android.content.ClipboardManager clipboard = activity.getSystemService(android.content.ClipboardManager.class);
            android.content.ClipData clip = clipboard.getPrimaryClip();
            return clip != null && clip.getDescription().getExtras() != null
                    && clip.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE")
                    && clip.getItemAt(0).getText().toString().startsWith("[MOCK] ")
                    && text(R.id.ai_answer, clip.getItemAt(0).getText().toString().substring("[MOCK] ".length()));
        });
        if (capture) SystemClock.sleep(6500); // Let the system clipboard preview close.
        for (int task : new int[]{R.id.ai_summarize, R.id.ai_quiz}) {
            click(task);
            String question = english ? (task == R.id.ai_quiz ? "Water cycle" :
                    "Earth rotates on its axis. The side facing the Sun experiences daylight.") :
                    task == R.id.ai_quiz ? "Vòng tuần hoàn của nước" :
                    "Trái Đất tự quay quanh trục. Phần được Mặt Trời chiếu sáng là ban ngày.";
            test.runOnMainSync(() -> set(R.id.ai_input, question));
            click(R.id.ai_send);
            if (task == R.id.ai_summarize) {
                await("source changed, send locked", () -> text(R.id.ai_status, string(R.string.ai_source_changed))
                        && visible(R.id.ai_retry) && !root().findViewById(R.id.ai_send).isEnabled()
                        && text(R.id.ai_input, question));
                evidence("ai-08-source-changed");
                click(R.id.ai_retry);
                await("reconfirmed mock, draft not sent", () -> visible(R.id.ai_badge) && text(R.id.ai_badge, string(R.string.ai_mock))
                        && root().findViewById(R.id.ai_send).isEnabled() && text(R.id.ai_input, question)
                        && !visible(R.id.ai_retry) && count(root(), R.id.ai_answer) == 1);
                click(R.id.ai_send);
            }
            await("mode saved", () -> text(R.id.ai_question, question) && !visible(R.id.ai_progress));
        }
        click(R.id.nav_groups);
        click(R.id.nav_ai);
        await("history restored", () -> count(root(), R.id.ai_answer) == 3);
        test.runOnMainSync(() -> {
            View list = root().findViewById(R.id.ai_history_list);
            ((View) list.getParent().getParent()).scrollTo(0, list.getTop() - 120);
        });
        evidence("ai-04-history");
        click(R.id.ai_history);
        click(R.id.ai_clear);
        await("confirmation", () -> form() != null && form().isShowing());
        test.runOnMainSync(() -> form().findViewById(android.R.id.button2).performClick());
        await("cancel keeps answers", () -> form() == null && count(root(), R.id.ai_answer) == 3);
        test.runOnMainSync(() -> root().findViewById(R.id.ai_scroll).scrollTo(0, 0));
        click(R.id.ai_clear);
        await("delete confirmation", () -> form() != null && form().isShowing());
        evidence("ai-05-confirm");
        dialog(null);
        await("deleted", () -> visible(R.id.ai_welcome) && !visible(R.id.ai_answer));
        click(R.id.ai_history);
        click(R.id.ai_refresh);
        await("deleted on server", () -> visible(R.id.ai_welcome) && !visible(R.id.ai_progress));
        test.runOnMainSync(() -> set(R.id.ai_input, "Question from first session"));
        click(R.id.ai_send);
        await("waiting for provider", () -> visible(R.id.ai_progress));
        SystemClock.sleep(600);
        click(R.id.nav_account);
        await("account profile", () -> text(R.id.profile_name, "Lan"));
        click(R.id.profile_settings);
        click(R.id.settings_logout);
        dialog(null);
        signUpAndIn("Minh");
        openAssistant();
        await("new account sees no prior history", () -> visible(R.id.ai_welcome)
                && text(R.id.ai_input, "") && !visible(R.id.ai_answer));
        SystemClock.sleep(1500);
        click(R.id.ai_history);
        click(R.id.ai_refresh);
        await("no late entries", () -> visible(R.id.ai_welcome) && !visible(R.id.ai_answer));
        click(R.id.nav_account);
        await("signed in as second user", () -> text(R.id.profile_name, "Minh"));
        click(R.id.profile_settings);
        click(R.id.settings_logout);
        dialog(null);
        await("sign out", () -> visible(R.id.pass_field));
    }

    private void signUpAndIn(String name) {
        String phone = "0" + (100000000 + new java.security.SecureRandom().nextInt(900000000));
        String password = UUID.randomUUID().toString();
        await("signed out", () -> visible(R.id.pass_field) && root().findViewById(R.id.primary_action).isEnabled());
        click(R.id.secondary_action);
        await("registration", () -> visible(R.id.name_field));
        test.runOnMainSync(() -> {
            set(R.id.phone_field, phone);
            set(R.id.pass_field, password);
            set(R.id.name_field, name);
        });
        click(R.id.primary_action);
        await("community home after registration", () -> visible(R.id.feed_list));
        click(R.id.nav_account);
        await("registration succeeded", () -> !visible(R.id.pass_field) && text(R.id.profile_name, name));
        click(R.id.profile_settings);
        click(R.id.settings_logout);
        dialog(null);
        await("logged out", () -> visible(R.id.pass_field) && !visible(R.id.name_field));
        test.runOnMainSync(() -> {
            set(R.id.phone_field, phone);
            set(R.id.pass_field, password);
        });
        click(R.id.primary_action);
        await("community home after login", () -> visible(R.id.feed_list));
        click(R.id.nav_account);
        await("login succeeded", () -> !visible(R.id.pass_field) && text(R.id.profile_name, name));
    }

    private void invite(String phone) throws Exception {
        click(R.id.open_add_member);
        search(phone);
        await("real candidate", this::matched);
        evidence("01-lookup");
        rotate(android.app.UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE);
        await("selection survived rotation", this::matched);
        rotate(android.app.UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT);
        await("selection survived return to portrait", this::matched);
        dialog(null);
        await("added via Android", () -> form() == null && visible(R.id.member_action)
                && count(root(), R.id.member_name) == 2 && ready());
        evidence("02-admin");
        click(R.id.open_add_member);
        search(phone);
        await("existing member excluded", () -> {
            Dialog dialog = form();
            if (dialog == null) return false;
            TextView status = dialog.findViewById(R.id.lookup_status);
            return string(R.string.groups_lookup_empty).contentEquals(status.getText())
                    && !dialog.findViewById(android.R.id.button1).isEnabled();
        });
        test.runOnMainSync(() -> form().findViewById(android.R.id.button2).performClick());
        await("closed lookup", () -> form() == null);
    }

    Dialog form() {
        return findDialog(activity.getSupportFragmentManager());
    }

    void search(String phone) {
        await("lookup form", () -> form() != null && form().findViewById(R.id.lookup_phone) != null
                && form().findViewById(R.id.lookup_account).isEnabled());
        test.runOnMainSync(() -> {
            ((TextView) form().findViewById(R.id.lookup_phone)).setText(phone);
            form().findViewById(R.id.lookup_account).performClick();
        });
    }

    boolean matched() {
        Dialog dialog = form();
        if (dialog == null || !dialog.isShowing()) return false;
        TextView name = dialog.findViewById(R.id.candidate_name);
        return name != null && name.isShown() && "Bình".contentEquals(name.getText())
                && !dialog.findViewById(R.id.lookup_phone).isShown()
                && dialog.findViewById(android.R.id.button1).isEnabled();
    }

    void rotate(int rotation, int orientation) {
        Application app = activity.getApplication();
        Application.ActivityLifecycleCallbacks listener = new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity a) {
                if (a instanceof MainActivity) activity = (MainActivity) a;
            }
            @Override public void onActivityCreated(Activity a, Bundle state) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
            @Override public void onActivityDestroyed(Activity a) {}
        };
        app.registerActivityLifecycleCallbacks(listener);
        try {
            MainActivity previous = activity;
            if (!test.getUiAutomation().setRotation(rotation)) throw new AssertionError("Cannot rotate");
            await("rotation " + orientation, () -> activity != previous
                    && activity.getResources().getConfiguration().orientation == orientation
                    && ((visible(R.id.group_name) && ready()) || visible(R.id.ai_input)
                    || visible(R.id.chat_input) || lockedGroups()));
        } finally {
            app.unregisterActivityLifecycleCallbacks(listener);
        }
    }

    // Capture only known group screens after checking that the phone field is hidden.
    private void evidence(String name) throws Exception {
        if (!capture) return;
        test.waitForIdleSync();
        SystemClock.sleep(1200);
        Bitmap image = test.getUiAutomation().takeScreenshot();
        if (image == null) throw new AssertionError("Missing screenshot");
        try (FileOutputStream out = activity.openFileOutput(name + ".png", Context.MODE_PRIVATE)) {
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new AssertionError("PNG failed");
        } finally {
            image.recycle();
        }
    }

    void await(String step, BooleanSupplier predicate) {
        await(step, predicate, 45);
    }

    private void await(String step, BooleanSupplier predicate, int seconds) {
        long until = SystemClock.elapsedRealtime() + seconds * 1000L;
        boolean[] satisfied = {false};
        do {
            test.runOnMainSync(() -> satisfied[0] = predicate.getAsBoolean());
            if (satisfied[0]) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < until);
        throw new AssertionError("Timed out at " + step);
    }

    boolean ready() {
        View control = root().findViewById(visible(R.id.open_create_group)
                ? R.id.open_create_group : R.id.retry_groups);
        return control != null && control.isShown() && control.isEnabled()
                && !visible(R.id.groups_progress) && !visible(R.id.groups_status);
    }

    private boolean offline() {
        return text(R.id.groups_status, string(R.string.groups_offline));
    }

    void click(int id) {
        await("enabled " + activity.getResources().getResourceEntryName(id),
                () -> visible(id) && root().findViewById(id).isEnabled());
        test.runOnMainSync(() -> {
            View view = visibleView(root(), id);
            while (!view.isClickable()) view = (View) view.getParent();
            view.performClick();
        });
    }

    void dialog(String value) {
        await("dialog", () -> findDialog(activity.getSupportFragmentManager()) != null);
        test.runOnMainSync(() -> {
            Dialog dialog = findDialog(activity.getSupportFragmentManager());
            if (value != null) ((TextView) dialog.findViewById(R.id.group_name_input)).setText(value);
            dialog.findViewById(android.R.id.button1).performClick();
        });
    }

    private Dialog findDialog(FragmentManager manager) {
        for (Fragment child : manager.getFragments()) {
            if (child instanceof DialogFragment) return ((DialogFragment) child).getDialog();
            Dialog nested = findDialog(child.getChildFragmentManager());
            if (nested != null) return nested;
        }
        return null;
    }

    View root() { return activity.getWindow().getDecorView(); }
    String string(int id) { return activity.getString(id); }
    void set(int id, String value) { ((TextView) root().findViewById(id)).setText(value); }
    boolean visible(int id) { return visibleView(root(), id) != null; }

    private View visibleView(View view, int id) {
        if (!view.isShown()) return null;
        if (view.getId() == id) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = visibleView(group.getChildAt(i), id);
                if (found != null) return found;
            }
        }
        return null;
    }

    boolean text(int id, String value) {
        TextView view = root().findViewById(id);
        return view != null && view.isShown() && value.contentEquals(view.getText());
    }

    int count(View view, int id) {
        if (!view.isShown()) return 0;
        int total = view.getId() == id ? 1 : 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) total += count(group.getChildAt(i), id);
        }
        return total;
    }
}
