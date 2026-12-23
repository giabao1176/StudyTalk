# Hạn chế và việc cần làm của StudyTalk

## Loop 4.0 sau PR #17 · 23/12/2026

Trên `thanh-nam`, ghép `origin/main` (`daa3774`) vào `7e62ae8`. PR #17 đã chứa Loop đến `6fc2f92`, gồm hồ sơ, dock và nền WebRTC. Xung đột Git chỉ ở AGENTS.md và quy ước giao diện. Đã rà lại 27 đường dẫn từ lần thử trước. Giữ backend của main, không thay schema hay phiên bản Room. Codex hỗ trợ tích hợp, thử nghiệm và ghi kết quả.

| Phạm vi | Kết quả quan sát |
|---|---|
| Tự động | Trong backend với AI mock, `npm.cmd test` đạt 99/99. Trong android, `.\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug --rerun-tasks` đạt 125/125 unit test, hai APK và lint 0 lỗi, 66 cảnh báo. Không bỏ qua test. `node tools/verify-locales.cjs` khớp 404 khóa và tham số. |
| Thiết bị | Hai AVD API 36 Loop17A và Loop17B, cùng server thử trên máy phát triển, dữ liệu giả và AI mock. Dùng GroupRoomTestRunner cùng instrumentation phụ ngoài Git. Các APK thử dùng cấu hình debug riêng trỏ cổng 18746. |
| Account, Hồ sơ | Đăng nhập, đăng xuất, đổi tài khoản, sửa tên và đổi mật khẩu từ Cài đặt. Phiên hiện tại còn hoạt động, phiên trên máy kia trở về đăng nhập và mật khẩu cũ bị từ chối. Chọn ảnh bằng kết quả Photo Picker mô phỏng, cắt và lưu avatar, ảnh bìa rồi xem trên máy thứ hai. |
| Danh bạ, bảng tin, AI | Tìm và lưu người dùng, mở DIRECT, Back, nhắn hai chiều. Trợ lý mock trả kết quả, bảng tin chỉ có bài mới sau bước xác nhận chia sẻ. |
| Nhóm và Chat | Mời, nhắn hai chiều, phân biệt hai nhóm trùng tên, đổi tên, nhận bù 4 tin, loại và thêm lại thành viên, xoay màn hình, khởi động lại backend, đổi tài khoản và thu hồi phiên. Tin chờ gửi lại qua WorkManager giữ nguyên mã, SQLite có đúng một dòng. Kiểm tra Room và danh sách 120 dòng đạt. |
| Tệp và hàng đợi | Chọn PNG và TXT thật trong DocumentsUI trên A (tiếng Việt, tối), gửi sang B (tiếng Anh, sáng). Dữ liệu SQLite khớp từng byte. Kiểm tra Intent mở tệp và trao đổi TXT hai chiều. Khi ngắt mạng, gửi chữ và TXT, buộc dừng rồi mở app lúc còn offline. WorkManager vẫn có công việc chờ. Khi có mạng, nội dung và mã gửi khớp. Đăng xuất khi còn một tin chờ, đăng nhập người khác trong cùng phòng, tin chỉ được gửi sau khi đúng chủ đăng nhập lại. Đối chiếu cả người gửi, phòng và số dòng trên server. |
| Mốc đọc | Mở 30/45 tin, tải trang cũ, nhận tin thứ 46. Lần đầu cuộn bằng lệnh về cuối không làm giảm số chưa đọc vì không có thay đổi trạng thái cuộn. Đã kiểm tra lại sau bố trí khi danh sách dừng và có tiêu điểm. Chạy lại đạt 0 → 1 → 0, giữ vị trí xem cũ. Khi backend tạm dừng rồi hoạt động lại, TXT chỉ ghi một lần. |
| Gọi thoại | Chọn chế độ ngược với hệ thống ở mỗi máy. Màn chính và màn gọi cùng chế độ. Qua Wi-Fi giả lập với hai IP, kết nối hai đầu, bật/tắt micro, loa và có gói RTP âm thanh vào và ra. |
| SQLite | Tạo mới và mở bản sao có dữ liệu từ `75cc666`, `1c04ad0`, `7e62ae8`, `daa3774` hai lần mỗi loại. Các bản cần nâng cấp có đúng một bản sao, không tạo lại khi mở lần hai. Schema và chỉ mục khớp DB mới, integrity_check = ok, foreign_key_check rỗng. Bảo toàn phiên, tin, hồ sơ và mốc đọc đã có. |

