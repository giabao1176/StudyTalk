# Danh bạ thử nghiệm — Gia Huy

## Đã thực hiện

- Màn hình tìm tài khoản mẫu bằng số điện thoại, thêm vào danh sách và thông báo khi nhập sai, không tìm thấy hoặc thêm trùng.
- Dữ liệu mẫu: `0900000001`, `0900000002` và `0900000003`. Nhập một số, nhấn **Tìm kiếm**, sau đó nhấn **Thêm liên hệ**.
- `ContactsFragment` nhận thao tác và hiển thị; `ContactsViewModel` quản lý trạng thái; `ContactRepository` là hợp đồng truy cập dữ liệu; `SampleContactRepository` hiện cung cấp dữ liệu mẫu. Danh sách hiển thị bằng RecyclerView.
- Danh bạ hiện nằm trong bộ nhớ của ứng dụng, không phải cơ sở dữ liệu; sẽ mất khi tiến trình ứng dụng kết thúc. ViewModel giữ trạng thái khi đổi cấu hình thông thường, chẳng hạn xoay màn hình.

## Cần tiếp tục và phối hợp

1. Cùng nhóm thống nhất API, xác thực và định dạng số; kết nối tìm tài khoản và lưu danh bạ thực qua server/cơ sở dữ liệu đã chốt. Không sử dụng dữ liệu mẫu để chứng minh chức năng lưu thật.
2. Thiết kế danh sách hội thoại, tạo hoặc mở chat riêng và phối hợp với màn hình chat của Hiếu Nhân theo ID và hợp đồng nhóm thống nhất.
3. Bổ sung trạng thái tải, lỗi mạng, kiểm thử tích hợp hai tài khoản, kiểm tra trên thiết bị và hoàn thiện giao diện theo thiết kế nhóm.

## Kiểm tra và ghi nhận hỗ trợ

Trong `android/`, chạy `gradlew.bat testDebugUnitTest assembleDebug`. Kiểm thử repository dùng dữ liệu giả, không kiểm tra mạng hay cơ sở dữ liệu thật. Phần mã và tài liệu ban đầu được tạo với sự hỗ trợ của Codex; Gia Huy cần đọc hiểu, kiểm tra và chịu trách nhiệm với nội dung trước khi mở PR.
