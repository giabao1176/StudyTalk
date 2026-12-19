# Sổ ôn bảo vệ StudyTalk của Nguyễn Thành Nam

**Mốc mã nguồn ngày 16/12/2026.** PR #5 đã vào `main` tại `64bfb7e`. Commit `0d9d0bd` trên `thanh-nam` chỉ đổi tài liệu. Xem [bản sửa và kiểm thử giai đoạn 9](phase-9.md), [bàn giao](handover.md) và [điều kiện ghép Chat](../api-contract.md#điểm-nối-groups-với-chat-và-outbox).

## 1. Bài trình bày khoảng một phút

> Em phụ trách nhóm học tập, đồng bộ thay đổi nhóm và trợ lý học tập. Em dùng tài khoản và cơ chế phiên của bạn Hải. Khi mở nhóm, giao diện quan sát dữ liệu lưu trên điện thoại. Repository gọi REST để lấy trạng thái được server cho phép rồi cập nhật Room. Khi quản trị viên thêm một bạn, server lưu Membership trước rồi mới gửi thông báo WebSocket. Máy của bạn ấy đọc lại thông tin nhóm qua REST. Nếu mất mạng, ứng dụng giữ dữ liệu đã lưu, báo ngoại tuyến và đồng bộ bù khi kết nối lại. Trợ lý dùng cùng JWT, lưu lịch sử theo tài khoản ở server. Trong buổi demo này, câu trả lời có nhãn mô phỏng. Em đã kiểm thử đường đi của yêu cầu và cách ly phiên, chưa đánh giá model thật.

## 2. Lần theo một thao tác từ Android đến SQLite

**Tình huống** — Nam tạo nhóm Ôn thi Java, tra số đăng ký của Bình rồi thêm Bình. Bình mở ứng dụng trên máy thứ hai.

| Bước | File nên mở | Điểm cần giải thích |
| --- | --- | --- |
| 1. Chạm nút | [GroupInfoFragment](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupInfoFragment.java) và [AddGroupMemberDialogFragment](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/AddGroupMemberDialogFragment.java) | Fragment nhận thao tác, quan sát trạng thái, hiển thị tên ứng viên và xin xác nhận. Không tự ghi người đó vào danh sách. |
| 2. Kiểm tra điều kiện | [GroupsViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupsViewModel.java) | `lookup` kiểm tra số và nhóm. `candidate` loại mình và người đã có. `addCandidate` chỉ nhận kết quả còn phù hợp, chặn thao tác lặp khi đang bận. |
| 3. Gửi HTTP | [GroupApi](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupApi.java) và [RoomGroupsRepository](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/RoomGroupsRepository.java) | Tra cứu bằng POST, thêm bằng PUT. JWT từ SessionStore được gửi trong Authorization. PUT thành công trả 204, vì thế Repository đọc lại nhóm và thành viên. |
| 4. Kiểm tra phiên và quyền | [require-user.js](../../backend/middleware/require-user.js), [routes/groups.js](../../backend/routes/groups.js) và [services/groups.js](../../backend/services/groups.js) | Người thao tác lấy từ `req.auth.userId`. UUID trên URL là người được thêm. `get(actor, id, true)` buộc người thao tác là ADMIN. |
| 5. Ghi và báo | [schema.sql](../../backend/database/schema.sql) và [realtime.js](../../backend/services/realtime.js) | Ghi thành viên bằng prepared statement trong transaction. COMMIT xong mới phát `group.member_added` đến các phiên còn quyền. |
| 6. Máy Bình | [GroupRealtime](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupRealtime.java), [GroupDao](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupDao.java) | WebSocket báo ID nhóm, Repository xác nhận lại qua REST. DAO cập nhật Room, LiveData báo cho màn hình. Bình thấy nhóm mà không phải bấm Làm mới. |

**Câu hỏi ngược** — Nếu Bình tự gọi PUT để thêm người khác, điều gì xảy ra? Server vẫn kiểm tra vai trò. Khi Bình còn là MEMBER, API trả 403. Khi đã bị xóa, Bình không tìm được nhóm qua truy vấn Membership và nhận 404. Ẩn nút chỉ giúp người dùng thao tác đúng.

## 3. Các khái niệm cần hiểu qua mã thật

### Các lớp Java nên mở khi trình bày

