# Hợp đồng API - bản phác thảo & chuẩn tích hợp 4 nhánh

> Bảng tin cộng đồng và realtime/tệp đã vào `main` qua PR #13 và #14: xem [hợp đồng, kết quả kiểm thử và giới hạn](bang-tin-cong-dong.md). Mọi tài khoản đăng nhập có thể đọc; nội dung AI chỉ chia sẻ khi người dùng chọn và xác nhận.

> **Cập nhật 18/12/2026:** phần Chat dưới đây mô tả đề xuất tại thời điểm soạn, chưa phải mã trên `gia-huy` hoặc `main`. Nhánh `hieu-nhan` đã triển khai Chat văn bản với sự kiện `chat.message`; cần đối chiếu `docs/chat-hieu-nhan.md` trên nhánh đó và [kế hoạch tích hợp](tich-hop-contacts-chat.md) khi ghép. Không tự coi `chat.message` là sự kiện đã triển khai.

> **Đọc bắt buộc cùng [dong-nhat-4-nhanh.md](dong-nhat-4-nhanh.md):** Mọi nhánh trước khi gọi hoặc mở rộng API cần kiểm tra quy tắc đồng bộ phiên, định dạng lỗi HTTP, kiểu thời gian SQLite và cơ chế phân quyền `memberships` chung giữa `DIRECT` và `GROUP`.

Server tài khoản thử nghiệm đã có các endpoint đăng ký, đăng nhập, hồ sơ và đăng xuất; xem [hướng dẫn account](account-hai.md) để biết hợp đồng hiện tại và cách chạy. Bản tích hợp trên `main` dùng lại xác thực và phiên của Hải cho [Groups REST](groups/api-3.3.md), [tra cứu thành viên](groups/groups-4.1.md), [đồng bộ WebSocket](groups/realtime-4.2.md) và [trợ lý học tập](ai/assistant-6.md). Khi chạy toàn bộ, chỉ khởi động **một server tích hợp duy nhất** theo [../backend/README.md](../backend/README.md) (`npm.cmd start`, không chạy riêng `account/server.cjs`). Lưu ý module Account gốc trả `{}` khi lỗi, trong khi các router Express trả `{"error":{"code":"..."}}` — Android phải kiểm tra mã trạng thái HTTP trước khi đọc body.

## Đổi mật khẩu · PR #17

`POST /api/account/password` yêu cầu header `Authorization: Bearer <JWT>` và JSON `{"currentPassword":"...","newPassword":"..."}`. Hai mật khẩu dài 8–128 ký tự và phải khác nhau. Thành công trả 200 cùng `user`; phiên gửi yêu cầu được giữ, các phiên khác của tài khoản bị thu hồi. Socket của phiên bị thu hồi sẽ bị đóng khi kiểm tra phiên tiếp theo. Server kiểm tra mật khẩu hiện tại, cập nhật có điều kiện trong giao dịch và giới hạn 10 lần yêu cầu mỗi tài khoản trong một phút bằng bộ nhớ tiến trình. Khởi động lại server sẽ đặt lại giới hạn này; đây không phải cơ chế giới hạn phân tán. Không ghi mật khẩu hoặc token vào log.

Mã lỗi: 400 dữ liệu không hợp lệ; 401 phiên không hợp lệ; 403 mật khẩu hiện tại sai; 409 mật khẩu đã thay đổi trong lúc xử lý; 429 vượt giới hạn; lỗi khác dùng xử lý lỗi chung. Chức năng này không cung cấp khôi phục mật khẩu hoặc OTP. Trên Loop, mở Hồ sơ → Cài đặt → Đổi mật khẩu.


## Mốc đọc và số chưa đọc · PR #17

`GET /api/chat` trả `unreadCount` cho từng hội thoại và `peerUserId` cho DIRECT. Số này đếm tin hiển thị do người khác gửi sau mốc đọc của thành viên; tin tự gửi không được tính. Nếu thành viên chưa có mốc, lịch sử hiện có được tính là chưa đọc. Khi bị xóa khỏi nhóm, mốc đọc bị xóa; nếu được thêm lại, lịch sử hiện có được tính lại.

