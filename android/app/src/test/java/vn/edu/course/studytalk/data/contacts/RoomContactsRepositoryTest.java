package vn.edu.course.studytalk.data.contacts;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import static org.junit.Assert.*;

public class RoomContactsRepositoryTest {
    private static final String OWNER = UUID.randomUUID().toString();
    private static final String PEER = UUID.randomUUID().toString();

    private static final class InMemoryContactsDao extends ContactsDao {
        final List<SavedContact> savedContacts = new ArrayList<>();
        final List<DirectConversation> savedDirects = new ArrayList<>();

        @Override public LiveData<List<SavedContact>> observeContacts(String owner) {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override public LiveData<List<DirectConversation>> observeDirectConversations(String owner) {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override public List<String> contactIds(String owner) {
            List<String> ids = new ArrayList<>();
            for (SavedContact c : savedContacts) if (owner.equals(c.accountId)) ids.add(c.userId);
            return ids;
        }

        @Override public List<String> directIds(String owner) {
            List<String> ids = new ArrayList<>();
            for (DirectConversation d : savedDirects) if (owner.equals(d.accountId)) ids.add(d.id);
            return ids;
        }

        @Override public void upsertContact(SavedContact contact) {
            deleteContact(contact.accountId, contact.userId);
            savedContacts.add(contact);
        }

        @Override public void deleteContact(String owner, String userId) {
            savedContacts.removeIf(c -> c.accountId.equals(owner) && c.userId.equals(userId));
        }

        @Override public void upsertDirect(DirectConversation conversation) {
            deleteDirect(conversation.accountId, conversation.id);
            savedDirects.add(conversation);
        }

        @Override public void deleteDirect(String owner, String id) {
            savedDirects.removeIf(d -> d.accountId.equals(owner) && d.id.equals(id));
        }
    }

    private static String session(String owner) {
        String data = "{\"sub\":\"" + owner + "\",\"exp\":" + (System.currentTimeMillis() / 1000 + 600) + "}";
        return "test." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                data.getBytes(StandardCharsets.UTF_8)) + "." + UUID.randomUUID();
    }

    private static ContactsApi api(OkHttpClient client) {
        return new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(ContactsApi.class);
    }

    @Test public void readsOnlyValidUnexpiredNamespaces() throws Exception {
        String payload = "{\"sub\":\"" + OWNER + "\",\"exp\":100}";
        String token = "header." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                payload.getBytes(StandardCharsets.UTF_8)) + ".signature";
        assertEquals(OWNER, ContactsSession.owner(token, 99));
        assertNull(ContactsSession.owner(null, 99));
        assertEquals(401, assertThrows(ContactsDataRepository.Failure.class,
                () -> ContactsSession.owner(token, 100)).status);
        assertThrows(ContactsDataRepository.Failure.class, () -> ContactsSession.owner("bad.token", 1));
        assertFalse(ContactsSession.validId("sample-1"));
    }

    @Test public void assemblesPagesAndRejectsMissingOrCircularCursors() throws IOException {
        List<Integer> pages = RoomContactsRepository.allPages(cursor -> {
            ContactsApi.Page<Integer> page = new ContactsApi.Page<>();
            if (cursor == null) {
                page.items = Arrays.asList(1, 2);
                page.nextCursor = OWNER;
            } else {
                page.items = Collections.singletonList(3);
                page.nextCursor = null;
            }
            return page;
        });
        assertEquals(Arrays.asList(1, 2, 3), pages);

        ContactsApi.Page<Integer> missingCursor = new ContactsApi.Page<>();
        missingCursor.items = Collections.emptyList();
        assertThrows(ContactsDataRepository.Failure.class,
                () -> RoomContactsRepository.allPages(c -> missingCursor));

        ContactsApi.Page<Integer> loop = new ContactsApi.Page<>();
        loop.items = Collections.singletonList(1);
        loop.nextCursor = OWNER;
        assertThrows(ContactsDataRepository.Failure.class, () -> RoomContactsRepository.allPages(c -> loop));
    }

