# Kiểm thử tệp chat ngày 22/12/2026

## Thử lại với máy ảo riêng

Trong một lần thử có can thiệp bằng thao tác trên máy ảo, đã chọn TXT ở Downloads; kịch bản sau đó xác nhận tin tệp đã gửi và tài khoản Bob nhận được khi đăng nhập lần lượt trên cùng máy `emulator-5562`. Khi mở tệp, Android đã mở HTML Viewer nhưng màn hình vẫn đang tải đến khi kịch bản hết thời gian chờ; chưa xác nhận đọc được nội dung. Quan sát thêm cho thấy kịch bản tự động đôi lúc nhấn nhầm mục Downloads trong nền khi ngăn thư mục còn đang chuyển động. Đã điều chỉnh thử kịch bản local để chờ ngăn và chọn thẻ, nhưng các lần chạy tự động sau đó vẫn hết thời gian chờ ở bước gửi. Chưa xác nhận luồng tệp trên hai máy.

Đã sửa tệp tải về được lưu với phần mở rộng phù hợp loại nội dung thay vì đuôi `.file`; điều này cho phép FileProvider xác định loại tệp phù hợp khi ứng dụng khác truy vấn. Unit test kiểm tra năm loại hỗ trợ và từ chối loại không hỗ trợ. `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` thành công sau sửa. Chưa có kết quả mở tệp thực tế sau sửa, nên chưa khẳng định thay đổi này giải quyết việc HTML Viewer tải lâu.

Lần thử tiếp theo đã sửa trường hợp kết quả chọn tệp đến lúc hội thoại đang tải: ứng dụng giữ URI chờ lần tải kết thúc thay vì bỏ qua. URI chờ bị xóa khi rời hội thoại hoặc phiên bị chặn. `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` chạy thành công. Tuy nhiên, kịch bản chọn TXT trên `emulator-5562` vẫn dừng tại `Timed out at sent attachment`; thay đổi này chưa chứng minh nguyên nhân của lần thử hoặc hoàn thành kiểm thử tệp hai thiết bị.

Hai máy ảo API 30 mới `StudyTalk_Disposable_1` và `StudyTalk_Disposable_2` được tạo riêng để thử. Lệnh `node tools/verify-contacts.cjs emulator-5562 --disposable --two-devices emulator-5564` đã chạy thành công: hai tài khoản trên hai Android mở cùng hội thoại trực tiếp và trao đổi tin chữ. Backend và cơ sở dữ liệu dùng cho kịch bản là dữ liệu thử tạm thời.

Lệnh `node tools/verify-contacts.cjs emulator-5562 --disposable --chat-file` sử dụng phiên bản kịch bản thử đang có ở máy, với hai tài khoản lần lượt trên một Android. Kịch bản dừng tại `Timed out at sent attachment`. Sau khi dừng, trình chọn hệ thống vẫn ở Downloads và hiển thị `studytalk-check.txt`; chưa xác nhận tệp đã được chọn, gửi, nhận hoặc mở. Chưa đủ căn cứ kết luận lỗi thuộc ứng dụng hay thao tác tự động. Chưa kiểm thử tệp giữa hai Android. Bản ứng dụng và APK kiểm thử đã được build thành công bằng `:app:assembleDebug :app:assembleDebugAndroidTest`.

## Thử chọn tệp thật trên một Android

Một kịch bản đang phát triển dùng emulator API 30 `-read-only`, tài khoản thử và backend SQLite riêng, đưa tệp TXT thử vào Downloads rồi mở trình chọn từ nút đính kèm trong chat. Trình chọn đã mở và hiển thị tệp; MediaStore nhận tên và loại `text/plain`. Lần thử tự động đầu chọn nhầm nút xem trước; các lần sau đã điều hướng tới Downloads nhưng chưa đưa được lựa chọn về màn hình chat trước thời gian chờ. Do đó chưa thể kết luận việc gửi, nhận hoặc mở tệp chat thành công, cũng chưa đủ chứng cứ xác định lỗi ở ứng dụng hay trong tự động hóa trình chọn. Kịch bản thử chưa hoàn tất; không sử dụng ảnh trình chọn để khẳng định tệp đã được gửi. Hai Android đồng thời chưa được thử ở lần này.

