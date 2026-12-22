package vn.edu.course.studytalk.data.groups;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import java.util.function.BooleanSupplier;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.webrtc.PeerConnection;
import org.webrtc.RTCStats;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.call.CallActivity;

/** Smoke test only: one disposable Android joins a fixture call without proving media connectivity. */
final class CallDeviceFlow {
    private final Instrumentation test;
    private MainActivity main;
    CallDeviceFlow(Instrumentation test) { this.test = test; }
    void run(Bundle args) {
        String phone = args.getString("phoneA"), password = args.getString("password"), room = args.getString("conversationId");
        String scenario = args.getString("scenario", "call-smoke");
        int expectedCount = Integer.parseInt(args.getString("expectedCount", "2"));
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
            Intent intent = new Intent(test.getTargetContext(), CallActivity.class).putExtra(CallActivity.CONVERSATION, room)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            CallActivity call = (CallActivity) test.startActivitySync(intent);
            try {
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
                    SystemClock.sleep(20000);
                }
            } finally { test.runOnMainSync(call::finish); }
        } finally { test.runOnMainSync(main::finish); }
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