`POST /api/conversations/{id}/read` yêu cầu phiên hợp lệ và JSON `{"messageId":"<UUID>"}` của tin hiển thị trong hội thoại. Trả 200 với `messageId` là mốc hiện tại. Mốc chỉ tiến theo thứ tự thời gian và UUID; gửi lại mốc cũ không làm lùi. Không phải thành viên trả 404; tin không thuộc hội thoại hoặc không hiển thị trả 400. Sau khi mốc thực sự thay đổi, server phát `chat.read` chỉ gồm phiên bản, loại và ID hội thoại cho thành viên hiện tại; không kèm danh tính hoặc nội dung. Android gửi mốc của tin cuối đang hiển thị khi màn chat ở trạng thái hoạt động; tính năng không chứng minh người dùng đã đọc toàn bộ chữ. Khi mất mạng, mốc sẽ được thử lại khi giao diện làm mới hoặc cuộn lại; chưa có hàng đợi mốc đọc bền vững.

Bảng `chat_read_receipts` dùng khóa ngoại tới membership và bị xóa theo membership. Database cũ được sao lưu trước khi thêm bảng. Client cập nhật số chưa đọc ở danh sách khi nhận `chat.read`. Trong phòng, `chat.message` yêu cầu nạp lại tin và `chat.read` không làm gián đoạn ô soạn. Đánh dấu khi danh sách đã bố trí xong, đang hiển thị, có tiêu điểm và dừng cuộn.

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

Sự kiện có thể bị bỏ lỡ hoặc đến sau một thay đổi khác. REST quyết định dữ liệu và quyền hiện tại. Khi mở lại socket, client lấy đủ các trang danh sách rồi đồng bộ các danh sách thành viên đã lưu. Chưa có lịch sử sự kiện, ACK hoặc bảo đảm giao đúng một lần. Bỏ qua phiên bản, loại sự kiện hoặc UUID không nhận diện được. Trên nhánh `hieu-nhan`, `chat.message` dùng cùng cấu trúc ba trường trên, chỉ gửi cho thành viên hiện tại khi ghi tin mới thành công. Client đọc bù qua REST sau khi kết nối lại.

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


## Tin nhắn văn bản · triển khai của Hiếu Nhân

Dùng phiên Bearer của Account. [Hợp đồng Chat và ví dụ](chat-hieu-nhan.md) áp dụng cho hội thoại có sẵn, UUID chữ thường. Mỗi lần đọc hoặc ghi đều kiểm tra tư cách thành viên.

| Phương thức và đường dẫn | Hành vi |
| --- | --- |
| GET /api/chat | Danh sách hội thoại của người gọi. Dùng `after` để xem tiếp theo UUID; mỗi hội thoại bổ sung `lastMessage` và `lastMessageAt` (cùng là `null` nếu chưa có tin văn bản). Android tải đủ trang trước khi sắp xếp mới nhất lên đầu; định dạng con trỏ không thay đổi. |
| GET /api/conversations/:id/messages | Lịch sử mới trước, `before` là ID tin cuối trang trước. |
| POST /api/conversations/:id/messages | Gửi `type`, `body` và `clientMessageId`. Lần đầu trả 201, gửi lại cùng nội dung trả 200. |


## Xử lý phiên và nguồn AI ở giai đoạn 9

Giai đoạn 9 giữ nguyên endpoint và cấu trúc dữ liệu. Với Groups và AI, server xác thực trước khi đọc yêu cầu và kiểm tra lại phiên sau khi nhận JSON hợp lệ. Nếu phiên hết hiệu lực trong lúc đọc, server trả 401 trước khi thực hiện nghiệp vụ. Nếu nhà cung cấp báo lỗi sau khi tài khoản đã đăng xuất, server ưu tiên 401 để ứng dụng khóa màn hình. Trong Groups, chuyển màn hình không làm mất phản hồi 401 của phiên hiện tại. Phản hồi từ phiên đã kết thúc không được khóa lần đăng nhập tiếp theo.

