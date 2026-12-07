package vn.edu.course.studytalk.data;

import androidx.annotation.StringRes;

/** Thông tin hiển thị cho màn hình khung, chưa phải dữ liệu từ máy chủ. */
public final class ScreenInfo {
    @StringRes public final int titleRes;
    @StringRes public final int descriptionRes;

    public ScreenInfo(@StringRes int titleRes, @StringRes int descriptionRes) {
        this.titleRes = titleRes;
        this.descriptionRes = descriptionRes;
    }
}