[Cài đặt](loop-4/screenshots/20261223/settings-vi-dark.png) · [Mật khẩu tiếng Việt](loop-4/screenshots/20261223/password-vi-dark.png) · [Mật khẩu tiếng Anh](loop-4/screenshots/20261223/password-en-light.png) · [Chọn tệp](loop-4/screenshots/20261223/documents-ui.png) · [Máy gửi](loop-4/screenshots/20261223/sent-vi-dark.png) · [Máy nhận](loop-4/screenshots/20261223/received-en-light.png) · [Mở phòng gọi](loop-4/screenshots/20261223/call-en-dark.png) · [Hai đầu kết nối](loop-4/screenshots/20261223/call-en-light.png)

**Chạy lại.** Dùng hai emulator riêng, APK debug và backend cùng phiên bản, SQLite mới và AI mock. Đăng nhập hai tài khoản, tạo DIRECT rồi mở trên cả hai máy. Tắt Wi-Fi và dữ liệu di động trên A, gửi một tin và TXT. Đợi trạng thái chờ, buộc dừng và mở lại ứng dụng khi chưa có mạng, sau đó bật mạng. Kiểm tra nội dung trên B và đúng một dòng cho mỗi bộ (phòng, người gửi, mã gửi) ở server. Lặp với tin mới và đăng xuất trước khi bật mạng. Kiểm tra B không thấy tin chờ của A trong cùng phòng, sau đó đăng nhập lại A. Với mốc đọc, giữ danh sách ở trang cũ khi có tin đến, kiểm tra số chưa đọc trước và sau khi về cuối.

**Lỗi môi trường khi thử.** Một lượt chạy song song bị trùng cổng thử và gián đoạn khi chuyển cấu hình thiết bị. Lần đầu chọn tệp chưa chạm được đúng mục trong DocumentsUI. Chạy lại tuần tự và chọn sau khi danh sách ổn định đã đạt. Các kết quả đạt trong bảng lấy từ lượt hoàn tất.

**Giới hạn.** Nháp chưa bấm gửi được giữ qua xoay nhưng mất khi rời phòng rồi vào lại. Chưa có hàng đợi mốc đọc. Không suy rộng kết quả sang giọng nói nghe rõ, TURN, mạng di động thật, ứng dụng xem tệp bên ngoài, AI thật, tất cả loại tệp hoặc mọi kích cỡ màn hình. Một lần System UI trên AVD báo không phản hồi, đã chọn chờ và kiểm tra lại. Chưa ghép Camera. Các mốc phía dưới là lịch sử.

## Mốc trước khi tích hợp

Mốc tham chiếu: `main` commit `5dbe475`, ngày 22/12/2026. Tài liệu này ghi nhận trạng thái và bằng chứng tại mốc trên; kiểm tra lại mã và kết quả mới trước khi kết luận. Phân công ban đầu xem [phan-cong.md](phan-cong.md); việc hỗ trợ không thay đổi người phụ trách hay suy ra mức đóng góp.

