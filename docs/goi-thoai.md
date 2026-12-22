# Gọi thoại cá nhân và nhóm

Trạng thái: **đang kiểm thử**, đã trao đổi gói âm thanh WebRTC giữa 2 và 4 máy ảo; chưa xác nhận lời nói nghe rõ hoặc mạng khác nhau. Người phụ trách: Gia Huy; tránh thay đổi giao diện đang được thành viên khác phát triển khi chưa phối hợp.

## Phạm vi

- Gọi thoại qua Internet trong hội thoại riêng và hội thoại nhóm; không phải cuộc gọi qua mạng điện thoại thông thường, chưa hỗ trợ video.
- Một cuộc gọi có tối đa **4 người cùng lúc**, gồm người khởi tạo. Chỉ thành viên hiện tại của hội thoại được tham gia. Mỗi tài khoản tham gia tối đa một cuộc gọi tại một thời điểm.
- Cho phép tham gia, từ chối, rời cuộc gọi, tắt/bật micro, bật/tắt loa và xem trạng thái kết nối. Xử lý người dùng từ chối cấp quyền micro, mất mạng, cuộc gọi đầy và bị xóa khỏi nhóm.
- Giới hạn khả dụng lúc đầu: ứng dụng đang mở và có kết nối; gọi nền, đánh thức ứng dụng và thông báo cuộc gọi nhỡ chưa nằm trong phạm vi ban đầu. Không khẳng định mã hóa đầu cuối hay ghi âm cuộc gọi.

## Cách thực hiện

Android dùng WebRTC để truyền âm thanh; mỗi cặp thiết bị thiết lập một kết nối. Với bốn người, mỗi thiết bị có tối đa ba kết nối. Server Node.js xử lý trạng thái tham gia và chuyển tín hiệu thiết lập, không đưa luồng âm thanh vào SQLite. Server cần xác thực lại phiên, kiểm tra tư cách thành viên và giới hạn tín hiệu trước khi chuyển; không gửi tín hiệu cho người ngoài cuộc gọi.

