package vn.edu.course.studytalk.ui.profile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.*;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

final class ProfileRepository {
    static final class Post { String id, body, createdAt; }
    static final class Profile {
        String id, displayName, username, bio, statusText, school, major, className, birthDate;
        boolean hasAvatar, hasCover, showBio, showBirth, showStudy, mine, contact;
        int postCount, contacts, groups;
        long updatedAt;
        List<Post> posts;
    }
    static final class Direct {
        Conversation conversation;
        static final class Conversation { String id; }
    }
    static final class Failure extends IOException {
        final int code;
        Failure(int code) { this.code = code; }
    }
    interface Api {
        @GET("api/profiles/{id}") Call<Profile> get(@Header("Authorization") String auth, @Path("id") String id);
        @PUT("api/profiles/me") Call<Profile> save(@Header("Authorization") String auth, @Body Map<String,Object> fields);
        @PUT("api/profiles/me/{kind}") Call<Profile> upload(@Header("Authorization") String auth,
                @Path("kind") String kind, @Body RequestBody data);
        @DELETE("api/profiles/me/{kind}") Call<Profile> delete(@Header("Authorization") String auth, @Path("kind") String kind);
        @Streaming @GET("api/profiles/{id}/{kind}") Call<ResponseBody> photo(@Header("Authorization") String auth,
                @Path("id") String id, @Path("kind") String kind, @Query("size") String size);
        @POST("api/conversations/direct") Call<Direct> open(@Header("Authorization") String auth, @Body Map<String,String> peer);
        @POST("api/contacts") Call<Void> add(@Header("Authorization") String auth, @Body Map<String,String> contact);
    }

    private final Api api;
    private final SessionStore store;
    private volatile String firstToken;

    ProfileRepository(Context context) {
        store = new SessionStore(context);
        api = new Retrofit.Builder().baseUrl(context.getString(R.string.account_url))
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
    }

    synchronized void close() { firstToken = ""; }

    private String auth() throws Exception {
        // Session decryption can block. Never hold the lock needed by close() during I/O.
        if ("".equals(firstToken)) throw new Failure(401);
        String token = store.read();
        synchronized (this) {
            if (token == null || (firstToken != null && !firstToken.equals(token))) throw new Failure(401);
            firstToken = token;
        }
        return "Bearer " + token;
    }

    private static <T> T execute(Call<T> call) throws IOException {
        Response<T> response = call.execute();
        if (!response.isSuccessful()) {
            if (response.errorBody() != null) response.errorBody().close();
            throw new Failure(response.code());
        }
        return response.body();
    }

    Profile read(String id) throws Exception { return execute(api.get(auth(), id)); }
    Profile save(Map<String,Object> fields) throws Exception { return execute(api.save(auth(), fields)); }
    Profile image(boolean cover, byte[] bytes) throws Exception {
        String kind = cover ? "cover" : "avatar";
        if (bytes == null) return execute(api.delete(auth(), kind));
        return execute(api.upload(auth(), kind, RequestBody.create(MediaType.parse("image/jpeg"), bytes)));
    }
    Bitmap bitmap(String id, String kind, boolean thumb) throws Exception {
        try (ResponseBody body = execute(api.photo(auth(), id, kind, thumb ? "thumb" : null))) {
            if (body == null || body.contentLength() > 2 * 1024 * 1024) throw new IOException();
            byte[] bytes = body.bytes();
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (options.outWidth > 1280 || options.outHeight > 1280) throw new IOException();
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        }
    }
    String direct(String id) throws Exception {
        return execute(api.open(auth(), Collections.singletonMap("peerUserId", id))).conversation.id;
    }
    void add(String id) throws Exception {
        execute(api.add(auth(), Collections.singletonMap("userId", id)));
    }
}
