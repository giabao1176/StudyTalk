# Bàn giao Loop 3.0 · Nguyễn Thành Nam · 23/12/2026

## Cập nhật cuộn Loop 3.0 · 23/12/2026 lúc 06 giờ 38

Đã đo trên phòng DIRECT có 22 tin, Android 37, 60 Hz, Intel Arc. Gộp hai lượt mỗi máy theo tổng khung. Bốn cấu hình tách bản cũ/mới và Skia OpenGL/Vulkan. Hai số đầu và cuối mỗi máy dưới đây so sánh bản cũ OpenGL với bản mới Vulkan.

- **Study101B** · Tỷ lệ trễ từ 223/522 (42,72%) xuống 188/743 (25,30%), giảm 17,42 điểm phần trăm. P95 từ 53,28 đến 54,65 ms. Giữ OpenGL và chỉ đổi APK, tỷ lệ trễ giảm 5,00 điểm phần trăm. Giữ APK mới và chuyển OpenGL sang Vulkan, tỷ lệ trễ giảm 12,42 điểm phần trăm.
- **Study101A** · Tỷ lệ trễ từ 219/584 (37,50%) xuống 196/720 (27,22%), giảm 10,28 điểm phần trăm. P95 từ 59,14 đến 48,07 ms. Giữ OpenGL và chỉ đổi APK, tỷ lệ trễ tăng 0,29 điểm phần trăm. Giữ APK mới và chuyển OpenGL sang Vulkan, tỷ lệ trễ giảm 10,57 điểm phần trăm.

Vấn đề lớn nhất quan sát được là chờ hoàn tất khung và lấy bộ đệm trong đường đồ họa emulator. Giữ nguyên APK cũ và dùng Vulkan, B đạt 26,96% và A đạt 27,87%. Java giảm thời gian chuẩn bị lại 120 dòng từ 5,806 xuống 1,323 ms trên B và 5,769 xuống 1,532 ms trên A. Chưa chứng minh thay đổi Java tự nó làm cuộn mượt hơn đồng đều. Trên B, P95 của cấu hình cuối vẫn cao hơn ban đầu 1,37 ms. Chưa đo điện thoại thật hay phòng nhiều ảnh.

Đã chỉnh ChatAdapter, ChatFragment và ChatLayoutCheck. Không đổi XML, backend, SDK hoặc schema. Đạt 112/112 unit test, lint 0 lỗi và 52 cảnh báo. Kịch bản 120 dòng đạt 3 lượt mỗi bản trên cả A và B. So vùng ứng dụng 720 × 1402 px đầu và cuối phòng ở cùng trình dựng hình, 16 cặp ảnh khớp hoàn toàn.

Báo cáo ở `báo cáo cục bộ/Loop-3.0-Scroll-0624`. Tệp Open-Loop.ps1 mặc định chỉ kiểm tra. Thêm -Renderer Vulkan -RestartLoop khi muốn khởi động lại hai phiên QA đã lưu bản nháp. Cấu hình Vulkan trên emulator chỉ tồn tại theo tiến trình, debug.hwui.renderer của AVD đã trả về skiagl. Không áp dụng script cho thiết bị khác. Xem README.md, HIEU-NANG.md và KIEM-THU.md trong thư mục báo cáo. Các số đo 21 tin bên dưới hoặc trong báo cáo Premium thuộc lần thử trước.

## Điểm tiếp tục từ vòng giao diện

Làm việc trong `StudyTalk-UI`. HEAD rời tại `7494fede8b52f2aa14f26a5200d01344909d73e7`. Đã có thay đổi từ bốn thành viên và các vòng trước. Đầu phiên có 236 dòng trạng thái, gồm 147 tệp chưa theo dõi và một tệp đã xóa từ trước. Không lấy diff với HEAD làm danh sách thay đổi riêng cho vòng 3.0. Tệp FILES.md và checks/files.json trong thư mục bàn giao so sánh với ảnh chụp đầu phiên.

