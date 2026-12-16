# Hợp đồng API StudyTalk

**Đã triển khai trong bản thử nghiệm.** [Account của Hải](account-hai.md) cung cấp đăng ký, đăng nhập, hồ sơ và đăng xuất. [Groups REST](groups/api-3.3.md), [tra cứu thành viên](groups/groups-4.1.md), [đồng bộ WebSocket](groups/realtime-4.2.md) và [trợ lý học tập](ai/assistant-6.md) dùng chung phiên Account trên [một server tích hợp](../backend/README.md).

**Chờ nhóm thống nhất.** [Chat và Outbox](#điểm-nối-groups-với-chat-và-outbox) mới là đề xuất phối hợp. Chưa có API gửi hoặc đọc tin nhắn.

## Phiên trên Android · cập nhật 8.4

HTTP 401 của API cần phiên, HTTP 401 khi nâng cấp WebSocket hoặc mã đóng 4401 khóa ngay Groups và AI. Android dừng socket và gọi `GET /api/account/me`. Nếu không kết nối được, khóa vẫn có hiệu lực sau khi xoay màn hình hoặc mở lại. Người dùng có thể thử lại từ Tài khoản. Phản hồi hợp lệ từ server hoặc đăng nhập thành công mở lại quyền. Nếu chính Account trả 401 cho phiên, ứng dụng bỏ token. HTTP 403 của một thao tác nhóm không thu hồi phiên. Khi chỉ mất mạng, Room vẫn cho đọc cache theo tài khoản nếu JWT cục bộ còn hạn và chưa bị từ chối.

## Sự kiện WebSocket v1 của Groups

Nguyễn Thành Nam phụ trách phần đồng bộ nhóm. Client mở `GET /api/realtime` với WebSocket Upgrade và header `Authorization: Bearer <JWT>` trên cùng host với REST. Dùng WSS khi triển khai. Đường dẫn phải khớp hoàn toàn, không có query. Thiếu hoặc sai phiên trả HTTP 401, đường dẫn khác trả 404 khi upgrade, lỗi xác thực do hệ thống trả 503. Phiên hết hạn hoặc bị thu hồi sau khi mở có mã đóng 4401. Phiên hợp lệ vẫn dùng được khi mất quyền một nhóm.

Server chỉ gửi thông báo dạng JSON text. Ping/pong dùng frame chuẩn. Client gửi dữ liệu ứng dụng sẽ bị đóng với mã 1008. Ví dụ thông báo cho một thành viên còn quyền

```json
{"version":1,"type":"group.renamed","conversationId":"9d09aa82-e04d-4a12-b66d-d0ba56a7fb09"}
```

| `type` | Người nhận sau COMMIT | Hành động Android |
| --- | --- | --- |
| `group.created` | ADMIN và thành viên được tạo cùng nhóm | Đọc chi tiết và toàn bộ trang thành viên, upsert vào Room |
| `group.renamed` | Thành viên hiện tại | Cập nhật qua cùng REST |
| `group.member_added` | Thành viên hiện tại, gồm người mới | Đọc lại qua REST, dòng nhóm xuất hiện trong danh sách của người mới |
| `group.member_removed` | Thành viên còn lại | Đọc lại qua REST để cập nhật số lượng và danh sách |
| `group.invalidated` | Chỉ tài khoản vừa bị xóa | Xóa cache theo tài khoản và UUID nhóm, đọc lại danh sách của mình |

Cả năm sự kiện chỉ có ba trường trên. UUID viết thường. Người bị xóa chỉ nhận ID nhóm đã biết để vô hiệu hóa cache. Không gửi tên, số điện thoại, nội dung chat, mã người thao tác, vai trò hoặc JWT. Mỗi kết nối được kiểm tra độc lập. Không phát khi rollback, khi lặp lại một thao tác không làm đổi dữ liệu hoặc khi phát lại cùng khóa tạo nhóm.

Sự kiện có thể bị bỏ lỡ hoặc đến sau một thay đổi khác. REST quyết định dữ liệu và quyền hiện tại. Khi mở lại socket, client lấy đủ các trang danh sách rồi đồng bộ các danh sách thành viên đã lưu. Chưa có lịch sử sự kiện, ACK hoặc bảo đảm giao đúng một lần. Bỏ qua phiên bản, loại sự kiện hoặc UUID không nhận diện được. Dành tiền tố `chat.` cho đề xuất sau này của Hiếu Nhân. Chưa có sự kiện Chat.

## Trợ lý học tập · đề xuất 6 của Nguyễn Thành Nam

[Mã tích hợp và kiểm thử](ai/assistant-6.md) dùng cùng host, header `Authorization: Bearer <JWT>`, xác định chủ sở hữu từ Account. Không nhận userId. Không dùng WebSocket để phát câu hỏi hoặc câu trả lời.

| Request | Dữ liệu và hành vi |
| --- | --- |
| `GET /api/ai/history` | 200 trả `source` hiện tại (disabled, mock, openai), `items` từ mới tới cũ và `nextCursor`. Tối đa 20 cặp. Truyền `?before=<nextCursor>` để xem trang cũ hơn, dừng ở null. |
| `POST /api/ai/questions` | JSON gồm requestId UUID chữ thường, mode thuộc explain, summarize hoặc quiz và question dài 1–4.000 mã Unicode. Android gửi `X-AI-Source` theo nguồn lấy từ lịch sử và hiển thị cho người dùng. Server chỉ chuyển văn bản người dùng nhập và chỉ dẫn cố định đến provider. |
| `DELETE /api/ai/history` | Không có body hoặc query. Sau xác nhận, xóa mọi trang của tài khoản hiện tại, hủy yêu cầu đang chờ của tài khoản đó và trả 204. |

Ví dụ request và phản hồi **mô phỏng**. POST thành công trả 201 và một bản ghi. Mỗi phần tử items có cùng định dạng. createdAt tính theo mili giây Unix.

```json
{"requestId":"ce250d5b-cd23-49dd-9c29-cbc73b438286","mode":"explain","question":"Vì sao có ngày và đêm?"}
```

```json
{"id":1,"mode":"explain","question":"Vì sao có ngày và đêm?","answer":"[MOCK] Minh họa cách giải thích. Nêu khái niệm, sau đó dùng một ví dụ ngắn để kiểm tra cách hiểu.","source":"mock","createdAt":1797100000000}
```

Khi nguồn là OpenAI, mọi lượt gửi kể cả thử lại đều yêu cầu `X-AI-Source: openai`. Thiếu, rỗng hoặc sai nguồn trả 409 `AI_SOURCE_CHANGED` trước khi gọi provider hay tính hạn mức. Tải lại lịch sử để xem nguồn rồi quyết định có gửi tiếp. Với mock, dùng `X-AI-Source: mock`. Mock vẫn nhận client cũ không gửi header.

Khi nguồn đã khớp, gửi lại cùng requestId, tài khoản và nội dung đã lưu trả 200. Tái sử dụng khóa với nội dung khác trả 409. Khóa đi cùng bản ghi, hết hiệu lực khi lịch sử bị xóa. Chưa bảo đảm nhà cung cấp chỉ tính phí một lần nếu phản hồi bị mất trước khi lưu.

Lỗi trả dạng `{"error":{"code":"AI_TIMEOUT"}}`. 400 cho dữ liệu sai, 401 khi JWT hoặc phiên không hợp lệ, 409 khi đang bận, bị hủy hoặc xung đột, 413 khi body vượt 32 KiB, 429 khi quá 5 yêu cầu sinh câu trả lời trong 60 giây trên mỗi tài khoản (có Retry-After). 502 khi nhà cung cấp lỗi hoặc câu trả lời không hợp lệ, 503 khi tắt AI hoặc dịch vụ không khả dụng, 504 khi quá 20 giây. Giới hạn trả lời 8.000 mã Unicode. Chỉ lưu cặp hoàn chỉnh.

## Xử lý phiên và nguồn AI ở giai đoạn 9

Giai đoạn 9 giữ nguyên endpoint và cấu trúc dữ liệu. Với Groups và AI, server xác thực trước khi đọc yêu cầu và kiểm tra lại phiên sau khi nhận JSON hợp lệ. Nếu phiên hết hiệu lực trong lúc đọc, server trả 401 trước khi thực hiện nghiệp vụ. Nếu nhà cung cấp báo lỗi sau khi tài khoản đã đăng xuất, server ưu tiên 401 để ứng dụng khóa màn hình. Trong Groups, chuyển màn hình không làm mất phản hồi 401 của phiên hiện tại. Phản hồi từ phiên đã kết thúc không được khóa lần đăng nhập tiếp theo.

Khi nhận 409 `AI_SOURCE_CHANGED` hoặc 503 `AI_DISABLED`, Android giữ bản nháp, bỏ nguồn đã biết và tạm khóa gửi. **Thử lại** chỉ tải lịch sử để đọc nguồn hiện tại. Sau khi thấy nguồn mới, người dùng phải tự bấm **Gửi** nếu muốn tiếp tục. Khi nguồn là `disabled`, người dùng vẫn có thể xem và xóa lịch sử. Lỗi mạng thông thường khi gửi vẫn cho phép thử lại cùng `requestId`.

## Các hợp đồng còn thiếu

Trên `thanh-nam`, Account, Groups và trợ lý đã dùng chung server. Contacts đang dùng [danh bạ và hội thoại mẫu](danh-ba-gia-huy.md). Chưa có API danh bạ, tạo hội thoại riêng, lịch sử Chat, gửi tin hay tải tệp. Tra cứu của Groups chỉ dành cho ADMIN tìm ứng viên bằng số chính xác trong một nhóm cụ thể.

Trước khi code phần phụ thuộc nhau, bổ sung phương thức/đường dẫn, xác thực, request/response mẫu, mã lỗi, giới hạn tệp và kiểm tra quyền. Thống nhất `conversationId`, `userId`, `clientMessageId`, thời gian và trạng thái gửi. Server kiểm tra quyền truy cập cho mỗi hội thoại.

### Điểm nối Groups với Chat và Outbox

Đề xuất ngày 16/12/2026, chờ nhóm thống nhất. Chưa có thay đổi nào về API tin nhắn hay bảng dữ liệu.

| Phần | Mã hiện có | Việc cần thống nhất |
| --- | --- | --- |
| Mở nhóm | [GroupChatContract](../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) chuyển duy nhất `conversationId` dạng chuỗi UUID chuẩn viết thường từ danh sách sang chi tiết nhóm. | Nhân cung cấp đích Chat và cách nhận đối số. Huy và Nam dùng chung điểm mở cho DIRECT và GROUP. Không tìm theo tên, truyền JWT hay dùng ID mẫu của Contacts. |
| Quyền và dữ liệu | Server có `conversations`, `memberships`, `messages` và `attachments` trong [schema](../backend/database/schema.sql). Chưa có API gửi hoặc đọc tin. | Nhân và nhóm chốt kiểu tin, xác nhận của server, thứ tự, phân trang, thời gian và lỗi. Server lấy người gửi từ phiên và kiểm tra quyền ở từng thao tác. Chốt hành vi khi bị xóa khỏi nhóm giữa lúc gửi. |
| Gửi lại | SQLite có ràng buộc duy nhất trên `(conversation_id, sender_id, client_message_id)`. Hiện chưa có Outbox. | Nhân xác nhận cách trả lại cùng bản ghi khi thử lại cùng nội dung, cách báo xung đột nếu đổi nội dung và cách ghép tin đến qua realtime. Nam và Nhân thống nhất bảng Room và migration trước khi viết Worker. |

**Phương án để Nam và Nhân thảo luận.** Mỗi tin mới có thể dùng một `clientMessageId` ổn định qua các lần thử. Hàng đợi Room dự kiến tách theo tài khoản. WorkManager có thể chờ mạng (`NetworkType.CONNECTED`) và tăng thời gian chờ theo cấp số nhân (`BackoffPolicy.EXPONENTIAL`) khi gặp lỗi tạm thời. Nhóm cần chốt cách kiểm tra phiên trước khi gửi và trước khi áp dụng kết quả, dừng khi mất quyền, cùng cách xử lý tin chờ sau đăng xuất hoặc đăng nhập lại. `Idempotency-Key` của tạo nhóm và `requestId` của AI chỉ áp dụng cho chức năng tương ứng.

Kịch bản nghiệm thu sau khi có Chat gồm hai nhóm trùng tên nhưng khác UUID, mất phản hồi sau khi server lưu tin, đổi tài khoản lúc hàng đợi chưa hết và mất quyền khi đang ngoại tuyến. Kết quả mong đợi là mở đúng nhóm, không nhân đôi tin và không gửi bằng phiên của người khác.
