package vn.edu.course.studytalk.data.groups;

import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import java.util.function.BooleanSupplier;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.chat.RetryProbe;
import vn.edu.course.studytalk.ui.feed.FeedAttachmentDeviceTest;
import vn.edu.course.studytalk.ui.groups.GroupChatContract;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;

/** Opt-in test: only run against a disposable emulator and isolated fixture backend. */
final class ContactsDeviceFlow {
    private final Instrumentation test;
    private MainActivity activity;

    ContactsDeviceFlow(Instrumentation test) { this.test = test; }

    void runLive(Bundle args) {
        boolean alice = "contacts-live-a".equals(args.getString("scenario"));
        String phoneA = args.getString("phoneA");
        String phoneB = args.getString("phoneB");
        String password = args.getString("password");
        String expected = args.getString("conversationId");
        if (phoneA == null || phoneB == null || password == null || (!alice && expected == null)) {
            throw new AssertionError("Missing fixtures");
        }
        Intent intent = new Intent(test.getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity = (MainActivity) test.startActivitySync(intent);
        try {
            login(alice ? phoneA : phoneB, password, alice ? "Alice" : "Bob");
            click(R.id.nav_chat);
            click(R.id.chat_new);
            await("contacts ready", () -> enabled(R.id.button_conversations));
            if (alice) {
                test.runOnMainSync(() -> ((TextView) root().findViewById(R.id.phone_input)).setText(phoneB));
                click(R.id.button_search);
                await("Bob found", () -> text(R.id.search_result).contains("Bob") && enabled(R.id.button_add));
                click(R.id.button_add);
                await("confirmation", () -> dialog() != null && dialog().findViewById(android.R.id.button1) != null);
                clickDialogItem(android.R.id.button1);
                await("Bob saved", () -> text(R.id.contact_name).equals("Bob") && enabled(R.id.contact_open));
                click(R.id.contact_open);
                await("Alice room", () -> currentChatId() != null);
            } else {
                click(R.id.button_conversations);
                await("Bob direct", () -> dialog() != null && dialog().findViewById(R.id.direct_peer) != null
                        && "Alice".contentEquals(((TextView) dialog().findViewById(R.id.direct_peer)).getText()));
                clickDialogItem(R.id.direct_peer);
                await("Bob room", () -> expected.equals(currentChatId()));
            }
            await("socket connected", () -> new ViewModelProvider(activity)
                    .get(GroupRealtimeViewModel.class).state().getValue() == GroupRealtime.State.SYNCED);
            await("chat loaded", this::chatReady);
            if (alice) {
                Bundle status = new Bundle();
                status.putString("stream", "STEP direct-ready " + currentChatId() + "\n");
                test.sendStatus(1, status);
                await("Bob live message", () -> hasText(root(), chatId("message_body"), "Hello from Bob"));
                send("Hello from Alice");
            } else {
                send("Hello from Bob");
                await("Alice live reply", () -> hasText(root(), chatId("message_body"), "Hello from Alice"));
            }
        } finally {
            test.runOnMainSync(activity::finish);
        }
    }

    void run(Bundle args) {
        String phoneA = args.getString("phoneA");
        String phoneB = args.getString("phoneB");
        String password = args.getString("password");
        boolean checkChat = "yes".equals(args.getString("chat"));
        boolean checkRealtime = "yes".equals(args.getString("realtime"));
        boolean checkFeedRealtime = "yes".equals(args.getString("feedRealtime"));
        if (phoneA == null || phoneB == null || password == null) throw new AssertionError("Missing fixtures");
        Intent intent = new Intent(test.getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity = (MainActivity) test.startActivitySync(intent);
        try {
            login(phoneA, password, "Alice");
            click(R.id.nav_feed);
            click(R.id.compose_post);
            await("community composer", () -> enabled(R.id.feed_publish));
            try { FeedAttachmentDeviceTest.selectImage(test, activity); }
            catch (java.io.IOException error) { throw new AssertionError(error); }
            await("image selected", () -> text(R.id.feed_attachment_status).equals(activity.getString(R.string.feed_file_selected)));
            test.runOnMainSync(() -> ((TextView) root().findViewById(R.id.feed_input)).setText("Alice hỏi về Room?"));
            click(R.id.feed_publish);
            confirmCommunityPost();
            await("published community post", () -> hasText(root(), R.id.feed_body, "Alice hỏi về Room?"));
            if (checkFeedRealtime) {
                await("community realtime connected", () -> new ViewModelProvider(activity)
                        .get(GroupRealtimeViewModel.class).state().getValue() == GroupRealtime.State.SYNCED);
                final String[] postId = new String[1];
                test.runOnMainSync(() -> postId[0] = FeedAttachmentDeviceTest.postId(activity, "Alice hỏi về Room?"));
                if (postId[0] == null) throw new AssertionError("Missing community post ID");
                Bundle status = new Bundle(); status.putString("stream", "STEP direct-ready " + postId[0] + "\n");
                test.sendStatus(1, status);
                await("live community reply count", () -> hasText(root(), R.id.feed_replies,
                        activity.getString(R.string.feed_reply_count, 1)));
            }
            click(R.id.nav_chat);
            click(R.id.chat_new);
            await("contact search ready", () -> enabled(R.id.button_search));
            test.runOnMainSync(() -> ((TextView) root().findViewById(R.id.phone_input)).setText(phoneB));
            click(R.id.button_search);
            await("account found", () -> text(R.id.search_result).contains("Bob") && enabled(R.id.button_add));
            click(R.id.button_add);
            await("confirmation", () -> dialog() != null && dialog().findViewById(android.R.id.button1) != null);
            clickDialogItem(android.R.id.button1);
            await("contact saved", () -> text(R.id.contact_name).equals("Bob") && enabled(R.id.contact_open));
            click(R.id.contact_open);
            await("open chat", () -> currentChatId() != null);
            String firstId = currentChatId();
            if (checkChat) send("Hello Bob");
            if (checkRealtime) {
                await("realtime connected", () -> new ViewModelProvider(activity)
                        .get(GroupRealtimeViewModel.class).state().getValue() == GroupRealtime.State.SYNCED);
                await("initial chat load complete", this::chatReady);
                SystemClock.sleep(500);
                Bundle status = new Bundle();
                status.putString("stream", "STEP direct-ready " + firstId + "\n");
                test.sendStatus(1, status);
                await("live message from Bob", () -> hasText(root(), chatId("message_body"), "Live from Bob"));
            }
            test.runOnMainSync(() -> activity.getOnBackPressedDispatcher().onBackPressed());
            await("back to contacts", () -> visible(R.id.button_conversations));
            click(R.id.button_conversations);
            await("direct list", () -> dialog() != null && dialog().findViewById(R.id.direct_peer) != null);
            clickDialogItem(R.id.direct_peer);
            await("open cached direct", () -> firstId.equals(currentChatId()));

            click(R.id.chat_back);
            click(R.id.contacts_back);
            click(R.id.nav_account);
            await("Alice profile", () -> text(R.id.profile_name).equals("Alice"));
            click(R.id.profile_settings);
            click(R.id.settings_logout);
            await("confirmation", () -> dialog() != null && dialog().findViewById(android.R.id.button1) != null);
            clickDialogItem(android.R.id.button1);
            login(phoneB, password, "Bob");
            click(R.id.nav_feed);
            await("Bob sees Alice community post", () -> hasText(root(), R.id.feed_body, "Alice hỏi về Room?"));
            await("Bob sees image attachment", () -> visible(R.id.feed_open_attachment));
            click(R.id.feed_open_attachment);
            awaitImagePreview("test-image.png");
            test.getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
            awaitImagePreviewClosed("test-image.png");
            click(R.id.nav_chat);
            click(R.id.chat_new);
            await("Bob contacts isolated", () -> visible(R.id.empty_contacts) && !visible(R.id.contact_name)
                    && enabled(R.id.button_conversations));
            click(R.id.button_conversations);
            await("Bob direct", () -> dialog() != null && dialog().findViewById(R.id.direct_peer) != null
                    && "Alice".contentEquals(((TextView) dialog().findViewById(R.id.direct_peer)).getText()));
            clickDialogItem(R.id.direct_peer);
            await("same direct for Bob", () -> firstId.equals(currentChatId()));
            if (checkChat) {
                await("Bob receives Alice message", () -> hasText(root(), chatId("message_body"), "Hello Bob"));
                send("Hello Alice");
                click(R.id.chat_back);
                click(R.id.contacts_back);
                click(R.id.nav_account);
                await("Bob profile", () -> text(R.id.profile_name).equals("Bob"));
                click(R.id.profile_settings);
                click(R.id.settings_logout);
                await("confirmation", () -> dialog() != null && dialog().findViewById(android.R.id.button1) != null);
                clickDialogItem(android.R.id.button1);
                login(phoneA, password, "Alice");
                click(R.id.nav_chat);
                click(R.id.chat_new);
                await("Alice contact restored", () -> text(R.id.contact_name).equals("Bob")
                        && enabled(R.id.contact_open));
                click(R.id.contact_open);
                await("Alice receives Bob reply", () -> hasText(root(), chatId("message_body"), "Hello Alice"));
                click(R.id.chat_back);
                click(R.id.contacts_back);
                click(R.id.nav_chat);
                await("conversation preview", () -> hasText(root(), chatId("message_body"), "Bob")
                        && hasTextContaining(root(), chatId("message_meta"), "Hello Alice"));
                test.runOnMainSync(() -> ((TextView) root().findViewById(R.id.chat_search)).setText("no-match-fixture"));
                await("search with no results", () -> text(R.id.chat_notice).equals(
                        activity.getString(R.string.chat_no_matches)));
                test.runOnMainSync(() -> ((TextView) root().findViewById(R.id.chat_search)).setText("bob"));
                await("search finds Bob", () -> hasText(root(), chatId("message_body"), "Bob"));
                click(R.id.chat_new);
                await("new conversation opens contacts", () -> visible(R.id.button_search));
            }
        } finally {
            test.runOnMainSync(activity::finish);
        }
    }

    private void login(String phone, String password, String name) {
        await("login form", () -> visible(R.id.pass_field) && enabled(R.id.primary_action));
        test.runOnMainSync(() -> {
            ((TextView) root().findViewById(R.id.phone_field)).setText(phone);
            ((TextView) root().findViewById(R.id.pass_field)).setText(password);
        });
        click(R.id.primary_action);
        await("community home", () -> visible(R.id.feed_list));
        click(R.id.nav_account);
        await("logged in " + name, () -> !visible(R.id.pass_field) && name.equals(text(R.id.profile_name)));
    }

    private int chatId(String name) {
        int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
        if (id == 0) throw new AssertionError("Chat module is missing " + name);
        return id;
    }

    private boolean chatReady() {
        // Loop only shows the refresh button on error. Its enabled state still tracks loading and access.
        View refresh = root().findViewById(R.id.chat_refresh);
        return currentChatId() != null && enabled(R.id.chat_input) && !visible(R.id.chat_progress)
                && refresh != null && refresh.isEnabled() && !refresh.isShown();
    }

    private void send(String value) {
        int input = chatId("chat_input");
        int send = chatId("chat_send");
        int body = chatId("message_body");
        await("chat input", this::chatReady);
        test.runOnMainSync(() -> ((TextView) root().findViewById(input)).setText(value));
        await("send when ready", () -> visible(send) && enabled(send) && root().findViewById(send).performClick());
        await("sent " + value, () -> hasText(root(), body, value));
        int meta = chatId("message_meta");
        int sendingId = activity.getResources().getIdentifier("chat_sending", "string", activity.getPackageName());
        int failedId = activity.getResources().getIdentifier("chat_failed", "string", activity.getPackageName());
        if (sendingId == 0 || failedId == 0) throw new AssertionError("Chat status strings are missing");
        String sending = activity.getString(sendingId);
        String failed = activity.getString(failedId);
        await("server accepted " + value, () -> hasText(root(), body, value)
                && RetryProbe.delivered(root().findViewById(R.id.chat_list), value, null)
                && !hasText(root(), meta, sending) && !hasText(root(), meta, failed));
    }

    private boolean hasText(View view, int id, String expected) {
        if (view == null || !view.isShown()) return false;
        if (view.getId() == id && view instanceof TextView
                && expected.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), id, expected)) return true;
            }
        }
        return false;
    }

    private boolean hasTextContaining(View view, int id, String expected) {
        if (view == null || !view.isShown()) return false;
        if (view.getId() == id && view instanceof TextView
                && ((TextView) view).getText().toString().contains(expected)) return true;
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasTextContaining(group.getChildAt(i), id, expected)) return true;
            }
        }
        return false;
    }

    private String currentChatId() {
        Fragment fragment = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (!(fragment instanceof ChatFragment) || fragment.getArguments() == null) return null;
        return fragment.getArguments().getString(GroupChatContract.CONVERSATION_ID);
    }

    private Dialog dialog() { return findDialog(activity.getSupportFragmentManager()); }
    private Dialog findDialog(FragmentManager manager) {
        for (Fragment child : manager.getFragments()) {
            if (child instanceof DialogFragment) return ((DialogFragment) child).getDialog();
            Dialog nested = findDialog(child.getChildFragmentManager());
            if (nested != null) return nested;
        }
        return null;
    }

    private View root() {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            for (View window : android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                if (window.isShown() && window.findViewById(R.id.feed_publish) != null) return window;
            }
        }
        return activity.getWindow().getDecorView();
    }
    private boolean visible(int id) { View v = root().findViewById(id); return v != null && v.isShown(); }
    private boolean enabled(int id) { View v = root().findViewById(id); return v != null && v.isShown() && v.isEnabled(); }
    private String text(int id) { View v = root().findViewById(id); return v instanceof TextView && v.isShown()
            ? ((TextView) v).getText().toString() : ""; }

    private void click(int id) {
        await("enabled " + id, () -> enabled(id));
        test.runOnMainSync(() -> {
            View view = root().findViewById(id);
            while (!view.isClickable() && view.getParent() instanceof View) view = (View) view.getParent();
            if (!view.performClick()) throw new AssertionError("Cannot click " + id);
        });
    }

    private void clickDialogItem(int id) {
        test.runOnMainSync(() -> {
            View view = dialog().findViewById(id);
            while (!view.isClickable() && view.getParent() instanceof View) view = (View) view.getParent();
            if (!view.performClick()) throw new AssertionError("Cannot click dialog item " + id);
        });
    }

    private void confirmCommunityPost() {
        long until = SystemClock.elapsedRealtime() + 45000;
        do {
            android.view.accessibility.AccessibilityNodeInfo root = test.getUiAutomation().getRootInActiveWindow();
            if (root != null) {
                java.util.List<android.view.accessibility.AccessibilityNodeInfo> buttons =
                    root.findAccessibilityNodeInfosByText(activity.getString(R.string.feed_publish));
                for (android.view.accessibility.AccessibilityNodeInfo button : buttons) {
                    if ("android.widget.Button".contentEquals(button.getClassName()) && button.isClickable()
                            && button.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return;
                }
            }
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < until);
        throw new AssertionError("Timed out at community confirmation");
    }

    private void awaitImagePreview(String name) {
        long until = SystemClock.elapsedRealtime() + 45000;
        do {
            android.view.accessibility.AccessibilityNodeInfo root = test.getUiAutomation().getRootInActiveWindow();
            if (root != null) for (android.view.accessibility.AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(name)) {
                if ((node.getText() != null && name.contentEquals(node.getText())) ||
                        (node.getContentDescription() != null && name.contentEquals(node.getContentDescription()))) return;
            }
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < until);
        throw new AssertionError("Timed out at image preview");
    }
    private void awaitImagePreviewClosed(String name) {
        long until = SystemClock.elapsedRealtime() + 45000;
        do {
            android.view.accessibility.AccessibilityNodeInfo root = test.getUiAutomation().getRootInActiveWindow();
            boolean open = false;
            if (root != null) for (android.view.accessibility.AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(name)) {
                if (node.getText() != null && name.contentEquals(node.getText())) open = true;
            }
            if (!open) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < until);
        throw new AssertionError("Timed out closing image preview");
    }

    private void await(String name, BooleanSupplier condition) {
        long until = SystemClock.elapsedRealtime() + 45000;
        boolean[] result = {false};
        do {
            test.runOnMainSync(() -> result[0] = condition.getAsBoolean());
            if (result[0]) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < until);
        throw new AssertionError("Timed out at " + name);
    }
}
