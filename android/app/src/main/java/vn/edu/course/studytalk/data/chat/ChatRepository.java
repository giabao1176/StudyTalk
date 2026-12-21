package vn.edu.course.studytalk.data.chat;

import android.content.Context;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

/** One login per instance. Calls run on the chat worker. */
public final class ChatRepository {
    public static final class Room {
        public String id, name, type, lastMessage, lastMessageAt;
    }

    public static final class Message {
        public String id, senderId, senderName, clientMessageId, body, createdAt, type;
    }

    public static final class Draft {
        public final String clientMessageId = UUID.randomUUID().toString();
        public final String type = "TEXT";
        public final String body;

        public Draft(String body) { this.body = body; }
    }

    static final class Rooms {
        List<Room> items;
        String nextCursor;
    }

    public static final class Page {
        public Room conversation;
        public String userId, nextCursor;
        public List<Message> items;
    }

    public static final class Failure extends IOException {
        public final int status;
        Failure(int status) { this.status = status; }
    }

    interface Api {
        @GET("api/chat")
        Call<Rooms> rooms(@Header("Authorization") String auth, @Query("after") String after);

        @GET("api/conversations/{id}/messages")
        Call<Page> history(@Header("Authorization") String auth, @Path("id") String id,
                           @Query("before") String before);

        @POST("api/conversations/{id}/messages")
        Call<Message> send(@Header("Authorization") String auth, @Path("id") String id, @Body Draft draft);
    }

    static final OkHttpClient CLIENT = new OkHttpClient.Builder().followRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(chain -> {
                Request request = chain.request();
                try {
                    return chain.proceed(request);
                } catch (IOException first) {
                    // A dropped pooled connection must not consume the only refresh after a realtime event.
                    if (!"GET".equals(request.method()) || chain.call().isCanceled()) throw first;
                    return chain.proceed(request.newBuilder().header("Connection", "close").build());
                }
            }).build();
    private final SessionStore store;
    private final Api api;
    private String token;
    private Call<?> pending;
    private boolean closed;

    public ChatRepository(Context context) {
        store = new SessionStore(context.getApplicationContext());
        api = new Retrofit.Builder().baseUrl(context.getString(R.string.account_url))
                .client(CLIENT).addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
    }

    private String authorization() throws Failure {
        String value;
        try {
            value = store.read();
        } catch (Exception unavailable) {
            throw new Failure(401);
        }
        synchronized (this) {
            if (token == null) token = value;
            if (closed || value == null || !value.equals(token)) throw new Failure(401);
            return "Bearer " + value;
        }
    }

    private <T> T execute(Call<T> request) throws IOException {
        synchronized (this) {
            if (closed) throw new Failure(401);
            pending = request;
        }
        try {
            Response<T> response = request.execute();
            if (response.errorBody() != null) response.errorBody().close();
            if (!response.isSuccessful()) throw new Failure(response.code());
            if (response.body() == null) throw new Failure(502);
            return response.body();
        } finally {
            synchronized (this) { pending = null; }
            authorization();
        }
    }

    public synchronized void close() {
        closed = true;
        token = null;
        if (pending != null) pending.cancel();
    }

    private static boolean uuid(String value) {
        try {
            return value != null && UUID.fromString(value).toString().equals(value);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private static void validate(Room room) throws Failure {
        if (room == null || !uuid(room.id) || room.name == null ||
                !("GROUP".equals(room.type) || "DIRECT".equals(room.type))) throw new Failure(502);
        if ((room.lastMessage == null) != (room.lastMessageAt == null)) throw new Failure(502);
        if (room.lastMessageAt != null) {
            try { Instant.parse(room.lastMessageAt); } catch (RuntimeException invalid) { throw new Failure(502); }
        }
    }

    private static void validate(Message message) throws Failure {
        if (message == null || !uuid(message.id) || !uuid(message.senderId) ||
                !uuid(message.clientMessageId) || message.senderName == null || message.body == null ||
                !"TEXT".equals(message.type) || message.createdAt == null) throw new Failure(502);
        Instant.parse(message.createdAt);
    }

    public List<Room> rooms() throws IOException {
        List<Room> result = new ArrayList<>();
        String after = null;
        do {
            Rooms page = execute(api.rooms(authorization(), after));
            if (page.items == null || page.items.size() > 30) throw new Failure(502);
            for (Room room : page.items) {
                validate(room);
                result.add(room);
            }
            if (page.nextCursor != null && (!uuid(page.nextCursor) || page.items.isEmpty() ||
                    (after != null && page.nextCursor.compareTo(after) <= 0))) throw new Failure(502);
            after = page.nextCursor;
        } while (after != null);
        return result;
    }

    public Page history(String id, String before) throws IOException {
        Page page = execute(api.history(authorization(), id, before));
        validate(page.conversation);
        if (!id.equals(page.conversation.id) || !uuid(page.userId) || page.items == null ||
                page.items.size() > 30) throw new Failure(502);
        for (Message message : page.items) validate(message);
        if (page.nextCursor != null && (page.items.isEmpty() || page.nextCursor.equals(before) ||
                !page.nextCursor.equals(page.items.get(page.items.size() - 1).id))) throw new Failure(502);
        return page;
    }

    public Message send(String id, String userId, Draft draft) throws IOException {
        Message result = execute(api.send(authorization(), id, draft));
        validate(result);
        if (!userId.equals(result.senderId) || !draft.clientMessageId.equals(result.clientMessageId)
                || !draft.body.equals(result.body)) throw new Failure(502);
        return result;
    }
}
