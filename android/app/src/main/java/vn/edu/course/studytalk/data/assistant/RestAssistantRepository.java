package vn.edu.course.studytalk.data.assistant;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Query;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

public final class RestAssistantRepository implements AssistantRepository {
    interface Api {
        @GET("api/ai/history")
        Call<Page> history(@Header("Authorization") String auth, @Query("before") Long cursor);

        @POST("api/ai/questions")
        Call<Entry> ask(@Header("Authorization") String auth, @Header("X-AI-Source") String source,
                        @Body Question request);

        @DELETE("api/ai/history")
        Call<Void> clear(@Header("Authorization") String auth);
    }

    interface TokenReader { String read() throws Exception; }

    private final TokenReader store;
    private final Api api;
    private String session;
    private String source;
    private Call<?> pending;
    private boolean closed;

    public static RestAssistantRepository create(Context context) {
        Context app = context.getApplicationContext();
        OkHttpClient client = new OkHttpClient.Builder()
                .followRedirects(false).retryOnConnectionFailure(false)
                .readTimeout(26, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS).build();
        Api api = new Retrofit.Builder().baseUrl(app.getString(R.string.account_url))
                .client(client).addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
        return new RestAssistantRepository(new SessionStore(app)::read, api);
    }

    RestAssistantRepository(TokenReader store, Api api) {
        this.store = store;
        this.api = api;
    }

    private String authorization() throws Failure {
        String token;
        try {
            token = store.read();
        } catch (Exception unavailable) {
            throw new Failure(401);
        }
        synchronized (this) {
            if (closed || token == null || token.isEmpty()) throw new Failure(401);
            if (session == null) session = token;
            if (!Objects.equals(token, session)) throw new Failure(401);
            return "Bearer " + token;
        }
    }

    private static final class ErrorEnvelope {
        ErrorDetail error;
    }

    private static final class ErrorDetail {
        String code;
    }

    private Failure failure(Response<?> response) {
        int status = response.code();
        try (ResponseBody body = response.errorBody()) {
            if (body != null && (status == 409 || status == 503)) {
                ErrorEnvelope data = new Gson().fromJson(body.charStream(), ErrorEnvelope.class);
                if (data != null && data.error != null && ("AI_SOURCE_CHANGED".equals(data.error.code)
                        || "AI_DISABLED".equals(data.error.code))) {
                    source = null;
                    return new SourceChanged(status);
                }
            }
        } catch (JsonParseException malformed) {
            // A proxy may return non-JSON. Use only the status, never display the raw body.
            return new Failure(status);
        }
        return new Failure(status);
    }

    private <T> T execute(Call<T> call, int expected) throws IOException {
        synchronized (this) {
            if (closed) throw new Failure(401);
            pending = call;
        }
        try {
            Response<T> response = call.execute();
            if (!response.isSuccessful()) throw failure(response);
            if (expected == 204 ? response.code() != 204 : response.body() == null) throw new Failure(502);
            return response.body();
        } finally {
            synchronized (this) { pending = null; }
            // Re-read Keystore even on an error. A new login must not inherit this response or draft.
            authorization();
        }
    }

    private static boolean valid(Entry entry) {
        return entry != null && entry.id > 0 && entry.question != null && entry.answer != null
                && ("mock".equals(entry.source) || "openai".equals(entry.source))
                && ("explain".equals(entry.mode) || "summarize".equals(entry.mode) || "quiz".equals(entry.mode));
    }

    @Override public Page history(Long before) throws IOException {
        Page page = execute(api.history(authorization(), before), 200);
        if (page.items == null || page.items.size() > 20 || !("openai".equals(page.source)
                || "mock".equals(page.source) || "disabled".equals(page.source))) throw new Failure(502);
        for (Entry item : page.items) if (!valid(item)) throw new Failure(502);
        source = page.source;
        return page;
    }

    @Override public Entry ask(Question question) throws IOException {
        if (!"mock".equals(source) && !"openai".equals(source)) throw new Failure(503);
        Entry entry = execute(api.ask(authorization(), source, question), 201);
        if (!valid(entry)) throw new Failure(502);
        return entry;
    }

    @Override public void clear() throws IOException {
        execute(api.clear(authorization()), 204);
    }

    @Override public synchronized void close() {
        closed = true;
        session = null;
        if (pending != null) pending.cancel();
    }
}
