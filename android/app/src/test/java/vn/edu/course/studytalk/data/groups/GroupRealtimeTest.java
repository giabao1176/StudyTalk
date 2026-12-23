package vn.edu.course.studytalk.data.groups;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import okhttp3.HttpUrl;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

import static org.junit.Assert.*;

public class GroupRealtimeTest {
    private final String owner = UUID.randomUUID().toString();
    private final String id = UUID.randomUUID().toString();
    private String token = token(owner);
    private final List<FakeSocket> sockets = new ArrayList<>();
    private final List<String> syncs = new ArrayList<>();
    private final List<GroupRealtime.State> states = new ArrayList<>();
    private final List<Integer> delays = new ArrayList<>();
    private final ArrayDeque<Runnable> pending = new ArrayDeque<>();
    private IOException failure;
    private final GroupRealtime realtime = new GroupRealtime(HttpUrl.get("https://localhost/"),
            (request, listener) -> {
                FakeSocket socket = new FakeSocket(request, listener);
                sockets.add(socket);
                return socket;
            }, () -> token, (sent, group, invalidate) -> {
                assertEquals(token, sent);
                if (failure != null) throw failure;
                syncs.add(group == null ? "snapshot" : invalidate ? "invalidate" : group);
            }, Runnable::run, (seconds, task) -> {
                delays.add(seconds);
                pending.add(task);
            }, Runnable::run, states::add);

