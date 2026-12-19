# Groups và trợ lý học tập · Giai đoạn 9

Nguyễn Thành Nam · 16/12/2026 · [Ôn bảo vệ](defense-guide.md) · [Chạy với dữ liệu thử](handover.md#5-hướng-dẫn-chạy-lại)

## Phạm vi có thể demo

PR #5 đã đưa Groups, đồng bộ nhóm và trợ lý vào `main` ở `64bfb7e`. Giai đoạn 9 tiếp tục trên `thanh-nam` sau commit tài liệu `0d9d0bd`. Khi demo cần dùng Android và backend từ cùng bản mã.

| Chức năng | Có thể trình bày | Giới hạn |
| --- | --- | --- |
| Quản lý nhóm | Tạo, xem, đổi tên, lọc thành viên, tra số chính xác, thêm và xóa thành viên. Quyền ADMIN được kiểm tra ở server. | Chưa chuyển quyền quản trị, chưa hỗ trợ tự rời nhóm. Tra cứu trong Groups không thay thế Contacts. |
| Dữ liệu và phiên | Room phân vùng theo tài khoản. Khi ngoại tuyến có thể đọc dữ liệu đã lưu nếu phiên cho phép. Sau 401 hoặc 4401, ứng dụng khóa dữ liệu và xác minh lại qua Account. | Khi mất mạng hoàn toàn, máy chưa thể biết một thay đổi quyền trên server cho đến khi liên lạc lại. |
| Realtime | WebSocket báo loại thay đổi và UUID. Sau mất mạng, Android dùng REST lấy lại các trang nhóm và danh sách thành viên đã lưu. | Chưa có luồng tin nhắn Chat. Việc đổi tên hồ sơ trên thiết bị khác có thể cần làm mới thủ công. |
| Trợ lý | Giải thích, tóm tắt, câu hỏi ôn tập, sao chép, phân trang, xóa lịch sử và thử lại. Demo dùng mock có nhãn. | Mặc định tắt. Chưa xác minh chất lượng, độ trễ hoặc chi phí của OpenAI thật. Hạn mức 5 lượt/phút/tài khoản áp dụng trong một tiến trình server. |

## Lỗi tái hiện và cách kiểm tra

| Tình huống trước sửa | Hành vi sau sửa | Test hồi quy |
| --- | --- | --- |
| Phiên mất hiệu lực khi Express đang nhận JSON. Server vẫn tạo nhóm hoặc bắt đầu gọi trợ lý. | Kiểm tra lại phiên sau khi đọc JSON. Trả 401 trước thao tác ghi và trước khi gọi provider. | [account-integration.test.js](../../backend/tests/account-integration.test.js) |
| Người dùng đăng xuất trong lúc AI xử lý và provider cũng báo lỗi. Server trả 502. | Ưu tiên 401 khi phiên đã bị thu hồi để ứng dụng khóa màn hình. | [assistant.test.js](../../backend/tests/assistant.test.js) |
| Trong lúc thao tác thành viên chưa kết thúc, người dùng quay lại danh sách và chọn nhóm khác. Yêu cầu đọc nhóm mới bị bỏ qua. | Chờ thao tác đang ghi kết thúc rồi đọc đúng nhóm được chọn sau cùng nếu phiên còn hợp lệ. | [LiveGroupsViewModelTest](../../android/app/src/test/java/vn/edu/course/studytalk/ui/groups/LiveGroupsViewModelTest.java) |
| Máy A mất phản hồi, tải lại lịch sử rồi gửi lại cùng requestId. Đáp án cũ làm ẩn đáp án mới hơn từ máy B. | Giữ trang đã tải khi server trả lại bản ghi cũ. Dữ liệu trước đó vẫn còn trên server. | [AssistantViewModelTest](../../android/app/src/test/java/vn/edu/course/studytalk/ui/assistant/AssistantViewModelTest.java) |
| Server đổi hoặc tắt nguồn AI. Android cho thử lại POST với nguồn cũ. | Bỏ nguồn cũ và giữ bản nháp. Thử lại chỉ tải lịch sử. Chỉ gửi tiếp khi người dùng đã thấy nguồn đang bật và nhấn Gửi. | [RestAssistantRepositoryTest](../../android/app/src/test/java/vn/edu/course/studytalk/data/assistant/RestAssistantRepositoryTest.java) và [AssistantViewModelTest](../../android/app/src/test/java/vn/edu/course/studytalk/ui/assistant/AssistantViewModelTest.java) |

### Kết quả rà soát trước bàn giao

| Mức | Phát hiện và cách xử lý |
| --- | --- |
| P0 | Không phát hiện lỗi chặn bàn giao ở mức này. |
| P1 | Chặn ghi hoặc gọi AI khi phiên bị thu hồi trong lúc nhận JSON. Ưu tiên 401 sau khi chờ AI. Khi rà soát phát hiện thêm trường hợp chuyển màn hình làm mất 401 của cùng phiên, đã sửa và thêm hai test. |
| P2 | Đã xử lý tải đúng nhóm sau thao tác ghi, giữ đáp án mới khi thử lại và yêu cầu xác nhận nguồn AI. |
| P3 | Đã tách đề xuất Chat khỏi API hiện có và sửa mốc tài liệu. Còn độ tương phản biểu tượng hệ thống trên nền sáng khi bật chế độ tối, cần phối hợp với Huy. |

Để tái hiện lỗi 401, [test ViewModel](../../android/app/src/test/java/vn/edu/course/studytalk/ui/groups/LiveGroupsViewModelTest.java) trì hoãn callback của lần đọc chi tiết, chuyển sang danh sách rồi mô phỏng mất mạng. Trước khi sửa, trạng thái chuyển sang ngoại tuyến và dữ liệu của phiên bị từ chối vẫn hiển thị. Sau khi sửa, 401 khóa dữ liệu của cùng phiên dù màn hình đã đổi. Test thứ hai xác minh 401 đến muộn không khóa lần đăng nhập mới của cùng tài khoản.

## Kiểm chứng

Chạy trong `backend/` với Node.js 26.15.0 và npm 11.21.3. Dùng database thử, không dùng khóa dịch vụ thật.

```powershell
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
npm.cmd test
```

Backend đạt 49/49, không bỏ qua. Test adapter OpenAI thay hàm gửi HTTP bằng phản hồi dựng sẵn, gồm phản hồi chưa hoàn tất, từ chối trả lời và lỗi 429. Không phát sinh yêu cầu OpenAI. [Test hai nhóm cùng tên](../../backend/tests/groups.test.js) xác minh quyền, đổi tên và xóa thành viên chỉ tác động đến UUID được chọn.

Chạy trong `android/` với JDK của Android Studio và bộ công cụ sẵn có.

```powershell
.\gradlew.bat --offline --console=plain --max-workers=2 assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest --rerun-tasks --continue
```

Cả hai APK debug được tạo thành công. JVM đạt 75/75, gồm 51 test Groups và trợ lý hiện hành, 18 test Groups mẫu và 6 test danh bạ, hội thoại mẫu. Lint ghi nhận 0 lỗi, 15 cảnh báo. Các cảnh báo thuộc cấu hình build, manifest, SharedPreferences của Account và tài nguyên dùng chung hoặc Contacts. Không thay AGP, Gradle hay SDK.

**Đối chiếu PR #6 riêng.** Dùng bản sao Android từ `origin/gia-huy` tại `2fbe96c` ngoài repository, chép 12 tệp Android của giai đoạn 9 vào bản sao rồi chạy `assembleDebug testDebugUnitTest`. Build thành công, 77/77 test đạt, gồm hai test của `ContactsSessionTest`. Không cộng số này vào kết quả của Nam. Chưa kiểm thử giao diện trên bản kết hợp. Khi ghép cần kiểm tra việc xóa dữ liệu mẫu của Contacts và việc dừng, mở lại socket khi `MainActivity` nhận thay đổi phiên.

### Hai máy ảo Android

Hai phiên Medium Phone API 37, chế độ chỉ đọc, không dùng snapshot. Cài cả APK debug và APK androidTest. [Mục Instrumentation](handover.md#instrumentation) có lệnh cài và chạy. Các script dùng chung cổng 8080 nên chạy lần lượt, dừng server demo thủ công trước.

| Bài kiểm tra | Kết quả và phạm vi |
| --- | --- |
| `GroupRoomTestRunner` | Đạt trên cả 5580 và 5582 với Room trong bộ nhớ. Kiểm tra cách ly, upsert, rollback, xóa dây chuyền và đọc lại nhiều trang sau gián đoạn. |
| `node tools/verify-groups.cjs emulator-5580 --revocation` | Đạt sau khi sửa cách khởi tạo router trong máy chủ thử. Lần đầu hết thời gian chờ danh sách rỗng. Lần chạy lại kiểm tra kết nối lại sau xác minh, 4401 trong Groups và AI, 401 của AI, khởi động lại khi chưa kết nối được và yêu cầu đăng nhập lại. |
| `node tools/verify-groups.cjs emulator-5582 --preview --evidence` | Đạt với tiếng Anh, nền tối và chữ 150%. Kiểm tra tên dài, lỗi nhập liệu, lọc thành viên và xoay ngang. |
| `node tools/verify-groups.cjs emulator-5580 emulator-5582 --evidence` | Đạt với hai tài khoản trên hai máy ảo. A tạo nhóm, mời B, đổi tên và thêm người thứ ba. B nhận cập nhật, mất mạng riêng, kết nối lại và đọc được tên mới. Sau khi A xóa B, B không còn thấy nhóm cả lúc server tắt. Đổi sang tài khoản C trên máy A không làm lộ cache của A. Phiên hết hạn yêu cầu đăng nhập lại. |
| `node tools/verify-assistant.cjs <emulator> --evidence` | Đạt trên 5580 tiếng Việt nền sáng và 5582 tiếng Anh nền tối, cùng cỡ chữ 100%. Kiểm tra bàn phím, xoay giữ bản nháp, ngắt HTTP, thử lại, ba chế độ mock, sao chép, tải và xóa lịch sử, đổi tài khoản khi đang chờ. |

**Lượt hồi quy sau khi sửa 401 khi chuyển màn hình.** Đã cài lại hai APK trên hai phiên máy ảo chỉ đọc. Room đạt trên cả hai máy. Các lệnh sau đều đạt, không dùng `--evidence` để giữ riêng bộ ảnh của lượt kiểm tra giao diện ở trên.

```powershell
node tools/verify-groups.cjs emulator-5580 --revocation
node tools/verify-assistant.cjs emulator-5580
node tools/verify-groups.cjs emulator-5580 emulator-5582
```

Hai test JVM kiểm soát thứ tự callback để tái hiện chính xác lỗi chuyển màn hình. Hai máy ảo kiểm tra luồng phiên và đồng bộ thông thường, không ép thời điểm nhận 401 trùng với lúc chuyển màn hình.

### Ảnh phục vụ demo

Trên máy B, đối chiếu [cảnh báo mất kết nối](screenshots/9/groups-offline-vi.png) và [sau khi nối lại](screenshots/9/groups-reconnected-vi.png). Tên đổi từ “Ôn tập Android” sang “Ôn thi Java” dù số thành viên vẫn là ba. Trên máy A, [câu trả lời mô phỏng](screenshots/9/assistant-mock-vi.png) có nhãn ở đầu màn hình và trên từng đáp án.

Sau khi bổ sung tình huống [nguồn AI không khớp](screenshots/9/assistant-source-vi.png), đã tạo và cài lại APK androidTest rồi chạy lại bài trợ lý trên cả hai máy. Cả hai đều đạt. Máy chủ thử mô phỏng tiêu đề cũ để kích hoạt 409 thật. Android giữ bản nháp, khóa gửi và chỉ gọi GET lịch sử khi bấm Thử lại. Đáp án tiếp theo chỉ xuất hiện sau thao tác Gửi mới. Xem [kịch bản Android](../../android/app/src/androidTest/java/vn/edu/course/studytalk/data/groups/GroupDeviceFlow.java) và [máy chủ thử](../../android/tools/verify-assistant.cjs).

[Danh sách nhóm chữ lớn](screenshots/9/groups-large-en.png) và [trợ lý khi xoay ngang](screenshots/9/assistant-landscape-en.png) dùng màu tối trong vùng nội dung. Thanh tiêu đề và điều hướng chung vẫn sáng. Các biểu tượng Android màu trắng trên thanh trạng thái khó đọc. Cần phối hợp với Huy về giao diện chung. Các ảnh chụp từ máy ảo với dữ liệu thử, chưa kiểm tra thiết bị vật lý.

## Phần chờ tích hợp

- **Hải** cùng Nam kiểm tra lại các điểm nối phiên khi Account thay đổi. Bản thử dùng bộ xác thực của Account đã vào `main`. Không đổi định dạng JWT hay cơ sở dữ liệu.
- **Nhân** xác nhận đích Chat, quyền thành viên và hợp đồng gửi, đọc, đồng bộ tin. `ChatFragment` ở `8eb12d8` vẫn dùng `PlaceholderFragment`. Thử nghiệm UUID trong Groups chưa kiểm tra mở Chat thật.
- **Huy** thống nhất điểm mở hội thoại riêng và cách thay ID mẫu. PR #6 tại `2fbe96c` xử lý reset dữ liệu mẫu khi phiên thay đổi, đang mở ở thời điểm kiểm tra. Bản thử của Nam chưa bao gồm PR này.
- **Nam và Nhân** thống nhất quy tắc thử lại sau khi server đã lưu tin nhưng client chưa nhận phản hồi, quyền sau đăng xuất và migration Room. [Đề xuất phối hợp](../api-contract.md#điểm-nối-groups-với-chat-và-outbox) chưa tạo thêm API, bảng, WorkManager hay Outbox.

**Khai báo AI.** Nguyễn Thành Nam sử dụng Codex để đối chiếu các nhánh, đọc mã, tạo test tái hiện, sửa lỗi, chạy kiểm tra cục bộ và soạn tài liệu. Nam cần tự xem lại thay đổi và thực hành kịch bản demo trước khi bảo vệ.
