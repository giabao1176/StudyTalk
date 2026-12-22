# Quy tắc chung cho dự án StudyTalk

> **Hạn chế và việc còn lại:** đọc [docs/han-che-va-viec-can-lam.md](docs/han-che-va-viec-can-lam.md) và cập nhật theo bằng chứng sau khi sửa hoặc kiểm thử; không coi kết quả API là minh chứng hai thiết bị.

> **Tệp chat 22/12/2026:** có API và giao diện chọn/gửi/mở PNG, JPEG, WebP, PDF, TXT tối đa 4 MiB. Xem `docs/api-contract.md` và `docs/quy-uoc-co-so-du-lieu.md` để đồng bộ schema và giới hạn. Chưa có outbox bền vững, audio hoặc mốc đã đọc; không suy ra đã kiểm thử mọi thiết bị.

> **Dữ liệu dùng chung:** mọi thành viên và AI đọc [docs/quy-uoc-co-so-du-lieu.md](docs/quy-uoc-co-so-du-lieu.md) trước khi thay schema, cache, đồng bộ hay API liên quan.

> **Dữ liệu demo:** đọc [docs/du-lieu-demo.md](docs/du-lieu-demo.md). Không commit database, token hoặc mật khẩu; các máy chỉ chia sẻ thay đổi khi cùng kết nối một backend thử.

> **Việc tiếp theo:** đọc [docs/lo-trinh-hoan-thien.md](docs/lo-trinh-hoan-thien.md) để phối hợp phần việc bốn người và kiểm tra trạng thái thực tế trước khi thực hiện.

> **Trang chủ cộng đồng:** Gia Huy phụ trách toàn bộ bảng tin; giữ nguyên công việc của Hải, Nhân và Nam, không tự giao họ việc bảng tin. Trang chủ là bảng tin hỏi đáp cho các tài khoản đăng nhập. Chia sẻ AI chỉ đưa nội dung được chủ động chọn vào bản nháp, yêu cầu xác nhận trước khi đăng. Trò chuyện vẫn là tab riêng. Các quy định cũ gọi danh sách Trò chuyện là Trang chủ chỉ mang tính lịch sử.

> **Realtime và tệp bảng tin:** đã vào `main` qua PR #14 (`bc8e631`); xem [docs/bang-tin-cong-dong.md](docs/bang-tin-cong-dong.md) để biết giới hạn và kiểm thử. Tệp dùng `feed_attachments` trong SQLite chung, event `feed.changed` không chứa nội dung; không nhầm với tệp chat hay công bố file SQLite lên Git.

> Hướng dẫn áp dụng bài mẫu của thầy và phân công dữ liệu: [docs/ap-dung-course-catalog.md](docs/ap-dung-course-catalog.md). Đây là đề xuất cần nhóm thống nhất trước khi đổi kiến trúc.

> **Tích hợp Chat 20/12/2026:** nhánh `hieu-nhan` đã ghép `main` để kiểm tra Chat văn bản cùng Danh bạ/DIRECT. Chỉ coi là có trên `main` sau khi PR được merge. Sự kiện hiện dùng là `chat.message`; Room Outbox và tệp đính kèm chưa hoàn thành. Xem [hướng dẫn tích hợp](docs/tich-hop-contacts-chat.md).

> **Cập nhật trạng thái 18/12/2026:** các mốc ngày 15/12 trong tài liệu này là lịch sử. Nhánh `hieu-nhan` đã phát triển Chat văn bản, chưa tích hợp vào `main` tại thời điểm kiểm tra. Đọc [hướng dẫn tích hợp](docs/tich-hop-contacts-chat.md), giữ nguyên quyền và phần việc của các thành viên khi xử lý xung đột.

Tài liệu này là quy tắc chung bắt buộc cho nhóm bốn người xây dựng ứng dụng chat học tập StudyTalk. Các thành viên và mọi công cụ AI hỗ trợ trên từng nhánh (`thanh-hai`, `gia-huy`, `hieu-nhan`, `thanh-nam`) phải đọc và áp dụng nghiêm ngặt file này. Nếu chỉ dẫn của giảng viên hoặc quyết định mới của cả nhóm thay đổi, cập nhật tài liệu trước khi áp dụng.

