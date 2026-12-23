# Loop 4.0 · Nhật ký cục bộ

- Đối chiếu GitHub, PR 17 và hai cây cục bộ. Chỉ đọc các ref, dùng bản bare độc lập ngoài hai dự án. Không sửa mã nền phụ thuộc WebRTC.
- Đã sao lưu trạng thái, diff binary, index, tệp xóa và 495 tệp gồm tệp chưa theo dõi tại `sao lưu riêng/Loop-4.0-20261223-072528`. Đã giải nén riêng và so SHA-256 từng tệp. Thư mục recovery không dùng để chạy ứng dụng.
- Đầu phiên, backend 84/84, build Android thành công, lint 0 lỗi và 52 cảnh báo. Bằng chứng trong `báo cáo cục bộ/Loop-4.0/20261223-072528`. Cổng 19044 chỉ phục vụ QA, SQLite mới từ create-demo-db.js, Mock AI. APK QA tạo dưới android/.gradle, thay 6 vị trí cấu hình để cách ly URL, khóa phiên, hai Room và lựa chọn theme. Không thay cấu hình debug gốc.
- Codex hỗ trợ đối chiếu, lập trình, kiểm thử và báo cáo nội bộ cho Nam. Không có PR tích hợp trong lượt này.

## 4.1 · 07:32

Đã sửa LoopDock.position, dispatchDraw và dừng chuyển động khi mất tiêu điểm. Chờ chạy lại build và đối chiếu ảnh.

## 4.2 · 07:34

Không thêm trạng thái không có căn cứ. Kiểm tra API gửi trùng, quyền và đồng bộ bên dưới.

## 4.3 · 07:34

Đã nối menu Sao chép cho tin chữ trong ChatAdapter, giữ nguyên tệp, mở phòng, retry và lịch sử.

## 4.4 · 07:35

Thêm Ôn nhanh với AI trong menu bài viết. Xem trước phần chữ, hủy hoặc mở nháp, không gửi tự động.

## 4.5 · 07:35

Nhóm có lối vào AI cá nhân. Hồ sơ dùng bút sửa cho lựa chọn ảnh, parallax bìa nhẹ theo cài đặt và mở rộng khung xem ảnh có sẵn.

## 4.6 · 07:41

Đã thêm nháp Ôn nhanh, thẻ, đánh dấu, bài Room mô phỏng, định dạng văn bản an toàn và hủy câu hỏi. Kiểm tra Android thực tế tiếp theo.

## 4.7 · 07:41

Đã kiểm tra tải audio và hợp đồng tệp, không thay mã ghi hay gửi.

## 4.8 · 07:41

Đã đối chiếu các tệp gọi thoại ở main. Thiếu nền WebRTC, giữ nguyên host, realtime, manifest và Gradle.

## Bàn giao cuối lượt · 23/12/2026

- Kiểm tra lại GitHub lúc 07:52:50, SHA và trạng thái Draft không đổi. Chưa ghép nhánh. Branch chính thức mới hơn nền UI. Đọc ARCHITECTURE.md và ACCEPTANCE.md trước khi tiếp tục.
- Bản cuối bổ sung đọc TXT qua OpenDocument, kiểm tra định dạng, không thay bản nháp khi tệp sai và không gửi trước khi người dùng bấm. Đã dùng tệp thử tải vào Downloads của A. Xem ảnh txt-*. Điểm mẫu Room trên A giữ qua cài -r. B có ảnh chữ B qua API thử.
- Build và lệnh đã chạy xem README.md trong `báo cáo cục bộ/Loop-4.0/20261223-072528`. 121/121 Android, 84/84 backend, lint 0 lỗi và 52 cảnh báo. Instrumentation và thông tin phiên có trong checks/devices.log. Có kết quả TC09 chưa đạt ở lần kiểm tra đầu và A tăng tỷ lệ khung trễ, cần xử lý tiếp.
- Hai máy thử đã có bản QA, cổng riêng 19044. Mã nguồn chuẩn nằm dưới StudyTalk-UI, không sửa bản sinh trong android/.gradle. Không gửi database, bí mật hoặc bản sao riêng. Mọi thay đổi hiện có trước phiên vẫn cần giữ. Không reset, không đổi nhánh.
- Điểm tiếp tục cho Nam và Huy là rà đối chiếu evidence/main.tsv và pr17.tsv, quyết định host, theme, quyền mở rộng và tích hợp gọi thoại theo quy trình của nhóm. Nhân kiểm tra riêng trễ khi tải bù. Đo lại trên máy thật hoặc thử nhiều lượt A/B xen kẽ với tải máy chủ ổn định. Ưu tiên tái hiện TC09 bằng ghi thời gian thay đổi GroupRealtime.State, WebSocket và truy vấn bù, không chép client khác vào Fragment.
- Lệnh kiểm tra lại trong android là `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest --offline --max-workers=3`. Từ backend dùng NODE_ENV=test và AI_PROVIDER=mock rồi `npm.cmd test`. Đọc điều kiện từng kịch bản runner trước khi gọi.

