package vn.edu.course.studytalk.ui.profile;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.function.Consumer;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.common.GlassDialog;
import vn.edu.course.studytalk.ui.profile.ProfileRepository.Profile;

/** Common session-bound profile and photo operations. */
abstract class ProfileScreen extends Fragment {
    ProfileModel profiles;
    Profile profile;
    boolean busy;
    private int request;
    private BottomSheetDialog sheet;
    private boolean pickingCover;
    private Runnable retry;
    private final ActivityResultLauncher<PickVisualMediaRequest> picker = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), this::picked);

    ProfileScreen(int layout) { super(layout); }
    MainActivity host() { return (MainActivity) requireActivity(); }
    void close() { getParentFragmentManager().popBackStack(); }
    String subject() { return profiles.owner; }
    abstract void display(Profile value);

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        profiles = new ViewModelProvider(requireActivity()).get(ProfileModel.class);
        if (saved != null) pickingCover = saved.getBoolean("cover");
        View back = view.findViewById(R.id.go_back);
        if (back != null) back.setOnClickListener(v -> close());
        view.findViewById(R.id.profile_retry).setOnClickListener(v -> {
            if (!busy && retry != null) retry.run();
        });
    }

    void reload() {
        String id = subject();
        if (id == null) { error(R.string.profile_offline, this::reload); return; }
        perform(repo -> repo.read(id), value -> {
            profile = value;
            display(value);
        }, this::reload);
    }

    void changed(Profile value) {
        profile = value;
        profiles.invalidate(value.id, value.updatedAt);
        display(value);
    }

    void error(int message, Runnable again) {
        retry = again;
        TextView label = requireView().findViewById(R.id.profile_error);
        label.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) label.setText(message);
        requireView().findViewById(R.id.profile_retry).setVisibility(again == null ? View.GONE : View.VISIBLE);
    }

    void failed(int status, Runnable again) {
        error(status == 404 ? R.string.profile_not_available :
                status == 400 ? R.string.profile_invalid : R.string.profile_offline, again);
    }

    <T> void perform(ProfileModel.Job<T> job, Consumer<T> success, Runnable again) {
        int stamp = ++request;
        busy = true;
        error(0, null);
        View root = requireView();
        root.findViewById(R.id.profile_progress).setVisibility(View.VISIBLE);
        profiles.run(job, (result, code) -> {
            if (request != stamp || getView() != root) return;
            busy = false;
            root.findViewById(R.id.profile_progress).setVisibility(View.GONE);
            if (code == 0) success.accept(result);
            else failed(code, again);
        });
    }

    private void picked(Uri uri) {
        if (uri != null && isAdded() && profiles.owner != null) host().detail(CropFragment.create(uri, pickingCover));
    }

    private void option(LinearLayout box, int label, Runnable click) {
        TextView row = new TextView(requireContext());
        int dp = Math.round(getResources().getDisplayMetrics().density);
        row.setText(label);
        row.setTextSize(17);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinHeight(getResources().getDimensionPixelSize(R.dimen.study_touch));
        row.setPadding(dp * 22, dp * 9, dp * 22, dp * 9);
        row.setTextColor(requireContext().getColor(label == R.string.profile_remove ?
                R.color.study_error : R.color.study_text));
        row.setOnClickListener(v -> { sheet.dismiss(); click.run(); });
        box.addView(row);
    }

    void preview(boolean cover) {
        if (profile == null || busy) return;
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        sheet = dialog;
        ImageView picture = new ImageView(requireContext());
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setLayoutParams(new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        picture.setContentDescription(getString(cover ? R.string.profile_cover : R.string.profile_photo));
        picture.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(picture);
        dialog.show();
        View panel = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (panel != null) {
            panel.getLayoutParams().height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
            panel.requestLayout();
            dialog.getBehavior().setSkipCollapsed(true);
            dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        }
        picture.setTooltipText(getString(R.string.loop_close));
        profiles.bind(picture, profile.id, profile.displayName, cover ? "cover" : "avatar");
        vn.edu.course.studytalk.ui.common.StudyMotion.appear(picture);
    }

    void photos(boolean cover) {
        if (profile == null || busy) return;
        boolean present = cover ? profile.hasCover : profile.hasAvatar;
        if (!profile.mine && !present) return;
        sheet = new BottomSheetDialog(requireContext());
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        if (present) option(box, R.string.profile_preview, () -> preview(cover));
        if (profile.mine) {
            option(box, R.string.profile_choose, () -> {
                pickingCover = cover;
                picker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
            });
            if (present) option(box, R.string.profile_remove, () -> new GlassDialog(requireContext())
                    .setMessage(R.string.profile_delete).setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.profile_remove, (d, w) -> remove(cover)).show());
        }
        option(box, android.R.string.cancel, () -> {});
        sheet.setContentView(box);
        sheet.show();
    }

    private void remove(boolean cover) {
        perform(repo -> repo.image(cover, null), this::changed, () -> remove(cover));
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("cover", pickingCover);
    }

    @Override public void onDestroyView() {
        request++;
        busy = false;
        if (sheet != null) sheet.dismiss();
        sheet = null;
        retry = null;
        super.onDestroyView();
    }
}
