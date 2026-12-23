# Gọi thoại cá nhân và nhóm

Trạng thái: **đã kiểm tra luồng demo trên Android API 30**, gồm gọi 2 và 4 máy ảo, lời mời nhận/từ chối, quyền micro và nút loa. RTP hai chiều đã được ghi nhận; chưa xác nhận lời nói nghe rõ bằng tai hoặc mạng khác nhau. Người phụ trách: Gia Huy.

## Phạm vi

- Gọi thoại qua Internet trong hội thoại riêng và hội thoại nhóm; không phải cuộc gọi qua mạng điện thoại thông thường, chưa hỗ trợ video.
- Một cuộc gọi có tối đa **4 người cùng lúc**, gồm người khởi tạo. Chỉ thành viên hiện tại của hội thoại được tham gia. Mỗi tài khoản tham gia tối đa một cuộc gọi tại một thời điểm.
- Cho phép tham gia, từ chối, rời cuộc gọi, tắt/bật micro, bật/tắt loa và xem trạng thái kết nối. Xử lý người dùng từ chối cấp quyền micro, mất mạng, cuộc gọi đầy và bị xóa khỏi nhóm.
- Giới hạn khả dụng lúc đầu: ứng dụng đang mở và có kết nối; gọi nền, đánh thức ứng dụng và thông báo cuộc gọi nhỡ chưa nằm trong phạm vi ban đầu. Không khẳng định mã hóa đầu cuối hay ghi âm cuộc gọi.

## Cách thực hiện

Android dùng WebRTC để truyền âm thanh; mỗi cặp thiết bị thiết lập một kết nối. Với bốn người, mỗi thiết bị có tối đa ba kết nối. Server Node.js xử lý trạng thái tham gia và chuyển tín hiệu thiết lập, không đưa luồng âm thanh vào SQLite. Server xác thực lại phiên, kiểm tra tư cách thành viên và giới hạn tín hiệu trước khi chuyển; không gửi tín hiệu cho người ngoài cuộc gọi.

