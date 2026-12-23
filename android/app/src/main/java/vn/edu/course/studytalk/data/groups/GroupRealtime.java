package vn.edu.course.studytalk.data.groups;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import vn.edu.course.studytalk.R;

/** Receive-only connection. All socket callbacks, REST reads and Room writes share the Groups worker. */
public final class GroupRealtime {
    public enum State { SYNCED, DISCONNECTED, REJECTED }

    interface Sync {
        void run(String token, String id, boolean invalidate) throws IOException;
    }

    interface Retry {
        void after(int seconds, Runnable task);
    }

    private static final class Event {
        int version;
        String type;
        String conversationId;
        String postId, userId, callId;
        long updatedAt;
    }

    private static final int MAX_DELAY_SECONDS = 30;
    private static final int PING_SECONDS = 20;
    private static final int UNAUTHORIZED = 4401;
    private static final Gson JSON = new Gson();
    private final HttpUrl url;
    private final WebSocket.Factory factory;
    private final RoomGroupsRepository.TokenReader session;
    private final Sync sync;
    private final Executor worker;
    private final Retry retry;
    private final Executor main;
    private final Consumer<State> observer;
    private java.util.function.BiConsumer<String, Boolean> chatObserver;
    private Consumer<String> readObserver;
    private Consumer<String> feedObserver;
    private java.util.function.BiConsumer<String, String> callObserver;

    public void onCall(java.util.function.BiConsumer<String, String> observer) { callObserver = observer; }
    private java.util.function.BiConsumer<String, Long> profileObserver;
    public void onProfile(java.util.function.BiConsumer<String, Long> observer) { profileObserver = observer; }

    public void onFeed(Consumer<String> observer) { feedObserver = observer; }

    public void onRead(Consumer<String> observer) { readObserver = observer; }

    public void onChat(java.util.function.BiConsumer<String, Boolean> observer) {
        chatObserver = observer;
    }

    private volatile long generation;
    private boolean active;
    private WebSocket socket;
    private int delay;

    public static GroupRealtime create(Context context, Consumer<State> observer) {
        Context app = context.getApplicationContext();
        RoomGroupsRepository repository = RoomGroupsRepository.create(app);
        return new GroupRealtime(HttpUrl.get(app.getString(R.string.account_url)),
                RoomGroupsRepository.CLIENT.newBuilder().pingInterval(PING_SECONDS, TimeUnit.SECONDS).build(),
                repository::readToken, repository::synchronize,
                RoomGroupsRepository.WORKER,
                (seconds, task) -> RoomGroupsRepository.WORKER.schedule(task, seconds, TimeUnit.SECONDS),
                ContextCompat.getMainExecutor(app), observer);
    }

    GroupRealtime(HttpUrl base, WebSocket.Factory factory, RoomGroupsRepository.TokenReader session,
                  Sync sync, Executor worker, Retry retry, Executor main, Consumer<State> observer) {
        this.url = base.resolve("api/realtime");
        this.factory = factory;
        this.session = session;
        this.sync = sync;
        this.worker = worker;
        this.retry = retry;
        this.main = main;
        this.observer = observer;
    }

    // Main thread. A retained Activity ViewModel survives configuration changes.
    public void setActive(boolean enabled) {
        if (enabled == active) return;
        active = enabled;
        long ticket = ++generation;
        worker.execute(() -> {
            if (ticket != generation) return;
            disconnect();
            delay = 1;
            if (enabled) connect(ticket);
        });
    }

    private void disconnect() {
        WebSocket previous = socket;
        socket = null;
        if (previous != null) previous.cancel();
    }

    private void report(long ticket, State state) {
        main.execute(() -> {
            if (generation == ticket) observer.accept(state);
        });
    }

    // A stopped or replaced login has no retry timer. An explicit activation must work again.
    private void stopped(long ticket, boolean rejected) {
        main.execute(() -> {
            if (generation != ticket) return;
            active = false;
            generation++;
            if (rejected) observer.accept(State.REJECTED);
        });
    }

