package vn.edu.course.studytalk.ui.assistant;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

/** Decode only text accepted by the existing assistant contract. Never truncate a lesson. */
final class LessonText {
    private LessonText() {}

    static String combine(String draft, byte[] bytes) throws CharacterCodingException {
        if (bytes.length > 4000 * 4 + 3) return null;
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        if (text.startsWith("\ufeff")) text = text.substring(1);
        if (text.trim().isEmpty() || text.startsWith("%PDF-")) return null;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t') return null;
        }
        String combined = draft.isEmpty() ? text : draft + "\n\n" + text;
        return combined.codePointCount(0, combined.length()) > 4000 ? null : combined;
    }
}
