package vn.edu.course.studytalk.data.assistant;

import org.junit.Test;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import static org.junit.Assert.*;

public class RestAssistantRepositoryTest {
    @Test public void changedOrDisabledSourceRequiresFreshHistoryBeforeAnotherPost() throws Exception {
        for (String error : new String[]{"AI_SOURCE_CHANGED", "AI_DISABLED"}) {
            int status = error.equals("AI_DISABLED") ? 503 : 409;
            java.util.concurrent.atomic.AtomicInteger posts = new java.util.concurrent.atomic.AtomicInteger();
            OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
                boolean get = chain.request().method().equals("GET");
                if (!get) posts.incrementAndGet();
                String json = get ? "{\"source\":\"mock\",\"items\":[]}"
                        : "{\"error\":{\"code\":\"" + error + "\"}}";
                return new Response.Builder().protocol(Protocol.HTTP_1_1).request(chain.request()).message("fixture")
                        .code(get ? 200 : status).body(ResponseBody.create(MediaType.get("application/json"), json)).build();
            }).build();
            RestAssistantRepository.Api api = new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                    .addConverterFactory(GsonConverterFactory.create()).build().create(RestAssistantRepository.Api.class);
            String token = UUID.randomUUID().toString();
            RestAssistantRepository repo = new RestAssistantRepository(() -> token, api);
            AssistantRepository.Question q = new AssistantRepository.Question("quiz", "Java", UUID.randomUUID().toString());
            repo.history(null);
            assertEquals(status, assertThrows(AssistantRepository.Failure.class, () -> repo.ask(q)).code);
            assertThrows(AssistantRepository.Failure.class, () -> repo.ask(q));
            assertEquals(1, posts.get());
        }
    }

    @Test public void paidSourceMustComeFromHistoryAndBeSentExplicitly() throws Exception {
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            boolean history = chain.request().method().equals("GET");
            if (!history) assertEquals("openai", chain.request().header("X-AI-Source"));
            String body = history ? "{\"source\":\"openai\",\"items\":[]}"
                    : "{\"id\":1,\"source\":\"openai\",\"mode\":\"quiz\",\"question\":\"q\",\"answer\":\"fixture\"}";
            return new Response.Builder().protocol(Protocol.HTTP_1_1).request(chain.request()).message("fixture")
                    .code(history ? 200 : 201).body(ResponseBody.create(MediaType.get("application/json"), body)).build();
        }).build();
        RestAssistantRepository.Api api = new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(RestAssistantRepository.Api.class);
        String token = UUID.randomUUID().toString();
        RestAssistantRepository repo = new RestAssistantRepository(() -> token, api);
        AssistantRepository.Question question = new AssistantRepository.Question("quiz", "q", UUID.randomUUID().toString());
        assertEquals(503, assertThrows(AssistantRepository.Failure.class, () -> repo.ask(question)).code);
        assertEquals("openai", repo.history(null).source);
        assertEquals("fixture", repo.ask(question).answer);
    }

    @Test public void tokenReplacementDuringHttpDiscardsTheAnswer() throws Exception {
        AtomicReference<String> session = new AtomicReference<>(UUID.randomUUID().toString());
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            assertEquals("Bearer " + session.get(), chain.request().header("Authorization"));
            if (chain.request().method().equals("GET")) {
                return new Response.Builder().protocol(Protocol.HTTP_1_1).request(chain.request()).message("fixture")
                        .code(200).body(ResponseBody.create(MediaType.get("application/json"),
                                "{\"source\":\"mock\",\"items\":[]}")).build();
            }
            assertEquals("mock", chain.request().header("X-AI-Source"));
            session.set(UUID.randomUUID().toString());
            return new Response.Builder().protocol(Protocol.HTTP_1_1).request(chain.request()).message("fixture")
                    .code(201).body(ResponseBody.create(MediaType.get("application/json"), "{}")).build();
        }).build();
        RestAssistantRepository.Api api = new Retrofit.Builder().baseUrl("https://localhost/").client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(RestAssistantRepository.Api.class);
        RestAssistantRepository repo = new RestAssistantRepository(session::get, api);
        repo.history(null);
        AssistantRepository.Question body = new AssistantRepository.Question("quiz", "Room", UUID.randomUUID().toString());
        assertEquals(401, assertThrows(AssistantRepository.Failure.class, () -> repo.ask(body)).code);
        assertEquals(401, assertThrows(AssistantRepository.Failure.class, () -> repo.history(null)).code);
    }
}
