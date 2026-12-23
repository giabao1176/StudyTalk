# Lộ trình hoàn thiện StudyTalk và phân công bốn thành viên

> Trạng thái và hạn chế mới nhất tại mốc 22/12/2026: [Hạn chế và việc cần làm](han-che-va-viec-can-lam.md). Các mốc cũ bên dưới được giữ làm lịch sử.

> Trên nhánh `gia-huy`, chức năng đổi mật khẩu đã được bổ sung sau các mốc bên dưới. Hợp đồng và phạm vi kiểm thử xem [api-contract.md](api-contract.md) và [han-che-va-viec-can-lam.md](han-che-va-viec-can-lam.md); chưa coi là đã tích hợp `main` hoặc đã thử trên hai thiết bị.

Mốc rà soát: `main` tại `bc8e631`, ngày 20/12/2026, sau PR #14. Trò chuyện, bảng tin, realtime và tệp bảng tin đã được tích hợp ở mốc này; không suy ra đã hoàn thành mọi kiểm thử. Danh sách này là **kế hoạch thực hiện**, không phải cam kết đã hoàn thành. Mỗi bạn chịu trách nhiệm giao diện, xử lý Android, phần API/data liên quan, kiểm thử và giải thích phần mình làm; phối hợp khi chạm mã chung.

**Định hướng mới:** Trang chủ là [bảng tin cộng đồng học tập](bang-tin-cong-dong.md); Trò chuyện là tab riêng. Theo yêu cầu của Gia Huy, **toàn bộ bảng tin là phần của Gia Huy**; không thay đổi nhiệm vụ hiện có của Hải, Nhân hoặc Nam và không yêu cầu họ thực hiện các hạng mục bảng tin.

## Rà soát bổ sung ngày 21/12/2026

Mốc GitHub kiểm tra trước khi đồng bộ bằng `git ls-remote`: `main` là `c0e80b5`; `gia-huy` là `1d6d593`; `hieu-nhan` là `cc6cb88`; `thanh-hai` là `f6dc757`; `thanh-nam` là `c0e80b5`. Hai nhánh `hieu-nhan` và `thanh-hai` là tổ tiên của `main`, lần lượt chậm 27 và 89 commit tại mốc kiểm tra. Nhánh `thanh-nam` cùng mốc `main`. Số commit không đo mức đóng góp hay chứng minh một chức năng đã hoàn thành; các bạn cần đồng bộ `main` vào nhánh của mình trước khi tiếp tục, giữ lại công việc chưa lưu nếu có.

- **Gia Huy:** code danh bạ, DIRECT, màn hình hội thoại và bảng tin có trong dự án. Kiểm thử hai Android sau sửa đã ghi nhận hai chiều qua log; thao tác chọn/mở TXT và PDF bảng tin có ảnh. Còn kiểm thử người thứ ba, nhiều trang, đổi tài khoản, mất mạng/reconnect theo từng luồng và các loại tệp chưa được xác nhận riêng. Sửa GET đọc chat bị ngắt có kiểm thử tại `28032ce`; đã được đưa lên GitHub trong lần đồng bộ dưới đây.
- **Hiếu Nhân:** chat văn bản và realtime đã có; mốc đã đọc, số chưa đọc và outbox bền vững vẫn là hạng mục cần thiết kế, thống nhất hợp đồng và kiểm thử, không suy ra đã có từ trạng thái nhánh.
- **Thanh Hải:** xác thực, hồ sơ và phiên đã có; đổi mật khẩu, kiểm thử phiên hết hạn, đổi tài khoản và bảo đảm không lộ dữ liệu giữa tài khoản còn phải rà theo kế hoạch bên dưới.
- **Thành Nam:** nhóm và trợ lý đã có; cần thử tiếp quyền nhóm, tình huống hai thiết bị và các luồng trợ lý. Phản hồi mock không phải bằng chứng gọi dịch vụ AI thật.

Sau đồng bộ ngày 21/12/2026, `main` và `gia-huy` trên GitHub đã cùng mốc `52c9dfd`, bao gồm các cập nhật chat, tài liệu và giao diện ngang tại `09e6257`. Những nhánh khác giữ nguyên và cần thành viên tự đồng bộ; cần kiểm tra lại mốc mới nếu tiếp tục làm việc.