## Gửi lại tệp trong bộ nhớ

Android bổ sung nút gửi lại cùng mã yêu cầu sau lỗi tạm thời, hoặc bỏ tệp đang chờ. Unit test kiểm tra phân loại lỗi có thể thử lại và việc chỉ tin của đúng tài khoản, đúng mã mới xác nhận tệp chờ. `gradlew.bat testDebugUnitTest lintDebug assembleDebug --offline --max-workers=1` thành công sau thay đổi. Chưa kiểm thử nút này bằng thao tác chọn tệp, ngắt mạng và gửi lại thực tế trên Android; bản chờ không bền vững khi rời phòng hoặc đóng ứng dụng.

## Thử lại kết nối trên một Android

Ngày 22/12/2026 lúc khoảng 12:22, chạy lại `node tools/verify-contacts.cjs emulator-5554 --disposable --chat` từ thư mục `android`, dùng một emulator API 30 ở chế độ `-read-only` và backend/SQLite thử riêng tại cổng 8080. Kịch bản kết thúc với `PASS contacts, direct navigation, back, and account isolation, and two-way text messages`: trên cùng một Android, hai tài khoản thử lần lượt đăng nhập và gửi/nhận tin văn bản trong cùng DIRECT. APK debug sử dụng có SHA-256 `ac9fb07dde737f509299e30444bd1905f12a907aacb87f02c924477d68a11ed1`. Kết quả này cho thấy ứng dụng kết nối được ở môi trường thử lần này, nhưng không xác định nguyên nhân timeout cũ, không phải hai Android đồng thời và không xác nhận chọn, gửi hoặc mở tệp trong chat.

Đã khởi động đồng thời hai emulator `-read-only`, nhưng bộ nhớ vật lý trống giảm còn khoảng 340 MB; emulator thứ hai được dừng trước khi thực hiện kịch bản để giảm tải máy. Chưa có kết quả hai Android trong lần thử này.

Đã thử chuẩn bị hai máy ảo Android API 30, hai tài khoản thử và một backend/SQLite riêng. Cả hai máy đã được ADB nhận và APK debug được cài cập nhật. Để giữ dữ liệu của người dùng, thao tác thử được thực hiện trong người dùng Android phụ và không xóa dữ liệu ứng dụng của người dùng chính.

Đăng nhập từ ứng dụng trong người dùng Android phụ không hoàn tất: kết nối tới backend thử bị hết thời gian chờ. Máy chủ thử phản hồi khi kiểm tra từ máy tính và từ tiến trình shell có quyền root của máy ảo, nhưng kết nối từ UID ứng dụng thử bị timeout. Điều này chưa đủ để kết luận nguyên nhân cụ thể hoặc khẳng định lỗi trong mã chat. Do đó chưa thể chọn, gửi, nhận hay mở tệp thực tế trên hai thiết bị và không có ảnh minh chứng thành công cho những bước này. Bộ test API đã kiểm tra các trường hợp tệp; kết quả đó không thay thế kiểm thử giao diện.

Sau khi bổ sung xem trước tệp trong danh sách hội thoại và kiểm thử sự kiện WebSocket khi gửi lại, `npm.cmd test` đạt 81/81. Ca sự kiện xác nhận thành viên nhận một sự kiện không chứa nội dung, gửi lại cùng mã không phát thêm và người ngoài không nhận sự kiện.

Người dùng Android thử và các thiết lập chuyển hướng mạng tạm đã được gỡ; máy ảo thứ hai và backend thử đã được dừng. Các tính năng cần tiếp tục: kiểm thử hai thiết bị và tệp thật, outbox bền vững, mốc đọc/số chưa đọc, đổi mật khẩu và âm thanh. Không đưa token, mật khẩu, cơ sở dữ liệu hoặc nội dung riêng tư vào Git.