| Câu chuyện demo | Lớp và phương thức cần chỉ ra |
| --- | --- |
| Hai nhóm trùng tên | `GroupListAdapter` trả ID khi chọn dòng. `GroupChatContract.arguments()` đóng gói UUID. `GroupInfoFragment` đọc ID, quan sát nhóm và thành viên theo vòng đời view. Đây là màn chi tiết nhóm. |
| Thêm thành viên | `AddGroupMemberDialogFragment` nhận số và yêu cầu xác nhận. `GroupsViewModel.lookup()` và `addCandidate()` kiểm tra quyền trên giao diện. `GroupApi` khai báo HTTP, `RoomGroupsRepository` xác minh phiên và ghi cache. |
| Dữ liệu cục bộ | `GroupDatabase` mở Room. `GroupDao.replaceGroups()` đối chiếu danh sách theo tài khoản. `replaceDetail()` thay nhóm và thành viên trong một giao dịch. `GroupConversation` và `GroupMembership` là hai entity. |
| Mất mạng | `GroupRealtimeViewModel` giữ kết nối theo Activity. `GroupRealtime` xử lý sự kiện và thời gian chờ. `RoomGroupsRepository.synchronize()` đọc lại REST sau reconnect. |
| Thu hồi phiên | `SessionStore` bảo vệ token. `AccountViewModel.recheckSession()` yêu cầu xác minh lại. `GroupsViewModel.sessionEnded()` tháo nguồn dữ liệu. `AssistantViewModel` hủy yêu cầu và xóa trạng thái hiển thị. |
| Trợ lý | `AssistantFragment` hiển thị nguồn. `AssistantViewModel` quản lý bản nháp, chế độ và lần thử. `RestAssistantRepository` gửi qua backend. `AnswerAdapter` ghi rõ nguồn từng câu trả lời. |

### MVVM, ViewModel, LiveData và Repository

- **View** gồm Fragment và XML. View Binding giúp truy cập đúng loại view. Quan sát qua `getViewLifecycleOwner()` để ngừng cập nhật khi view bị hủy. Màn hình có binding dạng trường phải thả tham chiếu và tháo adapter trong `onDestroyView()`.
- **ViewModel** giữ trạng thái như LOADING, READY, OFFLINE, bản nháp và ứng viên đang chọn. Khi xoay máy, Android có thể tạo lại view trong khi ViewModel cùng phạm vi vẫn còn. Khi tiến trình bị hệ điều hành kết thúc, dữ liệu chỉ trong ViewModel có thể mất.
- **LiveData** báo thay đổi cho observer đang hoạt động. Groups dùng MediatorLiveData để thay nguồn Room theo tài khoản và nhóm, gỡ nguồn cũ khi chuyển phiên. Một số trạng thái AI được giữ trong ViewModel và hiển thị lại khi LiveData báo thay đổi.
- **Repository** quyết định lúc đọc mạng, lúc ghi Room, cách xử lý lỗi. Network và truy vấn chặn chạy ngoài luồng UI. Groups tuần tự hóa REST, callback WebSocket và ghi Room. Cách này giảm nguy cơ GET cũ ghi đè kết quả mới nhưng một yêu cầu chậm có thể làm các yêu cầu sau phải đợi.
- **Chống kết quả đến muộn.** `generation` giúp bỏ kết quả của lần tải đã bị thay thế. Riêng với 401, `GroupsViewModel` so sánh `sessionGeneration`. Dù người dùng chuyển sang nhóm khác, 401 vẫn khóa phiên hiện tại. Đăng xuất hoặc hủy ViewModel làm mất hiệu lực callback cũ, kể cả khi đăng nhập lại cùng tài khoản. Repository còn đối chiếu token của yêu cầu với phiên hiện tại. Bỏ qua callback không tự hoàn tác giao dịch mà server đã lưu.

### REST, Retrofit, OkHttp và Gson

REST ở đây tổ chức tài nguyên theo URL và dùng phương thức HTTP cho từng thao tác. Retrofit biến interface Java có `@GET`, `@POST`, `@Header` và `@Path` thành lời gọi HTTP. OkHttp thực hiện kết nối, quản lý timeout và mở WebSocket. Gson chuyển JSON thành DTO Java và ngược lại. Repository vẫn phải kiểm tra ID, quyền, trường bắt buộc và con trỏ phân trang trước khi ghi.

