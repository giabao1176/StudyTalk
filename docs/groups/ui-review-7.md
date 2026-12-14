# Groups và trợ lý học tập · Giai đoạn 7

Nguyễn Thành Nam · 13/12/2026 · `integration/thanh-nam-account-3.3` · checkpoint trước thay đổi `e038800`

## Phạm vi bàn giao

Mở thư mục `android`. Cả backend và Android phải thuộc worktree này. Nhánh `thanh-nam` ở `008f101` chưa chứa các tích hợp sau đó.

| Phần của Nam | Chức năng đã có trên nhánh tích hợp |
| --- | --- |
| [Groups REST](api-3.3.md) | Tạo nhóm kèm ADMIN, danh sách nhóm của tôi, chi tiết, danh sách thành viên, đổi tên, thêm và xóa MEMBER. |
| [Tra cứu](groups-4.1.md) | ADMIN tra cứu đúng số điện thoại qua POST. Chỉ trả ứng viên có thể thêm hoặc null. Tra cứu phía server và lọc theo tên trong danh sách hiện tại là hai thao tác riêng. |
| [Android](android-3.4.md) | Java, XML, View Binding, MVVM, Retrofit, OkHttp, Gson và Room. Xem cache theo tài khoản, báo mất mạng và khóa thao tác quản trị khi offline. |
| [Đồng bộ](realtime-4.2.md) | WebSocket báo thay đổi nhóm khi ứng dụng hoạt động. REST xác minh lại dữ liệu sau reconnect, cập nhật Room, loại bỏ cache khi mất quyền. |
| [Trợ lý](../ai/assistant-6.md) | Giải thích, tóm tắt, tạo câu hỏi, thử lại, sao chép, phân trang và xóa lịch sử của tài khoản. Chỉ kiểm thử MockAiProvider và phản hồi HTTP dựng trong test. |

## Giao diện và chất lượng mã nguồn

Áp dụng [quy ước Auralis](../giao-dien/quy-uoc.md) và `study_design.xml` của `origin/main`. Không sửa tài nguyên chung, Activity, Account, Contacts, Chat hoặc cấu hình build trong giai đoạn 7.

- Danh sách có lối vào trợ lý, nút tạo nhóm, thẻ nhóm có số thành viên và vai trò ADMIN, trạng thái trống, thanh tải và nút làm mới. Bỏ hiệu ứng thay toàn bộ hàng khi Room cập nhật phần đầu danh sách để tránh nhấp nháy.
- Chi tiết đặt thông tin nhóm và hành động quản trị trong một thẻ. Nút bút chì đổi tên, nút thùng rác xóa thành viên sau xác nhận. Tìm kiếm theo tên, xóa bộ lọc, tra cứu số và xem tên ứng viên trước khi thêm. Bộ đếm tên nhóm tính theo mã Unicode, trùng cách đếm giới hạn 100 của server.
- Trợ lý hiển thị rõ nguồn phản hồi, dùng nhãn ngắn cho ba loại câu hỏi, bộ đếm 4.000 ký tự, nút làm mới và xóa ở phần lịch sử. Thẻ hỏi đáp co giãn theo nội dung. Đánh dấu dữ liệu sao chép là nhạy cảm và yêu cầu bàn phím không học nội dung ô hỏi và số điện thoại. Hệ điều hành và IME quyết định cách xử lý. Nội dung đã sao chép vẫn tồn tại trong clipboard.
- Dùng `Theme.StudyTalk.Groups` trong phạm vi màn hình và hộp thoại. Chế độ sáng dùng nền của Activity. Nền tối chỉ áp dụng cho Groups và trợ lý. Thẻ bo 24dp, điều khiển bo 12dp, khoảng cách chính 8/16/24dp. Nút biểu tượng 48dp có mô tả, thao tác xóa đọc kèm tên người. Thanh trên, thanh dưới và màu biểu tượng hệ thống vẫn phụ thuộc giao diện chung.
- [GroupsInsets](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupsInsets.java) đo lại phần bàn phím che sau khi thanh điều hướng đổi kích thước. Chỉ cuộn đến trường nhập và nút gửi nếu còn đủ chỗ. Ở màn hình ngang có thể cuộn tiếp. Lần chạy đầu phát hiện ô nhập bị che khi tính chiều cao bàn phím hai lần. Bản sửa đã qua kiểm tra tọa độ vùng hiển thị với IME mở.
- [GroupsViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupsViewModel.java) gộp lượt đọc đang chạy cho cùng màn hình. Điều hướng sang nhóm khác vẫn được phép. Cả hai ViewModel kiểm tra số thứ tự khi luồng nền nhận việc từ hàng đợi và trước lúc cập nhật UI. Đổi phiên hoặc hủy ViewModel làm lượt cũ mất hiệu lực. Không coi việc bỏ callback là rollback thao tác đã đến server. Fragment tháo adapter và giải phóng binding theo vòng đời view. Hộp thoại chỉ đăng ký observer một lần khi hiện.
- [Repository Groups](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/RoomGroupsRepository.java) xác nhận lại Bearer trước và sau mỗi HTTP. [DAO](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupDao.java) lọc theo tài khoản và thay chi tiết trong transaction. [GroupRealtime](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupRealtime.java) bỏ callback cũ theo lượt kết nối, socket và token. Retry tăng dần từ 1 đến 30 giây, dừng với 401 hoặc 4401.
- [Backend Groups](../../backend/services/groups.js) kiểm tra vai trò từ Membership. Thay đổi ghi bằng prepared statements và transaction, chỉ phát WebSocket sau COMMIT. Khóa tạo nhóm chống lặp theo người tạo. [API trợ lý](../../backend/routes/assistant.js) kiểm tra lại phiên trước khi lưu, giới hạn 5 lượt mỗi phút mỗi tài khoản, một yêu cầu đồng thời, timeout 20 giây. Không giữ transaction SQLite trong lúc chờ nhà cung cấp. Khóa OpenAI chỉ đọc trong cấu hình server khi chọn OpenAI. Không thay đổi hợp đồng REST hoặc WebSocket ở bước này.

