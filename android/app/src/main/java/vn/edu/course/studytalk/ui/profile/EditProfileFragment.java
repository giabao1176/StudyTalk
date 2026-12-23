package vn.edu.course.studytalk.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentEditProfileBinding;
import vn.edu.course.studytalk.ui.common.GlassDialog;
import vn.edu.course.studytalk.ui.profile.ProfileRepository.Profile;

public final class EditProfileFragment extends ProfileScreen {
    private FragmentEditProfileBinding b;
    private final Map<String, EditText> inputs = new LinkedHashMap<>();
    private final Map<String, String> initial = new LinkedHashMap<>();
    private Bundle pending;
    private boolean submitted;

    public EditProfileFragment() { super(R.layout.fragment_edit_profile); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        b = FragmentEditProfileBinding.bind(view);
        inputs.put("displayName", b.displayName);
        inputs.put("username", b.username);
        inputs.put("bio", b.bio);
        inputs.put("statusText", b.statusText);
        inputs.put("school", b.school);
        inputs.put("major", b.major);
        inputs.put("className", b.className);
        inputs.put("birthDate", b.birthDate);
        for (EditText input : inputs.values()) input.setSaveEnabled(false);
        if (saved != null) pending = saved.getBundle("draft");
        b.editAvatar.setOnClickListener(v -> photos(false));
        b.editCover.setOnClickListener(v -> photos(true));
        b.saveProfile.setOnClickListener(v -> submit());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { close(); }
        });
        enable(false);
        reload();
    }

    private void enable(boolean enabled) {
        for (EditText input : inputs.values()) input.setEnabled(enabled);
        b.saveProfile.setEnabled(enabled);
        b.editAvatar.setEnabled(enabled);
        b.editCover.setEnabled(enabled);
    }

    @Override void display(Profile p) {
        if (initial.isEmpty()) {
            String[] values = {p.displayName, p.username, p.bio, p.statusText, p.school, p.major, p.className, p.birthDate};
            int i = 0;
            for (String field : inputs.keySet()) {
                String value = values[i++];
                initial.put(field, value == null ? "" : value);
                inputs.get(field).setText(pending == null ? initial.get(field) : pending.getString(field, initial.get(field)));
            }
            pending = null;
        }
        enable(true);
    }

    @Override void close() {
        if (submitted) return;
        for (String field : initial.keySet()) {
            if (!initial.get(field).contentEquals(inputs.get(field).getText())) {
                new GlassDialog(requireContext()).setMessage(R.string.profile_pending)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.profile_leave, (d, w) -> super.close()).show();
                return;
            }
        }
        super.close();
    }

    private void invalid(EditText field, int message) {
        field.requestFocus();
        field.setError(getString(message));
    }

    private void submit() {
        if (busy || profile == null) return;
        Map<String,Object> fields = new LinkedHashMap<>();
        for (Map.Entry<String,EditText> entry : inputs.entrySet()) {
            String raw = entry.getValue().getText().toString();
            String value = raw.trim();
            if (value.isEmpty() && (!raw.isEmpty() || entry.getValue() == b.displayName)) {
                invalid(entry.getValue(), R.string.profile_invalid);
                return;
            }
            fields.put(entry.getKey(), value);
        }
        if (!ProfileRules.username((String) fields.get("username"))) {
            invalid(b.username, R.string.profile_rule);
            return;
        }
        if (!ProfileRules.date((String) fields.get("birthDate"), LocalDate.now())) {
            invalid(b.birthDate, R.string.profile_bad_date);
            return;
        }
        submitted = true;
        enable(false);
        perform(repo -> repo.save(fields), value -> {
            submitted = false;
            new androidx.lifecycle.ViewModelProvider(requireActivity())
                    .get(vn.edu.course.studytalk.ui.account.AccountViewModel.class).profileUpdated(value.id, value.displayName);
            profiles.invalidate(value.id, value.updatedAt);
            Toast.makeText(requireContext(), R.string.profile_updated, Toast.LENGTH_SHORT).show();
            super.close();
        }, this::submit);
    }

    @Override void failed(int status, Runnable again) {
        submitted = false;
        enable(profile != null);
        if (status == 409) invalid(b.username, R.string.profile_duplicate);
        else super.failed(status, again);
    }

    private void keep() {
        if (initial.isEmpty()) return;
        pending = new Bundle();
        for (String field : inputs.keySet()) pending.putString(field, inputs.get(field).getText().toString());
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        keep();
        out.putBundle("draft", pending);
    }

    @Override public void onDestroyView() {
        keep();
        inputs.clear();
        initial.clear();
        submitted = false;
        b = null;
        super.onDestroyView();
    }
}