| Ưu tiên | Nội dung | Trạng thái và việc cần làm |
| --- | --- | --- |
| Cao | Tệp trong chat trên hai Android | Đã có mã chọn, gửi, tải và mở PNG, JPEG, WebP, PDF, TXT tối đa 4 MiB. Chưa hoàn tất thao tác thực tế trên hai Android: lần thử bị timeout ở đăng nhập trong môi trường thử; chưa xác định nguyên nhân. Xem [nhật ký](kiem-thu-tep-chat.md). Cần kiểm tra mạng, chạy hai tài khoản cùng backend, thử chọn/gửi/nhận/mở tệp thực tế và lưu ảnh đúng lần chạy. |
| Cao | Gửi lại tệp và tin nhắn | Bản tích hợp nối hàng đợi Room theo tài khoản với WorkManager, hiển thị trạng thái và cho phép thử lại hoặc bỏ tin phù hợp. Kiểm thử Room và nút trạng thái trên một máy ảo đạt. Chưa kiểm tra đầy đủ mất mạng, đóng ứng dụng, gửi lại tệp trên hai thiết bị, thu hồi phiên hoặc mất xác nhận; chưa kết luận ổn định. |
| Cao | Trạng thái đọc | Nhánh `gia-huy` có mốc đọc theo thành viên, số chưa đọc, realtime và giao diện. Backend đã kiểm thử phân quyền, mốc chỉ tiến, restart và xóa thành viên; Android build, lint và unit test thành công. Cần thử giao diện, cuộn, mất mạng và hai thiết bị. Chưa có hàng đợi mốc đọc bền vững; xem [hợp đồng](api-contract.md). |
| Cao | Đổi mật khẩu | Nhánh `gia-huy` đã bổ sung giao diện và API kiểm tra mật khẩu hiện tại, thay mật khẩu và thu hồi các phiên khác. Kiểm thử API thành công; build Android thành công. Chưa kiểm tra thao tác Android, hai thiết bị hay restart. Không có khôi phục mật khẩu hoặc OTP; giới hạn thử sai dùng bộ nhớ tiến trình. Chỉ có trên `main` sau khi PR được merge. |
| Cao | Gọi thoại cá nhân và nhóm | Đã có màn hình và WebRTC, kiểm thử 2 và 4 máy ảo ghi nhận RTP; nhận/từ chối lời mời, cấp/từ chối micro và nút loa đã qua kiểm tra. Chưa xác nhận lời nói nghe rõ, TURN hoặc mạng khác nhau. Gọi chỉ hoạt động khi màn hình cuộc gọi đang mở; xem [goi-thoai.md](goi-thoai.md). |
| Trung bình | Âm thanh trong chat | Chưa có luồng gửi, nhận và phát âm thanh hoàn chỉnh; cần thiết kế lưu trữ, quyền và kiểm thử thiết bị. |
| Trung bình | Nhóm và trợ lý | Cần tiếp tục kiểm thử nhóm trên hai thiết bị và các quyền thành viên. Kiểm thử trợ lý mock không chứng minh đã gọi nhà cung cấp AI thật. |
| Trung bình | Giao diện và dữ liệu | Tiếp tục kiểm tra xoay màn hình, nhiều cỡ màn hình, đổi tài khoản, ngắt mạng, phân trang và quyền truy cập từng luồng. Dữ liệu Room là cục bộ; các thiết bị chỉ chia sẻ dữ liệu khi cùng kết nối backend chung, Git không đồng bộ dữ liệu sống. |
| Trước khi nộp | Báo cáo và minh chứng | [Báo cáo Word](bao-cao/Bao_cao_StudyTalk.docx) đã cập nhật thông tin trường và môn học. Chưa có ảnh thực tế thành công cho luồng tệp chat hai Android; không dùng ảnh bảng tin hoặc ảnh lỗi để thay thế. Chữ ký và nhận xét giảng viên để giảng viên điền. |

Kiểm thử backend tại mốc này: `npm.cmd test` đạt 81/81; kết quả API không thay thế kiểm thử thao tác thật trên Android. Không đưa dữ liệu cá nhân, token, mật khẩu hoặc tệp SQLite vào Git. Cập nhật tài liệu này cùng mã và bằng chứng sau mỗi thay đổi.

