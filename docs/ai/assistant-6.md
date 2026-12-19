# Trợ lý học tập · Giai đoạn 6

> **Cập nhật ngày 16/12/2026.** Các mốc nhánh và ảnh bên dưới thuộc giai đoạn 6. Xem [cách chạy với mock](../groups/handover.md#demo-thủ-công-miễn-phí) và [xử lý đổi nguồn ở giai đoạn 9](../api-contract.md#xử-lý-phiên-và-nguồn-ai-ở-giai-đoạn-9). Khi máy chủ đổi hoặc tắt nguồn, nút Thử lại chỉ tải lại lịch sử. Người dùng xem nguồn mới rồi tự quyết định gửi. Ứng dụng không tự gọi OpenAI hoặc tự chuyển sang mock khi gặp lỗi.

Nguyễn Thành Nam · 13/12/2026 · nhánh cục bộ `integration/thanh-nam-account-3.3` · sau checkpoint `2afb9c8`

**Trạng thái thử nghiệm.** Đã kiểm tra bằng MockAiProvider và dữ liệu phản hồi HTTP dựng trong test. Chưa gửi yêu cầu đến OpenAI và chưa kiểm chứng chất lượng trả lời, quyền truy cập model, độ trễ hoặc chi phí thật. Ảnh bên dưới đều có nội dung mô phỏng.

> Cập nhật [giai đoạn 7](../groups/ui-review-7.md). Nút làm mới và xóa nằm cạnh tiêu đề lịch sử. Bản mới dùng màu cục bộ cho cả Groups và trợ lý. Ảnh và kết quả bên dưới ghi nhận checkpoint giai đoạn 6.

## Phạm vi và phương án

Phân công trên `origin/gia-huy` giao Groups, giao diện AI, API và kiểm thử cho Nam. Tài liệu dự kiến làm AI sau Chat. Theo quyết định mới của Nam, trợ lý hoạt động độc lập. Sau fetch, `origin/main` tại `383a419` đã nằm trong cả hai nhánh. Nhánh Hải `893dde7` giữ mã Account đã tích hợp, Contacts của Huy `aef686c` còn dùng dữ liệu mẫu. Chat của Nhân `8eb12d8` là placeholder. Chưa triển khai nhắn tin, điều hướng Chat hay WorkManager.

Trên Android, chọn **Nhóm & AI → Trợ lý học tập**. Chọn Giải thích, Tóm tắt hoặc Ôn tập rồi nhập văn bản. Nhấn Gửi mới tạo yêu cầu. Chọn Sao chép để đưa câu trả lời vào clipboard hệ thống. Bấm Làm mới để về đầu lịch sử, Câu hỏi cũ hơn để xem tiếp. Xóa lịch sử cần xác nhận và áp dụng cho tất cả các trang của chính tài khoản.

## Cách chạy mô phỏng miễn phí

Mở thư mục `android` bằng Android Studio. Nếu chưa có dependencies, chạy `npm.cmd ci` ở backend. Dùng database thử mới để tách biệt với tài khoản cá nhân.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
$env:HOST = '127.0.0.1'
$env:PORT = '8080'
$env:DATABASE_PATH = Join-Path $env:TEMP ("studytalk-ai-" + [guid]::NewGuid() + ".sqlite")
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(32).toString('hex'))"
$env:NODE_ENV = 'test'
$env:AI_PROVIDER = 'mock'
npm.cmd start
```

Chạy bản debug trên emulator, đăng ký và đăng nhập ở thẻ Tài khoản. Android dùng `account_url` của Hải, bản debug trỏ tới `http://10.0.2.2:8080/`. Nhãn Mô phỏng và tiền tố [MOCK] giúp phân biệt dữ liệu ví dụ kể cả khi xem lại. Để thử khởi động lại, giữ nguyên cửa sổ PowerShell và chỉ chạy lại `npm.cmd start` sau Ctrl+C. Đừng tạo lại đường dẫn SQLite hoặc JWT_SECRET khi cần giữ phiên.

## Bật OpenAI sau khi được phép sử dụng dịch vụ tính phí

