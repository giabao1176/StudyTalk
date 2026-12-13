# API quản lý nhóm StudyTalk · Đề xuất 3.3

Ngày 13/12/2026 · Phần Groups của Nguyễn Thành Nam · Chờ nhóm duyệt

**Trạng thái.** Trên `thanh-nam`, Express mới phục vụ `GET /api/health`. Các đường dẫn Groups, thay đổi bảng tài khoản và luồng Android dưới đây chưa triển khai. [Kết quả rà soát các nhánh](integration-proposal.md) · [Hướng dẫn backend](../../backend/README.md)

## 1. Một tài khoản cho mọi tính năng

Trên `origin/thanh-hai` tại `3e87bde`, Account đã có server Node với SQLite. Các route `POST /api/account/register`, `POST /api/account/login` trả `{token,user}`. `GET /api/account/me` và `PATCH /api/account/me` trả `{user}`. `POST /api/account/logout` thu hồi phiên hiện tại. Mật khẩu được xử lý bằng scrypt và salt riêng. Số điện thoại là chuỗi khớp `^0[0-9]{9}$`, chưa xác minh OTP.

**Đề xuất Hải và Nam cùng chuyển schema trước khi gắn route.**

1. Giữ một tiến trình `backend/server.js`, một kết nối `DatabaseSync` do `openDatabase` quản lý và một bảng `users`. Mở rộng `users(id, display_name)` với `phone` duy nhất, `salt`, `digest`. Hải điều chỉnh truy vấn Account để đọc và ghi bảng này, trả `display_name AS displayName`. Chỉ Account được ghi thông tin xác thực. Đặt khóa ngoại của `account_sessions` về `users.id`. Giữ nguyên UUID khi chuyển dữ liệu để bảo toàn tham chiếu của Membership và Message.
2. Đưa DDL vào bước nâng phiên bản tiếp theo sau v2. Tách biệt dữ liệu mẫu. Các tài khoản mẫu chưa có thông tin đăng nhập không được tìm thấy hay mời qua API thật. Nếu cần giữ dữ liệu từ `dev.sqlite`, thử nhập trên bản sao, dừng khi trùng số khác UUID hoặc trùng UUID khác hồ sơ. Đối chiếu số bản ghi và khóa ngoại trước khi duyệt. Không tự ghép theo tên, tạo tài khoản bóng hoặc chạy đồng bộ hai bảng.
3. Sau khi Hải chỉnh module, khởi tạo `accountApi(db, secret)` một lần, gắn `app.use(account.handler)` trước route 404. Handler hiện so khớp cả tiền tố `/api/account/`, nên cần giữ nguyên đường dẫn. Thống nhất giới hạn JSON của Account trước khi thêm bộ đọc body chung. Hai server thử nghiệm cùng nghe cổng 8080, chỉ khởi động server chung khi tích hợp.

### Cách dùng phiên

