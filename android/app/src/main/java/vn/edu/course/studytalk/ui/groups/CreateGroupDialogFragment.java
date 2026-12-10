package vn.edu.course.studytalk.ui.groups;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.CreateResult;
import vn.edu.course.studytalk.databinding.DialogCreateGroupBinding;

public final class CreateGroupDialogFragment extends DialogFragment {
    private DialogCreateGroupBinding binding;
    private GroupsViewModel model;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(GroupsViewModel.class);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        binding = DialogCreateGroupBinding.inflate(getLayoutInflater().cloneInContext(builder.getContext()));

        binding.groupNameInput.setText(model.getDraftName());
        binding.groupNameInput.addTextChangedListener((GroupTextWatcher) text -> {
            model.setDraftName(text.toString());
            showErrors();
        });
        binding.groupMemberList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.groupMemberList.setAdapter(new GroupMemberAdapter(model, this::showSelection));
        showSelection();

        return builder.setTitle(R.string.groups_create)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.groups_cancel, null)
                .setPositiveButton(R.string.groups_create, null)
                .create();
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        // Override the default click so invalid input keeps the form open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            if (model.createGroup() == CreateResult.CREATED) {
                button.setEnabled(false);
                Toast.makeText(requireContext(), R.string.groups_created, Toast.LENGTH_SHORT).show();
                dismiss();
            } else {
                showErrors();
                if (model.getLastResult() == CreateResult.EMPTY_NAME) {
                    binding.groupNameInput.requestFocus();
                }
            }
        });
    }

    private void showSelection() {
        int count = model.getSelectionCount();
        binding.selectionCount.setText(getResources().getQuantityString(
                R.plurals.groups_selection_count, count, count));
        showErrors();
    }

    private void showErrors() {
        CreateResult result = model.getLastResult();
        binding.groupNameLayout.setError(result == CreateResult.EMPTY_NAME
                ? getString(R.string.groups_error_name) : null);
        boolean memberError = result == CreateResult.EMPTY_SELECTION || result == CreateResult.UNKNOWN_MEMBER;
        binding.memberError.setVisibility(memberError ? View.VISIBLE : View.GONE);
        if (memberError) {
            binding.memberError.setText(result == CreateResult.EMPTY_SELECTION
                    ? R.string.groups_error_selection : R.string.groups_error_unknown);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
