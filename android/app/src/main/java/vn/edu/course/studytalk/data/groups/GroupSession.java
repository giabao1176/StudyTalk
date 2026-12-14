package vn.edu.course.studytalk.data.groups;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/** Read only the cache namespace and expiry from the token protected by Account's Keystore.
 * Server-side Account.authenticate remains authoritative for every request. */
final class GroupSession {
    private static final class Claims {
        String sub;
        long exp;
    }

    static String owner(String token, long nowSeconds) throws GroupsRepository.Failure {
        if (token == null) return null;
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length == 3 && !parts[0].isEmpty() && !parts[2].isEmpty()) {
                byte[] data = Base64.getUrlDecoder().decode(parts[1]);
                Claims claims = new Gson().fromJson(new String(data, StandardCharsets.UTF_8), Claims.class);
                if (claims != null && claims.exp > nowSeconds && validId(claims.sub)) return claims.sub;
            }
        } catch (RuntimeException malformed) {
            // Do not include a token or its decoded contents in exceptions or logs.
            throw new GroupsRepository.Failure(401);
        }
        throw new GroupsRepository.Failure(401);
    }

    static boolean validId(String id) {
        try {
            return id != null && UUID.fromString(id).toString().equals(id);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private GroupSession() {}
}
