package vn.edu.course.studytalk.data.groups;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

public final class RoomGroupsRepository implements GroupsRepository {
    // Serialize automatic refreshes with UI writes so an older GET cannot undo a newer mutation.
    static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor();
    static final OkHttpClient CLIENT = new OkHttpClient.Builder().followRedirects(false).build();

    public static java.util.concurrent.Executor worker() { return WORKER; }

    interface TokenReader {
        String read() throws Exception;
    }

    private final TokenReader session;
    private final GroupApi api;
    private final GroupDao cache;

    public static RoomGroupsRepository create(Context context) {
        Context app = context.getApplicationContext();
        GroupApi api = new Retrofit.Builder().baseUrl(app.getString(R.string.account_url))
                .client(CLIENT)
                .addConverterFactory(GsonConverterFactory.create()).build().create(GroupApi.class);
        return new RoomGroupsRepository(new SessionStore(app)::read, api, GroupDatabase.get(app).groups());
    }

    RoomGroupsRepository(TokenReader session, GroupApi api, GroupDao cache) {
        this.session = session;
        this.api = api;
        this.cache = cache;
    }

    @Override public LiveData<List<GroupConversation>> groups(String owner) {
        return cache.observeGroups(owner);
    }

    @Override public LiveData<List<GroupMembership>> members(String owner, String id) {
        return cache.observeMembers(owner, id);
    }

    String readToken() throws Failure {
        try {
            return session.read();
        } catch (Exception unavailable) {
            throw new Failure(401);
        }
    }

    private String ownerOf(String token) throws Failure {
        return GroupSession.owner(token, System.currentTimeMillis() / 1000L);
    }

    @Override public String currentAccount() throws Failure {
        return ownerOf(readToken());
    }

    private String authorization(String owner) throws Failure {
        String token = readToken();
        if (!owner.equals(ownerOf(token))) throw new Failure(401);
        return "Bearer " + token;
    }

    private void requireCurrent(String owner, String sent) throws Failure {
        // A new login can have the same UUID but a different session.
        if (!authorization(owner).equals(sent)) throw new Failure(401);
    }

    private <T> T execute(Call<T> call, String owner, String id) throws IOException {
        String sent = call.request().header("Authorization");
        requireCurrent(owner, sent);
        Response<T> response;
        try {
            response = call.execute();
        } catch (JsonParseException invalid) {
            requireCurrent(owner, sent);
            throw new Failure(502);
        } catch (IOException offline) {
            requireCurrent(owner, sent);
            throw offline;
        }
        if (response.errorBody() != null) response.errorBody().close();
        requireCurrent(owner, sent);
        if (!response.isSuccessful()) {
            if (response.code() == 404 && id != null) cache.forget(owner, id);
            throw new Failure(response.code());
        }
        if (response.body() == null && response.code() != 204) throw new Failure(502);
        return response.body();
    }

    private static boolean validRole(String role) {
        return "ADMIN".equals(role) || "MEMBER".equals(role);
    }

    private static GroupConversation summary(String owner, String expected, GroupApi.Summary dto) throws Failure {
        if (dto == null || !"GROUP".equals(dto.type) || !GroupSession.validId(dto.id)
                || (expected != null && !expected.equals(dto.id)) || !validRole(dto.myRole)
                || dto.name == null || dto.name.trim().isEmpty() || dto.memberCount < 1) {
            throw new Failure(502);
        }
        return new GroupConversation(owner, dto.id, dto.name, dto.myRole, dto.memberCount);
    }

    interface FetchPage<T> {
        GroupApi.Page<T> load(String cursor) throws IOException;
    }

    // An error on page N must never turn the previous pages into a partial cache replacement.
    static <T> List<T> allPages(FetchPage<T> fetch) throws IOException {
        String cursor = null;
        List<T> items = new ArrayList<>();
        do {
            GroupApi.Page<T> page = fetch.load(cursor);
            if (page == null || page.items == null || (page.nextCursor != null &&
                    (!GroupSession.validId(page.nextCursor) || page.items.isEmpty()
                    || (cursor != null && cursor.compareTo(page.nextCursor) >= 0)))) throw new Failure(502);
            items.addAll(page.items);
            cursor = page.nextCursor;
        } while (cursor != null);
        return items;
    }

