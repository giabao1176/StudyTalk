# Đề xuất tích hợp Groups · Giai đoạn 3.1–3.3

## Rà soát ngày 13/12/2026

**Điểm cần thống nhất trước khi viết API Groups là bảng người dùng.** Trong phép thử SQLite trong bộ nhớ, tài khoản đăng ký qua mã của Hải xác thực thành công nhưng không thể làm ADMIN. Khóa ngoại `memberships.user_id` tham chiếu `users.id` trong khi Account ghi vào `account_users.id`. Hai bảng cùng nằm trong một file vẫn gây lỗi. Xem [đề xuất 3.3 về danh tính, quyền và API](api-3.3.md). Các mục 3.1 và 3.2 bên dưới ghi lại tiến trình thiết kế.

### Đối chiếu các nhánh

Đọc các ref đã fetch bằng `git show`, `git ls-tree`, `git grep` và `git diff`, giữ nguyên nhánh `thanh-nam` tại `dabe8ed`. Backend 3.2 thuộc thư mục làm việc, chưa nằm trong commit này.

| Nhánh | Mã đã có | Ảnh hưởng khi tích hợp |
| --- | --- | --- |
| `origin/thanh-hai` · `3e87bde` | `ui/account/AccountRepository.java` dùng Retrofit và Gson. `User` là lớp lồng trong package Account với ba String `id`, `phone`, `displayName`. `backend/account/server.cjs` có đăng ký, đăng nhập, GET/PATCH hồ sơ, đăng xuất, kiểm tra phiên và health riêng. | UUID khớp hướng chung. Cần chia sẻ trạng thái phiên cho các tab. Hai lệnh chạy độc lập đều dùng `127.0.0.1:8080`. Dùng hàm `accountApi` trong một ứng dụng Express sau khi thống nhất schema. |
| `origin/gia-huy` · `a0bad3f` | `SampleContactRepository` tìm chính xác ba người Minh, An, Lan bằng số gồm 10 chữ số bắt đầu bằng 0. Danh bạ ban đầu rỗng, chống trùng theo ID. `SampleConversationRepository.getOrCreateDirect` tái dùng hội thoại theo `contactId`. | Cùng quy tắc số với Account nhưng chỉ lưu trong bộ nhớ. ID `sample-1` đến `sample-3` và `sample-direct-sample-1` không dùng cho API. `ContactsFragment.showConversation` mở AlertDialog. `Conversation(id, contactId, contactName)` còn thiếu loại, tên nhóm, quyền và số thành viên. |
| `origin/hieu-nhan` và `origin/main` · `8eb12d8` | `ChatFragment` vẫn kế thừa `PlaceholderFragment`. `MainActivity` tạo tab Chat không có ID. | Huy, Nhân và Nam cần thống nhất nơi mở Chat và khóa arguments. |
| `origin/design/auralis-shared` · `98f6c84` | `study_design.xml` và `themes.xml` giống nhánh Huy. `docs/giao-dien/quy-uoc.md` khác đoạn hướng dẫn tích hợp. Theme đổi từ Material 3 DayNight sang Light, nền ấm, chữ sans, khoảng cách 8/16/24dp, bo thẻ 24dp, điều khiển 12dp, nút cao tối thiểu 48dp. | Chưa vào main. Khi nhóm duyệt cần thử lại các dialog, thẻ, chữ lớn và tương phản của Groups. Chưa có bản tối Auralis. Lần này giữ nguyên giao diện. |
| `origin/docs/tech-stack` · `b022b1e` | Chỉ sửa `README.md`. `git merge-base --is-ancestor origin/docs/tech-stack origin/main` trả 1. Đối chiếu README trên main cũng chưa thấy phần công nghệ. | Chưa merge. Giữ nguyên bộ công nghệ định hướng. Huy và Hải cùng có thay đổi riêng trong `app/build.gradle.kts` cho RecyclerView và Retrofit/Gson. Cần đối chiếu khi tích hợp, chưa thay Gradle trên nhánh Nam. |

### Kết quả kiểm tra giai đoạn 3.2

