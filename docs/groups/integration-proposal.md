# Tích hợp Groups với Account của Thanh Hải

Ngày 13/12/2026 · Phần Groups của Nguyễn Thành Nam · Bản kiểm thử cục bộ

> Báo cáo lịch sử trước khi PR #3 và #2 vào main. Xem [bàn giao 8.3](handover.md) để chạy trên `thanh-nam` và kiểm tra phạm vi PR hiện tại.

**Quyết định của Nam.** Dùng backend Account của Hải làm nguồn duy nhất cho danh tính, hồ sơ, JWT và phiên. Giữ bảng `account_users` cùng `account_sessions`. Đề xuất cũ chuyển Account sang bảng `users` của Nam đã được thay thế. [Hợp đồng và ví dụ chạy thử](api-3.3.md) · [Cài đặt và cấu hình](../../backend/README.md)

## Kiến trúc 4.2

Trong [bản 4.2](realtime-4.2.md), HTTP server gắn thêm [WebSocket](../../backend/services/realtime.js) bằng `ws`. Groups phát tín hiệu sau COMMIT tới các phiên còn quyền. Trên Android, MainActivity giữ ViewModel kết nối trong thời gian ứng dụng ở tiền cảnh. OkHttp nhận tín hiệu, Repository đọc REST, Room cập nhật và Fragment quan sát LiveData. Các mô tả chưa có WebSocket và không thêm thư viện bên dưới thuộc checkpoint trước 4.2.

## Cập nhật 4.1

Sau fetch ngày 13/12/2026, `origin/thanh-hai` ở `893dde7` đã nhận thiết kế từ main. So với `3e87bde`, mã Account không đổi. `origin/gia-huy` tại `aef686c` dùng `SampleContactRepository`. `origin/hieu-nhan` tại `8eb12d8` chưa có đích Chat thật. [Báo cáo 4.1](groups-4.1.md) mô tả tra cứu theo số điện thoại trong Groups, thao tác thêm từ Android và hợp đồng điều hướng dự kiến.

## Phạm vi theo nhánh

| Mốc Git | Nội dung |
| --- | --- |
| `9970ab4` · `backup/thanh-nam-3.2-20261213` | Checkpoint cục bộ của toàn bộ 3.2 trước thay đổi. Giữ schema v1/v2, seed demo, test và đề xuất ban đầu để đối chiếu. |
| `origin/main` · `383a419` | Sau fetch đã có theme Auralis qua PR #1. Chưa có Account. `origin/docs/tech-stack` ở `b022b1e` vẫn tách riêng. |
| `thanh-nam` · `008f101` | Đã đồng bộ main, chỉ nhận `study_design.xml`, `themes.xml` và quy ước giao diện. Không có commit Account `3e87bde`. Android Groups dùng dữ liệu mẫu. |
| `integration/thanh-nam-account-3.3` · gốc tích hợp `ffb7edc` | Worktree `.worktrees/groups-account` trong thư mục dự án. Ghép riêng `origin/thanh-hai` tại `3e87bde` để thử Account với Groups. Các API dưới đây chỉ có trong worktree này. |

Không push hoặc mở PR từ nhánh tích hợp khi Account chưa được review. Sau khi nhóm duyệt Account trên main, đối chiếu phiên bản đã duyệt với `3e87bde`, chuyển riêng phần thay đổi của Nam rồi chạy lại toàn bộ test. Không đóng gói `.worktrees`, database, bản sao, `.env`, thư mục build hoặc node_modules vào bài nộp.

## Một server và một nguồn người dùng

Nhánh Hải cung cấp [module Account](../../backend/account/server.cjs) trên Node HTTP và SQLite cùng [ba test gốc](../../backend/account/account.test.cjs). Tại commit đã đọc, Hải chưa có Express, package.json, lockfile hay middleware Express độc lập. Worktree giữ Express 5, cấu hình và lockfile 3.2. Không thêm dependency. Cách gắn module theo [hướng dẫn của Hải](../account-hai.md).

