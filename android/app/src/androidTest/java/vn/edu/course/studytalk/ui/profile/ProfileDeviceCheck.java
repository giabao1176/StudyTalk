package vn.edu.course.studytalk.ui.profile;

import android.content.Context;

/** Opt-in only, with an already signed-in account on a disposable backend. */
public final class ProfileDeviceCheck {
    private ProfileDeviceCheck() {}

    public static void rejectInvalidPhoto(Context context) throws Exception {
        ProfileRepository repository = new ProfileRepository(context);
        try {
            ProfileRepository.Profile before = repository.read("me");
            if (!before.mine) throw new AssertionError("Expected own profile");
            try {
                repository.image(false, new byte[]{0, 1, 2, 3});
                throw new AssertionError("Invalid JPEG accepted");
            } catch (ProfileRepository.Failure failure) {
                if (failure.code != 400) throw new AssertionError("Expected 400, got " + failure.code);
            }
            ProfileRepository.Profile after = repository.read("me");
            if (!before.id.equals(after.id) || before.hasAvatar != after.hasAvatar
                    || before.updatedAt != after.updatedAt) {
                throw new AssertionError("Profile changed after invalid JPEG");
            }
        } finally {
            repository.close();
        }
    }
}
