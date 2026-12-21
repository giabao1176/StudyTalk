# Áp dụng bài Course Catalog vào StudyTalk

> Đối chiếu mã hiện tại và các thành phần Android: [doi-chieu-thanh-phan-android.md](doi-chieu-thanh-phan-android.md).

> Quy trình chi tiết về schema, migration, đồng bộ dữ liệu và xử lý conflict: [quy-uoc-co-so-du-lieu.md](quy-uoc-co-so-du-lieu.md).

> Hướng dẫn phối hợp cho 4 thành viên và AI hỗ trợ. Đối chiếu ngày 20/12/2026 với `main` tại `22b1298`, `hieu-nhan` tại `901caac`; phải fetch và kiểm tra lại trước khi làm. Đây là đề xuất công việc, không phải cam kết rằng cả nhóm đã chọn Firebase, Navigation hay hoàn thành tính năng.

## 1. Bài mẫu giúp gì?

Thầy hướng dẫn app danh sách khóa học bằng Java: nạp 100 khóa học từ JSON trong assets vào Room/SQLite trên máy, hiển thị RecyclerView, quan sát LiveData, dùng ViewModel, Navigation + Safe Args truyền `courseId`, xem chi tiết và chia sẻ bằng ACTION_SEND. StudyTalk là app chat nhiều người: kế thừa cách tổ chức và quản lý màn hình/dữ liệu phù hợp, không sao chép nguyên dữ liệu khóa học hoặc coi Room trên mỗi máy là server đồng bộ chat.

## 2. Ai phụ trách lưu trữ hiện nay?

Không có một người duy nhất phụ trách mọi dữ liệu: mỗi bạn sở hữu dữ liệu thuộc tính năng của mình; thay đổi bảng dùng chung cần phối hợp. Dữ liệu thật dùng chung hiện được backend Node.js/SQLite quản lý; Room trên Android lưu cục bộ theo tính năng. Không có Firebase đang hoạt động trong mã hiện tại.

| Người | Phần dữ liệu | Hiện trạng đã kiểm tra | Việc đề xuất tiếp theo |
| --- | --- | --- | --- |
| Hải (`thanh-hai`) | Tài khoản, phiên, hồ sơ | Account dùng `backend/account/server.cjs`, `account_users`, `account_sessions` và SessionStore trên Android; phần Account đã vào main. Nhánh riêng còn cũ, không suy diễn bạn chưa làm việc ngoài GitHub. | Đồng bộ main; phối hợp kiểm tra đăng nhập/đăng xuất, đổi tài khoản và dữ liệu cục bộ; nếu nhóm chốt dịch vụ mới thì đề xuất di chuyển xác thực, không làm song song hai nguồn phiên tùy tiện. |
| Huy (`gia-huy`) | Danh bạ, cuộc trò chuyện riêng | `ContactsDatabase`, `ContactsDao`, `SavedContact`, `DirectConversation` dùng Room/LiveData theo accountId; backend có `contacts` và `direct_conversations`. PR #6 đã vào main. | Kiểm tra cập nhật cache, tìm/thêm/xóa người, mở đúng conversationId và đổi tài khoản; phối hợp Nhân sau khi Chat được ghép. |
| Nhân (`hieu-nhan`) | Tin nhắn, lịch sử và màn Chat | Nhánh riêng đã có API và UI chat chữ, lịch sử và realtime; chưa vào main tại mốc kiểm tra. Bản nháp/tin lỗi còn trong ViewModel, chưa có hàng đợi bền vững. | Review nhánh, chuẩn bị PR; sau khi thống nhất, thiết kế Room cho tin đã đồng bộ và tin chờ, khóa theo accountId + conversationId + clientMessageId, không dùng dữ liệu mẫu như tin thật. |
| Nam (`thanh-nam`) | Nhóm, thành viên, trợ lý AI; hỗ trợ backend chung | `GroupDatabase`/`GroupDao` dùng Room theo tài khoản; Groups REST/SQLite, WebSocket, AI history backend đã vào main qua PR #5 và #7. | Giữ đồng bộ và quyền nhóm; phối hợp Nhân kiểm tra realtime và mất quyền; phối hợp migration nếu nhóm chốt dùng chung database hoặc công nghệ mới. |

## 3. Áp dụng có chọn lọc: việc cho từng bạn

### Hải — tài khoản và phiên

1. Đọc Account hiện tại và hợp đồng phiên trước khi sửa. Kiểm tra khôi phục phiên, hết hạn, từ chối phiên và đăng xuất khi có dữ liệu cache.
2. Kiểm thử A đăng nhập rồi B đăng nhập cùng máy: hồ sơ, danh bạ, nhóm và tin A không được hiện cho B. Phối hợp từng chủ sở hữu cache; không lưu mật khẩu hoặc token vào bảng Room thông thường.
3. Báo cáo cách dữ liệu tài khoản được bảo vệ và điều kiện ngoại tuyến. Khi cần thay đổi xác thực, mô tả hợp đồng và gửi PR để các bạn cập nhật.

### Huy — danh bạ và hội thoại riêng