Origin trỏ đến một history.bundle cục bộ. Lệnh fetch theo hướng dẫn dự án đã cập nhật ref theo dõi origin/main thành c0e80b5, chậm hơn HEAD 29 commit. Không đồng nhất nó với main trên GitHub. Không merge, commit, push, checkout, reset, clean hoặc stash. Không sửa StudyTalk, StudyTalk-Camera hoặc tác động StudyCamera. Phải kiểm tra lại trạng thái đang mở trước bước tiếp.

## Tài nguyên

- Toàn bộ bàn giao nằm ở `báo cáo cục bộ/Loop-3.0-Premium`. Mở index.html, KIEM-THU.md, HIEU-NANG.md, THIET-KE.md, FILES.md và PROGRESS.md.
- Bản sao nguồn ở `backup\20261223-050934`, kiểm tra đủ 480 SHA-256. Hướng dẫn phục hồi ở KHOI-PHUC.md.
- artifacts/Loop-debug.apk là bản build trực tiếp từ Android Studio project, debug URL dùng 10.0.2.2 cổng 8080. artifacts/Loop-demo.apk là bản QA để xem trên hai máy, URL 10.0.2.2 cổng 18942. Giữ nguyên applicationId. Không gửi APK QA lên kho hay coi APK debug là bản phát hành.
- Bản QA build từ bản sao riêng. Sáu thay đổi môi trường tách URL, session, tên hai Room DB và thiết lập giao diện. Xem tools/sync.py và checks/qa-overrides.txt ở thư mục bàn giao. Backend QA chạy qua npm.cmd start trong backend, chỉ gắn 127.0.0.1 cổng 18942, NODE_ENV=test, AI_PROVIDER=mock, DATABASE_PATH trỏ tới qa.sqlite riêng bên ngoài repo. Không chép thông tin đăng nhập, khóa hoặc dữ liệu vào kho.
- Chỉ nhắm Study101A (emulator-5570) và Study101B (emulator-5572) sau khi kiểm tra tên AVD. A sáng, B tối. Bản đo dùng Intel Arc. Không đổi thiết lập của emulator khác hoặc dừng ADB chung.

## Phần đã thay đổi

- Java 11, View Binding, XML, MVVM, ViewModel, LiveData, Retrofit, Room và WebSocket giữ nguyên. Thêm AndroidX SwipeRefreshLayout 1.1.0 để kéo tải mới. Không đổi Gradle, AGP, SDK, backend hoặc schema.
- LoopDock điều khiển capsule trong MainActivity. Palette, kích thước, TextAppearance và drawable hỗ trợ hai theme. Không thu bitmap màn hình để dựng kính. Các lớp điều khiển dùng gradient bán trong suốt.
- FeedFragment và FeedTime xử lý soạn bài, pull-to-refresh, thời gian địa phương. ChatAdapter tách vùng tên và timestamp, giảm vẽ ở mỗi hàng. Giữ dự thảo, đọc tin cũ và cơ chế xử lý trạng thái sẵn có. Không có nút Quick Camera giả.
- AssistantFragment có bảng lịch sử riêng. AnswerAdapter chỉ rút gọn dấu [MOCK] khi row.source là mock. Sao chép và chia sẻ vẫn lấy bản gốc. AI chỉ chia sẻ vào bản nháp. ProfileFragment xem ảnh lớn, mở bài đầu tiên, giữ nguyên quyền riêng tư. GroupListFragment giữ quyền theo model.
- Codex hỗ trợ thiết kế, triển khai, kiểm tra bằng ADB, tổng hợp số liệu và viết báo cáo. Không suy ra tỷ lệ đóng góp của từng thành viên từ diff này.

## Kiểm thử

Từ android chạy `.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline --max-workers=3 --console=plain`. Đạt cả bốn task, 112/112 unit test, lint 0 lỗi và 52 cảnh báo. Kịch bản chat-layout 120 dòng và profile-invalid đạt ở hai máy trên DB riêng. Đã thử 320, 360, 411, 600dp mô phỏng, màn hình ngang, tiếng Việt và Anh, cỡ chữ 100%, 130%, 150%, cử chỉ và ba nút. Xem KIEM-THU.md để biết chính xác các tổ hợp.

