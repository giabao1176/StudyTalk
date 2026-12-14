package vn.edu.course.studytalk.data.groups;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

public class RoomGroupsRepositoryTest {
    private static final String OWNER = UUID.randomUUID().toString();

    @Test public void readsOnlyValidUnexpiredCacheNamespaces() throws Exception {
        String payload = "{\"sub\":\"" + OWNER + "\",\"exp\":100}";
        String token = "header." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                payload.getBytes(StandardCharsets.UTF_8)) + ".signature";
        assertEquals(OWNER, GroupSession.owner(token, 99));
        assertNull(GroupSession.owner(null, 99));
        assertEquals(401, assertThrows(GroupsRepository.Failure.class, () -> GroupSession.owner(token, 100)).status);
        assertThrows(GroupsRepository.Failure.class, () -> GroupSession.owner("bad.token", 1));
        assertFalse(GroupSession.validId("sample-1"));
        assertFalse(GroupSession.validId("1-2-3-4-5"));
    }

    @Test public void assemblesAllPagesBeforeReturningASnapshot() throws IOException {
        List<Integer> result = RoomGroupsRepository.allPages(cursor -> {
            GroupApi.Page<Integer> page = new GroupApi.Page<>();
            if (cursor == null) {
                page.items = Arrays.asList(1, 2);
                page.nextCursor = OWNER;
            } else {
                assertEquals(OWNER, cursor);
                page.items = Collections.singletonList(3);
                page.nextCursor = null;
            }
            return page;
        });
        assertEquals(Arrays.asList(1, 2, 3), result);
    }

    @Test public void missingCursorIsNotAnAuthoritativeFinalPage() {
        GroupApi.Page<Integer> page = new GroupApi.Page<>();
        page.items = Collections.emptyList();
        assertThrows(GroupsRepository.Failure.class, () -> RoomGroupsRepository.allPages(cursor -> page));
    }

    @Test public void refusesCircularCursorAndInterruptedPage() {
        GroupApi.Page<Integer> page = new GroupApi.Page<>();
        page.nextCursor = OWNER;
        page.items = Collections.singletonList(1);
        assertThrows(GroupsRepository.Failure.class, () -> RoomGroupsRepository.allPages(cursor -> page));
        AtomicInteger calls = new AtomicInteger();
        assertThrows(IOException.class, () -> RoomGroupsRepository.allPages(cursor -> {
            if (calls.incrementAndGet() > 1) throw new IOException("offline");
            return page;
        }));
        assertEquals(2, calls.get());
    }

    private static String session(String owner) {
        String data = "{\"sub\":\"" + owner + "\",\"exp\":" + (System.currentTimeMillis() / 1000 + 600) + "}";
        return "test." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                data.getBytes(StandardCharsets.UTF_8)) + "." + UUID.randomUUID();
    }

    @Test public void lateResponsesCannotWriteOrEvictAfterSessionReplacement() {
        for (int status : new int[]{200, 404, 0}) {
            AtomicReference<String> current = new AtomicReference<>(session(OWNER));
            OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
                current.set(session(status == 200 ? OWNER : UUID.randomUUID().toString()));
                if (status == 0) throw new IOException("offline");
                return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(status).message("test").body(ResponseBody.create(
                                MediaType.get("application/json"), "{\"items\":[]}")).build();
            }).build();
            GroupApi api = new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                    .addConverterFactory(GsonConverterFactory.create()).build().create(GroupApi.class);
            // No DAO: reaching any cache operation here fails the test.
            RoomGroupsRepository repo = new RoomGroupsRepository(current::get, api, null);
            GroupsRepository.Failure error = assertThrows(GroupsRepository.Failure.class,
                    () -> repo.refresh(OWNER, status == 404 ? UUID.randomUUID().toString() : null));
            assertEquals(401, error.status);
        }
    }

    @Test public void accountChangePreventsIssuingMutationForOldScreen() {
        RoomGroupsRepository repository = new RoomGroupsRepository(() -> null, null, null);
        assertThrows(GroupsRepository.Failure.class, () -> repository.remove(OWNER, "group", "member"));
        assertThrows(GroupsRepository.Failure.class, () -> repository.create(OWNER, "Java", "request"));
    }
}
