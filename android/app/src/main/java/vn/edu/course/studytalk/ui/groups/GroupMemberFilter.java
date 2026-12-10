package vn.edu.course.studytalk.ui.groups;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

final class GroupMemberFilter {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    // Unicode separators, whitespace controls and NEXT LINE (U+0085).
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{Z}\\s\\u0085]+");

    private GroupMemberFilter() {
    }

    static List<Integer> matching(List<Integer> ids, String query, IntFunction<String> displayName) {
        String term = normalize(query);
        List<Integer> matches = new ArrayList<>();
        for (int id : ids) {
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