| Mã | Ý nghĩa trong StudyTalk |
| --- | --- |
| 200, 201, 204 | Đọc/cập nhật thành công, tạo mới, hoặc thành công không có body. |
| 400, 413 | Dữ liệu sai hoặc body quá lớn. Sửa dữ liệu trước khi gửi lại. |
| 401 | Phiên không hợp lệ hoặc hết hạn. Account kiểm tra lại, Groups ngừng hiển thị cache của phiên bị từ chối. |
| 403, 404 | Thiếu quyền quản trị hoặc tài nguyên không khả dụng với người gọi. 404 chi tiết nhóm dẫn đến loại cache của đúng nhóm. |
| 409, 429 | Xung đột hoặc quá hạn mức. Phải xem mã lỗi cụ thể và thời gian chờ. |
| 502, 503, 504 | Ví dụ ở trợ lý gồm phản hồi nhà cung cấp lỗi, dịch vụ chưa bật và timeout. Không chuyển sang mock khi nguồn thật gặp lỗi. |

### SQLite server và Room Android

SQLite phía server là dữ liệu dùng chung. [GroupDatabase](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupDatabase.java) là database SQLite cục bộ được Room quản lý. Entity mô tả bảng, DAO khai báo truy vấn. Mỗi thiết bị có bản lưu riêng.

| Dữ liệu | Định danh và quy tắc |
| --- | --- |
| `account_users` | `id` là UUID String. Hải quản lý hồ sơ và mật khẩu đã qua scrypt với salt. |
| `account_sessions` | `jti` đại diện một phiên, `userId` trỏ đến tài khoản, `exp` là thời hạn theo giây Unix. |
| `conversations` | UUID của nhóm. Schema có DIRECT nhưng route Nam đang phục vụ GROUP. |
| `memberships` | Khóa chính ghép `conversation_id, user_id` tránh thêm trùng. Vai trò nằm trong từng nhóm. |
| `group_conversations`, `group_memberships` | Room thêm `accountId` của người đang sử dụng cache. Hai người đăng nhập trên cùng thiết bị có thể nhìn cùng UUID nhóm nhưng có quyền khác nhau. |
| `ai_history` | Câu hỏi và câu trả lời hoàn chỉnh thuộc một `user_id`. Khóa duy nhất `user_id, request_id` hỗ trợ gửi lại khi bản ghi vẫn tồn tại. Không lưu bản sao lịch sử AI trong Room. |

Khi tạo nhóm, `BEGIN IMMEDIATE` mở transaction ghi. Server thêm Conversation, thêm người tạo với vai trò ADMIN, thêm các thành viên hợp lệ và ghi khóa chống lặp nếu có. Một bước thất bại sẽ rollback cả nhóm. `COMMIT` thành công mới phát sự kiện. Trong Room, `replaceDetail` lưu thông tin nhóm và thay roster trong cùng giao dịch. Nếu tải hỏng trang hai, Repository chưa có đủ dữ liệu nên giữ cache cũ.

### JWT, Keystore và phân quyền

[Account của Hải](../../backend/account/server.cjs) tạo JWT ký HS256. Payload có `sub` là ID tài khoản, `jti` là ID phiên và `exp` là hạn dùng. Chữ ký bảo vệ tính toàn vẹn. Người có token có thể đọc payload, vì vậy không đặt mật khẩu vào đó. Server kiểm tra cả chữ ký, hạn dùng và dòng phiên tương ứng trong SQLite. Đăng xuất thành công xóa đúng jti, phiên của thiết bị khác có thể tiếp tục.

[SessionStore](../../android/app/src/main/java/vn/edu/course/studytalk/ui/account/SessionStore.java) dùng khóa AES trong Android Keystore để mã hóa JWT bằng GCM. SharedPreferences chứa IV và dữ liệu đã mã hóa. Khóa AES trên điện thoại, bí mật ký JWT trên backend và khóa gọi OpenAI là ba loại khóa có mục đích riêng. Android chỉ đọc `sub` và `exp` để chọn vùng cache khi cần. Server quyết định quyền thật.

`AccountViewModel.session()` phân biệt đang kiểm tra, chưa đăng nhập, hợp lệ, ngoại tuyến và bị từ chối. Chỉ hai trạng thái `VALID` và `OFFLINE` cho phép thử dùng dữ liệu. Sau 401 hoặc 4401, `recheckSession()` lưu cờ khóa cùng token mã hóa trước khi kiểm tra lại. Groups tháo observer Room, trợ lý bỏ lịch sử trên màn hình và hủy yêu cầu đang chạy. Mỗi ViewModel bỏ qua kết quả thuộc lượt cũ. Nếu mất mạng lúc kiểm tra, người dùng thử lại ở Tài khoản. Chỉ khi server xác nhận thành công mới mở lại và đồng bộ bù. Đăng xuất ngoại tuyến chỉ xóa phiên trên máy.