Đợt đối chứng trên cùng PC dùng hai lượt bốn cặp vuốt mỗi máy và mỗi APK. Tỷ lệ trễ A từ 42,33% xuống 37,73%, B từ 37,02% lên 39,48%. P95 toàn khung tăng ở A từ 51,77 lên 54,37 ms và giảm ở B từ 53,44 xuống 52,51 ms. P95 xử lý trên luồng giao diện giảm ở cả hai máy. Chưa chứng minh cuộn mượt hơn đồng đều. Lần chụp baseline đầu phiên có 28,98% ở A và 33,45% ở B, cho thấy kết quả phụ thuộc thời điểm đo.

Sau phép đo cuộn, đã gửi DIRECT A → B, GROUP B → A, nhìn thấy cùng mã trên cả hai máy. Vùng đang đọc trên B khớp trước và sau tin mới. Đã xem ảnh đại diện, chọn ảnh QA qua hệ thống, căn và lưu ở A, xác nhận B thấy thay đổi. Đã đặt lại ảnh từ bản trước thử trên QA. Các thao tác tạo tài khoản, 16 DIRECT thử, một bài và hai tin mới chỉ tác động backend QA. SHA-256 SQLite demo gốc giữ nguyên.

## Việc còn lại

Ưu tiên profiling trên máy thật, cuộn chat nhiều ảnh, đo trong tải tương đương, xem lịch sử AI dài. Kiểm tra TalkBack, dịch vụ autofill thật, lỗi mạng, đổi quyền và thay ảnh bìa. Một số màn hình tablet còn rộng, thanh kính chỉ dùng màu bán trong suốt. Không coi đây là chứng nhận phát hành. Không chạy lại kịch bản tạo dữ liệu QA vào DB gốc. Kiểm tra tài liệu nhóm và phần việc của bốn người trước thay đổi tiếp.

## Loop 4.0 · Lượt cục bộ ngày 23/12/2026

Xem [kiến trúc](loop-4/ARCHITECTURE.md), [tiến độ](loop-4/PROGRESS.md) và [nghiệm thu](loop-4/ACCEPTANCE.md). Hồ sơ thử tại `báo cáo cục bộ/Loop-4.0/20261223-072528`. Chưa tích hợp main 75cc666 hay PR 17.

- Loop 4.1 · 23/12/2026 07:32 · Đã sửa LoopDock.position, dispatchDraw và dừng chuyển động khi mất tiêu điểm. Chờ chạy lại build và đối chiếu ảnh.

- Loop 4.2 · 23/12/2026 07:34 · Không thêm trạng thái không có căn cứ. Kiểm tra API gửi trùng, quyền và đồng bộ bên dưới.

- Loop 4.3 · 23/12/2026 07:34 · Đã nối menu Sao chép cho tin chữ trong ChatAdapter, giữ nguyên tệp, mở phòng, retry và lịch sử.

- Loop 4.4 · 23/12/2026 07:35 · Thêm Ôn nhanh với AI trong menu bài viết. Xem trước phần chữ, hủy hoặc mở nháp, không gửi tự động.

- Loop 4.5 · 23/12/2026 07:35 · Nhóm có lối vào AI cá nhân. Hồ sơ dùng bút sửa cho lựa chọn ảnh, parallax bìa nhẹ theo cài đặt và mở rộng khung xem ảnh có sẵn.

- Loop 4.6 · 23/12/2026 07:41 · Đã thêm nháp Ôn nhanh, thẻ, đánh dấu, bài Room mô phỏng, định dạng văn bản an toàn và hủy câu hỏi. Kiểm tra Android thực tế tiếp theo.

- Loop 4.7 · 23/12/2026 07:41 · Đã kiểm tra tải audio và hợp đồng tệp, không thay mã ghi hay gửi.

- Loop 4.8 · 23/12/2026 07:41 · Đã đối chiếu các tệp gọi thoại ở main. Thiếu nền WebRTC, giữ nguyên host, realtime, manifest và Gradle.

