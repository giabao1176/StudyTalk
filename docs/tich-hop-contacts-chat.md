# Tích hợp danh bạ và chat — ghi nhận ngày 18/12/2026

## Trạng thái đã kiểm tra

- `main` tại `64bfb7e`: Account, Groups và trợ lý cá nhân; chưa có Contacts/DIRECT thật hoặc Chat văn bản thật.
- `gia-huy`: tìm, thêm, xóa liên hệ và tạo/lấy hội thoại DIRECT qua backend SQLite, Android dùng Room theo tài khoản. Mở liên hệ hoặc hội thoại đã truyền ID sang `ChatFragment`, nhưng màn này còn là placeholder trên nhánh này.
- `hieu-nhan` tại `f0d8eca`: Chat văn bản, lịch sử và realtime cho hội thoại đã tồn tại; chưa được ghép vào `gia-huy` hoặc `main`. Đọc `docs/chat-hieu-nhan.md` trên nhánh đó để biết hợp đồng và giới hạn.
- `thanh-nam` tại `42becdb`: PR #7 về phiên, điều hướng nhóm và lịch sử AI. Không mặc định coi PR đã merge.

Lần kiểm tra độc lập ngày 18/12: PR #7 tại `42becdb` đạt 49/49 test backend và `testDebugUnitTest lintDebug assembleDebug`; chưa chạy lại kiểm thử giao diện trên thiết bị. GitHub chưa ghi nhận review chính thức tại thời điểm kiểm tra. Khi ghép với `gia-huy` có xung đột trong `README.md`, `backend/server.js` và `docs/api-contract.md`; đặc biệt giữ cả router Contacts/DIRECT và chữ ký router Groups của PR #7.

Đã ghép thử tạm `42becdb` với `gia-huy` tại `830255e` trong worktree tách biệt, kết nối cả router của Nam và Huy: backend có 58 test đạt, 2 test Chat được bỏ qua vì chưa có module Chat; Android `testDebugUnitTest lintDebug assembleDebug` thành công. Lần thử chỉ xử lý code server để kiểm tra, còn hai tài liệu xung đột cần được kết hợp đầy đủ khi merge thật. Chưa kiểm tra trên thiết bị và chưa ghép vào `main`.

Các commit có thể thay đổi; trước khi tích hợp phải `git fetch origin` và kiểm tra lại. Không tự push thẳng main, không force-push hoặc ghi đè nhánh người khác.

## Điểm cần phối hợp khi ghép

1. Review và tích hợp các PR theo trình tự cả nhóm thống nhất. Thử ghép `gia-huy` với `hieu-nhan` tại hai mốc trên cho thấy xung đột trong `README.md`, `backend/server.js` và `docs/api-contract.md`. Giữ nội dung cần thiết của cả hai bên; chạy lại kiểm thử sau khi giải quyết, không chọn nguyên một bên một cách máy móc.
2. Trong `backend/server.js`, giữ cả router danh bạ, DIRECT, tin nhắn và nhóm. Chú ý thứ tự route cụ thể `/api/conversations/direct` và route tin nhắn so với router nhóm; bảo đảm tất cả đều yêu cầu phiên. Kiểm tra thực tế các đường dẫn của cả hai tính năng bằng test.
3. Hai điểm mở DIRECT là `ContactsFragment.showConversation` và click trong `ConversationListDialogFragment`. Cả hai đã mở `ChatFragment` với `GroupChatContract.arguments(conversation.id)`. Sau khi ghép Chat thật, kiểm tra đường quay lại danh bạ và chuyển tab/đổi phiên trên thiết bị. Không dùng mã `sample-*` hoặc coi UUID là bằng chứng quyền: backend vẫn phải kiểm tra `memberships`.
4. Sự kiện đã được Nhân triển khai là `chat.message`; các chỗ ghi `chat.message_created` trong tài liệu cũ chỉ là đề xuất. Kiểm tra client/server dùng cùng tên và không phát nội dung tin qua WebSocket.
5. Kiểm tra hai tài khoản A/B: A tìm và lưu B, mở DIRECT; B thấy đúng hội thoại, hai bên gửi và nhận tin, tải lại lịch sử; C không đọc được; xóa liên hệ không xóa lịch sử. Thử đăng xuất/đổi tài khoản, mất mạng, xoay màn hình và dùng hai thiết bị. Ghi rõ kiểm tra nào thực sự đã chạy.

