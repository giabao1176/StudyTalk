# Groups 4.1 · Tìm và thêm thành viên thật

Ngày 13/12/2026 · Nguyễn Thành Nam · `integration/thanh-nam-account-3.3`

Bản tích hợp cục bộ dùng [backend chung](../../backend/README.md), [hợp đồng Groups 3.3](api-3.3.md) và [Android 3.4](android-3.4.md). API tra cứu dưới đây là **đề xuất chờ nhóm review**.

## Đối chiếu sau fetch

| Nhánh | Kết quả |
| --- | --- |
| `origin/main` · `383a419` | PR #1 đã nhận thiết kế Auralis. Cả `thanh-nam` và nhánh tích hợp đã chứa commit này. |
| `origin/thanh-hai` · `893dde7` | Merge main vào nhánh Hải. So với commit Account `3e87bde` đã có trong worktree, chỉ thay theme, tài nguyên thiết kế và quy ước UI. Account chưa vào main, không có route tra cứu người khác theo số. |
| `origin/gia-huy` · `aef686c` | ContactRepository có findByPhone nhưng nguồn là SampleContactRepository với ID mẫu. Hộp thoại Conversation chỉ minh họa hội thoại cá nhân. |
| `origin/hieu-nhan` · `8eb12d8` | ChatFragment vẫn kế thừa PlaceholderFragment như trên main. Chưa có nơi nhận conversationId. |

## API bổ sung

`POST /api/conversations/{id}/member-lookup` nhận JSON chỉ gồm trường `phone`. Dùng Authorization Bearer của Account. Không truyền số trên URL hoặc đưa vào log. Đề xuất hiện dùng định dạng của Hải gồm 10 chữ số ASCII, bắt đầu bằng 0. Không tìm gần đúng, không truy vấn hàng loạt.

```json
{"phone":"0000000002"}
```

Ví dụ phản hồi khi có đúng một người có thể thêm

```json
{"candidate":{"userId":"9524bf10-3bea-4d75-b9a3-4459b935b796","displayName":"Bình"}}
```

- Nếu không tìm thấy, tìm chính mình hoặc người đã ở trong nhóm, trả 200 với `{"candidate":null}`. Không trả số, vai trò, mật khẩu, hồ sơ đầy đủ hoặc JWT.
- Server xác thực qua Account rồi kiểm tra ADMIN của đúng nhóm, sử dụng prepared statement đối chiếu `account_users.phone` và loại trừ Membership trong transaction đọc. Tra cứu không tạo quan hệ danh bạ, không ghi thành viên.
- Giới hạn đề xuất là 10 lượt tra cứu hợp lệ trong cửa sổ trượt 60 giây cho mỗi UUID quản trị viên, tính cả kết quả trống và dùng chung giữa các phiên, các nhóm. Vượt hạn mức trả 429 với Retry-After tính bằng giây. Bộ đếm chỉ lưu UUID và mốc thời gian trong một tiến trình, mất khi khởi động lại. Cần nhóm đánh giá chính sách chống dò số và quyền riêng tư trước khi triển khai rộng.
- Đầu vào sai trả 400, phiên không hợp lệ trả 401, MEMBER trả 403, người ngoài nhóm hoặc nhóm không tồn tại trả 404. Lỗi server không xóa cache hợp lệ. Phản hồi được đặt Cache-Control no-store.

## Luồng ứng dụng và cách giải thích

1. Đăng nhập thật bằng Account. ADMIN chọn **Thêm thành viên** trong chi tiết. Chỉ bấm tìm mới gửi yêu cầu. Thay đổi số sẽ hủy lựa chọn trước. Số và ứng viên chỉ giữ tạm trong ViewModel để xoay màn hình, không lưu vào Room. Tên kết quả hiển thị khi trường số đã ẩn.
2. Bấm **Thêm** để gọi `PUT /api/conversations/{id}/members/{userId}` với body rỗng. Server kiểm tra lại quyền tại thời điểm ghi và ngăn trùng bằng transaction cùng khóa ghép. Đây là thao tác thêm trực tiếp, chưa có cơ chế chờ người nhận đồng ý.
3. Sau 204, Repository đọc lại chi tiết và danh sách thành viên thật. GroupDao thay dữ liệu trong transaction đúng accountId và conversationId. LiveData thông báo Fragment cập nhật số lượng và vai trò. Không tự suy ra thông tin người dùng từ số nhập. Nếu PUT đã thành công nhưng đồng bộ bị gián đoạn, làm mới để lấy trạng thái chuẩn. Gửi lại PUT không tạo dòng trùng.
4. Khi nhận 401, ViewModel ẩn cache và yêu cầu Account kiểm tra lại phiên. 403 ngăn thao tác quản trị cho tới khi làm mới quyền. 404 xóa cache của đúng tài khoản và nhóm. Mất kết nối cho phép đọc dữ liệu đã lưu. Việc thu hồi khi thiết bị đang ngoại tuyến chỉ được phát hiện khi máy liên lạc lại với server.