> **BẮT BUỘC CHO MỌI AI TRÊN TỪNG NHÁNH:** Trước khi đề xuất hay sửa bất kỳ dòng mã nào, **phải đọc đầy đủ [docs/dong-nhat-4-nhanh.md](docs/dong-nhat-4-nhanh.md), [docs/giao-dien/quy-uoc.md](docs/giao-dien/quy-uoc.md) và [docs/api-contract.md](docs/api-contract.md)**, đồng thời chạy `git fetch origin` và `git merge origin/main` vào nhánh cá nhân để không làm lệch theme, kiến trúc, schema SQLite hoặc ghi đè công việc đã tích hợp trên `main`.

## 1. Mục tiêu và phạm vi

- Sản phẩm: ứng dụng Android chat học tập gồm tài khoản, tìm người bằng số điện thoại, chat cá nhân, chat nhóm, chia sẻ nội dung và trợ lý AI học tập.
- Ưu tiên hoàn thành các luồng chat, rồi nâng cao với đa ngôn ngữ, multimedia, tệp, xoay màn hình và AI. Mọi mô tả chức năng phải phân biệt đã làm và dự kiến.
- Dự án có ứng dụng Android và back end riêng. Các công nghệ back end, cơ sở dữ liệu, dịch vụ lưu tệp và phạm vi tìm kiếm cần được nhóm xác nhận với giảng viên; chỉ chốt một lựa chọn sau khi thống nhất.

## 2. Quy tắc làm việc với AI và thành viên

1. Trước khi viết mã, đọc README, tài liệu thiết kế, file này và mã hiện có. Kiểm tra cấu trúc, phiên bản thư viện, quy ước và hợp đồng API thực tế; không suy diễn rằng thư mục hay API đã tồn tại.
2. Xác định yêu cầu và giới hạn của tác vụ; giữ các thay đổi liên quan trong phạm vi đó. Không xóa hoặc ghi đè phần của người khác khi chưa xem và phối hợp.
3. Bám kiến trúc đã thống nhất, sử dụng thành phần chung và giải thích được lựa chọn. Không tự thêm hệ thống hoặc thư viện lớn khi chưa cần; báo cho nhóm khi cần thay đổi hợp đồng chung.
4. Hoàn thành xử lý lỗi, trường hợp rỗng và kiểm tra phù hợp với thay đổi. Ghi đúng lệnh, kết quả chạy, phần chưa kiểm tra và các điều kiện cần để tái hiện; không tự nhận đã chạy khi chưa chạy.
5. Mỗi người phải hiểu, giải thích và chịu trách nhiệm phần mình đưa vào; ghi nhận việc dùng AI trong README hoặc báo cáo theo rubric. Không bịa tác giả, kết quả test, ảnh hoặc tỷ lệ đóng góp.
6. Không tự ý push, merge, gửi nội dung, xóa dữ liệu hay triển khai lên dịch vụ ngoài nếu chưa được người dùng hoặc nhóm giao quyền rõ ràng. Tác giả và người review của từng PR phải thể hiện đóng góp thực tế.

## 3. Cấu trúc dự kiến

Khi khởi tạo kho, nhóm có thể thống nhất cấu trúc dưới đây. Đây là quy ước dự kiến; tên package và thư mục có thể đổi một lần lúc tạo khung, sau đó sửa tài liệu và áp dụng nhất quán.

```text
repository/
  AGENTS.md
  README.md
  docs/                 # hợp đồng API, quy ước UI, hướng dẫn nhóm
  android/              # dự án Android Studio
  backend/              # mã nguồn, cấu hình mẫu và test back end
```

Trong Android, nhóm tách theo tính năng như `auth`, `contacts`, `chat`, `groups`, `assistant`; mỗi tính năng quản lý màn hình, xử lý dữ liệu và test của mình. Thành phần dùng chung như xác thực, truy cập API, database và giao diện chung có một nơi khai báo. Không tạo lớp Android Service/Receiver/Provider chỉ để sắp xếp mã nếu tính năng không cần.

## 4. Công nghệ và kiến trúc Android

