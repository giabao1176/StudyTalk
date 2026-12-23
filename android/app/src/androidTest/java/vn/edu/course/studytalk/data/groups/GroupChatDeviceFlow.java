package vn.edu.course.studytalk.data.groups;

import android.app.UiAutomation;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.chat.RetryProbe;
import vn.edu.course.studytalk.ui.groups.GroupChatContract;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;

/** Opt-in pair, synchronized by verify-groups-chat.cjs. Never use personal emulator profiles. */
final class GroupChatDeviceFlow {
    private static final String NAME = "Nhóm học Java";
    private static final String UPDATED = "Ôn thi Android";
    private static final String FIRST = "Chào Bình 👋\nCùng ôn Java nhé!";
    private static final String SECOND = "Đồng ý 📚\nHẹn lúc 8 giờ.";
    private static final String RETRY = "B gửi lại sau mất mạng";
    private static final String GAP = "Bài tập bổ sung";
    private final GroupDeviceFlow ui;
    private File cache;
    private String run;
    private String firstId;
    private String ownerA;
    private String ownerC;

    GroupChatDeviceFlow(GroupDeviceFlow ui) {
        this.ui = ui;
    }

    void run(Bundle args) throws Exception {
        run = UUID.fromString(args.getString("run")).toString();
        ownerA = args.getString("ownerA");
        ownerC = args.getString("ownerC");
        cache = ui.activity.getCacheDir();
        File fixture = new File(cache, run);
        String password = new String(Files.readAllBytes(fixture.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        Files.delete(fixture.toPath());
        boolean admin = "A".equals(args.getString("actor"));
        login(admin ? "0000000001" : "0000000002", password);
        if (!admin) {
            ui.click(R.id.nav_chat);
            ui.click(R.id.chat_new);
            checkLight(R.id.phone_input);
            pause("contacts");
            ui.click(R.id.contacts_back);
        }
        ui.click(R.id.nav_groups);
        ui.await("empty groups", () -> ui.visible(R.id.empty_groups) && ui.ready());
        checkLight(R.id.group_list);
        if (!admin) {
            ui.click(R.id.nav_ai);
            ui.await("assistant B", () -> ui.visible(R.id.ai_welcome));
            checkLight(R.id.ai_scroll);
            pause("assistant");
            ui.click(R.id.nav_groups);
            ui.await("back to empty list", () -> ui.visible(R.id.empty_groups) && ui.ready());
        }
        pause("signed-in");
        if (admin) admin(password);
        else member();
    }

    // Only release a device after the other emulator or the server has reached its checkpoint.
    private void pause(String step) throws Exception {
        File gate = new File(cache, run + "-" + step);
        ui.test.waitForIdleSync();
        ui.signal(step);
        long until = SystemClock.elapsedRealtime() + 150000;
        while (!gate.exists()) {
            if (SystemClock.elapsedRealtime() > until) throw new AssertionError("Host timeout: " + step);
            SystemClock.sleep(100);
        }
        Files.delete(gate.toPath());
    }

    private void login(String phone, String password) {
        ui.await("login form", () -> ui.visible(R.id.pass_field)
                && ui.root().findViewById(R.id.primary_action).isEnabled());
        ui.test.runOnMainSync(() -> {
            ui.set(R.id.phone_field, phone);
            ui.set(R.id.pass_field, password);
        });
        ui.click(R.id.primary_action);
        ui.await("home after login", () -> ui.visible(R.id.feed_list));
    }

    private void checkLight(int id) {
        ui.await("light surface", () -> {
            View view = ui.root().findViewById(id);
            return view != null && MaterialColors.getColor(view, com.google.android.material.R.attr.colorSurface)
                    == ui.activity.getColor(R.color.study_background);
        });
    }

    private void create(int total) {
        ui.click(R.id.open_create_group);
        ui.dialog(NAME);
        ui.await("created " + total, () -> ui.form() == null && ui.ready()
                && ui.count(ui.root(), R.id.group_name) == total);
    }

    private void invite() {
        ui.click(R.id.open_add_member);
        ui.search("0000000002");
        ui.await("matching test account", ui::matched);
        ui.dialog(null);
        ui.await("two members", () -> ui.form() == null && ui.ready() && ui.visible(R.id.member_action)
                && ui.count(ui.root(), R.id.member_name) == 2);
    }

    private Fragment current() {
        Fragment host = ui.activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        return host.getChildFragmentManager().findFragmentById(R.id.groups_content);
    }

    private String conversation() {
        return current().requireArguments().getString(GroupChatContract.CONVERSATION_ID);
    }

    private void openRoom(String name, boolean original) {
        ui.await("group detail", () -> ui.ready() && ui.text(R.id.group_name, name)
                && ui.visible(R.id.open_group_chat));
        String[] id = new String[1];
        ui.test.runOnMainSync(() -> id[0] = conversation());
        if (!GroupSession.validId(id[0])) throw new AssertionError("Invalid group UUID");
        if (firstId == null) firstId = id[0];
        if (firstId.equals(id[0]) != original) throw new AssertionError("Wrong group selected");
        ui.click(R.id.open_group_chat);
        ui.await("chat by UUID", () -> current() instanceof ChatFragment && id[0].equals(conversation())
                && ui.text(R.id.chat_title, name) && ui.visible(R.id.chat_input));
        ui.signal("room-" + id[0]);
    }

    private void send(String body) {
        ui.test.runOnMainSync(() -> ui.set(R.id.chat_input, body));
        ui.click(R.id.chat_send);
        ui.await("input cleared", () -> ui.text(R.id.chat_input, ""));
    }

    private boolean contains(View view, String value) {
        if (!view.isShown()) return false;
        if (view.getId() == R.id.message_body && value.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (contains(group.getChildAt(i), value)) return true;
            }
        }
        return false;
    }

    private int rows() {
        RecyclerView list = ui.root().findViewById(R.id.chat_list);
        return list.getAdapter().getItemCount();
    }

    private void history(String last, int count) {
        ui.await("history count " + count, () -> rows() == count && contains(ui.root(), last)
                && !ui.visible(R.id.chat_progress) && !ui.visible(R.id.retry));
    }

    private void showLatest() {
        ui.test.waitForIdleSync();
        ui.test.runOnMainSync(() -> {
            RecyclerView list = ui.root().findViewById(R.id.chat_list);
            list.scrollBy(0, list.getHeight());
        });
    }

    // Preserve a failed automatic read as a failure, then let the remaining cases run.
    private void sync(String step, BooleanSupplier done) throws Exception {
        ui.await(step, () -> done.getAsBoolean() || ui.text(R.id.chat_notice, ui.string(R.string.chat_error)));
        boolean[] failed = new boolean[1];
        ui.test.runOnMainSync(() -> failed[0] = !done.getAsBoolean());
        if (failed[0]) {
            pause("refresh-" + step);
            ui.click(R.id.chat_refresh);
            ui.await(step + " after refresh", done);
        }
    }

    private void selectGroup(int members) {
        // Same name, random UUID order. Select using the roster size shown to the user.
        ui.await("group row", () -> ui.ready() && ui.visible(R.id.group_name));
        ui.test.runOnMainSync(() -> {
            RecyclerView list = ui.root().findViewById(R.id.group_list);
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                TextView label = row.findViewById(R.id.group_members);
                if (label != null && label.getText().toString().contains(Integer.toString(members))) {
                    row.performClick();
                    return;
                }
            }
        });
        ui.await("roster " + members, () -> ui.visible(R.id.open_group_chat) && ui.ready()
                && ui.count(ui.root(), R.id.member_name) == members);
    }

