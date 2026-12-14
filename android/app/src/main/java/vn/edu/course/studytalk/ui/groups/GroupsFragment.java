package vn.edu.course.studytalk.ui.groups;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.course.studytalk.ui.account.AccountViewModel;

import vn.edu.course.studytalk.R;

/** Keeps list/detail navigation inside the Groups tab. */
public final class GroupsFragment extends Fragment {
    public GroupsFragment() {
        super(R.layout.fragment_groups_host);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Fragment list = getChildFragmentManager().findFragmentById(R.id.groups_content);
        if (list != null) {
            GroupsViewModel model = GroupsViewModel.from(list);
            ViewModelProvider models = new ViewModelProvider(requireActivity());
            AccountViewModel account = models.get(AccountViewModel.class);
            account.sessionAvailable().observe(getViewLifecycleOwner(), available -> {
                if (!available) model.sessionEnded();
            });
            models.get(GroupRealtimeViewModel.class).state().observe(getViewLifecycleOwner(), model::realtime);
            model.state().observe(getViewLifecycleOwner(), status -> {
                if (status == GroupsViewModel.Status.EXPIRED) {
                    account.recheckSession();
                }
            });
        }
    }
}
