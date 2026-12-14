# StudyTalk • Tài khoản (Thanh Hải)

Bản đề xuất cho nhánh thanh-hai. Chỉ thay tab Account. Các tab khác vẫn là khu vực riêng của nhóm, chưa có chặn truy cập toàn ứng dụng.

## Chạy thử

1. Dùng Node.js 24. Chạy `node --test backend/account/account.test.cjs` từ gốc repo. Test dùng SQLite trong bộ nhớ.
2. Chạy `node backend/account/server.cjs`. Giữ terminal mở. Server thử nghiệm chỉ nghe 127.0.0.1:8080, lưu tài khoản vào backend/account/dev.sqlite. Nếu chưa đặt JWT_SECRET, khóa ngẫu nhiên đổi mỗi lần chạy, phiên cũ sẽ hết hiệu lực.
3. Mở thư mục android bằng Android Studio, Gradle Sync, chọn debug và emulator API 26+. Chạy app. Cấu hình HTTP chỉ dành cho emulator 10.0.2.2 trên debug, dùng dữ liệu giả. Release cần thay account_url bằng HTTPS thật.
4. Chọn Tạo tài khoản, dùng số giả 0000000001, tên Hải và mật khẩu thử 8–128 ký tự. Đăng ký thành công sẽ mở hồ sơ. Đổi tên, lưu, tắt và mở lại app khi server còn chạy. Kiểm tra tên mới và phiên còn hiệu lực.
5. Đăng xuất, thử sai mật khẩu, đăng nhập đúng, thử trùng số. Kiểm tra khi xoay máy, đổi ngôn ngữ, tắt mạng và mở lại. Mật khẩu không lưu qua xoay màn hình. Khi đăng xuất mất mạng, máy xóa phiên cục bộ nhưng server có thể còn chấp nhận token đến hạn.

## Đề xuất API cho nhóm

Gửi JSON, tiền tố /api/account. Số điện thoại gồm 10 chữ số bắt đầu bằng 0, chưa có OTP xác minh quyền sở hữu số.

| Phương thức | Đường dẫn | Dữ liệu gửi | Kết quả |
|---|---|---|---|
| POST | /register | phone, password, displayName | 201 {token,user} |
| POST | /login | phone, password | 200 {token,user} |
| GET | /me | Bearer | 200 {user} |
| PATCH | /me | Bearer và displayName (1–60 ký tự) | 200 {user} |
| POST | /logout | Bearer | 200 {} |

Ví dụ POST /register dùng dữ liệu giả
```json
{"phone":"0000000001","password":"demoOnly123","displayName":"Hải"}
```
User gồm id UUID, phone, displayName. Gửi Authorization: Bearer <token>. JWT HS256 hạn 24 giờ, không tự làm mới. Server kiểm tra chữ ký, hạn và phiên SQLite. Android dùng AES-GCM với khóa trong Android Keystore. Khi mở lại app hoặc gọi API được bảo vệ, phản hồi 401 xóa phiên và yêu cầu đăng nhập lại.

400 dữ liệu sai, 401 thông tin đăng nhập sai hoặc phiên không hợp lệ, 409 trùng số, 413 nội dung quá lớn, 429 vượt 20 lần đăng ký/đăng nhập mỗi phút theo IP, 500 lỗi máy chủ.

## Ghép vào Express 5

Dùng chung DatabaseSync và JWT_SECRET ngẫu nhiên ít nhất 32 byte. Khi ghép, không chạy song song server thử nghiệm trên cùng cổng. Trong backend, trước các route khác, với app và db đã khởi tạo:

```js
const {accountApi} = require('./account/server.cjs');
const account = accountApi(db, process.env.JWT_SECRET);
app.use(account.handler);
```

Route khác gọi account.authenticate(req.headers.authorization) để lấy {userId,jti} hoặc null. Cần tự kiểm tra quyền theo tài nguyên. Android đọc SessionStore.read() ngoài main thread. Chốt lại tên bảng account_users, account_sessions, quy ước ID và thời hạn phiên với nhóm trước khi merge.

## Kiểm chứng và sử dụng AI

Codex hỗ trợ viết mã, kiểm thử và tài liệu. Ba bài test HTTP với SQLite trong bộ nhớ đều đạt. Bản debug đã chạy trên Pixel 6 API 36 với backend cục bộ. Đã kiểm tra đăng ký, đổi tên, khởi động lại app giữ phiên, đăng xuất và đăng nhập lại. Một lần đăng nhập bị từ chối do mật khẩu thử không khớp với dữ liệu đã lưu. Thử lại toàn bộ quy trình với tài khoản mới thành công. Chưa kiểm tra tích hợp với backend chung.

Để kiểm tra server, mở http://127.0.0.1:8080/api/account/health trên máy tính. Nếu phản hồi có trường ok bằng true, giữ cửa sổ server mở trong lúc chạy thử. Emulator dùng http://10.0.2.2:8080/api/account/health.