- Ngôn ngữ dự kiến: Java; giao diện XML/Views và View Binding. Gradle Kotlin DSL là định dạng cấu hình, không có nghĩa mã ứng dụng viết bằng Kotlin.
- Dùng một kiểu điều hướng đã thống nhất, ưu tiên Fragment/Navigation; truyền ID qua màn hình, tránh truyền toàn bộ dữ liệu lớn. Fragment giải phóng binding khi view bị hủy.
- Phân vai: View/Fragment hiển thị và chuyển thao tác; ViewModel giữ trạng thái màn hình; Repository điều phối dữ liệu; nguồn dữ liệu phụ trách API và lưu cục bộ. Không gọi mạng hoặc thao tác cơ sở dữ liệu chặn luồng giao diện.
- Dùng RecyclerView/ListAdapter cho danh sách và làm mới nhất quán. Có trạng thái đang tải, rỗng, thành công và lỗi; nút bấm phải có xử lý rõ ràng.
- Ngôn ngữ giao diện theo ngôn ngữ Android: tiếng Anh mặc định ở `res/values`, tiếng Việt ở `res/values-vi`; Android tự chọn tài nguyên. Không ép locale trong Java hoặc chỉ thêm chữ ở một bản. Khi đổi UI phải đồng bộ hai bộ khóa, giữ nguyên placeholder định dạng và tham khảo [docs/ngon-ngu.md](docs/ngon-ngu.md).
- Các lựa chọn Retrofit/OkHttp, Room, LiveData, WorkManager và WebSocket chỉ trở thành bắt buộc khi nhóm chốt khung dự án. Không yêu cầu cài đồng thời công nghệ khác có cùng vai trò nếu chưa có lý do.

## 5. Quy chuẩn đặt tên và code

- Tên lớp Java `PascalCase` như `ChatFragment`, `MessageRepository`; phương thức và biến `camelCase` như `sendMessage`, `conversationId`; hằng số `UPPER_SNAKE_CASE`.
- Tên file tài nguyên Android dùng `lower_snake_case`: `fragment_chat.xml`, `item_message.xml`, `ic_send.xml`. Mỗi ID mô tả chức năng, ví dụ `button_send`, `message_input`, `message_list`.
- Một màn hình có thể có nhiều file tương ứng; tên lớp, file XML, tên binding và package phải khớp với dự án thật. Không yêu cầu một file cho từng nút.
- Định dạng Java thống nhất 4 dấu cách, UTF-8, tên rõ nghĩa; bật định dạng của Android Studio theo thiết lập được cả nhóm chia sẻ. Không chỉnh sửa diện rộng chỉ để đổi format.
- Viết phương thức ngắn có một mục đích; tránh lặp logic; kiểm tra null và lỗi ở ranh giới dữ liệu. Không nuốt exception mà không phản hồi hoặc ghi nhận phù hợp. Comment giải thích lý do khó hiểu, không chép lại điều code đã thể hiện.
- Không viết cứng văn bản giao diện, URL môi trường, token hay khóa trong code. Mã lỗi, text, màu, kích thước và thời gian chờ dùng tài nguyên hoặc cấu hình phù hợp.

## 6. Giao diện và cách trình bày thống nhất

Giao diện chung lấy cảm hứng Auralis: đọc [docs/giao-dien/quy-uoc.md](docs/giao-dien/quy-uoc.md), [docs/dong-nhat-4-nhanh.md](docs/dong-nhat-4-nhanh.md) và dùng `android/app/src/main/res/values/study_design.xml`, `themes.xml`. Ánh xạ đầy đủ các token Material 3 từ `study_design.xml` vào `Theme.StudyTalk` để tránh ám màu tím mặc định trên thanh điều hướng và hộp thoại; thống nhất **chế độ Sáng toàn ứng dụng** (không bật Dark Mode lẻ trên từng Fragment khi `MainActivity` đang ở Light Mode). Chuẩn hóa mọi màn hình theo cùng bố cục: tiêu đề + thanh tiến trình `LinearProgressIndicator` + banner trạng thái/lỗi + thẻ `MaterialCardView` bo `24dp` viền `1dp #E7E7E4` + điều khiển bo `12dp` chạm tối thiểu `48dp` + vòng tròn Avatar chữ cái đầu `48dp` cho danh sách người/nhóm/hội thoại. Luồng mở app hướng người chưa đăng nhập về màn Đăng nhập và người có phiên hợp lệ về Trang chủ bảng tin cộng đồng; Trò chuyện là tab riêng. Điều chỉnh màn hình hiện có mà không ghi đè logic của thành viên khác.