1. Dùng API key của dự án được chủ tài khoản phê duyệt. Tham khảo [hướng dẫn chính thức](https://developers.openai.com/api/docs/quickstart). Chọn một model hỗ trợ Responses API mà dự án có quyền dùng. Xem [hợp đồng tạo response](https://developers.openai.com/api/reference/resources/responses/methods/create). Không lấy thông tin đăng nhập Codex hay ChatGPT.
2. Dừng server thử. Dùng cùng thư mục backend. Giữ các biến HOST, PORT, DATABASE_PATH và JWT_SECRET của phiên thử nếu muốn dùng lại dữ liệu thử. Nhập tên model và khóa bên dưới trên máy chạy backend. Không nhập API key trong Android hay vào lịch sử lệnh.
3. Chạy lệnh sau **chỉ khi chấp nhận chi phí**. Lệnh xóa biến khóa khỏi PowerShell khi server kết thúc. Trong bản triển khai dùng kho bí mật của môi trường và HTTPS/WSS. Không gửi khóa, file môi trường, database hoặc bản sao qua Git.

```powershell
$env:NODE_ENV = 'development'
$env:AI_PROVIDER = 'openai'
$env:OPENAI_MODEL = Read-Host 'Model ID'
$secret = Read-Host 'OpenAI API key' -AsSecureString
try {
    $env:OPENAI_API_KEY = [System.Net.NetworkCredential]::new('', $secret).Password
    npm.cmd start
} finally {
    Remove-Item Env:OPENAI_API_KEY -ErrorAction SilentlyContinue
    $secret.Dispose()
    $env:AI_PROVIDER = 'disabled'
}
```

Nếu thiếu model, thiếu khóa hoặc chưa chọn nguồn, POST trả 503. Mock chỉ bật với NODE_ENV=test và AI_PROVIDER=mock. Không có chuyển đổi tự động từ lỗi OpenAI sang mock. Giá trị OPENAI_MODEL chỉ đến từ cấu hình. Không dùng model mặc định ẩn.

## Mã nguồn cần giải thích khi bảo vệ

- [Android Fragment](../../android/app/src/main/java/vn/edu/course/studytalk/ui/assistant/AssistantFragment.java) dùng View Binding và FragmentManager con của Groups. Hộp thoại xóa có nút hủy. Theme sáng dùng Auralis, bảng màu tối riêng chỉ áp dụng trong trợ lý. Thanh tiêu đề và điều hướng dưới của nhóm giữ giao diện sáng chung.
- [ViewModel](../../android/app/src/main/java/vn/edu/course/studytalk/ui/assistant/AssistantViewModel.java) giữ bản nháp, chế độ, trang hiện tại và trạng thái qua xoay màn hình. Mỗi tác vụ có số thứ tự. Khi kết thúc phiên, tăng số, hủy tác vụ và bỏ nội dung. Kết quả đến muộn không được cập nhật LiveData của phiên mới.
- [Repository](../../android/app/src/main/java/vn/edu/course/studytalk/data/assistant/RestAssistantRepository.java) đọc SessionStore trên Executor và kiểm tra lại token sau HTTP. Retrofit, OkHttp và Gson dùng lại URL của Account. Không tự gửi lại POST. Bấm Thử lại dùng cùng requestId khi nội dung không đổi. Từ 8.4, server bắt buộc xác nhận nguồn OpenAI cho cả lần gửi đầu và lần thử lại. Xem [hợp đồng X-AI-Source và lỗi 409](../api-contract.md).
- [Express](../../backend/routes/assistant.js) dùng requireUser và account.authenticate. Server gắn dữ liệu vào req.auth.userId, kiểm tra lại JWT và phiên sau khi nhà cung cấp trả lời, trước lệnh INSERT. Không giữ transaction hoặc chặn WebSocket trong lúc chờ. Khóa duy nhất (user_id, request_id) phân tách người dùng và ngăn ghi trùng khi bản ghi còn tồn tại.
- [AiProvider](../../backend/services/ai-provider.js) có giao diện chung source và answer nhận mode, question, signal. OpenAiProvider dùng fetch phía server, chỉ gửi nội dung của câu hỏi hiện tại cùng hướng dẫn cố định theo chế độ, model, giới hạn 1.500 token đầu ra và store=false. Đọc các phần output_text trong message của assistant. Không chuyển JWT, UUID tài khoản, danh bạ, chat hoặc lịch sử. Tắt lưu response trong yêu cầu không đồng nghĩa với cam kết không lưu dữ liệu từ nhà cung cấp.
- [SQLite](../../backend/database/assistant.sql) lưu một cặp hoàn chỉnh trong một hàng, khóa ngoại đến account_users.id. Nâng cấp file 4.2 tạo bản sao trước DDL. Truy vấn dùng prepared statements và lọc theo tài khoản. Không nhân đôi lịch sử vào Room. Có thể đọc trang đã tải khi bị lỗi trong cùng màn hình, cần mạng khi mở lại. Xóa lịch sử chỉ tác động SQLite của ứng dụng. Không xóa bản sao lưu, clipboard hoặc dữ liệu đã gửi ra ngoài.
- [Hợp đồng API](../api-contract.md) nêu giới hạn, mã lỗi, ví dụ và phân trang. Hạn mức và trạng thái đang chờ nằm trong bộ nhớ một tiến trình, mất khi khởi động lại. Cần hạn mức dùng chung và dự toán chi phí trước khi triển khai nhiều tiến trình. Kết quả AI có thể sai, người học cần kiểm chứng.

## Kiểm thử lại

Dừng server thủ công trước khi chạy script. Dùng hai máy ảo thử riêng đã khởi động, không dùng thiết bị chứa dữ liệu cá nhân. Kịch bản Groups thay đổi kết nối tạm thời trên máy thứ hai. Thay mã máy theo adb devices. Đăng xuất tài khoản thử cũ nếu đang dùng lại máy ảo.

```powershell
Set-Location (Join-Path (git rev-parse --show-toplevel) 'backend')
npm.cmd test
Set-Location ..\android
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb devices
foreach ($s in 'emulator-5580','emulator-5582') {
    & $adb -s $s install -r -t app\build\outputs\apk\debug\app-debug.apk
    & $adb -s $s install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
}
node .\tools\verify-assistant.cjs emulator-5580 --evidence
node .\tools\verify-groups.cjs emulator-5580 emulator-5582
```

[Script AI](../../android/tools/verify-assistant.cjs) khởi động chính server StudyTalk ở localhost với SQLite tạm, JWT ngẫu nhiên và MockAiProvider. Nó ngắt socket HTTP của câu hỏi đầu tiên để kiểm tra mất kết nối mà không cần tắt mạng toàn thiết bị. Tác vụ chậm cuối cùng cho phép đổi tài khoản ngay khi đang chờ. Khi dùng --evidence từ giai đoạn 7, bật bàn phím ảo trên máy thử. Script kiểm tra database có hai người dùng và không còn cặp hỏi đáp sau xóa và hủy. Ảnh được xuất vào android/build/assistant-evidence với --evidence. Chỉ chọn các ảnh đã kiểm tra để đưa vào Git.

Giai đoạn 9 bổ sung tình huống nguồn không khớp. Ở lần đầu tóm tắt, máy chủ thử thay giá trị tiêu đề `X-AI-Source` trên yêu cầu để router trả 409. Script kiểm tra yêu cầu AI kế tiếp là GET lịch sử, bản nháp còn nguyên và người dùng phải bấm Gửi lần nữa. Chạy với APK androidTest cùng phiên bản script. Toàn bộ bài thử chỉ dùng mock.

## Kết quả thực tế ngày 13/12/2026

| Kiểm tra | Kết quả |
| --- | --- |
| `npm.cmd test` | 43/43 đạt, gồm 33 test cũ và 10 test bổ sung. Kiểm tra JWT, ba chế độ, giới hạn, lỗi, timeout, migration từ schema 4.2, thu hồi phiên và xóa trong lúc sinh câu trả lời. Hai test quan sát WebSocket nhận group.created khi provider đang chờ. |
| Adapter OpenAI | Chỉ dùng hàm HTTP thay thế trong test để kiểm tra URL, headers, JSON gửi đi, giải mã output_text và trường hợp incomplete. Không gọi API trả phí. |
| Android | `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug processReleaseMainManifest --offline --rerun-tasks --continue --max-workers=3` đạt. 51/51 test JVM, lint 0 lỗi và 22 cảnh báo. Không đổi Gradle, AGP, SDK hoặc thêm dependencies. |
| Instrumentation trợ lý | Hai lần chạy trên Medium Phone API 37 chỉ đọc với tiếng Việt sáng và tiếng Anh tối. Đạt giữ bản nháp khi xoay, thử lại sau ngắt HTTP, ba chế độ, sao chép nội dung, tải lại, hủy và xác nhận xóa, chuyển tài khoản khi đang chờ. Cùng runner cũng kiểm tra DAO Room của Groups. |

Kịch bản `verify-groups.cjs` trên hai máy ảo API 37 ban đầu hết thời gian khi đăng ký tài khoản trên emulator-5582. Sau khi cả hai máy nhận HTTP 200 từ `/api/health`, tôi chạy lại toàn bộ kịch bản trên cùng bản build và tất cả các bước đều đạt. Hai máy đồng bộ thêm thành viên và đổi tên, máy thứ hai mất mạng rồi nhận cập nhật khi kết nối lại. Sau khi bị xóa khỏi nhóm, máy thứ hai không còn thấy nhóm cả khi offline. Các bước đọc cache của ADMIN, đổi tài khoản và thu hồi phiên đều đạt.

### Ảnh minh chứng

| Nhập | Lỗi và thử lại | Kết quả mô phỏng |
| --- | --- | --- |
| ![Bản nháp](screenshots/01-draft.png) | ![Thử lại](screenshots/02-retry.png) | ![Giải thích mô phỏng](screenshots/03-answer.png) |

| Lịch sử ba chế độ | Xác nhận xóa | Tiếng Anh, nội dung nền tối |
| --- | --- | --- |
| ![Lịch sử](screenshots/04-history.png) | ![Xác nhận](screenshots/05-confirm.png) | ![English](screenshots/en-dark.png) |

[Xem ảnh khi xoay ngang](screenshots/06-landscape.png). Đây là màn hình cuộn. Bài kiểm thử kiểm tra lại nội dung ô nhập sau cả hai lần xoay.

## Khai báo sử dụng AI

Nguyễn Thành Nam dùng OpenAI Codex hỗ trợ kiểm tra Git, đọc tài liệu chính thức, thiết kế và viết chức năng trợ lý, soạn test, chạy Android Emulator và viết báo cáo. Tái sử dụng Account của Thanh Hải và kiến trúc chung. Các câu trả lời trong ảnh là dữ liệu cố định của MockAiProvider. Chưa có kết quả review của nhóm hoặc đánh giá mô hình thật.
