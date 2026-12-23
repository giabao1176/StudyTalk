package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.Collections;
import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.data.groups.GroupConversation;
import vn.edu.course.studytalk.data.groups.GroupMembership;
import vn.edu.course.studytalk.databinding.FragmentGroupInfoBinding;

public final class GroupInfoFragment extends Fragment {
    static final String ARG_GROUP_ID = GroupChatContract.CONVERSATION_ID;
    private FragmentGroupInfoBinding binding;
    private GroupsViewModel model;
    private String groupId;
    private GroupRosterAdapter members;

    public GroupInfoFragment() {
        super(R.layout.fragment_group_info);
    }

    static GroupInfoFragment newInstance(String id) {
        GroupInfoFragment fragment = new GroupInfoFragment();
        fragment.setArguments(GroupChatContract.arguments(id));
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentGroupInfoBinding.bind(view);
        GroupsInsets.apply(view);
        model = GroupsViewModel.from(this);
        groupId = requireArguments().getString(ARG_GROUP_ID);
        members = new GroupRosterAdapter(member ->
                RemoveGroupMemberDialogFragment.newInstance(groupId, member.userId)
                        .showNow(getChildFragmentManager(), "remove_member"));
        binding.memberList.setLayoutManager(new LinearLayoutManager(requireContext()));
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            androidx.recyclerview.widget.DefaultItemAnimator animator =
                    new androidx.recyclerview.widget.DefaultItemAnimator();
            animator.setSupportsChangeAnimations(false);
            animator.setAddDuration(180);
            animator.setRemoveDuration(150);
            animator.setMoveDuration(200);
            binding.memberList.setItemAnimator(animator);
        } else {
            binding.memberList.setItemAnimator(null);
        }
        binding.memberList.setAdapter(members);
        binding.backToGroups.setOnClickListener(button -> getParentFragmentManager().popBackStack());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        getParentFragmentManager().popBackStack();
                    }
                });
        binding.openGroupChat.setOnClickListener(button -> {
            ChatFragment chat = new ChatFragment();
            chat.setArguments(GroupChatContract.arguments(groupId));
            getParentFragmentManager().beginTransaction().replace(R.id.groups_content, chat)
                    .addToBackStack(null).commit();
        });
        binding.renameGroup.setOnClickListener(button -> GroupNameDialogFragment.newInstance(groupId)
                .showNow(getChildFragmentManager(), "rename_group"));
        binding.openAddMember.setOnClickListener(button -> {
            if (!model.canManage(groupId)) return;
            model.resetInvitation();
            AddGroupMemberDialogFragment.newInstance(groupId)
                    .showNow(getChildFragmentManager(), "add_member");
        });
        binding.retryGroups.setOnClickListener(button -> model.refresh(groupId));
        binding.memberQuery.addTextChangedListener((GroupTextWatcher) text -> render());
        model.groups().observe(getViewLifecycleOwner(), ignored -> render());
        model.members().observe(getViewLifecycleOwner(), ignored -> render());
        model.state().observe(getViewLifecycleOwner(), ignored -> render());
        model.refresh(groupId);
    }

    private void render() {
        GroupsViewModel.Status status = model.state().getValue();
        binding.retryGroups.setEnabled(model.signedIn() && !model.busy());
        binding.groupsStatus.setVisibility(status.message == 0 ? View.GONE : View.VISIBLE);
        if (status.message != 0) binding.groupsStatus.setText(status.message);
        GroupConversation group = model.find(groupId);
        boolean visible = group != null && status != GroupsViewModel.Status.REMOVED;
        binding.groupsProgress.setVisibility(model.busy() ? View.VISIBLE : View.GONE);
        binding.groupManagement.setVisibility(visible ? View.VISIBLE : View.GONE);
        binding.groupName.setText(visible ? group.name : "");
        if (!visible) {
            members.submitList(null);
            return;
        }
        binding.memberCount.setText(getResources().getQuantityString(
                R.plurals.groups_member_count, group.memberCount, group.memberCount));
        binding.renameGroup.setVisibility(group.canManage() ? View.VISIBLE : View.GONE);
        binding.openAddMember.setVisibility(group.canManage() ? View.VISIBLE : View.GONE);
        binding.openAddMember.setEnabled(model.canManage(groupId));
        binding.renameGroup.setEnabled(model.canManage(groupId));
        members.setCanManage(model.canManage(groupId));
        List<GroupMembership> roster = model.members().getValue();
        if (roster == null || (!roster.isEmpty() && !groupId.equals(roster.get(0).conversationId))) {
            roster = Collections.emptyList();
        }
        String query = binding.memberQuery.getText().toString();
        List<GroupMembership> results = GroupMemberFilter.matching(roster, query, member -> member.displayName);
        members.submitList(results);
        binding.emptyMembers.setVisibility(results.isEmpty() && !model.busy() ? View.VISIBLE : View.GONE);
        binding.emptyMembers.setText(roster.isEmpty() ? R.string.groups_no_cache : R.string.groups_no_matches);
    }

    @Override public void onDestroyView() {
        binding.memberList.setAdapter(null);
        binding = null;
        members = null;
        super.onDestroyView();
    }
}