| Kiểm tra | Kết quả tại máy phát triển |
| --- | --- |
| Trong `backend/`, `npm.cmd ls --all`, `node --check` với từng file JS của dự án và `npm.cmd test` | Node 26.15.0, npm 11.21.3, Express 5.3.0, SQLite 3.54.1. Cả 65 gói cài đặt khớp phiên bản trong lockfile. Cú pháp 11 file đạt. Trước sửa đạt 10/10. Sau bổ sung và sửa đạt 17/17, không bỏ qua ca nào. |
| Kiểm tra HTTP và độ bền dữ liệu | Hai tiến trình Node chạy lần lượt bằng `startServer(readSettings())` với `DATABASE_PATH` trỏ cùng bản sao tạm của file v1. Hai lần `GET http://127.0.0.1:8080/api/health` đều trả `200 {"status":"ok"}` và `Cache-Control: no-store`. Lần đầu nâng lên v2, chạy `seedDemo` rồi đặt tên nhóm bằng UUID ngẫu nhiên qua SQLite. Lần sau đọc lại trùng tên, ID, hai người và hai vai trò. Cả hai lần `integrity_check` trả `ok`, `foreign_key_check` trả 0 dòng. Đã đóng hai tiến trình. SHA-256 file gốc không đổi. Có ca tự động khởi động lại trong `tests/server.test.js`. |
| Thử ghép hàm xác thực riêng biệt | Nạp module từ `git show origin/thanh-hai:backend/account/server.cjs` trong bộ nhớ. Gọi trực tiếp handler với request/response giả lập và khóa tạm. Đăng ký 201, xem hồ sơ 200, đăng nhập 200, đăng xuất 200. Middleware từ chối phiên đã thu hồi với 401 và chấp nhận phiên thứ hai. Đã tái hiện lỗi khóa ngoại khi ghi thành viên. Chưa chạy luồng Account qua HTTP chung hay trên thiết bị. |
| Trong `android/`, `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --offline --rerun-tasks --console=plain` | Lần đầu sandbox chặn Gradle Wrapper. Chạy lại với bộ nhớ đệm trên máy thành công, 48 tác vụ đã chạy, tạo `app/build/outputs/apk/debug/app-debug.apk`. JUnit đạt 23/23 gồm 6 ViewModel, 12 repository và 5 lọc tên. Lint có 0 lỗi, 8 cảnh báo về SDK, phụ thuộc, manifest và tài nguyên chung. Trình biên dịch còn ghi chú API cũ ở `CreateGroupDialogFragment`. Chỉ kiểm tra mã nhánh Nam. |

Codex hỗ trợ đối chiếu nhánh, sửa backend, kiểm thử và soạn đề xuất ngày 13/12. Các API quản lý nhóm, kết nối Android với server và kiểm thử hai thiết bị còn ở giai đoạn kế hoạch.

## Điểm xuất phát trên nhánh `thanh-nam`

Khi mở tab Nhóm, Android tạo `GroupsViewModel` bằng constructor không tham số. Constructor này chọn `SampleGroupRepository`. Các Fragment lấy cùng ViewModel theo Activity nên cùng thấy danh sách và bản nháp khi xoay máy. Nhóm và bốn học viên mẫu chỉ tồn tại trong bộ nhớ của phiên ứng dụng. Xem [báo cáo giai đoạn 2](../groups-giai-doan-2.md).

`GroupRepository` mô tả bảy thao tác màn hình cần dùng: đọc danh sách nhóm, đọc một nhóm, đọc ID ứng viên, tạo nhóm, đổi tên, thêm và xóa thành viên. Constructor thứ hai của ViewModel nhận interface này. Trong unit test, một fake cung cấp dữ liệu và kết quả cho từng tình huống. Khi thao tác thành công, ViewModel đọc lại danh sách rồi phát qua `LiveData`. Khi bị từ chối, màn hình nhận mã lỗi và giữ danh sách trước đó.

Interface hiện trả kết quả đồng bộ, dùng `SampleGroup` và ID `int` cục bộ. Mã lỗi mô tả các trường hợp của prototype. Muốn đọc dữ liệu thật, nhóm cần thiết kế lại cách trả kết quả bất đồng bộ, trạng thái tải, lỗi phiên và lỗi mạng trước khi nối nguồn dữ liệu vào ViewModel. Tại thời điểm kết thúc giai đoạn 3.1, dự án mới có [phác thảo API](../api-contract.md).

