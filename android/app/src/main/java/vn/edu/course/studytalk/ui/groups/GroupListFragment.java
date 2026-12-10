package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentGroupsBinding;

public final class GroupListFragment extends Fragment {
    public GroupListFragment() {
        super(R.layout.fragment_groups);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FragmentGroupsBinding binding = FragmentGroupsBinding.bind(view);
        // MainActivity replaces tab fragments. Keep the groups for this activity's session.
        GroupsViewModel model = new ViewModelProvider(requireActivity()).get(GroupsViewModel.class);
        GroupListAdapter adapter = new GroupListAdapter(groupId ->
                getParentFragmentManager().beginTransaction()
                        .setReorderingAllowed(true)
                        .replace(R.id.groups_content, GroupInfoFragment.newInstance(groupId))
                        .addToBackStack(null)
                        .commit());
        GroupListHeaderAdapter header = new GroupListHeaderAdapter(() -> {
            model.startDraft();
            new CreateGroupDialogFragment().showNow(getChildFragmentManager(), "create_group");
        });
        // Restore the saved row only after LiveData has supplied the groups.
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        RecyclerView groupList = binding.getRoot();
        groupList.setLayoutManager(new LinearLayoutManager(requireContext()));
        groupList.setAdapter(new ConcatAdapter(header, adapter));
        model.getGroups().observe(getViewLifecycleOwner(), groups -> {
            header.setEmpty(groups.isEmpty());
            adapter.submitList(groups);
        });
    }
}