    private void admin(String password) throws Exception {
        create(1);
        selectGroup(1);
        invite();
        pause("roster");
        openRoom(NAME, true);
        send(FIRST);
        history(SECOND, 2);
        pause("exchange");
        ui.click(R.id.chat_back);
        ui.click(R.id.back_to_groups);
        create(2);
        selectGroup(1);
        openRoom(NAME, false);
        ui.await("empty namesake", () -> rows() == 0 && ui.visible(R.id.chat_notice));
        send("Chỉ có trong nhóm thứ hai");
        history("Chỉ có trong nhóm thứ hai", 1);
        pause("namesake");
        ui.click(R.id.chat_back);
        ui.click(R.id.back_to_groups);
        ui.await("two rows", () -> ui.count(ui.root(), R.id.group_name) == 2);
        selectGroup(2);
        openRoom(NAME, true);
        history(SECOND, 2);
        ui.click(R.id.chat_back);
        ui.click(R.id.rename_group);
        ui.dialog(UPDATED);
        ui.await("renamed", () -> ui.form() == null && ui.text(R.id.group_name, UPDATED) && ui.ready());
        pause("renamed");
        openRoom(UPDATED, true);
        for (int i = 1; i <= 4; i++) {
            send("Bài " + i);
            history("Bài " + i, 2 + i);
        }
        pause("sent-offline");
        sync("10-a", () -> rows() == 7 && !ui.visible(R.id.chat_progress));
        history(RETRY, 7);
        pause("retried");
        ui.click(R.id.chat_back);
        ui.click(R.id.member_action);
        ui.dialog(null);
        ui.await("one member", () -> ui.form() == null && ui.ready()
                && ui.count(ui.root(), R.id.member_name) == 1);
        openRoom(UPDATED, true);
        send(GAP);
        history(GAP, 8);
        pause("gap");
        ui.click(R.id.chat_back);
        invite();
        pause("readmitted");
        openRoom(UPDATED, true);
        history(GAP, 8);
        rotateDraft();
        ui.click(R.id.chat_back);
        ui.await("back to detail", () -> ui.text(R.id.group_name, UPDATED) && ui.ready());
        ui.click(R.id.nav_chat);
        ui.await("conversation tab", () -> ui.visible(R.id.chat_search) && rows() == 2);
        ui.click(R.id.nav_groups);
        ui.await("returned to groups", () -> ui.count(ui.root(), R.id.group_name) == 2);
        selectGroup(2);
        openRoom(UPDATED, true);
        history(GAP, 8);
        boolean[] retained = new boolean[1];
        ui.test.runOnMainSync(() -> retained[0] = ui.text(R.id.chat_input, "Nháp khi xoay"));
        ui.signal(retained[0] ? "draft-retained" : "draft-discarded");
        pause("restart");
        sync("17-a", () -> rows() == 9);
        history("Sau khởi động lại", 9);
        showLatest();
        pause("persisted");
        ui.click(R.id.chat_back);
        ui.click(R.id.back_to_groups);
        ui.click(R.id.nav_ai);
        ui.await("mock history A", () -> ui.visible(R.id.ai_answer) && ui.visible(R.id.ai_question));
        checkLight(R.id.ai_scroll);
        ui.test.runOnMainSync(() -> ui.root().findViewById(R.id.ai_scroll)
                .scrollTo(0, ui.root().findViewById(R.id.ai_history_list).getTop()));
        pause("ai-a");
        ui.click(R.id.nav_account);
        ui.await("A profile", () -> ui.text(R.id.profile_name, "An"));
        ui.click(R.id.profile_settings);
        ui.click(R.id.settings_logout);
        ui.dialog(null);
        login("0000000003", password);
        ui.click(R.id.nav_chat);
        ui.await("no A chat", () -> ui.text(R.id.chat_notice, ui.string(R.string.chat_no_rooms))
                && rows() == 0 && !ui.visible(R.id.chat_input));
        pause("c-chat");
        ui.click(R.id.nav_groups);
        ui.await("no A group", () -> ui.visible(R.id.empty_groups) && ui.ready() && !ui.visible(R.id.group_name));
        GroupDao dao = GroupDatabase.get(ui.activity).groups();
        if (!dao.ids(ownerA).contains(firstId) || !dao.ids(ownerC).isEmpty() || !dao.cachedRosters(ownerC).isEmpty())
            throw new AssertionError("Room owner isolation");
        pause("c-groups");
        ui.click(R.id.nav_ai);
        ui.await("no A history", () -> ui.visible(R.id.ai_welcome) && !ui.visible(R.id.ai_answer)
                && ui.text(R.id.ai_input, ""));
        pause("c-ai");
        ui.click(R.id.nav_groups);
        ui.await("C groups before revocation", () -> ui.visible(R.id.empty_groups));
        pause("create-c");
        ui.await("live C group", () -> ui.text(R.id.group_name, "Nhóm của Chi") && ui.ready());
        pause("revoke");
        ui.await("session revoked", () -> !ui.visible(R.id.empty_groups) && !ui.visible(R.id.group_name)
                && ui.visible(R.id.groups_status) && !ui.root().findViewById(R.id.open_create_group).isEnabled());
        pause("revoked");
        loginRequired();
    }

