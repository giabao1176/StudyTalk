package vn.edu.course.studytalk.ui.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.course.studytalk.data.SampleScreenRepository;
import vn.edu.course.studytalk.databinding.FragmentPlaceholderBinding;

/** Màn hình minh họa, các bạn sẽ thay bằng giao diện và ViewModel riêng. */
public abstract class PlaceholderFragment extends Fragment {
    private FragmentPlaceholderBinding binding;
    protected abstract String screenKey();

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPlaceholderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ScreenViewModel model = new ViewModelProvider(this,
                new ScreenViewModel.Factory(new SampleScreenRepository(), screenKey()))
                .get(ScreenViewModel.class);
        model.getState().observe(getViewLifecycleOwner(), info -> {
            binding.screenTitle.setText(info.titleRes);
            binding.screenDescription.setText(info.descriptionRes);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