    private static String token(String id) {
        String claims = "{\"sub\":\"" + id + "\",\"exp\":4102444800}";
        return "h." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                claims.getBytes(StandardCharsets.UTF_8)) + "." + UUID.randomUUID();
    }

    private FakeSocket start() {
        realtime.setActive(true);
        return sockets.get(sockets.size() - 1);
    }

    @Test public void rotationKeepsOneAuthenticatedSocketAndFiltersEvents() {
        FakeSocket socket = start();
        socket.open();
        assertSame(socket, start());
        assertEquals(1, sockets.size());
        assertEquals("https://localhost/api/realtime", socket.request.url().toString());
        assertEquals("Bearer " + token, socket.request.header("Authorization"));
        socket.listener.onMessage(socket, "{");
        socket.sendEvent("chat.created", id);
        socket.sendEvent("group.created", "bad");
        for (String action : Arrays.asList("created", "renamed", "member_added", "member_removed", "invalidated")) {
            socket.sendEvent("group." + action, id);
        }
        assertEquals(Arrays.asList("snapshot", id, id, id, id, "invalidate"), syncs);
    }

    @Test public void readReceiptsOnlyRefreshUnreadCountsOnTheCurrentSocket() {
        List<String> reads = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        realtime.onRead(reads::add);
        realtime.onChat((room, removed) -> messages.add(room));
        FakeSocket socket = start();
        socket.sendEvent("chat.read", "bad");
        socket.sendEvent("chat.read", id);
        realtime.setActive(false);
        socket.sendEvent("chat.read", id);
        assertEquals(Collections.singletonList(id), reads);
        assertTrue(messages.isEmpty());
        assertTrue(syncs.isEmpty());
    }

    @Test public void chatEventsUseCurrentSocketWithoutReadingTheGroupRoster() {
        List<String> events = new ArrayList<>();
        realtime.onChat((room, removed) -> events.add(room + removed));
        FakeSocket socket = start();
        socket.sendEvent("chat.message", "bad");
        socket.sendEvent("chat.message", id);
        socket.sendEvent("group.invalidated", id);
        realtime.setActive(false);
        socket.sendEvent("chat.message", id);
        assertEquals(Arrays.asList(id + "false", id + "true"), events);
        assertEquals(Collections.singletonList("invalidate"), syncs);
    }

    @Test public void feedEventsRequireValidIdAndCurrentSession() {
        List<String> events = new ArrayList<>();
        realtime.onFeed(events::add);
        FakeSocket socket = start();
        socket.listener.onMessage(socket, "{\"version\":1,\"type\":\"feed.changed\",\"postId\":\"bad\"}");
        socket.listener.onMessage(socket, "{\"version\":1,\"type\":\"feed.changed\",\"postId\":\"" + id + "\"}");
        realtime.setActive(false);
        socket.listener.onMessage(socket, "{\"version\":1,\"type\":\"feed.changed\",\"postId\":\"" + id + "\"}");
        assertEquals(Collections.singletonList(id), events);
        assertTrue(syncs.isEmpty());
    }

    @Test public void callInvitationsRequireValidIdAndCurrentSession() {
        List<String> events = new ArrayList<>();
        realtime.onCall((room, call) -> events.add(room + call));
        FakeSocket socket = start();
        socket.listener.onMessage(socket, "{\"version\":1,\"type\":\"call.invite\",\"conversationId\":\"" + id + "\",\"callId\":\"bad\"}");
        socket.listener.onMessage(socket, "{\"version\":1,\"type\":\"call.invite\",\"conversationId\":\"" + id + "\",\"callId\":\"" + owner + "\"}");
        realtime.setActive(false);
        socket.sendEvent("call.invite", id);
        assertEquals(Collections.singletonList(id + owner), events);
        assertTrue(syncs.isEmpty());
    }

    @Test public void cappedBackoffRestartsSnapshotAndResetsAfterSuccess() {
        FakeSocket socket = start();
        socket.open();
        for (int i = 0; i < 7; i++) {
            socket.fail(null);
            socket.fail(null);
            assertEquals(1, pending.size());
            pending.remove().run();
            socket = sockets.get(sockets.size() - 1);
        }
        socket.open();
        assertEquals(Arrays.asList("snapshot", "snapshot"), syncs);
        failure = new IOException();
        socket.sendEvent("group.renamed", id);
        assertEquals(Arrays.asList(1, 2, 4, 8, 16, 30, 30, 1), delays);
        realtime.setActive(false);
        pending.remove().run();
        assertEquals(8, sockets.size());
    }

    @Test public void oldCallbacksCannotSyncOrRejectNewSessionEvenWithSameAccount() {
        FakeSocket old = start();
        realtime.setActive(false);
        assertTrue(old.cancelled);
        token = token(owner);
        FakeSocket next = start();
        old.open();
        old.sendEvent("group.invalidated", id);
        old.listener.onClosing(old, 4401, "");
        assertTrue(states.isEmpty());
        next.open();
        token = token(UUID.randomUUID().toString());
        next.sendEvent("group.created", id);
        assertEquals(Collections.singletonList("snapshot"), syncs);
        assertTrue(next.cancelled);
        assertTrue(pending.isEmpty());
    }

    @Test public void unauthorizedUpgradeRevocationAndRest401StopRetries() {
        FakeSocket first = start();
        first.fail(new Response.Builder().request(first.request).protocol(Protocol.HTTP_1_1)
                .code(401).message("Unauthorized").build());
        realtime.setActive(false);
        FakeSocket next = start();
        next.listener.onClosing(next, 4401, "");
        realtime.setActive(false);
        failure = new GroupsRepository.Failure(401);
        start().open();
        assertEquals(Collections.nCopies(3, GroupRealtime.State.REJECTED), states);
        assertTrue(pending.isEmpty());
    }

    @Test public void revalidatedSessionReopensExactlyOneSocketAndCatchesUp() {
        FakeSocket rejected = start();
        rejected.open();
        rejected.listener.onClosing(rejected, 4401, "");
        assertTrue(pending.isEmpty());
        assertTrue(rejected.cancelled);
        FakeSocket resumed = start(); // Account successfully revalidated the same token
        assertEquals(2, sockets.size());
        assertSame(resumed, start());
        rejected.fail(null);
        resumed.open();
        assertEquals(Arrays.asList("snapshot", "snapshot"), syncs);
        assertTrue(pending.isEmpty());
    }

    @Test public void signedOutOrMalformedLocalSessionsCannotStartSockets() {
        token = null;
        realtime.setActive(true);
        token = "invalid";
        realtime.setActive(true);
        assertTrue(sockets.isEmpty());
        assertEquals(Collections.singletonList(GroupRealtime.State.REJECTED), states);
        token = token(owner);
        start().open();
        assertEquals(Collections.singletonList("snapshot"), syncs);
    }

    private static final class FakeSocket implements WebSocket {
        final Request request;
        final WebSocketListener listener;
        boolean cancelled;

        FakeSocket(Request request, WebSocketListener listener) {
            this.request = request;
            this.listener = listener;
        }

        void open() { listener.onOpen(this, null); }
        void fail(Response response) { listener.onFailure(this, new IOException(), response); }
        void sendEvent(String type, String id) {
            listener.onMessage(this, "{\"version\":1,\"type\":\"" + type
                    + "\",\"conversationId\":\"" + id + "\"}");
        }
        @Override public Request request() { return request; }
        @Override public long queueSize() { return 0; }
        @Override public boolean send(String text) { throw new AssertionError(); }
        @Override public boolean send(ByteString bytes) { throw new AssertionError(); }
        @Override public boolean close(int code, String reason) { return true; }
        @Override public void cancel() { cancelled = true; }
    }
}