### WebSocket, heartbeat và đồng bộ bù

1. Trong lúc Activity hoạt động và có thể dùng phiên, app mở `/api/realtime` với Bearer. ViewModel của Activity giữ kết nối khi xoay. Khi thực sự xuống nền hoặc đăng xuất, kết nối được dừng.
2. Mỗi 20 giây, server kiểm tra phiên và gửi ping. Nếu đến nhịp sau vẫn chưa nhận pong, server chấm dứt kết nối. OkHttp cũng bật ping. Bài test hai máy rút heartbeat server xuống 2 giây.
3. Mất kết nối tạm thời dẫn tới thử lại sau 1, 2, 4, 8, 16 rồi tối đa 30 giây. HTTP 401 hoặc mã đóng 4401 yêu cầu kiểm tra phiên. Khi kết nối lại, app đọc đủ các trang nhóm và cập nhật những danh sách thành viên đã lưu.
4. Máy bị xóa khỏi nhóm nhận `group.invalidated` để loại dữ liệu cũ. Máy đang offline chỉ biết thay đổi quyền khi kết nối lại. WebSocket hiện chưa chuyển tin nhắn, không lưu chuỗi sự kiện để phát lại và chưa đảm bảo giao đúng một lần.

### Trợ lý học tập và bảo vệ khóa

[AssistantViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/assistant/AssistantViewModel.java) tạo `requestId` cho lượt hỏi. Thử lại giữ ID nếu bản nháp và chế độ không đổi. [REST repository](../../android/app/src/main/java/vn/edu/course/studytalk/data/assistant/RestAssistantRepository.java) dùng token của Account và kiểm tra lại token sau HTTP. Android gửi nguồn đã hiển thị qua `X-AI-Source`. Server yêu cầu giá trị `openai` khi bật OpenAI, kể cả lúc thử lại. Thiếu hoặc sai nguồn trả 409 trước khi gọi dịch vụ.

[AiProvider](../../backend/services/ai-provider.js) trong JavaScript là quy ước chung `source` và `answer({mode, question, signal})`. Mock chỉ bật rõ ràng trong môi trường test. Adapter OpenAI lấy khóa và tên model phía server. Dữ liệu học tập gửi ra ngoài chỉ có văn bản người dùng nhập, cùng chỉ dẫn cố định theo chế độ. Không tự đưa danh bạ, JWT, hồ sơ, lịch sử hay chat nhóm vào prompt.

[Router AI](../../backend/routes/assistant.js) giới hạn 4.000 ký tự hỏi, 8.000 ký tự đáp, 5 lượt tạo câu trả lời mỗi 60 giây mỗi tài khoản, một lượt đồng thời và timeout 20 giây. Cấu hình OpenAI giới hạn thêm 1.500 token đầu ra. Token của model khác ký tự văn bản và khác JWT. Khi xóa lịch sử, server hủy lượt đang chờ. Server kiểm tra lại phiên trước INSERT. Giới hạn tần suất hiện nằm trong bộ nhớ một tiến trình. Mất phản hồi trước khi lưu vẫn có thể phát sinh lượt gọi nhà cung cấp khác nếu thử lại.

## 4. Vấn đáp dự kiến

**Nếu Account đang lưu hồ sơ thì tín hiệu hết phiên đi đâu?** [AccountViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/account/AccountViewModel.java) khóa dữ liệu ngay từ tín hiệu đầu và đặt cờ `recheckPending`. Các tín hiệu trùng không tạo yêu cầu mới. Khi thao tác xong, ViewModel bỏ qua kết quả cũ rồi xác minh bằng `GET /api/account/me`. Nếu chính thao tác đang chạy trả 401 thì Account xóa token. Đăng xuất chặn yêu cầu bù. [Test hồi quy](../../android/app/src/androidTest/java/vn/edu/course/studytalk/ui/account/AccountRecheckTest.java) kiểm tra khóa khi đang bận, xác minh lại, đăng nhập lại và đăng xuất.

