# Đối chiếu Course Catalog và các thành phần Android

Mốc kiểm tra ngày 22/12/2026: đối chiếu mã từ `ef0798d` trên `main`. Tài liệu so sánh khái niệm và mã đã dùng, không yêu cầu sao chép nguyên ứng dụng khóa học của giảng viên. Trạng thái có thể thay đổi khi các nhánh được cập nhật.

| Nội dung | Trong ví dụ Course Catalog | StudyTalk tại mốc kiểm tra |
| --- | --- | --- |
| Room và SQLite | Lưu danh sách khóa học trên thiết bị bằng Entity, DAO và Database. | Đã dùng Room cho dữ liệu đệm danh bạ, hội thoại riêng, nhóm và thành viên. Máy chủ dùng SQLite riêng làm nguồn dữ liệu chung cho các thiết bị cùng kết nối. Room không tự đồng bộ giữa máy. |
| LiveData và ViewModel | Quan sát danh sách và chi tiết khóa học theo vòng đời. | Đã dùng ViewModel và LiveData ở danh bạ, nhóm và các trạng thái màn hình; ví dụ `ContactsDao` trả LiveData theo tài khoản. |
| Điều hướng | Navigation Graph, NavHostFragment và Safe Args truyền `courseId`. | Dùng một `MainActivity`, `FragmentManager` và Bundle để mở màn hình, truyền mã hội thoại. Chưa tích hợp Navigation Graph hoặc Safe Args. |
| RecyclerView và View Binding | Hiển thị danh sách và truy cập các thành phần XML. | Đã dùng RecyclerView và View Binding tại nhiều màn hình. Kiểm tra từng màn hình để biết adapter và cách cập nhật cụ thể. |
| Dữ liệu JSON và Glide | Nạp `courses.json` vào Room; Glide tải hình minh họa. | Không có dữ liệu khóa học của ví dụ và không khai báo Glide. Bộ dữ liệu demo StudyTalk được tạo ở backend; không xem việc đó là nạp `courses.json` vào Room. |
| Intent | ACTION_SEND để chia sẻ thông tin khóa học. | Có ACTION_VIEW để mở PDF hoặc TXT của bảng tin bằng ứng dụng khác. Không tìm thấy ACTION_SEND tương đương ví dụ trong mã nguồn chính. |

## Thành phần Android hiện có

- **Activity và Fragment:** `MainActivity` là Activity chính; các chức năng sử dụng Fragment.
- **ContentProvider:** manifest chính khai báo `androidx.core.content.FileProvider` của thư viện để cấp quyền đọc tệp bảng tin tạm thời cho ứng dụng được chọn. Đây là provider do thư viện cung cấp, không phải provider tự viết để công khai cơ sở dữ liệu.
- **BroadcastReceiver và Service:** không tìm thấy lớp hoặc khai báo do ứng dụng tự viết trong mã và manifest chính. Manifest gộp debug có `androidx.profileinstaller.ProfileInstallReceiver` và `androidx.room.MultiInstanceInvalidationService` từ thư viện. Không mô tả chúng như receiver hay service thông báo tin nhắn do nhóm triển khai.
- **Tác vụ nền:** có Executor để xử lý dữ liệu và mạng; chưa khai báo WorkManager. Chưa có bằng chứng chức năng thông báo nền khi ứng dụng đóng.

## Việc còn thiếu theo chức năng

Chat hiện hỗ trợ văn bản; tệp/ảnh/âm thanh trong chat, trạng thái đã đọc và hàng đợi gửi bền vững chưa hoàn tất. Tệp ảnh, PDF và TXT ở bảng tin là một luồng riêng. Đổi mật khẩu và nhiều tình huống phiên của tài khoản còn trong lộ trình. Chức năng nhóm, trợ lý và quyền cần tiếp tục kiểm thử trên các thiết bị và điều kiện mạng khác nhau. Phản hồi trợ lý mock không chứng minh nhà cung cấp AI thật hoạt động.

Nhóm không cần thêm một BroadcastReceiver hoặc Service chỉ để có đủ tên thành phần. Chỉ bổ sung khi có chức năng thực sự cần và sau khi thống nhất vòng đời, quyền, dữ liệu và kiểm thử. Xem [lộ trình](lo-trinh-hoan-thien.md), [hợp đồng API](api-contract.md), và [quy ước dữ liệu](quy-uoc-co-so-du-lieu.md) trước khi thay đổi hệ thống.
