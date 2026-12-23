# Loop 4.0 · Nghiệm thu

Kết quả của phiên ngày 23/12/2026. PASS chỉ cho ca đã chạy, FAIL cho hành vi sai, BLOCKED khi thiếu nền hoặc thỏa thuận, NOT RUN khi chưa chạy, NOT APPLICABLE ngoài phạm vi. Không lấy báo cáo cũ thay kết quả mới.

| Mốc | Phạm vi | Trạng thái ban đầu |
|---|---|---|
| 4.1 | Năm tab, Dock, Back, bàn phím và chuyển động | NOT RUN |
| 4.2 | Nhắn tin, đọc và hàng đợi | BLOCKED đối với mốc đọc và Outbox PR 17 |
| 4.3 | Thao tác tin và cuộc trò chuyện | NOT RUN cho luồng hiện có |
| 4.4 | Bảng tin, chia sẻ, tệp và quyền | NOT RUN |
| 4.5 | Nhóm, hồ sơ, quyền | NOT RUN |
| 4.6 | Giải thích, tóm tắt, ôn tập, lưu và chia sẻ | NOT RUN |
| 4.7 | Ghi và gửi thoại | BLOCKED do hợp đồng |
| 4.8 | Gọi thoại, video | BLOCKED do thiếu nền |

## 4.1 · 07:32

PASS ảnh đầu phiên đăng nhập và bảng tin sáng, tối. NOT RUN hình sau, Back và số đo ở thời điểm bắt đầu mốc.

## 4.2 · 07:34

BLOCKED mốc đọc, badge, ACK thiết bị, đang nhập, online và Outbox bền vững. Không tự thêm worker.

## 4.3 · 07:34

Chờ thử bấm và nhấn giữ văn bản. BLOCKED phản hồi có trích dẫn, cảm xúc, ghim, thu hồi, lưu trữ, tắt thông báo và nền riêng cần thống nhất quyền, đồng bộ, thông báo thật và cài đặt theo phòng.

## 4.4 · 07:35

PASS API từ chối mảng tệp. Feed chỉ có QUESTION, AI_SHARE và một attachment tối đa 4 MiB. BLOCKED thêm DOCUMENT, album, lưu, thích và cảm xúc khi chưa có hợp đồng của Huy. Chờ kiểm tra nháp trên máy.

## 4.5 · 07:35

Giữ vai trò, số thành viên và hồ sơ từ backend. Chưa có hợp đồng danh sách 3 ảnh, lịch, bình chọn, mời QR, bảng lưu, vòng quyền trạng thái hay huy hiệu. Kiểm tra quyền thật riêng ở bước cuối.

## 4.6 · 07:41

PASS phía API cho ba chế độ mock, phân tách lịch sử A/B/C. Không có streaming. Chưa hỗ trợ đọc hình, TXT, PDF, lịch sử nhóm, tóm tắt đoạn chat. Không gửi tự động.

## 4.7 · 07:41

PASS tệp audio mẫu bị từ chối HTTP 400. BLOCKED ghi, nghe, khóa, tua, tốc độ, retry âm thanh. Không ghi âm thực.

## 4.8 · 07:41

BLOCKED gọi DIRECT, GROUP, signaling, RTP, nghe và hình. Không dùng mic, webcam hay TURN. Không coi kiểm thử của nhánh khác là kết quả của bản thử.

## Kết quả theo ca và bằng chứng

Các đường dẫn bên dưới tính từ thư mục đánh giá 20261223-072528. Ảnh A sáng, B tối. Các bài kiểm tra API, unit test và chạy giao diện là các loại bằng chứng riêng.

