# Hạn chế và việc cần làm của StudyTalk

Mốc tham chiếu: `main` commit `5dbe475`, ngày 22/12/2026. Tài liệu này ghi nhận trạng thái và bằng chứng tại mốc trên; kiểm tra lại mã và kết quả mới trước khi kết luận. Phân công ban đầu xem [phan-cong.md](phan-cong.md); việc hỗ trợ không thay đổi người phụ trách hay suy ra mức đóng góp.

| Ưu tiên | Nội dung | Trạng thái và việc cần làm |
| --- | --- | --- |
| Cao | Tệp trong chat trên hai Android | Đã có mã chọn, gửi, tải và mở PNG, JPEG, WebP, PDF, TXT tối đa 4 MiB. Chưa hoàn tất thao tác thực tế trên hai Android: lần thử bị timeout ở đăng nhập trong môi trường thử; chưa xác định nguyên nhân. Xem [nhật ký](kiem-thu-tep-chat.md). Cần kiểm tra mạng, chạy hai tài khoản cùng backend, thử chọn/gửi/nhận/mở tệp thực tế và lưu ảnh đúng lần chạy. |
| Cao | Gửi lại tệp và tin nhắn | Có nút thử lại tệp sau lỗi tạm thời bằng cùng mã trong bộ nhớ màn hình; trạng thái không tồn tại sau khi rời phòng hoặc kết thúc tiến trình. Nhánh `gia-huy` đang bổ sung lớp Room và kho tệp riêng theo tài khoản cho hàng đợi, nhưng chưa nối giao diện và bộ gửi nền; chưa có gửi lại bền vững hoàn chỉnh. Cần nối luồng gửi, xử lý tệp mồ côi và kiểm thử mất mạng, đóng app, đổi tài khoản, thu hồi quyền. |
| Cao | Trạng thái đọc | Nhánh `gia-huy` có mốc đọc theo thành viên, số chưa đọc, realtime và giao diện. Backend đã kiểm thử phân quyền, mốc chỉ tiến, restart và xóa thành viên; Android build, lint và unit test thành công. Cần thử giao diện, cuộn, mất mạng và hai thiết bị. Chưa có hàng đợi mốc đọc bền vững; xem [hợp đồng](api-contract.md). |
| Cao | Đổi mật khẩu | Nhánh `gia-huy` đã bổ sung giao diện và API kiểm tra mật khẩu hiện tại, thay mật khẩu và thu hồi các phiên khác. Kiểm thử API thành công; build Android thành công. Chưa kiểm tra thao tác Android, hai thiết bị hay restart. Không có khôi phục mật khẩu hoặc OTP; giới hạn thử sai dùng bộ nhớ tiến trình. Chỉ có trên `main` sau khi PR được merge. |
| Cao | Gọi thoại cá nhân và nhóm | Đã có màn hình và WebRTC, kiểm thử 2 và 4 máy ảo ghi nhận RTP; nhận/từ chối lời mời, cấp/từ chối micro và nút loa đã qua kiểm tra. Chưa xác nhận lời nói nghe rõ, TURN hoặc mạng khác nhau. Gọi chỉ hoạt động khi màn hình cuộc gọi đang mở; xem [goi-thoai.md](goi-thoai.md). |
| Trung bình | Âm thanh trong chat | Chưa có luồng gửi, nhận và phát âm thanh hoàn chỉnh; cần thiết kế lưu trữ, quyền và kiểm thử thiết bị. |
| Trung bình | Nhóm và trợ lý | Cần tiếp tục kiểm thử nhóm trên hai thiết bị và các quyền thành viên. Kiểm thử trợ lý mock không chứng minh đã gọi nhà cung cấp AI thật. |
| Trung bình | Giao diện và dữ liệu | Tiếp tục kiểm tra xoay màn hình, nhiều cỡ màn hình, đổi tài khoản, ngắt mạng, phân trang và quyền truy cập từng luồng. Dữ liệu Room là cục bộ; các thiết bị chỉ chia sẻ dữ liệu khi cùng kết nối backend chung, Git không đồng bộ dữ liệu sống. |
| Trước khi nộp | Báo cáo và minh chứng | [Báo cáo Word](bao-cao/Bao_cao_StudyTalk.docx) đã cập nhật thông tin trường và môn học. Chưa có ảnh thực tế thành công cho luồng tệp chat hai Android; không dùng ảnh bảng tin hoặc ảnh lỗi để thay thế. Chữ ký và nhận xét giảng viên để giảng viên điền. |

Kiểm thử backend tại mốc này: `npm.cmd test` đạt 81/81; kết quả API không thay thế kiểm thử thao tác thật trên Android. Không đưa dữ liệu cá nhân, token, mật khẩu hoặc tệp SQLite vào Git. Cập nhật tài liệu này cùng mã và bằng chứng sau mỗi thay đổi.
