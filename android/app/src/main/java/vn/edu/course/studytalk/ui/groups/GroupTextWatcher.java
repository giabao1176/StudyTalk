package vn.edu.course.studytalk.ui.groups;

import android.text.TextWatcher;

/** Forms only need the finished text, including edits restored by Android. */
@FunctionalInterface
interface GroupTextWatcher extends TextWatcher {
    @Override
    default void beforeTextChanged(CharSequence text, int start, int count, int after) {
    }

    @Override
    default void onTextChanged(CharSequence text, int start, int before, int count) {
    }
}
