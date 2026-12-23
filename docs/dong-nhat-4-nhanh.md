# Rà soát toàn diện & Quy chuẩn đồng nhất 4 nhánh StudyTalk

> **Trang chủ hiện tại:** [bảng tin cộng đồng](bang-tin-cong-dong.md) cho mọi tài khoản đã đăng nhập đã vào `main` qua PR #13; realtime và tệp vào qua PR #14. Trò chuyện là tab riêng. Các đoạn dưới đây gọi Trò chuyện là Trang chủ chỉ phản ánh quyết định cũ; trạng thái nhánh trong tài liệu này là lịch sử.

> **Cập nhật 18/12/2026:** các số liệu và nhận xét về trạng thái nhánh bên dưới là ảnh chụp ngày 15/12, không phải trạng thái hiện tại. Nhánh `hieu-nhan` đã có Chat văn bản tại `f0d8eca`; nhánh `thanh-nam` có PR #7. Chat và Contacts/DIRECT vẫn cần được tích hợp, xem [tich-hop-contacts-chat.md](tich-hop-contacts-chat.md). Trong Chat của Nhân, sự kiện thực tế là `chat.message`, không phải tên minh họa `chat.message_created` bên dưới.

> **Tài liệu bắt buộc đọc cho cả 4 thành viên và mọi công cụ AI hỗ trợ trên từng nhánh (`thanh-hai`, `gia-huy`, `hieu-nhan`, `thanh-nam`).**
> Cập nhật ngày `15/12/2026` dựa trên đối chiếu trực tiếp toàn bộ mã nguồn `android/`, `backend/`, báo cáo `lintDebug` và trạng thái các nhánh trên GitHub (`origin`).

Mục tiêu của tài liệu này là chấm dứt tình trạng **mỗi nhánh làm một kiểu** (khác theme, khác luồng mở màn hình, khác cách đọc phiên, khác cách kiểm tra quyền và định dạng dữ liệu), giúp ứng dụng StudyTalk khi ghép lại nhìn và hoạt động như **một sản phẩm thống nhất từ giao diện đến backend**.

---

## 0. Quy trình bắt buộc cho AI của từng nhánh trước khi sửa bất kỳ dòng code nào

1. **Không bao giờ viết code trên nhánh cũ chưa đồng bộ `origin/main`:**
   ```bash
   git status -sb
   # Lưu hoặc commit gọn công việc đang dở trên nhánh cá nhân (nếu có), sau đó:
   git fetch origin
   git merge origin/main
   ```
   Sau khi merge `origin/main`, bắt buộc chạy kiểm tra nền trước khi làm tiếp:
   - Trong `backend/`: `npm.cmd ci` (nếu thiếu `node_modules`) rồi `$env:NODE_ENV='test'; $env:AI_PROVIDER='mock'; npm.cmd test`.
   - Trong `android/`: đặt `JAVA_HOME` trỏ tới JDK 17/21 của Android Studio (tránh JDK 8 trong `PATH`), rồi chạy `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug`.
2. **Giữ đúng phạm vi nhánh cá nhân và bảo vệ thành phần dùng chung:**
   - Chỉ dùng 4 nhánh cá nhân (`thanh-hai`, `gia-huy`, `hieu-nhan`, `thanh-nam`) và mở PR vào `main`; không tự đẻ nhánh phụ, không push thẳng lên `main`, không force-push.
   - Khi cần chạm vào file dùng chung (`MainActivity.java`, `themes.xml`, `study_design.xml`, `AccountViewModel.java`, `SessionStore.java`, `GroupChatContract.java`, `backend/server.js`, `backend/database/open.js`, `backend/database/schema.sql`, `backend/services/realtime.js`, `android/app/build.gradle.kts`), phải đọc kỹ hợp đồng ở tài liệu này và [api-contract.md](api-contract.md), **không xóa hoặc đổi chữ ký hàm mà nhánh khác đang gọi**.
