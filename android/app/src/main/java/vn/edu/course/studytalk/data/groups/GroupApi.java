package vn.edu.course.studytalk.data.groups;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.PUT;

interface GroupApi {
    final class Summary {
        String id, type, name, myRole;
        int memberCount;
    }

    final class Member {
        String userId, displayName, role;
    }

    final class Lookup {
        GroupCandidate candidate;
    }

    final class Page<T> {
        List<T> items;
        // Only an explicit JSON null marks the final page. A missing field is an incomplete response.
        String nextCursor = "";
    }

    String BASE = "api/conversations";
    String DETAIL = BASE + "/{id}";

    @GET(BASE + "?type=GROUP&limit=100")
    Call<Page<Summary>> list(@Header("Authorization") String auth, @Query("cursor") String cursor);

    @POST(BASE)
    Call<Summary> create(@Header("Authorization") String auth, @Header("Idempotency-Key") String requestId,
                         @Body Map<String, String> body);

    @GET(DETAIL)
    Call<Summary> detail(@Header("Authorization") String auth, @Path("id") String id);

    @GET(DETAIL + "/members?limit=100")
    Call<Page<Member>> members(@Header("Authorization") String auth, @Path("id") String id,
                               @Query("cursor") String cursor);

    @PATCH(DETAIL)
    Call<Summary> rename(@Header("Authorization") String auth, @Path("id") String id,
                         @Body Map<String, String> body);

    @POST(DETAIL + "/member-lookup")
    Call<Lookup> lookup(@Header("Authorization") String auth, @Path("id") String id,
                        @Body Map<String, String> body);

    @PUT(DETAIL + "/members/{userId}")
    Call<Void> add(@Header("Authorization") String auth, @Path("id") String id,
                   @Path("userId") String memberId);

    @DELETE(DETAIL + "/members/{userId}")
    Call<Void> remove(@Header("Authorization") String auth, @Path("id") String id,
                      @Path("userId") String memberId);
}
