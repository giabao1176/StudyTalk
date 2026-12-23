# Quy ước thống nhất và đồng bộ dữ liệu StudyTalk

> Bảng tin đã vào `main` qua PR #13 và #14, dùng `feed_posts` và `feed_replies` trong SQLite backend; người dùng đăng nhập chia sẻ cùng một server. Chi tiết schema, sao lưu và giới hạn ở [bảng tin cộng đồng](bang-tin-cong-dong.md). Không tự tạo bản sao schema trên nhánh khác.

> Tệp bảng tin dùng `feed_attachments` trong SQLite backend, không dùng bảng tệp tin nhắn `attachments`; xem quy trình backup `.before-feed-attachments-*` và giới hạn trong tài liệu bảng tin. Room cục bộ không tự đồng bộ tệp.

> Nhánh `gia-huy` bổ sung `chat_read_receipts` trên backend cho mốc đọc theo cặp hội thoại và thành viên. Khi nâng cấp database cũ, backend sao lưu `.before-read-receipts-*` trước khi tạo bảng; không commit file backup hoặc database. Các thiết bị dùng chung mốc khi kết nối cùng backend, Git chỉ đồng bộ mã và schema. Xem [hợp đồng API](api-contract.md); chưa coi thay đổi này có trên `main` trước khi merge PR.

> Công việc đang phát triển trên `gia-huy`: Room `studytalk-chat-outbox.db` lưu yêu cầu chờ theo tài khoản, hội thoại và mã gửi; bản sao tệp nằm trong thư mục riêng `files/chat-outbox`. Đây mới là lớp lưu trữ, chưa nối màn chat hay bộ gửi nền, nên chưa coi gửi lại sau khi đóng ứng dụng đã hoạt động. Không commit database hoặc bản sao tệp. Phải bảo đảm chỉ phiên đúng tài khoản được gửi, giữ nguyên mã yêu cầu, xử lý tệp mồ côi và quyền hội thoại khi nối chức năng.

> Lớp lưu trữ đã được thử bằng Room trên `emulator-5562`: dữ liệu và tệp thử còn sau khi đóng/mở database, thao tác trên một tài khoản không xóa dữ liệu tài khoản khác. Android unit test, lint và build APK đã thành công. Đây chưa phải kiểm thử gửi lại sau khi ứng dụng hoặc máy khởi động lại.

Áp dụng cho bốn thành viên và AI hỗ trợ. Mốc đối chiếu `main` **7cc3363**, ngày 20/12/2026; mã/PR mới có thể thay đổi. Đọc cùng [phân công](phan-cong.md), [hợp đồng API](api-contract.md), [hướng dẫn tích hợp](tich-hop-contacts-chat.md) và `AGENTS.md`. Trước khi sửa phải kiểm tra lại nguồn thực tế, không coi mốc lịch sử là trạng thái hiện tại.

## 1. Thống nhất: mã, cấu trúc và dữ liệu là ba việc khác nhau

- Git quản lý **mã, schema, migration, test và tài liệu**. Pull `main` không mang theo tài khoản, danh bạ hoặc tin nhắn đã tạo trên máy người khác.
- Với kiến trúc hiện tại, backend đang chạy là nguồn dữ liệu chung cho các client kết nối vào nó. Mỗi backend trỏ `DATABASE_PATH` riêng có dữ liệu riêng. Hai người chạy hai backend/SQLite độc lập không tự nhìn thấy dữ liệu nhau.
- Room là SQLite cục bộ trong từng ứng dụng/thiết bị: `studytalk-contacts.db` (danh bạ/DIRECT) và `studytalk-groups.db` (nhóm/thành viên). Chúng không tự đồng bộ giữa thiết bị. Room có thể giữ cache đã được tải, không tự bảo đảm cache mới nhất khi offline.
- Khi cần thử chung, thống nhất **một backend thử riêng**, phiên bản commit, địa chỉ và cấu hình, để hai client kết nối tới cùng server. `10.0.2.2` trong emulator trỏ về máy chạy emulator đó; với hai máy tính khác nhau phải cấu hình địa chỉ phù hợp và mạng cho phép. Backend mặc định bind `127.0.0.1`; không giả định máy khác truy cập được. Chỉ mở mạng thử đã thống nhất và có xác thực, không đưa server thử lên Internet tùy tiện.
- Mỗi người thử độc lập nên dùng file SQLite thử và tài khoản giả riêng. Không sao chép file SQLite đang mở (có thể có WAL); không dùng thư mục đồng bộ đám mây làm database dùng chung. Không commit database, backup, JWT secret, token, mật khẩu hoặc dữ liệu thật lên GitHub.

