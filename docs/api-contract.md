# Hợp đồng API - bản phác thảo

Server tài khoản thử nghiệm đã có các endpoint đăng ký, đăng nhập, hồ sơ và đăng xuất; xem [hướng dẫn account](account-hai.md) để biết hợp đồng hiện tại và cách chạy. Các API tính năng còn lại và việc tích hợp thành backend chung vẫn cần nhóm thống nhất; không xem danh sách dưới đây là endpoint đã triển khai.

- Account: đăng ký, đăng nhập, xem/sửa hồ sơ.
- Contacts: tìm người theo số điện thoại, thêm liên hệ, danh sách và tạo hội thoại riêng.
- Chat: lấy lịch sử, gửi tin, tải tệp và nhận sự kiện realtime.
- Groups/AI: tạo nhóm, quản lý thành viên, gửi câu hỏi đến trợ lý AI thông qua server.

Trước khi code phần phụ thuộc nhau, bổ sung phương thức/đường dẫn, xác thực, request/response mẫu, mã lỗi, giới hạn tệp và kiểm tra quyền. Thống nhất `conversationId`, `userId`, `clientMessageId`, thời gian và trạng thái gửi. Server kiểm tra quyền truy cập cho mỗi hội thoại.
