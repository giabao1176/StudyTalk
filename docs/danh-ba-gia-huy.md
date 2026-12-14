# Danh bạ thử nghiệm — Gia Huy

## Đã thực hiện

- Màn hình tìm tài khoản mẫu bằng số điện thoại, thêm vào danh sách và thông báo khi nhập sai, không tìm thấy hoặc thêm trùng.
- Dữ liệu mẫu: `0900000001`, `0900000002` và `0900000003`. Nhập một số, nhấn **Tìm kiếm**, sau đó nhấn **Thêm liên hệ**.
- `ContactsFragment` nhận thao tác và hiển thị; `ContactsViewModel` quản lý trạng thái; `ContactRepository` là hợp đồng truy cập dữ liệu; `SampleContactRepository` hiện cung cấp dữ liệu mẫu. Danh sách hiển thị bằng RecyclerView.
- Danh bạ hiện nằm trong bộ nhớ của ứng dụng, không phải cơ sở dữ liệu; sẽ mất khi tiến trình ứng dụng kết thúc. ViewModel giữ trạng thái khi đổi cấu hình thông thường, chẳng hạn xoay màn hình.
- Khi phiên đăng xuất, bị từ chối hoặc một phiên mới bắt đầu, dữ liệu danh bạ/hội thoại mẫu và hộp thoại đang mở được xóa để không hiển thị cho tài khoản khác. Khi chỉ mất mạng rồi khôi phục cùng phiên, dữ liệu mẫu được giữ. Đây là xử lý riêng cho prototype, chưa thay thế cơ chế cache thật theo tài khoản.
- Sau khi thêm liên hệ, nhấn vào liên hệ để tạo hoặc mở hội thoại cá nhân thử nghiệm. Nút **Hội thoại thử nghiệm** mở danh sách đã tạo bằng RecyclerView; chọn cùng một người nhiều lần không tạo bản trùng. Hộp thoại hiện chỉ xác nhận hội thoại mẫu, chưa phải màn hình gửi tin nhắn.

## Cần tiếp tục và phối hợp

1. Cùng nhóm thống nhất API, xác thực và định dạng số; kết nối tìm tài khoản và lưu danh bạ thực qua server/cơ sở dữ liệu đã chốt. Không sử dụng dữ liệu mẫu để chứng minh chức năng lưu thật.
2. Thay danh sách/hộp thoại hội thoại mẫu bằng luồng hội thoại thật; thống nhất ID, tài khoản, dữ liệu và kết nối tới màn hình chat của Hiếu Nhân. Không xem ID mẫu là ID server hay khẳng định gửi/nhận tin đã hoạt động.
3. Bổ sung trạng thái tải, lỗi mạng, kiểm thử tích hợp hai tài khoản, kiểm tra trên thiết bị và hoàn thiện giao diện theo thiết kế nhóm.

## Kiểm tra và ghi nhận hỗ trợ

Trong `android/`, chạy `gradlew.bat testDebugUnitTest assembleDebug`. Kiểm thử repository và chuyển phiên dùng dữ liệu giả, không kiểm tra mạng hay cơ sở dữ liệu thật. Phần mã và tài liệu ban đầu được tạo với sự hỗ trợ của Codex; Gia Huy cần đọc hiểu, kiểm tra và chịu trách nhiệm với nội dung trước khi mở PR.
