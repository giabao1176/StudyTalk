package vn.edu.course.studytalk.ui.groups;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

final class GroupMemberFilter {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    // Unicode separators, whitespace controls and NEXT LINE (U+0085).
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{Z}\\s\\u0085]+");

    private GroupMemberFilter() {
    }

    static <T> List<T> matching(List<T> ids, String query, Function<T, String> displayName) {
        String term = normalize(query);
        List<T> matches = new ArrayList<>();
        for (T id : ids) {
            if (normalize(displayName.apply(id)).contains(term)) {
                matches.add(id);
            }
        }
        return matches;
    }

    private static String normalize(String text) {
        String lower = WHITESPACE.matcher(text).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
        return ACCENTS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }
}