Khi nhận 409 `AI_SOURCE_CHANGED` hoặc 503 `AI_DISABLED`, Android giữ bản nháp, bỏ nguồn đã biết và tạm khóa gửi. **Thử lại** chỉ tải lịch sử để đọc nguồn hiện tại. Sau khi thấy nguồn mới, người dùng phải tự bấm **Gửi** nếu muốn tiếp tục. Khi nguồn là `disabled`, người dùng vẫn có thể xem và xóa lịch sử. Lỗi mạng thông thường khi gửi vẫn cho phép thử lại cùng `requestId`.

## Các hợp đồng Danh bạ, Hội thoại riêng và mở rộng (cập nhật của Đặng Gia Huy)


Mục dưới đây bổ sung **hợp đồng đã triển khai trên nhánh `gia-huy`** cho Danh bạ và Hội thoại riêng (`DIRECT`), đồng thời phác thảo **phần chờ Hiếu Nhân và cả nhóm chốt** cho Chat, đa phương tiện và AI dùng chung trong hội thoại.

### 1. Danh bạ và Hội thoại riêng (`DIRECT`) · phát triển trên nhánh `gia-huy` (chuẩn bị tích hợp vào `main` qua PR)

Dùng chung host, `Authorization: Bearer <JWT>` từ Account (`account_users.id`) và `Content-Type: application/json` (giới hạn body 16 KiB, header `Cache-Control: no-store`). Không gửi `userId` của người gọi; server lấy định danh từ `req.auth.userId`. Số điện thoại tuân theo định dạng `^0[0-9]{9}$` của Account.

| Phương thức và đường dẫn | Điều kiện và dữ liệu gửi | Kết quả |
| --- | --- | --- |
| `POST /api/contacts/lookup` | Body `{"phone":"0000000002"}`. Không truyền số điện thoại trên URL. Giới hạn 10 lượt hợp lệ mỗi 60 giây trên mỗi tài khoản (vượt trả `429` `LOOKUP_LIMIT` kèm `Retry-After`). | `200` trả `{"candidate":{"userId","displayName","phone","isContact"}}` hoặc `{"candidate":null}` nếu không tìm thấy hoặc tự tìm chính mình. |
| `GET /api/contacts` | Phân trang `cursor` (UUID `userId`) và `limit` (1–100, mặc định 20). Chỉ trả danh bạ của người gọi, gắn `account_users` để phản ánh tên mới. | `200` trả `{"items":[{"userId","displayName","phone","createdAt"}],"nextCursor":null\|"<uuid>"}`. |
| `POST /api/contacts` | Body `{"userId":"<uuid>"}`. Không cho tự thêm chính mình (`400`). Người đích không tồn tại trả `404`. | `201` (mới thêm) hoặc `200` (đã có) trả `{"contact":{"userId","displayName","phone","createdAt"}}`. |
| `DELETE /api/contacts/{userId}` | Body rỗng. Chỉ xóa liên hệ khỏi danh bạ của người gọi; không xóa hội thoại `DIRECT` hay lịch sử tin nhắn đã có. | `204` (idempotent). |
| `GET /api/conversations/direct` | Phân trang `cursor` (UUID `id`) và `limit` (1–100, mặc định 20). Chỉ trả các hội thoại `type = 'DIRECT'` mà người gọi là thành viên. | `200` trả `{"items":[{"id","type":"DIRECT","peerUserId","peerDisplayName","peerPhone","createdAt"}],"nextCursor":null\|"<uuid>"}`. |
| `POST /api/conversations/direct` | Body `{"peerUserId":"<uuid>"}`. Không cho tự nhắn chính mình (`400`). Chống trùng hai chiều A↔B qua cặp `(user_low_id, user_high_id)` và tạo đủ hai dòng `memberships` (`role='MEMBER'`). | `201` (mới tạo) hoặc `200` (đã tồn tại) trả `{"conversation":{"id","type":"DIRECT","peerUserId","peerDisplayName","peerPhone","createdAt"}}`. |

