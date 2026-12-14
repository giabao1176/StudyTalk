# Groups 4.2 · Đồng bộ nhóm qua WebSocket có xác thực

**Nguyễn Thành Nam · 13/12/2026 · Bản tích hợp cục bộ**
Nhánh `integration/thanh-nam-account-3.3`, kế tiếp `f1800ae`. Mở Android và backend bên trong `repository`. [Hợp đồng sự kiện v1](../api-contract.md) · [REST Groups](api-3.3.md) · [Thêm thành viên theo số điện thoại](groups-4.1.md) · [Cấu hình server](../../backend/README.md)

> Báo cáo này ghi nhận checkpoint WebSocket. Xem [giai đoạn 7](ui-review-7.md) để đối chiếu giao diện Groups, trợ lý học tập và kịch bản kiểm thử mới.

## Phạm vi đã xác minh

Sau khi fetch, `origin/main` ở `383a419` đã có trong cả hai nhánh. `thanh-nam` giữ nguyên `008f101`. Cây Account của Hải tại `origin/thanh-hai` (`893dde7`) không có thay đổi nghiệp vụ so với `3e87bde`. `origin/gia-huy` (`aef686c`) còn dùng SampleContactRepository. `origin/hieu-nhan` (`8eb12d8`) có ChatFragment kế thừa PlaceholderFragment. Giữ nguyên [GroupChatContract](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) và [bàn giao Chat](groups-4.1.md#hợp-đồng-mở-chat-đang-chờ-hiếu-nhân).

Ứng dụng tự đồng bộ tạo nhóm, đổi tên, thêm và xóa thành viên trong lúc hoạt động. Khi quay lại ứng dụng hoặc kết nối lại, máy lấy trạng thái hiện hành. Chưa có Chat thật, điều hướng tới Chat, trợ lý AI, WorkManager hoặc gửi khi ngoại tuyến. Không đưa nhánh tích hợp vào PR chính thức khi Account chưa được review.

## Từ thao tác của A đến màn hình của B

1. A ghi qua REST với Bearer. [Dịch vụ Groups](../../backend/services/groups.js) xác minh vai trò và ghi SQLite trong `BEGIN IMMEDIATE`. Hàm giao dịch chỉ trả về sau COMMIT. Nhánh rollback không gọi phát sự kiện. Nếu việc phát bị gián đoạn sau COMMIT, client có thể kết nối lại để đọc bù.
2. [HTTP server](../../backend/server.js) dùng `ws` 8.23.2 ở chế độ `noServer`. [Bộ quản lý kết nối](../../backend/services/realtime.js) chỉ nhận upgrade tại `/api/realtime` với header Bearer. `account.authenticate()` của Hải xác minh chữ ký, `exp`, `sub` và phiên `jti` trong `account_sessions`. Không truyền JWT qua URL hoặc ghi vào log. Mỗi UUID tài khoản ánh xạ tới một tập kết nối trong bộ nhớ. Từng thiết bị có thể sử dụng phiên riêng.
3. Server đọc lại `memberships` sau khi ghi và kiểm tra lại phiên từng kết nối trước khi gửi. Thành viên hiện tại nhận loại thay đổi và UUID hội thoại. Riêng tài khoản bị xóa nhận `group.invalidated` với UUID cũ để dọn cache. Người ngoài không nhận thông báo. Các socket chậm tích lũy quá 64 KiB sẽ bị ngắt để đồng bộ lại.
4. [GroupRealtime](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/GroupRealtime.java) nhận thông báo bằng OkHttp. [RoomGroupsRepository](../../android/app/src/main/java/vn/edu/course/studytalk/data/groups/RoomGroupsRepository.java) đọc lại chi tiết và từng trang thành viên qua Retrofit. Khi hợp lệ, DAO lưu tóm tắt và thay danh sách thành viên trong cùng giao dịch Room. LiveData của DAO cập nhật danh sách và màn hình chi tiết qua GroupsViewModel. B được thêm sẽ thấy dòng nhóm mới kể cả khi đang ở danh sách trống.
5. Khi mất quyền, Repository xóa đúng cặp `accountId, conversationId` và danh sách thành viên liên quan, sau đó đọc lại danh sách qua REST. HTTP 404 chi tiết cũng loại bỏ bản ghi tương ứng. Giao diện ẩn tên và thành viên khi nhóm biến mất. REST vẫn kiểm tra từng quyền đọc và ghi.

### Vòng đời và đồng bộ bù

- MainActivity hiện là Activity duy nhất. [GroupRealtimeViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupRealtimeViewModel.java) giữ kết nối qua các tab và khi xoay máy. Dừng khi Activity thực sự xuống nền, bị hủy hoặc Account bắt đầu đăng xuất. AccountViewModel chỉ cung cấp LiveData cho biết có thể thử dùng phiên. JWT tiếp tục nằm trong SessionStore do Android Keystore bảo vệ.
- WebSocket, REST và ghi Room của Groups dùng chung một luồng tuần tự để tránh GET cũ ghi đè tác vụ mới. Callback phải khớp lượt kết nối, đối tượng socket và token hiện hành. Repository đối chiếu lại phiên trên từng request, kể cả khi đăng nhập lại với cùng UUID. JWT chỉ được đọc ở luồng nền. HTTP 401 hoặc mã đóng 4401 dừng retry, ẩn dữ liệu và yêu cầu Account kiểm tra phiên.
- Server ping mỗi 20 giây, kiểm tra lại phiên và ngắt kết nối không trả pong ở nhịp kế tiếp. OkHttp cũng ping sau mỗi 20 giây để phát hiện kết nối im lặng. Mất mạng hoặc đồng bộ REST lỗi tạm thời dẫn tới thử lại sau 1, 2, 4, 8, 16 rồi tối đa 30 giây. Thành công đưa thời gian chờ về 1 giây. Timer cũ bị bỏ qua khi đổi lượt kết nối.
- Mỗi lần mở socket, tải hết `GET /api/conversations?type=GROUP&limit=100` đến khi `nextCursor` là null rõ ràng. Cursor lặp, thiếu trường cursor, dữ liệu lỗi hoặc mất mạng giữa các trang đều ngăn thay toàn bộ danh sách. Sau khi đối chiếu các nhóm còn quyền, đọc lại những danh sách thành viên đã lưu, kể cả khi số lượng không đổi. Trường hợp thu hồi có thông báo đích danh hoặc 404 được xử lý ngay.
- Khi mất kết nối, màn hình có thể hiển thị dữ liệu cũ kèm cảnh báo. Quyền quản trị bị khóa khi màn hình báo ngoại tuyến. Máy ngoại tuyến chỉ phát hiện thay đổi quyền khi liên lạc lại được với server. Mỗi tài khoản có vùng cache riêng. Đăng xuất không xóa cache các tài khoản khác.

## Cách tự chạy

Dùng Node.js 26.15.0 và npm 11.21.3 như lần kiểm thử. Giữ JDK của Android Studio, SDK, AGP, Gradle và thư viện Android hiện có. Cài phụ thuộc backend theo lockfile khi thiết lập lần đầu.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
npm.cmd ci
npm.cmd test
Set-Location ..\android
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline --max-workers=2 --console=plain -q
& $adb devices
```

Nếu máy mới chưa có cache Gradle, bỏ `--offline` lần đầu. Dùng hai AVD thử riêng, có Wi-Fi và dữ liệu di động bật. Trên máy của Nam, có thể mở lại hai AVD đã tạo trong `android/build` bằng đoạn dưới từ thư mục `android` nếu chưa dọn build và hai cổng còn trống. Hai AVD này chỉ lưu cục bộ, không thuộc Git. Trên máy khác có thể tạo hai AVD thử bằng Device Manager.

```powershell
$env:ANDROID_AVD_HOME = Join-Path $PWD 'build\realtime-tools\avds'
$emu = Join-Path $env:ANDROID_HOME 'emulator\emulator.exe'
& $emu -list-avds
foreach ($port in 5580,5582) {
    Start-Process -FilePath $emu -ArgumentList @('-avd',"Groups42_$port",'-port',$port,'-no-snapshot','-gpu','host')
}
```

Đợi cả hai máy khởi động xong. Thay hai serial dưới đây theo ADB. Script điều khiển chế độ máy bay, Wi-Fi và dữ liệu di động của B. Chỉ chạy trên máy thử. Để trống cổng 8080. Script tự tạo SQLite và khóa JWT ngẫu nhiên, khởi động rồi dừng backend. Khi demo bằng tay, chạy server riêng theo [README backend](../../backend/README.md) và bỏ lệnh chạy script.

```powershell
foreach ($serial in 'emulator-5580','emulator-5582') {
    & $adb -s $serial install -r -t app/build/outputs/apk/debug/app-debug.apk
    & $adb -s $serial install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    & $adb -s $serial shell am instrument -w vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner
}
node .\tools\verify-groups.cjs emulator-5580 emulator-5582 --evidence
```

Bản debug dùng `http://10.0.2.2:8080/` và WebSocket cùng host. Chỉ dùng dữ liệu thử trên môi trường này. Triển khai thật cần HTTPS/WSS. APK debug nằm trong `android/app/build/outputs/apk/debug`. Ảnh tự động nằm trong `android/build/groups-evidence`. Kiểm tra thời gian tạo và nội dung ảnh trước khi chọn đưa vào báo cáo.

## Kết quả kiểm thử ngày 13/12/2026

| Phạm vi | Kết quả thực tế |
| --- | --- |
| Trước thay đổi | Backend 28/28. Android 39/39. Lint 0 lỗi, 25 cảnh báo. |
| `npm.cmd test` | **33/33**. [Năm test mới](../../backend/tests/realtime.test.js) kiểm tra JWT sai, hết hạn và thu hồi, các phiên cùng tài khoản, người ngoài, bốn thay đổi, gửi lặp, rollback, mất pong và đóng phiên hết hạn. |
| Gradle | Build debug và androidTest thành công. **46/46** test JVM. Lint **0 lỗi, 25 cảnh báo**. Các test mới bao gồm backoff, bỏ qua callback cũ, phiên đăng nhập lại, quyền khi offline, nhận sự kiện và cursor thiếu. |
| Instrumentation | [GroupRoomTestRunner](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupRoomTestRunner.java) PASS trên hai API 37. Room thật trong RAM, HTTP giả lập riêng cho bài phân trang. Ngắt trang hai giữ nguyên dữ liệu cũ. Thử lại đủ hai trang thay danh sách đúng. |
| [Kịch bản hai máy](../../android/tools/verify-groups.cjs) | Đạt các bước `second`, `watch`, `first`, `invite`, `rename`, `extra`, `catchup`, `remove`, `offline`, `gone`, `switch`, `expired`. AVD mới Groups42_5580 và Groups42_5582, API 37, ứng dụng tiếng Việt. Heartbeat server của bài thử rút xuống 2 giây. |

Hai bản AVD chỉ đọc thử ban đầu gặp System UI không phản hồi sau khi chuyển người dùng. Kết quả và ảnh bên dưới lấy từ hai AVD thử mới trong thư mục build, không dùng dữ liệu cá nhân. Một test JVM cũ từng thử thêm người ngay khi ngoại tuyến. Đã cập nhật để kiểm tra quyền bị khóa, đồng bộ lại rồi thử tình huống lỗi tiếp theo.

### Các bước đối chiếu và ảnh minh chứng

A và B đăng ký, đăng xuất rồi đăng nhập bằng UI qua Account thật. B chờ ở danh sách trống. A tạo Nhóm Java, tìm Bình và xoay ngang rồi dọc trong hộp thoại. Server đếm được đúng một lần mở socket của A trong lượt mời. B tự thấy nhóm mới, chỉ chạm vào dòng nhóm để mở chi tiết một lần. [Mã kiểm thử UI](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupDeviceFlow.java) không bấm Làm mới trong luồng theo dõi của B. Tài khoản Duy được tạo qua REST trong SQLite thử để A thêm từ giao diện.

| B được thêm | A đổi tên, B thấy tên mới | A thêm Duy, B thấy 3 người |
| --- | --- | --- |
| ![Danh sách B](screenshots/4.2/03-invited.png) | ![Chi tiết B](screenshots/4.2/04-renamed.png) | ![B thấy ba thành viên](screenshots/4.2/05-count.png) |

Script tắt mạng của B, đợi thông báo mất kết nối, cho A đổi tên lần nữa rồi bật mạng B. Server kiểm tra B không mở lại socket cho đến khi bật mạng và có kết nối mới sau đó. B tự thấy tên Ôn thi Java trên màn hình đang mở.

| B ở chế độ máy bay | A đã đổi tên | B kết nối lại |
| --- | --- | --- |
| ![B ngoại tuyến](screenshots/4.2/06-offline-member.png) | ![A trực tuyến](screenshots/4.2/06-online-admin.png) | ![B đồng bộ bù](screenshots/4.2/07-reconnected.png) |

A xóa B, SQLite không còn Membership của B. Màn hình B mất tên và danh sách thành viên. Khi tắt server và mở lại ứng dụng, A thấy hai người trong cache và không thể sửa, B không thấy nhóm. Sau khi bật lại server, A đăng xuất và đăng nhập tài khoản Chi trên cùng máy, danh sách trống. Script đặt hạn phiên Chi về 0 trong database thử, kiểm tra yêu cầu đăng nhập lại và mở lại ứng dụng để kiểm tra phiên đã bị xóa.

| B bị thu hồi quyền | A đọc cache khi server tắt | Tài khoản Chi trên máy A |
| --- | --- | --- |
| ![B mất quyền](screenshots/4.2/08-removed.png) | ![Nút quản trị bị khóa](screenshots/4.2/09-offline.png) | ![Tách cache](screenshots/4.2/10-isolated.png) |

## Các tệp cần review

| Phần | Tệp thay đổi |
| --- | --- |
| Backend | `package.json`, `package-lock.json`, `server.js`, `routes/groups.js`, `services/groups.js`, `services/realtime.js`, `tests/http.js`, `tests/realtime.test.js` |
| Android dữ liệu | `GroupRealtime.java`, `GroupApi.java`, `GroupDao.java`, `RoomGroupsRepository.java` |
| Android vòng đời và giao diện | `MainActivity.java`, `AccountViewModel.java`, `GroupRealtimeViewModel.java`, `GroupsFragment.java`, `GroupsViewModel.java`, `GroupListHeaderAdapter.java`, `groups_strings.xml` ở values và values-vi |
| Kiểm thử Android | `GroupRealtimeTest.java`, `RoomGroupsRepositoryTest.java`, `LiveGroupsViewModelTest.java`, `GroupRoomTestRunner.java`, `GroupDeviceFlow.java`, `tools/verify-groups.cjs` |
| Tài liệu | README ở gốc và backend, `docs/api-contract.md`, `docs/groups/api-3.3.md`, `groups-4.1.md`, `integration-proposal.md`, `realtime-4.2.md` và 9 ảnh trong `screenshots/4.2` |

## Điểm cần giải thích khi bảo vệ

- **Vì sao kiểm tra hai lần?** JWT và phiên cho biết người đang kết nối. Membership tại lúc phát và khi đọc REST quyết định người đó còn quyền với hội thoại nào.
- **Vì sao phát sau COMMIT?** Nếu thêm thành viên thất bại, SQLite rollback cả nhóm. Phát sớm sẽ báo một nhóm chưa tồn tại.
- **Vì sao cần REST khi đã có WebSocket?** Socket chỉ báo thay đổi. REST trả trạng thái chuẩn theo quyền từng người. Tải đủ trang tránh xóa nhầm nhóm nằm ở trang sau. LiveData cập nhật từ Room sau giao dịch.
- **Vì sao không trùng khi xoay?** ViewModel sống qua thay đổi cấu hình. Lệnh bật lặp không tạo thêm socket. Khi đổi phiên, mã lượt kết nối và token loại bỏ kết quả muộn.
- **Giới hạn nào còn lại?** Một tiến trình Node giữ các kết nối trong RAM. Không có nhật ký phát lại hay cơ chế kết nối nền. Đồng bộ lại từng danh sách đã lưu làm tăng số request khi có nhiều nhóm. Chưa thử tải lớn, điện thoại thật hoặc triển khai WSS. Chat cần đích nhận UUID String `conversationId` và tự kiểm tra quyền phía server.

**Khai báo AI.** Nguyễn Thành Nam sử dụng Codex để đối chiếu Git, viết phần đồng bộ WebSocket, điều chỉnh kết nối với Account, kiểm thử và soạn báo cáo. Module xác thực và SessionStore của Thanh Hải được tái sử dụng. AccountViewModel có thêm tín hiệu về tình trạng phiên để điều khiển kết nối. Chưa có xác nhận review từ nhóm.