Tại checkout có `28032ce`, `npm.cmd test` backend đã chạy ngày 21/12/2026: **78/78 đạt**. Android `testDebugUnitTest`, `lintDebug`, `assembleDebug` đã hoàn thành thành công tại cùng mốc; kết quả không thay thế kiểm thử tích hợp thiết bị hoặc xác nhận các chức năng còn thiếu trong rubric. Tệp ảnh/PDF hiện thuộc **bảng tin**, không phải multimedia/tệp trong chat. Đã quan sát màn đăng nhập trên máy ảo API 30 khi xoay ngang: trước sửa banner chiếm nhiều diện tích; sau sửa tại `09e6257` ảnh trang trí được ẩn riêng ở hướng ngang và ô số điện thoại hiện ngay, ảnh ở hướng dọc được giữ. Gradle testDebugUnitTest, lintDebug và assembleDebug thành công. Kiểm thử tiếp trên API 30 phát hiện số điện thoại trong form đăng nhập bị xóa khi xoay. Bản sửa `11c9bd7` giữ tạm số và tên đăng ký trong ViewModel qua thay đổi cấu hình; máy ảo đã xác nhận số thử được giữ sau xoay ngang, tên thử được giữ khi quay lại hướng dọc, mật khẩu được xóa. Chỉ lưu trong bộ nhớ của ViewModel khi đổi cấu hình, không lưu mật khẩu hoặc cam kết khôi phục sau khi tiến trình bị hủy. Chưa kiểm tra gửi đăng nhập sau xoay hoặc các màn khác. Cần kiểm thử xoay cho các luồng còn lại, gửi multimedia/file trong chat và chuẩn bị APK, ảnh, báo cáo, mã nguồn có `.git` theo rubric trước khi nộp.

## Hiện trạng và thứ tự ưu tiên

| Mức | Mục tiêu | Trạng thái ở mốc rà soát |
| --- | --- | --- |
| P0 | Tài khoản, danh bạ, DIRECT, chat chữ, nhóm | Đã có code trên main; cần thử xuyên suốt bằng hai thiết bị Android |
| P0 | Trang Trò chuyện: tin gần nhất, tìm tên, mở danh bạ | Đã vào `main` qua PR #13; tiếp tục thử nhiều trang, đổi tài khoản và hai thiết bị. |
| P1 | Số chưa đọc / mốc đã đọc | Chưa có; cần thống nhất hợp đồng và migration chung trước khi triển khai |
| P1 | Đổi mật khẩu, gửi tin lỗi bền vững | Chưa có; tránh nhầm bản nháp trong ViewModel với outbox |
| P2 | Ảnh/tệp bảng tin, AI thật, thông báo nền | Ảnh/PDF/TXT bảng tin và cập nhật khi app mở đã vào `main` qua PR #14; AI thật và thông báo nền chưa kiểm chứng/triển khai. |

## 1. Hải — Tài khoản, hồ sơ và an toàn phiên

1. **Đổi mật khẩu:** làm màn nhập mật khẩu hiện tại, mật khẩu mới và xác nhận; API xác minh mật khẩu cũ, kiểm tra độ dài, thay hash an toàn, giới hạn thử sai và xác định việc thu hồi các phiên khác. Không log/commit mật khẩu; test sai mật khẩu cũ, đăng nhập bằng mật khẩu cũ/mới, hai phiên và restart. Phối hợp Nam/Huy khi thay hợp đồng Account.
2. **Hồ sơ:** rà luồng đổi tên, validate rỗng/quá dài, lưu và hiển thị tên sau restart; đồng bộ tên mới ở danh bạ/nhóm. Ảnh đại diện và đổi số chỉ làm sau khi thống nhất lưu tệp/xác minh số; không trình bày là đã hỗ trợ.
3. **Phiên:** thử logout, token hết hạn/thu hồi khi đang tải, hai tài khoản đổi liên tiếp, xoay màn hình và lỗi mạng. Giữ hình đăng nhập và điều hướng chung; test không lộ dữ liệu tài khoản trước.
4. **Bàn giao:** mô tả API, kết quả test, hạn chế khôi phục mật khẩu/OTP, ảnh màn hình và cách chạy PR. Quên mật khẩu cần kênh xác minh thực sự; không tạo nút giả hoặc bypass xác minh.

## 2. Huy — Trang hội thoại, danh bạ và tích hợp

1. **Trang Trò chuyện:** hoàn thiện tên, tin văn bản và thời gian gần nhất, sắp xếp mới trước sau khi tải đủ trang UUID, tìm tên không dấu, nút tới danh bạ; kiểm tra rỗng, offline, nhiều trang, đổi tên và đổi tài khoản. Phối hợp Nhân review hợp đồng `/api/chat` và realtime.
2. **Danh bạ/DIRECT:** thử tìm/thêm/xóa liên hệ, mở lại cùng DIRECT hai chiều, giữ lịch sử khi xóa liên hệ; không lộ cache tài khoản khác. Kiểm tra làm mới khi quay lại và lúc server không kết nối.
3. **Tích hợp và demo:** cùng Nhân thử hai thiết bị Android trên một backend thử, xác nhận gửi nhận/reconnect và người thứ ba bị từ chối. Duy trì công cụ database demo; mỗi máy dùng bộ mẫu riêng hoặc cùng server thử, Git không đồng bộ dữ liệu sống.
4. **Phối hợp số chưa đọc:** thiết kế hàng hiển thị, rỗng/loading và accessibility, test danh sách nhiều phòng; giao diện chỉ hiện số thật do API cung cấp, không suy từ số tin đang tải.

## 3. Nhân — Chat, đồng bộ và trạng thái đọc