## Hợp đồng mở Chat đang chờ Hiếu Nhân

[GroupChatContract](../../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) tạo Bundle chỉ có `conversationId` là UUID String chữ thường, dùng ngay cho điều hướng danh sách tới chi tiết. Không truyền token, quyền, tên hoặc số điện thoại. Test kiểm tra từ chối ID mẫu và UUID sai định dạng.

Đề xuất sau khi Chat được duyệt là xác nhận tư cách thành viên bằng GET chi tiết trước khi điều hướng, chuyển cùng Bundle tới đích Chat chung và lưu màn hình chi tiết vào back stack. Chat phải tự kiểm tra quyền ở server khi đọc hoặc gửi, kể cả sau khi tạo lại Activity. Không dùng Bundle làm bằng chứng quyền truy cập. Chưa có nút mở Chat hoặc kiểm thử gửi tin, quay lại từ Chat và xoay trong Chat.

## Cách chạy

Các bước bên dưới mô tả checkpoint 4.1 tại `f1800ae`. Script trong bản hiện tại đã chuyển sang [kiểm tra realtime 4.2](realtime-4.2.md) với hai máy ảo thử và có thay đổi kết nối mạng của máy B.

Theo [hướng dẫn Android 3.4](android-3.4.md) để mở đúng worktree và khởi động server với SQLite thử riêng. Đăng ký hai tài khoản bằng hai số thử khác nhau. A tạo nhóm, mở thông tin, nhập đúng số B và kiểm tra tên trước khi thêm. B bấm làm mới trong Groups. A có thể đổi tên và xóa B, sau đó B làm mới để kiểm tra mất quyền. Không cần gọi PUT thủ công.