## Kiểm tra riêng bản StudyTalk-UI ngày 22/12/2026

- Liquid Emerald sử dụng Material 3 DayNight theo yêu cầu mới của Nam. Quy ước Auralis chỉ sáng và kết quả 10.1 cũ là mốc đối chiếu. Bản này chưa được tích hợp vào main.
- Hai máy ảo Study101A và Study101B đã trao đổi tin DIRECT và GROUP trên backend thử. Trong DIRECT, A gửi PNG, B gửi TXT, hai máy nhận và mở được tệp. Chưa kiểm hết loại tệp, thiết bị thật hoặc mất mạng giữa lúc tải.
- Kịch bản nhóm có thời gian chờ 8 giây đã quan sát B nhận tên mới (TC07) và nhận đủ sáu tin sau khi kết nối lại (TC09). Không cần làm mới thủ công ở lượt này. Cần lặp thêm để đánh giá độ ổn định. TC18 đã đối chiếu thanh trạng thái sáng và tối trên hai máy.
- Kịch bản dừng ở TC15 vì vẫn yêu cầu nhấn nav_account khi thanh điều hướng đã ẩn. Kiểm tra độc lập trên cả hai máy sau khi đặt hết hạn phiên thử thấy màn đăng nhập và dữ liệu riêng được ẩn. Cần thống nhất lại tiêu chí tự động với nhóm, chưa tính toàn bộ kịch bản đạt.
- Bằng chứng lưu ngoài Git tại StudyTalk-design-review/Liquid-Emerald, gồm ảnh ADB, KIEM-THU.md và nhật ký thực thi. Dùng AI Mock, không kết luận cho dịch vụ AI thật.

## Loop trên StudyTalk-UI · 22/12/2026

- Tên hiển thị, launcher, splash, màu và giao diện chuyển sang Loop. Giữ định danh Android, phiên, dữ liệu và backend. Chưa đưa thay đổi vào main.
- TC15 bỏ yêu cầu bấm tab đã ẩn. Sau hết hạn hoặc thu hồi, kiểm tra SIGNED_OUT, không có tên riêng, ô mật khẩu rỗng, có thể đăng nhập và không nhìn thấy dữ liệu riêng. Giữ nguyên kiểm tra mất quyền trong Chat và Nhóm trước đó.
- Kịch bản nhóm trên hai máy ảo, dữ liệu thử riêng và AI Mock chạy xong hai lượt không cần làm mới thủ công khi đổi tên (TC07) hoặc nhận tin sau kết nối lại (TC09). Đối chiếu thanh trạng thái ở chế độ sáng và tối (TC18). Cần tiếp tục kiểm tra nhiều thiết bị và khoảng mất mạng dài.
- Lint còn 23 cảnh báo. SwiftShader còn nhiều khung trễ, chưa thể kết luận cuộn mượt dù thời gian mở ứng dụng và P95 giảm trong mẫu thử. Xem báo cáo và ảnh ADB tại StudyTalk-design-review/Loop-Brand ngoài Git.

## Loop · Kiểm tra hiệu năng cuộn ngày 22/12/2026