WebRTC cần trao đổi mô tả kết nối và thông tin mạng qua kênh tín hiệu. Máy chủ STUN/TURN là cấu hình riêng cho môi trường chạy; TURN có thể cần khi kết nối trực tiếp thất bại. Không đưa mật khẩu TURN hoặc khóa vào Git. Máy chủ hiện có WebSocket chỉ nhận thông báo một chiều, vì vậy không được thay đổi ngầm hợp đồng cũ; cần thiết kế kênh tín hiệu riêng, kiểm thử quyền và tương thích trước khi nối Android. Tham khảo [WebRTC peer connections](https://webrtc.org/getting-started/peer-connections) và [thư viện WebRTC cho Android](https://github.com/webrtc-sdk/android).

## Tiến độ theo bằng chứng

- Đã có lớp thử nghiệm `backend/services/call-registry.js` quản lý người tham gia trong bộ nhớ, có giới hạn 4, kiểm tra thành viên do bên gọi cung cấp, hết hạn và kiểm tra bận. Kênh tín hiệu đã dùng kiểm tra thành viên từ SQLite; lớp quản lý trạng thái cuộc gọi vẫn chỉ lưu trong bộ nhớ.
- Các kiểm thử `backend/tests/call-registry.test.js` xác minh giới hạn, quyền, thoát, hết hạn và người bị xóa. Không dùng kết quả này để khẳng định truyền âm thanh hoạt động.
- Cần kiểm thử đầy đủ trên nhiều máy, kiểm tra thực tế âm thanh, mạng khác nhau, quyền micro và phối hợp giao diện với nhóm.
- Cần kiểm thử: gọi riêng hai thiết bị có âm thanh hai chiều; gọi nhóm bốn thiết bị; từ chối người thứ năm; người ngoài nhóm; thu hồi phiên và xóa thành viên; bận, thoát, ngắt mạng, từ chối micro, mạng khác nhau và kết thúc ứng dụng. Chỉ cập nhật báo cáo là đã làm sau khi có bằng chứng thực tế.
- Trạng thái trong bộ nhớ mất khi backend khởi động lại và không chia sẻ giữa nhiều tiến trình; do đó cần thông báo ngắt cuộc gọi và chỉ dùng khi chạy một backend trong bản demo. Cần thiết kế lại trước khi triển khai nhiều máy chủ.

## Hợp đồng tín hiệu đang phát triển

Server có WebSocket `GET /api/call-signal` riêng với header `Authorization: Bearer <token>`. Một tài khoản chỉ có một kết nối tín hiệu; kết nối thứ hai nhận HTTP 409. Khi người đầu tiên tham gia, server phát `call.invite` qua `/api/realtime` tới các thành viên khác đang trực tuyến; Android xử lý lời mời khi ứng dụng đang mở. Không xem kết nối tín hiệu là cuộc gọi thành công.

Các thông điệp là JSON text, giới hạn frame 32 KiB và 100 thông điệp mỗi 10 giây cho mỗi kết nối:

- Gửi `{"type":"join","conversationId":"<uuid>"}`. Nếu hợp lệ, người gửi nhận `joined` gồm `id`, `conversationId`, `participantIds`, `selfId`; người tham gia cũ nhận `peer.joined` gồm `userId`, `callId`. Người ngoài nhận `NOT_FOUND`, đủ bốn người nhận `CALL_FULL`, đang trong cuộc gọi khác nhận `USER_BUSY`.
- Gửi `{"type":"signal","to":"<uuid>","kind":"offer|answer|candidate","payload":"<chuỗi>"}`. Server kiểm tra cả hai người còn trong cùng cuộc gọi và còn là thành viên trước khi chuyển dưới dạng `signal` với `from`, `callId`, `kind`, `payload`. Không lưu nội dung tín hiệu; giới hạn payload 24.000 ký tự.
- Gửi `{"type":"leave"}` để rời; người gửi nhận `left`, người còn lại nhận `peer.left`. Mất kết nối, thu hồi phiên hoặc bị xóa khỏi nhóm cũng dọn trạng thái và thông báo cho những người còn quyền. Mã lỗi xác thực phiên bị thu hồi là 4401.
- Server ping định kỳ, không hoạt động nền khi backend ngừng; khi phát triển Android phải xử lý ngắt kết nối và không sử dụng lại cuộc gọi cũ sau khi server khởi động lại.

Đã kiểm thử backend: giới hạn bốn người, người ngoài, chuyển tín hiệu giữa người tham gia, phiên bị thu hồi, xóa thành viên, hai kết nối cùng tài khoản và dữ liệu sai; các kiểm thử realtime cũ vẫn đạt. Đã kiểm thử gói âm thanh giữa các máy ảo như phần kết quả bên dưới; chưa kiểm thử lời nói nghe được hoặc TURN.

## Android và cấu hình thử nghiệm

- Android đã có nút gọi trong hội thoại, lời mời khi ứng dụng đang mở, xin quyền micro và màn hình bật/tắt micro, bật/tắt loa, rời phòng. Ứng dụng dùng `io.github.webrtc-sdk:android:150.7871.10` và thiết lập kết nối riêng cho từng cặp. Trạng thái phòng và kết nối được phân biệt; phiên gọi kết thúc khi màn hình gọi bị dừng hoặc xoay. Gọi nền và cuộc gọi nhỡ chưa có.
- `GET /api/calls/ice` yêu cầu Bearer hợp lệ, trả cấu hình STUN và TURN nếu máy chủ đã cấu hình, với `Cache-Control: no-store`. Có thể cấu hình biến môi trường `CALL_TURN_URL`, `CALL_TURN_USERNAME`, `CALL_TURN_PASSWORD` cùng lúc; các giá trị thật đặt ngoài Git. Nếu chưa có TURN, ứng dụng dùng STUN và kết nối trực tiếp; một số mạng hoặc máy ảo có thể không kết nối được. Khi triển khai cần HTTPS/WSS, cấu hình TURN an toàn và giới hạn thời hạn thông tin xác thực.
- Khi chấp nhận lời mời, Android gửi `callId` cùng `conversationId`; server từ chối lời mời đã hết hạn thay vì mở lại cuộc gọi. `PEER_UNAVAILABLE` cho biết người nhận tín hiệu đã rời phòng, không bắt buộc ngắt những người còn lại.
- `android/tools/verify-call-two.cjs` dành riêng cho **hai hoặc bốn máy ảo dùng một lần**: script xóa dữ liệu ứng dụng StudyTalk trên các máy được chỉ định, tạo backend và tài khoản tạm, kiểm tra số người, kết nối và số gói âm thanh hai chiều theo thống kê WebRTC. Chạy từ thư mục `android` với các mã `emulator-...` và `--disposable`; không chạy trên máy thật hoặc máy ảo có dữ liệu cần giữ. Gói tin âm thanh không chứng minh lời nói nghe rõ.

## Kết quả kiểm thử 22/12/2026

- Bộ kiểm thử backend: 90/90 đạt. Android: assembleDebug, assembleDebugAndroidTest, lintDebug và testDebugUnitTest đạt; chưa bao gồm kiểm thử trên điện thoại thật.
- Hai máy ảo API 30: kiểm thử tự động với tài khoản và backend tạm đã ghi nhận kết nối WebRTC, mỗi máy có gói RTP âm thanh gửi và nhận. Không xác minh lời nói hay chất lượng nghe.
- Bốn máy ảo API 30: kiểm thử tự động với nhóm và backend tạm đã ghi nhận cả bốn máy trao đổi gói RTP âm thanh với từng máy còn lại. Không xác minh lời nói hay chất lượng nghe; quyền micro được cấp sẵn cho bài thử.
- Kịch bản khởi tạo màn gọi trực tiếp để kiểm tra truyền thông, chưa kiểm thử thao tác bấm nút gọi, nhận/từ chối lời mời, từ chối quyền micro, bật loa, xoay màn hình, mất mạng hoặc TURN trên các máy ảo. Các điểm đó vẫn cần kiểm tra thực tế trước khi coi tính năng hoàn thiện.
