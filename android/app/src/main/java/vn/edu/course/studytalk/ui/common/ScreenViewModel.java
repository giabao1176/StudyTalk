package vn.edu.course.studytalk.ui.common;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.course.studytalk.data.ScreenInfo;
import vn.edu.course.studytalk.data.ScreenRepository;

/** Giữ trạng thái màn hình; Fragment quan sát thay vì tự tìm dữ liệu. */
public final class ScreenViewModel extends ViewModel {
    private final MutableLiveData<ScreenInfo> state = new MutableLiveData<>();

    public ScreenViewModel(ScreenRepository repository, String screen) {
        state.setValue(repository.getScreenInfo(screen));
    }

    public LiveData<ScreenInfo> getState() { return state; }

    public static final class Factory implements ViewModelProvider.Factory {
        private final ScreenRepository repository;
        private final String screen;

        public Factory(ScreenRepository repository, String screen) {
            this.repository = repository;
            this.screen = screen;
        }

        @NonNull @Override
        public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
            if (modelClass.isAssignableFrom(ScreenViewModel.class)) {
                return modelClass.cast(new ScreenViewModel(repository, screen));
            }
            throw new IllegalArgumentException("Unknown ViewModel: " + modelClass);
        }
    }
}