WebRTC cần trao đổi mô tả kết nối và thông tin mạng qua kênh tín hiệu. Máy chủ STUN/TURN là cấu hình riêng cho môi trường chạy; TURN có thể cần khi kết nối trực tiếp thất bại. Không đưa mật khẩu TURN hoặc khóa vào Git. Kênh tín hiệu cuộc gọi được tách riêng khỏi WebSocket thông báo một chiều hiện có. Tham khảo [WebRTC peer connections](https://webrtc.org/getting-started/peer-connections) và [thư viện WebRTC cho Android](https://github.com/webrtc-sdk/android).

## Tiến độ theo bằng chứng

- `backend/services/call-registry.js` quản lý người tham gia trong bộ nhớ, giới hạn bốn người, kiểm tra thành viên, thời hạn và trạng thái bận. Kênh tín hiệu kiểm tra tư cách thành viên qua SQLite; trạng thái cuộc gọi không được lưu bền vững.
- Kiểm thử backend bao phủ giới hạn, phân quyền, thoát, hết hạn, xóa thành viên và tín hiệu. Kiểm thử Android đã xác nhận nhận/từ chối lời mời, xin quyền micro, chuyển tuyến loa và trao đổi RTP.
- Còn thiếu xác nhận lời nói nghe rõ bằng thiết bị âm thanh, mạng khác nhau, TURN, người thứ năm và cuộc gọi khi ứng dụng bị đưa nền hoặc bị kết thúc. Không xem thống kê RTP là bằng chứng âm thanh nghe được.
- Trạng thái trong bộ nhớ mất khi backend khởi động lại và không chia sẻ giữa nhiều tiến trình; do đó cần thông báo ngắt cuộc gọi và chỉ dùng khi chạy một backend trong bản demo. Cần thiết kế lại trước khi triển khai nhiều máy chủ.

## Hợp đồng tín hiệu đang phát triển

Server có WebSocket `GET /api/call-signal` riêng với header `Authorization: Bearer <token>`. Một tài khoản chỉ có một kết nối tín hiệu; kết nối thứ hai nhận HTTP 409. Khi người đầu tiên tham gia, server phát `call.invite` qua `/api/realtime` tới các thành viên khác đang trực tuyến; Android xử lý lời mời khi ứng dụng đang mở. Không xem kết nối tín hiệu là cuộc gọi thành công.

Các thông điệp là JSON text, giới hạn frame 32 KiB và 100 thông điệp mỗi 10 giây cho mỗi kết nối:

- Gửi `{"type":"join","conversationId":"<uuid>"}`. Nếu hợp lệ, người gửi nhận `joined` gồm `id`, `conversationId`, `participantIds`, `selfId`; người tham gia cũ nhận `peer.joined` gồm `userId`, `callId`. Người ngoài nhận `NOT_FOUND`, đủ bốn người nhận `CALL_FULL`, đang trong cuộc gọi khác nhận `USER_BUSY`.
- Gửi `{"type":"signal","to":"<uuid>","kind":"offer|answer|candidate","payload":"<chuỗi>"}`. Server kiểm tra cả hai người còn trong cùng cuộc gọi và còn là thành viên trước khi chuyển dưới dạng `signal` với `from`, `callId`, `kind`, `payload`. Không lưu nội dung tín hiệu; giới hạn payload 24.000 ký tự.
- Gửi `{"type":"leave"}` để rời; người gửi nhận `left`, người còn lại nhận `peer.left`. Mất kết nối, thu hồi phiên hoặc bị xóa khỏi nhóm cũng dọn trạng thái và thông báo cho những người còn quyền. Mã lỗi xác thực phiên bị thu hồi là 4401.
- Server ping định kỳ, không hoạt động nền khi backend ngừng; khi phát triển Android phải xử lý ngắt kết nối và không sử dụng lại cuộc gọi cũ sau khi server khởi động lại.

Đã kiểm thử backend: giới hạn bốn người, người ngoài, chuyển tín hiệu giữa người tham gia, phiên bị thu hồi, xóa thành viên, hai kết nối cùng tài khoản và dữ liệu sai; các kiểm thử realtime cũ vẫn đạt. Các kết quả Android và phần chưa kiểm chứng được ghi bên dưới.

## Android và cấu hình thử nghiệm

- Android đã có nút gọi trong hội thoại, lời mời khi ứng dụng đang mở, xin quyền micro và màn hình bật/tắt micro, bật/tắt loa, rời phòng. Ứng dụng dùng `io.github.webrtc-sdk:android:150.7871.10` và thiết lập kết nối riêng cho từng cặp. Trạng thái phòng và kết nối được phân biệt; phiên gọi kết thúc khi màn hình gọi bị dừng hoặc xoay. Gọi nền và cuộc gọi nhỡ chưa có.
- `GET /api/calls/ice` yêu cầu Bearer hợp lệ, trả cấu hình STUN và TURN nếu máy chủ đã cấu hình, với `Cache-Control: no-store`. Có thể cấu hình biến môi trường `CALL_TURN_URL`, `CALL_TURN_USERNAME`, `CALL_TURN_PASSWORD` cùng lúc; các giá trị thật đặt ngoài Git. Nếu chưa có TURN, ứng dụng dùng STUN và kết nối trực tiếp; một số mạng hoặc máy ảo có thể không kết nối được. Khi triển khai cần HTTPS/WSS, cấu hình TURN an toàn và giới hạn thời hạn thông tin xác thực.
- Khi chấp nhận lời mời, Android gửi `callId` cùng `conversationId`; server từ chối lời mời đã hết hạn thay vì mở lại cuộc gọi. `PEER_UNAVAILABLE` cho biết người nhận tín hiệu đã rời phòng, không bắt buộc ngắt những người còn lại.
- `android/tools/verify-call-two.cjs` dành riêng cho **hai hoặc bốn máy ảo dùng một lần**: script xóa dữ liệu ứng dụng StudyTalk trên các máy được chỉ định, tạo backend và tài khoản tạm, kiểm tra số người, kết nối và số gói âm thanh hai chiều theo thống kê WebRTC. Chạy từ thư mục `android` với các mã `emulator-...` và `--disposable`; không chạy trên máy thật hoặc máy ảo có dữ liệu cần giữ. Gói tin âm thanh không chứng minh lời nói nghe rõ.

## Kết quả kiểm thử 22/12/2026

- Bộ kiểm thử backend: 90/90 đạt. Android: `assembleDebug`, `assembleDebugAndroidTest`, `lintDebug` và `testDebugUnitTest` đạt.
- Hai máy ảo API 30: kết nối WebRTC và gói RTP âm thanh gửi/nhận đều có. Bốn máy ảo API 30: mỗi máy trao đổi RTP âm thanh với ba máy còn lại.
- Hai máy ảo đã nhận lời mời gọi, chấp nhận thì cùng vào màn hình gọi và trao đổi RTP; từ chối thì người gọi tiếp tục ở lại cuộc gọi. Kiểm tra quyền micro cấp và từ chối đều đạt. Nút loa đổi trạng thái tuyến âm thanh rồi khôi phục trạng thái ban đầu.
- Đã thử phát câu thoại tổng hợp qua âm thanh máy chủ vào máy ảo. Phía nhận ghi nhận `totalAudioEnergy=4.07e-8`, `audioLevel=1.22e-4`, `packetsReceived=1026`; mức năng lượng thấp, không đủ xác nhận câu thoại đã được thu hoặc nghe rõ. Kết quả này được xem là **chưa kiểm chứng tiếng nói thực tế**.
- Một lượt kiểm thử lời mời trước đó gặp hộp thoại `System UI isn't responding` trên máy ảo. Sau khi khởi động lại cặp máy, lời mời nhận và từ chối đều đạt. Chưa thử mạng khác nhau, TURN, người thứ năm, xoay màn hình hoặc ứng dụng chạy nền.

## Camera trong cuộc gọi

Mỗi người có thể bật hoặc tắt camera riêng ngay trong phòng gọi cá nhân hoặc nhóm; camera mặc định tắt và chỉ được bật sau khi người dùng chọn và cấp quyền. Hình hiển thị tối đa một ô của mình và ba ô của người còn lại. Màn hình gọi vẫn hoạt động ở chế độ phía trước; đóng màn hình kết thúc cuộc gọi và giải phóng camera. Nút điện thoại trong màn hình hội thoại mở phòng gọi; để gọi video, mỗi người chọn **Bật camera** sau khi tham gia.

Đã thử trên hai máy ảo API 30: hai người cùng tham gia, cấp quyền camera và nhận khung hình từ camera mô phỏng; tắt camera ở một phía thì hình phía còn lại chuyển đen sau vài giây. Chưa nghiệm thu video bốn thiết bị, camera trên thiết bị thật, âm thanh nghe nói thực tế hoặc TURN qua mạng khác nhau.