| Ca | Kết quả | Bằng chứng và giới hạn |
|---|---|---|
| 4.1 · Mở năm tab, nhãn và Back | PASS | before và after có feed, chat, ai, groups, account. Trên hai máy Back từ AI về Feed. Thanh chọn không phủ nhãn. |
| 4.1 · TC18 | PASS | Ảnh giao diện Activity sáng trên A và tối trên B. Thanh trạng thái có chữ đen trên nền sáng và chữ trắng trên nền tối. Xem thêm ảnh small-ai và landscape-ime. Không kết luận cho mọi thiết bị. |
| 4.1 · 320dp, xoay, chữ lớn, IME | PASS | A 150% tiếng Việt và B 130% tiếng Anh, cả hai dùng điều hướng cử chỉ. Hiện nút gửi kể cả ngang. Card có thể cuộn. Đã trả lại locale, xoay, kích thước và font cũ. |
| 4.1 · TalkBack thực, cảm nhận rung, tải dài, lỗi ảnh, autofill | NOT RUN | Kiểm tra mô tả từ XML và UI Automator không thay cho nghe TalkBack. Chưa làm skeleton, shimmer hoặc đo độ trễ mạng nhân tạo. |
| 4.2 · TC07 | PASS | A đổi tên nhóm thành Lab2026 khi B ở Chat. B tự cập nhật, không làm mới trong lượt quan sát. after/TC07-rename-A.png và TC07-auto-B.png. Không kết luận ổn định dài hạn. |
| 4.2 · TC09 | FAIL | A gửi Lab1–Lab4 khi B thật sự không kết nối được cổng QA. Ảnh TC09-online-B lúc 07:42:10 còn báo tạm dừng, chưa có tin mới. TC09-late-B lúc 07:42:27 đã đủ bốn tin, không nhấn tải lại. Đó là khoảng quan sát, không phải thời gian chính xác lúc đồng bộ. Giữ FAIL cho lần kiểm tra đầu. Chưa đo khoảng trống dài hơn một trang trên hai máy. |
| 4.2 · TC15 | PASS | Chỉ trong SQLite QA, cho exp của B về quá khứ khi chat đang mở và thu hồi dòng phiên của C khi danh sách nhóm đang hiện. Đều ẩn dữ liệu, trở về đăng nhập. Đăng nhập B → C → B thấy lịch sử tách biệt. Không chờ JWT tự hết hạn. Xem TC15-*.png. |
| 4.2 · Mã trùng và người ngoài | PASS | checks/api.json, hai lần gửi cùng clientMessageId chỉ có một dòng. C đọc DIRECT của A–B nhận 404. Không coi đây là thử mất ACK vật lý. |
| 4.2 · Đã nhận, mốc đọc, số chưa đọc, Outbox | BLOCKED | Thiếu phần H và thiếu thỏa thuận ACK, TTL đang nhập, nhiều thiết bị cùng tài khoản. Không thêm badge giả. |
| 4.3 · Danh bạ → DIRECT, Hồ sơ → DIRECT, Back | PASS | checks/devices.log trên hai máy. Chạm tên đi qua hồ sơ, hàng liên hệ mở trực tiếp. |
| 4.3 · Sao chép tin | PASS | after/copy-menu-A.png khi chạm và copy-menu-B.png khi giữ. Chỉ kiểm tra mở menu, chưa thay clipboard người dùng. |
| 4.3 · Tin dài và cuộn | PASS | Runner chat-layout trên A/B kiểm tra 120 dòng, phân ngày, nhóm người gửi và cuộn. Đo DIRECT riêng trong HIEU-NANG.md. |
| 4.3 · Trả lời, ghim, thu hồi, lưu trữ, tắt thông báo, nền riêng và đếm tin mới khi đang đọc | BLOCKED | Cần chốt chính sách, hợp đồng và hợp nhất phần Chat liên quan trước. |
| 4.4 · Chia sẻ AI → nháp → xác nhận | PASS | Hủy không tăng số bài. Lần tiếp theo xác nhận thêm đúng một bài và thấy lại trên A và B. Ảnh share-draft, share-confirm, share-post và feed-final. |
| 4.4 · Tệp, bình luận, xóa và quyền bài | PASS | Phạm vi backend/tests, xem backend-final.log. Không coi là kiểm thử trọn vẹn UI hai thiết bị. |
| 4.4 · Album và loại bài mới | BLOCKED | Hợp đồng chỉ chấp nhận một attachment. Mảng tệp bị từ chối HTTP 400. Chưa triển khai Đã lưu, cảm xúc hoặc đếm lượt thích. |
| 4.5 · Trùng tên, phân vai và Back | PASS | Hai nhóm Lab2026 có 4 và 2 thành viên, hai UUID riêng và tin cuối riêng. Đối chiếu checks/twin-rooms.json, after/twin-0-B.png và twin-1-B.png với SQLite QA. |
| 4.5 · Nhóm → AI cá nhân | PASS | Mở từ đầu danh sách trên A và B, Back về Feed, không gửi nội dung nhóm. |
| 4.5 · Mở avatar và menu ảnh | PASS | Ảnh chữ B mẫu gửi qua API trong DB QA, mở toàn màn hình và quay về, bút sửa mở menu thư viện. after/avatar*. Không thử cắt ảnh liên thiết bị trong lượt này. |
| 4.5 · Quyền hồ sơ và ảnh | PASS | Backend test quyền chủ, riêng tư, hình ảnh và thu hồi. Album, QR, trạng thái theo phạm vi và lịch, bình chọn chưa có thỏa thuận. |
| 4.6 · Ôn nhanh từ bài Room | PASS | A hủy ở preview, thử lại đúng bài, không kèm file, nhấn Gửi thêm đúng một dòng AI. Thẻ lật, cần ôn, yêu thích, chọn A–C–B, giải thích, điểm 3/3, làm lại, lịch sử và mở lại. Xem review-*, flipped, quiz*, explanation*, score, library và reopen. |
| 4.6 · TXT thật | PASS | Dùng trình chọn Android với tệp LoopRoom trong evidence. Không tăng lịch sử trước khi nhấn gửi. Chỉ chuyển chữ cho mock. Xem txt-notice, txt-draft và txt-mock. |
| 4.6 · Markdown và hủy | PASS | Unit test danh sách, heading, HTML dạng chữ, code, hàng đợi hủy, nháp, UTF-8 lỗi và giới hạn Unicode. Chưa thử màu cú pháp thực tế với provider trả code. Không dùng HTML/WebView. |
| 4.6 · Nguồn thật, streaming, ảnh, PDF, AI nhóm và chọn nhiều tin | BLOCKED | Nguồn chỉ có mock dạng văn bản. Không gửi nội dung phòng. Không ghi kết quả mô phỏng thành chất lượng nguồn trả phí. |
| 4.7 · Bộ lọc tệp | PASS | API từ chối mẫu audio/ogg, checks/api.json. |
| 4.7 · Ghi, nghe, gửi và phát lại audio | BLOCKED | Chưa duyệt hợp đồng. Không dùng micro vật lý. |
| 4.8 · Mời, tham gia, bận, từ chối, hủy, loa, mic, GROUP, rớt mạng | BLOCKED | Loop chưa tích hợp main. Signaling, RTP, nghe thực tế, hình thực tế và TURN đều chưa xác minh. |
| Migration mới và Quick Camera | NOT APPLICABLE | Không đổi schema, không phát triển chụp nhanh. |