3. **Phân biệt trung thực 3 trạng thái:**
   - Đã tích hợp trên `origin/main` (mốc `64bfb7e`);
   - Đang phát triển / mở PR trên nhánh cá nhân (ví dụ PR #6 và phần Danh bạ/`DIRECT` thật trên `gia-huy`);
   - Đề xuất hợp đồng chờ triển khai (Chat `messages`, `attachments`, Outbox `WorkManager`, AI dùng chung trong hội thoại).

---

## 1. Hồ sơ rà soát sâu các vấn đề & điểm lệch đang tồn tại giữa 4 nhánh

### 1.1. Lệch trạng thái Git giữa 4 nhánh trên GitHub

| Nhánh | Mốc trên `origin` | Độ lệch so với `origin/main` (`64bfb7e`) | Rủi ro trực tiếp nếu AI sửa ngay mà không đồng bộ |
| --- | --- | --- | --- |
| `origin/main` | `64bfb7e` | Nguồn chuẩn hiện hành | Đã có Account (`server.cjs`), Groups REST + Room + WebSocket (`/api/realtime`), Trợ lý AI cá nhân (`mock` + adapter `openai`), màu Auralis cơ bản và Contacts mẫu cũ. |
| `origin/thanh-hai` | `f6dc757` | **Chậm 28 commit** | **Rủi ro rất cao:** Nhánh Hải chưa có `AccountViewModel.Session` (`CHECKING`, `SIGNED_OUT`, `VALID`, `OFFLINE`, `REJECTED`), `recheckSession()` và cờ `SessionStore.rejected()` do PR #5 bổ sung trên `main`. Nếu sửa trên `thanh-hai` cũ rồi mở PR sẽ làm hỏng toàn bộ cơ chế khóa phiên của Groups, AI và Contacts. |
| `origin/hieu-nhan` | `8eb12d8` | **Chậm 33 commit (0 commit mới)** | **Rủi ro nghiêm trọng nhất:** Vẫn đang ở khung khởi tạo ngày `07/12/2026` (`ChatFragment` kế thừa `PlaceholderFragment`), chưa có Retrofit, Room, `SessionStore`, `GroupChatContract`, `schema.sql` hay theme Auralis. Bắt buộc `git merge origin/main` trước bước đầu tiên. |
| `origin/thanh-nam` | `64bfb7e` | Khớp `origin/main` | Đã hoàn chỉnh Groups & AI cá nhân, nhưng một số thành phần lẽ ra dùng chung (`Theme.StudyTalk.Groups`, `GroupsCard`, `GroupsField`, `GroupsIcon`, `GroupsNotice`, `GroupsInsets`, `GroupRoomTestRunner`) đang đóng cục bộ trong gói `groups`. |
| `origin/gia-huy` | `2fbe96c` | Đi trước `main` 2 commit (PR #6) | Đã đồng bộ `origin/main`; PR #6 sửa xóa dữ liệu mẫu khi đổi phiên đang chờ merge, và nhánh làm việc tiếp theo chuyển Contacts & hội thoại `DIRECT` sang REST + Room thật. |

### 1.2. Lệch Giao diện, Theme, Chế độ Sáng/Tối & Luồng Trang chủ (UI/UX)

1. **Một ứng dụng nhưng tồn tại 2 tầng Theme khác nhau (gây ám màu tím Material 3):**
   - `Theme.StudyTalk` trong `android/app/src/main/res/values/themes.xml` mới khai báo `colorPrimary`, `colorOnPrimary`, `colorSecondary`, `colorSurface`, `colorOnSurface` — **chưa khai báo** `colorSurfaceContainerLow`, `colorSurfaceContainer`, `colorSurfaceContainerHigh`, `colorSurfaceVariant`, `colorOnSurfaceVariant`, `colorOutlineVariant`, `colorSecondaryContainer`, `colorOnSecondaryContainer`, `colorError`. Hệ quả là `BottomNavigationView` của `MainActivity` và các hộp thoại mặc định bị **ám nền tím nhạt của Material 3** thay vì bảng màu giấy ấm Auralis (`#F7F7F5`, `#F3F2EF`, `#FCFCFB`, `#111111`).
   - Trong khi đó `Theme.StudyTalk.Groups` (`values/assistant_theme.xml`) và bộ style `GroupsCard`, `GroupsField`, `GroupsSecondary`, `GroupsIcon`, `GroupsTitle`, `GroupsNotice` (`values/groups_styles.xml`) lại chỉ được gắn cục bộ trên XML của Nhóm, Trợ lý AI và Danh bạ.
   - Màn Tài khoản (`res/layout/fragment_account.xml`) chưa áp dụng Card Auralis, ô nhập chưa dùng bo góc `12dp` đồng bộ, nút chính cao `56dp` (khác chuẩn `48dp`), chưa có thanh `LinearProgressIndicator` khi đang tải và khi vào chế độ **Hồ sơ của tôi** vẫn chỉ là 2 ô nhập đơn điệu (chưa có vòng tròn Avatar chữ cái đầu hay thẻ thông tin tài khoản).
2. **Xung đột chế độ Sáng / Tối (Dark Mode) nửa vời:**
   - `Theme.StudyTalk` kế thừa cứng `Theme.Material3.Light.NoActionBar` (luôn sáng), nhưng file `res/values-night/assistant_theme.xml` lại chuyển riêng `Theme.StudyTalk.Groups` sang `Theme.Material3.Dark.NoActionBar` (`#191A1C`).
   - Khi thiết bị bật Dark Mode: **Toolbar + BottomNavigationView của `MainActivity` và tab Tài khoản vẫn sáng trắng (`#F7F7F5`), trong khi phần ruột bên trong tab Nhóm & AI lại tối đen (`#191A1C`)**.
3. **Thiếu luồng "Trang chủ" hợp lý và icon điều hướng còn thô:**
   - `MainActivity.java` luôn mở mặc định vào `R.id.nav_account` (màn Đăng nhập hoặc Hồ sơ cá nhân) kể cả khi người dùng **đã đăng nhập**, và khi **chưa đăng nhập** vẫn cho bấm sang 3 tab còn lại (chỉ để thấy màn rỗng báo *"Đăng nhập ở thẻ Tài khoản..."*).
   - `res/menu/main_navigation.xml` vẫn dùng 4 icon hệ thống cũ của Android (`@android:drawable/ic_menu_myplaces`, `ic_menu_search`, `ic_dialog_email`, `ic_menu_agenda`) không khớp nét với bộ icon vector `ic_study_*` bên trong màn hình.
4. **Độ trau chuốt thành phần danh sách & bàn phím chưa đồng đều:**
   - Chi tiết nhóm (`item_group_roster_member.xml`) đã có **vòng tròn Avatar chữ cái đầu `48dp`** (`@drawable/groups_badge`) và ô lọc nhanh; cần áp dụng cùng ngôn ngữ thị giác này cho Danh bạ, Danh sách Hội thoại, Hồ sơ Tài khoản và tiêu đề phòng Chat.
   - Tiện ích xử lý bàn phím ảo `GroupsInsets.java` đang nằm riêng trong `ui.groups` và tìm cứng `R.id.ai_send`; khi làm màn Chat và các form nhập liệu cần chú ý cuộn/đệm bàn phím mượt trên cả màn nhỏ và xoay ngang.

### 1.3. Lệch Kiến trúc dữ liệu Android & Công cụ kiểm thử

1. **Lặp lại cấu hình mạng & giải mã JWT:** `AccountRepository`, `RoomGroupsRepository`, `RestAssistantRepository`, `RoomContactsRepository` đều tự tạo `OkHttpClient`/`Retrofit` và tự đọc `sub`/`exp` từ JWT (`GroupSession`, `ContactsSession`). Khi nhánh `hieu-nhan` làm `Chat`, tuyệt đối không viết kiểu gọi mạng trên UI thread hay bỏ qua kiểm tra đổi phiên trước/sau HTTP.
2. **Quản lý Room Database nhiều tính năng:** Hiện có `GroupDatabase` (`studytalk-groups.db`) và `ContactsDatabase` (`studytalk-contacts.db`), sắp tới `Chat` sẽ có bảng cache `messages` và hàng đợi `outbox`. Nếu không tuân thủ khóa chính ghép bắt đầu bằng `accountId`, dữ liệu giữa hai tài khoản đăng nhập nối tiếp trên cùng máy sẽ bị trộn lẫn.
3. **Lưu ý đặc biệt về `testInstrumentationRunner`:** Trong `android/app/build.gradle.kts`, `testInstrumentationRunner` đang trỏ tới `vn.edu.course.studytalk.data.groups.GroupRoomTestRunner` (kế thừa trực tiếp `android.app.Instrumentation`, **không phải `AndroidJUnitRunner`**). Vì vậy các lớp `@RunWith(AndroidJUnit4.class)` thông thường đặt trong `src/androidTest` sẽ **không tự chạy** nếu chưa thống nhất runner chung hoặc gọi từ `GroupRoomTestRunner`.
4. **Các lớp mẫu khung dự án vẫn còn trong cây mã:** `PlaceholderFragment`, `ScreenRepository`, `SampleScreenRepository`, `ScreenViewModel`, `SampleContactRepository`, `SampleConversationRepository` chỉ là mẫu ban đầu. **Cấm** dùng ID giả (`sample-*`) hoặc lưu RAM làm chức năng hoàn thành.

### 1.4. Lệch Backend, Schema SQLite & Realtime (`backend/`)

1. **Khác biệt định dạng lỗi giữa Account và các module Express:**
   - `backend/account/server.cjs` (module gốc của Hải) trả body rỗng `{}` khi lỗi (`400`, `401`, `409`, `429`, `500`) và tự đọc tối đa 4096 byte.
   - Tất cả router Express khác (`groups.js`, `assistant.js`, `contacts.js`, `require-user.js`) trả chuẩn `{"error":{"code":"MÃ_LỖI"}}` kèm `Cache-Control: no-store`.
   - **Quy tắc cho Android:** Luôn phân nhánh theo `response.code()` trước, không giả định mọi lỗi HTTP đều có object `error.code`.
   - **Quy tắc chạy server:** Chỉ chạy **duy nhất** `npm.cmd start` trong `backend/` (`backend/server.js`); không chạy `node backend/account/server.cjs` riêng lẻ.
2. **Bẫy kiểu dữ liệu thời gian (`created_at`) trong SQLite — Nhánh `hieu-nhan` đặc biệt chú ý:**
   - `account_sessions.exp`: **giây Unix (`INTEGER`)**.
   - `ai_history.created_at` (và `contacts.created_at`, `direct_conversations.created_at`): **mili-giây Unix (`INTEGER`, `Date.now()`)**.
   - Riêng **`messages.created_at` trong `backend/database/schema.sql` dòng 34** đã được tạo sẵn trên `main` với kiểu **`TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))`** (chuỗi ISO-8601 UTC có mili-giây, có index `messages_by_conversation(conversation_id, created_at, id)`).
   - Khi viết API Tin nhắn cho `messages`: phải ghi chuỗi ISO-8601 UTC thống nhất dạng `new Date().toISOString()` (hoặc dùng `strftime('%Y-%m-%dT%H:%M:%fZ', 'now')`) để index chữ tự sắp đúng thứ tự thời gian, và quy đổi rõ ràng trường `createdAt` (mili-giây Unix `Date.parse(...)` hoặc chuỗi ISO đã chốt trong `api-contract.md`) khi trả JSON cho Android!
3. **Bẫy kiểm tra quyền giữa `DIRECT` và `GROUP`:**
   - `backend/services/groups.js` lọc cứng `c.type = 'GROUP'` (trả `404` cho mọi hội thoại `DIRECT`).
   - Do đó service/router của **Chat (`messages`, `attachments`) và AI trong hội thoại KHÔNG ĐƯỢC gọi `groups.get()`**, mà phải kiểm tra tư cách thành viên trực tiếp qua:
     ```sql
     SELECT c.id, c.type, c.name, m.role
     FROM memberships m
     JOIN conversations c ON c.id = m.conversation_id
     WHERE m.conversation_id = ? AND m.user_id = ?
     ```
     Truy vấn này hoạt động đồng nhất cho **cả `DIRECT` (của Huy) và `GROUP` (của Nam)**.
4. **Kênh WebSocket `/api/realtime` là kênh thông báo một chiều (Server → Client):**
   - Trong `backend/services/realtime.js`, nếu client gửi bất kỳ frame dữ liệu nào lên socket, server sẽ **đóng ngay kết nối với mã `1008` (`Receive only`)**.
   - Mọi thao tác tạo dữ liệu (gửi tin nhắn, tải tệp, hỏi AI) phải gửi qua **HTTP REST**, sau khi `COMMIT` vào SQLite mới gọi hàm `publish('chat.message_created', conversationId)` của `attachRealtime` trên cùng kết nối `/api/realtime` để các máy thành viên tự gọi REST đọc bù. Không mở thêm WebSocket server thứ hai.

---

## 2. Bộ quy chuẩn đồng nhất bắt buộc cho cả 4 nhánh

### 2.1. Giao diện và điều hướng

Từ PR #17 (`daa3774`), áp dụng [Loop 4.0](giao-dien/quy-uoc.md) theo lựa chọn của Nam ngày 23/12/2026. Dùng Emerald sáng và tối toàn ứng dụng, giữ AI ở giữa thanh nổi và mở Danh bạ từ Chat. Mọi thay đổi tiếp theo cần được review qua PR.

#### Mốc Auralis trước Loop 4.0

1. **Thống nhất bảng màu vào `Theme.StudyTalk` & Chế độ Sáng toàn ứng dụng:**
   - Toàn bộ token màu lấy từ `res/values/study_design.xml` (`study_background=#F7F7F5`, `study_panel=#F3F2EF`, `study_card=#FCFCFB`, `study_border=#E7E7E4`, `study_primary=#111111`, `study_on_primary=#FFFFFF`, `study_text=#111111`, `study_secondary=#616161`, `study_error=#BA1A1A`) cần được ánh xạ đầy đủ vào `Theme.StudyTalk` (`values/themes.xml`), gồm cả `colorSurfaceContainer*`, `colorSurfaceVariant`, `colorOnSurfaceVariant`, `colorOutlineVariant`, `colorSecondaryContainer` (`#F3F2EF` / `#111111`) và `colorError` để xóa hoàn toàn màu tím mặc định trên `BottomNavigationView` và `MaterialAlertDialogBuilder`.
   - **Quy tắc Sáng/Tối:** Để tránh lỗi "khung Activity sáng – ruột Fragment tối", toàn app chuẩn hóa **giao diện Sáng Auralis đồng nhất** trên cả 4 tab (gỡ hoặc đồng bộ `values-night` ở cấp `Theme.StudyTalk` của `MainActivity` nếu cả nhóm quyết định hỗ trợ Dark Mode toàn app; tuyệt đối không bật Dark Mode lẻ trên từng Fragment riêng lẻ).
2. **Giải phẫu thống nhất của mọi màn hình (Screen Anatomy):**
   - **Thanh đầu màn hình:** Tiêu đề rõ nghĩa (`HeadlineSmall` / `sans-serif-medium`, chữ `#111111`) bên trái + nút icon hành động phụ/làm mới (`48dp × 48dp`, có `contentDescription` và `tooltipText`) bên phải.
   - **Phản hồi tiến trình & trạng thái:** Thanh `LinearProgressIndicator` mảnh đặt ngay dưới tiêu đề khi đang gọi mạng; hộp thông báo trạng thái/lỗi bo góc `12dp` nền `#F3F2EF` viền `#E7E7E4` (`accessibilityLiveRegion="polite"`), chữ lỗi dùng `@color/study_error`.
   - **Khối nội dung (Card) & Điều khiển:** Đặt form/nhóm thông tin trong `MaterialCardView` nền `@color/study_card` (`#FCFCFB`), viền `1dp @color/study_border` (`#E7E7E4`), `cardElevation="0dp"`, bo góc `@dimen/study_corner_card` (`24dp`). Ô nhập `TextInputLayout` OutlinedBox và nút bấm bo góc `@dimen/study_corner_control` (`12dp`), vùng chạm tối thiểu `48dp × 48dp`.
   - **Dòng danh sách & Avatar chữ cái đầu:** Các dòng người dùng, liên hệ, thành viên nhóm, hội thoại dùng **vòng tròn Avatar `48dp`** nền `#F3F2EF` hiển thị chữ cái đầu viết hoa của `displayName` / tên nhóm, bên cạnh là tiêu đề chính (`TitleMedium` / `BodyLarge`) và dòng phụ (`BodyMedium` màu `#616161`). Luôn có trạng thái rỗng (`empty state`) thân thiện khi danh sách trống.
   - **Bong bóng Chat (`ChatFragment`):**
     - Tin của chính mình (bên phải): nền `@color/study_primary` (`#111111`), chữ `@color/study_on_primary` (`#FFFFFF`), bo góc mềm (`16dp–20dp`), hiển thị giờ gửi và trạng thái (`Đang gửi…` / `Đã gửi` / `Lỗi · Nhấn để thử lại`).
     - Tin của người khác / Trợ lý AI trong phòng chat (bên trái): nền `@color/study_card` (`#FCFCFB`), viền `1dp @color/study_border` (`#E7E7E4`), chữ `@color/study_text` (`#111111`), hiển thị tên người gửi (trong nhóm) hoặc nhãn `Trợ lý AI` rõ ràng.
3. **Luồng mở ứng dụng, Trang chủ & Điều hướng 4 tab:**
   - Thay 4 icon `@android:drawable/ic_menu_*` trong `res/menu/main_navigation.xml` bằng 4 vector icon đồng bộ kích thước `24dp`, nét mảnh hiện đại.
   - **Khi chưa đăng nhập (`SIGNED_OUT` hoặc `REJECTED`):** Đưa người dùng về màn hình Chào mừng / Đăng nhập (`AccountFragment`) gọn gàng và ẩn (hoặc vô hiệu hóa chuyển sang) các tab dữ liệu riêng tư để người dùng không lạc vào các màn trống.
   - **Khi đã đăng nhập (`VALID` hoặc `OFFLINE`):** Màn hình trung tâm ("Trang chủ" của ứng dụng chat) hướng người dùng thẳng vào **Trò chuyện / Danh sách hội thoại** (hoặc tab Danh bạ/Hội thoại khi vừa đăng nhập xong, thay vì đứng mãi ở form sửa Hồ sơ); sắp xếp lại thứ tự hiển thị hợp lý (ví dụ: **Trò chuyện / Hội thoại → Danh bạ → Nhóm & AI → Tài khoản**).
   - **Mở phòng Chat từ mọi nơi:** Cả Danh bạ/Hội thoại `DIRECT` (Huy) và Chi tiết Nhóm `GROUP` (Nam) đều mở `ChatFragment` bằng `GroupChatContract.arguments(conversationId)` (chỉ truyền đúng UUID chữ thường `"conversationId"`).

### 2.2. Quy chuẩn Kiến trúc Android, Phiên & Đa ngôn ngữ

- **Luồng 1 chiều:** `Fragment` (View Binding, gán `adapter = null` và `binding = null` trong `onDestroyView()`) → `ViewModel` (giữ trạng thái qua xoay màn hình, dùng biến đếm `generation` bỏ qua kết quả đến muộn sau khi đổi phiên) → `Repository` (chạy tuần tự trên `Executor` nền, gọi `SessionStore.read()` ngoài luồng UI, kiểm tra phiên trước và sau mỗi HTTP call).
- **Quy tắc Phiên & Room:**
  - Mọi Entity Room lưu dữ liệu người dùng **bắt buộc** có `@NonNull String accountId` trong `primaryKeys`.
  - Nhận HTTP `401` hoặc WebSocket close `4401`: lập tức ngắt hiển thị dữ liệu riêng tư, xóa bản nháp/hộp thoại đang mở và gọi `AccountViewModel.recheckSession()`.
  - Khi chỉ mất mạng (`IOException` / `Session.OFFLINE`): vẫn cho đọc dữ liệu đã cache trong Room của đúng `accountId` hiện tại kèm banner báo ngoại tuyến; khóa các nút thao tác ghi cần server nếu không có Outbox.
- **Song ngữ 100%:** Mọi chuỗi mới phải thêm đồng thời vào `res/values/*.xml` (tiếng Anh) và `res/values-vi/*.xml` (tiếng Việt) với cùng tên key và định dạng `%1$s`, `%1$d`. Không viết cứng chuỗi trong Java hay layout XML.

### 2.3. Quy chuẩn Backend, Nâng cấp SQLite & AI dùng chung trong Hội thoại

- **Chuẩn Route Express:** Gắn `requireUser(account.authenticate)`, đặt `res.set('Cache-Control', 'no-store')`, giới hạn JSON body (`16kb` hoặc `32kb`), kiểm tra whitelist đúng các trường cho phép (từ chối trường lạ, không nhận `userId` từ body/query), chuẩn hóa UUID về chữ thường, trả lỗi dạng `{"error":{"code":"..."}}`.
- **Chuẩn Nâng cấp CSDL (`backend/database/open.js`):**
  - Mọi file `.sql` mới phải kiểm tra khóa ngoại bằng `PRAGMA foreign_key_list`, sao lưu file DB cũ qua `VACUUM INTO <databasePath>.before-<ten>-<UUID>.sqlite` trước khi chạy `BEGIN IMMEDIATE`, và bổ sung tên hậu tố đó vào biểu thức chính quy dọn file tạm trong `backend/tests/temp-db.js`.
- **Chuẩn thiết kế Trợ lý AI dùng chung trong Nhóm / Hội thoại (triển khai sau khi Chat cốt lõi chạy):**
  1. Giữ nguyên `/api/ai/*` và bảng `ai_history` cho **Trợ lý cá nhân** đã hoạt động ổn định.
  2. Với **AI trong phòng chat (`DIRECT` hoặc `GROUP`)**: tạo endpoint theo hội thoại (ví dụ `POST /api/conversations/:id/ai`), xác thực tư cách thành viên qua bảng `memberships`, áp dụng giới hạn tốc độ kép (theo `user_id` và khóa bận/hạn mức theo `conversation_id`), chỉ gửi câu hỏi hoặc đoạn văn bản thành viên chủ động chọn kèm thông báo quyền riêng tư (`X-AI-Source`), lưu câu trả lời thành bản ghi tin nhắn thuộc `conversation_id` để đồng bộ cho toàn bộ thành viên hiện tại qua `chat.*` trên `/api/realtime`.

---

## 3. Checklist nhiệm vụ cụ thể cho từng nhánh (Để AI từng nhánh thực hiện)

### 3.1. Nhánh `thanh-hai` — Nguyễn Thanh Hải (Tài khoản & Hồ sơ)
- [ ] **Đồng bộ ngay:** `git fetch origin` và `git merge origin/main` (kéo 28 commit mới về). **Giữ nguyên** enum `AccountViewModel.Session`, hàm `recheckSession()` và cờ `SessionStore.rejected()`.
- [ ] **Đồng bộ giao diện Auralis cho `fragment_account.xml`:**
  - Bọc khung Đăng nhập / Đăng ký và khung Hồ sơ trong `MaterialCardView` chuẩn Auralis (nền `#FCFCFB`, viền `1dp #E7E7E4`, bo góc `24dp`, `elevation 0dp`), ô nhập `TextInputLayout` OutlinedBox bo `12dp`, nút cao chuẩn `48dp`, thêm `LinearProgressIndicator` khi `vm.busy`.
  - Khi ở chế độ **Hồ sơ của tôi (`vm.user != null`)**: hiển thị **vòng tròn Avatar chữ cái đầu `48dp`** của `displayName` + số điện thoại ở dạng thông tin rõ ràng + ô đổi tên hiển thị + nút Lưu & Đăng xuất cân đối.
- [ ] **Phối hợp liên nhánh:** Phát tín hiệu/cập nhật `LiveData` thông tin `User` trên `AccountViewModel` khi `PATCH /api/account/me` thành công để các màn khác có thể cập nhật lời chào/tên hiển thị; phối hợp kiểm thử song ngữ Anh/Việt và xác thực Bearer khi tải tệp multimedia.

### 3.2. Nhánh `gia-huy` — Đặng Gia Huy (Danh bạ, Hội thoại `DIRECT` & Điều hướng khung App)
- [ ] **Hoàn tất tích hợp Danh bạ & `DIRECT` thật:** Sau khi chốt PR #6, đưa schema `contacts.sql`, API `/api/contacts/*` + `/api/conversations/direct` và Android `ContactsDatabase` + `RoomContactsRepository` vào `main` qua PR có review.
- [ ] **Đồng bộ chi tiết UI Danh bạ & Hội thoại:** Thêm **vòng tròn Avatar chữ cái đầu `48dp`** cho từng dòng liên hệ (`item_contact.xml`) và hội thoại riêng (`item_direct_conversation.xml`), bổ sung ô lọc nhanh danh bạ đã lưu theo tên/số điện thoại tương tự màn thành viên nhóm.
- [ ] **Chủ trì chuẩn hóa Khung `MainActivity` & Theme chung (phối hợp cả nhóm review):**
  - Đưa đủ token màu Material 3 từ `study_design.xml` vào `Theme.StudyTalk` (`values/themes.xml`) để hết ám tím trên `BottomNavigationView`/Dialog; chốt đồng nhất chế độ Sáng toàn app.
  - Thay 4 icon hệ thống cũ trong `main_navigation.xml` bằng vector icon đồng bộ; cải thiện luồng mở app (khi chưa đăng nhập giữ ở màn Đăng nhập sạch sẽ; khi đăng nhập thành công chuyển sang màn Hội thoại/Trang chủ thay vì đứng ở form sửa Hồ sơ) và nối thao tác bấm hội thoại `DIRECT` sang `ChatFragment` qua `GroupChatContract.arguments(conversation.id)`.

### 3.3. Nhánh `hieu-nhan` — Nguyễn Hiếu Nhân (Màn hình Chat, Tin nhắn, Outbox & Multimedia)
- [ ] **Đồng bộ cấp bách trước khi viết code:** Chạy `git fetch origin` và `git merge origin/main` để lấy toàn bộ 33 commit nền tảng (Account, Groups, `schema.sql`, `GroupChatContract`, Retrofit, Room, Auralis).
- [ ] **Triển khai Backend Tin nhắn (`backend/`):**
  - Xây dựng service & router cho `GET /api/conversations/:id/messages` (phân trang từ mới về cũ) và `POST /api/conversations/:id/messages` (nhận `clientMessageId` UUID, `type`, `body`; chống ghi trùng nhờ `UNIQUE (conversation_id, sender_id, client_message_id)` đã có trong `schema.sql`).
  - Kiểm tra quyền bằng bảng **`memberships JOIN conversations`** để chạy cho **cả `DIRECT` và `GROUP`** (tuyệt đối không gọi `groups.get()`).
  - Xử lý đúng cột `messages.created_at` kiểu `TEXT` ISO-8601 UTC trong `schema.sql` và phát thông báo `publish('chat.message_created', conversationId)` qua `attachRealtime` sau `COMMIT`.
- [ ] **Triển khai Android `ChatFragment` (`ui/chat/` & `data/chat/`):**
  - Nhận `conversationId` qua `GroupChatContract.CONVERSATION_ID` (hoặc hiển thị danh sách/trạng thái chọn cuộc trò chuyện khi mở tab Trò chuyện trực tiếp từ thanh dưới).
  - Lưu cache `messages` và hàng đợi `outbox` trong Room phân vùng theo `accountId`; dùng `WorkManager` gửi lại với cùng `clientMessageId` khi có mạng.
  - Thiết kế giao diện Auralis: thanh tiêu đề phòng chat + danh sách bong bóng tin nhắn 2 phía (tin mình `#111111`, tin bạn `#FCFCFB` viền `#E7E7E4`) + ô soạn tin bo góc `12dp` + nút gửi `48dp` + xử lý cuộn khi mở bàn phím.
  - Sau khi luồng `TEXT` chạy đạt trên 2 tài khoản, phối hợp cùng Hải & Huy mở rộng upload/hiển thị `IMAGE`, `AUDIO`, `FILE` với bảng `attachments` (giới hạn kích thước & kiểm tra MIME/quyền `memberships` khi tải tệp).

### 3.4. Nhánh `thanh-nam` — Nguyễn Thành Nam (Nhóm, Realtime, Trợ lý AI & Hạ tầng Test)
- [ ] **Điểm mở Chat nhóm:** Bổ sung nút **"Mở trò chuyện"** trong `GroupInfoFragment` (hoặc dòng nhóm) truyền `GroupChatContract.arguments(groupId)` sang `ChatFragment` khi phần Chat của Nhân sẵn sàng.
- [ ] **Dùng chung kết nối Realtime:** Phối hợp cùng Nhân mở rộng `GroupRealtime` / `GroupRealtimeViewModel` thành kênh lắng nghe chung cho cả `group.*` và `chat.*` trên duy nhất một kết nối WebSocket `/api/realtime`.
- [ ] **Hoàn thiện các mục đồng bộ & P3 còn mở:**
  - Chuyển hoặc đồng bộ các style dùng chung (`GroupsCard`, `GroupsField`, `GroupsSecondary`, `GroupsIcon`, `GroupsNotice`) và cấu hình `values-night/assistant_theme.xml` khớp quy tắc Sáng/Tối toàn app của `Theme.StudyTalk`.
  - Tách các test prototype cũ (`SampleGroupRepositoryTest`), nâng cấp/thống nhất `testInstrumentationRunner` để không chặn test thiết bị của các nhánh khác.
  - Sau khi luồng `messages` của Nhân ổn định, triển khai/phối hợp **Trợ lý AI dùng chung trong hội thoại/nhóm** theo đúng mục 2.3 (kiểm tra quyền `memberships`, giới hạn tần suất kép, lưu qua `messages` để cả nhóm cùng xem).