Hải phát JWT HS256 chứa `sub` (UUID người dùng), `jti` (ID phiên) và `exp` (giây Unix), mặc định 24 giờ, chưa có refresh token. `authenticate` kiểm tra chữ ký và thời hạn, sau đó đối chiếu phiên SQLite còn hạn theo `jti` và `sub`. Server thử nghiệm dùng khóa ngẫu nhiên mỗi lần chạy nếu thiếu `JWT_SECRET`. Khi ghép, cấu hình bí mật ổn định, ngẫu nhiên ít nhất 32 byte ngoài Git. Chốt phạm vi phát và nhận token với Hải. Mã hiện tại chưa có `iss` hoặc `aud`. Nếu dùng cho nhiều ứng dụng nhận token, cần kiểm tra đúng đối tượng nhận theo [RFC 8725 §3.9](https://www.rfc-editor.org/rfc/rfc8725.html#section-3.9).

Mọi route Groups nhận `Authorization: Bearer <token>`. `requireUser` tách token trần, trong khi `account.authenticate` nhận cả giá trị header và trả `{userId,jti}` hoặc `null`. Hàm chuyển đổi sau dùng lại bộ xác minh của Hải.

```js
const requireAccount = requireUser(token =>
    account.authenticate('Bearer ' + token)?.userId ?? null
);
```

Service chỉ lấy người thao tác từ `req.auth.userId`. Kiểm tra vai trò theo từng hội thoại trong SQLite. Bỏ quyền truy cập ngay khi bị xóa khỏi nhóm, kể cả đọc tin, tải tệp và nhận sự kiện WebSocket. Token vẫn có thể hợp lệ ở hội thoại khác.

Trên Android, `SessionStore` lưu token đã mã hóa AES-GCM trong SharedPreferences, khóa ở Android Keystore. `AccountViewModel` khôi phục bằng `/me`, xóa phiên khi API bảo vệ trả 401 và xóa cục bộ cả khi đăng xuất mất mạng. Khi đó server có thể còn giữ phiên đến hạn. Đề xuất Hải cung cấp trạng thái phiên chung cùng cách gắn Bearer bằng OkHttp ngoài luồng UI. Groups không giữ bản sao token. Khi logout, đổi người hoặc nhận 401 đúng phiên, hủy yêu cầu cũ, bỏ trạng thái Groups, tách Room và công việc WorkManager theo tài khoản. Lỗi 403, 404, 503 không xóa phiên.

## 2. ID và điều hướng

| Mô hình | Quy ước đề xuất |
| --- | --- |
| User | Account cấp UUID String. Dùng `user.id` làm `Contact.id`, `displayName` làm `Contact.name`. Huy cung cấp nguồn ứng viên đã xác thực từ danh bạ và tìm chính xác số điện thoại. Danh sách thành viên chỉ trả `userId`, `displayName`, `role`. |
| Conversation | Server sinh UUID bằng `randomUUID()`. `id` trong JSON là `conversationId` của mọi tính năng. Một nhóm là một dòng `conversations` có `type = GROUP`. Với DIRECT, Huy hiển thị tên người đối diện và giữ `contactId` riêng. Chốt khóa duy nhất cho cặp DIRECT khi triển khai phần đó. |
| Membership | Khóa chính `(conversation_id, user_id)`. `myRole` lấy từ dòng của tài khoản hiện hành. `memberCount` đếm mọi thành viên kể cả ADMIN, độc lập với bộ lọc và phân trang. |

API kiểm tra định dạng UUID và chuẩn hóa chữ thường trước khi tra cứu, so trùng hoặc lưu `TEXT`. Không gửi ID số 1–4 của Groups, chuỗi `sample-*` của Huy, tên hoặc số điện thoại thay UUID. Các nhóm có thể trùng tên.

Đề xuất Huy và Nhân dùng chung `openChat(String conversationId)`. Từ danh bạ, đợi server lấy hoặc tạo DIRECT rồi truyền `conversation.id`. Từ Groups hoặc danh sách hội thoại, truyền luôn ID hiện có. Điều phối tại Activity, đặt `putString("conversationId", id)` trong arguments của ChatFragment. Khi thiếu ID, hiện danh sách chọn hội thoại. Khi mất quyền, đóng hội thoại, bỏ dữ liệu hiển thị và làm mới danh sách. Giữ cùng ID sau xoay.

## 3. Hợp đồng HTTP dự kiến

Các đường dẫn đều bắt đầu bằng `/api/conversations`. Gửi `Content-Type: application/json` khi có body. Bảng dùng `{id}` cho UUID hội thoại, `{userId}` cho UUID người được thêm hoặc xóa.

| Phương thức và đường dẫn | Ai được gọi và dữ liệu gửi | Thành công |
| --- | --- | --- |
| `POST /api/conversations` | Tài khoản hợp lệ, header `Idempotency-Key` là UUID ổn định cho một lần tạo. Body như ví dụ dưới. | `201` trả nhóm. Gửi lại cùng yêu cầu được `200` và cùng ID nếu còn quyền. |
| `GET /api/conversations?type=GROUP&limit=20&cursor=…` | Chỉ nhóm của tài khoản hiện tại. Huy có thể bỏ bộ lọc loại khi danh sách chung hỗ trợ DIRECT. | `200` trả trang tóm tắt hội thoại. |
| `GET /api/conversations/{id}` | ADMIN hoặc MEMBER của hội thoại. | `200` trả một tóm tắt cùng dạng với kết quả tạo. |
| `GET /api/conversations/{id}/members?limit=20&cursor=…` | ADMIN hoặc MEMBER. | `200` trả trang thành viên. |
| `PATCH /api/conversations/{id}` | ADMIN của GROUP, chỉ nhận `{"name":"Ôn XML"}`. | `200` trả nhóm sau đổi tên. |
| `PUT /api/conversations/{id}/members/{userId}` | ADMIN của GROUP, body rỗng. Người mới có vai trò MEMBER. | `204` kể cả khi đã có, giữ nguyên vai trò hiện có. |
| `DELETE /api/conversations/{id}/members/{userId}` | ADMIN của GROUP, body rỗng, chỉ xóa MEMBER. | `204` kể cả khi người đó đã vắng mặt. |

**Ví dụ tạo nhóm.** Client tạo khóa cho lần bấm Tạo và dùng lại nếu timeout. Đề xuất tên sau khi cắt khoảng trắng Unicode dài 1–100 ký tự Unicode, không chứa ký tự điều khiển. Người tạo tự tham gia với vai trò ADMIN. `memberIds` cần ít nhất một người khác, không trùng, không chứa người tạo. Đề xuất tối đa 100 người kể cả ADMIN. Cần nhóm duyệt hai giới hạn này và phạm vi người được mời.

```json
{
  "type": "GROUP",
  "name": "Ôn Java",
  "memberIds": ["9524bf10-3bea-4d75-b9a3-4459b935b796"]
}
```

**Phản hồi 201 cho người tạo**

```json
{
  "id": "9d09aa82-e04d-4a12-b66d-d0ba56a7fb09",
  "type": "GROUP",
  "name": "Ôn Java",
  "myRole": "ADMIN",
  "memberCount": 2
}
```

**Trang thành viên của nhóm trên**

```json
{
  "items": [
    {"userId":"10a09f7c-3c6c-45e5-b94f-ec0ea489873a","displayName":"An","role":"ADMIN"},
    {"userId":"9524bf10-3bea-4d75-b9a3-4459b935b796","displayName":"Minh","role":"MEMBER"}
  ],
  "nextCursor": null
}
```

Hai danh sách dùng `items` và `nextCursor`. Đề xuất sắp tăng theo UUID hội thoại hoặc UUID thành viên trong 3.3. Trang đầu bỏ `cursor`, trang sau dùng ID cuối trang trước. `limit` mặc định 20, cho phép 1–100. Trả `items: []` khi rỗng, `nextCursor: null` khi hết. Sau 204, tải lại chi tiết, danh sách thành viên và danh sách hội thoại theo cùng ID.

**Lỗi chung** có dạng `{"error":{"code":"FORBIDDEN"}}`. Account hiện có thể trả `{}` khi lỗi, cần phối hợp để client xử lý theo HTTP status trước.

| HTTP | Mã và tình huống |
| --- | --- |
| 400 | `INVALID_INPUT` cho UUID, tên, danh sách, khóa gửi lại hoặc phân trang sai. Từ chối trường gán quyền hay người thao tác trong body. |
| 401 | `UNAUTHENTICATED` khi thiếu, sai, hết hạn hoặc đã thu hồi phiên. |
| 403 | `FORBIDDEN` khi MEMBER yêu cầu quản trị. |
| 404 | `NOT_FOUND` cho nhóm không tồn tại, người ngoài, người đã bị xóa hoặc dùng thao tác quản lý nhóm với DIRECT. Kiểm tra quyền trước khi tra người đích. |
| 409 | `ADMIN_PROTECTED` khi tự xóa hoặc xóa ADMIN, `IDEMPOTENCY_CONFLICT` khi dùng lại khóa với dữ liệu khác, `MEMBER_UNAVAILABLE` khi mời người không hợp lệ, `GROUP_FULL` khi vượt giới hạn. |
| 503 | `AUTH_UNAVAILABLE` khi bộ xác minh lỗi, `DATABASE_UNAVAILABLE` nếu SQLite tạm thời không phục vụ được. Giữ phiên, cho phép thử lại. |

## 4. Thứ tự triển khai và kiểm thử

1. **Hải và Nam** thống nhất nguồn User, script chuyển dữ liệu, thời hạn và thu hồi JWT. Thử đăng ký A, B, C qua Account chung rồi tra được cùng UUID từ Contacts và Groups. Kiểm tra hết phiên, đăng xuất từng phiên và khởi động lại với cùng khóa. Chỉ sử dụng dữ liệu giả trong thử nghiệm.
2. **Nam** thêm route, service và truy vấn có tham số trong backend hiện có. Trước giao dịch, xác thực và kiểm tra cú pháp JSON. Trong `BEGIN IMMEDIATE`, kiểm tra dữ liệu và quyền hiện tại, ghi thay đổi, đọc kết quả rồi `COMMIT`. Nếu lỗi, `ROLLBACK` toàn bộ. Giữ đoạn giao dịch đồng bộ ngắn, tránh `await` giữa các lệnh trên kết nối dùng chung.
3. **Tạo nhóm.** Lưu khóa chống trùng theo cặp `(creator_id, request_id)`, cùng nội dung chuẩn hóa gồm tên, loại, danh sách UUID đã sắp xếp và `conversation_id`. Kiểm tra khóa trước khi tạo. Xác minh mọi người được mời, ghi một Conversation, một ADMIN, các MEMBER và khóa gửi lại trong cùng giao dịch. Dùng khóa mới cho hai nhóm cùng tên. Thử lỗi giữa chừng và hai lần gửi cùng khóa.
4. **Đọc và quản trị.** Lọc qua Membership của người gọi ngay trong truy vấn đọc. Khi đổi tên hoặc sửa thành viên, kiểm tra GROUP và ADMIN trong giao dịch. Thêm bằng `ON CONFLICT(conversation_id,user_id) DO NOTHING`, kiểm tra trùng trước giới hạn. Xóa có điều kiện `role = 'MEMBER'`. Sau khi xóa hết MEMBER vẫn còn ADMIN. Tự rời, chuyển quyền và xóa nhóm để nhóm chốt sau.
5. **Nam, Huy và Nhân** chuyển dần `GroupRepository` đồng bộ, `SampleGroup` và arguments `group_id` kiểu int sang kết quả bất đồng bộ và UUID String. Dùng Retrofit, OkHttp, Gson, ViewModel và LiveData theo kiến trúc hiện tại. Kiểm tra A tạo nhóm với B, B xem được nhưng sửa bị 403, C ở ngoài nhận 404, A thêm rồi xóa C hai lần. So khớp tên, số người và ID từ cả hai điểm vào Chat. Thử xoay, mất mạng, đổi tài khoản, mất quyền và khởi động lại.

Khi nhóm duyệt, cập nhật [hợp đồng chung](../api-contract.md) trước khi client phụ thuộc các route trên. Codex hỗ trợ soạn đề xuất dựa trên các commit đã rà soát và phép thử trong bộ nhớ.