| Giảng viên hỏi | Ý chính Nam cần trả lời |
| --- | --- |
| Tại sao không gọi Retrofit trực tiếp trong Fragment? | Fragment có thể bị tạo lại. Repository gom logic HTTP, cache và lỗi. ViewModel giữ trạng thái nên có thể kiểm thử với repository giả và tránh cập nhật view đã hủy. |
| LiveData có tự gọi server sau khi mất mạng không? | Không. LiveData báo thay đổi cục bộ. Repository và GroupRealtime chủ động đồng bộ khi tải lại hoặc reconnect. |
| Nếu hai người cùng tên nhóm thì sao? | Điều hướng và khóa ngoại dùng UUID. Tên chỉ là thuộc tính hiển thị, đổi tên không đổi conversationId. |
| Vì sao có Room mà vẫn cần SQLite server? | Room phục vụ đọc nhanh và offline cho một thiết bị. Server thực thi quyền và chia sẻ trạng thái giữa nhiều thiết bị. |
| Nếu chỉ kiểm tra JWT còn hạn có đủ không? | Chưa đủ. Cần kiểm tra chữ ký, phiên jti còn trong SQLite và Membership ở nhóm đích. |
| Tại sao cùng tài khoản nhưng token cũ cũng bị loại? | Lần đăng nhập mới có thể có cùng sub nhưng jti khác. Callback không được mang dữ liệu hoặc quyền từ phiên trước sang phiên sau. |
| ADMIN có thể tự xóa mình không? | Hiện server bảo vệ mọi ADMIN, kể cả người tạo, do chưa có cơ chế chuyển quyền. Xóa ADMIN trả 409. |
| Bấm tạo nhóm hai lần có tạo hai nhóm không? | UI chặn khi bận. Khi thử lại cùng nội dung bằng cùng Idempotency-Key, server đối chiếu hash và trả nhóm cũ. Khóa khác là yêu cầu khác. |
| Có thể tra danh sách tất cả tài khoản không? | Không có route đó trong Groups. ADMIN nhập đúng số 10 chữ số bắt đầu bằng 0, tối đa 10 lần mỗi phút trên các nhóm của mình. Không trả số điện thoại trong kết quả. |
| Vì sao thêm thành viên dùng PUT? | Đường dẫn nêu rõ quan hệ nhóm và người. Nếu người đó đã ở trong nhóm, kết quả vẫn là 204 và không phát thêm sự kiện. UI loại ứng viên trùng trước khi thêm. |
| Tại sao phải COMMIT trước WebSocket? | Nếu phát trước, thiết bị khác có thể đọc dữ liệu chưa lưu hoặc nhận tin về thay đổi đã rollback. Nếu phát sau bị lỗi, snapshot REST khi kết nối lại sẽ bù. |
| Mạng mất trong khi A xóa B thì sao? | B có thể đọc cache cũ khi offline. Khi server xác nhận mất quyền, Room xóa nhóm của B và cascade xóa thành viên. API server đã từ chối B ngay khi giao dịch xóa hoàn tất. |
| Hai thành viên đổi chỗ, số lượng không đổi thì sao? | Đồng bộ bù còn đọc lại danh sách thành viên đã cache. So sánh số lượng đơn thuần không phát hiện việc đổi người. |
| Heartbeat khác reconnect thế nào? | Heartbeat phát hiện kết nối không còn hoạt động và kiểm tra phiên. Reconnect tạo kết nối mới sau khoảng chờ, sau đó đọc lại trạng thái. |
| Mở Chat cần truyền gì? | Chỉ chuyển UUID qua khóa conversationId. Chat phải xác nhận quyền hiện tại. Chưa có đích Chat được duyệt nên không biểu diễn gửi tin. |
| Nếu đăng xuất trong lúc AI đang trả lời? | ViewModel loại tác vụ cũ, Repository đóng call. Server kiểm tra phiên một lần nữa trước khi lưu. Nếu đáp án đã COMMIT trước lúc logout, nó thuộc lịch sử tài khoản cũ. |
| Nếu bấm xóa lịch sử khi AI đang chờ ở thiết bị khác? | DELETE lọc theo tài khoản, xóa các trang và hủy yêu cầu chờ trong tiến trình. Dữ liệu từng sao chép ra clipboard không bị xóa theo. |
| Tại sao không gọi OpenAI trực tiếp từ APK? | Khóa dự án trong APK có thể bị lấy ra. Gọi qua server cho phép kiểm tra JWT, giới hạn lượt, lọc dữ liệu và chuẩn hóa lỗi. |
| Mock chứng minh được gì? | Kiểm chứng hợp đồng HTTP, trạng thái UI, lịch sử, phân quyền, lỗi và thử lại. Chưa chứng minh độ chính xác nội dung, chi phí hay độ trễ thật. |
| Vì sao kiểm tra phiên sau khi đã nhận JSON? | Khi máy chủ đợi dữ liệu, người dùng có thể đăng xuất. Kiểm tra lại trước khi ghi hoặc gọi AI ngăn yêu cầu cũ tiếp tục. Với AI còn phải xác minh phiên sau khi chờ nhà cung cấp, kể cả khi họ báo lỗi. |
| Nếu gửi từ bản demo mà server chuyển sang OpenAI thì sao? | Server từ chối nguồn không khớp. Android giữ bản nháp và bỏ nguồn cũ. Thử lại chỉ đọc lịch sử. Người dùng cần xem nguồn mới rồi chủ động gửi. |
| Lỗi mạng sau khi AI đã lưu đáp án có tạo bản sao không? | Khi bản ghi còn tồn tại, gửi lại cùng tài khoản, nội dung và requestId sẽ nhận lại bản cũ. Nếu đã tải lịch sử có câu trả lời mới hơn từ máy khác, ViewModel giữ nguyên trang đó. Không thể cam kết nhà cung cấp chỉ tính phí một lần khi chưa lưu được kết quả. |
| Tại sao đã có bảng messages mà chưa viết Worker? | Ràng buộc duy nhất chỉ ngăn trùng hàng SQLite. Nhân và Nam còn cần chốt phản hồi khi thử lại, quyền, thứ tự tin, phân vùng Room và chính sách đăng xuất. Chưa có API Chat để Worker gọi. |
| Phần nào em làm và phần nào em dùng lại? | Em phụ trách Groups, đồng bộ nhóm, trợ lý, kiểm thử và tài liệu. Dùng lại Account của Hải và tài nguyên Auralis của Huy. Điểm nối phiên đi cùng PR #5. Contacts và Chat thuộc phần khác. Em sẽ phối hợp với Nhân về gửi lại khi có hợp đồng tin nhắn. |

