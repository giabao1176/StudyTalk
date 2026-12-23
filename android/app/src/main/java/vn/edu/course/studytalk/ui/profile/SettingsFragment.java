package vn.edu.course.studytalk.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

import java.util.HashMap;
import java.util.Map;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.AccountFragment;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.common.LoopAppearance;
import vn.edu.course.studytalk.databinding.FragmentProfileSettingsBinding;
import vn.edu.course.studytalk.ui.profile.ProfileRepository.Profile;

public final class SettingsFragment extends ProfileScreen {
    private FragmentProfileSettingsBinding b;
    private boolean updating;

    public SettingsFragment() { super(R.layout.fragment_profile_settings); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        b = FragmentProfileSettingsBinding.bind(view);
        b.settingsEdit.setOnClickListener(v -> host().detail(new EditProfileFragment()));
        AccountViewModel account = new androidx.lifecycle.ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        account.session().observe(getViewLifecycleOwner(), session ->
                b.changePassword.setEnabled(session == AccountViewModel.Session.VALID));
        b.changePassword.setOnClickListener(v -> AccountFragment.ChangePassword.open(this));
        b.settingsLogout.setOnClickListener(v -> new AccountFragment.ConfirmLogout()
                .showNow(getChildFragmentManager(), "logout"));
        int mode = host().getDelegate().getLocalNightMode();
        b.themeOptions.check(mode == AppCompatDelegate.MODE_NIGHT_NO ? R.id.mode_light :
                mode == AppCompatDelegate.MODE_NIGHT_YES ? R.id.mode_dark : R.id.mode_system);
        b.themeOptions.setOnCheckedChangeListener((group, id) -> {
            int next = id == R.id.mode_light ? AppCompatDelegate.MODE_NIGHT_NO :
                    id == R.id.mode_dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            LoopAppearance.save(host(), next);
        });
        try {
            String version = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0).versionName;
            b.appVersion.setText(getString(R.string.profile_version, version));
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            b.appVersion.setText(R.string.app_name);
        }
        enable(false);
        b.showBio.setOnCheckedChangeListener((v, value) -> change("showBio", value));
        b.showStudy.setOnCheckedChangeListener((v, value) -> change("showStudy", value));
        b.showBirth.setOnCheckedChangeListener((v, value) -> change("showBirth", value));
        reload();
    }

    private void change(String key, boolean value) {
        if (updating || busy || profile == null) return;
        enable(false);
        Map<String,Object> fields = new HashMap<>();
        fields.put(key, value);
        perform(repo -> {
            // A second device may have renamed the account since this screen opened.
            fields.put("displayName", repo.read("me").displayName);
            return repo.save(fields);
        }, p -> {
            changed(p);
            Toast.makeText(requireContext(), R.string.profile_updated, Toast.LENGTH_SHORT).show();
        }, this::reload);
    }

    @Override void failed(int status, Runnable again) {
        if (profile != null) display(profile);
        super.failed(status, again);
    }

    private void enable(boolean enabled) {
        for (CompoundButton v : new CompoundButton[]{b.showBio, b.showBirth, b.showStudy}) v.setEnabled(enabled);
    }

    @Override void display(Profile p) {
        updating = true;
        b.showBio.setChecked(p.showBio);
        b.showBirth.setChecked(p.showBirth);
        b.showStudy.setChecked(p.showStudy);
        enable(true);
        updating = false;
    }

    @Override public void onDestroyView() { b = null; super.onDestroyView(); }
}