Ngày 18/12/2026 đã chạy `node tools/verify-contacts.cjs emulator-5858 --disposable` trên `gia-huy`: tìm/thêm liên hệ, mở DIRECT, quay lại và cách ly sau đổi tài khoản đều đạt. Trên bản ghép tạm với `hieu-nhan` `f0d8eca` và bản sửa thử kiểm tra lại phiên sau đọc body của Chat, `--chat` đạt: Alice gửi, đăng xuất; Bob đăng nhập, đọc và gửi lại; Alice đăng nhập lại và đọc câu trả lời. `--realtime` cũng đạt: khi Alice đang mở phòng, Bob gửi qua HTTP từ tiến trình test, và nội dung xuất hiện trên máy ảo không có thao tác làm mới. Đây là một máy ảo API 30 cùng một client HTTP, **không phải hai thiết bị Android đồng thời**. Hai nhánh chưa được ghép chính thức.

Đã thử ghép tạm hai mốc trên ở bản làm việc tách biệt và kết nối các router của hai bên. Kiểm thử `backend/tests/direct-chat.integration.test.js` tạo DIRECT qua Contacts rồi kiểm tra gửi/nhận, từ chối người thứ ba, gửi lại không trùng, xóa liên hệ không xóa lịch sử và giữ tin sau khởi động lại. Test này được bỏ qua trên nhánh chỉ có Contacts; cần chạy lại sau khi ghép Chat thật. Kết quả backend không thay thế thử giao diện hai máy.

### Kiểm tra thu hồi phiên khi nhận nội dung

Khi ghép thử với Chat `f0d8eca`, test mới tái hiện được lỗi: phiên bị thu hồi trong lúc server nhận JSON nhưng API gửi tin vẫn trả `201` và lưu tin. Test kỳ vọng `401` và không lưu tin. Bản gốc của Nhân chưa được sửa bởi thay đổi trong PR của Huy. Các API Contacts và DIRECT của Huy đã được sửa để xác thực lại sau khi đọc JSON.

Trong bản ghép thử, sửa có kiểm chứng cho Chat là truyền `account.authenticate` vào `messageRouter` và đặt `requireUser(authenticate)` **sau** `express.json(...)` trên route gửi tin (vẫn giữ kiểm tra trước khi đọc body). Sau chỉnh sửa thử này, toàn bộ 59 test backend của bản ghép đạt, bao gồm cả test thu hồi phiên. Khi tích hợp thực tế, áp dụng tương thích với `authenticatedJson` của PR #7 nếu PR đó đã được merge, rồi chạy lại toàn bộ test. Chưa áp dụng bản sửa thử vào nhánh `hieu-nhan`.

### Cập nhật danh sách khi nhận tin mới

Rà mã `hieu-nhan` tại `f0d8eca`: `ChatFragment` chỉ gọi `model.load(false)` cho sự kiện `chat.message` khi ID sự kiện bằng `model.id`. Khi đang xem danh sách (ID hiện tại là `null`), điều kiện này bỏ qua tin mới, nên một DIRECT mới có thể không xuất hiện cho đến khi người dùng tự làm mới hoặc socket kết nối lại. Khi tích hợp, cân nhắc tải lại danh sách nếu `model.id == null`, đồng thời vẫn tải phòng đang mở nếu ID khớp. Cần kiểm thử hai tài khoản và kiểm soát tải lặp; nhận định này dựa trên đọc mã, chưa kiểm thử trên thiết bị.