- Mốc 60,12% là 202/336 khung trên A ở lượt cũ. Phân tích theo hạn từng dòng cho thấy 181/204 dòng trễ đã tới SwapBuffers đúng hạn. Thời gian chờ hoàn tất đồ họa và phân bố hạn khác nhau trên SwiftShader ảnh hưởng kết quả.
- Đã giữ nguyên giao diện, dùng lại giờ hiển thị khi thời điểm, ngôn ngữ và múi giờ khớp. Đã loại các thử nghiệm về vẽ nền, lớp GPU và cấu hình cuộn sau khi đo. Đo hai đợt mỗi bản, mỗi máy tổng cộng 36 lần vuốt cho từng bản trong cùng chat DIRECT.
- Study101A có 410/747 khung trễ (54,89%) trước và 413/722 (57,20%) sau. P95 từ 47,96 đến 50,10 ms. Trung vị tạo lại danh sách 120 tin từ 36,66 còn 4,36 ms.
- Study101B có 401/710 khung trễ (56,48%) trước và 449/746 (60,19%) sau. P95 từ 47,65 đến 53,11 ms. Trung vị tạo lại danh sách 120 tin từ 35,26 còn 3,95 ms.
- Thời gian tạo lại danh sách đo riêng khi có cập nhật. Cả tỷ lệ trễ và P95 đều tăng trong phép đo cuộn tĩnh. Chưa đạt mục tiêu giảm trễ khi vuốt. Cần kiểm tra thêm trên thiết bị thật, bản release và khi nhận nhiều tin lúc cuộn. Kịch bản chat-layout đạt trên cả hai máy với kiểm tra bổ sung cho giờ tin sau chèn lịch sử. 106 kiểm thử đơn vị đạt, lint còn 23 cảnh báo.
- Bằng chứng, APK và số liệu chi tiết nằm ngoài Git trong StudyTalk-design-review/Loop-Scroll/HIEU-NANG.md. Có hỗ trợ phân tích và kiểm thử bằng Codex.


## Loop UI 2.0 · 22/12/2026 · Riêng worktree StudyTalk-UI

Bản làm việc của Nam có hỗ trợ triển khai và kiểm thử bằng Codex. HEAD tại 7494fed, thay đổi cục bộ chưa tích hợp. Trạng thái dưới đây chỉ áp dụng khi chạy cả Android và backend Loop tương ứng.

- Dock 5 mục. AI độc lập, Danh bạ mở từ Chat, Trang chủ soạn trong bảng trượt. Hồ sơ, ảnh, quyền riêng tư và cài đặt dùng Account hiện có. Chọn ảnh bằng Photo Picker, chưa ghép Camera. Bài gần đây trên hồ sơ hiện tối đa 20 mục văn bản. Học tập và ngày sinh mặc định ẩn. Bản thử dùng AI mô phỏng, chưa hỗ trợ nhiều luồng AI độc lập hoặc liên kết chia sẻ hồ sơ.
- npm.cmd test đạt 84/84. Gradle assembleDebug, testDebugUnitTest, lintDebug, assembleDebugAndroidTest thành công. 108 kiểm thử đơn vị đạt, lint 43 cảnh báo, 0 lỗi. Đã thử trên Study101A và Study101B với backend và dữ liệu thử riêng, dùng cấu hình thử tách phiên và cache khỏi môi trường cũ.
- Trên hai máy đã kiểm tra bài đăng, trả lời, avatar cập nhật và xóa, quyền hiển thị học tập, hồ sơ người khác, tin GROUP A → B và DIRECT B → A. A kiểm tra mất mạng, đăng nhập lại, đổi tài khoản, hết phiên lúc lưu và giữ bản nháp qua xoay. B thử tiếng Anh và chữ 150%. Cả hai máy đạt hai kịch bản instrumentation chat-layout và profile-invalid. Chưa chạy toàn bộ bộ kiểm thử thiết bị cũ hoặc điện thoại thật.
- Khung trễ khi cuộn DIRECT ở lượt cuối A 76/149, B 85/193. Giữa nhiều lượt còn dao động lớn. Cần đo dài hơn trên máy thật và kiểm tra hàng đợi hiển thị. Không kết luận đã xử lý hết giật. Không dùng API đơn lẻ thay cho xác minh trên hai máy.
- Trước khi tích hợp cần review thay đổi của bốn phần, thử lại tệp, thao tác quản trị và danh bạ. Sao lưu SQLite và thư mục media cùng thời điểm, thử migration trên bản sao. Không dùng database demo làm đích thử. Báo cáo trên máy phát triển tại `báo cáo cục bộ/Loop-UI-2.0/index.html`.