1. Giữ `ContactsDatabase`/DAO và Repository đang có; đối chiếu mẫu thầy về Entity, DAO, LiveData và xử lý nền. Không tạo thêm database danh bạ trùng chức năng.
2. Kiểm tra danh sách/rỗng/đang tải/lỗi, thêm/xóa liên hệ, mở DIRECT từ danh bạ hoặc danh sách, quay lại và xoay màn hình. Truyền ID thật, không chuyển toàn bộ đối tượng hoặc ID mẫu.
3. Sau PR Chat, ghép và kiểm tra hai tài khoản; đối chiếu quyền, đổi phiên, mất mạng, danh bạ của A/B, tạo đồng thời không trùng. Ghi rõ test đã chạy và test chưa chạy.

### Nhân — Chat và lịch sử

1. Đồng bộ main, review xung đột với Contacts, giữ ID `conversationId` và xác thực/kiểm tra membership trên server; không coi ID từ giao diện là bằng chứng có quyền.
2. Tham khảo `Course`/DAO/LiveData để đề xuất `MessageEntity` và DAO theo accountId + conversationId, sắp xếp và phân trang nhất quán. Bổ sung Repository nối server với Room; UI quan sát dữ liệu theo vòng đời view. Chốt schema/migration trước khi thay đổi.
3. Phân biệt tin đang gửi/đã server nhận/lỗi; dùng `clientMessageId` ổn định để thử lại, không hứa đã đọc. Nếu làm outbox, xác định rõ cơ chế bền vững và xử lý đổi phiên/mất quyền; không tuyên bố có WorkManager trước khi viết và kiểm thử.
4. Thử hai người gửi/nhận, mở lại lịch sử, mất mạng/gửi lại và tài khoản thứ ba không có quyền. Tách bạch kiểm thử thật và mock.

### Nam — nhóm, đồng bộ và trợ lý

1. Giữ `GroupDatabase` và `GroupDao`; dùng Room/LiveData của mẫu làm cơ sở đối chiếu danh sách nhóm và chi tiết theo ID, không nhân đôi Room cho cùng dữ liệu.
2. Phối hợp Nhân mở chat nhóm bằng conversationId và thử thay đổi thành viên, thu hồi quyền trong lúc mở phòng, kết nối lại. REST/backend vẫn kiểm tra quyền sau reconnect.
3. Giữ lịch sử AI và nguồn AI rõ ràng; nếu cần lưu cache trên Android, đề xuất schema theo tài khoản và hành vi xóa/ngoại tuyến trước. Không tự gửi lịch sử hội thoại lên AI.

## 4. Quyết định nhóm cần chốt trước khi đổi kiến trúc

- **Lưu trữ:** phương án hiện tại là Android Room + backend SQLite. Nếu muốn không tự vận hành backend, cả nhóm đánh giá Firebase (chi phí/quota, quyền, cấu hình, đồng bộ, di chuyển Account/Contacts/Groups/Chat, kiểm thử và rubric). Firebase là dịch vụ đám mây, không phải database chỉ nằm trên điện thoại. Room đơn lẻ không đồng bộ hai điện thoại. Không tự chuyển hay xóa database hiện tại.
- **Điều hướng:** mẫu dùng Navigation Component + Safe Args; StudyTalk đang dùng FragmentManager/GroupChatContract. Chỉ áp dụng Navigation sau khi nhóm thống nhất kế hoạch di chuyển toàn bộ luồng, back stack và test; không thay MainActivity riêng lẻ gây vỡ tab. Tiếp tục truyền ID an toàn trong lúc chưa chuyển.
- **Dữ liệu mẫu:** 100 khóa học chỉ là ví dụ seeding. Không đưa danh bạ, tài khoản hoặc tin nhắn giả vào dữ liệu thật hay tự tạo người dùng thay cho đăng ký.
- **Ảnh/Intent:** Glide và ACTION_SEND chỉ bổ sung khi có yêu cầu sản phẩm; chúng không thay thế lưu trữ hoặc cơ chế gửi tin chat. Không tải ảnh người dùng từ URL mẫu.
- **Nguồn dữ liệu:** thống nhất server hay đám mây là nguồn chuẩn; Room là bản cục bộ đồng bộ có kiểm tra phiên. Kiểm tra xung đột, xóa dữ liệu, phân trang, migration và phạm vi tài khoản trước khi triển khai.

## 5. Quy trình bắt buộc cho AI và thành viên

1. Đọc `AGENTS.md`, `docs/phan-cong.md`, `docs/api-contract.md`, `docs/giao-dien/quy-uoc.md` và mã thực tế; lấy trạng thái mới bằng `git fetch origin`, giữ công việc chưa commit, rồi đồng bộ `origin/main` vào đúng nhánh cá nhân.
2. Chỉ sửa phần được phân công; phối hợp khi chạm server, schema, phiên, điều hướng hay theme dùng chung. Không xóa/ghi đè công việc của bạn khác, không force-push, không push trực tiếp main. Không tạo nhánh phụ khi chưa cần; PR từ nhánh cá nhân vào main.
3. Commit/PR theo `docs/commit-pr.md`: `[dd/mm/yyyy] - Author - Action - Description`; ghi rõ mục đích, thay đổi, lệnh đã chạy, kết quả thực tế và giới hạn. Không commit token, mật khẩu, database thật hay cấu hình cá nhân.
4. Ưu tiên hoàn thành luồng chat chữ và tích hợp trước các phần nâng cao. Chạy test backend và `testDebugUnitTest lintDebug assembleDebug`; nếu sửa giao diện, kiểm tra màn nhỏ, xoay màn hình và hai tài khoản khi thiết bị cho phép. Đánh dấu việc chưa chạy, không tự nhận đã hoàn thành.
