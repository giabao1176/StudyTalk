# Chat văn bản · Nguyễn Hiếu Nhân · 18/12/2026

Bản làm việc trên `hieu-nhan` dựa trên `main` ở `64bfb7e`. Nội dung dưới đây là đề xuất tích hợp để nhóm review. Codex hỗ trợ viết mã, kiểm thử và tài liệu. Nhân cần đọc hiểu mã, chạy thử và xác nhận trước khi đưa vào PR.

## Chạy thử với hai tài khoản

1. Trong `backend`, dùng Node.js từ 22.13, chạy `npm.cmd ci` rồi `npm.cmd start`. Dùng server tích hợp trên cổng 8080. Xem [hướng dẫn tạo SQLite thử](../backend/README.md) để tách dữ liệu. Chat không cần bật AI.
2. Mở thư mục `android` bằng Android Studio với SDK 36. Chạy bản debug trên hai máy ảo API 26 trở lên cùng máy tính. Bản debug dùng `http://10.0.2.2:8080/` để kết nối tới máy tính. Đăng ký hai tài khoản thử A và B với hai số khác nhau.
3. A vào **Nhóm & AI → Tạo nhóm**. Trong **Thông tin nhóm**, chọn **Thêm thành viên** và nhập số của B. Nhấn **Mở trò chuyện**. B vào **Trò chuyện**, chọn nhóm vừa được thêm. Nhấn làm mới nếu cần.
4. Gửi tin hai chiều, thử xuống dòng và emoji. Kiểm tra tên người gửi, giờ địa phương, trạng thái và lịch sử sau khi mở lại. Khi có hơn 30 tin, nhấn **Xem tin cũ hơn**.
5. Ngắt kết nối của B, gửi một tin rồi bật mạng và chọn **Gửi lại** nếu tin chưa xuất hiện. Kiểm tra A chỉ thấy một bản. Thử xóa B khỏi nhóm khi B đang mở chat. Khi nhận sự kiện thu hồi hoặc REST trả 404, ứng dụng phải dừng hiển thị tin và xóa bản nháp.

Tab **Trò chuyện** lấy hội thoại thật từ server. Màn hình dùng chung cho GROUP và DIRECT đã tồn tại. Từ Groups, nút mở chat truyền duy nhất UUID chuẩn qua `GroupChatContract.arguments(id)`. Quay lại sẽ về thông tin nhóm. Tạo DIRECT từ Contacts thuộc phần tích hợp với Huy. Dữ liệu danh bạ mẫu không dùng làm ID thật. Kiểm thử DIRECT tạo hội thoại trong SQLite tạm.

## Hợp đồng REST và WebSocket

Các API dùng `Authorization: Bearer <JWT>` của Account, JSON và UUID chữ thường. Server lấy người gửi từ phiên, kiểm tra thành viên trước khi đọc, ghi hoặc trả lại kết quả cũ. Thành viên hiện tại có thể xem toàn bộ lịch sử văn bản của hội thoại, kể cả tin trước lúc tham gia. Nhóm cần xác nhận quy tắc này.

- `GET /api/chat?limit=30&after=<id>` trả `items` gồm `id`, `name`, `type` theo UUID tăng dần và `nextCursor`. DIRECT hiển thị tên người còn lại. Bỏ `after` ở lần đầu.
- `GET /api/conversations/:id/messages?limit=30&before=<id>` trả `conversation`, `userId` của người gọi, `items` và `nextCursor`. Trang đầu bỏ `before`. Tin mới trước theo `createdAt` UTC và `id`, không lặp tin ở con trỏ. Cả hai API mặc định 30, cho phép 1–50 và kết thúc khi con trỏ là null.
- `POST /api/conversations/:id/messages` nhận JSON tối đa 32 KiB. Nội dung từ 1 đến 4.000 mã Unicode, không toàn khoảng trắng, cho phép tab và xuống dòng. Ví dụ gửi