## Đo lại cuộn DIRECT của Loop UI 2.0 · 22/12/2026

Riêng worktree StudyTalk-UI, có Codex hỗ trợ. Thêm bố cục gọn cho tin văn bản thông thường. Giữ bố cục đầy đủ cho các tin có tên người gửi, ngày, tệp hoặc nút thử lại. Thời gian tạo một dòng thông thường trung vị giảm trên Study101A từ 6,27 xuống 1,20 ms và Study101B từ 6,43 xuống 1,03 ms.

Đo 4 cấu hình trên mỗi máy, 16 lần vuốt mỗi cấu hình trong cùng phòng DIRECT 21 tin. Tỷ lệ khung hình trễ theo chênh lệch bộ đếm Android như sau.

| Cấu hình | A | B |
|---|---:|---:|
| APK gốc, SwiftShader | 181/282 (64,18%) | 197/373 (52,82%) |
| APK mới, SwiftShader | 199/409 (48,66%) | 200/360 (55,56%) |
| APK gốc, GPU host Intel Arc | 26/885 (2,94%) | 17/905 (1,88%) |
| APK mới, GPU host Intel Arc | 27/878 (3,08%) | 17/911 (1,87%) |

Yếu tố có tác động lớn nhất đo được là chế độ đồ họa emulator. Phần sửa Android giảm chi phí tạo dòng, chưa chứng minh tỷ lệ trễ giảm đều trên cả hai thiết bị. Trên máy phát triển, dùng tùy chọn -gpu host để lặp điều kiện tốt nhất. Lệnh mở demo gốc vẫn ép SwiftShader. Chưa đo trên máy thật hoặc hội thoại nhiều ảnh.

Build Android đạt assembleDebug, testDebugUnitTest (108/108), lintDebug (0 lỗi, 43 cảnh báo), assembleDebugAndroidTest. Cả hai máy đạt kiểm tra Room và chat-layout với 120 tin, liên kết, tái sử dụng dòng và nút thử lại. Kiểm tra thủ công qua ADB thấy tin cuối khi mở bàn phím và mở được phòng nhóm. Bốn cặp ảnh cùng Intel Arc ở đầu và cuối phòng DIRECT khớp vùng nội dung. Báo cáo tại `báo cáo cục bộ/Loop-UI-2.0-Scroll-2302/index.html`.


## Loop 3.0 · 23/12/2026 · Bản làm việc StudyTalk-UI

Đã cập nhật giao diện Android trên bản làm việc cục bộ. Không đổi backend hoặc schema. Chưa ghép vào main. Đạt 112/112 unit test, 0 lỗi và 52 cảnh báo lint. Trên Study101A và B, kiểm tra chat-layout 120 dòng cùng profile-invalid đều đạt với môi trường QA tách riêng. Đã xem ba vòng ảnh, đăng ký trên B, nhận bài cộng đồng từ B trên A và kiểm tra AI mock đưa bản nháp mà chưa đăng.

Đợt đối chứng trên cùng PC dùng hai lượt bốn cặp vuốt mỗi máy và mỗi APK. Tỷ lệ trễ A từ 42,33% xuống 37,73%, B từ 37,02% lên 39,48%. P95 toàn khung tăng ở A từ 51,77 lên 54,37 ms và giảm ở B từ 53,44 xuống 52,51 ms. P95 xử lý trên luồng giao diện giảm ở cả hai máy. Chưa chứng minh cuộn mượt hơn đồng đều. Lần chụp baseline đầu phiên có 28,98% ở A và 33,45% ở B, cho thấy kết quả phụ thuộc thời điểm đo.

Ưu tiên đo thêm trên điện thoại thật và phòng nhiều ảnh, kiểm tra TalkBack, autofill, mất mạng và thay đổi quyền thành viên. Chưa có bằng chứng để công bố chất lượng phát hành. Chi tiết trong [bàn giao](CODEX_HANDOVER.md) và thư mục `báo cáo cục bộ/Loop-3.0-Premium`.