    @Test public void lateResponseAfterSessionSwapCannotMutateCache() {
        for (int status : new int[]{200, 404, 0}) {
            AtomicReference<String> current = new AtomicReference<>(session(OWNER));
            OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
                current.set(session(status == 200 ? OWNER : UUID.randomUUID().toString()));
                if (status == 0) throw new IOException("offline");
                return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(status).message("test")
                        .body(ResponseBody.create(MediaType.get("application/json"), "{\"items\":[],\"nextCursor\":null}"))
                        .build();
            }).build();
            RoomContactsRepository repo = new RoomContactsRepository(current::get, api(client), null);
            ContactsDataRepository.Failure error = assertThrows(ContactsDataRepository.Failure.class,
                    () -> repo.refreshAll(OWNER));
            assertEquals(401, error.status);
        }
    }

    @Test public void refreshesLookupAddRemoveAndOpenDirectIntoScopedCache() throws IOException {
        String directId = UUID.randomUUID().toString();
        AtomicInteger step = new AtomicInteger();
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            String path = chain.request().url().encodedPath();
            String method = chain.request().method();
            String json;
            if (path.equals("/api/contacts/lookup")) {
                json = "{\"candidate\":{\"userId\":\"" + PEER + "\",\"displayName\":\"Binh\",\"phone\":\"0900000002\",\"isContact\":false}}";
            } else if (path.equals("/api/contacts") && method.equals("POST")) {
                json = "{\"contact\":{\"userId\":\"" + PEER + "\",\"displayName\":\"Binh\",\"phone\":\"0900000002\",\"createdAt\":100}}";
            } else if (path.equals("/api/contacts/" + PEER) && method.equals("DELETE")) {
                return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(204).message("No Content")
                        .body(ResponseBody.create(null, "")).build();
            } else if (path.equals("/api/conversations/direct") && method.equals("POST")) {
                json = "{\"conversation\":{\"id\":\"" + directId + "\",\"type\":\"DIRECT\",\"peerUserId\":\"" + PEER
                        + "\",\"peerDisplayName\":\"Binh\",\"peerPhone\":\"0900000002\",\"createdAt\":200}}";
            } else if (path.equals("/api/contacts") && method.equals("GET")) {
                json = step.get() == 0
                        ? "{\"items\":[{\"userId\":\"" + PEER + "\",\"displayName\":\"Binh\",\"phone\":\"0900000002\",\"createdAt\":100}],\"nextCursor\":null}"
                        : "{\"items\":[],\"nextCursor\":null}";
            } else {
                json = "{\"items\":[{\"id\":\"" + directId + "\",\"type\":\"DIRECT\",\"peerUserId\":\"" + PEER
                        + "\",\"peerDisplayName\":\"Binh\",\"peerPhone\":\"0900000002\",\"createdAt\":200}],\"nextCursor\":null}";
            }
            return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK")
                    .body(ResponseBody.create(MediaType.get("application/json"), json))
                    .build();
        }).build();

        InMemoryContactsDao dao = new InMemoryContactsDao();
        String token = session(OWNER);
        RoomContactsRepository repo = new RoomContactsRepository(() -> token, api(client), dao);

        ContactCandidate found = repo.lookup(OWNER, "0900000002");
        assertNotNull(found);
        assertEquals("Binh", found.displayName);
        assertFalse(found.isContact);

        repo.addContact(OWNER, PEER);
        assertEquals(1, dao.savedContacts.size());

        DirectConversation direct = repo.openDirect(OWNER, PEER);
        assertEquals(directId, direct.id);
        assertEquals(1, dao.savedDirects.size());

        repo.refreshAll(OWNER);
        assertEquals(1, dao.savedContacts.size());
        assertEquals(1, dao.savedDirects.size());

        repo.removeContact(OWNER, PEER);
        assertEquals(0, dao.savedContacts.size());
        assertEquals(1, dao.savedDirects.size());
    }
}
