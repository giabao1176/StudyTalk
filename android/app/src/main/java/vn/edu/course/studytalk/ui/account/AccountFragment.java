package vn.edu.course.studytalk.ui.account;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import vn.edu.course.studytalk.ui.common.GlassDialog;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentAccountBinding;
import vn.edu.course.studytalk.ui.common.StudyAvatar;

public final class AccountFragment extends Fragment {
    public AccountFragment() { super(R.layout.fragment_account); }

    @Override public void onViewCreated(View view, Bundle state) {
        FragmentAccountBinding b = FragmentAccountBinding.bind(view);
        AccountViewModel vm = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        b.changePassword.setOnClickListener(v -> ChangePassword.open(this));
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            updateBrand(b, vm, insets);
            return insets;
        });
        b.primaryAction.setOnClickListener(v -> {
            String action = vm.retry ? "restore" : vm.user != null ? "edit"
                    : vm.registering ? "register" : "login";
            vm.run(action, b.phoneField.getText().toString().trim(),
                    b.passField.getText().toString(), b.nameField.getText().toString().trim());
        });
        b.passField.setOnEditorActionListener((field, action, event) ->
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && b.primaryAction.performClick());
        b.secondaryAction.setOnClickListener(v -> {
            b.passField.setText("");
            if (vm.user != null || vm.retry) {
                if (getChildFragmentManager().findFragmentByTag("logout") == null)
                    new ConfirmLogout().showNow(getChildFragmentManager(), "logout");
            }
            else {
                vm.registering = !vm.registering;
                vm.message.setValue(0);
            }
        });
        vm.message.observe(getViewLifecycleOwner(), msg -> {
            boolean profile = vm.user != null;
            // A restore is not a request to sign in. Keep private forms off screen until it settles.
            boolean checking = vm.session().getValue() == AccountViewModel.Session.CHECKING;
            b.heading.setVisibility(checking ? View.GONE : View.VISIBLE);
            b.primaryAction.setVisibility(checking ? View.GONE : View.VISIBLE);
            b.secondaryAction.setVisibility(checking ? View.GONE : View.VISIBLE);
            updateBrand(b, vm, ViewCompat.getRootWindowInsets(view));
            int title = profile ? R.string.ac_profile :
                    vm.registering ? R.string.ac_register : R.string.ac_login;
            b.heading.setText(profile ? vm.user.displayName : getString(title));
            b.profileAvatar.setVisibility(profile ? View.VISIBLE : View.GONE);
            if (profile) StudyAvatar.bind(b.profileAvatar, vm.user.displayName);
            b.accountIntro.setText(profile ? R.string.ac_profile : vm.registering
                    ? R.string.study_register_intro : R.string.study_login_intro);
            b.accountIntro.setVisibility(checking || vm.retry ? View.GONE : View.VISIBLE);
            b.accountProgress.setVisibility(vm.busy ? View.VISIBLE : View.GONE);
            b.secondaryAction.setTextColor(requireContext().getColor(profile || vm.retry
                    ? R.color.study_error : R.color.study_primary));
            b.phoneBox.setVisibility(checking || vm.retry ? View.GONE : View.VISIBLE);
            b.phoneField.setEnabled(!profile && !vm.busy);
            b.nameBox.setVisibility(profile || vm.registering ? View.VISIBLE : View.GONE);
            b.passBox.setVisibility(checking || profile || vm.retry ? View.GONE : View.VISIBLE);
            b.nameField.setEnabled(!vm.busy);
            b.passField.setEnabled(!vm.busy);
            b.primaryAction.setEnabled(!vm.busy);
            b.secondaryAction.setEnabled(!vm.busy);
            b.changePassword.setVisibility(profile ? View.VISIBLE : View.GONE);
            b.changePassword.setEnabled(profile && !vm.busy);
            b.primaryAction.setText(vm.retry ? R.string.ac_again : profile ? R.string.ac_save : title);
            b.secondaryAction.setText(profile || vm.retry ? R.string.ac_logout :
                    vm.registering ? R.string.ac_switch : R.string.ac_register);
            boolean phoneError = msg == R.string.ac_bad_phone || msg == R.string.ac_duplicate;
            boolean passError = msg == R.string.ac_bad_pass || msg == R.string.ac_wrong;
            boolean nameError = msg == R.string.ac_bad_name;
            b.phoneBox.setError(phoneError ? getString(msg) : null);
            b.passBox.setError(passError ? getString(msg) : null);
            b.nameBox.setError(nameError ? getString(msg) : null);
            if (phoneError) b.phoneField.requestFocus();
            if (passError) b.passField.requestFocus();
            if (nameError) b.nameField.requestFocus();
            b.notice.setVisibility(msg == 0 || phoneError || passError || nameError ? View.GONE : View.VISIBLE);
            b.notice.setTextColor(requireContext().getColor(msg == R.string.ac_saved ? R.color.study_success
                    : vm.busy ? R.color.study_secondary : R.color.study_error));
            b.notice.setText(msg == 0 ? "" : getString(msg));
            if (profile && !vm.busy) {
                b.passField.setText("");
                b.phoneField.setText(vm.user.phone);
                if (msg == 0 || msg == R.string.ac_saved || b.nameField.length() == 0)
                    b.nameField.setText(vm.user.displayName);
            } else if (!profile && !vm.busy && !vm.registering && msg != R.string.ac_wrong) {
                b.nameField.setText("");
                if (msg == 0 || msg == R.string.ac_local || msg == R.string.ac_expired)
                    b.phoneField.setText("");
            }
            if (vm.hasRotationDraft) {
                if (!profile && !vm.busy && !vm.retry && vm.registering == vm.rotationRegistering) {
                    b.phoneField.setText(vm.rotationPhone);
                    if (vm.registering) b.nameField.setText(vm.rotationName);
                }
                vm.rotationPhone = null;
                vm.rotationName = null;
                vm.hasRotationDraft = false;
            }
        });
    }

    public static final class ChangePassword extends DialogFragment {
        private boolean submitting;

        public static void open(Fragment parent) {
            androidx.fragment.app.FragmentManager manager = parent.getChildFragmentManager();
            if (!manager.isStateSaved() && manager.findFragmentByTag("password") == null) {
                new ChangePassword().showNow(manager, "password");
            }
        }

        @NonNull @Override public Dialog onCreateDialog(Bundle state) {
            AccountViewModel vm = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
            submitting = state != null && state.getBoolean("submitting");
            LinearLayout fields = new LinearLayout(requireContext());
            fields.setOrientation(LinearLayout.VERTICAL);
            int padding = (int) (24 * getResources().getDisplayMetrics().density);
            fields.setPadding(padding, 0, padding, 0);
            EditText current = passwordField(R.string.ac_password_current);
            EditText replacement = passwordField(R.string.ac_password_new);
            EditText confirmation = passwordField(R.string.ac_password_confirm);
            fields.addView(current);
            fields.addView(replacement);
            fields.addView(confirmation);
            android.widget.ScrollView scroll = new android.widget.ScrollView(requireContext());
            scroll.addView(fields);
            AlertDialog dialog = new GlassDialog(requireContext())
                    .setTitle(R.string.ac_password_title).setView(scroll)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.ac_password_submit, null).create();
            dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String oldValue = current.getText().toString();
                String newValue = replacement.getText().toString();
                if (oldValue.length() < 8 || oldValue.length() > 128 || newValue.length() < 8
                        || newValue.length() > 128 || oldValue.equals(newValue)) {
                    replacement.setError(getString(R.string.ac_password_invalid));
                    return;
                }
                if (!newValue.equals(confirmation.getText().toString())) {
                    confirmation.setError(getString(R.string.ac_password_mismatch));
                    return;
                }
                if (vm.user == null || vm.busy) return;
                submitting = true;
                vm.run("password", oldValue, newValue, "");
            }));
            vm.message.observe(this, notice -> {
                if (vm.user == null) {
                    dismissAllowingStateLoss();
                    return;
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!vm.busy);
                if (!submitting || vm.busy) return;
                submitting = false;
                if (notice == R.string.ac_password_changed) {
                    android.widget.Toast.makeText(requireContext(), notice, android.widget.Toast.LENGTH_LONG).show();
                    dismissAllowingStateLoss();
                } else if (notice != 0) {
                    current.setError(getString(notice));
                    current.requestFocus();
                }
            });
            return dialog;
        }

        @Override public void onSaveInstanceState(@NonNull Bundle state) {
            super.onSaveInstanceState(state);
            state.putBoolean("submitting", submitting);
        }

        private EditText passwordField(int hint) {
            EditText field = new EditText(requireContext());
            field.setHint(hint);
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            field.setSingleLine(true);
            field.setMinHeight((int) (48 * getResources().getDisplayMetrics().density));
            field.setSaveEnabled(false);
            return field;
        }
    }

    public static final class ConfirmLogout extends DialogFragment {
        @NonNull @Override public Dialog onCreateDialog(Bundle state) {
            AccountViewModel vm = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
            return new GlassDialog(requireContext())
                    .setIcon(R.drawable.ic_study_logout)
                    .setTitle(R.string.study_logout_title)
                    .setMessage(R.string.study_logout_detail)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.ac_logout, (d, which) -> {
                        if (vm.user != null || vm.retry) vm.run("logout", "", "", "");
                    }).create();
        }
    }

    private static void updateBrand(FragmentAccountBinding b, AccountViewModel vm,
                                    WindowInsetsCompat insets) {
        boolean typing = insets != null && insets.isVisible(WindowInsetsCompat.Type.ime());
        boolean checking = vm.session().getValue() == AccountViewModel.Session.CHECKING;
        b.accountHero.setVisibility(checking || vm.user != null || vm.retry || typing ? View.GONE : View.VISIBLE);
        b.brandRow.setVisibility(checking || vm.user != null || typing ? View.GONE : View.VISIBLE);
    }

    @Override public void onDestroyView() {
        if (getActivity() != null && getActivity().isChangingConfigurations() && getView() != null) {
            AccountViewModel vm = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
            if (vm.user == null && !vm.busy && !vm.retry) {
                FragmentAccountBinding b = FragmentAccountBinding.bind(requireView());
                vm.rotationPhone = b.phoneField.getText().toString();
                vm.rotationName = vm.registering ? b.nameField.getText().toString() : null;
                vm.rotationRegistering = vm.registering;
                vm.hasRotationDraft = true;
            }
        }
        super.onDestroyView();
    }
}