1. [server.js](../../backend/server.js) mở một kết nối SQLite và gắn `app.use(account.handler)` trước bộ đọc JSON riêng của Groups. Handler nhận trọn đường dẫn `/api/account/...`. Chỉ chạy `npm.cmd start` trong backend tích hợp. File thử độc lập của Hải không khởi động thêm listener khi được import.
2. [open.js](../../backend/database/open.js) dùng `accountApi(db, jwtSecret)` của Hải để quản lý hai bảng Account. Với file Account cũ, sao lưu trước khi thêm bảng. File mới khởi tạo Account rồi Groups trong cùng giao dịch. Bật khóa ngoại, giữ cách dùng schema không đặt số phiên bản của Hải. File demo v1/v2 của Nam được giữ riêng và bị từ chối khi mở bằng backend này.
3. [schema.sql](../../backend/database/schema.sql) giữ Conversation, Membership, Message, Attachment. `memberships.user_id`, `messages.sender_id` và `group_creations.creator_id` tham chiếu `account_users.id`. Bảng `group_creations` gắn khóa gửi lại với người tạo và ID nhóm. Ràng buộc tên nhóm và số byte chuyển vào CHECK. Không chạy migration v2 hoặc seed tài khoản giả trong hệ thống tích hợp.
4. [require-user.js](../../backend/middleware/require-user.js) gọi `account.authenticate` bằng header Bearer nguyên vẹn. Hải xử lý scrypt, JWT HS256, thời hạn, tra phiên và đăng xuất. Adapter lấy `userId` từ phiên đã xác minh. Một phiên hợp lệ xác định người dùng. Đọc Membership mới xác định quyền ở từng nhóm.
5. [routes/groups.js](../../backend/routes/groups.js) kiểm tra trường được phép, UUID, tên, body, phân trang và chuyển lỗi thành HTTP. [services/groups.js](../../backend/services/groups.js) giữ SQL có tham số. Các thao tác ghi chạy đồng bộ trong `BEGIN IMMEDIATE`. Chỉ trả thành công sau COMMIT.

### Ví dụ giải thích khi bảo vệ

A đăng nhập và nhận JWT. Khi A gửi yêu cầu tạo nhóm kèm UUID của B, server xác định A từ phiên, tạo UUID hội thoại, thêm A với vai trò ADMIN và B với vai trò MEMBER. Nếu cấp khóa gửi lại, server lưu khóa trong cùng giao dịch. Nếu một người được mời không tồn tại, ROLLBACK hủy cả hội thoại và các thành viên đã ghi trước lỗi.

Khi B mở nhóm, câu truy vấn lọc theo UUID người gọi, UUID hội thoại và loại GROUP. A và B nhận cùng ID nhưng vai trò khác nhau. C không có Membership nên nhận 404. B đổi tên sẽ nhận 403. Khóa chính ghép ngăn hai dòng cùng người trong một nhóm. Thêm và xóa lại trả 204 khi đã đạt trạng thái mong muốn. Sau khi A xóa B, JWT của B vẫn dùng được với Account, nhưng B mất quyền truy cập nhóm ngay.

Các quy tắc về số thành viên, tạo nhóm chỉ có ADMIN, quyền xóa, mã lỗi và khóa gửi lại đang áp dụng thử trong worktree. Cần nhóm duyệt trước khi thống nhất vào [hợp đồng API chung](../api-contract.md).

## Kết quả thực tế ngày 13/12/2026

