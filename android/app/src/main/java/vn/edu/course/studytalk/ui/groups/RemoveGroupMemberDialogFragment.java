package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.os.Bundle;
import android.view.ContextThemeWrapper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.common.GlassDialog;

import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupMembership;

public final class RemoveGroupMemberDialogFragment extends DialogFragment {
    private static final String ARG_MEMBER_ID = "userId";

    static RemoveGroupMemberDialogFragment newInstance(String groupId, String memberId) {
        RemoveGroupMemberDialogFragment fragment = new RemoveGroupMemberDialogFragment();
        Bundle args = new Bundle();
        args.putString(GroupInfoFragment.ARG_GROUP_ID, groupId);
        args.putString(ARG_MEMBER_ID, memberId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        GroupsViewModel model = GroupsViewModel.from(requireParentFragment());
        // The dialog contains a display name even after the roster has been detached.
        model.state().observe(this, status -> {
            if (status == GroupsViewModel.Status.EXPIRED || status == GroupsViewModel.Status.SIGN_IN
                    || status == GroupsViewModel.Status.REMOVED) {
                dismissAllowingStateLoss();
            }
        });
        String groupId = requireArguments().getString(GroupInfoFragment.ARG_GROUP_ID);
        String memberId = requireArguments().getString(ARG_MEMBER_ID);
        List<GroupMembership> rows = model.members().getValue();
        MaterialAlertDialogBuilder builder = new GlassDialog(
                new ContextThemeWrapper(requireContext(), R.style.Theme_StudyTalk_Groups))
                .setTitle(R.string.groups_remove_title).setNegativeButton(R.string.groups_cancel, null);
        if (rows != null) {
            for (GroupMembership member : rows) {
                if (member.conversationId.equals(groupId) && member.userId.equals(memberId)
                        && member.role.equals("MEMBER")) {
                    return builder.setMessage(getString(R.string.groups_remove_confirm, member.displayName))
                            .setPositiveButton(R.string.groups_remove,
                                    (dialog, which) -> model.remove(groupId, memberId)).create();
                }
            }
        }
        return builder.setMessage(R.string.groups_conflict).create();
    }
}