### Điểm tiếp tục Loop 4.0

Đã có APK QA 19044 và bản debug giữ cấu hình gốc. Thư mục `báo cáo cục bộ/Loop-4.0/20261223-072528`. Xem [tiến độ](loop-4/PROGRESS.md), [kiến trúc](loop-4/ARCHITECTURE.md) và [kết quả](loop-4/ACCEPTANCE.md). Đã kiểm tra TXT vào nháp, ôn Room mô phỏng, điểm theo tài khoản, hai UUID trùng tên, Back, TC07, TC15, TC18. TC09 chưa đạt ở lần kiểm tra đầu. A tăng tỷ lệ khung trễ, B tăng P95. Chưa tích hợp nền gọi thoại 75cc666, PR 17 còn Draft tại thời điểm đối chiếu. Cần thống nhất với Huy, Nhân và Hải theo từng dòng trong bảng. Không lấy bản thử này làm chuẩn nhóm. Bản sao đầu lượt trong `sao lưu riêng/Loop-4.0-20261223-072528`. 121/121 unit test và 84/84 backend, lint 0 lỗi và 52 cảnh báo. Không thay quy ước, API hoặc schema.

- Cập nhật 08 giờ · Android Studio đã nhập dự án con StudyTalk-UI/android. Đã thử logout từ Cài đặt, B → C → B, tách lịch sử và trả đúng tài khoản. Xem hồ sơ Loop 4.0, kiểm tra mới nhất ở cuối docs/loop-4/ACCEPTANCE.md.

## 23/12/2026 · Scroll-20261223-081234

Khi đảo chiều, RecyclerView giảm số lần tái chế và gắn lại dòng. Trên Study101A khi vuốt nhanh, cả hai bản cùng có 149 khung trễ, nhưng số khung ghi nhận tăng từ 403 lên 476. Tỉ lệ giảm 5,67 điểm phần trăm, P95 giảm 3,10 ms. Với vuốt thường trên A và cả hai tốc độ trên B, chênh lệch tỉ lệ dưới 0,3 điểm phần trăm, nhỏ hơn mức dao động giữa các lượt. Chưa có bằng chứng cuộn mượt hơn đồng đều. Mốc lịch sử 44% chịu ảnh hưởng lớn từ tỉ trọng khung sau 500 ms, không dùng làm đối chứng cho thay đổi này.

- Study101A · 500 ms · 38,25% → 37,98% (-0,27 đpt), P95 61,95 → 59,70 ms.
- Study101B · 500 ms · 43,27% → 43,51% (+0,24 đpt), P95 61,96 → 59,51 ms.
- Study101A · 170 ms · 36,97% → 31,30% (-5,67 đpt), P95 59,94 → 56,84 ms.
- Study101B · 170 ms · 37,08% → 36,99% (-0,09 đpt), P95 58,98 → 58,44 ms.

Đã giữ mức 8 với phòng có tệp, danh sách hội thoại và máy ít RAM. Chỉ nâng lên 16 với hơn 8 dòng chữ. Cần đo trên máy thật, phòng dài và có tệp, tách chi phí tạo view lượt đầu với thời gian chờ dựng hình. Tính lại bằng `python tools/analyze.py` tại thư mục báo cáo. Bằng chứng tại `báo cáo cục bộ/Loop-4.0/Scroll-20261223-081234/HIEU-NANG.md`.

## Tích hợp trên thanh-nam · 23/12/2026

Mốc cập nhật của nhóm là 75cc666. Phần WebRTC và ngôn ngữ đã có trong bản tích hợp. Xem [quyết định ghép](loop-4/ARCHITECTURE.md) và [kiểm thử](loop-4/ACCEPTANCE.md). Chạy Android và backend cùng phiên bản để dùng hồ sơ. Đọc quy ước dữ liệu trước khi nâng cấp SQLite. Codex hỗ trợ Nam đối chiếu, ghép ba chiều, rà thay đổi và kiểm thử.
