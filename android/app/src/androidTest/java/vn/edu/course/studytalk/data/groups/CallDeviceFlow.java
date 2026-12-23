package vn.edu.course.studytalk.data.groups;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.Manifest;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.util.function.BooleanSupplier;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.webrtc.PeerConnection;
import org.webrtc.RTCStats;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.call.CallActivity;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.content.ContextCompat;

/** Smoke test only: one disposable Android joins a fixture call without proving media connectivity. */
final class CallDeviceFlow {
    private final Instrumentation test;
    private MainActivity main;
    CallDeviceFlow(Instrumentation test) { this.test = test; }
    void run(Bundle args) {
        String phone = args.getString("phoneA"), password = args.getString("password"), room = args.getString("conversationId");
        String scenario = args.getString("scenario", "call-smoke");
        int expectedCount = Integer.parseInt(args.getString("expectedCount", "2"));
        boolean hostAudio = "yes".equals(args.getString("hostAudio"));
        if (phone == null || password == null || room == null) throw new AssertionError("Missing fixtures");
        main = (MainActivity) test.startActivitySync(new Intent(test.getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        try {
            await("login", () -> shown(R.id.pass_field) && shown(R.id.primary_action)
                    && main.findViewById(R.id.primary_action).isEnabled());
            test.runOnMainSync(() -> {
                ((TextView) main.findViewById(R.id.phone_field)).setText(phone);
                ((TextView) main.findViewById(R.id.pass_field)).setText(password);
                if (!main.findViewById(R.id.primary_action).performClick()) throw new AssertionError("Login unavailable");
            });
            await("signed in", () -> shown(R.id.feed_list));
            if (scenario.startsWith("call-permission-")) {
                runPermission(scenario, room);
                return;
            }
            if (scenario.startsWith("call-invite-listener-")) {
                runInviteListener(scenario);
                return;
            }
            if (scenario.startsWith("call-invite-origin-")) {
                runInviteOrigin(scenario, room);
                return;
            }
            Intent intent = new Intent(test.getTargetContext(), CallActivity.class).putExtra(CallActivity.CONVERSATION, room)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            CallActivity call = (CallActivity) test.startActivitySync(intent);
            try {
                int mask = Configuration.UI_MODE_NIGHT_MASK;
                if (main.getDelegate().getLocalNightMode() != call.getDelegate().getLocalNightMode()
                        || (main.getResources().getConfiguration().uiMode & mask)
                        != (call.getResources().getConfiguration().uiMode & mask)) {
                    throw new AssertionError("Call must use the same night mode as MainActivity");
                }
                await("joined call", () -> {
                    TextView count = call.findViewById(R.id.call_participants);
                    if (count == null) return false;
                    for (int n = 1; n <= expectedCount; n++) {
                        if (call.getString(R.string.call_count, n).contentEquals(count.getText())) return true;
                    }
                    return false;
                });
                test.runOnMainSync(() -> {
                    View mute = call.findViewById(R.id.call_mute);
                    if (!mute.performClick() || !call.getString(R.string.call_unmute).contentEquals(((TextView) mute).getText()))
                        throw new AssertionError("Mute control failed");
                    if (!mute.performClick()) throw new AssertionError("Unmute control failed");
                });
                verifySpeakerToggle(call);
                if (!"call-smoke".equals(scenario)) {
                    if ("call-live-a".equals(scenario)) {
                        Bundle status = new Bundle();
                        status.putString("stream", "STEP call-ready\n");
                        test.sendStatus(1, status);
                    }
                    await("two participants connected", () -> {
                        TextView count = call.findViewById(R.id.call_participants);
                        TextView status = call.findViewById(R.id.call_status);
                        return count != null && status != null
                                && call.getString(R.string.call_count, expectedCount).contentEquals(count.getText())
                                && call.getString(R.string.call_connected).contentEquals(status.getText());
                    });
                    awaitAudioPackets(call, expectedCount - 1);
                    turnSpeakerOnForAudioTest(call);
                    report("STEP call-connected\n");
                    if (hostAudio && "call-live-b".equals(scenario) && expectedCount == 2) awaitNonSilentAudio(call, 1);
                    SystemClock.sleep(20000);
                }
            } finally { test.runOnMainSync(call::finish); }
        } finally { test.runOnMainSync(main::finish); }
    }

    private void runPermission(String scenario, String room) {
        CallActivity call = (CallActivity) test.startActivitySync(new Intent(test.getTargetContext(), CallActivity.class)
                .putExtra(CallActivity.CONVERSATION, room).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        boolean grant = "call-permission-grant".equals(scenario);
        clickAccessibleText(grant ? "While using the app" : "Deny");
        if (grant) {
            await("permission grant and call start", () -> shownOn(call, R.id.call_participants)
                    && ContextCompat.checkSelfPermission(test.getTargetContext(), Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED);
            test.runOnMainSync(() -> call.finish());
        } else {
            await("permission denial closes call", call::isFinishing);
            if (ContextCompat.checkSelfPermission(test.getTargetContext(), Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) throw new AssertionError("Microphone permission was unexpectedly granted");
        }
    }

    private void runInviteListener(String scenario) {
        GroupRealtimeViewModel realtime = new ViewModelProvider(main).get(GroupRealtimeViewModel.class);
        await("realtime connection", () -> realtime.state().getValue() == vn.edu.course.studytalk.data.groups.GroupRealtime.State.SYNCED);
        test.runOnMainSync(() -> realtime.call().observe(main, invitation -> {
            if (invitation != null) report("STEP invite-received\n");
        }));
        report("STEP invite-listening\n");
        boolean accept = "call-invite-listener-accept".equals(scenario);
        android.app.Instrumentation.ActivityMonitor monitor = null;
        if (accept) monitor = test.addMonitor(CallActivity.class.getName(), null, false);
        clickAccessibleText(accept ? main.getString(R.string.call_join) : main.getString(R.string.call_decline));
        if (accept) {
            Activity accepted = test.waitForMonitorWithTimeout(monitor, 15000);
            test.removeMonitor(monitor);
            if (!(accepted instanceof CallActivity)) throw new AssertionError("Accept did not open CallActivity");
            CallActivity call = (CallActivity) accepted;
            awaitConnected(call, 2);
            awaitAudioPackets(call, 1);
            report("STEP invite-accepted\n");
            test.runOnMainSync(call::finish);
        } else {
            await("decline returns to main", () -> shown(R.id.feed_list));
            report("STEP invite-declined\n");
        }
    }

    private void runInviteOrigin(String scenario, String room) {
        CallActivity call = (CallActivity) test.startActivitySync(new Intent(test.getTargetContext(), CallActivity.class)
                .putExtra(CallActivity.CONVERSATION, room).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        boolean accept = "call-invite-origin-accept".equals(scenario);
        await("outgoing call opened", () -> shownOn(call, R.id.call_participants)
                && call.getString(R.string.call_count, 1).contentEquals(((TextView) call.findViewById(R.id.call_participants)).getText()));
        report("STEP call-ready\n");
        if (accept) {
            awaitConnected(call, 2);
            awaitAudioPackets(call, 1);
        } else {
            SystemClock.sleep(6000);
            TextView count = call.findViewById(R.id.call_participants);
            if (count == null || !call.getString(R.string.call_count, 1).contentEquals(count.getText()))
                throw new AssertionError("Declined invite changed caller participant count");
            if (call.getString(R.string.call_connected).contentEquals(((TextView) call.findViewById(R.id.call_status)).getText()))
                throw new AssertionError("Caller connected after invite was declined");
            report("STEP decline-left-caller-alone\n");
        }
        test.runOnMainSync(call::finish);
    }

    private void awaitConnected(CallActivity call, int count) {
        await("connected participants", () -> {
            TextView participants = call.findViewById(R.id.call_participants);
            TextView status = call.findViewById(R.id.call_status);
            return participants != null && status != null && call.getString(R.string.call_count, count).contentEquals(participants.getText())
                    && call.getString(R.string.call_connected).contentEquals(status.getText());
        });
    }

    private void verifySpeakerToggle(CallActivity call) {
        AudioManager audio = (AudioManager) call.getSystemService(android.content.Context.AUDIO_SERVICE);
        boolean initial = audio.isSpeakerphoneOn();
        test.runOnMainSync(() -> {
            if (!call.findViewById(R.id.call_speaker).performClick()) throw new AssertionError("Speaker control unavailable");
        });
        await("speaker route enabled", () -> audio.isSpeakerphoneOn() != initial);
        test.runOnMainSync(() -> {
            if (!call.findViewById(R.id.call_speaker).performClick()) throw new AssertionError("Speaker control unavailable");
        });
        await("speaker route restored", () -> audio.isSpeakerphoneOn() == initial);
    }

    private void turnSpeakerOnForAudioTest(CallActivity call) {
        AudioManager audio = (AudioManager) call.getSystemService(android.content.Context.AUDIO_SERVICE);
        if (!audio.isSpeakerphoneOn()) {
            test.runOnMainSync(() -> call.findViewById(R.id.call_speaker).performClick());
            await("speaker route enabled for audio check", audio::isSpeakerphoneOn);
        }
    }

    private void awaitNonSilentAudio(CallActivity call, int expectedPeers) {
        long end = SystemClock.elapsedRealtime() + 30000;
        AtomicReference<String> observed = new AtomicReference<>("no inbound audio stats");
        do {
            try {
                java.lang.reflect.Field sessionField = CallActivity.class.getDeclaredField("session");
                sessionField.setAccessible(true);
                Object session = sessionField.get(call);
                java.lang.reflect.Field peersField = session.getClass().getDeclaredField("peers");
                peersField.setAccessible(true);
                Map<?, ?> peers = (Map<?, ?>) peersField.get(session);
                if (peers.size() != expectedPeers) { SystemClock.sleep(300); continue; }
                CountDownLatch received = new CountDownLatch(1);
                AtomicBoolean energy = new AtomicBoolean();
                for (Object peer : peers.values()) {
                    java.lang.reflect.Field connection = peer.getClass().getDeclaredField("connection");
                    connection.setAccessible(true);
                    ((PeerConnection) connection.get(peer)).getStats(report -> {
                        for (RTCStats stat : report.getStatsMap().values()) {
                            Object value = stat.getMembers().get("totalAudioEnergy");
                            if ("inbound-rtp".equals(stat.getType()) && "audio".equals(stat.getMembers().get("kind"))) {
                                Object level = stat.getMembers().get("audioLevel");
                                observed.set("totalAudioEnergy=" + value + ", audioLevel=" + level
                                        + ", packetsReceived=" + stat.getMembers().get("packetsReceived"));
                                if (value instanceof Number && ((Number) value).doubleValue() > 0.000001) energy.set(true);
                            }
                        }
                        received.countDown();
                    });
                    if (!received.await(5, TimeUnit.SECONDS)) break;
                }
                if (energy.get()) return;
            } catch (ReflectiveOperationException | InterruptedException error) { throw new AssertionError(error); }
            SystemClock.sleep(300);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("No non-silent inbound audio energy after host microphone speech test; " + observed.get());
    }

    private boolean shownOn(CallActivity activity, int id) {
        View view = activity.findViewById(id);
        return view != null && view.isShown();
    }

    private void clickAccessibleText(String text) {
        long end = SystemClock.elapsedRealtime() + 15000;
        String visibleNodes = "no active accessibility root";
        do {
            AccessibilityNodeInfo root = test.getUiAutomation().getRootInActiveWindow();
            if (root != null) {
                visibleNodes = describe(root, 0);
                for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(text)) {
                    AccessibilityNodeInfo candidate = node;
                    for (int depth = 0; candidate != null && depth < 6; depth++) {
                        if (candidate.isClickable() && candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
                        candidate = candidate.getParent();
                    }
                }
            }
            SystemClock.sleep(200);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("Timed out waiting for accessible action: " + text + "; visible=" + visibleNodes);
    }

    private String describe(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 8) return "";
        CharSequence label = node.getText();
        CharSequence description = node.getContentDescription();
        StringBuilder result = new StringBuilder();
        if ((label != null && label.length() > 0) || (description != null && description.length() > 0)) {
            result.append("[").append(label).append("|").append(description).append("]");
        }
        for (int index = 0; index < node.getChildCount(); index++) {
            String child = describe(node.getChild(index), depth + 1);
            if (result.length() + child.length() > 1500) break;
            result.append(child);
        }
        return result.toString();
    }

    private void report(String line) {
        Bundle status = new Bundle();
        status.putString("stream", line);
        test.sendStatus(1, status);
    }
    private boolean shown(int id) { View v = main.findViewById(id); return v != null && v.isShown(); }
    private void awaitAudioPackets(CallActivity call, int expectedPeers) {
        long end = SystemClock.elapsedRealtime() + 30000;
        do {
            try {
                java.lang.reflect.Field sessionField = CallActivity.class.getDeclaredField("session");
                sessionField.setAccessible(true);
                Object session = sessionField.get(call);
                java.lang.reflect.Field peersField = session.getClass().getDeclaredField("peers");
                peersField.setAccessible(true);
                Map<?, ?> peers = (Map<?, ?>) peersField.get(session);
                if (peers.size() != expectedPeers) { SystemClock.sleep(300); continue; }
                boolean allPassed = true;
                for (Object peer : peers.values()) {
                    java.lang.reflect.Field connection = peer.getClass().getDeclaredField("connection");
                    connection.setAccessible(true);
                    PeerConnection pc = (PeerConnection) connection.get(peer);
                    CountDownLatch received = new CountDownLatch(1);
                    AtomicBoolean inbound = new AtomicBoolean(), outbound = new AtomicBoolean();
                    pc.getStats(report -> {
                        for (RTCStats stat : report.getStatsMap().values()) {
                            Object kind = stat.getMembers().get("kind");
                            Object in = stat.getMembers().get("packetsReceived"), out = stat.getMembers().get("packetsSent");
                            if ("audio".equals(kind) && "inbound-rtp".equals(stat.getType()) && in instanceof Number && ((Number) in).longValue() > 0) inbound.set(true);
                            if ("audio".equals(kind) && "outbound-rtp".equals(stat.getType()) && out instanceof Number && ((Number) out).longValue() > 0) outbound.set(true);
                        }
                        received.countDown();
                    });
                    if (!received.await(5, TimeUnit.SECONDS) || !inbound.get() || !outbound.get()) allPassed = false;
                }
                if (allPassed) return;
            } catch (ReflectiveOperationException | InterruptedException error) { throw new AssertionError(error); }
            SystemClock.sleep(300);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("No inbound and outbound WebRTC audio packets");
    }
    private void await(String label, BooleanSupplier condition) {
        long end = SystemClock.elapsedRealtime() + 60000;
        boolean[] found = {false};
        do {
            test.runOnMainSync(() -> found[0] = condition.getAsBoolean());
            if (found[0]) return;
            SystemClock.sleep(200);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("Timed out at " + label);
    }
}
