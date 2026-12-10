package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.SampleGroup;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.EditResult;
import vn.edu.course.studytalk.databinding.DialogRenameGroupBinding;

public final class RenameGroupDialogFragment extends DialogFragment {
    private DialogRenameGroupBinding binding;
    private GroupsViewModel model;
    private int groupId;

    static RenameGroupDialogFragment newInstance(int groupId) {
        RenameGroupDialogFragment fragment = new RenameGroupDialogFragment();
        Bundle args = new Bundle();
        args.putInt(GroupInfoFragment.ARG_GROUP_ID, groupId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(GroupsViewModel.class);
        groupId = requireArguments().getInt(GroupInfoFragment.ARG_GROUP_ID);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        binding = DialogRenameGroupBinding.inflate(getLayoutInflater().cloneInContext(builder.getContext()));
        SampleGroup group = model.getGroup(groupId);
        if (group != null) {
            binding.groupNameInput.setText(group.getName());
            binding.groupNameInput.selectAll();
        }
        binding.groupNameInput.addTextChangedListener((GroupTextWatcher) text -> binding.groupNameLayout.setError(null));
        return builder.setTitle(R.string.groups_rename)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.groups_cancel, null)
                .setPositiveButton(R.string.groups_save, null)
                .create();
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            EditResult result = model.renameGroup(groupId, binding.groupNameInput.getText().toString());
            if (result == EditResult.EMPTY_NAME) {
                binding.groupNameLayout.setError(getString(R.string.groups_error_name));
                binding.groupNameInput.requestFocus();
                return;
            }
            if (result == EditResult.GROUP_NOT_FOUND) {
                Toast.makeText(requireContext(), R.string.groups_missing, Toast.LENGTH_SHORT).show();
            }
            dismiss();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
