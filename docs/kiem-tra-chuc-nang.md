# Rà soát chức năng StudyTalk

Mốc kiểm tra 22/12/2026, mã nhánh `gia-huy` sau phần nền tín hiệu gọi thoại. Đây là kết quả đọc mã và kiểm thử được nêu riêng; không đồng nghĩa mọi chức năng đã được nghiệm thu.

| Nội dung | Kết quả rà soát | Việc còn lại |
| --- | --- | --- |
| Gọi thoại | Android và server có mã gọi thoại tối đa bốn người; thử nghiệm hai và bốn máy ảo ghi nhận RTP. Hai máy ảo kiểm tra nhận/từ chối lời mời, cấp/từ chối quyền micro và đổi tuyến loa. | Chưa xác nhận lời nói nghe rõ, TURN, mạng khác nhau hoặc gọi nền. Xem [goi-thoai.md](goi-thoai.md). |
| Dữ liệu mẫu Android | Các lớp `SampleContactRepository`, `SampleConversationRepository` và `PlaceholderFragment` vẫn có trong source. Lần tìm tham chiếu tại `src/main/java` không thấy chúng được nối vào các màn hình chính; `PlaceholderFragment` chỉ tham chiếu lớp dữ liệu mẫu của chính nó. | Không kết luận mọi màn hình không có dữ liệu mẫu chỉ từ tìm kiếm tên lớp; cần kiểm tra luồng thực tế. Không tự xóa mã cũ khi chưa rà test và phần việc khác. |
| Trợ lý AI | `MockAiProvider` chỉ được chọn khi `AI_PROVIDER=mock` và `NODE_ENV=test`; cấu hình mẫu mặc định tắt AI. Android có nhãn phân biệt câu trả lời mô phỏng. | Muốn dùng nhà cung cấp thật cần cấu hình riêng và xác nhận chi phí; không đưa khóa vào Git. Không coi bài kiểm thử mock là cuộc gọi AI thật. |
| Tệp chat | Có mã chọn, gửi và mở các định dạng được hỗ trợ. | Chưa có minh chứng thành công trên hai Android; xem [kiem-thu-tep-chat.md](kiem-thu-tep-chat.md). |
| Đổi mật khẩu | Nhánh `gia-huy` có giao diện và API; backend test 92/92 và Android build, lint, unit test thành công. | Cần thử giao diện, hai thiết bị và restart; chưa có khôi phục mật khẩu hay OTP. |
| Trạng thái đọc | Nhánh `gia-huy` có API mốc đọc, số chưa đọc và giao diện; backend test 95/95, Android build, lint và unit test thành công. | Cần thử giao diện và đồng bộ hai thiết bị, mất mạng, cuộn và restart; chưa có hàng đợi mốc đọc bền vững. |
| Tin chờ và âm thanh chat | Các hạn chế đã được ghi nhận. | Cần triển khai và kiểm thử theo [han-che-va-viec-can-lam.md](han-che-va-viec-can-lam.md); không đồng nhất âm thanh chat với gọi thoại. |

Kiểm thử backend sau khi thêm tín hiệu: `npm.cmd test` đạt 90/90. Các bài kiểm thử này không xác nhận gọi nghe được hay thay thế kiểm thử hai thiết bị. Không sử dụng dữ liệu thật hoặc khóa từ máy cá nhân làm dữ liệu kiểm thử.