| Phạm vi | Lệnh hoặc cách chạy | Kết quả |
| --- | --- | --- |
| 3.2 trước checkpoint và sau đồng bộ main | `npm.cmd test` trong backend của `thanh-nam` | 17/17 đạt ở cả hai lần. SHA-256 của database 3.2 và bản sao trong `backend/data/backups/` trùng nhau. Năm bảng gốc đều trống. |
| Điều kiện trước bước 4 | `node --test account/account.test.cjs tests/account-integration.test.js tests/server.test.js`, sau đó `npm.cmd test` trong worktree | 8/8 rồi 19/19 đạt trước khi thêm API Groups. Đăng ký, đăng nhập, middleware thật, khóa ngoại, token sai, thu hồi từng phiên, restart và các test gốc của Hải đều đạt. |
| Nâng cấp Account | [database.test.js](../../backend/tests/database.test.js) | Tạo file Account qua handler gốc, giữ nguyên dữ liệu người dùng và phiên qua hai lần mở. Xác nhận một bản sao trước nâng cấp. Cố ý tạo xung đột chỉ mục trong file test, DDL được rollback và phiên cũ vẫn dùng được. |
| Backend tích hợp | `npm.cmd ci --offline --ignore-scripts --no-audit --no-fund` rồi `npm.cmd test` | 25/25 đạt gồm 3 test gốc của Hải, 1 test ghép Account, 11 test SQLite, 4 test server và 6 test HTTP Groups. Các test SQLite 3.2 được điều chỉnh theo schema Account. Bộ gốc vẫn chạy độc lập tại checkpoint. |
| [groups.test.js](../../backend/tests/groups.test.js) | Tạo A, B, C bằng API thật trên file test, đăng nhập lấy JWT | A và B thấy cùng nhóm, C nhận 404, MEMBER sửa bị 403, xóa ADMIN bị 409. Đã thử thêm trùng đồng thời, đổi tên, hồ sơ, xóa lặp, thu hồi quyền, JWT sai hoặc đã logout, phân trang, loại DIRECT, rollback, gửi lại sau restart và dữ liệu sai. |
| Thử độc lập bằng PowerShell | Hai tiến trình `node --env-file-if-exists=.env server.js` chạy lần lượt ở 127.0.0.1:8080 theo ví dụ trong tài liệu API | Hai lần health đều ok. A tạo Java, thêm B, C bị 404. Đổi tên thành XML và xóa B. Sau restart cùng file và khóa, phiên A vẫn dùng được với `/me` và nhóm vẫn giữ ID, tên XML, một ADMIN. Đã đóng server và dọn file thử. |
| Android `thanh-nam` | Trong `android`, `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --offline --rerun-tasks --console=plain` | Build thành công. JUnit 23/23. Lint 0 lỗi, 16 cảnh báo. |
| Android tích hợp | Cùng lệnh, bỏ `--offline` lần tải Retrofit và converter-gson 2.11.0 mà nhánh Hải đã khai báo | APK đã tạo. JUnit đạt 23/23 gồm 6 ViewModel, 12 repository và 5 lọc tên. Lint báo 3 lỗi và 24 cảnh báo. Hai lỗi WrongConstant ở `SessionStore.java:30` và thiếu includeSubdomains ở `src/debug/res/xml/account_network.xml:3`. |
| Máy ảo API 37 | Cài APK debug tích hợp trên Medium Phone chỉ đọc, không lưu snapshot. Thao tác bằng ADB và kiểm tra cây giao diện | Tạo Review33 với Learner 1, mở chi tiết, thêm người để bộ đếm tăng từ 1 lên 2, xác nhận xóa để về 1. Đổi tên Test33, trở lại danh sách thấy đúng tên và một thành viên. Đã đóng máy ảo. |

## Cập nhật sau checkpoint 3.3 và phần bàn giao

- Các lần thử chỉ dùng tài khoản mới tạo trong database test. Không có file Account thật của Hải trong worktree để thử chuyển dữ liệu cá nhân. Cần giữ đúng file và khóa cũ nếu dùng lại phiên. Bí mật của dịch vụ phải nằm ngoài Git. Không log JWT hoặc mật khẩu.
- Kết quả Android bên trên ghi nhận prototype tại checkpoint `466d94c`. [Giai đoạn 3.4](android-3.4.md) chuyển Groups của worktree tích hợp sang JWT, UUID String và Room. `SampleGroupRepository` chỉ còn trong `src/test`.
- Contacts của Huy và Chat của Nhân chưa kết nối các route này. Đề xuất khi tích hợp truyền UUID String `conversationId`, lấy danh tính từ Account và tách dữ liệu theo phiên. Chưa làm DIRECT, Chat, tệp, WebSocket hoặc AI.
- Commit riêng `41ccb41` đã sửa hai hằng `KeyProperties.BLOCK_MODE_GCM`, `KeyProperties.ENCRYPTION_PADDING_NONE` và đặt `includeSubdomains="false"` cho địa chỉ máy ảo ở debug. Kiểm tra sau sửa đạt JUnit 23/23, lint 0 lỗi và 24 cảnh báo. Giữ nguyên AGP, Gradle và SDK.

**Khai báo sử dụng AI.** Codex hỗ trợ Nguyễn Thành Nam kiểm tra Git và tạo checkpoint, đối chiếu mã của Hải, điều chỉnh nền tảng SQLite, viết adapter Express, Groups API và kiểm thử, chạy Gradle và máy ảo, soạn hướng dẫn và báo cáo. Module Account và test gốc thuộc phần Thanh Hải. Chưa ghi nhận review chính thức hoặc tỷ lệ đóng góp của từng người.
