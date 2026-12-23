package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.R;

import vn.edu.course.studytalk.databinding.FragmentGroupsBinding;

public final class GroupListFragment extends Fragment {
    private String query = "";
    public GroupListFragment() {
        super(R.layout.fragment_groups);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GroupsInsets.apply(view);
        FragmentGroupsBinding binding = FragmentGroupsBinding.bind(view);
        GroupsViewModel model = GroupsViewModel.from(this);
        GroupListAdapter adapter = new GroupListAdapter(groupId ->
                getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .replace(R.id.groups_content, GroupInfoFragment.newInstance(groupId))
                        .addToBackStack(null)
                        .commit());
        if (savedInstanceState != null) query = savedInstanceState.getString("filter", query);
        GroupListHeaderAdapter header = new GroupListHeaderAdapter(
                () -> GroupNameDialogFragment.newInstance(null).showNow(getChildFragmentManager(), "create_group"),
                () -> model.refresh(null),
                () -> ((vn.edu.course.studytalk.ui.MainActivity) requireActivity()).go(R.id.nav_ai),
                text -> {
                    query = text;
                    if (model.groups().getValue() != null)
                        adapter.submitList(GroupMemberFilter.matching(model.groups().getValue(), query, group -> group.name));
                });
        header.filter(query);
        // Restore the saved row only after LiveData has supplied the groups.
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        RecyclerView groupList = binding.groupList;
        binding.getRoot().setColorSchemeResources(R.color.study_primary);
        binding.getRoot().setProgressBackgroundColorSchemeResource(R.color.study_card);
        binding.getRoot().setOnRefreshListener(() -> model.refresh(null));
        androidx.core.view.ViewCompat.addAccessibilityAction(groupList, getString(R.string.groups_refresh),
                (target, args) -> {
                    if (model.busy() || !model.signedIn()) return false;
                    model.refresh(null);
                    return true;
                });
        groupList.setLayoutManager(new LinearLayoutManager(requireContext()));
        // Room can emit the header and created row together. Avoid flashing stale empty states.
        groupList.setItemAnimator(null);
        groupList.setAdapter(new ConcatAdapter(header, adapter));
        model.groups().observe(getViewLifecycleOwner(), groups -> {
            header.update(model, groups.isEmpty());
            adapter.submitList(GroupMemberFilter.matching(groups, query, group -> group.name));
        });
        model.state().observe(getViewLifecycleOwner(), state -> {
            if (state != GroupsViewModel.Status.LOADING) binding.getRoot().setRefreshing(false);
            header.update(model, model.groups().getValue() == null || model.groups().getValue().isEmpty());
        });
        model.refresh(null);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("filter", query);
    }

    @Override public void onDestroyView() {
        ((RecyclerView) requireView().findViewById(R.id.group_list)).setAdapter(null);
        super.onDestroyView();
    }
}