Ví dụ phản hồi mở hội thoại riêng (`conversation.id` là `conversationId` UUID chữ thường dùng chung với Chat):

```json
{
  "conversation": {
    "id": "9d09aa82-e04d-4a12-b66d-d0ba56a7fb09",
    "type": "DIRECT",
    "peerUserId": "9524bf10-3bea-4d75-b9a3-4459b935b796",
    "peerDisplayName": "Bình",
    "peerPhone": "0000000002",
    "createdAt": 1797100000000
  }
}
```

- Lỗi trả theo mẫu `{"error":{"code":"..."}}`: `400` (`INVALID_INPUT`), `401` (`UNAUTHENTICATED`), `404` (`NOT_FOUND`), `413` (`PAYLOAD_TOO_LARGE`), `429` (`LOOKUP_LIMIT`), `503` (`AUTH_UNAVAILABLE` / `DATABASE_UNAVAILABLE`).
- Android lưu cache danh bạ và hội thoại `DIRECT` trong Room phân vùng theo `accountId` (`ContactsDatabase`), giữ nguyên dữ liệu mẫu chưa đăng nhập tách biệt hoàn toàn. Khi nhận HTTP `401` hoặc đổi/đăng xuất phiên, khóa dữ liệu và gọi `AccountViewModel.recheckSession()`.

### 2. Hợp đồng Chat, Đa phương tiện & AI dùng chung trong hội thoại · **đề xuất chờ nhóm chốt (chưa triển khai)**

> Mục này chỉ là đề xuất kỹ thuật để Hải, Huy, Nhân và Nam thống nhất trước khi lập trình phần Chat và mở rộng AI; chưa có route/UI tương ứng trên server hay Android.

- **Điểm nối điều hướng Chat chung (`GroupChatContract`)**: Cả Hội thoại riêng (`DIRECT`, Huy) và Chi tiết nhóm (`GROUP`, Nam) đều mở màn hình Chat bằng `Bundle` chỉ chứa khóa `"conversationId"` (UUID String chữ thường, theo `GroupChatContract.CONVERSATION_ID`). Màn hình Chat của Hiếu Nhân tự xác minh phiên, đọc chi tiết hội thoại/quyền thành viên từ server và không tin `Bundle` làm bằng chứng quyền.
- **Tin nhắn & Tệp đính kèm (chờ Nhân & Nam chốt — 3 lưu ý kỹ thuật bắt buộc khi code):** Dùng bảng `messages` (`TEXT`, `IMAGE`, `AUDIO`, `FILE`, khóa chống trùng `(conversation_id, sender_id, client_message_id)`) và `attachments` đã tạo sẵn trong `backend/database/schema.sql`.
  1. **Kiểm tra quyền cho cả `DIRECT` và `GROUP`:** Tuyệt đối **không gọi `groups.get()`** của `backend/services/groups.js` (vì hàm đó lọc cứng `type = 'GROUP'` và trả `404` cho mọi hội thoại `DIRECT`). Phải truy vấn trực tiếp `memberships JOIN conversations` theo `(conversation_id, user_id)`.
  2. **Kiểu thời gian `messages.created_at`:** Trong `backend/database/schema.sql` dòng 34, cột `messages.created_at` đã khai báo kiểu `TEXT` chuẩn ISO-8601 UTC (`strftime('%Y-%m-%dT%H:%M:%fZ', 'now')`), khác với mili-giây Unix `INTEGER` của `ai_history`/`contacts`. Backend phải ghi chuỗi ISO-8601 UTC thống nhất để giữ đúng thứ tự index `(conversation_id, created_at, id)` và quy đổi nhất quán trường `createdAt` trên JSON trả về cho Android.
  3. **Dùng chung WebSocket một chiều `/api/realtime`:** Socket trong `backend/services/realtime.js` đóng với mã `1008` nếu client gửi dữ liệu lên. Gửi tin nhắn/tải tệp qua HTTP REST (`GET/POST /api/conversations/{id}/messages`), sau khi `COMMIT` mới gọi `publish('chat.message', conversationId)` để các thiết bị thành viên đọc bù qua REST. Hàng đợi ngoại tuyến trên Android dùng Room Outbox (phân vùng theo `accountId`) + `WorkManager` với cùng `clientMessageId`.
