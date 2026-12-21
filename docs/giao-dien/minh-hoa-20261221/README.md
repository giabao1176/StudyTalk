# Minh họa giao diện StudyTalk trên emulator

Các ảnh được chụp ngày 21/12/2026 từ bản Android debug trên **một emulator API 30**, kết nối backend SQLite thử riêng. Tên, tài khoản, bài, nhóm và nội dung trong ảnh đều là dữ liệu thử; không dùng thông tin đăng nhập, token hoặc database thật.

- [Danh sách hội thoại](hoi-thoai.png) và [chat riêng](chat-rieng.png): tin nhắn thử được tạo qua API, ảnh chứng minh ứng dụng hiển thị dữ liệu trên một emulator. Không dùng các ảnh này để kết luận hai thiết bị đã gửi nhận.
- [Chi tiết nhóm](nhom.png): hiển thị nhóm thử và quyền quản trị của tài khoản thử.
- [Bảng tin](bang-tin.png): hiển thị một câu hỏi do tài khoản thử khác tạo qua API.
- [Bảng tin trước và sau cập nhật](bang-tin-realtime.png): trên một emulator đang mở bảng tin, một tài khoản thử khác đăng bài qua HTTP; bài mới xuất hiện mà không bấm làm mới. Đây là kiểm thử một Android cộng API, không phải hai Android.
- [Trợ lý](tro-ly-mock.png): câu hỏi được nhập trên emulator; phản hồi có nhãn **MOCK/Simulation**, không phải phản hồi của nhà cung cấp AI thật.

Các ảnh là minh họa giao diện, không thay thế kiểm thử toàn bộ hành vi, phân quyền, điều kiện mạng hay khả năng tương thích. Xem [bảng tin](../../bang-tin-cong-dong.md) và [lộ trình](../../lo-trinh-hoan-thien.md) để biết kết quả kiểm thử và giới hạn.