### Phân loại lint

| Nhóm cảnh báo | Trước | Sau | Cách xử lý |
| --- | ---: | ---: | --- |
| UnusedResources | 3 | 1 | Dùng lại study_card và study_error. Giữ intro của khung chung. |
| GradleDependency, NewerVersionAvailable, AndroidGradlePluginVersion, OldTargetApi | 9 | 9 | Giữ nguyên SDK, AGP và phiên bản thư viện. |
| UseTomlInstead | 7 | 7 | Chờ quyết định quy ước Gradle chung. |
| DataExtractionRules, MissingApplicationIcon | 2 | 2 | Cần nhóm review sao lưu, chuyển máy và icon cho toàn ứng dụng trước khi phát hành. |
| ApplySharedPref | 1 | 1 | SessionStore do Hải quản lý. Không tự thay cơ chế ghi phiên. |
| Tổng | 22 | 20 | Không thêm suppression. Ba cảnh báo vẽ nền trùng phát sinh khi chỉnh UI đã được giải quyết. |

## Kết quả chạy thực tế ngày 13/12/2026

| Bài kiểm tra | Kết quả |
| --- | --- |
| Backend `npm.cmd test` | 43/43 đạt, không bỏ qua. Bao gồm JWT, transaction rollback, thu hồi phiên, hạn mức, timeout, cách ly lịch sử và nhận group.created qua WebSocket trong khi provider đang chờ. |
| Android | Build debug và APK instrumentation thành công. 54/54 test JVM, không bỏ qua. Bổ sung test đọc trùng khi xoay, chặn ghi chờ sau đăng xuất, khóa tạo nhóm offline, bỏ kết quả AI đến muộn trên luồng UI. Lint 0 lỗi và 20 cảnh báo. |
| [Bố cục](../../android/tools/verify-groups.cjs) | Medium Phone API 37, tiếng Anh nền tối, cỡ chữ 1,5. Tên rỗng báo lỗi. Tên dài hiển thị đến ký tự cuối trên thẻ và chi tiết, cả khi xoay. Nhập tìm kiếm với bàn phím mở, kiểm tra kết quả rỗng và khôi phục. |
| [Trợ lý](../../android/tools/verify-assistant.cjs) | Hai lượt đạt trên 5580, tiếng Anh nền tối 150% và tiếng Việt nền sáng 100%. Kiểm tra IME, xoay dọc/ngang giữ bản nháp, lỗi kết nối do ngắt socket HTTP, thử lại, đang tải, ba chế độ, nhãn mock, nội dung và cờ nhạy cảm của clipboard, tải lại lịch sử, hủy/xác nhận xóa và đổi phiên trong khi chờ. |
| [Hai máy](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupDeviceFlow.java) | API 37, 5580 tiếng Việt sáng và 5582 tiếng Anh tối. A tạo nhóm, tra cứu B và xoay máy trong hộp thoại, thêm B, không thêm trùng, đổi tên, thêm Duy. B tự nhận thay đổi, không thấy hành động ADMIN. Ngắt mạng B, đổi tên bên A, bật mạng B và xác nhận socket mới đồng bộ bù. Xóa B, kiểm tra quyền và cache sau khi dừng server. Khởi động lại, đổi tài khoản trên A và thu hồi phiên. Tất cả các bước đạt. |
| Tài nguyên | Hai ngôn ngữ khớp 41 mục Groups và 36 mục trợ lý, gồm placeholder. Rà 7 nút dùng GroupsIcon, nhãn xóa từng người được gán trong adapter. |