## Điểm kiểm thử cần nhớ

Lần gọi account-recheck đầu dừng ở điều kiện cần đăng xuất. Lượt chạy sau khi B đã đăng xuất đạt trên DB QA. Một unit test mới về hủy đã phát hiện việc giữ ASKING chặn tải lại. Đã sửa trạng thái trước khi gọi refresh, giữ nguyên kiểm tra và chạy lại. Không điều chỉnh test cũ để đổi kết quả. Hai lỗi thao tác tự động ban đầu do trông đợi nhãn menu rút gọn và nhấn tên thay cho hàng liên hệ đã được đối chiếu lại trực tiếp. Không lấy log cũ thay lượt chạy lại.

## Kiểm tra bản cuối trên thiết bị

- PASS · Cài cập nhật QA bằng -r -t. Bản cuối khớp SHA của artifacts/Loop-4-QA.apk trên cả A và B. Cả hai mở được bài chia sẻ khi khởi động lại. A vẫn thấy điểm 3/3 sau khi cài lại, B không có điểm của A. Xem after/saved-final-A.png và after/unmarked-final-B.png.
- PASS · Ở 320dp và font 150%, văn bản dài đẩy nút Luyện tập xuống dưới vùng nhìn. Cuộn danh sách mới thấy nút. Trong thẻ ngang, cuộn rồi nhấn lật được và giữ đáp án khi quay về dọc. Xem after/final-large-scrolled-A.png, card-scroll-A.png, card-restored-A.png. Không kết luận mọi độ dài đều đọc được. B kiểm tra với tiếng Anh 130%. Cả hai đã trả về cài đặt ban đầu.
- PASS · 121/121 unit test Android, 84/84 backend, 0 lỗi lint và 52 cảnh báo. 88 khóa AI Anh–Việt có cùng tham số. Hai lần chạy chat-layout trên mỗi máy ở các bản thử, runner gồm cả kiểm tra Room. B đạt account-recheck ở bước kiểm tra phiên. Công cụ đã kiểm tra cấu hình nguồn, QA và phạm vi tệp. Xem checks.
- Hiệu năng có điểm lùi. 9 cặp vuốt cho từng máy và bản, OpenGL. A 38,65% → 44,00% khung trễ, P95 65,69 → 55,99 ms. B 43,19% → 40,87%, P95 57,24 → 60,76 ms. Xem HIEU-NANG.md và dữ liệu thô, không suy ra cải thiện ổn định.
- Chưa kiểm tra trực tiếp cảm nhận qua TalkBack, thao tác sao chép vào clipboard, mất ACK ở giữa giao dịch, tải ảnh hỏng, mất mạng kéo dài, lag server, kiểm thử bộ nhớ dài hạn hoặc thiết bị thật. Đăng xuất trong runner, từ Cài đặt và phiên bị thu hồi là các ca riêng.

