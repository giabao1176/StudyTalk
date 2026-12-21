package vn.edu.course.studytalk.ui.feed;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import vn.edu.course.studytalk.data.feed.FeedRepository;

public final class FeedAttachment {
    private FeedAttachment() { }

    public static FeedRepository.AttachmentPayload read(ContentResolver resolver, Uri uri) throws IOException {
        if (uri == null || !"content".equals(uri.getScheme())) throw new IOException("Invalid document");
        try {
            String name = "attachment";
            try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) name = cursor.getString(0);
            }
            name = name.replaceAll("[\\\\/\\p{Cntrl}]", "_").trim();
            if (name.isEmpty() || name.equals(".") || name.equals("..")) name = "attachment";
            if (name.codePointCount(0, name.length()) > 120) name = name.substring(0, name.offsetByCodePoints(0, 120));
            String mime = resolver.getType(uri);
            if (mime != null) mime = mime.toLowerCase(Locale.ROOT);
            if ("image/jpg".equals(mime)) mime = "image/jpeg";
            if (!("image/png".equals(mime) || "image/jpeg".equals(mime) || "image/webp".equals(mime)
                    || "application/pdf".equals(mime) || "text/plain".equals(mime))) throw new IOException("Unsupported file");
            byte[] bytes;
            try (InputStream stream = resolver.openInputStream(uri)) {
                if (stream == null) throw new IOException("Cannot read file");
                bytes = readLimited(stream);
            }
            if (bytes.length == 0) throw new IOException("Empty file");
            return new FeedRepository.AttachmentPayload(name, mime, Base64.encodeToString(bytes, Base64.NO_WRAP));
        } catch (SecurityException invalid) { throw new IOException("No document permission", invalid); }
    }

    static byte[] readLimited(InputStream stream) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192]; int count, total = 0;
        while ((count = stream.read(buffer)) != -1) {
            total += count;
            if (total > FeedRepository.MAX_FILE_BYTES) throw new IOException("File too large");
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }
}
