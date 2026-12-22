# Ngôn ngữ trong ứng dụng StudyTalk

StudyTalk dùng ngôn ngữ đang đặt trên Android. Ứng dụng không đặt lại ngôn ngữ riêng và chưa có nút đổi ngôn ngữ trong ứng dụng.

## Tài nguyên hiện có

- `android/app/src/main/res/values/` là bản tiếng Anh mặc định.
- `android/app/src/main/res/values-vi/` là bản tiếng Việt.
- Android tự chọn tài nguyên phù hợp theo ngôn ngữ hệ thống. Nếu thiết bị dùng ngôn ngữ khác, ứng dụng dùng bản tiếng Anh mặc định.
- Tên StudyTalk và các mã nội bộ không dịch.

## Khi thêm hoặc sửa nội dung giao diện

1. Đặt chữ hiển thị cho người dùng trong tài nguyên `strings.xml`, `account.xml`, `chat.xml`, `contacts.xml`, `feed.xml`, `groups_strings.xml`, `assistant_strings.xml` hoặc `call_strings.xml` tương ứng. Không viết trực tiếp câu tiếng Anh hay tiếng Việt trong Java hoặc XML layout.
2. Cập nhật cùng khóa trong cả `values/` và `values-vi/`. Giữ đúng thứ tự, số lượng biến định dạng như `%1$s` và `%1$d` ở hai bản.
3. Khi thêm ngôn ngữ khác, tạo thư mục tài nguyên theo mã ngôn ngữ Android và bổ sung bản dịch cho cùng các khóa đang hiển thị.
4. Chạy `node tools/verify-locales.cjs` từ thư mục `android` để rà tất cả khóa và biến định dạng. Sau đó chạy `gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :app:testDebugUnitTest`; bộ kiểm thử instrumentation cũng kiểm tra một nhóm chuỗi tiếng Anh và tiếng Việt.
5. Khi kiểm thử trên thiết bị, đặt ngôn ngữ Android sang tiếng Việt hoặc tiếng Anh rồi mở lại màn hình để xem chữ, nút, thông báo trợ năng và lỗi. Không thêm tùy chọn ngôn ngữ theo ứng dụng nếu yêu cầu vẫn là theo ngôn ngữ thiết bị.

## Phạm vi và giới hạn

Tiếng Anh là phương án dự phòng cho ngôn ngữ chưa có bản dịch. Việc dịch nội dung do người dùng nhập, nội dung bài đăng, tin nhắn, tên tài khoản, câu trả lời AI và tên tệp không thuộc tài nguyên giao diện; ứng dụng hiển thị các nội dung đó như người dùng đã viết.