```json
{"type":"TEXT","clientMessageId":"0c594448-5180-4c2a-b99c-c50ac31462f5","body":"Hẹn nhóm lúc 3 giờ nhé!"}
```

Phản hồi minh họa cũng là định dạng từng phần tử trong lịch sử.

```json
{
  "id":"a6097741-9367-4edc-b17d-d5f1dd02e0ef",
  "senderId":"3115c095-7122-4e81-9ce9-6787a24cf4d4",
  "senderName":"Minh Anh",
  "clientMessageId":"0c594448-5180-4c2a-b99c-c50ac31462f5",
  "type":"TEXT",
  "body":"Hẹn nhóm lúc 3 giờ nhé!",
  "createdAt":"2026-12-18T06:20:00.000Z"
}
```

Ghi mới trả 201. Cùng hội thoại, người gửi, khóa và nội dung trả 200, không phát lại thông báo. Đổi nội dung với khóa cũ trả 409. Lỗi trả dạng `{"error":{"code":"INVALID_INPUT"}}`. Dữ liệu hoặc con trỏ sai trả 400, phiên sai 401, thiếu quyền hoặc không tồn tại 404, thân quá lớn 413. HTTP 401 kích hoạt kiểm tra lại phiên qua Account.

Sau khi giao dịch thành công, WebSocket dùng chung gửi `{"version":1,"type":"chat.message","conversationId":"…"}` đến các phiên còn quyền, không phát nội dung. Android tải lại lịch sử qua REST, đọc đủ trang đến tin gần nhất đã biết khi kết nối lại. Màn hình hiển thị theo thời gian tăng dần. Trạng thái **Đã gửi** nghĩa là server đã lưu, chưa xác nhận người kia đã đọc.

## Kiểm chứng

Ngày 20/12/2026, Gia Huy dùng Codex hỗ trợ sửa hai điểm: server xác thực lại sau khi đọc nội dung tin để từ chối phiên đã bị thu hồi; màn danh sách hội thoại tải lại khi nhận `chat.message`. Đã bổ sung test hồi quy cho hai tình huống. Các thay đổi cần Nhân review cùng phần Chat trước khi tích hợp.

- Backend trên Node.js 24.24.0, chạy `node --test account/account.test.cjs tests/*.test.js` trong `backend`. Đạt 48/48, gồm hai tài khoản, quyền sau khi xóa thành viên, DIRECT, gửi trùng, tải trang, khởi động lại và thông báo WebSocket.
- Android chạy `gradlew.bat testDebugUnitTest lintDebug assembleDebug` trong `android`. Đạt 73/73 unit test. Lint có 0 lỗi và 22 cảnh báo trong các tệp ngoài Chat. APK debug biên dịch thành công.
- [Ảnh giao diện với dữ liệu mẫu](giao-dien/chat-robolectric.png) dựng bằng Robolectric 4.16.1, API 35, tiếng Việt, 360 × 740 dp. Bài kiểm tra tạm mở tab Chat, hiển thị tin mẫu và xác nhận có nút gửi lại. Không thêm Robolectric làm phụ thuộc của dự án. Ảnh không chứng minh việc truyền tin giữa thiết bị.
- Máy ảo không đủ chỗ tạo phân vùng dữ liệu. Chưa chạy instrumentation, kiểm tra bàn phím, xoay màn hình, cỡ chữ lớn hay kiểm tra hai thiết bị thật.

## Giới hạn

Bản nháp và tin lỗi nằm trong ViewModel của màn hình, có thể mất khi rời màn hình hoặc kết thúc tiến trình. Gửi lại thủ công dùng nguyên `clientMessageId`. Chưa có hàng đợi bền vững, tải ảnh, âm thanh, tệp hay trạng thái đã đọc. Dữ liệu đã hiển thị khi mất mạng có thể cũ đến khi ứng dụng nhận cập nhật quyền.
