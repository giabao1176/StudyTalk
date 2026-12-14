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