Để kiểm thử tự động, dùng hai máy ảo thử riêng đã khởi động, ở trạng thái chưa đăng nhập. Nếu chạy lại với database mới, đăng xuất phiên thử cũ trên từng máy trước khi chạy, kể cả khi Account đang hiện nút Thử lại. Script tự mở server cổng 8080, cần dừng server thủ công trước khi chạy. Thay mã thiết bị theo `adb devices`.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
npm.cmd test
Set-Location ..\android
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
foreach ($serial in 'emulator-5580','emulator-5582') {
    & $adb -s $serial install -r -t app\build\outputs\apk\debug\app-debug.apk
    & $adb -s $serial install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
}
node .\tools\verify-groups.cjs emulator-5580 emulator-5582 --evidence
```

[verify-groups.cjs](../../android/tools/verify-groups.cjs) tạo file SQLite tạm và khóa JWT ngẫu nhiên, đăng ký và đăng nhập qua giao diện. Script đọc số thử của B để điền biểu mẫu của A, kiểm tra kết quả lưu trong SQLite và làm hết hạn đúng phiên thử của C. Tham số `--evidence` lưu ảnh trong `android/build/groups-evidence`. Không đưa thư mục build vào Git.

## Kết quả trên máy phát triển

| Phạm vi | Kết quả |
| --- | --- |
| Backend | 28/28 test gồm 3 test mới cho tra cứu, xác thực, quyền, lọc dữ liệu trả về và hạn mức. |
| Android | 39/39 test JVM. Build APK debug và APK kiểm thử thành công. Lint 0 lỗi, 25 cảnh báo. |
| Android Instrumentation | Đạt cả 9 bước trên hai Medium Phone API 37 chạy ở chế độ chỉ đọc, ngôn ngữ tiếng Việt. Mỗi lần khởi chạy runner cũng kiểm tra GroupDao trên SQLite trong RAM. |
| Thêm người thật | A và B đăng ký, đăng xuất, đăng nhập. A tạo Nhóm Java, tìm B theo số, xoay ngang và dọc giữ nguyên lựa chọn rồi thêm bằng nút Android. SQLite có đúng một MEMBER. Tra cứu lại B không cho thêm trùng. |
| Phân quyền | A đổi tên nhóm thành Ôn tập Android. B thấy tên mới và hai thành viên khi đồng bộ. B không có nút thêm, đổi tên hoặc xóa. Sau khi A xóa B, B làm mới và mất quyền. |
| Cache và phiên | Tắt server rồi khởi động lại ứng dụng. A đọc được nhóm đã lưu, B không thấy lại nhóm. Khởi động lại server cùng khóa và SQLite, đổi A sang C thấy danh sách trống. Hết hạn phiên C trong SQLite thử khiến Account yêu cầu đăng nhập. |

Các cảnh báo trước checkpoint 3.4 gồm 9 tài nguyên chung chưa dùng, 9 cảnh báo phiên bản SDK, plugin và thư viện, 7 gợi ý version catalog, 2 cảnh báo manifest về biểu tượng và sao lưu, 1 gợi ý đổi cách ghi SharedPreferences của Account. Không cập nhật thư viện hay thay đổi hành vi lưu JWT. Hộp thoại Groups dùng lại ba tài nguyên khoảng cách của theme. Đã sửa cảnh báo phát sinh khi tạo hộp thoại để dùng LayoutInflater của Fragment với theme của Material. Bản cuối còn 25 cảnh báo.

## Ảnh màn hình

Ảnh từ các lần chạy bằng tài khoản thử trên hai máy ảo API 37. Không hiển thị trường số, mật khẩu hoặc token. Lần đầu có hộp thoại Pixel Launcher che màn hình máy A. Đã chạy lại và kiểm tra ảnh trước khi đưa vào tài liệu.

| Tra cứu trước khi thêm | Danh sách của ADMIN | Danh sách của MEMBER |
| --- | --- | --- |
| ![Tên ứng viên](screenshots/4.1/01-lookup.png) | ![ADMIN có quyền sửa](screenshots/4.1/02-admin.png) | ![MEMBER thấy tên mới](screenshots/4.1/03-member.png) |

- [B mất quyền truy cập](screenshots/4.1/04-removed.png)
- [A đọc cache sau khi mở lại khi server tắt](screenshots/4.1/05-offline.png)

## Phạm vi review

- Backend thay `routes/groups.js`, `services/groups.js` và thêm `tests/group-lookup.test.js`. Không thay schema Account, Contacts hoặc Chat.
- Android thêm `GroupCandidate`, `AddGroupMemberDialogFragment`, `GroupChatContract`, `dialog_add_group_member.xml`. Mở rộng `GroupApi`, `GroupsRepository`, `RoomGroupsRepository`, `GroupsViewModel`, `GroupInfoFragment`, layout chi tiết và chuỗi tiếng Anh, tiếng Việt.
- Kiểm thử thay `LiveGroupsViewModelTest`, `GroupDeviceFlow` và `android/tools/verify-groups.cjs`. Không còn thao tác PUT trực tiếp từ mã kiểm thử để thêm B.
- Đề xuất mở PR từ nhánh sạch `feature/thanh-nam-groups-members` tạo từ main sau khi Account được review. Đối chiếu cây mã và patch nếu squash. Chuyển phần Groups của 3.3, 3.4 và 4.1 theo thứ tự phụ thuộc. Tách sửa lint và thay đổi tích hợp Account để Hải review. Không mở PR trực tiếp từ nhánh tích hợp chứa lịch sử Account chưa được duyệt.

## Khai báo sử dụng AI

Nguyễn Thành Nam sử dụng Codex để rà soát 3.4, đối chiếu nhánh của nhóm, xây dựng đề xuất API tra cứu, tích hợp và kiểm thử Android Groups, lưu minh chứng và soạn tài liệu. Mã Account của Thanh Hải được tái sử dụng. Chưa có xác nhận review của các thành viên.
