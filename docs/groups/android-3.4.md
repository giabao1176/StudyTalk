# Groups 3.4 trên Android

> Đây là ghi nhận tại checkpoint `dcdc64f`. Từ [Groups 4.1](groups-4.1.md), giao diện đã dùng PUT sau bước tìm tài khoản thật. Kịch bản hai máy cũng đã chuyển sang thao tác qua màn hình Android.

Ngày 13/12/2026 · Nguyễn Thành Nam · Nhánh thử `integration/thanh-nam-account-3.3` ở giai đoạn 3.4

Để chạy bản đã tích hợp qua PR #5, mở `android/` bằng Android Studio và chạy máy chủ từ `backend/` trong cùng thư mục gốc StudyTalk trên `thanh-nam`. Xem [mục 5 của bản bàn giao](handover.md#5-hướng-dẫn-chạy-lại). Các bước và kết quả bên dưới ghi lại giai đoạn 3.4.

## Cách trình bày luồng dữ liệu

1. Đăng nhập tại Account. `SessionStore` của Hải mã hóa JWT bằng khóa trong Android Keystore. `GroupSession` đọc `sub` và `exp` từ phiên cục bộ để chọn vùng cache và dừng đọc khi token đã hết hạn. Việc đọc payload cục bộ không xác minh chữ ký. Server dùng `account.authenticate` để kiểm tra chữ ký, phiên `jti` và hạn dùng. Backend lấy người thao tác từ phiên và tra vai trò trong SQLite.
2. Màn hình danh sách và chi tiết dùng chung `GroupsViewModel` của tab Groups. Khi mở chi tiết, Fragment chỉ truyền UUID String `conversationId`. ViewModel dùng Executor chạy công việc nền và chuyển trạng thái về luồng chính. Kết quả tác vụ cũ không được thay trạng thái của lần tải mới.
3. `RoomGroupsRepository` lấy URL từ resource `account_url` theo bản build của Hải. `GroupApi` định nghĩa các DTO và gửi Bearer qua Retrofit, OkHttp và Gson. Client Groups tắt chuyển hướng và không cài bộ ghi log HTTP. Account chưa có client dùng chung công khai. Không lưu JWT hay mật khẩu trong Room.
4. Fragment quan sát LiveData từ DAO qua ViewModel. Room cung cấp dữ liệu đã lưu trong lúc chờ HTTP. Mọi trang phải tải thành công trước khi thay danh sách. DAO ghi theo transaction. Khóa chính gồm `accountId, id` cho nhóm và `accountId, conversationId, userId` cho thành viên. Khóa ngoại có cả `accountId`. Upsert giữ danh sách thành viên khi đổi tên hoặc cập nhật tóm tắt.
5. Mất kết nối vẫn xem được nhóm đã lưu khi còn phiên hợp lệ. Giao diện báo lỗi và có nút làm mới. Ghi cần kết nối, không có hàng đợi gửi nền. Tạo lại cùng nội dung trong cùng hộp thoại dùng lại khóa chống tạo trùng. Room chỉ cập nhật sau phản hồi thành công. Danh sách thành viên được lưu khi đã mở chi tiết trực tuyến.
6. Khi nhận 401, Groups ngắt quan sát và ẩn dữ liệu rồi yêu cầu Account kiểm tra lại bằng luồng khôi phục phiên sẵn có. 403 báo thiếu quyền thao tác. 404 của nhóm hoặc một danh sách đầy đủ không còn nhóm sẽ xóa cache nhóm và thành viên của đúng tài khoản. Khi ngoại tuyến, máy chưa thể biết về việc thu hồi trên server cho đến lần kết nối lại.

## Sáu lời gọi trong ứng dụng

| Hành động | Phương thức và đường dẫn |
| --- | --- |
| Danh sách của tôi | `GET /api/conversations?type=GROUP&limit=100`, có cursor |
| Tạo nhóm do mình quản trị | `POST /api/conversations` với type GROUP, name và header Idempotency-Key |
| Chi tiết | `GET /api/conversations/{id}` |
| Thành viên | `GET /api/conversations/{id}/members?limit=100`, có cursor |
| Đổi tên | `PATCH /api/conversations/{id}` |
| Xóa thành viên | `DELETE /api/conversations/{id}/members/{userId}` |

Xem [hợp đồng 3.3](api-3.3.md) về phân quyền và mã lỗi. Chỉ ADMIN thấy điều khiển quản trị. Server vẫn kiểm tra quyền trên từng request. Chưa có nguồn ứng viên thật từ Contacts nên màn hình chỉ lọc người đang ở trong nhóm. PUT thêm người dùng đã tồn tại trên backend, chưa nối vào Android. `SampleGroupRepository` chỉ có trong test JVM.

## Tự chạy

