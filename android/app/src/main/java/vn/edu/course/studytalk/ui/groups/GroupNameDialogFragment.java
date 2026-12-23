package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.common.GlassDialog;
import com.google.android.material.textfield.TextInputLayout;

import java.util.UUID;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupConversation;

public final class GroupNameDialogFragment extends DialogFragment {
    private GroupsViewModel model;
    private String id;
    private String submittedName;
    private String requestKey;
    private boolean submitting;

    static GroupNameDialogFragment newInstance(@Nullable String id) {
        GroupNameDialogFragment dialog = new GroupNameDialogFragment();
        Bundle args = new Bundle();
        args.putString(GroupInfoFragment.ARG_GROUP_ID, id);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        model = GroupsViewModel.from(requireParentFragment());
        id = requireArguments().getString(GroupInfoFragment.ARG_GROUP_ID);
        if (state != null) {
            requestKey = state.getString("key");
            submittedName = state.getString("submitted");
            submitting = state.getBoolean("submitting") && model.isWriting();
        }
        MaterialAlertDialogBuilder builder = new GlassDialog(
                new ContextThemeWrapper(requireContext(), R.style.Theme_StudyTalk_Groups));
        LayoutInflater inflater = getLayoutInflater().cloneInContext(builder.getContext());
        View form = inflater.inflate(id == null ? R.layout.dialog_create_group : R.layout.dialog_rename_group, null);
        EditText input = form.findViewById(R.id.group_name_input);
        TextInputLayout layout = form.findViewById(R.id.group_name_layout);
        layout.setLengthCounter(text -> Character.codePointCount(text, 0, text.length()));
        GroupConversation group = model.find(id);
        if (group != null) {
            input.setText(group.name);
            input.selectAll();
        }
        input.addTextChangedListener((GroupTextWatcher) value -> layout.setError(null));
        AlertDialog dialog = builder.setTitle(id == null ? R.string.groups_create : R.string.groups_rename)
                .setView(form).setNegativeButton(R.string.groups_cancel, null)
                .setPositiveButton(id == null ? R.string.groups_create : R.string.groups_save, null).create();
        dialog.setOnShowListener(ignored -> {
            dialog.setOnShowListener(null);
            View submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            input.setOnEditorActionListener((field, action, event) ->
                    action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                            && submit.isEnabled() && submit.performClick());
            submit.setOnClickListener(button -> {
                if (model.busy() || !submit.isEnabled()) return;
                String name = input.getText().toString().trim();
                if (!GroupsViewModel.validName(name)) {
                    layout.setError(getString(R.string.groups_error_name));
                    return;
                }
                if (id != null && !model.canManage(id)) {
                    layout.setError(getString(R.string.groups_forbidden));
                    return;
                }
                submitting = true;
                if (id == null) {
                    if (!name.equals(submittedName)) requestKey = UUID.randomUUID().toString();
                    submittedName = name;
                    model.create(name, requestKey);
                } else {
                    model.rename(id, name);
                }
            });
            model.state().observe(this, status -> {
                if (status == GroupsViewModel.Status.EXPIRED || status == GroupsViewModel.Status.SIGN_IN
                        || status == GroupsViewModel.Status.REMOVED) {
                    dismissAllowingStateLoss();
                    return;
                }
                submit.setEnabled(!model.busy() && model.signedIn() && status != GroupsViewModel.Status.OFFLINE
                        && (id == null || model.canManage(id)));
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!submitting || !model.busy());
                setCancelable(!submitting || !model.busy());
                input.setEnabled(!submitting || !model.busy());
                if (submitting && !model.busy()) {
                    submitting = false;
                    if (status == GroupsViewModel.Status.READY) dismissAllowingStateLoss();
                    else layout.setError(getString(status.message));
                }
            });
        });
        return dialog;
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("key", requestKey);
        state.putString("submitted", submittedName);
        state.putBoolean("submitting", submitting);
    }
}
