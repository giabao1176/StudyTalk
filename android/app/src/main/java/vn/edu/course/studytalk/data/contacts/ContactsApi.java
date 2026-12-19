package vn.edu.course.studytalk.data.contacts;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

interface ContactsApi {
    final class ContactDto {
        String userId, displayName, phone;
        long createdAt;
    }

    final class LookupDto {
        String userId, displayName, phone;
        boolean isContact;
    }

    final class LookupResponse {
        LookupDto candidate;
    }

    final class ContactResponse {
        ContactDto contact;
    }

    final class DirectDto {
        String id, type, peerUserId, peerDisplayName, peerPhone;
        long createdAt;
    }

    final class DirectResponse {
        DirectDto conversation;
    }

    final class Page<T> {
        List<T> items;
        // Explicit JSON null marks the final page; empty string detects truncated JSON.
        String nextCursor = "";
    }

    @POST("api/contacts/lookup")
    Call<LookupResponse> lookup(@Header("Authorization") String auth, @Body Map<String, String> body);

    @GET("api/contacts?limit=100")
    Call<Page<ContactDto>> listContacts(@Header("Authorization") String auth, @Query("cursor") String cursor);

    @POST("api/contacts")
    Call<ContactResponse> addContact(@Header("Authorization") String auth, @Body Map<String, String> body);

    @DELETE("api/contacts/{userId}")
    Call<Void> removeContact(@Header("Authorization") String auth, @Path("userId") String userId);

    @GET("api/conversations/direct?limit=100")
    Call<Page<DirectDto>> listDirect(@Header("Authorization") String auth, @Query("cursor") String cursor);

    @POST("api/conversations/direct")
    Call<DirectResponse> openDirect(@Header("Authorization") String auth, @Body Map<String, String> body);
}
