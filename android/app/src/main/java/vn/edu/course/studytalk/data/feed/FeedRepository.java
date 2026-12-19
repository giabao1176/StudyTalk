package vn.edu.course.studytalk.data.feed;

import android.content.Context;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.DELETE;
import retrofit2.http.Path;
import retrofit2.http.Query;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

public final class FeedRepository {
    public static final class Post {
        public String id, authorId, authorName, kind, body, createdAt;
        public int replyCount;
        public boolean mine;
    }
    public static final class Reply {
        public String id, authorName, body;
    }
    public static final class Page { public List<Post> items; public String nextCursor; }
    public static final class Replies { public List<Reply> items; }
    public static final class Failure extends IOException {
        public final int status;
        Failure(int status) { this.status = status; }
    }
    interface Api {
        @GET("api/feed/posts") Call<Page> posts(@Header("Authorization") String token, @Query("before") String before);
        @POST("api/feed/posts") Call<Post> post(@Header("Authorization") String token, @Body Map<String, String> body);
        @GET("api/feed/posts/{id}/replies") Call<Replies> replies(@Header("Authorization") String token, @Path("id") String id);
        @POST("api/feed/posts/{id}/replies") Call<Map<String, String>> reply(@Header("Authorization") String token, @Path("id") String id, @Body Map<String, String> body);
        @DELETE("api/feed/posts/{id}") Call<Void> delete(@Header("Authorization") String token, @Path("id") String id);
    }
    private final SessionStore store;
    private final Api api;
    public FeedRepository(Context context) {
        Context app = context.getApplicationContext();
        store = new SessionStore(app);
        api = new Retrofit.Builder().baseUrl(app.getString(R.string.account_url))
                .client(new OkHttpClient.Builder().followRedirects(false).build())
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
    }
    private String token() throws IOException {
        try {
            String value = store.read();
            if (value == null || value.isEmpty()) throw new Failure(401);
            return value;
        } catch (Failure failure) { throw failure; }
        catch (Exception error) { throw new Failure(401); }
    }
    private <T> T execute(Call<T> call, String token) throws IOException {
        Response<T> response;
        try { response = call.execute(); }
        finally { if (!token.equals(token())) throw new Failure(401); }
        if (response.errorBody() != null) response.errorBody().close();
        if (!response.isSuccessful()) throw new Failure(response.code());
        if (response.body() == null) throw new Failure(502);
        return response.body();
    }
    public Page posts(String before) throws IOException { String t = token(); return execute(api.posts("Bearer " + t, before), t); }
    public Post post(Map<String, String> data) throws IOException { String t = token(); return execute(api.post("Bearer " + t, data), t); }
    public Replies replies(String id) throws IOException { String t = token(); return execute(api.replies("Bearer " + t, id), t); }
    public void reply(String id, Map<String, String> data) throws IOException { String t = token(); execute(api.reply("Bearer " + t, id, data), t); }
    public void delete(String id) throws IOException {
        String t = token(); Response<Void> response;
        try { response = api.delete("Bearer " + t, id).execute(); }
        finally { if (!t.equals(token())) throw new Failure(401); }
        if (response.errorBody() != null) response.errorBody().close();
        if (!response.isSuccessful()) throw new Failure(response.code());
    }
}