- **Trợ lý AI dùng chung trong nhóm / hội thoại (đề xuất sau khi Chat thật hoạt động)**:
  - Giữ nguyên `/api/ai/*` (`ai_history`) cho **trợ lý cá nhân** hiện có.
  - Khi mở rộng cho một hội thoại `GROUP` hoặc `DIRECT`, server kiểm tra tư cách thành viên qua `memberships` tại `conversationId`, áp dụng giới hạn tần suất theo cả `user_id` và `conversation_id`, chỉ gửi câu hỏi hoặc các tin nhắn được thành viên chủ động chọn kèm thông báo quyền riêng tư rõ ràng (không tự động gửi toàn bộ lịch sử chat lên nhà cung cấp). Câu trả lời AI được lưu thành một bản ghi trong `messages` thuộc `conversationId` và phát qua luồng `chat.*` để mọi thành viên hiện tại cùng xem được.


Trước khi code phần phụ thuộc nhau, bổ sung phương thức/đường dẫn, xác thực, request/response mẫu, mã lỗi, giới hạn tệp và kiểm tra quyền. Thống nhất `conversationId`, `userId`, `clientMessageId`, thời gian và trạng thái gửi. Server kiểm tra quyền truy cập cho mỗi hội thoại.

### Điểm nối Groups với Chat và Outbox

Lịch sử đề xuất ngày 16/12/2026. Trạng thái sau PR #17 được mô tả bên dưới.

| Phần | Mã hiện có | Việc cần thống nhất |
| --- | --- | --- |
| Mở nhóm | [GroupChatContract](../android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupChatContract.java) chuyển duy nhất `conversationId` dạng chuỗi UUID chuẩn viết thường từ danh sách sang chi tiết nhóm. | Nhân cung cấp đích Chat và cách nhận đối số. Huy và Nam dùng chung điểm mở cho DIRECT và GROUP. Không tìm theo tên, truyền JWT hay dùng ID mẫu của Contacts. |
| Quyền và dữ liệu | Server có `conversations`, `memberships`, `messages` và `attachments` trong [schema](../backend/database/schema.sql). Chưa có API gửi hoặc đọc tin. | Nhân và nhóm chốt kiểu tin, xác nhận của server, thứ tự, phân trang, thời gian và lỗi. Server lấy người gửi từ phiên và kiểm tra quyền ở từng thao tác. Chốt hành vi khi bị xóa khỏi nhóm giữa lúc gửi. |
| Gửi lại | SQLite có ràng buộc duy nhất trên `(conversation_id, sender_id, client_message_id)`. Hiện chưa có Outbox. | Nhân xác nhận cách trả lại cùng bản ghi khi thử lại cùng nội dung, cách báo xung đột nếu đổi nội dung và cách ghép tin đến qua realtime. Nam và Nhân thống nhất bảng Room và migration trước khi viết Worker. |

**Phương án để Nam và Nhân thảo luận.** Mỗi tin mới có thể dùng một `clientMessageId` ổn định qua các lần thử. Hàng đợi Room dự kiến tách theo tài khoản. WorkManager có thể chờ mạng (`NetworkType.CONNECTED`) và tăng thời gian chờ theo cấp số nhân (`BackoffPolicy.EXPONENTIAL`) khi gặp lỗi tạm thời. Nhóm cần chốt cách kiểm tra phiên trước khi gửi và trước khi áp dụng kết quả, dừng khi mất quyền, cùng cách xử lý tin chờ sau đăng xuất hoặc đăng nhập lại. `Idempotency-Key` của tạo nhóm và `requestId` của AI chỉ áp dụng cho chức năng tương ứng.

