package vn.edu.course.studytalk.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.List;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentProfileBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.common.StudyAvatar;
import vn.edu.course.studytalk.ui.contacts.ContactsViewModel;
import vn.edu.course.studytalk.ui.groups.GroupChatContract;
import vn.edu.course.studytalk.ui.profile.ProfileRepository.Profile;

public final class ProfileFragment extends ProfileScreen {
    private FragmentProfileBinding b;

    public ProfileFragment() { super(R.layout.fragment_profile); }

    public static ProfileFragment create(String id) {
        ProfileFragment fragment = new ProfileFragment();
        Bundle args = new Bundle();
        args.putString("subject", id);
        fragment.setArguments(args);
        return fragment;
    }

    @Override String subject() {
        String id = requireArguments().getString("subject");
        return id == null ? profiles.owner : id;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        b = FragmentProfileBinding.bind(view);
        boolean own = requireArguments().getString("subject") == null;
        b.profileBack.setVisibility(own ? View.GONE : View.VISIBLE);
        b.profileBack.setOnClickListener(v -> close());
        b.profileSettings.setVisibility(own ? View.VISIBLE : View.GONE);
        b.profileSettings.setOnClickListener(v -> host().detail(new SettingsFragment()));
        b.profileCamera.setVisibility(View.GONE);
        b.profileStats.setVisibility(View.GONE);
        b.profileCamera.setOnClickListener(v -> photos(false));
        b.portrait.setOnClickListener(v -> {
            if (profile != null && profile.hasAvatar) preview(false);
            else photos(false);
        });
        b.profileFirst.setOnClickListener(v -> host().startPost());
        b.cover.setOnClickListener(v -> photos(true));
        b.getRoot().setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                (scroll, x, y, oldX, oldY) -> {
                    boolean animate = scroll.hasWindowFocus() && android.animation.ValueAnimator.areAnimatorsEnabled();
                    b.cover.setTranslationY(animate ? Math.min(y, b.cover.getHeight()) * .12f : 0f);
                });
        b.editProfile.setOnClickListener(v -> host().detail(new EditProfileFragment()));
        b.profileChat.setOnClickListener(v -> message());
        b.profileAdd.setOnClickListener(v -> add());
        if (own) {
            String name = new ViewModelProvider(requireActivity()).get(AccountViewModel.class).displayName();
            show(b.profileName, name);
            StudyAvatar.bind(b.portrait, name);
        }
        reload();
        profiles.changed.observe(getViewLifecycleOwner(), id -> {
            if (!busy && id != null && (id.equals(subject()) || id.equals("*"))) reload();
        });
    }

    private void message() {
        if (busy || profile == null) return;
        String id = profile.id;
        perform(repo -> repo.direct(id), room -> {
            ChatFragment chat = new ChatFragment();
            chat.setArguments(GroupChatContract.arguments(room));
            host().detail(chat);
        }, this::message);
    }

    private void add() {
        if (busy || profile == null) return;
        String id = profile.id;
        perform(repo -> { repo.add(id); return repo.read(id); }, result -> {
            profile = result;
            display(result);
            ContactsViewModel.from(requireActivity()).refresh();
        }, this::add);
    }

    private static void show(TextView view, String value) {
        view.setText(value);
        view.setVisibility(TextUtils.isEmpty(value) ? View.GONE : View.VISIBLE);
    }

    @Override void display(Profile p) {
        b.profileSettings.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        b.profileCamera.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        b.editProfile.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        b.profileChat.setVisibility(p.mine ? View.GONE : View.VISIBLE);
        b.profileAdd.setVisibility(p.mine || p.contact ? View.GONE : View.VISIBLE);
        profiles.bind(b.portrait, p.hasAvatar ? p.id : null, p.displayName, "avatar");
        profiles.bind(b.cover, p.hasCover ? p.id : null, p.displayName, "cover");
        show(b.profileName, p.displayName);
        show(b.profileUsername, p.username == null ? null : "@" + p.username);
        show(b.profileBio, p.bio);
        show(b.profileStatus, p.statusText);
        List<String> lines = new ArrayList<>();
        for (String field : new String[]{p.school, p.major, p.className, p.birthDate})
            if (!TextUtils.isEmpty(field)) lines.add(field);
        show(b.profileEducation, TextUtils.join("  ·  ", lines));
        b.profileStats.setVisibility(View.VISIBLE);
        b.numberPosts.setText(String.valueOf(p.postCount));
        b.cellContacts.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        b.cellGroups.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        if (p.mine) {
            b.numberContacts.setText(String.valueOf(p.contacts));
            b.numberGroups.setText(String.valueOf(p.groups));
            b.cellContacts.setOnClickListener(v -> host().openContacts());
            b.cellGroups.setOnClickListener(v -> host().go(R.id.nav_groups));
        }
        b.profilePosts.removeAllViews();
        b.profileEmpty.setVisibility(p.posts.isEmpty() ? View.VISIBLE : View.GONE);
        b.profileFirst.setVisibility(p.mine ? View.VISIBLE : View.GONE);
        for (ProfileRepository.Post entry : p.posts) {
            post(entry.body, false);
            post(vn.edu.course.studytalk.ui.feed.FeedTime.format(entry.createdAt,
                    getResources().getConfiguration().getLocales().get(0), java.time.ZoneId.systemDefault()), true);
        }
    }

    private void post(String value, boolean caption) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextAppearance(caption ? R.style.LoopCaption : R.style.LoopContent);
        if (!caption) text.setLineSpacing(0, 1.14f);
        text.setTextColor(requireContext().getColor(caption ? R.color.study_secondary : R.color.study_text));
        int gap = getResources().getDimensionPixelSize(R.dimen.study_space_small);
        text.setPadding(0, gap, 0, caption ? gap : 0);
        text.setTextIsSelectable(true);
        b.profilePosts.addView(text);
    }

    @Override public void onDestroyView() {
        b.getRoot().setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener) null);
        b = null;
        super.onDestroyView();
    }
}
