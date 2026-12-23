package vn.edu.course.studytalk.data.feed;

import android.content.Context;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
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
import retrofit2.http.Streaming;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

public final class FeedRepository {
    public static final class Post {
        public String id, authorId, authorName, kind, body, createdAt;
        public int replyCount;
        public boolean mine;
        public AttachmentInfo attachment;
    }
    public static final class AttachmentInfo { public String filename, mime; public long size; }
    public static final class AttachmentPayload {
        public final String filename, mime, data;
        public AttachmentPayload(String filename, String mime, String data) {
            this.filename = filename; this.mime = mime; this.data = data;
        }
    }
    public static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    public static final class Reply {
        public String id, authorId, authorName, body;
    }
    public static final class Page { public List<Post> items; public String nextCursor; }
    public static final class Replies { public List<Reply> items; }
    public static final class Failure extends IOException {
        public final int status;
        Failure(int status) { this.status = status; }
    }
    interface Api {
        @GET("api/feed/posts") Call<Page> posts(@Header("Authorization") String token, @Query("before") String before);
        @POST("api/feed/posts") Call<Post> post(@Header("Authorization") String token, @Body Map<String, Object> body);
        @GET("api/feed/posts/{id}/replies") Call<Replies> replies(@Header("Authorization") String token, @Path("id") String id);
        @POST("api/feed/posts/{id}/replies") Call<Map<String, String>> reply(@Header("Authorization") String token, @Path("id") String id, @Body Map<String, String> body);
        @DELETE("api/feed/posts/{id}") Call<Void> delete(@Header("Authorization") String token, @Path("id") String id);
        @Streaming @GET("api/feed/posts/{id}/attachment") Call<ResponseBody> attachment(@Header("Authorization") String token, @Path("id") String id);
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
    public String token() throws IOException {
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
    public Post post(Map<String, Object> data, String expected) throws IOException {
        if (!expected.equals(token())) throw new Failure(401);
        return execute(api.post("Bearer " + expected, data), expected);
    }
    public Replies replies(String id) throws IOException { String t = token(); return execute(api.replies("Bearer " + t, id), t); }
    public void reply(String id, Map<String, String> data, String expected) throws IOException {
        if (!expected.equals(token())) throw new Failure(401);
        execute(api.reply("Bearer " + expected, id, data), expected);
    }
    public void delete(String id) throws IOException {
        String t = token(); Response<Void> response;
        try { response = api.delete("Bearer " + t, id).execute(); }
        finally { if (!t.equals(token())) throw new Failure(401); }
        if (response.errorBody() != null) response.errorBody().close();
        if (!response.isSuccessful()) throw new Failure(response.code());
    }
    public byte[] attachment(String id, AttachmentInfo expected) throws IOException {
        String t = token();
        try (ResponseBody body = execute(api.attachment("Bearer " + t, id), t);
             InputStream input = body.byteStream()) {
            if (expected == null || expected.mime == null || body.contentType() == null ||
                    !(body.contentType().type() + "/" + body.contentType().subtype()).equals(expected.mime)) throw new Failure(502);
            if (body.contentLength() > MAX_FILE_BYTES) throw new Failure(502);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int count; int total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_FILE_BYTES) throw new Failure(502);
                output.write(buffer, 0, count);
            }
            if (!t.equals(token())) throw new Failure(401);
            if (total != expected.size || total == 0) throw new Failure(502);
            return output.toByteArray();
        }
    }
}
