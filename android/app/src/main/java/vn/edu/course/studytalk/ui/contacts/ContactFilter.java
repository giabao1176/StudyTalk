package vn.edu.course.studytalk.ui.contacts;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import vn.edu.course.studytalk.data.contacts.SavedContact;

/** Filters saved contacts by name (accent-insensitive) or phone and formats avatar initials. */
final class ContactFilter {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{Z}\\s\\u0085]+");

    private ContactFilter() {}

    static List<SavedContact> matching(List<SavedContact> contacts, String query) {
        if (contacts == null || contacts.isEmpty()) return Collections.emptyList();
        String term = normalize(query);
        if (term.isEmpty()) return contacts;
        String digits = query == null ? "" : query.trim();
        List<SavedContact> matches = new ArrayList<>();
        for (SavedContact contact : contacts) {
            if (normalize(contact.displayName).contains(term)
                    || (!digits.isEmpty() && contact.phone.contains(digits))) {
                matches.add(contact);
            }
        }
        return matches;
    }

    static String initialOf(String displayName) {
        if (displayName == null) return "?";
        String trimmed = displayName.trim();
        if (trimmed.isEmpty()) return "?";
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String lower = WHITESPACE.matcher(text).replaceAll(" ").trim()
                .toLowerCase(Locale.ROOT)
                .replace('\u0111', 'd');
        return ACCENTS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }
}
