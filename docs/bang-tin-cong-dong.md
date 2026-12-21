# Trang chủ bảng tin học tập

Mọi tài khoản StudyTalk đã đăng nhập có thể đọc bài và trả lời trên cùng backend; Trò chuyện là tab riêng. Bảng tin vào `main` qua [PR #13](https://github.com/giabao1176/StudyTalk/pull/13); realtime và ảnh/tệp vào `main` qua [PR #14](https://github.com/giabao1176/StudyTalk/pull/14), commit merge `bc8e631`. Các chức năng và giới hạn dưới đây mô tả mốc này; kiểm tra commit mới khi tiếp tục phát triển.

## Luồng người dùng

- Sau đăng nhập, Trang chủ hiển thị các bài mới trước; người dùng có thể hỏi bài, đánh dấu nội dung chia sẻ AI, xem và viết trả lời. Bấm **Làm mới** để tải lại và **Bài cũ hơn** để xem trang tiếp.
- Trong Trợ lý AI, nút chia sẻ chỉ đưa câu hỏi và câu trả lời được chọn vào **bản nháp**. Người dùng có thể sửa trước khi đăng. Mỗi bài giới hạn 4.000 mã Unicode; nếu đoạn AI dài hơn cần tự rút gọn. Không tự gửi toàn bộ lịch sử AI.
- Khi bấm Đăng, ứng dụng yêu cầu xác nhận rằng mọi tài khoản đăng nhập có thể đọc nội dung. Chỉ đưa dữ liệu được phép chia sẻ vào bảng tin.
- Mỗi bài có thể đính kèm **một** ảnh PNG/JPEG/WebP hoặc tệp PDF/TXT, không rỗng và tối đa **4 MiB**. Chọn từ trình chọn tài liệu, nhập nội dung bài rồi xác nhận đăng; có thể bỏ tệp trước khi đăng. Bấm tên tệp trên bài để xem ảnh trong ứng dụng hoặc mở PDF/TXT bằng ứng dụng phù hợp. Android cần server cùng phiên bản API để gửi/xem tệp.
- Khi có bài hoặc trả lời mới, bảng tin đang mở tự cập nhật qua WebSocket. Sự kiện chỉ mang ID bài, không phát nội dung hay tệp; ứng dụng tải lại qua API có xác thực. Khi kết nối lại ứng dụng tải lại danh sách. Có thể bấm Làm mới thủ công.

## Dữ liệu và API

Backend tạo `feed_posts` và `feed_replies` chung trong SQLite của StudyTalk. `author_id` tham chiếu `account_users`; không gửi token hay thông tin riêng của người khác trong phản hồi. Trên database cũ, `open.js` sao lưu bằng `VACUUM INTO` với hậu tố `.before-feed-<UUID>.sqlite` rồi tạo bảng trong transaction. Bản sao chứa dữ liệu nhạy cảm, để trên máy, không commit.

Tệp được lưu trong bảng `feed_attachments` cùng SQLite backend, xóa theo bài; chỉ các tài khoản có phiên hợp lệ được tải. Khi nâng cấp một database đã có feed nhưng chưa có tệp, server tạo backup `.before-feed-attachments-<UUID>.sqlite` rồi thêm bảng trong transaction. Server kiểm tra kích thước, tên, MIME và chữ ký cơ bản của ảnh/PDF hoặc UTF-8 cho TXT; đây không phải dịch vụ quét mã độc hay kiểm duyệt nội dung. Android lưu PDF/TXT mở tạm trong cache riêng, chia sẻ bằng FileProvider với ứng dụng được chọn, không biến cache thành nguồn dữ liệu chung.

API yêu cầu `Authorization: Bearer`, chỉ cho tài khoản đã đăng nhập. Các endpoint đặt dưới `/api/feed`:

| Phương thức | Mục đích |
| --- | --- |
| `GET /posts?before=<id>` | Tải tối đa 30 bài, mới trước; `nextCursor` dùng để xem trang sau. |
| `POST /posts` | `{id, kind, body, attachment?}` với UUID do client tạo, kind `QUESTION` hoặc `AI_SHARE`, nội dung 1–4.000 mã Unicode. `attachment` tùy chọn gồm `{filename, mime, data}` với `data` Base64 chuẩn; tối đa 4 MiB sau giải mã. Cùng ID, tác giả, nội dung và tệp trả 200; khác dữ liệu trả 409. |
| `GET /posts/{id}/replies` | Tối đa 100 trả lời, cũ trước. |
| `POST /posts/{id}/replies` | `{id, body}`; gửi lại cùng ID/tác giả/bài/nội dung không tạo trùng. Tối đa 100 trả lời mỗi bài. |
| `DELETE /posts/{id}` | Chỉ tác giả được xóa, kèm các trả lời; Android yêu cầu xác nhận trước khi xóa. |
| `GET /posts/{id}/attachment` | Tải nội dung tệp sau xác thực, trả 404 nếu không có bài/tệp. Danh sách bài chỉ chứa metadata, không nhúng bytes. |

WebSocket hiện có `/api/realtime` gửi `{version:1, type:"feed.changed", postId}` đến các phiên còn hiệu lực sau khi lưu/xóa bài hoặc lưu trả lời. Không gửi sự kiện khi request lặp không tạo dữ liệu. Khi sự kiện bị mất, client đồng bộ lại khi kết nối lại.

[Ảnh minh họa trên một emulator API 30](giao-dien/minh-hoa-20261221/README.md) dùng dữ liệu thử; không thay thế kiểm thử hai thiết bị.

## Cập nhật kiểm thử ngày 21/12/2026

Các ghi nhận chưa kiểm thử trong mục lịch sử bên dưới phản ánh thời điểm PR #14 và ngày 20/12, không phải kết luận mới nhất:

- Chat DIRECT văn bản đã chạy sau bản sửa đọc lịch sử với hai Android API 30, hai tài khoản và một backend thử. Nhật ký ghi nhận hai lượt gửi, hai thiết bị đọc lịch sử và máy thứ hai nhận phản hồi. Lần trước sửa từng timeout; dấu vết không đủ xác định loại lỗi mạng gốc. Ảnh hai máy còn lưu là lần trước sửa có hộp thoại hệ thống, nên **không dùng ảnh đó để chứng minh lần sau sửa**.
- Với bảng tin, đã chọn một tệp TXT và một PDF thử qua Android DocumentsUI, đăng bài và mở tương ứng bằng HTML Viewer và Drive PDF Viewer; nội dung thử hiển thị. Không suy ra mọi tệp hoặc mọi ứng dụng đọc hoạt động. Ảnh thực tế nằm trong bản báo cáo trên máy biên soạn, không phải tệp SQLite hay dữ liệu người dùng được commit vào repo.
- Chạy lại `npm.cmd test` tại `3e24696`: **78/78 đạt**, không bỏ qua. Kết quả backend không thay thế kiểm thử thao tác Android; test mẫu các chữ ký PNG/JPEG/WebP chưa chứng minh từng định dạng được chọn và mở thực tế qua trình chọn hệ thống.
- Một emulator API 30 đang mở bảng tin đã hiển thị bài mới do tài khoản thử khác gửi qua HTTP mà không bấm làm mới; ảnh trước/sau ở [bộ minh họa](giao-dien/minh-hoa-20261221/README.md). Đây là kiểm thử một Android cộng API, không phải hai Android.
- Một máy ảo Android chỉ xác nhận được từng kịch bản đã mô tả. Việc kết hợp hai thiết bị để thử bảng tin realtime kèm chọn và mở tệp, cũng như nhiều điều kiện mạng và mẫu thiết bị khác, vẫn cần kiểm thử riêng.

## Kết quả kiểm thử đã ghi nhận

- PR #14: backend `npm.cmd test` đạt **76/76**; Android `gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest` thành công. Đây là kết quả tại mốc PR, không thay thế chạy lại khi code thay đổi.
- Kịch bản máy ảo API 30: đăng bài có ảnh thử, đổi tài khoản để xem ảnh, nhận phản hồi realtime từ tài khoản thứ hai qua HTTP; danh bạ và chat hai chiều cũng đạt. Ảnh được chọn bằng provider thử, **không phải** thao tác trực tiếp qua trình chọn tệp hệ thống.
- Chưa kiểm tra hai thiết bị Android đồng thời, thao tác chọn tệp hệ thống hoặc mở PDF/TXT bằng ứng dụng ngoài. Các test backend đã kiểm tra upload/download TXT, xác thực và migration; không suy ra các thao tác Android đó đã đạt.
- Để chạy lại kịch bản, xem `android/tools/verify-contacts.cjs` với `--disposable --feed-live`. Kịch bản **xóa dữ liệu StudyTalk trên máy ảo được chỉ định**; chỉ chạy trên emulator thử riêng đã cài APK debug và androidTest, khi cổng backend thử 8080 còn trống.
- Ngày 20/12/2026 chạy `node --test --test-concurrency=1 tests/feed.test.js tests/realtime.test.js` trong `backend/`: **16/16 đạt**, gồm gửi/nhận bytes mẫu qua API cho PNG/JPEG/WebP/PDF/TXT và đọc bù bài, phản hồi qua REST sau khi socket ngắt/kết nối lại. Các mẫu ảnh/PDF chỉ kiểm tra chữ ký và dữ liệu truyền; không chứng minh file giải mã hay mở được trên Android.
- Cùng lần kiểm tra, máy ảo đầu tiên chưa khởi động xong khi RAM trống giảm gần 350 MB nên đã dừng; **chưa chạy** hai Android đồng thời, trình chọn tệp hệ thống hoặc mở PDF/TXT bằng ứng dụng ngoài. Không xóa dữ liệu của máy ảo hiện có; khi có đủ RAM hãy chạy các kịch bản này và ghi kết quả thực tế.

## Giới hạn và việc tiếp theo

Chưa có nhiều tệp trong một bài, DOCX/ZIP, lượt thích, sửa bài, báo cáo/kiểm duyệt, thông báo nền khi app đóng hoặc Room cache cho bảng tin. Sau khi tiến trình Android bị kết thúc, bản nháp và khóa gửi lại chưa được lưu bền vững. Hiện chưa có phân quyền theo nhóm, bài viết hiển thị cho mọi tài khoản đăng nhập. Nếu kết nối các máy tính khác nhau, cần dùng cùng backend; không dùng SQLite/Git để đồng bộ dữ liệu trực tiếp. Các file ảnh/tệp nằm trong database và backup nên cần tính dung lượng; chưa có cơ chế quota tổng hoặc antivirus.

Gia Huy phụ trách toàn bộ bảng tin: giao diện, bài đăng, trả lời, chia sẻ AI, API, dữ liệu và kiểm thử. Nhiệm vụ hiện có của Hải, Nhân và Nam giữ nguyên; không tự giao phần bảng tin cho các bạn. Mọi thay đổi API/schema phải cập nhật hợp đồng và kiểm thử, giữ nguyên quyền truy cập và dữ liệu cũ.
