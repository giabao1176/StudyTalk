# Loop 4.0 · Đối chiếu kiến trúc ngày 23/12/2026

## Nguồn đã xác minh

- StudyTalk-UI ở HEAD rời `7494fede8b52f2aa14f26a5200d01344909d73e7`, origin là history.bundle, origin/main tại c0e80b5. Đầu phiên có 93 tệp sửa, 1 tệp xóa từ trước, 162 chưa theo dõi và không có staged. Không tự khôi phục values-night/assistant_theme.xml.
- StudyTalk gốc chỉ đọc, nhánh thanh-nam tại c0e80b5, origin là giabao1176/StudyTalk. Ref cục bộ origin/main tại 7494fed và origin/gia-huy tại bcc87a6 đều cũ. Không dùng hai cây làm nguồn đồng bộ.
- ls-remote, bản bare độc lập và GitHub REST lúc kiểm tra xác nhận [main](https://github.com/giabao1176/StudyTalk/tree/75cc66664da200f70cd2f45ec25eef8bad352fff) `75cc66664da200f70cd2f45ec25eef8bad352fff` và [gia-huy](https://github.com/giabao1176/StudyTalk/tree/37399c5b9b4ed23058e6d230a7ec67e7eb662540) `37399c5b9b4ed23058e6d230a7ec67e7eb662540`. [PR 17](https://github.com/giabao1176/StudyTalk/pull/17) open, Draft, chưa merge, 6 commit. Kết quả so ba chấm và trực tiếp khớp 35 đường dẫn. 20 tệp chồng với thay đổi Loop. Giữ riêng 3820d4f kiểm thử, 9646dcd chọn tệp, 10fbc32 mở tệp, 6145b16 mật khẩu, ff84e6d mốc đọc và 37399c5 lưu bản chờ.
- `git merge-base --is-ancestor` xác nhận U là tổ tiên M, chiều ngược trả 1. UI thiếu 12 commit và 43 đường dẫn khác trên main tính cả AGENTS.md. 12 tệp chồng phần sửa đã có của Loop. Chi tiết tới từng tệp trong `báo cáo cục bộ/Loop-4.0/20261223-072528/evidence/main.tsv`, `pr17.tsv` và `pr17-mergebase.tsv`. Các cột local, base, absent chỉ tệp đã sửa, còn bản cũ hoặc vắng ở UI. Không đưa mã của PR vào nhánh này.
- Kiểm tra từ mã Java 11, XML Views, View Binding, Material, Fragment, LiveData, Repository, Retrofit, Room và WebSocket. Android API 26–36, GroupRoomTestRunner riêng. Express 5, SQLite, JWT và ws dùng chung trong backend/server.js. Đề xuất Course Catalog chưa phải quyết định chuyển kiến trúc. Hướng dẫn ngôn ngữ và gọi thoại đọc từ docs/ngon-ngu.md, docs/goi-thoai.md của main, UI chưa có hai tệp này.
- Quy ước nhóm trong AGENTS.md và docs/giao-dien/quy-uoc.md tại cả M và H vẫn Auralis sáng. Đoạn Loop trong quy ước ở UI là ghi chú thử cục bộ. Giữ Theme.StudyTalk DayNight, Emerald và lớp LoopDock đã có, không mặc nhiên thay chuẩn nhóm.

## Quyết định trước khi sửa

Đường dẫn ui/ và data/ dưới android/app/src/main/java/vn/edu/course/studytalk/. M = 75cc666, H = 37399c5. Các hàng mô tả dự kiến, kết quả xem ACCEPTANCE.md.

| Mốc | Mẫu nhóm | UI ban đầu | Quyết định | Tệp và cách kiểm tra |
|---|---|---|---|---|
| 4.1 | M ui/MainActivity.java, res/menu/main_navigation.xml | Dock và theme thử | MỞ RỘNG | ui/common/LoopDock.java, đổi tab, Back, 320dp |
| 4.2 | H ui/chat/ChatFragment.markVisibleMessage và data/chat/OutboxStore | Chưa có | CẦN THỐNG NHẤT | Không chạm luồng đọc, test gửi thật |
| 4.3 | M ui/chat/ChatFragment, H ChatAdapter | Có cuộn, thử lại và tệp | DÙNG LẠI | Giữ mã, cuộn lịch sử và chuyển phòng |
| 4.4 | M ui/feed/FeedViewModel.post | Bản nháp, một tệp | DÙNG LẠI | FeedFragment, thử chia sẻ, hủy và xác nhận |
| 4.5 | M ui/groups/GroupListFragment.onViewCreated và GroupInfoFragment | Thiếu lối tắt AI, nhóm theo UUID | MỞ RỘNG | Nhóm, kiểm tra quay về và phòng trùng tên |
| 4.6 | M ui/assistant/AssistantFragment và AnswerAdapter | Nguồn mock trả văn bản | MỞ RỘNG | Trợ lý hiện hữu, kiểm tra hiển thị, ôn tập và cách ly phiên |
| 4.7 | M backend/routes/messages.js, docs/api-contract.md | Chưa có audio | CẦN THỐNG NHẤT | Giữ bộ lọc 4 MiB, kiểm tra từ chối |
| 4.8 | M ui/call/CallActivity.open, CallSession | Thiếu mã nền | CẦN THỐNG NHẤT | Rà backend/services/call-registry.js và hai kênh, không dựng mô phỏng |

## Điều hướng và luồng dữ liệu

| Tab M và H | Loop | Điểm mở và Back trong Loop |
|---|---|---|
| 1 nav_feed | 1 nav_feed | FeedFragment, đóng sheet trước, Back ở gốc theo hệ thống |
| 2 nav_account | 5 nav_account | ProfileFragment.create(null), màn con pop, tab về feed |
| 3 nav_contacts | Chat và Hồ sơ | MainActivity.openContacts → detail, pop về nguồn. ID nav_contacts không dùng cho AI |
| 4 nav_chat | 2 nav_chat | ChatFragment, Back trong phòng về danh sách hoặc pop về nơi mở theo đối số |
| 5 nav_groups | 4 nav_groups | GroupsFragment chứa groups_content, pop child trước khi về feed |
| Nhóm mở AI | 3 nav_ai | AssistantFragment, Back đóng lịch sử rồi về feed. Cần duyệt dock trước tích hợp |

1. DIRECT. Từ chat_new → MainActivity.openContacts → ContactsFragment.onViewCreated. Chọn hàng gọi ContactsViewModel.openDirectConversation → repository.openDirect → getOpenedConversation().observe → consumeOpenedConversation, showConversation và openChat. Chỉ truyền GroupChatContract.arguments(conversation.id) vào cùng ChatFragment trong fragment_container, addToBackStack. contacts_back trả về màn trước. Không tạo router.
2. Bảng tin. compose_post mở form. Nút xác nhận gọi FeedViewModel.post → repo.post → POST /api/feed/posts. Sau khi tải lại, quan sát LiveData theo vòng đời. realtime.feed() → feedChanged, sự kiện feed.changed không mang nội dung. Back đóng form. Ở M, MainActivity.shareAiToFeed dùng FeedFragment.withDraft. Loop giữ phương thức đó nhưng tab đã gắn nhận composeAi qua selectTab và pendingFeedDraft. Không tự đăng.
3. GROUP. GroupListAdapter chuyển groupId cho GroupListFragment, GroupInfoFragment.newInstance → groups_content. open_group_chat tạo ChatFragment với GroupChatContract.arguments(groupId). ChatFragment đọc CONVERSATION_ID. Nút Back pop child về chi tiết rồi danh sách. GroupsViewModel.groups, members, state và refresh(groupId) cung cấp trạng thái. Không dùng tên làm khóa.
4. MainActivity.onCreate quan sát AccountViewModel.session và Session.allowsData, gọi ContactsViewModel.onSessionChanged, GroupRealtimeViewModel.setActive và onRejected(account::recheckSession). OFFLINE còn cache theo tài khoản, REJECTED hoặc SIGNED_OUT phải ẩn dữ liệu. Không tạo socket mới. M có call.invite và call(), UI chưa có. Tín hiệu riêng /api/call-signal và GET /api/calls/ice. Không suy hỗ trợ video, TURN hoặc gọi nền.

## 4.1 · 07:32

Giữ BottomNavigationView và ID của menu cũ. Dùng kích thước icon công khai, khoảng cách study_space_xs, màu loop_capsule, ValueAnimator có sẵn và OvershootInterpolator. Không đổi vùng chạm, host hoặc theme. Rung dùng performHapticFeedback không ép bỏ qua cài đặt.

## 4.2 · 07:34

Giữ ChatViewModel, clientMessageId và realtime dùng chung. Huy và Nhân cần xác nhận khi nào dùng ff84e6d và lớp lưu 37399c5. Mốc theo messageId chỉ tiến của người xem, không suy ra người khác đã nhận. Cần thống nhất TTL, tần suất, quyền và gộp nhiều kết nối trước khi thêm đang nhập hoặc online.

## 4.3 · 07:34

Mở rộng riêng onCreateViewHolder ở phần Loop. Một listener cho mỗi holder, kiểm tra lại tài khoản, phòng và dòng ràng buộc khi chọn. Không sửa Row, rows(), tính badge hay bind tệp thuộc diff H. Nhân và Huy review tệp chung trước khi tích hợp.

## 4.4 · 07:35

Mở rộng FeedFragment.previewReview và AssistantFragment.reviewDraft theo mẫu MainActivity.startPost và FeedFragment.composeAi. Chỉ đọc bài còn trong model.posts. Không sửa FeedViewModel, giao thức hay database. Huy review điểm mở.

## 4.5 · 07:35

GroupListHeaderAdapter nhận Runnable theo mẫu nhóm. Dùng MainActivity.go(nav_ai) để quay lại cùng tab và giữ nháp thay vì tạo AssistantFragment thứ hai trong groups_content. Back của tab về Feed, Huy cần duyệt khác biệt với Back con ở main. ProfileScreen dùng lại BottomSheetDialog và ProfileModel.bind. Giữ ID profile_camera tương thích, chỉ gọi trình chọn thư viện.

## 4.6 · 07:41

AssistantFragment và AnswerAdapter vẫn dùng AssistantViewModel và RestAssistantRepository. PracticeDialog theo DialogFragment + GlassDialog. RoomPractice chứa đáp án mẫu riêng cho từ Room với nguồn mock. AnswerFormat chỉ tạo text span, không chạy HTML. PracticePreferences lưu cờ và điểm từng câu theo tài khoản, ID, thời gian trên thiết bị. Không sao chép nội dung lịch sử và không thêm Room hoặc schema. Hủy đóng yêu cầu hiện tại, tải lại vì server có thể đã hoàn tất.

## 4.7 · 07:41

POST /api/conversations/{id}/files dùng parseAttachment chung, dữ liệu chat và bảng tin riêng. Nhân và Huy cần chốt MIME, container, thời lượng, hạn mức và dọn tệp trước khi mở rộng cùng API.

## 4.8 · 07:41

CallActivity.open, join, CallSession, CallDeviceFlow, backend/services/call-registry.js và call-signal.js ở M, không có trong Loop. Không tạo kênh mới. Cần Huy duyệt tích hợp trước, video cần hợp đồng và quyền riêng.

## Kiểm tra sau triển khai

- 4.1 · LoopDock vẫn vẽ một capsule trong BottomNavigationView. Không thêm dock, ID, router hoặc host mới. Khi fontScale trên 1,2 hoặc chiều ngang nhỏ hơn 350dp, MainActivity vẫn chỉ hiện tên tab đang chọn. Không thay quy tắc này. Chưa thêm shimmer chung hoặc đổi theme sáng/tối.
- 4.2 và 4.3 · H chỉ sửa mô hình, preview và mốc đánh dấu trong ChatAdapter. Loop thêm installTextMenu ở holder, không thay dữ liệu và không tạo mốc đọc, DAO hay worker. Biến thể trong UI đã khác H từ trước. Không sửa ChatFragment, ChatViewModel hoặc đường nhận WebSocket. Khi tích hợp cần giữ phần click trên dòng TEXT/PLAIN_TEXT, không cản phòng, tệp hoặc retry.
- 4.4 · Menu PopupMenu của FeedFragment thêm lệnh xem trước bài còn trong danh sách hiện tại. Mở tab qua go(nav_ai) và gọi reviewDraft theo cách startPost tìm Fragment đang gắn. Không thêm đích điều hướng và không sửa API của Huy. Không đọc tệp bài, không tự gửi, không ghi đè nháp. Khi đang ở AI, nội dung đã chủ động chọn là văn bản độc lập, không có cơ chế đồng bộ thu hồi sau khi chuyển sang nháp.
- 4.5 · Lối tắt cá nhân dùng tab AI cũ, không tạo trợ lý theo nhóm. Trong main, Back từ AI con về Nhóm. Trong Loop, Back từ tab AI về Bảng tin. Bằng chứng thực tế đường đi Danh bạ gồm cả chạm tên → Hồ sơ → DIRECT và chạm hàng → DIRECT. Cả hai pop đúng nơi. Mã mở ảnh dùng lại ProfileScreen.preview. Không yêu cầu quyền chụp hoặc quyền ghi âm.
- 4.6 · LessonText kiểm tra UTF-8 và giới hạn chung trước khi thêm vào cuối nháp. Thao tác nhập trong AssistantViewModel chạy trên worker có sẵn, dùng OpenDocument và FeedAttachment.read như Chat. Không gọi API tệp bảng tin cho AI. Cờ Yêu thích, Cần ôn và điểm mới nhất lưu cục bộ, chỉ hiện khi bản ghi lịch sử còn tải được. Không chứa tên, token hay văn bản bài học trong cờ. PracticeDialog dùng chính ViewModel của Fragment cha. Không dựa vào chuỗi do mô hình trả về để quyết định đáp án. Mỗi lần hủy câu hỏi đóng cuộc gọi client và tải lại lịch sử, không bảo đảm máy chủ đã ngừng xử lý.
- 4.7 và 4.8 · Không thay quyền, manifest, build, giới hạn tệp, database, giao thức gọi hoặc kênh realtime. Không có hoạt động Quick Camera. Kiểm tra kiến trúc theo thay đổi so với bản lưu, không kết luận những khác biệt đã tồn tại trước đây được duyệt.

## Câu hỏi cần chủ phần việc xác nhận

1. Huy có đồng ý giữ thứ tự năm tab Loop, Theme.StudyTalk DayNight và lối tắt Nhóm về cùng tab AI không? Phương án ít thay đổi là giữ thử cục bộ cho tới khi duyệt cả Back và Danh bạ. Không đổi nghĩa nav_contacts.
2. Nhân và Huy có chốt tích hợp trọn mốc đọc, sửa tệp và Outbox của PR 17 sau khi có bản nền gọi thoại không? Giữ clientMessageId, đọc theo tin thấy được, chưa có thỏa thuận cho WorkManager. Khi thêm phản hồi, thu hồi, ghim, tắt thông báo và trạng thái cần chốt quyền và đồng bộ nhiều máy trước.
3. Huy có mở rộng loại bài DOCUMENT và lưu riêng theo tài khoản qua cùng API không? Trước mắt giữ một attachment, không giả số cảm xúc. Huy kiểm tra lối Ôn nhanh trong FeedFragment và chính sách khi bài bị xóa.
4. Hải có duyệt bổ sung trạng thái có phạm vi người xem và album công khai theo quyền bài viết không? Tạm dùng dữ liệu hồ sơ hiện tại, không suy trạng thái online từ statusText. Đổi mật khẩu để PR 17 xử lý.
5. Nam và nhóm có chọn mở rộng nguồn dữ liệu nhóm để có ảnh, mô tả, lịch, bình chọn, mã mời hết hạn và AI theo membership không? Cần chốt migration backend/database/open.js, quyền sau khi mất tư cách và cơ chế dọn dữ liệu. Không dùng JWT làm mã mời. Trước mắt giữ thông tin thật, quyền ADMIN/MEMBER và trợ lý riêng.
6. Nhân và Huy có duyệt mở rộng attachment hiện tại cho audio với giới hạn thời lượng, codec và dung lượng nào? Chưa cho phép audio trong bộ lọc. Huy xác nhận quy trình tích hợp gọi thoại từ main trước khi thảo luận video DIRECT, không đổi callId thành conversationId.

## Lộ trình tích hợp riêng

Lấy mốc main được nhóm duyệt trong phiên tích hợp có quyền riêng. Đối chiếu từng hàng evidence/main.tsv. Rà backend/config/settings.js, backend/server.js, services/realtime.js và hai dịch vụ gọi trước. Sau đó review app/build.gradle.kts, AndroidManifest.xml, GroupRealtime, GroupRealtimeViewModel, MainActivity, ChatFragment và fragment_chat.xml cùng layout, chuỗi gọi và runner. Giữ thay đổi hiện tại của bốn người, rà từ diff theo chức năng. Kiểm thử gọi thật và bảo toàn trạng thái phiên. Chỉ rà phần PR 17 sau khi Huy xác nhận. Lượt này không ghép, không sửa cây gốc và không đề nghị ghép thẳng bản thử.

## Cuộn phòng chat · Scroll-20261223-081234

Đã đối chiếu nhánh từ xa qua ls-remote và PR #17 ngày 23/12/2026. UI ở 7494fede với thay đổi chưa commit. main 75cc6666 và gia-huy 37399c5b khác nền UI. PR #17 mở ở trạng thái nháp. Sao lưu 505 tệp, giải nén và kiểm tra SHA-256 trước khi sửa.

| Hạng mục | Mẫu nhóm, tính từ ui/chat/ | Loop hiện tại | Quyết định | Dự kiến và kiểm chứng |
|---|---|---|---|---|
| Cuộn | ChatFragment.java · LinearLayoutManager · 75cc6666 | Giữ 8 dòng ngoài vùng nhìn | MỞ RỘNG | ChatFragment.java, thử giới hạn riêng với tin chữ. So atrace và gfxinfo ở hai độ dài vuốt trên A/B |
| Dòng tin | ChatAdapter.java · onBindViewHolder · 75cc6666 | Dòng gọn, menu sao chép | DÙNG LẠI | Giữ adapter, đo số lần tạo, gắn, so ảnh và thử menu. Mở rộng androidTest/ui/chat/ChatLayoutCheck.java nếu giữ tối ưu |
| Mốc đọc | ChatFragment.java · markVisibleMessage · 37399c5b | Chưa tích hợp nhánh Huy | DÙNG LẠI | Giữ nguyên listener cuộn và vị trí neo. Huy và Nhân rà khi ghép phần chat, chưa ghép PR |

Phạm vi chỉ dành cho hiển thị RecyclerView trong Fragment. Không thêm nguồn dữ liệu, đổi hợp đồng hay thay cấu trúc dự án. Giữ các khác biệt theme và dock đã ghi ở trên.

Đã giữ phương án MỞ RỘNG. Giới hạn đệm 16 cho danh sách hơn 8 dòng chữ trên máy không báo ít RAM, 8 cho các trường hợp còn lại. RecyclerView quản lý vòng đời, không có bản sao lịch sử riêng. Kiểm tra ở ChatLayoutCheck. Giữ riêng khả năng tích hợp với PR #17 cho Huy và Nhân review. Bằng chứng tại `báo cáo cục bộ/Loop-4.0/Scroll-20261223-081234/HIEU-NANG.md`.

## Tích hợp trên thanh-nam · 23/12/2026

Các mục trên mô tả lịch sử của cây thử UI. Nhánh tích hợp bắt đầu từ c0e80b5 và cập nhật thẳng tới main 75cc666. Bản vá Loop dùng mốc chung 7494fed. Không nhập 6 commit của gia-huy 37399c5 trong PR #17.

| Điểm giao nhau | Quyết định ghép và kiểm chứng |
|---|---|
| Manifest và MainActivity | Duy trì CallActivity nội bộ, quyền gọi thoại, nhận lời mời bằng GroupRealtimeViewModel và Session.VALID. Giữ theme khởi động, adjustResize, dock và cập nhật hồ sơ. |
| GroupRealtime và server.js | Tách trường callId, userId và updatedAt trong cùng kiểu sự kiện. Dùng một kết nối realtime, kênh báo hiệu cuộc gọi hiện hữu và cùng backend Express. Giữ profile.changed, feed.changed và chat.message. |
| ChatFragment và fragment_chat.xml | Duy trì chat_call, kiểm tra phiên, tên và avatar, tải lại, menu, vị trí đọc và giới hạn bộ nhớ đệm của Loop. Luồng DIRECT và GROUP qua hợp đồng chung. |
| GroupRoomTestRunner | Dùng chung runner, giữ kịch bản WebRTC, hồ sơ, chat và kiểm tra hai ngôn ngữ. Trả groups_title về Study groups và Nhóm học tập theo kiểm thử của main. |
| API | Giữ tài liệu báo hiệu WebRTC và phần mở rộng hồ sơ đã có trong Loop. Không phát sinh hợp đồng để giải quyết xung đột. |
| Giao diện | Bản nhóm dùng Auralis sáng. Nhánh này giữ Theme.StudyTalk với Emerald sáng và tối qua tài nguyên DayNight. Theme.StudyTalk.Groups kế thừa theme chung, bỏ override tối cũ tách riêng. Danh bạ ở nút tạo chat, AI có tab riêng và mở được từ Nhóm. |

Trước khi ghép PR #17 cần Huy và Nhân rà các thao tác chọn, mở tệp, đánh dấu đã đọc, số chưa đọc và lưu tin chờ theo tài khoản. Hải rà luồng mật khẩu khi thay đổi đó vào main. Giữ nguyên xử lý nghiệp vụ của từng phần khi đối chiếu các thế hệ bố cục khác nhau.
