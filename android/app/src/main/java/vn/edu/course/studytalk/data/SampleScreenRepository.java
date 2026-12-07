package vn.edu.course.studytalk.data;

import vn.edu.course.studytalk.R;

/** Dữ liệu mẫu nằm trong ứng dụng, không gọi mạng và không lưu tài khoản. */
public final class SampleScreenRepository implements ScreenRepository {
    @Override
    public ScreenInfo getScreenInfo(String screen) {
        switch (screen) {
            case "account": return new ScreenInfo(R.string.nav_account, R.string.account_description);
            case "contacts": return new ScreenInfo(R.string.nav_contacts, R.string.contacts_description);
            case "chat": return new ScreenInfo(R.string.nav_chat, R.string.chat_description);
            case "groups": return new ScreenInfo(R.string.nav_groups, R.string.groups_description);
            default: throw new IllegalArgumentException("Unknown screen: " + screen);
        }
    }
}
