# Backend StudyTalk · Giai đoạn 3.2

Trên nhánh `thanh-nam` của Nguyễn Thành Nam, server hiện cung cấp `GET /api/health`. Android Groups vẫn dùng dữ liệu mẫu trong bộ nhớ. Mã Account ở nhánh riêng của Thanh Hải. Xem [kết quả rà soát](../docs/groups/integration-proposal.md) và [hợp đồng Groups 3.3 đang đề xuất](../docs/groups/api-3.3.md).

## Chạy trên Windows

Môi trường đã kiểm thử gồm Node.js **26.15.0**, npm **11.21.3**, Express **5.3.0** và SQLite **3.54.1** qua `node:sqlite`. Express và các phụ thuộc được khóa phiên bản trong `package-lock.json`. SQLite nằm trong Node.js.

Trong PowerShell tại thư mục gốc repository:

```powershell
Set-Location .\backend
node --version
npm.cmd --version
npm.cmd ci
npm.cmd test
npm.cmd start
```

Server mặc định lắng nghe tại `http://127.0.0.1:8080`. Trong cửa sổ PowerShell thứ hai:

```powershell
$r = Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:8080/api/health'
$r.StatusCode
$r.Content
```

Kết quả mong đợi là HTTP `200` và `{"status":"ok"}`. Route thực hiện một truy vấn SQLite kể cả khi bảng người dùng đang rỗng. Nếu đọc thất bại, route trả `503` với mã `DATABASE_UNAVAILABLE`. Dừng server bằng **Ctrl+C** trong cửa sổ đầu.

## Cấu hình, database và dữ liệu mẫu

Giá trị mặc định đủ để chạy thử. Để thay đổi trên máy cá nhân, chép `.env.example` thành `.env` trong `backend/`, sửa rồi khởi động lại. Biến môi trường PowerShell được ưu tiên hơn giá trị trong file.

| Biến | Mặc định khi khởi động server | Ý nghĩa |
| --- | --- | --- |
| `HOST` | `127.0.0.1` | Địa chỉ lắng nghe |
| `PORT` | `8080` | Cổng HTTP |
| `DATABASE_PATH` | `data/studytalk.sqlite` | File SQLite; đường dẫn tương đối tính từ `backend/` |
| `NODE_ENV` | Có thể để trống | Lệnh tạo dữ liệu minh họa yêu cầu `development` |

**Phiên bản schema.** Server bật khóa ngoại trên mỗi kết nối. File trống được khởi tạo từ `schema.sql` (v1) rồi nâng lên v2 trong cùng giao dịch. Khi mở file StudyTalk v1 có sẵn, server tự kiểm tra dữ liệu và thêm 6 trigger cho INSERT và UPDATE. Các bản ghi cũ được giữ nguyên.