## 2. Bản đồ dữ liệu và người phối hợp

| Vùng | Mã/bảng tại mốc kiểm tra | Phối hợp chính |
| --- | --- | --- |
| Tài khoản/phiên | `backend/account/server.cjs`: `account_users`, `account_sessions`; Android `SessionStore` | Hải, phối hợp Nam và Huy khi đổi hợp đồng phiên |
| Hội thoại chung | `backend/database/schema.sql`: `conversations`, `memberships`, `group_creations` | Huy, Nhân, Nam cùng review; một ID dùng cho DIRECT hoặc GROUP |
| Danh bạ/DIRECT | `backend/database/contacts.sql`, `open.js`; Android `data/contacts/` | Huy; phối hợp Nhân khi mở chat |
| Nhóm | schema chung, `backend/services/groups.js`; Android `data/groups/` | Nam; phối hợp Nhân về membership/chat |
| Tin nhắn/attachment | Bảng `messages`/`attachments` đã có schema; API/UI Chat trên nhánh Nhân chưa vào main tại mốc kiểm tra | Nhân chủ trì; Huy/Nam review tích hợp |
| AI cá nhân | `backend/database/assistant.sql` và API `/api/ai/*` | Nam; không tự coi là AI dùng chung trong phòng chat |

Không diễn giải việc bảng `messages` tồn tại là API gửi tin đã có trên main. Các commit nhánh và PR có thể thay đổi; kiểm tra lại trước khi triển khai.

## 3. Hợp đồng định danh, quyền và đồng bộ

1. Dùng `account_users.id` làm userId của server; danh bạ, membership và tin nhắn tham chiếu cùng định danh. Server xác định người gọi từ phiên đã xác thực, không tin userId tự gửi từ client.
2. `conversationId` là UUID chuẩn chữ thường dùng chung ở danh bạ, nhóm và Chat. Truyền ID qua màn hình; backend vẫn kiểm tra membership mỗi lần đọc/ghi. `groups.get()` chỉ phục vụ GROUP, không dùng nó làm kiểm tra quyền chung cho DIRECT.
3. Với tin gửi lại, thống nhất `clientMessageId` ổn định và quy tắc chống trùng với Nhân trước khi triển khai. Không tạo ID mẫu để lưu thành tin thật. Không tự tuyên bố đã có outbox/WorkManager.
4. Room cache phải phân vùng theo `accountId` trong khóa và truy vấn; với dữ liệu theo phòng cần thêm `conversationId`. Khi đăng xuất/đổi tài khoản hoặc phiên bị từ chối, ngừng hiển thị dữ liệu không thuộc phiên. Không lưu mật khẩu/token vào bảng thông thường; giữ cơ chế SessionStore và kiểm tra lại phiên sau HTTP.
5. Trên backend hiện tại, `messages.created_at` là TEXT ISO-8601 UTC; `contacts.created_at`, `direct_conversations.created_at` và `ai_history.created_at` là số mili-giây; `account_sessions.exp` là giây Unix. Không đổi đơn vị/kiểu âm thầm. Chốt hợp đồng REST và xử lý thứ tự/phân trang trước khi đổi.
6. `/api/realtime` hiện là kênh thông báo server → client, không phải đường ghi dữ liệu. Ghi qua API, chỉ phát sau COMMIT; sau reconnect đọc bù từ nguồn chuẩn, kiểm tra quyền và xử lý sự kiện bị bỏ lỡ. Không tự công bố dữ liệu/tin nhắn qua event nếu hợp đồng không yêu cầu.

