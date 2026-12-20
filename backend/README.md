# StudyTalk · Backend tích hợp Account, Groups và trợ lý học tập

Để tạo bộ dữ liệu thử riêng cho cả nhóm, xem [hướng dẫn dữ liệu demo](../docs/du-lieu-demo.md). Công cụ tạo file mới, không tự sửa database hiện có.

Từ [Groups 4.2](../docs/groups/realtime-4.2.md), chạy `npm.cmd ci` để cài cả `ws`. Cùng HTTP server nhận upgrade tại `/api/realtime`. Chỉ gửi JWT trong header Authorization. Khi triển khai phải dùng HTTPS/WSS. Xem [hợp đồng sự kiện](../docs/api-contract.md) và [test WebSocket](tests/realtime.test.js).

Trên `thanh-nam`, Express dùng nguyên module `accountApi` của Thanh Hải đã vào `main` qua PR #3. Xem [hợp đồng Groups](../docs/groups/api-3.3.md), [tra cứu thành viên](../docs/groups/groups-4.1.md) và [bàn giao hiện tại](../docs/groups/handover.md).

## Chạy thử trên Windows

Chạy PowerShell từ thư mục `backend` cùng checkout với `android`. Đã kiểm tra với Node.js 26.15.0, npm 11.21.3, Express 5.3.0, SQLite 3.54.1 tích hợp trong Node. Lần đầu cài thư viện bằng `npm.cmd ci`. Sau đó chạy `npm.cmd test` để chạy test gốc của Hải cùng các test của Nam. Các test tự tạo file tạm và tự đóng server.

Thử bằng một file SQLite mới, tách biệt với tài khoản đang có. Lệnh tạo khóa bên dưới dành cho lần đầu của phiên thử này. Dùng mock để chạy cả trợ lý mà không gọi API tính phí.

```powershell
$env:HOST = '127.0.0.1'
$env:PORT = '8080'
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
$env:DATABASE_PATH = Join-Path $env:TEMP ("studytalk-" + [guid]::NewGuid() + ".sqlite")
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(32).toString('hex'))"
npm.cmd start
```

Mở PowerShell thứ hai và chạy `Invoke-RestMethod http://127.0.0.1:8080/api/health` để thấy `status = ok`. Thử [tạo nhóm và phân quyền](../docs/groups/api-3.3.md). Để thử khởi động lại, nhấn Ctrl+C trong cửa sổ server rồi chỉ chạy lại `npm.cmd start` ở đó để giữ cùng đường dẫn và khóa.

## Cấu hình và dữ liệu

- `npm.cmd start` chạy `server.js` từ `backend`. Chỉ cần tiến trình này. Chạy thêm `node account/server.cjs` sẽ khởi động bản thử độc lập của Hải trên cùng cổng.
- Đọc `.env` tùy chọn trong `backend/` hoặc biến môi trường. Mặc định `HOST=127.0.0.1`, `PORT=8080`, `DATABASE_PATH=account/dev.sqlite` theo đường dẫn thử của Hải. Đường dẫn tương đối tính từ `backend/` của worktree đang chạy. Hai worktree dùng hai đường dẫn mặc định khác nhau.
- Muốn tiếp tục dùng phiên của Account phải giữ đúng file và `JWT_SECRET` cũ, bí mật ít nhất 32 byte. Khi thiếu khóa ở chế độ phát triển, server cảnh báo và dùng khóa ngẫu nhiên cho lần chạy đó theo cách của Hải. Phiên cũ sẽ không xác minh được với khóa khác. Chế độ production yêu cầu khóa cố định. Không chia sẻ hoặc commit khóa, token, dữ liệu SQLite hay file sao lưu.
- Server mở một kết nối `DatabaseSync`, bật khóa ngoại, gọi `accountApi` để quản lý `account_users` và `account_sessions`. Khi gặp file chỉ có hai bảng Account, server sao lưu qua `VACUUM INTO` bên cạnh file gốc với đuôi `.before-groups-<UUID>.sqlite` trước khi thêm bảng. Cần bảo vệ bản sao như dữ liệu gốc. Thử trên bản sao riêng trước khi dùng dữ liệu có giá trị.
- Server có API Contacts/DIRECT và Chat văn bản. Bảng tin dùng `feed_posts`, `feed_replies` và `feed_attachments`; hỗ trợ một ảnh/tệp mỗi bài qua API có xác thực. **Tệp đính kèm trong tin nhắn Chat chưa có API**; không nhầm với tệp bảng tin. Chi tiết [bảng tin và migration](../docs/bang-tin-cong-dong.md). File demo 3.2 có bảng `users`, phiên bản lạ hoặc schema thiếu thành phần sẽ bị từ chối.
- Khi mở file 4.2 hợp lệ chưa có `ai_history`, backend tạo bản sao `.before-ai-<UUID>.sqlite` bằng VACUUM INTO, sau đó tạo bảng và chỉ mục trong transaction. Không đổi tên hay xóa bảng cũ. Bản sao chứa dữ liệu cá nhân cần bảo vệ như database gốc.
- `GET /api/health` kiểm tra khả năng đọc bảng người dùng, trả 503 khi lỗi. `GET /api/account/health` là endpoint của Hải. Các API Account, giới hạn đăng ký và đăng nhập theo IP, scrypt, JWT, hồ sơ và thu hồi từng phiên dùng trực tiếp [module Account](account/server.cjs). Emulator debug truy cập máy chủ qua `http://10.0.2.2:8080/`. Chỉ dùng HTTP cục bộ cho dữ liệu thử.

## Trợ lý học tập

Chi tiết tại [giai đoạn 6](../docs/ai/assistant-6.md) và [hợp đồng REST](../docs/api-contract.md). Dùng cùng server, JWT và SQLite. Mặc định `AI_PROVIDER=disabled`. Người đã đăng nhập vẫn có thể xem hoặc xóa lịch sử. Không có yêu cầu ngầm tới nhà cung cấp.

Các lệnh chạy thử ở trên bật `AI_PROVIDER=mock` trong `NODE_ENV=test`. Android hiển thị nhãn mô phỏng cho câu trả lời thử.

Chỉ khi chủ dự án chấp thuận chi phí, dùng `AI_PROVIDER=openai`, chọn `OPENAI_MODEL` hỗ trợ Responses API, đặt `OPENAI_API_KEY` trên server và chạy ngoài môi trường test. Không gửi khóa xuống Android, không in biến môi trường, không chép khóa vào Git. Xem [hướng dẫn nhập khóa ẩn](../docs/ai/assistant-6.md). Môi trường test vô hiệu hóa OpenAI ngay cả khi có cấu hình thật.

## Kiểm thử và ghi nhận AI

Trong thư mục này, chạy `node --test account/account.test.cjs` để thử riêng Account, `node --test tests/account-integration.test.js tests/database.test.js` để thử xác thực và nâng cấp dữ liệu, `node --test tests/groups.test.js` để thử HTTP Groups. Xem [báo cáo](../docs/groups/integration-proposal.md) để biết kết quả theo từng nhánh.

Codex hỗ trợ Nguyễn Thành Nam rà soát, tích hợp module Account có sẵn vào Express, điều chỉnh schema, viết API Groups, kiểm thử và soạn tài liệu. Mã nguồn của module Account giữ nguyên từ nhánh Thanh Hải.