V2 từ chối tên người và tên nhóm chỉ gồm khoảng trắng Unicode, đồng thời yêu cầu số byte của tệp là số nguyên không âm. Trong các ca thử trên v1, tên chứa tab và khoảng trắng không ngắt dòng, số byte dạng chữ và số thập phân đều vượt qua ràng buộc cũ. Xem cách SQLite xử lý [trim](https://www.sqlite.org/lang_corefunc.html#trim) và [so sánh các kiểu dữ liệu](https://www.sqlite.org/datatype3.html#sort_order).

Nếu dữ liệu cũ vi phạm các điều kiện này, giao dịch nâng cấp được hoàn tác. Server cũng dừng khi thiếu bảng, cột bắt buộc hoặc trigger v2, phiên bản không hỗ trợ hoặc file có sẵn đối tượng nhưng chưa đặt phiên bản. Kiểm tra `DATABASE_PATH` trước khi xử lý. Giữ bản sao để đối chiếu nếu cần sửa dữ liệu. Không trỏ thẳng đến `backend/account/dev.sqlite` của nhánh Hải. Giữ database và file phụ SQLite, `.env` và `node_modules/` ngoài Git.

**Seed tùy chọn.** Trong `backend/`, chạy các lệnh sau để tạo hai học viên giả và một nhóm minh họa trong file riêng `data/demo.sqlite`:

```powershell
$env:NODE_ENV = 'development'
npm.cmd run seed:demo
```

Seed dùng ID cố định và có thể chạy lại. Để mở bản demo, đặt `$env:DATABASE_PATH = 'data/demo.sqlite'` trong cửa sổ khởi động server. Mở cửa sổ PowerShell mới để quay lại cấu hình mặc định. Test tự tạo dữ liệu riêng trong bộ nhớ hoặc thư mục tạm theo từng ca.

## Bàn giao cho bốn thành viên

- **Thanh Hải · Account.** Dùng lại `account.authenticate(authorization)` của Hải qua [hàm chuyển đổi dự kiến](../docs/groups/api-3.3.md). Middleware `requireUser` nhận token trần, đợi hàm xác minh trả UUID hoặc `null`, rồi gán UUID chữ thường vào `req.auth.userId`. Phiên sai trả `401 UNAUTHENTICATED`. Nếu hàm xác minh ném lỗi, trả `503 AUTH_UNAVAILABLE` và giữ phiên trên máy. Health công khai. Server nhánh này chưa gắn route Account hay Groups.
- **Gia Huy · Contacts.** Phối hợp tên hiển thị, `userId`, phân trang danh bạ và danh sách hội thoại trước khi viết route thật.
- **Hiếu Nhân · Chat.** Dùng chung `conversationId`, thảo luận phạm vi chống trùng của `clientMessageId`, quyền tải tệp và xác thực WebSocket cùng Nam.
- **Thành Nam · Groups.** Duy trì schema thử nghiệm và bài test ràng buộc. Nối Groups vào API sau khi hợp đồng và quyền quản lý được duyệt.

Mỗi người có thể chạy cùng phiên bản mã và lockfile với SQLite riêng. Khi cần demo nhiều tài khoản trên **cùng bộ dữ liệu**, chạy một tiến trình server trên máy đã thống nhất và trỏ các client về cùng địa chỉ. Hai emulator trên máy đó có thể mở `http://10.0.2.2:8080/api/health` trong trình duyệt. `10.0.2.2` trỏ tới loopback của máy chạy emulator. Với emulator trên máy khác, dùng IP LAN của máy chủ, đặt `HOST` thành IP LAN đó và chỉ cho phép kết nối trong mạng thử nghiệm được phép. HTTP ở đây phục vụ kiểm tra health cục bộ; môi trường triển khai dùng HTTPS. [Địa chỉ mạng của Android Emulator](https://developer.android.com/studio/run/emulator-networking-address)

## Đọc mã theo luồng yêu cầu

| Vị trí | Trách nhiệm |
| --- | --- |
| `server.js`, `config/settings.js` | Đọc cấu hình, mở SQLite, gắn route vào Express, mở cổng và đóng database khi server dừng. |
| `routes/health.js`, `services/health.js` | Route chuyển kết quả kiểm tra thành HTTP; service chuẩn bị câu SQL và đọc thử bảng `users`. |
| `database/open.js`, `database/schema.sql`, `database/migrate-v2.js` | Tạo 5 bảng cùng khóa và chỉ mục, kiểm tra cấu trúc, nâng phiên bản trong giao dịch và kiểm tra trigger. |
| `database/seed-demo.js` | Ghi dữ liệu giả bằng prepared statements vào file demo theo yêu cầu. |
| `middleware/require-user.js` | Điểm nối xác thực cho các route được bảo vệ tương lai. Health là route công khai. |
| `tests/database.test.js`, `tests/server.test.js`, `tests/temp-db.js` | Kiểm tra tính bền vững, ràng buộc dữ liệu, HTTP và điểm nối xác thực bằng Node.js Test Runner. |

**Khai báo AI.** Codex hỗ trợ Nam đọc repository, kiểm tra môi trường, viết server, schema, middleware, seed, test và soạn tài liệu. Ngày 13/12/2026, Codex đã bổ sung bước nâng cấp v2, xử lý lỗi xác minh và chạy kiểm thử trên máy phát triển. Các quyết định dùng chung vẫn cần được các thành viên và giảng viên xác nhận theo quy ước dự án.
