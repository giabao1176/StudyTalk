# Dữ liệu demo dùng chung cho StudyTalk

Tài liệu này dành cho bốn thành viên và AI hỗ trợ. Bộ tạo demo nằm ở `backend/tools/create-demo-db.js`. Nó tạo **một file SQLite mới** bằng các API hiện có; không sửa schema, không nạp dữ liệu khi server khởi động và không thay thế database đang dùng.

## 1. Những gì có sẵn

| Phần | Dữ liệu demo được tạo |
| --- | --- |
| Tài khoản | Bốn tài khoản giả An, Binh, Chi, Dung, số từ `0000000001` đến `0000000004` |
| Danh bạ | An và từng người còn lại lưu nhau vào danh bạ |
| Hội thoại riêng | An và Binh có một hội thoại DIRECT với hai tin nhắn văn bản |
| Nhóm | Một nhóm học có bốn thành viên và hai tin nhắn |
| Trợ lý cá nhân | Mỗi tài khoản có một mục lịch sử với câu trả lời **mock**, không gọi dịch vụ AI thật |
| Bảng tin | Một câu hỏi kèm tệp TXT mẫu, một câu trả lời và một bài chia sẻ AI mô phỏng |

Database demo được tạo trước khi thêm tệp vẫn được nâng cấp schema nhưng **không tự sinh thêm bài/tệp mẫu**. Muốn có bộ mẫu mới, chạy công cụ với đường dẫn file mới; công cụ không ghi đè database cũ.

Các số trên là dữ liệu giả. Mỗi lần tạo database, ID và thời gian được sinh mới; **cấu trúc và nội dung mẫu tương đương, không phải cùng các ID hoặc cùng một database**. Tệp TXT mẫu thuộc bảng tin; tệp đính kèm trong Chat, Room Outbox và AI dùng chung trong hội thoại chưa được triển khai.

## 2. Tạo lần đầu trên Windows

Trong PowerShell, tại thư mục `StudyTalk/backend` của cùng checkout:

```powershell
npm.cmd ci
$env:STUDYTALK_DEMO_PASSWORD = Read-Host 'Tạo mật khẩu chỉ dùng cho demo (8–128 ký tự)'
$demoDbPath = Join-Path (Get-Location).Path 'account/studytalk-demo.sqlite'
node tools/create-demo-db.js --output $demoDbPath
Remove-Item Env:STUDYTALK_DEMO_PASSWORD
```

Chọn mật khẩu thử không dùng ở nơi khác và không gửi lên GitHub. Công cụ từ chối nếu file đích đã tồn tại, mật khẩu không hợp lệ, đường dẫn không tuyệt đối hoặc `NODE_ENV=production`. Muốn tạo bộ khác, chọn **tên file mới**; không cần xóa dữ liệu cũ. Chỉ tạo trên máy của mình; không commit file `.sqlite`, mật khẩu hoặc token.

Trong cùng cửa sổ PowerShell, sau khi tạo thành công:

```powershell
$env:DATABASE_PATH = $demoDbPath
$env:HOST = '127.0.0.1'
$env:PORT = '8080'
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(32).toString('hex'))"
npm.cmd start
```

Mở `android/` bằng Android Studio, chạy bản debug trên emulator và đăng nhập bằng một trong bốn số demo với mật khẩu vừa đặt. Emulator trên cùng máy kết nối `10.0.2.2:8080`. Khi chạy lại server, giữ cùng `DATABASE_PATH`; giữ cùng `JWT_SECRET` nếu muốn các phiên đăng nhập cũ còn hợp lệ. Biến môi trường chỉ tồn tại trong cửa sổ PowerShell hiện tại.

## 3. Đồng bộ giữa các thành viên và thiết bị

- Sau khi PR chứa công cụ được merge, mỗi bạn pull/merge `main` vào nhánh cá nhân rồi có thể tạo bộ mẫu tương đương trên máy mình. Git chỉ chuyển mã tạo mẫu, không chuyển file SQLite đang chạy hay dữ liệu đã phát sinh.
- Nếu muốn **cùng thấy tin nhắn và thay đổi theo thời gian thực**, các ứng dụng phải kết nối vào **cùng một backend thử** và cùng file SQLite do backend đó quản lý. Mỗi máy tự chạy backend riêng thì không nhìn thấy tin nhắn của nhau. `10.0.2.2` trên mỗi emulator chỉ trỏ về máy tính của chính emulator đó.
- Android dùng Room làm cache theo từng tài khoản, tải dữ liệu từ backend khi đăng nhập và sử dụng tính năng; Git không sao chép hoặc đồng bộ trực tiếp file Room giữa các thiết bị. Không sửa tay ID trong Room để ghép các database.
- Nếu các bạn cần dùng chung server qua mạng nội bộ, nhóm phải tự thống nhất host và địa chỉ debug; server mặc định chỉ lắng nghe localhost. Chỉ sử dụng dữ liệu giả trong môi trường thử, không mở server demo ra Internet.

## 4. Phân công bảo trì

Hải duy trì tài khoản/phiên; Huy duy trì danh bạ và DIRECT; Nhân duy trì tin nhắn; Nam duy trì nhóm và trợ lý. Khi API/schema thay đổi, người sửa cập nhật công cụ demo, tài liệu này và kiểm thử trong cùng PR, phối hợp các phần phụ thuộc. Bộ mẫu là dữ liệu để phát triển, không phải dữ liệu hoàn chỉnh để nộp hay chứng nhận mọi tính năng đã hoạt động.

Chạy `npm.cmd test` trong `backend/`; test `demo-database.test.js` xác minh tạo mới, từ chối ghi đè, đăng nhập sau khởi động lại, danh bạ, DIRECT, tin nhắn, nhóm và lịch sử AI.
