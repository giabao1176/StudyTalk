package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.common.GlassDialog;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupCandidate;
import vn.edu.course.studytalk.databinding.DialogAddGroupMemberBinding;

public final class AddGroupMemberDialogFragment extends DialogFragment {
    private GroupsViewModel model;
    private String id;

    static AddGroupMemberDialogFragment newInstance(String id) {
        AddGroupMemberDialogFragment fragment = new AddGroupMemberDialogFragment();
        fragment.setArguments(GroupChatContract.arguments(id));
        return fragment;
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        model = GroupsViewModel.from(requireParentFragment());
        id = requireArguments().getString(GroupInfoFragment.ARG_GROUP_ID);
        MaterialAlertDialogBuilder builder = new GlassDialog(
                new ContextThemeWrapper(requireContext(), R.style.Theme_StudyTalk_Groups));
        DialogAddGroupMemberBinding form = DialogAddGroupMemberBinding.inflate(
                getLayoutInflater().cloneInContext(builder.getContext()));
        AlertDialog dialog = builder.setTitle(R.string.groups_add_member).setView(form.getRoot())
                .setNegativeButton(R.string.groups_cancel, (d, which) -> model.resetInvitation())
                .setPositiveButton(R.string.groups_lookup_add, null).create();
        form.lookupPhone.setText(model.phone());
        form.lookupPhone.addTextChangedListener((GroupTextWatcher) text -> {
            model.editPhone(text.toString());
            form.lookupBox.setError(null);
            form.lookupStatus.setVisibility(View.GONE);
        });
        form.lookupPhone.setOnEditorActionListener((view, action, event) ->
                action == EditorInfo.IME_ACTION_SEARCH && form.lookupAccount.isEnabled()
                        && form.lookupAccount.performClick());
        form.lookupAccount.setOnClickListener(button -> {
            if (model.busy()) return;
            if (model.candidate(id) != null) {
                model.resetInvitation();
                form.lookupPhone.setText("");
                render(form, dialog);
                return;
            }
            if (!GroupsViewModel.validPhone(model.phone())) {
                form.lookupBox.setError(getString(R.string.groups_lookup_invalid));
                return;
            }
            requireContext().getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(button.getWindowToken(), 0);
            model.lookup(id);
        });
        dialog.setOnShowListener(ignored -> {
            dialog.setOnShowListener(null);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> model.addCandidate(id));
            model.state().observe(this, status -> render(form, dialog));
            model.members().observe(this, members -> render(form, dialog));
        });
        return dialog;
    }

    private void render(DialogAddGroupMemberBinding form, AlertDialog dialog) {
        GroupsViewModel.Status status = model.state().getValue();
        if (model.added() || status == GroupsViewModel.Status.REMOVED
                || status == GroupsViewModel.Status.EXPIRED || status == GroupsViewModel.Status.SIGN_IN
                || status == GroupsViewModel.Status.FORBIDDEN) {
            dismissAllowingStateLoss();
            return;
        }
        boolean busy = model.busy();
        GroupCandidate candidate = model.candidate(id);
        boolean found = candidate != null;
        form.lookupBox.setVisibility(found ? View.GONE : View.VISIBLE);
        form.lookupBox.setEnabled(!busy);
        form.lookupAccount.setEnabled(model.canManage(id));
        form.lookupAccount.setText(found ? R.string.groups_lookup_again : R.string.groups_lookup_button);
        form.lookupHelp.setText(found ? R.string.groups_lookup_confirm : R.string.groups_lookup_help);
        form.candidateName.setVisibility(found ? View.VISIBLE : View.GONE);
        form.candidateName.setText(found ? candidate.displayName : "");
        int message = status.message;
        if (message == 0 && model.searched() && !found) message = R.string.groups_lookup_empty;
        form.lookupStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) form.lookupStatus.setText(message);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(found && model.canManage(id));
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!busy);
        setCancelable(!busy);
    }

    @Override public void onCancel(@NonNull DialogInterface dialog) {
        model.resetInvitation();
        super.onCancel(dialog);
    }
}
