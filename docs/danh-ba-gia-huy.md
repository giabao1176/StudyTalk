# Danh bạ và Hội thoại riêng — Đặng Gia Huy

> Cập nhật 20/12/2026: Chat văn bản đã vào `main` qua PR #10. Danh bạ mở DIRECT thật và tự làm mới khi quay lại màn hình. Kiểm thử một máy ảo và client HTTP đạt; hai thiết bị Android đồng thời, Room Outbox bền vững và đa phương tiện vẫn chưa hoàn thành. Xem [dữ liệu demo](du-lieu-demo.md).

> Tiếp tục ngày 20/12/2026: giao diện danh bạ và danh sách hội thoại phân biệt trạng thái đang tải, mất mạng hoặc lỗi với danh sách trống; hạn chế mở trùng hộp thoại. Thử khởi động hai emulator API 30 chỉ đọc, nhưng máy thứ hai không lên online khi RAM trống còn dưới 1 GB, nên chưa thể xác nhận kiểm thử hai Android đồng thời.

> Ghi nhận lịch sử ngày 18/12/2026: nhánh `hieu-nhan` khi đó chưa tích hợp Chat vào `main`. Xem trạng thái mới hơn phía trên và [hướng dẫn tích hợp](tich-hop-contacts-chat.md).

## Đã thực hiện (dữ liệu thật kết nối Backend + Room)

- **Backend & SQLite**:
  - Bổ sung bảng `contacts` và `direct_conversations` trong `backend/database/contacts.sql`, nâng cấp tự động qua `backend/database/open.js` (có sao lưu `VACUUM INTO` trước khi tạo bảng mới trên database sẵn có).
  - Triển khai API trong `backend/routes/contacts.js` và `backend/services/contacts.js` dùng chung xác thực `Authorization: Bearer <JWT>` của Account:
    - `POST /api/contacts/lookup` (tìm theo số `^0[0-9]{9}$`, giới hạn 10 lượt/60 giây, ẩn chính mình).
    - `GET /api/contacts`, `POST /api/contacts`, `DELETE /api/contacts/{userId}` (quản lý danh bạ theo từng tài khoản).
    - `GET /api/conversations/direct`, `POST /api/conversations/direct` (tạo hoặc mở lại hội thoại `DIRECT` chống trùng hai chiều A↔B, dùng chung bảng `conversations` và `memberships`).
- **Android**:
  - Room phân vùng theo `accountId` trong `ContactsDatabase` (`SavedContact`, `DirectConversation`, `ContactsDao`).
  - `RoomContactsRepository` dùng Retrofit, OkHttp và `SessionStore` trên luồng nền, kiểm tra lại phiên sau từng phản hồi, khóa khi `401` và giữ cache theo tài khoản khi mất mạng.
  - `ContactsViewModel`, `ContactsFragment`, `ContactAdapter` và `ConversationListDialogFragment` theo giao diện Auralis, hỗ trợ tiếng Anh/tiếng Việt, trạng thái đang tải/lỗi/ngoại tuyến/hết phiên và xóa cache hiển thị ngay khi đăng xuất hoặc bị thu hồi phiên.

## Phần còn chờ tích hợp với nhóm

1. **Hoàn thiện kiểm tra tích hợp màn Chat của Hiếu Nhân**: `ContactsFragment` và `ConversationListDialogFragment` truyền `conversationId` thật (`DIRECT`) sang `ChatFragment` qua `GroupChatContract`. Chat văn bản đã tích hợp; tiếp tục kiểm tra hai thiết bị và các trường hợp mất mạng.
2. **Thống nhất hợp đồng mở rộng trong `docs/api-contract.md`**: Chờ Hải, Nam và Nhân review phần Danh bạ/`DIRECT` đã triển khai và chốt phần Chat/`messages`/`chat.*` cùng AI trong hội thoại.
3. **Kiểm thử giao diện hai máy ảo với backend thật**: Các file `SampleContactRepository` và `SampleConversationRepository` vẫn được giữ lại tạm để đối chiếu; cần chạy kiểm thử hai tài khoản thật trên thiết bị khi ghép cùng Chat.

## Kiểm tra và ghi nhận hỗ trợ

- Backend: trong `backend/`, chạy `npm.cmd test` (bao gồm `tests/contacts.test.js` và `tests/database.test.js`).
- Android: trong `android/`, chạy `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest` (gồm `RoomContactsRepositoryTest`, `ContactsViewModelTest`, `ContactsSessionTest`).
- Kiểm thử giao diện tùy chọn: chạy `node tools/verify-contacts.cjs emulator-5858 --disposable` trong `android/` sau khi cài APK debug và APK androidTest. **Lệnh xóa dữ liệu StudyTalk trên máy ảo được chỉ định**; chỉ dùng máy ảo thử riêng. Nó khởi động backend trên cổng 8080 với SQLite tạm và tạo hai tài khoản thử, nên cổng phải còn trống. Kịch bản kiểm tra tìm/thêm liên hệ, mở DIRECT, quay lại, đổi tài khoản và hai người dùng cùng một ID hội thoại. Ngày 18/12/2026 đã chạy đạt trên máy ảo API 30. Trên nhánh này Chat vẫn là placeholder; kịch bản mặc định không kiểm tra gửi tin.
- Sau khi ghép Chat thật, thêm `--chat` để thử hai tài khoản lần lượt gửi và nhận tin trên cùng một máy ảo; thêm `--realtime` để tài khoản Bob gửi qua HTTP trong khi Alice đang mở chat trên máy ảo, rồi kiểm tra tin xuất hiện không cần bấm làm mới. Bản ghép thử tách biệt giữa `gia-huy` và `hieu-nhan` đã chạy đạt cả hai kịch bản ngày 18/12/2026 sau khi bổ sung bản sửa kiểm tra lại phiên cho route gửi tin trong bản thử. Ngày 20/12, bản sửa phiên đã được áp dụng trên nhánh Nhân tại `901caac`; hai nhánh chưa ghép chính thức. Chưa kiểm thử hai thiết bị đồng thời.
- Tùy chọn `--two-devices emulator-5860` sau `--disposable` chuẩn bị kịch bản nhắn tin realtime giữa hai máy ảo Android (cả hai đều phải là máy thử riêng và đã cài hai APK). Hai máy đồng thời bị dừng giữa lượt thử ngày 18/12 do RAM trống dưới 1 GB; kịch bản đã biên dịch nhưng **chưa có kết quả đạt**. Chỉ dùng khi máy đủ RAM hoặc chuyển sang thử với hai thiết bị Android riêng.
- Đặng Gia Huy sử dụng AI hỗ trợ đối chiếu kiến trúc Account/Groups của nhóm, thiết kế schema/API Contacts & `DIRECT`, viết mã Android/Backend và bộ test đơn vị; cần đọc lại toàn bộ thay đổi và tự chạy kiểm tra trước khi review/merge.