## Kiểm tra bổ sung trên bản QA cuối

- PASS · B đăng xuất từ Cài đặt, trở về màn hình đăng nhập, không còn các hàng bài, tin hoặc hồ sơ. Đăng nhập C cho thấy lịch sử riêng của C, đăng xuất lần nữa rồi đăng nhập B thành công. Xem after/logout-final-B.png, after/logout-check-C-B.png và checks/devices.log.
- PASS · Android Studio đã ghi nhận onImportFinished với StudyTalk-UI/android. Kiểm tra offline qua Gradle ở cây nguồn là bằng chứng build. Lệnh kiểm tra phiên bản gốc và APK thử tách riêng.
- PASS · Đã mở index.html bằng Edge ở 1100 × 780 và 375 × 825, kiểm tra 32 liên kết và giải mã ảnh. Không có cuộn ngang toàn trang ở chiều rộng thử.

- PASS · Trên hai máy QA cuối, A gửi Lab204, B thấy tin tự động và trả lời OK. A nhận tự động. Đối chiếu SQLite cùng UUID của DIRECT cho đúng một bản ghi mỗi tin. Xem after/direct-final-A.png, after/direct-final-B.png và nhật ký. Ca này chạy sau toàn bộ phép đo hiệu năng, phòng hiện có 24 tin thay vì 22.
- PASS · Ảnh chữ B cập nhật trên máy A trong phòng riêng sau khi mở lại. Chưa xác minh tức thời khi hai máy cùng xem hồ sơ.

## 23/12/2026 · Scroll-20261223-081234