## 4. Quy trình thay schema để không mất dữ liệu

1. Trước code, fetch `origin`, giữ/commit thay đổi cá nhân và merge `origin/main` vào nhánh của mình. Đọc `schema.sql`, `contacts.sql`, `assistant.sql`, `open.js`, Account và Room liên quan; ghi đề xuất: bảng/cột, chủ sở hữu, kiểu, khóa, index, tương thích cũ, API và người review.
2. Với backend, kiểm tra cả database mới lẫn bản cũ đã có dữ liệu; thiết kế nâng cấp theo trạng thái thực tế. `open.js` hiện kiểm tra `PRAGMA user_version` bằng 0 và nâng cấp theo bảng hiện diện, có sao lưu `VACUUM INTO` trước một số nâng cấp và DDL trong transaction. **Đây không phải hệ thống migration đánh số tổng quát**: đừng tự tăng `user_version` hay dựa vào `CREATE TABLE IF NOT EXISTS` để bỏ qua schema sai. Nếu thay cơ chế, đề xuất tương thích, backup và rollback rõ ràng trong PR.
3. Với Room, hai database hiện là version 1; sửa entity/cột/index phải đánh giá tăng version và viết/test migration tương ứng. Không dùng destructive migration hay xóa dữ liệu làm cách sửa mặc định. Test nâng cấp từ database cũ có dữ liệu và khởi động lại; nếu không cần đổi schema, không tăng version hình thức.
4. Viết kiểm thử phù hợp cho tạo mới, nâng cấp, bảo toàn dữ liệu, khóa ngoại, rollback khi lỗi, gọi lại sau restart và hai tài khoản. Dùng database tạm, không dùng tài khoản thật. Ghi rõ backup chứa dữ liệu nhạy cảm và giữ cục bộ.
5. Trường hợp đổi Firebase hoặc hợp nhất các database Room là quyết định kiến trúc riêng: nhóm chốt quyền, migration, nguồn chuẩn, offline, chi phí và kế hoạch kiểm thử trước; tài liệu này không tự ủy quyền chuyển đổi.

## 5. Trước khi merge và sau khi merge

1. Trên nhánh cá nhân: `git status -sb`, `git fetch origin`, `git merge origin/main`. Khi có conflict, đọc cả hai bên và giữ chức năng của từng bạn; không chọn toàn bộ một phía. Kiểm tra đặc biệt `backend/server.js`, `backend/database/open.js`, schema SQL, `docs/api-contract.md` và Room tương ứng.
2. Kết hợp import/router theo chữ ký thực tế sau merge, giữ xác thực và thứ tự route cụ thể. Khi ghép Chat tại mốc này có conflict ở `README.md`, `backend/server.js`, `docs/api-contract.md`; cần đối chiếu lại HEAD thực tế. Không tự chép tệp `server.js` cũ từ nhánh thử.
3. Kiểm tra `git diff --check` và nội dung stage. Backend: `cd backend`, `$env:NODE_ENV='test'; $env:AI_PROVIDER='mock'; npm.cmd test`. Android: `cd android`, `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` với JDK phù hợp. Kiểm tra migration và luồng hai tài khoản nếu thay schema/đồng bộ; test skip không phải test đạt.
4. PR vào main theo [quy ước](commit-pr.md): ghi thay đổi schema/API, người phối hợp, kế hoạch upgrade/backup, lệnh/kết quả thật, giới hạn và việc chưa thử. Sau merge, các nhánh fetch và merge main; không force-push hay xóa công việc người khác.

## 6. Checklist trước khi tuyên bố đồng bộ thành công