## Cập nhật cuộn Loop 3.0 · 23/12/2026 lúc 06 giờ 38

Đã đo trên phòng DIRECT có 22 tin, Android 37, 60 Hz, Intel Arc. Gộp hai lượt mỗi máy theo tổng khung. Bốn cấu hình tách bản cũ/mới và Skia OpenGL/Vulkan. Hai số đầu và cuối mỗi máy dưới đây so sánh bản cũ OpenGL với bản mới Vulkan.

- **Study101B** · Tỷ lệ trễ từ 223/522 (42,72%) xuống 188/743 (25,30%), giảm 17,42 điểm phần trăm. P95 từ 53,28 đến 54,65 ms. Giữ OpenGL và chỉ đổi APK, tỷ lệ trễ giảm 5,00 điểm phần trăm. Giữ APK mới và chuyển OpenGL sang Vulkan, tỷ lệ trễ giảm 12,42 điểm phần trăm.
- **Study101A** · Tỷ lệ trễ từ 219/584 (37,50%) xuống 196/720 (27,22%), giảm 10,28 điểm phần trăm. P95 từ 59,14 đến 48,07 ms. Giữ OpenGL và chỉ đổi APK, tỷ lệ trễ tăng 0,29 điểm phần trăm. Giữ APK mới và chuyển OpenGL sang Vulkan, tỷ lệ trễ giảm 10,57 điểm phần trăm.

Vấn đề lớn nhất quan sát được là chờ hoàn tất khung và lấy bộ đệm trong đường đồ họa emulator. Giữ nguyên APK cũ và dùng Vulkan, B đạt 26,96% và A đạt 27,87%. Java giảm thời gian chuẩn bị lại 120 dòng từ 5,806 xuống 1,323 ms trên B và 5,769 xuống 1,532 ms trên A. Chưa chứng minh thay đổi Java tự nó làm cuộn mượt hơn đồng đều. Trên B, P95 của cấu hình cuối vẫn cao hơn ban đầu 1,37 ms. Chưa đo điện thoại thật hay phòng nhiều ảnh.

Đã chỉnh ChatAdapter, ChatFragment và ChatLayoutCheck. Không đổi XML, backend, SDK hoặc schema. Đạt 112/112 unit test, lint 0 lỗi và 52 cảnh báo. Kịch bản 120 dòng đạt 3 lượt mỗi bản trên cả A và B. So vùng ứng dụng 720 × 1402 px đầu và cuối phòng ở cùng trình dựng hình, 16 cặp ảnh khớp hoàn toàn.

Báo cáo ở `báo cáo cục bộ/Loop-3.0-Scroll-0624`. Tệp Open-Loop.ps1 mặc định chỉ kiểm tra. Thêm -Renderer Vulkan -RestartLoop khi muốn khởi động lại hai phiên QA đã lưu bản nháp. Cấu hình Vulkan trên emulator chỉ tồn tại theo tiến trình, debug.hwui.renderer của AVD đã trả về skiagl. Không áp dụng script cho thiết bị khác. Xem README.md, HIEU-NANG.md và KIEM-THU.md trong thư mục báo cáo. Các số đo 21 tin trong báo cáo Premium thuộc lần thử trước.

## Loop 4.0 · Kiểm tra cục bộ 23/12/2026

Bản UI ở 7494fed chưa có nền gọi thoại main 75cc666 và chưa tích hợp PR 17. Xem [bằng chứng và giới hạn](loop-4/ACCEPTANCE.md) và [điểm cần thống nhất](loop-4/ARCHITECTURE.md). TC07, TC15, TC18 đạt trong lượt thử có mô tả. TC09 chưa đạt khi kiểm tra lần đầu sau khi có mạng, sau đó tự nhận đủ bốn tin. Tỷ lệ khung trễ gộp tăng trên A dù P95 giảm, B có chiều ngược lại. Chưa xác nhận độ mượt trên máy thật. Bộ ba câu Room là mô phỏng, đánh dấu và điểm chỉ lưu cục bộ. Chưa hỗ trợ đọc PDF hoặc ảnh bằng AI, audio, video hoặc AI theo nhóm.