## Các đề xuất chờ cả nhóm duyệt

| Phần phối hợp | Đề xuất để thảo luận | Quyết định cần chốt |
| --- | --- | --- |
| Account và Groups | Lấy người dùng hiện tại và phiên đăng nhập từ Account. Khi đổi tài khoản, bỏ dữ liệu Groups của phiên cũ. Backend xác định người thực hiện từ phiên đã xác thực. | Nơi lấy phiên, kiểu `userId`, cách báo hết phiên và phạm vi cache theo tài khoản. |
| Contacts và Groups | Contacts cung cấp ID và tên hiển thị của từng ứng viên. Groups lọc theo tên để hiển thị và dùng ID để phân biệt hai người trùng tên. | Chọn từ danh bạ hay tìm toàn hệ thống, cách tìm kiếm, phân trang và xử lý tài khoản hết khả dụng. |
| Conversation và Membership | Xem một nhóm như một `Conversation` loại nhóm. Đổi tên cập nhật tên hội thoại. Mỗi `Membership` gắn một người với hội thoại. Thêm hoặc xóa thành viên cập nhật quan hệ đó và số thành viên. Tạo nhóm cùng danh sách thành viên trong một thao tác toàn vẹn. | Kiểu và nguồn cấp ID, quan hệ giữa `groupId` và `conversationId`, tên trường, người tạo có tự tham gia hay không, quy tắc cho thành viên cuối. Mô hình và cách lưu trong database đều đang mở. |
| Quyền quản trị | Backend kiểm tra quyền với từng thao tác đọc, đổi tên, thêm và xóa. Hai màn hình Groups và Chat cần phản ánh việc tài khoản vừa bị xóa khỏi nhóm. | Ai được quản lý, có được tự xóa hoặc xóa người tạo hay không, quyền đọc lịch sử và nhận sự kiện sau khi rời nhóm. |
| Groups, Contacts và Chat | Đề xuất hai điểm vào dùng chung một cách mở Chat bằng `conversationId` do backend cấp. Chat đọc ID từ arguments và tải đúng hội thoại sau khi xoay. Tab Chat hiện mở `new ChatFragment()` chưa kèm ID. | Thống nhất kiểu ID, khóa arguments, nơi điều phối điều hướng, hành vi khi thiếu ID hoặc mất quyền với người phụ trách Chat và danh sách hội thoại. |
| API Groups | Cần các thao tác lấy danh sách, xem chi tiết và thành viên, tạo nhóm, đổi tên, thêm và xóa người. Server trả trạng thái đã lưu để Groups và danh sách hội thoại có thể cập nhật cùng kết quả. | Backend, database, đường dẫn, phương thức, xác thực, request/response, lỗi, phân trang và xử lý yêu cầu gửi lại sau timeout. |

## Thứ tự tích hợp và tiêu chí kiểm tra sau khi được duyệt

1. **Chốt hợp đồng.** Nhóm cùng ghi ví dụ thành công và lỗi cho từng thao tác vào tài liệu API chung. Thử trên giấy các trường hợp hai nhóm trùng tên, hai người trùng tên, thêm trùng, thiếu quyền và gửi lại yêu cầu tạo nhóm.
2. **Nối dữ liệu thật.** Sau khi có API chạy được, Nam bổ sung nguồn dữ liệu bất đồng bộ và cấp repository qua `ViewModelProvider.Factory` theo Activity. Kiểm tra tải chậm, xoay lúc đang tải, mất mạng và hết phiên. Giao diện chỉ báo thành công khi thao tác có kết quả xác nhận.
3. **Kiểm tra liên tính năng bằng hai tài khoản.** Tạo nhóm, đổi tên, thêm rồi xóa một người. Đối chiếu tên và số thành viên giữa Groups và danh sách hội thoại. Mở Chat từ cả hai màn hình và kiểm tra cùng một `conversationId`. Dùng tài khoản đã bị xóa để kiểm tra backend từ chối thao tác theo quyền đã chốt.
4. **Phối hợp realtime và gửi lại với Chat.** Nam và Nhân thống nhất cách thông báo thay đổi thành viên, kiểm tra quyền khi kết nối lại và dùng lại cùng `clientMessageId` khi gửi lại một tin. Tiêu chí là một tin xuất hiện đúng một lần và người mất quyền ngừng nhận sự kiện theo quy tắc đã duyệt.