    private void rotateDraft() throws Exception {
        ui.test.runOnMainSync(() -> ui.set(R.id.chat_input, "Nháp khi xoay"));
        ui.showKeyboard(R.id.chat_input);
        pause("keyboard");
        ui.hideKeyboard(R.id.chat_input);
        ui.rotate(UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE);
        ui.await("landscape draft", () -> ui.text(R.id.chat_input, "Nháp khi xoay")
                && ui.text(R.id.chat_title, UPDATED) && rows() == 8);
        pause("rotated");
        ui.rotate(UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT);
        ui.await("portrait draft", () -> ui.text(R.id.chat_input, "Nháp khi xoay") && rows() == 8);
    }

    private void member() throws Exception {
        ui.await("live invitation", () -> ui.text(R.id.group_name, NAME));
        pause("invited");
        ui.click(R.id.group_name);
        ui.await("no admin actions", () -> ui.ready() && ui.count(ui.root(), R.id.member_name) == 2
                && !ui.visible(R.id.rename_group) && !ui.visible(R.id.open_add_member)
                && !ui.visible(R.id.member_action));
        pause("roster");
        openRoom(NAME, true);
        history(FIRST, 1);
        send(SECOND);
        history(SECOND, 2);
        pause("exchange");
        sync("07-b", () -> ui.text(R.id.chat_title, UPDATED) && rows() == 2);
        pause("renamed");
        ui.await("offline", () -> ui.text(R.id.chat_notice, ui.string(R.string.chat_offline)));
        pause("offline");
        sync("09-b", () -> rows() == 6);
        history("Bài 4", 6);
        pause("caught-up");
        ui.await("offline again", () -> ui.text(R.id.chat_notice, ui.string(R.string.chat_offline)));
        send(RETRY);
        ui.await("retry offered", () -> ui.visible(R.id.retry));
        showLatest();
        ui.await("retry on screen", this::retryVisible);
        String[] failedId = new String[1];
        ui.test.runOnMainSync(() -> failedId[0] = RetryProbe.failedId(ui.root().findViewById(R.id.chat_list)));
        ui.signal("failed-id-" + failedId[0]);
        pause("failed-send");
        ui.await("reconnected", () -> new ViewModelProvider(ui.activity)
                .get(GroupRealtimeViewModel.class).state().getValue()
                == GroupRealtime.State.SYNCED && !ui.visible(R.id.chat_progress));
        sync("10-b", () -> !ui.visible(R.id.chat_notice) && !ui.visible(R.id.chat_progress));
        ui.click(R.id.retry);
        history(RETRY, 7);
        ui.test.runOnMainSync(() -> ui.set(R.id.chat_input, "Nháp phải được xóa"));
        pause("retried");
        ui.await("access removed", () -> ui.text(R.id.chat_notice, ui.string(R.string.chat_removed))
                && !ui.visible(R.id.chat_input) && rows() == 0 && inputEmpty());
        pause("removed");
        ui.click(R.id.chat_back);
        ui.await("roster restored", () -> ui.text(R.id.group_name, UPDATED) && ui.ready()
                && ui.count(ui.root(), R.id.member_name) == 2 && !ui.visible(R.id.rename_group));
        openRoom(UPDATED, true);
        history(GAP, 8);
        pause("returned");
        sync("17-b", () -> rows() == 9);
        history("Sau khởi động lại", 9);
        showLatest();
        pause("persisted");
        ui.test.runOnMainSync(() -> ui.set(R.id.chat_input, "Nháp trước khi hết hạn"));
        pause("expire");
        ui.await("expired in room", () -> ui.text(R.id.chat_notice, ui.string(R.string.chat_login))
                && !ui.visible(R.id.chat_input) && rows() == 0 && inputEmpty());
        pause("expired");
        loginRequired();
    }