- Màu: một màu chính, một màu phụ, màu nền, màu chữ và màu lỗi; khai báo bằng theme/colors, không để mỗi màn hình tự chọn màu.
- Chữ và đơn vị: cùng họ chữ, cấp tiêu đề/nội dung/chú thích; kích thước chữ dùng `sp`, khoảng cách dùng `dp`. Gợi ý khoảng đệm màn hình 16dp, khoảng cách nội dung 8dp hoặc 16dp; chỉ thay đổi khi giao diện cần.
- Nút và trường nhập: cùng kiểu bo góc, chiều cao, nhãn, trạng thái bật/tắt/tải/lỗi; bảo đảm vùng chạm tối thiểu 48dp × 48dp. Ví dụ nút chính cùng kiểu, nút phụ cùng kiểu.
- Văn bản: tiếng Việt rõ dấu, tài nguyên mặc định và bản dịch có cùng tên/placeholder. Mỗi màn hình hỗ trợ tiếng Việt và tiếng Anh; không khẳng định chuyển ngôn ngữ trong app nếu nhóm mới chỉ hỗ trợ theo thiết bị.
- Chat: tin của mình căn một phía, tin người khác phía còn lại; hiển thị thời gian và trạng thái gửi nhất quán. Hành động gửi ảnh, tệp, giọng nói và lỗi mạng có thông báo dễ hiểu.
- Danh sách, biểu tượng và accessibility: có rỗng/tải/lỗi; ảnh hoặc nút chỉ có biểu tượng có mô tả cho trình đọc màn hình; kiểm tra chữ và nút ở màn hình nhỏ, màn hình ngang, cỡ chữ lớn và dark mode nếu nhóm hỗ trợ.
- Trước khi ghép: chụp ảnh các màn hình, đối chiếu với `docs/giao-dien/quy-uoc.md` và nhờ một thành viên khác review. Không tự thêm hiệu ứng gây khó dùng hoặc làm khác phong cách chung.

## 7. Hợp đồng dữ liệu, API và tích hợp

- Nhóm viết `docs/api-contract.md`: địa chỉ tương đối, phương thức, yêu cầu xác thực, ví dụ dữ liệu gửi/nhận, lỗi, phân trang và người phụ trách. Hợp đồng API phải được thống nhất trước khi hai bên phụ thuộc vào nó.
- Chốt kiểu ID, thời gian, cách chuẩn hóa số điện thoại, loại tin `TEXT`/`IMAGE`/`AUDIO`/`FILE`, và trạng thái gửi; thay đổi phải cập nhật client, server, test và tài liệu trong cùng PR hoặc PR có liên kết.
- Mô hình dùng chung tối thiểu: User, Conversation, Membership, Message, Attachment. Client lưu cache theo tài khoản; server xác thực và kiểm tra quyền hội thoại trước mọi thao tác, kể cả tải tệp và WebSocket.
- Tin chờ gửi có mã `clientMessageId` ổn định; server xử lý trùng khi gửi lại. Làm rõ thứ tự, lỗi, retry và đồng bộ sau mất mạng. Không xem dữ liệu giả là dữ liệu thật trong demo.
- Tải tệp có giới hạn kích thước và loại; AI được gọi qua back end với cấu hình bí mật, có trạng thái đang xử lý/lỗi và thông báo rõ dữ liệu được gửi đi.

## 8. Bảo mật và dữ liệu

- Không commit API key bí mật, token, mật khẩu, keystore, tệp cấu hình cá nhân, dữ liệu thật của người dùng hoặc tệp môi trường; cung cấp file mẫu không chứa bí mật và hướng dẫn thiết lập. Cấu hình `.gitignore` trước commit đầu.
- Dùng HTTPS cho môi trường triển khai; chỉ cho phép HTTP phát triển nếu cấu hình riêng cho debug và giảng viên cho phép. Không in mật khẩu, token hay nội dung nhạy cảm vào log.
- Server không tin dữ liệu do client gửi; xác thực, phân quyền, kiểm tra đầu vào và quyền truy cập tệp. Không tuyên bố mã hóa đầu cuối, xác minh OTP hoặc bảo mật khác nếu chưa thực sự triển khai.