Kịch bản nghiệm thu sau khi có Chat gồm hai nhóm trùng tên nhưng khác UUID, mất phản hồi sau khi server lưu tin, đổi tài khoản lúc hàng đợi chưa hết và mất quyền khi đang ngoại tuyến. Kết quả mong đợi là mở đúng nhóm, không nhân đôi tin và không gửi bằng phiên của người khác.
# Cập nhật tệp hội thoại ngày 22/12/2026

- `POST /api/conversations/{id}/files` yêu cầu phiên hợp lệ và thành viên hội thoại. JSON gồm `clientMessageId` UUID và `attachment` chứa `filename`, `mime`, `data` Base64. Hỗ trợ PNG, JPEG, WebP, PDF và TXT UTF-8, tối đa 4 MiB mỗi tệp. Server kiểm tra chữ ký/loại và nội dung, lưu tệp trong SQLite. Lặp lại cùng mã và nội dung trả về tin cũ; thay nội dung cùng mã trả 409.
- `GET /api/conversations/{id}/messages?includeAttachments=1` trả lịch sử gồm văn bản và tệp. Nếu không có tham số này, client cũ tiếp tục chỉ nhận văn bản. Tệp có metadata `attachment` gồm `id`, `filename`, `mime`, `size`. Phân trang dùng cùng `before` và `limit`.
- `GET /api/conversations/{id}/messages/{messageId}/attachment` tải nội dung sau khi kiểm tra phiên và quyền thành viên hiện tại. Người ngoài hoặc thành viên đã bị xóa nhận 404.
- Sau khi giao dịch thành công server phát `chat.message` không chứa nội dung. Danh sách hội thoại xem trước tin mới nhất, với tệp dùng ký hiệu kẹp giấy và tên tệp. Android lưu bản sao tệp khi đưa vào hàng đợi.

## Outbox sau PR #17

Room lưu yêu cầu văn bản và tệp theo tài khoản, hội thoại và `clientMessageId`. WorkManager chờ mạng, kiểm tra phiên và thành viên trước khi gửi qua các API hiện có. Mất mạng, HTTP 408, 429 hoặc lỗi 5xx dẫn tới thử lại với cùng mã. Khi đổi tài khoản hoặc gặp 401, dừng gửi cho tài khoản cũ. Lỗi cố định đưa mục vào trạng thái thất bại để người dùng thử lại hoặc bỏ. Bỏ một yêu cầu cục bộ không thu hồi tin đã ghi trên máy chủ. Nháp chưa bấm gửi và mốc đọc không dùng Outbox.

## Gọi thoại thử nghiệm 22/12/2026

Kênh `GET /api/call-signal` và sự kiện `call.invite` đã được bổ sung cùng màn hình Android. `GET /api/calls/ice` yêu cầu phiên và trả cấu hình STUN/TURN; `join` có thể kèm `callId` để từ chối lời mời cũ. Tài liệu hợp đồng và giới hạn: [goi-thoai.md](goi-thoai.md). Đã có thử nghiệm gói âm thanh trên hai và bốn máy ảo; chưa xác nhận lời nói nghe rõ hay mọi thao tác gọi.

## Loop · Hồ sơ và ảnh cá nhân

Cần chạy cùng phiên bản backend và Android. Giữ cơ chế Bearer JWT của Account, kiểm tra phiên còn hiệu lực cho cả tải ảnh. `me` do máy chủ suy ra từ phiên. Một người đã đăng nhập có thể tra cứu hồ sơ cộng đồng theo ID. Phản hồi riêng tư dùng `Cache-Control: private, no-store`.