    private void connect(long ticket) {
        if (ticket != generation) return;
        String token;
        try {
            token = session.read();
            if (GroupSession.owner(token, System.currentTimeMillis() / 1000L) == null) {
                stopped(ticket, false);
                return;
            }
        } catch (Exception unavailable) {
            stopped(ticket, true);
            return;
        }
        Request request = new Request.Builder().url(url).header("Authorization", "Bearer " + token).build();
        socket = factory.newWebSocket(request, new Listener(ticket, token));
    }

    private final class Listener extends WebSocketListener {
        private final long ticket;
        private final String token;

        Listener(long ticket, String token) {
            this.ticket = ticket;
            this.token = token;
        }

        private boolean current(WebSocket source) {
            if (generation != ticket || source != socket) return false;
            try {
                if (token.equals(session.read())) return true;
                disconnect();
                stopped(ticket, false);
            } catch (Exception unavailable) {
                disconnect();
                stopped(ticket, true);
            }
            return false;
        }

        private void lost(boolean rejected) {
            disconnect();
            if (rejected) {
                stopped(ticket, true);
                return;
            }
            report(ticket, State.DISCONNECTED);
            int seconds = delay;
            delay = Math.min(delay * 2, MAX_DELAY_SECONDS);
            retry.after(seconds, () -> connect(ticket));
        }

        private void refresh(String id, boolean invalidate) {
            try {
                sync.run(token, id, invalidate);
                delay = 1;
                report(ticket, State.SYNCED);
            } catch (GroupsRepository.Failure error) {
                lost(error.status == 401);
            } catch (IOException | RuntimeException unavailable) {
                // Reconnect and retry a complete snapshot even when only REST was interrupted.
                lost(false);
            }
        }

        @Override public void onOpen(WebSocket source, Response response) {
            worker.execute(() -> {
                if (current(source)) refresh(null, false);
            });
        }

        @Override public void onMessage(WebSocket source, String text) {
            worker.execute(() -> {
                if (!current(source)) return;
                Event event;
                try {
                    event = JSON.fromJson(text, Event.class);
                } catch (JsonParseException invalid) {
                    return;
                }
                if (event == null || event.version != 1 || event.type == null) return;
                if ("profile.changed".equals(event.type)) {
                    if (!GroupSession.validId(event.userId) || event.updatedAt <= 0) return;
                    main.execute(() -> {
                        if (generation == ticket && profileObserver != null)
                            profileObserver.accept(event.userId, event.updatedAt);
                    });
                    return;
                }
                if ("feed.changed".equals(event.type)) {
                    if (!GroupSession.validId(event.postId)) return;
                    main.execute(() -> { if (generation == ticket && feedObserver != null) feedObserver.accept(event.postId); });
                    return;
                }
                if (!GroupSession.validId(event.conversationId)) return;
                if ("call.invite".equals(event.type)) {
                    if (!GroupSession.validId(event.callId)) return;
                    main.execute(() -> { if (generation == ticket && callObserver != null) callObserver.accept(event.conversationId, event.callId); });
                    return;
                }
                boolean removed = "group.invalidated".equals(event.type);
                if ("chat.read".equals(event.type)) {
                    main.execute(() -> {
                        if (generation == ticket && readObserver != null) readObserver.accept(event.conversationId);
                    });
                    return;
                }
                if (removed || "chat.message".equals(event.type)) {
                    main.execute(() -> {
                        if (generation == ticket && chatObserver != null) {
                            chatObserver.accept(event.conversationId, removed);
                        }
                    });
                    if (!removed) return;
                }
                switch (event.type) {
                    case "group.created":
                    case "group.renamed":
                    case "group.member_added":
                    case "group.member_removed":
                        refresh(event.conversationId, false);
                        break;
                    case "group.invalidated":
                        refresh(event.conversationId, true);
                        break;
                    default:
                        // Reserved for other features, including Chat.
                }
            });
        }

        @Override public void onClosing(WebSocket source, int code, String reason) {
            source.close(code, null);
            worker.execute(() -> {
                if (current(source)) lost(code == UNAUTHORIZED);
            });
        }

        @Override public void onFailure(WebSocket source, Throwable failure, Response response) {
            boolean rejected = response != null && response.code() == 401;
            worker.execute(() -> {
                if (current(source)) lost(rejected);
            });
        }
    }
}