**Khai báo AI giai đoạn 3.1.** Codex hỗ trợ đọc mã Groups, tách interface, bổ sung constructor nhận repository, viết unit test với fake và soạn đề xuất này. Các quyết định tích hợp trong bảng cần được nhóm xem xét trước khi triển khai.

## Giai đoạn 3.2 · Nền tảng backend thử nghiệm của Nam

**Đã chạy trên nhánh `thanh-nam`.** Node.js, JavaScript, Express 5 và SQLite trên ổ đĩa qua `node:sqlite`. Server lắng nghe cổng 8080 và cung cấp `GET /api/health`. Android vẫn chạy Java/XML, View Binding, ViewModel, LiveData và `SampleGroupRepository`. Các hợp đồng nghiệp vụ dưới đây là đề xuất ban đầu. [Cách chạy backend](../../backend/README.md) · [Phác thảo hợp đồng chung](../api-contract.md)

**Kiến trúc Nam đề xuất cho các giai đoạn sau.** Fragment gửi thao tác tới ViewModel; repository bất đồng bộ điều phối Retrofit, OkHttp và Gson để trao đổi JSON, Room lưu cache theo tài khoản. Khóa mã hóa cho dữ liệu phiên trên máy sẽ do Android Keystore quản lý. WorkManager giữ hàng đợi gửi lại với cùng `clientMessageId`. Phía server dùng Express cho HTTP, `ws` cho WebSocket chuẩn khi triển khai realtime. SQLite do tiến trình Node quản lý. Room, thư viện mạng Android, JWT thật, hàng đợi và WebSocket thuộc phần việc tiếp theo.

### Mô hình dùng để trao đổi

Đề xuất các ID đi qua API và các màn hình là **UUID dạng String**. SQLite lưu bằng `TEXT`. Mã ghi dữ liệu nghiệp vụ sau này cần sinh, kiểm tra và chuẩn hóa UUID ở biên API. Các số nguyên 1–4 trong Android chỉ có nghĩa trong phiên demo. Tên trường JSON dùng camelCase, cột SQLite dùng snake_case.

| Model | Dữ liệu và quan hệ thử nghiệm | Điểm cần duyệt |
| --- | --- | --- |
| User | `id`, `displayName`. ID người dùng là nguồn tham chiếu cho thành viên và người gửi. | Hải và Huy thống nhất hồ sơ, chuẩn hóa số điện thoại và phạm vi tìm kiếm. |
| Conversation | `id`, `type: DIRECT hoặc GROUP`, `name`. Hội thoại nhóm cần tên. Groups và Contacts dự kiến mở Chat bằng cùng `conversationId`. | Quy tắc duy nhất của một cặp DIRECT, giới hạn tên và luồng mở Chat. |
| Membership | Khóa ghép `conversationId + userId`, vai trò thử nghiệm `ADMIN` hoặc `MEMBER`. Mỗi cặp chỉ có một bản ghi. | Chuyển quyền, rời nhóm và xử lý quản trị viên cuối. |
| Message | `id`, `conversationId`, `senderId`, `clientMessageId`, `type`, `body`, `createdAt` UTC. Có khóa duy nhất theo hội thoại, người gửi và mã tin phía client. | Cùng mã với nội dung khác, thứ tự phân trang và trạng thái gửi lại. |
| Attachment | `id`, `messageId`, `storageKey` duy nhất, `mimeType`, `sizeBytes`. Bảng lưu metadata. | Nơi lưu nội dung, loại tệp, kích thước và quyền tải. |

### Xác thực và quyền đề xuất

Đề xuất các route được bảo vệ nhận `Authorization: Bearer <access-token>`. Account xác minh chữ ký JWT, thời hạn và phiên SQLite. Việc dùng `iss` và `aud` còn chờ thống nhất. Middleware lấy UUID từ kết quả xác minh rồi gán `req.auth.userId`. Các service phải kiểm tra Membership cho mỗi lần đọc, gửi tin, tải tệp và đăng ký sự kiện. Khóa ngoại kiểm tra bản ghi tham chiếu tồn tại. Service kiểm tra quyền của người gửi tại thời điểm xử lý.