## 23/12/2026 · Scroll-20261223-081234

Khi đảo chiều, RecyclerView giảm số lần tái chế và gắn lại dòng. Trên Study101A khi vuốt nhanh, cả hai bản cùng có 149 khung trễ, nhưng số khung ghi nhận tăng từ 403 lên 476. Tỉ lệ giảm 5,67 điểm phần trăm, P95 giảm 3,10 ms. Với vuốt thường trên A và cả hai tốc độ trên B, chênh lệch tỉ lệ dưới 0,3 điểm phần trăm, nhỏ hơn mức dao động giữa các lượt. Chưa có bằng chứng cuộn mượt hơn đồng đều. Mốc lịch sử 44% chịu ảnh hưởng lớn từ tỉ trọng khung sau 500 ms, không dùng làm đối chứng cho thay đổi này.

- Study101A · 500 ms · 38,25% → 37,98% (-0,27 đpt), P95 61,95 → 59,70 ms.
- Study101B · 500 ms · 43,27% → 43,51% (+0,24 đpt), P95 61,96 → 59,51 ms.
- Study101A · 170 ms · 36,97% → 31,30% (-5,67 đpt), P95 59,94 → 56,84 ms.
- Study101B · 170 ms · 37,08% → 36,99% (-0,09 đpt), P95 58,98 → 58,44 ms.

Đã giữ mức 8 với phòng có tệp, danh sách hội thoại và máy ít RAM. Chỉ nâng lên 16 với hơn 8 dòng chữ. Cần đo trên máy thật, phòng dài và có tệp, tách chi phí tạo view lượt đầu với thời gian chờ dựng hình. Tính lại bằng `python tools/analyze.py` tại thư mục báo cáo. Bằng chứng tại `báo cáo cục bộ/Loop-4.0/Scroll-20261223-081234/HIEU-NANG.md`.

## Tích hợp trên thanh-nam · 23/12/2026

Đã ghép gọi thoại của main vào Loop và kiểm tra trao đổi gói trên hai máy ảo riêng. Cần kiểm tra tiếng nói thật, mạng khác nhau và hiệu năng sau tích hợp. PR #17 còn là bản nháp lúc rà. Chưa xác nhận mốc đọc, số chưa đọc, Outbox và thay đổi mật khẩu của PR trên bản này. Xem [kết quả tích hợp](loop-4/ACCEPTANCE.md).

## Ghép Loop và hàng đợi · 23/12/2026

- Bản ghép giữ đổi mật khẩu, số chưa đọc, hồ sơ Loop và cấu trúc nâng cấp CSDL cho cả hồ sơ và mốc đọc. Khi hai bảng cùng thiếu, bản nâng cấp tạo một bản sao trước khi thay đổi; kiểm thử máy chủ cho trường hợp này đạt.
- Gradle `testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest` đạt; bộ máy chủ chạy 98 ca trước khi thêm ca migration kết hợp, và 9 ca trong `messages.test.js` đạt sau khi thêm. Kiểm tra Room và bố cục chat 120 tin, cùng nút trạng thái hàng đợi, đạt trên một máy ảo API 30.
- Chưa thử luồng hàng đợi gửi lại qua mạng trên hai máy, đăng xuất/đổi tài khoản giữa lúc gửi, đổi mật khẩu trên giao diện Loop, nhận/nghe âm thanh gọi thật, TURN, hoặc tệp thực tế sau ghép. Kết quả bản Loop độc lập không thay thế kiểm thử bản ghép này.