    @Override public void refresh(String owner, String id) throws IOException {
        refresh(owner, id, authorization(owner));
    }

    // Pin all pages and detail reads to the socket's exact login, even on a same-account relogin.
    void synchronize(String token, String id, boolean invalidate) throws IOException {
        String owner = ownerOf(token);
        String auth = "Bearer " + token;
        requireCurrent(owner, auth);
        if (invalidate) cache.forget(owner, id);
        if (id == null || invalidate) {
            refresh(owner, null, auth);
            if (invalidate) return;
            // The list reconciles additions and removals. Equal counts can hide a swapped member.
            for (String cached : cache.cachedRosters(owner)) refreshIfMember(owner, cached, auth);
        } else {
            refreshIfMember(owner, id, auth);
        }
    }

    private void refreshIfMember(String owner, String id, String auth) throws IOException {
        try {
            refresh(owner, id, auth);
        } catch (Failure failure) {
            if (failure.status != 404) throw failure; // execute already evicted the inaccessible row.
        }
    }

    private void refresh(String owner, String id, String auth) throws IOException {
        if (id == null) {
            List<GroupApi.Summary> rows = allPages(cursor -> execute(api.list(auth, cursor), owner, null));
            List<GroupConversation> groups = new ArrayList<>();
            Set<String> distinct = new HashSet<>();
            for (GroupApi.Summary row : rows) {
                GroupConversation group = summary(owner, null, row);
                if (!distinct.add(group.id)) throw new Failure(502);
                groups.add(group);
            }
            requireCurrent(owner, auth);
            cache.replaceGroups(owner, groups);
            return;
        }

        GroupConversation group = summary(owner, id, execute(api.detail(auth, id), owner, id));
        List<GroupApi.Member> rows = allPages(cursor -> execute(api.members(auth, id, cursor), owner, id));
        List<GroupMembership> roster = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (GroupApi.Member member : rows) {
            if (member == null || !GroupSession.validId(member.userId) || !ids.add(member.userId)
                    || member.displayName == null || !validRole(member.role)) throw new Failure(502);
            roster.add(new GroupMembership(owner, id, member.userId, member.displayName, member.role));
        }
        if (!ids.contains(owner) || roster.size() != group.memberCount) throw new Failure(502);
        requireCurrent(owner, auth);
        cache.replaceDetail(group, roster);
    }

    @Override public void create(String owner, String name, String key) throws IOException {
        Map<String, String> body = new HashMap<>();
        body.put("type", "GROUP");
        body.put("name", name);
        GroupApi.Summary created = execute(api.create(authorization(owner), key, body), owner, null);
        cache.save(summary(owner, null, created));
    }

    @Override public void rename(String owner, String id, String name) throws IOException {
        GroupApi.Summary result = execute(api.rename(authorization(owner), id,
                Collections.singletonMap("name", name)), owner, id);
        cache.save(summary(owner, id, result));
    }

    @Override public GroupCandidate lookup(String owner, String id, String phone) throws IOException {
        GroupApi.Lookup result = execute(api.lookup(authorization(owner), id,
                Collections.singletonMap("phone", phone)), owner, id);
        GroupCandidate candidate = result.candidate;
        if (candidate != null && (!GroupSession.validId(candidate.userId)
                || owner.equals(candidate.userId) || candidate.displayName == null
                || candidate.displayName.trim().isEmpty())) throw new Failure(502);
        return candidate;
    }

    @Override public void add(String owner, String id, String userId) throws IOException {
        if (!GroupSession.validId(userId) || owner.equals(userId)) throw new Failure(400);
        execute(api.add(authorization(owner), id, userId), owner, id);
        // The idempotent PUT returns 204. Only the server roster supplies names and roles.
        refresh(owner, id);
    }

    @Override public void remove(String owner, String id, String userId) throws IOException {
        execute(api.remove(authorization(owner), id, userId), owner, id);
        cache.memberRemoved(owner, id, userId);
        refresh(owner, id);
    }
}
