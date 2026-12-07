# Hợp đồng API - bản phác thảo

Chưa có server hay endpoint hoạt động. Nhóm cần thống nhất ngôn ngữ, framework, cơ sở dữ liệu và hợp đồng thật, rồi cập nhật tài liệu này.

- Account: đăng ký, đăng nhập, xem/sửa hồ sơ.
- Contacts: tìm người theo số điện thoại, thêm liên hệ, danh sách và tạo hội thoại riêng.
- Chat: lấy lịch sử, gửi tin, tải tệp và nhận sự kiện realtime.
- Groups/AI: tạo nhóm, quản lý thành viên, gửi câu hỏi đến trợ lý AI thông qua server.

Trước khi code phần phụ thuộc nhau, bổ sung phương thức/đường dẫn, xác thực, request/response mẫu, mã lỗi, giới hạn tệp và kiểm tra quyền. Thống nhất `conversationId`, `userId`, `clientMessageId`, thời gian và trạng thái gửi. Server kiểm tra quyền truy cập cho mỗi hội thoại.
