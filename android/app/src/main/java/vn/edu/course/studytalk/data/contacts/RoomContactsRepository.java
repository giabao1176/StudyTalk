package vn.edu.course.studytalk.data.contacts;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

public final class RoomContactsRepository implements ContactsDataRepository {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder().followRedirects(false).build();

    public static Executor worker() { return WORKER; }

    interface TokenReader {
        String read() throws Exception;
    }

    interface FetchPage<T> {
        ContactsApi.Page<T> load(String cursor) throws IOException;
    }

    private final TokenReader session;
    private final ContactsApi api;
    private final ContactsDao cache;

    public static RoomContactsRepository create(Context context) {
        Context app = context.getApplicationContext();
        ContactsApi api = new Retrofit.Builder().baseUrl(app.getString(R.string.account_url))
                .client(CLIENT)
                .addConverterFactory(GsonConverterFactory.create()).build().create(ContactsApi.class);
        return new RoomContactsRepository(new SessionStore(app)::read, api, ContactsDatabase.get(app).contacts());
    }

    RoomContactsRepository(TokenReader session, ContactsApi api, ContactsDao cache) {
        this.session = session;
        this.api = api;
        this.cache = cache;
    }

    @Override public LiveData<List<SavedContact>> contacts(String owner) {
        return cache.observeContacts(owner);
    }

    @Override public LiveData<List<DirectConversation>> directConversations(String owner) {
        return cache.observeDirectConversations(owner);
    }

    private String readToken() throws Failure {
        try {
            return session.read();
        } catch (Exception unavailable) {
            throw new Failure(401);
        }
    }

    private String ownerOf(String token) throws Failure {
        return ContactsSession.owner(token, System.currentTimeMillis() / 1000L);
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
        if (!authorization(owner).equals(sent)) throw new Failure(401);
    }

    private <T> T execute(Call<T> call, String owner) throws IOException {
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
        if (!response.isSuccessful()) throw new Failure(response.code());
        if (response.body() == null && response.code() != 204) throw new Failure(502);
        return response.body();
    }

    static <T> List<T> allPages(FetchPage<T> fetch) throws IOException {
        String cursor = null;
        List<T> items = new ArrayList<>();
        do {
            ContactsApi.Page<T> page = fetch.load(cursor);
            if (page == null || page.items == null || (page.nextCursor != null &&
                    (!ContactsSession.validId(page.nextCursor) || page.items.isEmpty()
                            || (cursor != null && cursor.compareTo(page.nextCursor) >= 0)))) {
                throw new Failure(502);
            }
            items.addAll(page.items);
            cursor = page.nextCursor;
        } while (cursor != null);
        return items;
    }

    private static SavedContact mapContact(String owner, ContactsApi.ContactDto dto) throws Failure {
        if (dto == null || !ContactsSession.validId(dto.userId) || owner.equals(dto.userId)
                || dto.displayName == null || dto.displayName.trim().isEmpty()
                || dto.phone == null || !dto.phone.matches("0[0-9]{9}")) {
            throw new Failure(502);
        }
        return new SavedContact(owner, dto.userId, dto.displayName.trim(), dto.phone, dto.createdAt);
    }

    private static DirectConversation mapDirect(String owner, ContactsApi.DirectDto dto) throws Failure {
        if (dto == null || !"DIRECT".equals(dto.type)
                || !ContactsSession.validId(dto.id)
                || !ContactsSession.validId(dto.peerUserId)
                || owner.equals(dto.peerUserId)
                || dto.peerDisplayName == null || dto.peerDisplayName.trim().isEmpty()
                || dto.peerPhone == null || !dto.peerPhone.matches("0[0-9]{9}")) {
            throw new Failure(502);
        }
        return new DirectConversation(owner, dto.id, dto.peerUserId,
                dto.peerDisplayName.trim(), dto.peerPhone, dto.createdAt);
    }

    @Override public void refreshAll(String owner) throws IOException {
        String auth = authorization(owner);
        List<ContactsApi.ContactDto> contactDtos = allPages(cursor -> execute(api.listContacts(auth, cursor), owner));
        List<ContactsApi.DirectDto> directDtos = allPages(cursor -> execute(api.listDirect(auth, cursor), owner));

        List<SavedContact> contacts = new ArrayList<>(contactDtos.size());
        Set<String> contactIds = new HashSet<>();
        for (ContactsApi.ContactDto dto : contactDtos) {
            SavedContact mapped = mapContact(owner, dto);
            if (!contactIds.add(mapped.userId)) throw new Failure(502);
            contacts.add(mapped);
        }

        List<DirectConversation> directs = new ArrayList<>(directDtos.size());
        Set<String> directIds = new HashSet<>();
        for (ContactsApi.DirectDto dto : directDtos) {
            DirectConversation mapped = mapDirect(owner, dto);
            if (!directIds.add(mapped.id)) throw new Failure(502);
            directs.add(mapped);
        }

        requireCurrent(owner, auth);
        cache.replaceAll(owner, contacts, directs);
    }

    @Override public ContactCandidate lookup(String owner, String phone) throws IOException {
        ContactsApi.LookupResponse result = execute(
                api.lookup(authorization(owner), Collections.singletonMap("phone", phone)), owner);
        if (result.candidate == null) return null;
        ContactsApi.LookupDto dto = result.candidate;
        if (!ContactsSession.validId(dto.userId) || owner.equals(dto.userId)
                || dto.displayName == null || dto.displayName.trim().isEmpty()
                || dto.phone == null || !dto.phone.matches("0[0-9]{9}")) {
            throw new Failure(502);
        }
        return new ContactCandidate(dto.userId, dto.displayName.trim(), dto.phone, dto.isContact);
    }

    @Override public void addContact(String owner, String userId) throws IOException {
        if (!ContactsSession.validId(userId) || owner.equals(userId)) throw new Failure(400);
        String auth = authorization(owner);
        ContactsApi.ContactResponse response = execute(
                api.addContact(auth, Collections.singletonMap("userId", userId)), owner);
        SavedContact saved = mapContact(owner, response.contact);
        requireCurrent(owner, auth);
        cache.upsertContact(saved);
    }

    @Override public void removeContact(String owner, String userId) throws IOException {
        if (!ContactsSession.validId(userId) || owner.equals(userId)) throw new Failure(400);
        String auth = authorization(owner);
        execute(api.removeContact(auth, userId), owner);
        requireCurrent(owner, auth);
        cache.deleteContact(owner, userId);
    }

    @Override public DirectConversation openDirect(String owner, String peerUserId) throws IOException {
        if (!ContactsSession.validId(peerUserId) || owner.equals(peerUserId)) throw new Failure(400);
        String auth = authorization(owner);
        ContactsApi.DirectResponse response = execute(
                api.openDirect(auth, Collections.singletonMap("peerUserId", peerUserId)), owner);
        DirectConversation conversation = mapDirect(owner, response.conversation);
        requireCurrent(owner, auth);
        cache.upsertDirect(conversation);
        return conversation;
    }
}