Mở hai cửa sổ PowerShell tại thư mục gốc StudyTalk. Cửa sổ thứ nhất tạo một database thử và khóa ngẫu nhiên trong môi trường của phiên hiện tại. Khi cài lần đầu, chạy `npm.cmd ci` trong backend.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
npm.cmd test
$env:HOST = '127.0.0.1'
$env:PORT = '8080'
$env:DATABASE_PATH = Join-Path $env:TEMP ("studytalk-" + [guid]::NewGuid() + ".sqlite")
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(32).toString('hex'))"
npm.cmd start
```

Trong cửa sổ thứ hai, dùng máy ảo của Android Studio. Bản debug trỏ tới `http://10.0.2.2:8080/`. Cấu hình HTTP debug chỉ cho phép địa chỉ này. Bản release vẫn cần URL HTTPS triển khai thực tế.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'android')
Invoke-RestMethod http://127.0.0.1:8080/api/health
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb devices
& $adb -e install -r -t app\build\outputs\apk\debug\app-debug.apk
& $adb -e install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& $adb -e shell am instrument -w vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner
& $adb -e shell am start -n vn.edu.course.studytalk/.ui.MainActivity
```

Nếu có nhiều máy ảo, thay `-e` bằng `-s` và mã máy từ `adb devices`. Lệnh instrumentation chạy trực tiếp bộ kiểm tra DAO trên SQLite trong RAM. Đọc dòng PASS hoặc lỗi trả về. Bộ này không nằm trong số test JVM.

1. Tạo hai tài khoản thử qua Account với số gồm 10 chữ số bắt đầu bằng 0 và mật khẩu 8–128 ký tự. Đăng nhập A, vào Groups, tạo nhóm và mở chi tiết.
2. Dùng đoạn sau để thêm B vào nhóm đầu tiên trong database thử mới. Mật khẩu do người kiểm tra nhập ẩn và không được in ra. Nhấn làm mới ở hai máy, đối chiếu vai trò, đổi tên bằng A rồi xóa B. Làm mới ở B để kiểm tra mất quyền.

```powershell
$base = 'http://127.0.0.1:8080/api'
function Connect-StudyTestUser($label) {
    $credential = Get-Credential -Message "Nhập số điện thoại và mật khẩu tài khoản thử $label"
    $body = @{ phone = $credential.UserName; password = $credential.GetNetworkCredential().Password }
    Invoke-RestMethod -Method Post -Uri "$base/account/login" -ContentType 'application/json' -Body ($body | ConvertTo-Json)
}
$a = Connect-StudyTestUser 'A'
$b = Connect-StudyTestUser 'B'
$headers = @{ Authorization = "Bearer $($a.token)" }
$list = Invoke-RestMethod "$base/conversations?type=GROUP" -Headers $headers
$id = $list.items[0].id
Invoke-RestMethod -Method Put -Uri "$base/conversations/$id/members/$($b.user.id)" -Headers $headers
```

3. Mở chi tiết trực tuyến bằng A. Dừng server bằng Ctrl+C, đóng hẳn ứng dụng, mở lại Groups. Kiểm tra tên, thành viên đã lưu và thông báo mất kết nối. Chạy lại riêng `npm.cmd start` trong cửa sổ cũ để giữ khóa và file SQLite. Làm mới và kiểm tra đăng xuất A rồi đăng nhập B trên chính máy đó.

## Chạy kiểm thử hai máy tự động

Dùng **hai máy ảo thử riêng** có cả APK debug và APK androidTest như trên. Không dùng máy chứa dữ liệu cá nhân. Dừng server thủ công để giải phóng cổng 8080. Chạy tại thư mục `android` với đúng hai mã thiết bị từ ADB.

```powershell
node .\tools\verify-groups.cjs emulator-5580 emulator-5582
```

[Script hiện tại](../../android/tools/verify-groups.cjs) đã bổ sung [kiểm tra realtime](realtime-4.2.md#cách-tự-chạy). Ở giai đoạn 3.4, script khởi động server trên localhost bằng SQLite tạm. Chín bước `first`, `second`, `invite`, `member`, `remove`, `offline`, `gone`, `switch`, `expired` dùng Instrumentation để điền form và kích hoạt nút của ứng dụng. A và B đăng ký, đăng xuất, đăng nhập qua Account. Bước PUT chỉ thuộc APK kiểm thử, dùng phiên của A. Sau khi A xóa B, server tắt để kiểm tra cache khi khởi động ứng dụng lại. Lần chạy lại server giữ cùng file và khóa. Trên máy A, ứng dụng chuyển sang tài khoản mới C. Script đặt hạn dùng của đúng một phiên C trong file thử về 0 để kiểm tra 401. Khi kết thúc, script đóng server và dọn file tạm. Cache trên thiết bị thuộc về các tài khoản thử, nên dùng máy ảo không lưu snapshot.

## Thư viện và giới hạn

Dự án chưa có Room dùng chung. Bổ sung `androidx.room:room-runtime:2.8.4` và `room-compiler:2.8.4` qua annotationProcessor cho Java. Dùng lại Retrofit và converter-gson 2.11.0 cùng OkHttp 3.14.9, Gson 2.10.1 trong cây phụ thuộc. Không đổi SDK, AGP, Gradle. Cơ sở dữ liệu Room là cache cục bộ Android. Tài khoản, phiên và dữ liệu chuẩn vẫn do một backend Express và SQLite quản lý.

## Các tệp ở giai đoạn 3.4

Đường dẫn Java bên dưới tính từ package `vn.edu.course.studytalk` trong từng source set của `android/app/src`.

| Vị trí | Thay đổi |
| --- | --- |
| `android/app/build.gradle.kts` | Thêm Room runtime, trình xử lý annotation và tên lớp chạy kiểm thử trên thiết bị. |
| `main/data/groups` | Thêm `GroupApi`, `GroupSession`, `GroupsRepository`, `RoomGroupsRepository`, `GroupDatabase`, `GroupDao`, `GroupConversation`, `GroupMembership`. |
| `main/ui/account` | Thêm phương thức `AccountViewModel.recheckSession()` gọi lại hành động restore hiện có sau 401. |
| `main/ui/groups` | Cập nhật `GroupsFragment`, `GroupsViewModel`, `GroupListFragment`, `GroupListAdapter`, `GroupListHeaderAdapter`, `GroupInfoFragment`, `GroupRosterAdapter`, `GroupMemberFilter`, `RemoveGroupMemberDialogFragment`. Hợp nhất `CreateGroupDialogFragment` và `RenameGroupDialogFragment` vào `GroupNameDialogFragment`. Bỏ `GroupMemberAdapter` của bộ chọn ứng viên mẫu. |
| `main/res` | Cập nhật `dialog_create_group.xml`, `fragment_group_info.xml`, `item_groups_header.xml` và `groups_strings.xml` tiếng Anh, tiếng Việt. Bỏ `item_group_member.xml` của danh sách ứng viên mẫu. |
| `test` | Chuyển `GroupRepository`, `SampleGroup`, `SampleGroupRepository` sang test. Giữ test mẫu qua `SampleGroupsViewModel` và `GroupsViewModelTest`. Bổ sung `RoomGroupsRepositoryTest` và `LiveGroupsViewModelTest` cho mã mới. |
| `androidTest` và `android/tools` | Thêm `GroupRoomTestRunner`, `GroupDeviceFlow` và `verify-groups.cjs`. |
| `docs/groups` | Thêm `android-3.4.md`, cập nhật trạng thái trong `integration-proposal.md` và `api-3.3.md`. |

## Kết quả kiểm thử ngày 13/12/2026

| Kiểm tra | Kết quả trên máy phát triển |
| --- | --- |
| `npm.cmd test` tại backend tích hợp | Đạt 25/25, không bỏ qua test. |
| `assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest processReleaseMainManifest` với `--offline --rerun-tasks --continue --max-workers=2 -q --console=plain` | Thành công. JUnit 32/32 gồm 23 test cũ và 9 test mới. Lint 0 lỗi, 28 cảnh báo. Hai cảnh báo phiên bản và hai cảnh báo version catalog liên quan hai khai báo Room mới. |
| `GroupRoomTestRunner` | Đạt kiểm tra tách tài khoản, cập nhật tóm tắt, rollback, xóa thành viên và cascade trên SQLite Android. |
| `verify-groups.cjs` trên hai Medium Phone API 37 chạy ở chế độ chỉ đọc | Đạt cả 9 bước. Nhóm đổi từ Nam34 thành Room34. B không có nút quản trị. B nhận 404 sau khi bị xóa. Khi server tắt và tiến trình ứng dụng khởi động lại, A còn đọc được nhóm và một thành viên, B không còn thấy nhóm. C đăng nhập trên máy A thấy danh sách trống. Sau khi phiên C hết hạn, ứng dụng yêu cầu đăng nhập lại. |
| Kiểm tra giới hạn HTTP | Debug chỉ mở HTTP cho 10.0.2.2, không gồm tên miền con. Manifest release hợp nhất không chứa cấu hình HTTP debug. Chưa chạy bản release với dịch vụ thật. |

Các lần đầu điều khiển bằng tọa độ ADB gặp hộp thoại System UI và vấn đề bàn phím. Kết quả hai thiết bị trong bảng dùng Android Instrumentation, thao tác vào View của ứng dụng. Đã sửa bước gây hết hạn trong script để nhận biết request trước khi Express xử lý rồi chạy lại đầy đủ. Mất kết nối được thử bằng cách dừng server, chưa kiểm tra chuyển mạng di động hay chế độ máy bay.

## Rà soát trước checkpoint

Repository đối chiếu Bearer của từng request với phiên trong SessionStore trước khi gửi và sau khi nhận kết quả, kể cả lỗi mạng và 404. Nếu đổi phiên, bỏ kết quả trước thao tác Room. UUID của chủ sở hữu vẫn là khóa phân vùng dữ liệu. Test bổ sung kiểm tra phản hồi muộn khi đổi tài khoản hoặc đăng nhập lại và vòng đời ViewModel khi hủy màn hình. Kết quả sau rà soát là 34/34 test JVM, backend 25/25, lint 0 lỗi và 28 cảnh báo.

## Khai báo sử dụng AI

Codex hỗ trợ Nguyễn Thành Nam rà soát Git, sửa ba lỗi lint trong nhánh tích hợp, viết mã Groups, kiểm thử, phân tích kết quả và soạn hướng dẫn. Account của Thanh Hải được tái sử dụng. Chưa có xác nhận review của nhóm.