## 5. Kịch bản demo tự luyện

1. Mở hai emulator thử, dùng cùng backend mock và hai tài khoản thử khác nhau. Chuẩn bị trước số đăng ký của B. Không chiếu màn hình nhập bí mật.
2. A tạo nhóm rồi tra B. Xoay khi hiện ứng viên, thêm B và quan sát danh sách B tự thay đổi. Mở chi tiết trên B để chỉ ra các nút quản trị không hiện.
3. Tắt mạng riêng trên máy B. A đổi tên nhóm. B đọc được cache cũ kèm cảnh báo. B bật lại mạng và chờ đồng bộ. A xóa B, sau đó kiểm tra B mất quyền.
4. Chọn Nhóm & AI → Trợ lý học tập. Hỏi “Vì sao Trái Đất có ngày và đêm?”. Chỉ rõ nhãn mô phỏng, đổi chế độ, mở lịch sử, thử hủy hộp thoại xóa. Chỉ xác nhận xóa khi dùng tài khoản thử dành riêng cho demo.
5. Nếu bị hỏi về kiểm thử, mở [test phân quyền](../../backend/tests/groups.test.js), [test WebSocket](../../backend/tests/realtime.test.js), [test AI](../../backend/tests/assistant.test.js), [test ViewModel Groups](../../android/app/src/test/java/vn/edu/course/studytalk/ui/groups/LiveGroupsViewModelTest.java) và [kịch bản hai thiết bị](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupDeviceFlow.java). Chọn một test, trình bày điều kiện ban đầu, hành động, kết quả mong đợi và lý do lỗi có thể xảy ra.

**Tự kiểm tra trước khi bảo vệ** — Vẽ lại đường đi của một lần thêm thành viên. Phân biệt userId của người gọi và người đích, JWT và khóa OpenAI, quyền ở server và trạng thái ở UI, dữ liệu thật của Groups và phản hồi AI mô phỏng. Nêu rõ Codex đã hỗ trợ đọc, lập trình, kiểm thử và soạn tài liệu. Nam cần tự chạy, hiểu và chịu trách nhiệm phần mình trình bày.