Theo phương án của Nam, người tạo GROUP trở thành ADMIN, có thể đổi tên và quản lý thành viên. MEMBER đọc và gửi tin trong hội thoại đã tham gia. Tạo hội thoại và các Membership ban đầu cần cùng một giao dịch. Đề xuất từ chối thao tác khiến nhóm mất ADMIN cuối. Khi xóa một thành viên, các lần truy cập tiếp theo và kết nối realtime của người đó cần được kiểm tra lại. Cả nhóm cần duyệt các quy tắc này trước khi nối màn hình thật.

### HTTP đang chạy và ví dụ để duyệt

`GET /api/health` là endpoint hiện có. Request không cần body hoặc token. Trả `200 {"status":"ok"}` khi đọc được SQLite, hoặc `503 {"error":{"code":"DATABASE_UNAVAILABLE"}}` khi truy vấn thất bại. Các đường dẫn trong bảng sau là **đề xuất cho tương lai**.

| Thao tác dự kiến | Request | Response dự kiến |
| --- | --- | --- |
| Tạo nhóm | `POST /api/conversations` với `{"type":"GROUP","name":"Ôn Java","memberIds":["<userUuid>"]}` | `201`, ví dụ `{"id":"<conversationUuid>","type":"GROUP","name":"Ôn Java","memberCount":2}` khi có người tạo và một người được mời. |
| Xem nhóm và thành viên | `GET /api/conversations/{id}`, `GET /api/conversations/{id}/members?cursor=…` | `200` với chi tiết hội thoại hoặc `{"items":[{"userId":"<userUuid>","displayName":"Học viên mẫu","role":"MEMBER"}],"nextCursor":null}`. |
| Đổi tên | `PATCH /api/conversations/{id}` với `{"name":"Ôn XML"}` | `200` với thông tin hội thoại đã cập nhật. |
| Thêm hoặc xóa người | `PUT` hoặc `DELETE /api/conversations/{id}/members/{userId}`, body rỗng | Đề xuất `204` khi đã đạt trạng thái yêu cầu, kể cả khi client gửi lại cùng thao tác. |
| Gửi tin | `POST /api/conversations/{id}/messages` với `{"clientMessageId":"<clientUuid>","type":"TEXT","body":"Chào nhóm"}` | `201` với ID tin phía server; gửi lại cùng payload trả `200` với cùng ID. |

Các giá trị trong dấu `< >` biểu diễn UUID hoặc token cần thay khi triển khai. Đề xuất lỗi JSON thống nhất, ví dụ `{"error":{"code":"FORBIDDEN"}}`. Các mã cần duyệt gồm `400 INVALID_INPUT`, `401 UNAUTHENTICATED`, `403 FORBIDDEN`, `404 NOT_FOUND` và `409 CONFLICT` cho xung đột nghiệp vụ. Cần thống nhất khi nào che sự tồn tại của hội thoại với người ngoài và cách chống tạo nhóm trùng sau timeout.

### Điểm bàn giao

- **Hải / Account** cung cấp UUID tài khoản, vòng đời token, quy tắc hết phiên và verifier cho middleware. Đổi tài khoản phải tách cache Room và hàng đợi tương ứng.
- **Huy / Contacts** cung cấp nguồn người dùng và một đường mở hội thoại thống nhất từ danh bạ hoặc danh sách nhóm. Hai người trùng tên vẫn phân biệt bằng UUID.
- **Nhân / Chat** nhận `conversationId` trong Fragment arguments. Nhân và Nam chốt mã tin gửi lại, sự kiện đổi thành viên, xác thực WebSocket, thu hồi quyền và cách đồng bộ sau mất mạng.
- **Nam / Groups** đối chiếu thao tác hiện có với kết quả HTTP, giữ khóa nhóm ổn định và bổ sung các trạng thái tải/lỗi khi nối dữ liệu thật. Mốc tích hợp cần nhóm duyệt công nghệ, hợp đồng và quyền qua tài liệu chung trước khi các client phụ thuộc vào chúng.

**Khai báo AI giai đoạn 3.2.** Codex hỗ trợ soạn mô hình trao đổi, ví dụ HTTP, phương án phân quyền và phần bàn giao dựa trên prototype đã triển khai.
