package vn.edu.course.studytalk.ui.account;

import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentAccountBinding;

public final class AccountFragment extends Fragment {
    public AccountFragment() { super(R.layout.fragment_account); }

    @Override public void onViewCreated(View view, Bundle state) {
        FragmentAccountBinding b = FragmentAccountBinding.bind(view);
        AccountViewModel vm = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        b.primaryAction.setOnClickListener(v -> {
            String action = vm.retry ? "restore" : vm.user != null ? "edit"
                    : vm.registering ? "register" : "login";
            vm.run(action, b.phoneField.getText().toString().trim(),
                    b.passField.getText().toString(), b.nameField.getText().toString().trim());
        });
        b.secondaryAction.setOnClickListener(v -> {
            b.passField.setText("");
            if (vm.user != null || vm.retry) vm.run("logout", "", "", "");
            else {
                vm.registering = !vm.registering;
                vm.message.setValue(0);
            }
        });
        vm.message.observe(getViewLifecycleOwner(), msg -> {
            boolean profile = vm.user != null;
            b.accountHero.setVisibility(profile || vm.retry ? View.GONE : View.VISIBLE);
            int title = profile ? R.string.ac_profile :
                    vm.registering ? R.string.ac_register : R.string.ac_login;
            b.heading.setText(title);
            b.phoneBox.setVisibility(vm.retry ? View.GONE : View.VISIBLE);
            b.phoneField.setEnabled(!profile && !vm.busy);
            b.nameBox.setVisibility(profile || vm.registering ? View.VISIBLE : View.GONE);
            b.passBox.setVisibility(profile || vm.retry ? View.GONE : View.VISIBLE);
            b.nameField.setEnabled(!vm.busy);
            b.passField.setEnabled(!vm.busy);
            b.primaryAction.setEnabled(!vm.busy);
            b.secondaryAction.setEnabled(!vm.busy);
            b.primaryAction.setText(vm.retry ? R.string.ac_again : profile ? R.string.ac_save : title);
            b.secondaryAction.setText(profile || vm.retry ? R.string.ac_logout :
                    vm.registering ? R.string.ac_switch : R.string.ac_register);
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
        });
    }
}