| Phương thức và đường dẫn | Nội dung |
| --- | --- |
| GET /api/profiles/me | Hồ sơ cá nhân, quyền hiển thị, số danh bạ và nhóm của mình |
| GET /api/profiles/:id | Hồ sơ theo ID Account, chỉ các trường được phép, kèm cờ contact đối với người khác |
| PUT /api/profiles/me | JSON tối đa 8 KiB, bắt buộc displayName. Bỏ qua trường tùy chọn để giữ giá trị cũ, gửi chuỗi rỗng để xóa. Trả hồ sơ sau khi lưu |
| GET /api/profiles/:id/avatar | JPEG 512 × 512. Thêm `?size=thumb` để lấy ảnh 128 × 128. Có thể dùng me |
| GET /api/profiles/:id/cover | JPEG 1280 × 640. Có thể dùng me |
| PUT /api/profiles/me/avatar hoặc /cover | Thân yêu cầu là byte JPEG, Content-Type image/jpeg, tối đa 2 MiB, mỗi chiều không quá 4096 px. Kiểm tra định dạng và giải mã ở máy chủ, xoay theo EXIF, cắt vừa khung rồi nén lại và bỏ metadata. Kiểm tra lại phiên trước khi thay ảnh |
| DELETE /api/profiles/me/avatar hoặc /cover | Gỡ ảnh, trả hồ sơ mới. Android trở về chữ cái đầu hoặc bìa mặc định |

Tên tối đa 60 đơn vị UTF-16. username từ 3 đến 24 ký tự theo `[A-Za-z][A-Za-z0-9_]{2,23}`, duy nhất khi so sánh không phân biệt hoa thường. Các giới hạn khác gồm bio 180, statusText 64, school 100, major 80, className 48. birthDate theo YYYY-MM-DD từ 1900-01-01 đến ngày hiện tại UTC. Từ chối chuỗi chỉ có khoảng trắng, ký tự điều khiển, trường lạ và kiểu sai. Không truyền userId, số điện thoại hoặc đường dẫn tệp trong yêu cầu sửa.

Ví dụ thân PUT hồ sơ của chính người gửi

```json
{"displayName":"An Demo","username":"an_2026","school":"UIT","showStudy":true,"showBirth":false}
```

Phản hồi có id, displayName, username, mine, hasAvatar, hasCover, updatedAt (mili giây Unix, có thể null trước lần ghi đầu), postCount và posts chứa tối đa 20 bài cộng đồng gần nhất với id, body, createdAt. showBio điều khiển bio và statusText (mặc định bật), showStudy điều khiển school, major và className, showBirth điều khiển birthDate (hai cờ sau mặc định tắt). Chỉ chủ tài khoản nhận ba cờ, contacts và groups. Máy chủ loại trường ẩn khỏi phản hồi của người khác. Ảnh và tên là thông tin chung trong cộng đồng đã đăng nhập.

Lỗi trả dạng `{"error":{"code":"..."}}` cho xử lý của router hồ sơ. Mã chính gồm 400 INVALID_PROFILE hoặc INVALID_IMAGE, 401 khi phiên không hợp lệ, 404 NOT_FOUND hoặc NO_IMAGE, 409 USERNAME_TAKEN, 413 PAYLOAD_TOO_LARGE, 415 JPEG_REQUIRED. Android xử lý lại phiên trên 401. Không ghi JWT ở URL hoặc log.

Sự kiện sau COMMIT qua /api/realtime có version 1, type `profile.changed`, userId và updatedAt. Client loại bản ảnh cũ theo phiên bản và lấy lại bằng HTTP. Sự kiện không mang dữ liệu ảnh hay nội dung riêng tư. Bản tóm tắt phòng DIRECT có thêm peerUserId, phản hồi bảng tin có authorId để mở hồ sơ theo ID. Giữ nguyên đường dẫn gửi tin, phân quyền nhóm, tệp Chat, tệp bảng tin và API AI.
