# Phân công nhóm StudyTalk

Đây là phương án chia ban đầu theo thứ tự danh sách nhóm. Mỗi người làm giao diện, xử lý, phần API server liên quan, kiểm thử và tài liệu của phần mình; nhóm điều chỉnh khi biết thời gian và năng lực thực tế. Không coi 25% là kết quả đánh giá đóng góp.

Phần việc tiếp theo, phụ thuộc và tiêu chí kiểm thử của từng bạn: [Lộ trình hoàn thiện](lo-trinh-hoan-thien.md). Khối lượng cần được nhóm rà lại theo tình hình thực tế.

| Thành viên | MSSV | Nhánh cá nhân | Công việc ban đầu |
| --- | --- | --- | --- |
| Nguyễn Thanh Hải | 24162031 | `thanh-hai` | Tài khoản: đăng ký, đăng nhập, hồ sơ; API xác thực, quản lý phiên và kiểm thử. |
| Đặng Gia Huy | 23110101 | `gia-huy` | Danh bạ và hội thoại: tìm/thêm người theo số điện thoại, danh sách, tạo chat riêng và kiểm thử. |
| Nguyễn Hiếu Nhân | 24162083 | `hieu-nhan` | Màn chat: gửi/nhận văn bản, lịch sử, trạng thái gửi; API tin nhắn và kiểm thử. |
| Nguyễn Thành Nam | 23162061 | `thanh-nam` | Nhóm và trợ lý AI: tạo nhóm, thành viên, giao diện AI; API và kiểm thử. |

## Phần chung để cân bằng

- Hải phụ trách phần tài khoản của màn hình và API, đồng thời phối hợp chuẩn hóa phiên đăng nhập và kiểm thử đa ngôn ngữ.
- Huy đảm nhiệm màn hình danh bạ và hội thoại, đồng thời hỗ trợ tích hợp điều hướng và kiểm thử các màn hình.
- Khung mở ứng dụng và Trang chủ bảng tin cộng đồng: Huy phối hợp cả nhóm; Hải giữ phần đăng nhập/đăng ký và logic phiên. Huy hỗ trợ ảnh trang trí màn đăng nhập; Hải giữ logic tài khoản. Trò chuyện tiếp tục là tab riêng. Phân công mở rộng: Huy bảng tin và giao diện, Nhân trả lời/realtime, Nam chia sẻ AI, Hải phiên và an toàn nội dung; rà lại khối lượng cùng nhóm.
- Nhân làm luồng tin nhắn và giao diện chat. Nam cùng Nhân chia realtime và gửi lại khi mất mạng; Hải và Huy cùng hỗ trợ phần ảnh, âm thanh, tệp sau khi hoàn tất phần chính. Phân chia file và PR cụ thể trước khi bắt đầu để tránh ghi đè.
- Nam làm màn hình nhóm và AI; AI triển khai sau khi chat cốt lõi hoạt động. Cả nhóm cùng thống nhất thiết kế, API, back end, dữ liệu, kiểm thử tích hợp, báo cáo và demo.
- Bốn người cùng review, ghi tiến độ và tự commit đúng phần mình thực hiện. Đánh giá lại khối lượng theo tiến độ thực tế.

## Luồng nhánh

Mỗi người làm trên nhánh cá nhân đã chỉ định; thay đổi được đưa vào `main` bằng pull request. Khi bắt đầu việc mới hoặc sau khi `main` thay đổi, fetch và đồng bộ nhánh cá nhân. Không push trực tiếp vào `main`; không force-push nhánh của người khác. Xem [quy ước commit và PR](commit-pr.md).

Các nhánh mới tạo ban đầu có thể chưa có các tài liệu này cho đến khi PR chứa tài liệu được merge vào `main`; sau đó từng bạn đồng bộ từ `main`.
