package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.EditResult;

public final class RemoveGroupMemberDialogFragment extends DialogFragment {
    private static final String ARG_MEMBER_ID = "member_id";

    static RemoveGroupMemberDialogFragment newInstance(int groupId, int memberId) {
        RemoveGroupMemberDialogFragment fragment = new RemoveGroupMemberDialogFragment();
        Bundle args = new Bundle();
        args.putInt(GroupInfoFragment.ARG_GROUP_ID, groupId);
        args.putInt(ARG_MEMBER_ID, memberId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        GroupsViewModel model = new ViewModelProvider(requireActivity()).get(GroupsViewModel.class);
        int groupId = requireArguments().getInt(GroupInfoFragment.ARG_GROUP_ID);
        int memberId = requireArguments().getInt(ARG_MEMBER_ID);
        String name = getString(R.string.groups_sample_learner, memberId);
        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.groups_remove_title)
                .setMessage(getString(R.string.groups_remove_confirm, name))
                .setNegativeButton(R.string.groups_cancel, null)
                .setPositiveButton(R.string.groups_remove, (dialog, which) -> {
                    EditResult result = model.removeMember(groupId, memberId);
                    if (result != EditResult.UPDATED) {
                        int error = result == EditResult.GROUP_NOT_FOUND
                                ? R.string.groups_missing : R.string.groups_not_member;
                        Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                    }
                })
                .create();
    }
}
