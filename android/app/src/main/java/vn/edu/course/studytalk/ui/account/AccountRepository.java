package vn.edu.course.studytalk.ui.account;

import android.content.Context;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.*;
import vn.edu.course.studytalk.R;

final class AccountRepository {
    static class User { String id, displayName, phone; }
    static class Result { User user; String token; }
    interface Api {
        @POST("api/account/register") Call<Result> register(@Body Map<String,String> fields);
        @POST("api/account/login") Call<Result> login(@Body Map<String,String> fields);
        @GET("api/account/me") Call<Result> me(@Header("Authorization") String auth);
        @PATCH("api/account/me") Call<Result> edit(@Header("Authorization") String auth,
                                                   @Body Map<String,String> fields);
        @POST("api/account/logout") Call<Result> logout(@Header("Authorization") String auth);
        @POST("api/account/password") Call<Result> changePassword(@Header("Authorization") String auth,
                                                                    @Body Map<String,String> fields);
    }
    final SessionStore store;
    private final Api api;

    AccountRepository(Context context) {
        store = new SessionStore(context);
        api = new Retrofit.Builder().baseUrl(context.getString(R.string.account_url))
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
    }

    Response<Result> request(String action, Map<String,String> fields) throws Exception {
        if (action.equals("register")) return api.register(fields).execute();
        if (action.equals("login")) return api.login(fields).execute();
        String token = store.readForAccount();
        if (token == null) return null;
        String auth = "Bearer " + token;
        if (action.equals("logout")) return api.logout(auth).execute();
        if (action.equals("edit")) return api.edit(auth, fields).execute();
        if (action.equals("password")) return api.changePassword(auth, fields).execute();
        return api.me(auth).execute();
    }
}