- [ ] Hai tài khoản trên hai thiết bị kết nối cùng backend thử, cùng thấy đúng hội thoại và tin đã server nhận; người thứ ba bị từ chối.
- [ ] Đăng xuất A/đăng nhập B không hiện cache A; 401/thu hồi quyền khóa dữ liệu theo phiên.
- [ ] Ngắt mạng, reconnect và tải lại: mô tả rõ dữ liệu nào có thể cũ, các thay đổi nào thực sự được gửi lại; không nhận vơ khả năng offline chưa có.
- [ ] Tạo database mới và nâng cấp database cũ với dữ liệu thử, restart và kiểm tra không mất dữ liệu; thử rollback khi lỗi.
- [ ] Đối chiếu API, schema, Room và test cùng commit; ghi tên thiết bị, lệnh, kết quả và phần chưa thử trong PR.

Kịch bản gửi/nhận hai chiều bằng hai tài khoản lần lượt trên một máy ảo và realtime từ một client HTTP đã từng đạt ở bản ghép thử; chạy hai máy ảo đồng thời bị dừng vì thiếu RAM. Không báo đã kiểm thử hai thiết bị Android cho tới khi có kết quả thật.
# Tệp trong hội thoại — cập nhật 22/12/2026

Backend dùng `messages` và `attachments` hiện có, cùng bảng mới `chat_attachment_content` chứa tên và nội dung BLOB, khóa ngoại tới `attachments`. Hai người dùng cùng truy cập một backend mới thấy chung dữ liệu; kéo Git không sao chép dữ liệu SQLite đang chạy. Khi nâng cấp tệp hiện có, `open.js` sao lưu `VACUUM INTO` trước rồi tạo bảng trong giao dịch. Không commit cơ sở dữ liệu hoặc tệp người dùng. Cần chạy backend phiên bản mới cùng Android mới và tự sao lưu trước khi nâng cấp dữ liệu quan trọng.


## Loop UI 2.0 · Hồ sơ dùng chung Account

Chỉ áp dụng ở StudyTalk-UI. Nâng cấp bằng backend cùng phiên bản trên bản sao thử. Không trỏ thử nghiệm vào database demo. `backend/database/profiles.sql` thêm quan hệ tùy chọn 1–1 với `account_users(id)` qua `profiles.user_id` (PK, FK, ON DELETE CASCADE). Tên và số đăng nhập vẫn ở Account. username có UNIQUE COLLATE NOCASE, giá trị trống là NULL. Các trường bio, status_text, school, major, class_name, birth_date có thể NULL. show_bio mặc định 1, show_study và show_birth mặc định 0. updated_at là mili giây Unix, tăng sau mỗi lần ghi. Truy vấn thông tin dùng LEFT JOIN cho tài khoản cũ chưa có hàng profiles. Chỉ mục feed_posts_by_author phục vụ danh sách bài công khai.

open.js tạo bản sao bằng VACUUM INTO trước khi nâng cấp database cũ. Khi chỉ thiếu profiles, tên bản sao theo mẫu `<db>.before-profiles-<uuid>.sqlite`. Database thiếu nhiều mô-đun dùng bản sao của bước nâng cấp đầu tiên. DDL nằm trong giao dịch BEGIN IMMEDIATE, kiểm tra cấu trúc và khóa ngoại. Máy chủ lưu UUID ảnh tại avatar và cover. Tệp JPEG và bản thu nhỏ nằm trong thư mục riêng `<đường dẫn database>.media`. Không phục vụ tệp tĩnh và không đưa database, khóa phiên, ảnh hay bản sao vào Git. Thay ảnh ghi tệp mới trước COMMIT, dọn tệp cũ sau khi ghi thành công. Nếu tiến trình bị dừng giữa chừng có thể còn tệp rời.

Khi sao lưu, dừng ghi trên bản cần sao lưu, chụp SQLite nhất quán cùng thư mục ảnh tương ứng. Khôi phục vào đường dẫn mới, kiểm tra integrity_check và foreign_key_check, chạy đúng phiên bản server rồi mới chuyển ứng dụng sang. Không chép đè một tệp SQLite vào nơi đang chạy WAL. Xem thêm [hợp đồng API](api-contract.md).