## 9. Kiểm thử và tiêu chí hoàn thành

- Mỗi PR ghi chức năng, phạm vi, cách chạy, kết quả kiểm tra và hạn chế; nếu đổi UI đính kèm ảnh. Có unit test cho logic quan trọng và xử lý sai đầu vào; dùng fake cho phần cần tách mạng hoặc database.
- Kiểm tra luồng phù hợp: hai tài khoản chat; thành viên ngoài nhóm bị từ chối; tìm theo số; ảnh/âm thanh/tệp; mất mạng và gửi lại không trùng; chuỗi tiếng Anh/tiếng Việt theo locale; AI lỗi an toàn.
- Chạy các task thực sự có trong dự án, ví dụ `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`; Windows dùng `gradlew.bat`. Chạy test back end theo README. Chỉ đánh dấu hoàn thành sau khi ghi kết quả thực tế.
- Theo rubric, bài nộp gồm mã nguồn Android và back end có `.git`, báo cáo Word, ảnh màn hình, APK; tệp ZIP theo mẫu giảng viên, không chứa thư mục build, node_modules, keystore hay keystore.properties. Hạn và điều kiện chấm theo LMS.

## 10. Git và phối hợp bốn người

- Nhánh cá nhân: `thanh-hai`, `gia-huy`, `hieu-nhan`, `thanh-nam`. Mỗi nhánh xuất phát từ `main`; thay đổi đưa vào `main` qua PR, không push trực tiếp. Xem `docs/phan-cong.md`.
- Ưu tiên chỉ dùng bốn nhánh cá nhân và `main`; không tự tạo thêm nhánh công việc. Nhánh phát sinh trước đó không phải nguồn sự thật chung; không xóa nhánh của người khác hoặc nhánh có công việc chưa tích hợp. Trước khi bắt đầu và sau mỗi lần `main` thay đổi: lưu/commit công việc, `git fetch origin`, rồi `git merge origin/main` trên nhánh cá nhân; xử lý xung đột theo nội dung thực tế, chạy kiểm tra và push nhánh cá nhân.
- `main` là nguồn chung sau khi PR được merge. Các AI phải đọc `AGENTS.md`, quy ước giao diện, mã, thay đổi liên quan trên `main` và nhánh cá nhân trước khi viết; không coi dữ liệu giả, đề xuất API hoặc code ở nhánh chưa merge là chức năng đã tích hợp. Phối hợp và cập nhật hợp đồng khi đổi model, ID, điều hướng, endpoint, xác thực hoặc cấu hình chung; không âm thầm tạo bản sao không tương thích.
- Commit và tiêu đề PR dùng `[dd/mm/yyyy] - Author - Action - Description`, theo `docs/commit-pr.md`. Commit và PR phải phản ánh công việc người tạo thực sự thực hiện; không tạo commit hình thức để làm đẹp lịch sử.
- Mỗi người cấu hình Git bằng tên và email GitHub của chính mình. Ngày và chức năng được ghi trong tiêu đề commit/PR; push đưa commit lên nhánh và không có tiêu đề riêng. Review thủ công vì chưa thiết lập kiểm tra tự động.
- Một người làm, người khác review; tác giả chạy kiểm tra phù hợp, cập nhật nhánh và xử lý conflict cùng người liên quan trước khi merge. Không ép push lên nhánh chung hoặc xóa lịch sử khi chưa được nhóm thống nhất.
- Phân công theo tên và nội dung hỗ trợ lẫn nhau ở `docs/phan-cong.md`. Mỗi người chịu trách nhiệm giao diện, logic, phần back end liên quan, test và demo. Cả nhóm điều chỉnh khối lượng theo tiến độ thực tế.

## 11. Tình trạng tích hợp & Quy chuẩn bất biến để đồng nhất 4 nhánh

Chi tiết rà soát từng file và checklist hành động cho từng nhánh nằm tại **[docs/dong-nhat-4-nhanh.md](docs/dong-nhat-4-nhanh.md)**. Mọi AI hỗ trợ nhánh cá nhân phải tuân thủ các quy chuẩn bất biến sau:

- **Trạng thái nền `main` (cập nhật 15/12/2026):** `origin/main` đã tích hợp một backend Express + SQLite duy nhất (`backend/server.js`, `backend/database/open.js`) dùng chung module Account của Hải (`account_users`, `account_sessions`), Groups REST + Room + WebSocket (`/api/realtime`) và Trợ lý AI cá nhân (`ai_history`, mock + adapter OpenAI) của Nam. Nhánh `gia-huy` đang cập nhật Danh bạ & hội thoại `DIRECT` thật qua PR. Hai nhánh `thanh-hai` và `hieu-nhan` đang chậm so với `origin/main` nên **bắt buộc `git fetch origin && git merge origin/main` trước khi sửa mã** (tuyệt đối không ghi đè làm mất `AccountViewModel.Session`, `recheckSession()` và `SessionStore.rejected()`).
- **Dùng chung 1 Server & Nâng cấp SQLite an toàn:** Chỉ chạy `npm.cmd start` từ `backend/` (không chạy `node backend/account/server.cjs` riêng lẻ). Mọi nâng cấp schema trong `backend/database/open.js` phải sao lưu `VACUUM INTO`, chạy trong `BEGIN IMMEDIATE`, kiểm tra khóa ngoại trỏ về `account_users(id)` và cập nhật regex dọn file backup trong `backend/tests/temp-db.js`.
- **Phân quyền hội thoại, Thời gian & WebSocket một chiều:**
  - `backend/services/groups.js` chỉ chấp nhận `type = 'GROUP'`. Vì vậy mọi API Chat (`messages`, `attachments`) và AI trong phòng chat **không được gọi `groups.get()`**, mà phải kiểm tra quyền trực tiếp trên bảng `memberships JOIN conversations` để chạy chung cho **cả `DIRECT` và `GROUP`**.
  - Lưu ý cột `messages.created_at` trong `backend/database/schema.sql` đang là `TEXT` chuẩn ISO-8601 UTC (`strftime('%Y-%m-%dT%H:%M:%fZ', 'now')`), khác với mili-giây Unix `INTEGER` của `ai_history`; cần đọc/ghi và chuẩn hóa JSON `createdAt` nhất quán.
  - WebSocket `/api/realtime` là kênh **một chiều Server → Client** (client gửi dữ liệu lên sẽ bị đóng mã `1008`). Mọi thao tác gửi tin/tải tệp/hỏi AI đi qua HTTP REST, sau `COMMIT` mới gọi `publish('chat....', conversationId)` trên cùng kết nối `/api/realtime`.
- **Chuẩn Android Room, Phiên & Mở Chat:** Mọi bảng Room lưu dữ liệu người dùng phải có `accountId` trong khóa chính; đọc `SessionStore.read()` trên luồng nền; gặp HTTP `401` hoặc WebSocket `4401` phải ẩn dữ liệu ngay và gọi `AccountViewModel.recheckSession()`; khi `OFFLINE` giữ cache đọc được. Mọi điểm mở phòng Chat từ Danh bạ/`DIRECT` và Nhóm/`GROUP` đều truyền `Bundle` qua `GroupChatContract.arguments(conversationId)` (UUID chữ thường). Lưu ý `testInstrumentationRunner` hiện đặt là `GroupRoomTestRunner` (kế thừa `Instrumentation`, không tự chạy `@RunWith(AndroidJUnit4.class)` thông thường).
- **Trợ lý AI dùng chung trong hội thoại/nhóm (giai đoạn sau khi Chat thật hoạt động):** Giữ nguyên `/api/ai/*` cho trợ lý cá nhân; bản dùng chung trong hội thoại kiểm tra quyền `memberships`, giới hạn tần suất theo cả `user_id` và `conversation_id`, chỉ gửi nội dung người dùng chủ động chọn kèm thông báo riêng tư, và lưu câu trả lời thành tin nhắn trong `messages` để đồng bộ cho cả nhóm.

Khi có quyết định mới, cập nhật ngay trong `AGENTS.md`, `docs/dong-nhat-4-nhanh.md` hoặc `docs/api-contract.md` trong cùng PR để không có hai tài liệu quy định trái ngược nhau.
