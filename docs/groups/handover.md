# Bàn giao Groups và trợ lý học tập sau PR #5

Nguyễn Thành Nam · 14/12/2026 · [Tài liệu ôn bảo vệ](defense-guide.md)

> **Giai đoạn 9 ngày 16/12/2026.** Xem [các lỗi đã sửa và kết quả kiểm tra trên máy Nam](phase-9.md), [lớp Java và câu hỏi bảo vệ](defense-guide.md) cùng [phần chờ Nhân và Huy](../api-contract.md#điểm-nối-groups-với-chat-và-outbox). Các mốc và số liệu 8.x bên dưới được giữ riêng để đối chiếu.

**Cập nhật 8.5 ngày 14/12/2026.** [PR #5](https://github.com/giabao1176/StudyTalk/pull/5) đã vào `main` tại `64bfb7e`. Cây Git của bản merge trùng bản sửa 8.4 `6e298ef`. Nam tiếp tục trên `thanh-nam`. Xem [mục 5](#5-hướng-dẫn-chạy-lại) để chạy từ thư mục gốc StudyTalk. Mục 7 và 8 lưu lại quá trình chuẩn bị PR.

**Cập nhật ngày 16/12/2026.** Codex đã hỗ trợ Nam khôi phục thử hai nhánh từ Git bundle trước khi xóa `integration/thanh-nam-account-3.3` trên máy và `docs/tech-stack` trên GitHub. Bản sao lưu giữ nguyên lịch sử hai nhánh tại `afc021a` và `b022b1e`. Để chạy ứng dụng, chỉ cần bản mã đã tích hợp trên `main` hoặc `thanh-nam`.

## Sửa lỗi sau review ngày 14/12/2026

| Mã | Tái hiện trên mã 8.3 | Kiểm tra sau sửa |
| --- | --- | --- |
| P1-01 | Sau khi server thu hồi phiên và ngắt kết nối đến `/me`, làm mới ở chi tiết nhóm đưa tên và danh sách thành viên trở lại từ Room. | Ứng dụng khóa theo phiên, ngắt observer và bỏ qua kết quả cũ. Kể cả gọi trực tiếp trình xử lý nút đã tắt, xoay hoặc khởi động lại khi mất mạng, dữ liệu vẫn ẩn. Mất mạng thông thường vẫn đọc được cache. |
| P1-02 | Cùng tình huống, lịch sử AI còn hiện và hai nút Gửi, Làm mới vẫn bật. | Cả WebSocket 4401 và HTTP 401 đều khóa màn hình trợ lý. Ứng dụng hủy yêu cầu, xóa bản nháp khỏi màn hình, bỏ qua callback cũ. Không xóa lịch sử hợp lệ của tài khoản. |
| P2-01 | Test JVM cho thấy kết nối đã dừng nhưng cờ hoạt động còn bật, gọi lại không tạo socket mới. | Một lần `/me` thành công sau 4401 mô phỏng dẫn đến đúng một socket mới. Tên nhóm đổi khi kết nối bị ngắt được tải lại. Phiên bị thu hồi thật trong SQLite thử không tự mở lại socket. |
| P2-02 | Provider giả có nguồn `openai` trả 201 khi thiếu header. | Thiếu, rỗng hoặc sai nguồn trả 409 trước khi gọi provider. Gửi đúng nguồn trả 201, thử lại trả 200 mà không gọi trùng. Lượt mới thứ sáu trong một phút trả 429. |

Trước sửa, hai test JVM về Room và một test về socket thất bại trong 22 test chọn lọc. Test Node mới cũng thất bại. Hai ca P1 còn tái hiện trực tiếp trên emulator. Khi kiểm tra thêm P1-01, hộp thoại xác nhận xóa vẫn hiện tên thành viên sau khi danh sách đã ẩn. Ca này thất bại trước khi bổ sung xử lý đóng hộp thoại và đạt sau sửa. Lệnh chạy lại ở mục 5.

- Backend đạt 44/44. Build debug và androidTest thành công. Lint có 0 lỗi, 15 cảnh báo. Không đổi AGP, Gradle, SDK, schema hay thư viện trong 8.4.
- JVM đạt 67/67. Trong đó 43 test dùng lớp hiện hành của Groups và AI, 18 test dùng prototype Groups (`SampleGroupRepositoryTest` và `GroupsViewModelTest`), 6 test dùng danh bạ và hội thoại mẫu. Các ca instrumentation được tính riêng.
- [Kịch bản thu hồi](../../android/tools/revocation.cjs) chạy trên emulator API 37, Express và SQLite trong bộ nhớ. Server lần lượt trả 4401 ở Groups, 4401 khi AI đang trả lời và 401 cho POST AI. Khi kiểm tra lại, server ngắt HTTP. Mỗi ca kiểm tra thêm một tiến trình Android mới khi vẫn mất mạng, rồi cho `/me` trả 401. Phiên mới phải đăng nhập lại. Bài thử kiểm tra không có kết nối mới trong thời gian bị khóa. Ngắt REST trước khi heartbeat báo thu hồi có thể kích hoạt reconnect hợp lệ.
- Hai emulator 5580 và 5582 kiểm tra Room, tạo và mời vào nhóm, đổi tên, ngắt mạng, đồng bộ bù, xóa thành viên và đổi tài khoản. Kiểm tra thêm Account khi lưu hồ sơ, đăng nhập lại, Contacts mẫu và ba chế độ AI mock. Trên 5582, chọn chờ khi System UI treo rồi chạy lại Contacts thành công. Chưa thử máy vật lý hoặc gọi OpenAI thật.
- P2-03 thuộc Gia Huy. Contacts mẫu dùng ViewModel của Activity và chưa phân vùng theo tài khoản. Ba mục P3 cần theo dõi là tách test prototype, thống nhất runner chung và cập nhật tên hồ sơ trên máy khác khi chưa có sự kiện nhóm. Bản sửa không triển khai Contacts, Chat hay Outbox.

### Lịch sử kiểm tra tích hợp 8.3 ngày 14/12/2026

Trên cây mã `0493394`, chạy các lệnh ở mục 5 trong checkout thử riêng, dùng SQLite tạm và hai phiên Medium Phone API 37 với `-read-only -no-snapshot`. Lượt này chạy đầy đủ sau lần kiểm tra nhanh 30 test tại `5c46761`.

| Hạng mục | Kết quả |
| --- | --- |
| Backend | `npm.cmd ci --offline --ignore-scripts --no-audit --no-fund` và `npm.cmd test` đạt 43/43, không bỏ qua. Bao gồm JWT, nâng cấp SQLite, phân quyền, WebSocket, mock và adapter OpenAI với HTTP giả. |
| Android | `assembleDebug` và `assembleDebugAndroidTest` thành công. `testDebugUnitTest` đạt 60/60, gồm 6 test repository mẫu của Huy. `lintDebug` có 0 lỗi, 15 cảnh báo. Công cụ đọc SDK XML báo hỗ trợ đến phiên bản 3 khi gặp phiên bản 4. Giữ nguyên bộ công cụ. |
| Room và Account | Runner trên cả hai máy đạt kiểm tra cách ly, cập nhật, rollback, xóa và phân trang sau reconnect. Kịch bản `account-recheck` trên 5580 ghi nhận một GET 200 sau PATCH và ba tín hiệu, GET 401 khi thu hồi phiên, không phát sinh GET sau đăng xuất. |
| Contacts | Trên 5582, tìm `0900000001`, thêm vào danh bạ, kiểm tra nút thêm đã tắt, mở hộp thoại và thấy một dòng trong danh sách hội thoại mẫu. Chưa có API Contacts. |
| Groups trên hai máy | `verify-groups.cjs` đạt trên 5580 và 5582. Hai tài khoản đăng ký và đăng nhập, tạo nhóm, mời qua số, nhận đổi tên, cập nhật số thành viên và đọc cache khi mất mạng. B kết nối lại, nhận tên mới, mất quyền sau khi bị xóa và không thấy lại nhóm khi server tắt. Kiểm tra cả đổi tài khoản và phiên hết hạn sau khi server chạy lại. |
| Giao diện Groups | `node tools/verify-groups.cjs $a --preview --evidence` đạt trên 5580 với tiếng Anh, nền tối và cỡ chữ 150%. Kiểm tra tên rỗng, tên dài, lọc, bàn phím và xoay ngang. Chưa đánh giá nền tối toàn ứng dụng. |
| Trợ lý | `verify-assistant.cjs` đạt với mock, ba chế độ, ngắt HTTP, thử lại, xoay, sao chép, lịch sử, xóa và đổi tài khoản. Hai lượt chụp đầu hết thời gian chờ bàn phím. Sau khi bật bàn phím ảo và chọn chờ ở hộp thoại System UI của emulator, kịch bản đạt. |

Chưa thử máy vật lý, API OpenAI tính phí, chat thật hoặc hàng đợi gửi tin. Các mục có ghi ngày 13/12 và những đề xuất nhánh trong báo cáo 3.3–7 là lịch sử. Dùng mục 5 để chạy thử và mục 8 để soạn PR.

## Cập nhật 8.2 ngày 13/12/2026

Đây là kết quả cũ từ worktree tích hợp và bộ vá 8.2. Thay đổi mã đã được lưu riêng ở `89b9fea` và có cùng nội dung với `2a7f51a` trong bản bàn giao.

- Lỗi ở `ae35022` xảy ra khi Account đang bận và `run()` bỏ qua tín hiệu hết phiên. Bản vá 07 bổ sung một cờ chờ trên luồng chính. Khi thao tác kết thúc, ViewModel lấy và xóa cờ trước khi thông báo cho observer. Nếu còn phiên có thể kiểm tra, nó dùng lại restore của Hải một lần. Đăng xuất, mất phiên hoặc worker đã đóng sẽ chặn yêu cầu bổ sung. Không giữ lại token trong cờ và không tự gia hạn JWT.
- [Test hồi quy](../../android/app/src/androidTest/java/vn/edu/course/studytalk/ui/account/AccountRecheckTest.java) chạy bằng [runner hiện có](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupRoomTestRunner.java) trên một emulator API 37 chỉ đọc và Express với SQLite trong bộ nhớ. Trước sửa, PATCH thành công nhưng thiếu GET. Sau sửa, ba tín hiệu cùng lúc chỉ tạo một GET 200. Thu hồi phiên ở server rồi báo hết phiên lúc kiểm tra tên rỗng dẫn đến GET 401 và xóa token. Đăng nhập lại và đăng xuất không tạo thêm GET. Đạt ba lần trên bản sửa.
- Chạy lại `npm.cmd test` đạt 43/43. `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline --rerun-tasks --continue --max-workers=2` đạt 54/54 test JVM, lint 0 lỗi, 20 cảnh báo. Test thiết bị tính riêng. Số 60/60 và kịch bản hai máy ở mục 4 thuộc lượt ghép thử 8.1. Không gọi OpenAI.
- Chạy lại test mới bằng backend demo tạm ở mục 5, cài hai APK vừa build trên emulator thử đã đăng xuất, sau đó dùng lệnh sau trong PowerShell có biến `$adb` và `$a` như mục 5. Dùng số điện thoại ngẫu nhiên cho tài khoản thử. Lệnh cần hiện `PASS Account recheck`.

```powershell
& $adb -s $a shell am instrument -w -e scenario account-recheck vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner
```

## 1. Mốc Git trước khi PR #5 được merge

| Mốc | Trạng thái ngày 14/12/2026 |
| --- | --- |
| `origin/main` | `671477b`. Gia Huy đã merge [Account #3](https://github.com/giabao1176/StudyTalk/pull/3) tại `30f1a54` rồi [Contacts #2](https://github.com/giabao1176/StudyTalk/pull/2) tại `671477b`. GitHub chưa ghi nhận review chính thức trên hai PR này. |
| `origin/thanh-hai` | `f6dc757`. Đã có cả hai thay đổi lint do Huy tích hợp. Bản 8.4 giữ cấu hình mạng và mã hóa, thêm cờ khóa vào SessionStore. |
| `origin/gia-huy` | `aaf2255`. SampleContactRepository và SampleConversationRepository dùng dữ liệu trong bộ nhớ. |
| `origin/hieu-nhan` | `8eb12d8`. ChatFragment vẫn kế thừa PlaceholderFragment. |
| `thanh-nam` | Tích hợp tại `0493394`, mở PR tại `38a6451`. Bản 8.4 giữ lịch sử đã công bố. |
| `integration/thanh-nam-account-3.3` | Sau `ae35022` có bản sửa phiên `89b9fea` và tài liệu `afc021a`. Các thay đổi tương ứng đã vào `main` qua `2a7f51a` và `5c46761`. |

Đã xác minh bundle và SHA-256 của bộ 8.2. Áp dụng thử cả tám bản vá lên `893dde7` bằng Git index biệt lập cho kết quả trùng mã Android và backend ở `afc021a`. Cây 8.3 giữ thêm Contacts và khai báo RecyclerView của Huy. Sửa lint của Account đã có trên main. Các file thử nghiệm `migrate-v2.js`, `seed-demo.js` và giao diện nhóm cũ chỉ còn trong lịch sử. Không dùng SQLite demo 3.2 cho server này.

## 2. Phần đã hoàn thành và ranh giới đóng góp

| Phần của Nam | Hành vi có thể kiểm tra | Mã hoặc hợp đồng |
| --- | --- | --- |
| Groups REST | Tạo nhóm kèm ADMIN, xem các nhóm của mình, chi tiết, thành viên, đổi tên, thêm và xóa MEMBER. Kiểm tra vai trò, chống trùng, rollback. | [7 API](api-3.3.md) · [Dịch vụ](../../backend/services/groups.js) |
| Tra cứu | POST số đăng ký chính xác, giới hạn theo ADMIN, chỉ trả id và tên ứng viên có thể thêm. Lọc danh sách hiện tại theo tên trên máy. | [Tra cứu thành viên](groups-4.1.md) |
| Android | Java/XML, View Binding, ViewModel, LiveData, Repository, Retrofit, Gson, OkHttp, Room phân vùng theo tài khoản. Giao diện tiếng Việt/Anh, xoay máy và nền tối trong Groups và AI. | [Android 3.4](android-3.4.md) · [Giao diện 7](ui-review-7.md) |
| Realtime | Thông báo thay đổi nhóm, kiểm tra quyền khi phát, heartbeat, thử kết nối lại và đồng bộ bù. | [WebSocket](realtime-4.2.md) · [Hợp đồng sự kiện](../api-contract.md) |
| Trợ lý | Giải thích, tóm tắt, ôn tập, thử lại, sao chép, lịch sử riêng phân trang và xóa có xác nhận. Có adapter OpenAI và provider mô phỏng. | [Trợ lý 6](../ai/assistant-6.md) · [Router](../../backend/routes/assistant.js) |

### Kiến trúc ở thời điểm bàn giao

```text
Android · tab Nhóm & AI
  Fragment / XML → ViewModel → Repository trên Executor
     ↑ LiveData                  ├─ Room (cache Groups theo tài khoản)
     └───────────────────────────┤
                                 ├─ Retrofit + Gson → OkHttp + Bearer → REST
                                 └─ OkHttp WebSocket ← sự kiện nhóm sau COMMIT

Một HTTP server · Express + ws
  /api/account/*       → accountApi của Hải → account_users, account_sessions
  /api/conversations   → requireUser → Membership → transaction Groups
  /api/realtime        → xác thực upgrade, kiểm tra phiên và quyền khi phát
  /api/ai/*            → requireUser → AiProvider → kiểm tra lại phiên → ai_history
  Các module dùng chung một kết nối DatabaseSync tới SQLite.
```

### Review tích hợp với Thanh Hải

- So với `893dde7`, cả ba blob của `backend/account/` trùng hoàn toàn, gồm server.cjs, account.test.cjs và .gitignore. [accountApi](../../backend/account/server.cjs) do Hải viết. Đăng ký, đăng nhập, scrypt, JWT HS256, đọc/sửa hồ sơ và đăng xuất đều dùng lại. [Express](../../backend/server.js) của bản tích hợp gắn `account.handler` trước các route khác, sau đó gọi `account.authenticate` qua middleware hoặc qua WebSocket. Khối `require.main === module` của Hải chỉ khởi động nếu chạy trực tiếp. Chạy duy nhất `npm.cmd start` từ backend.
- `account_users.id` là UUID String. `account_sessions(jti,userId,exp)` tham chiếu tài khoản. Server xác nhận cả chữ ký JWT, hạn và phiên. Groups dùng `memberships.user_id` và `messages.sender_id`, AI dùng `ai_history.user_id` tham chiếu trực tiếp đến `account_users.id`. Không có bảng tài khoản thứ hai.
- [Mở SQLite](../../backend/database/open.js) bật foreign_keys. Với file Account gốc hoặc file 4.2 hợp lệ thiếu bảng AI, dùng VACUUM INTO tạo bản sao có UUID trước khi nâng cấp. DDL nằm trong BEGIN IMMEDIATE, lỗi làm đóng kết nối và rollback. Không đưa file demo 3.2 có bảng users vào quy trình. Các bảng messages và attachments mới là schema. Trước khi sử dụng dữ liệu có giá trị, thử trên bản sao, bảo vệ cả file sao lưu.
- `SessionStore.read()` dùng lại Android Keystore của Hải. Sửa tương thích tại `41ccb41` chỉ thay chuỗi GCM và NoPadding bằng hằng KeyProperties, đặt includeSubdomains=false cho cấu hình mạng debug. File manifest và URL Account được giữ như nhánh Hải.
- Hải cần review [AccountViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/account/AccountViewModel.java), AccountRepository và SessionStore. `session()` tách `CHECKING`, `SIGNED_OUT`, `VALID`, `OFFLINE` và `REJECTED`. Chỉ `VALID` và `OFFLINE` cho phép thử truy cập. Khi có tín hiệu từ chối, `recheckSession()` khóa ngay. Chỉ Account đọc được token đang khóa để xác minh lại hoặc đăng xuất. Khi đang lưu hồ sơ, gộp tín hiệu và bỏ qua kết quả cũ trước khi xác minh. Không tự gia hạn JWT. Đăng xuất ngoại tuyến chỉ bảo đảm bỏ phiên trên máy.
- [Cấu hình](../../backend/config/settings.js) lấy HOST, PORT, DATABASE_PATH và JWT_SECRET. Lockfile khóa Express 5.3.0 và ws 8.23.2. Android dùng lại Retrofit và converter-gson 2.11.0. So với Hải, app/build.gradle.kts chỉ thêm Room runtime/compiler 2.8.4 và khai báo runner. PR #2 của Huy còn khai báo RecyclerView 1.3.2. Không đổi phiên bản công nghệ trong 8.1.
- Giao thức [tra cứu theo số](groups-4.1.md) là đề xuất của Nam chờ Huy và Hải review. Cần thống nhất phạm vi tìm kiếm và UUID thực trước khi tái sử dụng Contacts. Không đưa phone lên URL, không dùng ID mẫu để thêm vào nhóm.

### Hợp đồng mở Chat đề xuất cho Hiếu Nhân

[GroupChatContract](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) hiện chuyển ID từ danh sách vào chi tiết nhóm. Khi có màn hình Chat đã duyệt, Groups sẽ gọi `GroupChatContract.arguments(conversationId)` từ package ui.groups. Chat đọc `getString(GroupChatContract.CONVERSATION_ID)` từ Bundle. Khóa là `conversationId`, giá trị là UUID String chữ thường dạng chuẩn, ví dụ `9d09aa82-e04d-4a12-8541-65a4ab48162f`. Không gửi JWT, tên thành viên hay đối tượng nhóm qua Bundle.

Trước khi mở và khi tải dữ liệu, kiểm tra lại phiên và quyền trên server. 401 cần đăng nhập lại, 404 nhóm cần dừng hiển thị và loại cache. Giữ ID khi xoay, quay lại đúng nhóm. Chat sẽ cần tự kiểm tra quyền trên từng API của mình. Chưa có nút mở Chat thật, API nhắn tin hay WorkManager. Không sử dụng hộp thoại hội thoại mẫu như minh chứng gửi tin.

## 3. Lịch sử đóng góp của Nam

| Commit | Nội dung |
| --- | --- |
| `b0100b4`, `dabe8ed` | Prototype Groups, Repository và tiêm phụ thuộc ViewModel. |
| `b022b1e` | Định hướng trên `docs/tech-stack` đã được đối chiếu và cập nhật trong [README](../../README.md). |
| `9970ab4` | Backend nền tảng 3.2, đã giữ backup cục bộ. |
| `008f101` | Đồng bộ Auralis từ main vào thanh-nam. |
| `ffb7edc` | Merge thử Account vào môi trường tích hợp riêng. `3e87bde` là commit của Hải. |
| `466d94c`, `41ccb41` | API Groups dùng Account và SQLite, sau đó sửa tương thích lint riêng. |
| `dcdc64f` | JWT, REST, Room và recheckSession. |
| `f1800ae` | Tìm và thêm thành viên theo số đăng ký. |
| `2afb9c8` | WebSocket, đồng bộ sau reconnect và sessionAvailable. |
| `e038800` | Trợ lý học tập có xác thực. |
| `ae35022` | Giao diện Auralis, kiểm tra phiên, bàn phím, kiểm thử và ảnh. |
| `89b9fea` | Gộp yêu cầu kiểm tra phiên trong lúc Account bận và bổ sung test thiết bị. |
| `afc021a` | Bàn giao và hướng dẫn bảo vệ trên nhánh tích hợp. |
| `fb03fde`, `a388d47`, `8d1aefa` | Tách phần nối phiên, backend và Android của Nam trên nền main đã có Account và Contacts. |
| `2a7f51a`, `5c46761` | Đưa bản sửa phiên, test hồi quy và tài liệu sang cùng nền main. |
| `0493394` | Tích hợp các commit đã tách với lịch sử cá nhân. Không đưa commit ghép thử `ffb7edc` vào PR. |

## 4. Kết quả giai đoạn 8.1 ngày 13/12/2026

| Kiểm tra | Tích hợp `ae35022` | Thử ghép cả PR #2 và #3 với phần Nam |
| --- | --- | --- |
| `npm.cmd test` | **43/43 đạt**, 0 bỏ qua | Cùng cây backend. Dùng lại kết quả trên cùng mã, không tính thành lần chạy thứ hai. |
| `assembleDebug` và `assembleDebugAndroidTest` | Tạo được cả hai APK | Tạo được cả hai APK |
| `testDebugUnitTest` | **54/54 đạt**, 0 bỏ qua | **60/60 đạt**, 0 bỏ qua, có thêm 6 test của Huy |
| `lintDebug` | 0 lỗi, 20 cảnh báo | 0 lỗi, 23 cảnh báo |
| `verify-assistant.cjs` | Đạt trên 5580 | Đạt trên 5580 |
| `verify-groups.cjs` | Đạt trên 5580 và 5582 | Đạt trên 5580 và 5582 |

- **Backend** thử migration, rollback, JWT và thu hồi phiên, quyền ADMIN/MEMBER, giới hạn truy vấn, WebSocket và AI mock. Test đồng thời kiểm tra sự kiện nhóm vẫn đến khi câu trả lời AI đang chờ. Không gọi OpenAI thật.
- **Android** dùng hai phiên Medium Phone API 37, `-read-only -no-snapshot`, cơ sở dữ liệu SQLite tạm và JWT thử. A tạo nhóm, tra cứu và mời B qua giao diện, đổi tên, thêm người thứ ba. B mất mạng, đọc cache và đồng bộ bù khi kết nối lại. A xóa B, kiểm tra B mất nhóm cả khi ngừng server. Khởi động lại server, đổi tài khoản và thử phiên hết hạn. Kiểm tra Room trong instrumentation, AI mock qua ba chế độ, rớt HTTP, thử lại, xoay, sao chép, lịch sử, xóa và kết quả trả muộn sau đổi phiên. Hai phiên máy ảo thử đã đóng.
- **Điều kiện chạy** — Máy 5582 từng báo System UI không phản hồi khi khởi động nguội. Chọn chờ và chạy khi máy đã ổn định. Với bản ghép thử, lượt Gradle offline đầu thiếu RecyclerView 1.3.2. Chạy lại có mạng để tải đúng bản được Huy khai báo. Ba cảnh báo tăng thêm liên quan phiên bản và cách khai báo RecyclerView cùng nền của fragment_contacts. Không đổi dependency hay tắt lint. [Phân loại 20 cảnh báo ban đầu](ui-review-7.md#phân-loại-lint).
- **Phạm vi** — Bản ghép thử là cây Git dựng cục bộ để kiểm tra, không phải nhánh main hay PR đã duyệt. Không cộng số test của hai biến thể. Chưa thử Chat thật, Contacts online, OpenAI thật hoặc WorkManager.
- **Rà soát lịch sử** — Khi quét các ref cục bộ bằng `git rev-list --objects --all` và lịch sử đường dẫn, có 31 commit, 240 đường dẫn, 404 phiên bản blob. Không phát hiện database, APK, build, node_modules, key riêng, .env thật hoặc token thật theo tên, chữ ký SQLite và các mẫu văn bản đã kiểm tra. Hai chuỗi cần đọc lại là dữ liệu kiểm thử đăng nhập trong backend/account/account.test.cjs và ví dụ demo trong docs/account-hai.md. Đây là kiểm tra theo mẫu, không bảo đảm phát hiện mọi bí mật trong file nhị phân, ảnh hay đối tượng ngoài các ref. Không viết lại lịch sử.

## 5. Hướng dẫn chạy lại

### Backend test và Android

Mở PowerShell tại thư mục gốc StudyTalk, nơi có cả `android/` và `backend/`. Mở `android/` bằng Android Studio. Đã kiểm tra với Node.js 26.15.0, npm 11.21.3, JDK và Android SDK đang dùng của dự án. Với bản tải mới, chạy `npm.cmd ci` trong `backend/` để cài từ lockfile. Lệnh này thay thư mục node_modules cục bộ.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
npm.cmd test
Set-Location ..\android
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat --offline --console=plain --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue
```

Nếu máy mới thiếu dependency, bỏ `--offline` để Gradle tải đúng phiên bản đã khai báo. APK debug nằm trong `android/app/build/outputs/apk/debug/app-debug.apk`. Báo cáo lint ở `android/app/build/reports/lint-results-debug.html` và test JVM ở `android/app/build/reports/tests/testDebugUnitTest/index.html`. Các file build không thuộc Git.

### Demo thủ công miễn phí

Mở thư mục `android` trên nhánh `thanh-nam` bằng Android Studio. Chạy PowerShell mới bên dưới để tách database demo khỏi dữ liệu cá nhân, sau đó Run bản debug trên hai emulator. Nếu cổng 8080 đã có dịch vụ, kiểm tra trước khi chạy. Không khởi động thêm server thử của Account.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
$env:HOST = '127.0.0.1'
$env:PORT = '8080'
$env:DATABASE_PATH = Join-Path $env:TEMP ("studytalk-demo-" + [guid]::NewGuid() + ".sqlite")
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(32).toString('hex'))"
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
npm.cmd start
```

Ở cửa sổ khác, chạy `Invoke-RestMethod http://127.0.0.1:8080/api/health`. Android debug dùng `http://10.0.2.2:8080/`. Đăng ký A và B bằng dữ liệu thử. Mở Nhóm & AI, A tạo nhóm rồi tra chính xác số của B. Kiểm tra B thấy nhóm, đổi tên, thử ngắt mạng B, kết nối lại và xóa B. Trong trợ lý, kiểm tra nhãn mô phỏng trước khi gửi. Muốn giữ phiên khi khởi động lại, giữ nguyên cửa sổ server và chỉ chạy lại `npm.cmd start` sau Ctrl+C. Không công khai JWT_SECRET hay file SQLite.

### Instrumentation

Dừng server thủ công trước. Hai script tự mở Express ở cổng 8080 với database tạm và JWT ngẫu nhiên. Chỉ dùng hai emulator thử riêng đã đăng xuất. Script Groups điều khiển kết nối, chế độ máy bay và đăng nhập của thiết bị thử. Đổi serial theo `adb devices`. Chạy kiểm tra thu hồi trước AI và Groups. Có thể bỏ `--evidence` khi chỉ kiểm thử, như lượt 8.4.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'android')
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb devices
$a = 'emulator-5580'
$b = 'emulator-5582'
foreach ($s in $a,$b) {
    & $adb -s $s install -r -t app/build/outputs/apk/debug/app-debug.apk
    & $adb -s $s install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    & $adb -s $s shell settings put secure show_ime_with_hard_keyboard 1
    & $adb -s $s shell cmd locale set-app-locales vn.edu.course.studytalk --user 0 --locales vi-VN
    & $adb -s $s shell am instrument -w vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner
}
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
node tools/verify-groups.cjs $a --revocation
node tools/verify-assistant.cjs $a --evidence
node tools/verify-groups.cjs $a $b --evidence
```

### Bật AI thật khi đã được đồng ý chi phí

Chỉ chủ dự án nhập khóa API trong môi trường riêng phía backend. Dừng server mock, giữ cấu hình server và database thử. Làm theo [đoạn PowerShell nhập khóa ẩn](../ai/assistant-6.md#bật-openai-sau-khi-được-phép-sử-dụng-dịch-vụ-tính-phí). Chọn `NODE_ENV=development` cho demo cục bộ, `AI_PROVIDER=openai`, `OPENAI_MODEL` là model đã được cấp quyền và `OPENAI_API_KEY` nhập qua Read-Host -AsSecureString. Khởi động lại backend bằng `npm.cmd start` và tải lại màn hình trợ lý để kiểm tra nhãn OpenAI. Gửi câu hỏi có thể phát sinh phí. Không sao chép khóa vào Android, Git, ảnh, lịch sử lệnh hoặc chat. Dùng HTTPS/WSS khi triển khai ngoài môi trường thử.

Chỉ câu hỏi chủ động nhập được gửi kèm hướng dẫn cố định theo chế độ. `store=false` trong adapter không phải cam kết xóa dữ liệu ở mọi hệ thống. Khi thiếu cấu hình, POST trả 503. Không tự thay lỗi OpenAI bằng kết quả giả. Chưa kiểm tra model thật, độ trễ, chất lượng câu trả lời hoặc chi phí.

## 6. Minh chứng đã lưu

Các ảnh dưới đây là ảnh máy ảo **từ checkpoint 7**, không phải ảnh mới của lần kiểm tra 8.1. Chỉ dùng tài khoản thử. Ảnh trợ lý chứa phản hồi MockAiProvider.

| Luồng | Ảnh |
| --- | --- |
| Danh sách và tạo nhóm | [Rỗng](screenshots/7/realtime-00-empty.png) · [Tạo nhóm](screenshots/7/realtime-00-create.png) · [Báo lỗi](screenshots/7/preview-ui-invalid.png) |
| Thêm và chỉnh sửa | [Xác nhận ứng viên](screenshots/7/realtime-01-lookup.png) · [ADMIN](screenshots/7/realtime-02-admin.png) · [Đổi tên](screenshots/7/realtime-02-rename.png) |
| Hai máy | [B được thêm](screenshots/7/realtime-03-invited.png) · [Mất mạng](screenshots/7/realtime-06-offline-member.png) · [Sau reconnect](screenshots/7/realtime-07-reconnected.png) |
| Thu hồi quyền | [Hỏi trước khi xóa](screenshots/7/realtime-07-confirm.png) · [B mất quyền](screenshots/7/realtime-08-removed.png) · [Cache ADMIN](screenshots/7/realtime-09-offline.png) |
| Bố cục | [Tên dài](screenshots/7/preview-ui-long-list.png) · [Xoay ngang](screenshots/7/preview-ui-landscape.png) · [Bàn phím](screenshots/7/preview-ui-filter.png) |
| Trợ lý | [Nhập câu hỏi](screenshots/7/day-01-draft.png) · [Thử lại](screenshots/7/day-02-retry.png) · [Trả lời mock](screenshots/7/day-03-answer.png) · [Lịch sử](screenshots/7/night-04-history.png) · [Xác nhận xóa](screenshots/7/day-05-confirm.png) |

[Xem đủ 22 ảnh và cách chụp lại](ui-review-7.md#ảnh-trên-máy-ảo). Những mốc cũ hơn có [ảnh tra cứu 4.1](groups-4.1.md), [ảnh realtime 4.2](realtime-4.2.md) và [ảnh trợ lý 6](../ai/assistant-6.md).

## 7. Lịch sử chuẩn bị PR #5

- Dùng `origin/main` hiện hành làm nền. Các thay đổi lint của `41ccb41` đã có trong `f6dc757`. Không đưa lại bản vá 01 hoặc commit Account của Hải.
- Kiểm tra phần thêm vào `AccountViewModel.java` với Hải. Hai điểm nối và bản sửa khi đang bận thuộc phần Nam đề xuất. Giữ nguyên mã backend Account, Contacts, Chat và cấu hình dùng chung ngoài phần tích hợp đã mô tả.
- Cùng Huy kiểm tra API tra cứu, quyền, Room và runner. Cập nhật PR #5 từ `thanh-nam` vào `main` theo [quy ước nhóm](../commit-pr.md). Việc merge Account chưa bao gồm phê duyệt phần sửa phiên của Nam.
- Dùng các lệnh dưới ở checkout dự kiến công bố. Nếu main tiến thêm, xem lại phạm vi và chạy lại kiểm tra liên quan. Lệnh cuối phải không có diff.

```powershell
git fetch origin
git status -sb
git log --oneline origin/main..HEAD
git diff --check origin/main...HEAD
git diff --stat origin/main...HEAD
git diff --exit-code origin/main...HEAD -- backend/account android/app/src/main/java/vn/edu/course/studytalk/ui/contacts android/app/src/main/java/vn/edu/course/studytalk/ui/chat
```

## 8. Bản nháp lưu lại của PR #5

**Tiêu đề nếu mở ngày 14/12/2026** — `[14/12/2026] - ThanhNam - Add - Integrate study groups, realtime updates and study assistant`

**Mục đích** — Bổ sung quản lý nhóm học tập, đồng bộ thay đổi giữa hai thiết bị và trợ lý học tập trong tab Nhóm & AI. Dùng chung xác thực và dữ liệu Account của Thanh Hải.

**Thay đổi** — API quản lý nhóm và tra cứu theo số chính xác cho ADMIN. Android dùng Room theo tài khoản và đọc bù qua REST khi WebSocket kết nối lại. Trợ lý có ba chế độ, lưu lịch sử riêng, kiểm soát lượt hỏi và xác nhận xóa. Hỗ trợ giao diện Anh/Việt theo Auralis. Không bổ sung API Chat hay WorkManager.

**Phụ thuộc và rủi ro** — Đề nghị Hải review thông báo và kiểm tra lại phiên, Huy review quyền tra cứu và các thay đổi chung, Nhân xác nhận hợp đồng conversationId. Thử migration trên bản sao. Chat và WorkManager chưa nằm trong phạm vi bàn giao.

**Kiểm chứng 8.4 ngày 14/12/2026** — `npm.cmd test` đạt 44/44. Build debug và androidTest thành công. `testDebugUnitTest` đạt 67/67 gồm 43 test hiện hành, 18 test prototype Groups và 6 test mẫu Contacts/hội thoại. `lintDebug` có 0 lỗi, 15 cảnh báo. Hai emulator API 37 đã kiểm tra Room, Groups, WebSocket, mất mạng, đồng bộ bù và thu hồi quyền. Kịch bản 401/4401 khi mất kết nối đến `/me`, Contacts mẫu và trợ lý mock đều đạt. Nguồn OpenAI chỉ được kiểm tra với phản hồi giả.

**Minh chứng** — [Báo cáo, cách chạy và ảnh giai đoạn 7](https://github.com/giabao1176/StudyTalk/blob/thanh-nam/docs/groups/handover.md) · [Màn hình quản trị](https://github.com/giabao1176/StudyTalk/blob/thanh-nam/docs/groups/screenshots/7/realtime-02-admin.png) · [Sau khi kết nối lại](https://github.com/giabao1176/StudyTalk/blob/thanh-nam/docs/groups/screenshots/7/realtime-07-reconnected.png) · [Trợ lý mô phỏng](https://github.com/giabao1176/StudyTalk/blob/thanh-nam/docs/groups/screenshots/7/day-03-answer.png)

**Khai báo AI** — Nguyễn Thành Nam sử dụng OpenAI Codex để hỗ trợ đối chiếu Git, review mã, phát triển Groups và trợ lý, viết và chạy test, kiểm tra ảnh, tách bản vá và soạn tài liệu. Nam chịu trách nhiệm kiểm tra, hiểu và giải trình phần bàn giao. Account gốc thuộc Thanh Hải, thiết kế chung và Contacts thuộc Gia Huy, Chat thuộc Hiếu Nhân. Không có kết quả kiểm thử OpenAI trả phí.