- Cập nhật 08 giờ · Android Studio đã nhập dự án con StudyTalk-UI/android. Đã thử logout từ Cài đặt, B → C → B, tách lịch sử và trả đúng tài khoản. Xem hồ sơ Loop 4.0, kiểm tra mới nhất ở cuối docs/loop-4/ACCEPTANCE.md.

- Đã xác nhận DIRECT gửi, nhận tự động hai chiều và đúng một bản lưu mỗi tin trên APK bàn giao. Cả hai máy về Bảng tin. Số tin hiện tại là 24, các phép đo dùng 22 tin trước khi trao đổi.

## 23/12/2026 · Scroll-20261223-081234

Đã đo chéo hai bản trên hai máy. Sửa ChatFragment.java và ChatLayoutCheck.java, giữ nguyên layout và các module dữ liệu. Đã kiểm tra cài lại bản QA, menu tin và ảnh đầu/cuối. Bằng chứng tại `báo cáo cục bộ/Loop-4.0/Scroll-20261223-081234/HIEU-NANG.md`.

- Study101A · 500 ms · 38,25% → 37,98% (-0,27 đpt), P95 61,95 → 59,70 ms.
- Study101B · 500 ms · 43,27% → 43,51% (+0,24 đpt), P95 61,96 → 59,51 ms.
- Study101A · 170 ms · 36,97% → 31,30% (-5,67 đpt), P95 59,94 → 56,84 ms.
- Study101B · 170 ms · 37,08% → 36,99% (-0,09 đpt), P95 58,98 → 58,44 ms.

Khi đảo chiều, RecyclerView giảm số lần tái chế và gắn lại dòng. Trên Study101A khi vuốt nhanh, cả hai bản cùng có 149 khung trễ, nhưng số khung ghi nhận tăng từ 403 lên 476. Tỉ lệ giảm 5,67 điểm phần trăm, P95 giảm 3,10 ms. Với vuốt thường trên A và cả hai tốc độ trên B, chênh lệch tỉ lệ dưới 0,3 điểm phần trăm, nhỏ hơn mức dao động giữa các lượt. Chưa có bằng chứng cuộn mượt hơn đồng đều. Mốc lịch sử 44% chịu ảnh hưởng lớn từ tỉ trọng khung sau 500 ms, không dùng làm đối chứng cho thay đổi này.

## Tích hợp trên thanh-nam · 23/12/2026

Đã tích hợp bản thử Loop với main 75cc666 trên nhánh cá nhân. Đã giữ 10 tài nguyên PNG và các probe cần để biên dịch kiểm thử nhóm. Ảnh, tài liệu và script chạy độc lập của giai đoạn 10.1 được giữ tại cây nguồn. Kiểm thử tích hợp mới nhất nằm ở cuối [ACCEPTANCE.md](ACCEPTANCE.md). Các mục nói chưa ghép WebRTC ở trên áp dụng cho bản thử trước tích hợp.