Hai máy ảo dùng `-read-only -no-snapshot`. Script chạy cùng mã server StudyTalk với SQLite và khóa phiên riêng cho từng kịch bản. System UI của máy 5582 từng báo chậm trong lúc khởi động, đã đợi máy ổn định trước bài hai thiết bị. Runner dùng thao tác View trong instrumentation cùng với bàn phím và xoay máy thật của emulator. Chưa thử TalkBack, máy vật lý, mọi cỡ chữ, kiểm tra heap bằng profiler hoặc đo chi phí và chất lượng OpenAI. Không khẳng định hỗ trợ tối toàn ứng dụng. Biểu tượng status bar có độ tương phản thấp khi hệ thống chọn nền tối nhưng Activity vẫn sáng.

### Chạy lại

Từ PowerShell với Node, JDK và Android SDK hiện tại. Nếu máy mới, chạy `npm.cmd ci` ở backend và bỏ `--offline` ở lần tải Gradle đầu. Dùng hai emulator thử nghiệm đã khởi động, đang đăng xuất, cổng 8080 trống. Không dùng máy cá nhân cho các lệnh dưới vì bài thử thay đổi cấu hình hiển thị và tạm ngắt mạng của B. Thay serial cho đúng kết quả `adb devices`.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
npm.cmd test
Set-Location ..\android
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue --rerun-tasks --offline --max-workers=2 -q --console=plain
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb devices
$a = 'emulator-5580'
$b = 'emulator-5582'
foreach ($s in $a,$b) {
    & $adb -s $s install -r -t app/build/outputs/apk/debug/app-debug.apk
    & $adb -s $s install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    & $adb -s $s shell settings put secure show_ime_with_hard_keyboard 1
    & $adb -s $s shell cmd locale set-app-locales vn.edu.course.studytalk --user 0 --locales en-US
    & $adb -s $s shell cmd uimode night yes
}
& $adb -s $a shell settings put system font_scale 1.5
node tools/verify-groups.cjs $a --preview --evidence
node tools/verify-assistant.cjs $a --evidence
# Lưu ảnh tiếng Anh riêng trước khi chạy lại cùng tên file.
& $adb -s $a shell settings put system font_scale 1
& $adb -s $a shell cmd uimode night no
& $adb -s $a shell cmd locale set-app-locales vn.edu.course.studytalk --user 0 --locales vi-VN
node tools/verify-assistant.cjs $a --evidence
node tools/verify-groups.cjs $a $b --evidence
```

Bản debug trỏ tới `10.0.2.2:8080`. Khi tự demo, dùng [cách chạy mock](../ai/assistant-6.md#cách-chạy-mô-phỏng-miễn-phí). Không cần thiết lập khóa OpenAI. Script xuất ảnh vào `android/build/groups-evidence` và `android/build/assistant-evidence`.

### Ảnh trên máy ảo

| Tạo nhóm | Chi tiết quản trị | Trợ lý mô phỏng |
| --- | --- | --- |
| ![Tạo nhóm](screenshots/7/realtime-00-create.png) | ![Quản trị](screenshots/7/realtime-02-admin.png) | ![Trợ lý](screenshots/7/day-01-draft.png) |

- Groups trên hai thiết bị · [Nhóm trống](screenshots/7/realtime-00-empty.png) · [Tạo nhóm](screenshots/7/realtime-00-create.png) · [Xác nhận ứng viên](screenshots/7/realtime-01-lookup.png) · [Quyền ADMIN](screenshots/7/realtime-02-admin.png) · [Đổi tên](screenshots/7/realtime-02-rename.png) · [Máy B nhận nhóm](screenshots/7/realtime-03-invited.png) · [B ngoại tuyến](screenshots/7/realtime-06-offline-member.png) · [B kết nối lại](screenshots/7/realtime-07-reconnected.png) · [Xóa thành viên](screenshots/7/realtime-07-confirm.png) · [B mất quyền](screenshots/7/realtime-08-removed.png) · [Cache của ADMIN](screenshots/7/realtime-09-offline.png)
- Kiểm tra bố cục · [Tên dài, chữ 150%](screenshots/7/preview-ui-long-list.png) · [Tên trống](screenshots/7/preview-ui-invalid.png) · [Chi tiết xoay ngang](screenshots/7/preview-ui-landscape.png) · [Bàn phím khi lọc](screenshots/7/preview-ui-filter.png)
- Trợ lý tiếng Việt · [Bản nháp](screenshots/7/day-01-draft.png) · [Bàn phím khi hỏi](screenshots/7/day-07-keyboard.png) · [Ngắt HTTP và thử lại](screenshots/7/day-02-retry.png) · [Phản hồi mô phỏng](screenshots/7/day-03-answer.png) · [Xác nhận xóa](screenshots/7/day-05-confirm.png)
- Trợ lý tiếng Anh · [Lịch sử mô phỏng, chữ 150%](screenshots/7/night-04-history.png) · [Trợ lý nền tối](screenshots/7/night-01-draft.png)

## Tình trạng tích hợp và bản nháp Pull Request

Đã fetch và đối chiếu cả lịch sử, patch và mã nguồn trên `origin/main` ở `383a419`. Cả hai worktree đều báo Already up to date khi chạy `git merge --ff-only origin/main`. `git cherry origin/main origin/thanh-hai` vẫn đánh dấu cộng cho `3e87bde`. Main chỉ có AccountFragment dạng placeholder, chưa có SessionStore, AccountViewModel hay backend/account. Chưa có cả bản merge lẫn chức năng tương đương qua squash. `origin/thanh-hai` ở `893dde7` không đổi mã Account so với `3e87bde`.

Contacts trên `origin/gia-huy` ở `aef686c` còn dùng SampleContactRepository. Chat trên main và `origin/hieu-nhan` ở `8eb12d8` vẫn kế thừa PlaceholderFragment. Giữ [GroupChatContract](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) với `conversationId` dạng UUID String chuẩn. Chỉ thêm nút mở Chat khi nhóm duyệt đích điều hướng và Chat kiểm tra Membership hiện hành. Không gửi tin nhắn hoặc chạy WorkManager.

### Các commit cần phân tách

| Commit | Phụ thuộc và cách xử lý khi tách |
| --- | --- |
| `b0100b4`, `dabe8ed`, `9970ab4`, `008f101` | Prototype, backend cũ 3.2 và merge Auralis. Lấy trạng thái Groups cuối cùng. Tránh đưa lại server thử hoặc dữ liệu mẫu vào bản chạy. |
| `3e87bde`, `ffb7edc` | Mã Account của Hải và merge thử trong worktree riêng. Loại khỏi lịch sử PR của Nam. |
| `466d94c` | REST Groups dùng `backend/account/server.cjs`, accountApi, account.authenticate, account_users và account_sessions. So khớp `backend/server.js`, `database/open.js`, `database/schema.sql`, `services/health.js`, `services/groups.js`, `middleware/require-user.js` với server đã duyệt. |
| `41ccb41` | Hai sửa tương thích lint trong `ui/account/SessionStore.java` và `src/debug/res/xml/account_network.xml`. Đề nghị Hải xử lý riêng nếu còn thiếu. |
| `dcdc64f` | RoomGroupsRepository đọc SessionStore và account_url. GroupsViewModel dùng ac_expired. Cần AccountViewModel.recheckSession(). So khớp phần Room và runner ở app/build.gradle.kts với dependencies đã có. |
| `f1800ae` | Tra cứu có quyền ADMIN dùng phone và displayName từ account_users. Hợp đồng tra cứu riêng còn chờ review với Hải và Huy. |
| `2afb9c8` | GroupRealtime, GroupsFragment và MainActivity cần AccountViewModel.sessionAvailable(). Tách phần kết nối vòng đời khỏi Account. Backend dùng authenticate và jti của phiên đã lưu. |
| `e038800` | `database/assistant.sql` tham chiếu account_users.id. Router cần kiểm tra lại phiên. RestAssistantRepository dùng SessionStore, account_url. AssistantFragment dùng sessionAvailable và recheckSession. |
| Giai đoạn 7 | Lấy UI, tài nguyên cục bộ, ViewModel, kiểm thử và tài liệu sau khi các phụ thuộc trên đã chạy trên main mới. |

Hai hàm `recheckSession()` và `sessionAvailable()` là phần nối do Nam thêm ở nhánh thử, chưa có trên nhánh Hải. Ngoài hai file Java Account nêu trên và XML mạng debug, giữ nguyên mã Account đã duyệt, kể cả layout, manifest và cấu hình URL. Cần thống nhất điểm nối phiên với Hải ngay cả khi Account đã được squash.

### Nội dung PR dự kiến

**Tiêu đề** — ThanhNam - Add - Integrate study groups, realtime updates and study assistant.

**Phạm vi** — REST Groups và quyền ADMIN/MEMBER, Room theo tài khoản, đồng bộ WebSocket, trợ lý học tập sau JWT, giao diện Auralis trong tab Nhóm & AI. Backend dùng chung dữ liệu Account. Chưa gồm Chat, Contacts, WorkManager hoặc kết quả chạy model thật.

**Cần review** — Hải kiểm tra hợp đồng phiên và migration trên bản sao. Huy kiểm tra API tra cứu, giao diện và điều hướng. Nhân xác nhận hợp đồng Chat sau khi có màn hình thật. Đây là đề nghị review, chưa gửi cho thành viên.

**Trình tự chuẩn bị sau khi Account được duyệt**

1. Fetch lại, kiểm tra tree, `git cherry` và các thay đổi đã squash. Tạo `feature/thanh-nam-groups-ai` từ `origin/main` bằng worktree mới. Không mở PR trực tiếp từ nhánh tích hợp.
2. Chuyển theo phạm vi file của Nam, bắt đầu từ Groups REST, Room, WebSocket, trợ lý rồi UI và test. Đối với server, package, cấu hình Android và MainActivity, chọn từng phần còn thiếu sau đối chiếu. Không chép đè file đã được người khác cập nhật.
3. Kiểm tra `git diff --check origin/main...HEAD`, `git diff --name-status origin/main...HEAD` và `git log origin/main..HEAD` sau commit cục bộ. Đảm bảo không đưa lại Account hoặc bí mật. Chạy lại toàn bộ lệnh bên trên trên nhánh PR. Kết quả nhánh tích hợp chưa thay thế cho lần kiểm tra đó.
4. Khi đủ điều kiện, trình Nam xem diff và kết quả trước khi công bố PR. Hiện chưa tạo nhánh PR, chưa push hoặc merge vào main.

## Khai báo AI

Nguyễn Thành Nam dùng OpenAI Codex để đối chiếu Git, rà soát mã và thiết kế, viết thay đổi Android và test, chạy lệnh, kiểm tra ảnh máy ảo và soạn báo cáo. Tái sử dụng Account của Thanh Hải và thiết kế chung của Gia Huy. Tất cả câu trả lời trong ảnh là dữ liệu mô phỏng. Chưa có đánh giá từ model thật hay xác nhận review từ thành viên.
