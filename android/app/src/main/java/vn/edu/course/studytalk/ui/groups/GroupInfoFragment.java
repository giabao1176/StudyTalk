package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.SampleGroup;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.EditResult;
import vn.edu.course.studytalk.databinding.FragmentGroupInfoBinding;

public final class GroupInfoFragment extends Fragment {
    static final String ARG_GROUP_ID = "group_id";
    private static final String STATE_TAB = "member_tab";
    private static final int ADD_TAB = 1;
    private FragmentGroupInfoBinding binding;
    private GroupsViewModel model;
    private int groupId;
    private GroupRosterAdapter members;
    private GroupRosterAdapter candidates;

    public GroupInfoFragment() {
        super(R.layout.fragment_group_info);
    }

    static GroupInfoFragment newInstance(int groupId) {
        GroupInfoFragment fragment = new GroupInfoFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_GROUP_ID, groupId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentGroupInfoBinding.bind(view);
        model = new ViewModelProvider(requireActivity()).get(GroupsViewModel.class);
        groupId = requireArguments().getInt(ARG_GROUP_ID);
        members = new GroupRosterAdapter(R.string.groups_remove, R.string.groups_remove_named,
                id -> RemoveGroupMemberDialogFragment.newInstance(groupId, id)
                        .showNow(getChildFragmentManager(), "remove_member"));
        candidates = new GroupRosterAdapter(R.string.groups_add, R.string.groups_add_named, this::addMember);
        binding.memberList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.backToGroups.setOnClickListener(button -> getParentFragmentManager().popBackStack());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        getParentFragmentManager().popBackStack();
                    }
                });
        binding.renameGroup.setOnClickListener(button -> RenameGroupDialogFragment.newInstance(groupId)
                .showNow(getChildFragmentManager(), "rename_group"));
        if (savedInstanceState != null) {
            binding.memberTabs.selectTab(binding.memberTabs.getTabAt(savedInstanceState.getInt(STATE_TAB)));
        }
        binding.memberTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                binding.memberQuery.clearFocus();
                InputMethodManager keyboard = requireContext().getSystemService(InputMethodManager.class);
                keyboard.hideSoftInputFromWindow(binding.memberQuery.getWindowToken(), 0);
                binding.memberQuery.setText("");
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        binding.memberQuery.addTextChangedListener((GroupTextWatcher) text -> render());
        model.getGroups().observe(getViewLifecycleOwner(), groups -> render());
    }

    private void render() {
        SampleGroup group = model.getGroup(groupId);
        binding.groupManagement.setVisibility(group == null ? View.GONE : View.VISIBLE);
        if (group == null) {
            binding.groupName.setText(R.string.groups_missing);
            return;
        }
        binding.groupName.setText(group.getName());
        int count = group.getMemberIds().size();
        binding.memberCount.setText(getResources().getQuantityString(R.plurals.groups_member_count, count, count));

        boolean adding = binding.memberTabs.getSelectedTabPosition() == ADD_TAB;
        List<Integer> source = group.getMemberIds();
        if (adding) {
            source = new ArrayList<>(model.getAvailableMemberIds());
            source.removeAll(group.getMemberIds());
        }
        String query = binding.memberQuery.getText().toString();
        List<Integer> visible = GroupMemberFilter.matching(source, query,
                id -> getString(R.string.groups_sample_learner, id));
        GroupRosterAdapter adapter = adding ? candidates : members;
        if (binding.memberList.getAdapter() != adapter) {
            binding.memberList.setAdapter(adapter);
        }
        adapter.submitList(visible);
        binding.emptyMembers.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        if (visible.isEmpty()) {
            int message = R.string.groups_no_matches;
            if (source.isEmpty()) {
                message = adding ? R.string.groups_all_added : R.string.groups_no_members;
            }
            binding.emptyMembers.setText(message);
        }
    }

    private void addMember(int memberId) {
        EditResult result = model.addMember(groupId, memberId);
        int message;
        switch (result) {
            case UPDATED:
                message = R.string.groups_member_added;
                break;
            case ALREADY_MEMBER:
                message = R.string.groups_already_member;
                break;
            case GROUP_NOT_FOUND:
                message = R.string.groups_missing;
                break;
            default:
                message = R.string.groups_error_unknown;
        }
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding != null) {
            outState.putInt(STATE_TAB, binding.memberTabs.getSelectedTabPosition());
        }
    }

    @Override
    public void onDestroyView() {
        binding.memberList.setAdapter(null);
        binding = null;
        members = null;
        candidates = null;
        super.onDestroyView();
    }
}
