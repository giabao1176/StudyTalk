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
import vn.edu.course.studytalk.ui.assistant.AssistantFragment;
import vn.edu.course.studytalk.databinding.FragmentGroupsBinding;

public final class GroupListFragment extends Fragment {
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
        GroupListHeaderAdapter header = new GroupListHeaderAdapter(
                () -> GroupNameDialogFragment.newInstance(null).showNow(getChildFragmentManager(), "create_group"),
                () -> model.refresh(null),
                () -> getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .replace(R.id.groups_content, new AssistantFragment())
                        .addToBackStack(null).commit());
        // Restore the saved row only after LiveData has supplied the groups.
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        RecyclerView groupList = binding.getRoot();
        groupList.setLayoutManager(new LinearLayoutManager(requireContext()));
        // Room can emit the header and created row together. Avoid flashing stale empty states.
        groupList.setItemAnimator(null);
        groupList.setAdapter(new ConcatAdapter(header, adapter));
        model.groups().observe(getViewLifecycleOwner(), groups -> {
            header.update(model, groups.isEmpty());
            adapter.submitList(groups);
        });
        model.state().observe(getViewLifecycleOwner(), state ->
                header.update(model, model.groups().getValue() == null || model.groups().getValue().isEmpty()));
        model.refresh(null);
    }

    @Override public void onDestroyView() {
        ((RecyclerView) requireView()).setAdapter(null);
        super.onDestroyView();
    }
}