    private boolean retryVisible() {
        RecyclerView list = ui.root().findViewById(R.id.chat_list);
        RecyclerView.ViewHolder last = list.findViewHolderForAdapterPosition(rows() - 1);
        if (last == null) return false;
        View retry = last.itemView.findViewById(R.id.retry);
        return retry != null && retry.isShown() && retry.getGlobalVisibleRect(new android.graphics.Rect());
    }

    private boolean inputEmpty() {
        TextView input = ui.root().findViewById(R.id.chat_input);
        return input.length() == 0;
    }

    private void loginRequired() {
        // Expiry and revocation must return to login automatically, without tapping a private tab.
        ui.await("signed out with private content locked", () -> {
            AccountViewModel account = new ViewModelProvider(ui.activity).get(AccountViewModel.class);
            if (account.session().getValue() != AccountViewModel.Session.SIGNED_OUT
                    || account.displayName() != null) return false;
            if (!ui.visible(R.id.phone_field) || !ui.visible(R.id.pass_field)
                    || !ui.visible(R.id.primary_action) || ui.visible(R.id.name_field)) return false;
            TextView password = ui.root().findViewById(R.id.pass_field);
            if (!password.isEnabled() || password.length() != 0
                    || !ui.root().findViewById(R.id.primary_action).isEnabled()) return false;
            return !ui.visible(R.id.bottom_navigation) && !ui.visible(R.id.nav_account)
                    && !ui.visible(R.id.chat_list) && !ui.visible(R.id.message_body)
                    && !ui.visible(R.id.chat_input) && !ui.visible(R.id.chat_photo)
                    && !ui.visible(R.id.group_list) && !ui.visible(R.id.group_name)
                    && !ui.visible(R.id.member_list) && !ui.visible(R.id.open_create_group)
                    && !ui.visible(R.id.ai_history_list) && !ui.visible(R.id.contact_list)
                    && !ui.visible(R.id.feed_list) && !ui.visible(R.id.profile_avatar);
        });
    }
}