- Study101A · 500 ms · 38,25% → 37,98% (-0,27 đpt), P95 61,95 → 59,70 ms.
- Study101B · 500 ms · 43,27% → 43,51% (+0,24 đpt), P95 61,96 → 59,51 ms.
- Study101A · 170 ms · 36,97% → 31,30% (-5,67 đpt), P95 59,94 → 56,84 ms.
- Study101B · 170 ms · 37,08% → 36,99% (-0,09 đpt), P95 58,98 → 58,44 ms.

Bài cuộn 120 tin trên cùng danh sách, số lần đưa view về pool giảm 12 → 0. Thời gian trung vị 18,05 → 11,18 ms (A) và 25,23 → 14,03 ms (B). Lượt đầu phòng QA tạo 15 thay cho 12 dòng. Đây là chi phí đánh đổi. Bằng chứng tại `báo cáo cục bộ/Loop-4.0/Scroll-20261223-081234/HIEU-NANG.md`.

### Kiểm thử ngày 23/12/2026

- Android tại `StudyTalk-UI/android`, JBR của Android Studio. Đã chạy `gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline --max-workers=3 --console=plain`. 121 unit test, 0 lỗi, 0 bỏ qua. Lint không có lỗi, 52 cảnh báo. Backend dùng `npm.cmd test` trong môi trường test và AI mock, đạt 84/84.
- Chạy `adb -s SERIAL shell am instrument -w -e scenario chat-layout vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner` hai lần mỗi máy mỗi phiên bản. Cả 8 lần đạt. Đã mở và đóng menu sao chép sau cuộn trên A và B, không ghi vào clipboard. Đã so bốn cặp ảnh, không có pixel lệch trong vùng kiểm tra. Không gửi thêm tin và không thử lại các tính năng ngoài phạm vi.

## Tích hợp trên thanh-nam · 23/12/2026

- Nền main có 107 kiểm thử Android và 90 kiểm thử backend đạt, lint 0 lỗi và 31 cảnh báo. Bản ghép đạt 122 kiểm thử Android và 93 kiểm thử backend. Lint 0 lỗi, 63 cảnh báo, chủ yếu là tài nguyên không dùng và khuyến nghị phiên bản. Không tắt kiểm tra.
- Chạy `npm.cmd ci` và `npm.cmd test` với chế độ test, AI mock. Android chạy `gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest` bằng JBR, SDK 36 và Java 11.
- Hai AVD tạm độc lập API 37, APK debug có lớp phủ tài nguyên cục bộ chỉ đổi cổng backend cho QA. Cùng cơ sở dữ liệu thử riêng. Cả hai đạt chat-layout (120 tin, phân nhóm, ngày, liên kết, cuộn và kiểm tra tài nguyên ngôn ngữ) và call-live-a/b (kết nối và trao đổi gói âm thanh, tắt âm thanh máy chủ).
- Đã kiểm tra đăng nhập, đổi tài khoản, dock, Danh bạ → DIRECT, Back về Danh bạ, Nhóm → GROUP, mở AI từ Nhóm, bàn phím và xoay màn hình trong phòng. Tin chữ và TXT qua bộ chọn hệ thống đến máy kia trong DIRECT. Tin nhóm chiều ngược lại cũng đến tự động.
- Đã thử AI mock, chọn câu trả lời vào bản nháp, mở xác nhận và hủy. Số bài giữ nguyên và bản nháp còn nguyên. Đã xem Emerald sáng và tối. Auralis sáng được đối chiếu ở mã và bản build nền. Không có công tắc chuyển sang Auralis trong bản Loop.
- Chưa đo lại hiệu năng sau khi ghép WebRTC, chưa nghe âm thanh thật, chưa thử TURN, thiết bị thật hoặc mọi loại tệp. Các số liệu đo cuộn trước đây thuộc cây thử riêng. Không tính các tính năng chưa ghép từ PR #17 là đã có.
