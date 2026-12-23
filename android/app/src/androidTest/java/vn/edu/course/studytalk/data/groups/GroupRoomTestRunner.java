package vn.edu.course.studytalk.data.groups;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.database.Cursor;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.Log;

import androidx.room.Room;
import vn.edu.course.studytalk.ui.account.AccountRecheckTest;
import vn.edu.course.studytalk.data.chat.OutboxRoomCheck;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.Locale;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.edu.course.studytalk.R;

// Runs the generated DAO against Android SQLite without touching the app's file.
public final class GroupRoomTestRunner extends Instrumentation {
    private Bundle options;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        options = arguments;
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            GroupDatabase db = Room.inMemoryDatabaseBuilder(getTargetContext(), GroupDatabase.class).build();
            try {
                checkCache(db);
                checkReconnectPages(db.groups());
                checkLanguageResources(getTargetContext());
            } finally {
                db.close();
            }
            OutboxRoomCheck.run(getTargetContext());
            result.putString("stream", "PASS Room: group cache and outbox isolation and persistence");
            if (options != null && "contacts-direct".equals(options.getString("scenario"))) {
                new ContactsDeviceFlow(this).run(options);
                result.putString("stream", "PASS Room + UI contacts-direct");
            } else if (options != null && ("contacts-live-a".equals(options.getString("scenario"))
                    || "contacts-live-b".equals(options.getString("scenario")))) {
                new ContactsDeviceFlow(this).runLive(options);
                result.putString("stream", "PASS Room + UI " + options.getString("scenario"));
            } else if (options != null && ("call-smoke".equals(options.getString("scenario"))
                    || "call-live-a".equals(options.getString("scenario")) || "call-live-b".equals(options.getString("scenario"))
                    || options.getString("scenario", "").startsWith("call-permission-")
                    || options.getString("scenario", "").startsWith("call-invite-"))) {
                new CallDeviceFlow(this).run(options);
                result.putString("stream", "PASS Room + UI " + options.getString("scenario"));
            } else if (options != null && "profile-invalid".equals(options.getString("scenario"))) {
                if (!"true".equals(options.getString("temporaryProfileDatabase"))) {
                    throw new IllegalArgumentException("Use a disposable profile database");
                }
                vn.edu.course.studytalk.ui.profile.ProfileDeviceCheck.rejectInvalidPhoto(getTargetContext());
                result.putString("stream", "PASS invalid JPEG rejected (400), profile and avatar unchanged");
            } else if (options != null && "chat-layout".equals(options.getString("scenario"))) {
                vn.edu.course.studytalk.ui.chat.ChatLayoutCheck.run(this);
                result.putString("stream", "PASS Room + chat: 120 rows, dates, sender grouping, scrolling, long names");
            } else if (options != null && "account-recheck".equals(options.getString("scenario"))) {
                AccountRecheckTest.run(this);
                result.putString("stream", "PASS Account recheck: busy, coalescing, expiry and logout");
            } else if (options != null && options.containsKey("scenario")) {
                new GroupDeviceFlow(this).run(options);
                result.putString("stream", "PASS Room + UI " + options.getString("scenario"));
            }
        } catch (Throwable error) {
            result.putString("stream", Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED, result);
            return;
        }
        finish(Activity.RESULT_OK, result);
    }

    private static void checkCache(GroupDatabase db) {
        String a = UUID.randomUUID().toString();
        String b = UUID.randomUUID().toString();
        String id = UUID.randomUUID().toString();
        GroupDao dao = db.groups();
        GroupConversation group = new GroupConversation(a, id, "First", "ADMIN", 2);
        GroupConversation other = new GroupConversation(b, id, "First", "MEMBER", 2);
        GroupMembership admin = new GroupMembership(a, id, a, "A", "ADMIN");
        GroupMembership member = new GroupMembership(a, id, b, "B", "MEMBER");
        dao.replaceDetail(group, Arrays.asList(admin, member));
        dao.replaceDetail(other, Arrays.asList(new GroupMembership(b, id, a, "A", "ADMIN"),
                new GroupMembership(b, id, b, "B", "MEMBER")));
        dao.replaceGroups(a, Collections.singletonList(new GroupConversation(a, id, "New", "ADMIN", 2)));
        check(rows(db, a) == 2 && rows(db, b) == 2, "List upsert destroyed roster");
        try {
            dao.replaceGroups(a, Arrays.asList(group, other));
            throw new AssertionError("Accepted foreign account");
        } catch (IllegalArgumentException expected) {
            try (Cursor c = db.getOpenHelper().getReadableDatabase().query(
                    "SELECT name FROM group_conversations WHERE accountId = ?", new Object[]{a})) {
                check(c.moveToFirst() && "New".equals(c.getString(0)), "Partial update after rollback");
            }
        }
        dao.memberRemoved(a, id, b);
        check(rows(db, a) == 1 && rows(db, b) == 2, "Removal crossed account boundary");
        dao.replaceGroups(a, Collections.emptyList());
        check(dao.ids(a).isEmpty() && rows(db, a) == 0, "Did not cascade");
        check(dao.ids(b).equals(Collections.singletonList(id)) && rows(db, b) == 2, "Lost B's cache");
    }

    // Real Room with an intercepted Retrofit response. Fail page two before a complete retry.
    private static void checkReconnectPages(GroupDao dao) throws IOException {
        String owner = UUID.randomUUID().toString();
        String old = UUID.randomUUID().toString();
        String first = "00000000-0000-4000-8000-000000000001";
        String last = "00000000-0000-4000-8000-000000000002";
        dao.save(new GroupConversation(owner, old, "Old", "MEMBER", 2));
        String claims = "{\"sub\":\"" + owner + "\",\"exp\":4102444800}";
        String token = "test." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                claims.getBytes(StandardCharsets.UTF_8)) + ".test";
        AtomicBoolean interrupt = new AtomicBoolean(true);
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            String cursor = chain.request().url().queryParameter("cursor");
            if (cursor != null) {
                check(first.equals(cursor), "Wrong cursor");
                if (interrupt.get()) throw new IOException("Page two interrupted");
            }
            String json = "{\"items\":[{\"id\":\"" + (cursor == null ? first : last)
                    + "\",\"type\":\"GROUP\",\"myRole\":\"ADMIN\",\"name\":\"Study\",\"memberCount\":1}],"
                    + "\"nextCursor\":" + (cursor == null ? "\"" + first + "\"" : "null") + "}";
            return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("test").body(ResponseBody.create(MediaType.get("application/json"), json)).build();
        }).build();
        GroupApi api = new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(GroupApi.class);
        RoomGroupsRepository repository = new RoomGroupsRepository(() -> token, api, dao);
        try {
            repository.synchronize(token, null, false);
            throw new AssertionError("Missing page did not fail");
        } catch (IOException expected) {
            check(dao.ids(owner).equals(Collections.singletonList(old)), "Partial snapshot replaced cache");
        }
        interrupt.set(false);
        repository.synchronize(token, null, false);
        check(dao.ids(owner).size() == 2 && dao.ids(owner).containsAll(Arrays.asList(first, last)),
                "Full snapshot did not reconcile all pages");
    }

    private static int rows(GroupDatabase db, String owner) {
        try (Cursor cursor = db.getOpenHelper().getReadableDatabase().query(
                "SELECT userId FROM group_memberships WHERE accountId = ?", new Object[]{owner})) {
            return cursor.getCount();
        }
    }

    private static void checkLanguageResources(Context context) {
        Configuration englishConfig = new Configuration(context.getResources().getConfiguration());
        englishConfig.setLocale(Locale.forLanguageTag("en-US"));
        Context english = context.createConfigurationContext(englishConfig);
        checkString(english, R.string.nav_feed, "Home");
        checkString(english, R.string.chat_send, "Send message");
        checkString(english, R.string.call_title, "Call");

        Configuration vietnameseConfig = new Configuration(context.getResources().getConfiguration());
        vietnameseConfig.setLocale(Locale.forLanguageTag("vi-VN"));
        Context vietnamese = context.createConfigurationContext(vietnameseConfig);
        checkString(vietnamese, R.string.nav_feed, "Trang chủ");
        checkString(vietnamese, R.string.ac_login, "Đăng nhập");
        checkString(vietnamese, R.string.chat_send, "Gửi tin nhắn");
        checkString(vietnamese, R.string.groups_title, "Nhóm học tập");
        checkString(vietnamese, R.string.call_title, "Cuộc gọi");
    }

    private static void checkString(Context context, int id, String expected) {
        check(expected.equals(context.getString(id)), "Wrong localized resource " + context.getResources().getResourceEntryName(id));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