1. **Chưa đọc:** đề xuất schema duy nhất lưu mốc đã đọc theo `(conversationId, userId)` gắn membership, có migration/backup, API xác thực và giao dịch tiến mốc chỉ tăng. Chỉ đánh dấu đến tin thực sự đã tải/hiển thị; không tính tin do chính người dùng gửi. Làm rõ thành viên mới, bị xóa/thêm lại, hai thiết bị cùng tài khoản, tin đến trong lúc đang mở và thời điểm offline/reconnect. Test phân quyền, đồng thời, lặp request, rollback và restart. Phối hợp Huy cho UI, Nam cho nhóm và Hải cho phiên. **Không tạo số giả, không gắn nhãn “đã đọc” khi chưa có hợp đồng và kiểm thử.**
2. **Tin chờ gửi:** thiết kế Room outbox phân vùng tài khoản/hội thoại, ID gửi lại ổn định, WorkManager và trạng thái lỗi; kiểm thử mất mạng, tắt app, đổi tài khoản, gửi lại không trùng và thu hồi quyền.
3. **Chat:** kiểm tra phân trang, cuộn, bàn phím, xoay, sự kiện realtime, rời nhóm và mất kết nối. Phối hợp Nam thiết kế gửi ảnh/tệp sau khi thống nhất lưu trữ và quyền; chưa có hạ tầng tệp thì không dựng nút giả.
4. **Bàn giao:** cập nhật API, schema, migration, test, ví dụ request/response và giới hạn của từng trạng thái gửi/đọc.

## 4. Nam — Nhóm học, AI và đồng bộ chung

1. **Nhóm:** kiểm thử tạo/đổi tên, thêm/xóa thành viên, quyền admin, thành viên bị xóa và vào lại, hai thiết bị, điều hướng sang chat. Phối hợp Nhân về quyền và mốc đọc, Huy về hiển thị trên trang chủ.
2. **Trợ lý AI:** rà ba chế độ, lịch sử theo tài khoản, thử lại, hủy, lỗi/time-out và mock. Muốn dùng nhà cung cấp thật phải có cấu hình server, người phụ trách chấp nhận chi phí và ghi bằng chứng thật; không đưa API key xuống Android/Git, không giả vờ mock là kết quả thật.
3. **Dữ liệu và tích hợp:** cùng Nhân thiết kế migration/backup cho trạng thái đọc, test SQLite cũ và mới, khóa ngoại, rollback; duy trì Groups/AI khi thay API hay event. Phối hợp Huy kiểm tra bộ dữ liệu demo sau thay đổi schema.
4. **Bàn giao:** hướng dẫn chạy backend một tiến trình, mạng emulator, cấu hình mock, ghi rõ chức năng đã chạy thật/chưa chạy.

## 5. Thực hiện và tiêu chí chung

1. Mỗi bạn lưu việc đang làm, `git fetch origin`, `git merge origin/main` trên nhánh cá nhân. Đọc `AGENTS.md`, quy ước giao diện và [quy ước dữ liệu](quy-uoc-co-so-du-lieu.md); cập nhật hợp đồng trước hoặc cùng PR khi đổi API/schema. Không tạo nhánh dư, force-push hay ghi đè công việc người khác.
2. Chia PR theo một mục tiêu có thể kiểm thử, ghi tác giả thực tế, convention `[dd/mm/yyyy] - Author - Action - Description`. Ghi kiểm thử đã chạy, giới hạn và phần phụ thuộc; dữ liệu thật, token, file SQLite và mật khẩu không commit.
3. Cùng nhau chạy `npm.cmd test`, `gradlew.bat testDebugUnitTest lintDebug assembleDebug`, kiểm thử hai Android kết nối cùng server thử, đăng nhập/đổi tài khoản, DIRECT, nhóm, quyền, mất mạng và restart. Không coi máy ảo + client HTTP là hai Android.
4. Trước báo cáo, cả nhóm rà rubric, xác nhận phân công và ảnh minh chứng theo kết quả thật; nêu phần chưa làm. Những tài liệu có mốc cũ chỉ là lịch sử, không dùng để khẳng định trạng thái hiện tại.
# Cập nhật tệp chat 22/12/2026

Gia Huy hỗ trợ triển khai tệp chat vốn thuộc phần tích hợp cùng Nhân và Nam: chọn PNG, JPEG, WebP, PDF, TXT tối đa 4 MiB; gửi, tải và mở qua ứng dụng phù hợp; máy chủ kiểm tra thành viên, lưu trong SQLite, báo sự kiện sau khi lưu. Danh sách hội thoại hiển thị tên tệp khi tin mới nhất là tệp. Kiểm thử tự động và kiểm thử thiết bị cần được ghi riêng; mã nguồn không chứng minh đã thử mọi máy hay định dạng. Chưa có hàng đợi bền vững, trạng thái đọc, đổi mật khẩu, audio trong chat hoặc AI thật đã kiểm chứng. Lịch sử phân công ban đầu bên dưới được giữ để phản ánh công việc từng người, không coi việc hỗ trợ là đóng góp cá nhân của người khác.
