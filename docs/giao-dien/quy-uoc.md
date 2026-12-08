# Quy ước giao diện

## Đã có trong khung

Ứng dụng Android dùng XML/Views, Material 3, tài nguyên mặc định tiếng Anh và `values-vi`. Bốn tab hiện chỉ là màn hình mẫu. Theme hiện tại là điểm khởi đầu kỹ thuật, chưa phải thiết kế cuối.

## Nhóm cần thống nhất

| Thành phần | Quyết định cần ghi sau khi họp |
| --- | --- |
| Màu sắc | Màu chính, phụ, nền, chữ, lỗi và tương phản; khai báo chung trong theme/resources. |
| Chữ | Họ chữ và cỡ tiêu đề, nội dung, chú thích; dùng `sp`. |
| Khoảng cách | Dùng `dp`; có thể khởi đầu với 8dp và 16dp rồi thống nhất. |
| Nút và input | Kiểu nút chính/phụ, kích thước, bo góc; trạng thái lỗi, tắt, đang tải. |
| Điều hướng | Cách hiển thị tài khoản, danh bạ, hội thoại, nhóm, AI và nút quay lại. |
| Chat | Kiểu bong bóng gửi/nhận, thời gian, trạng thái gửi, ảnh/âm thanh/tệp. |
| Ngôn ngữ | Văn bản tiếng Việt và tiếng Anh; xác định đổi theo máy hay có cài đặt trong app. |
| Màn hình thích ứng | Màn hình nhỏ, xoay ngang, cỡ chữ lớn và chế độ tối nếu hỗ trợ. |

Nút biểu tượng có mô tả cho trình đọc màn hình; mục tiêu chạm ít nhất 48dp. Tài nguyên văn bản dùng `strings.xml`, không viết cứng vào giao diện. Mỗi màn hình cần có trạng thái rỗng, đang tải, lỗi và thành công khi phù hợp.

Ghi rõ quyết định được duyệt tại đây và cập nhật style/resources dùng chung trong PR; không tự chọn màu hoặc kiểu riêng cho từng màn hình.
