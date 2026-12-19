# Groups API 3.3 · Hợp đồng tại thời điểm tích hợp Account

> Bảy route trong tài liệu này và [route tra cứu của 4.1](groups-4.1.md) cùng chạy trên `thanh-nam`. Xem [mục 5 của bản bàn giao](handover.md#5-hướng-dẫn-chạy-lại) để thiết lập hiện tại. Các mốc nhánh bên dưới ghi lại lần tích hợp đầu tiên.

Các route REST tiếp tục là nguồn dữ liệu của [đồng bộ 4.2](realtime-4.2.md). Quyền nhận WebSocket được kiểm tra theo [hợp đồng sự kiện](../api-contract.md) từ 4.2. Phần còn lại mô tả checkpoint 3.3.

Ngày 13/12/2026 · Nguyễn Thành Nam · `integration/thanh-nam-account-3.3`

Ở mốc 3.3, bảy route dưới đây chạy trên bản thử Express. Khi đó, `thanh-nam` còn ở mốc 3.2 với thiết kế từ `main` và các quy tắc nghiệp vụ do Nam đề xuất đang chờ nhóm review. [Android 3.4](android-3.4.md) kết nối sáu route đầu tiên. [Groups 4.1](groups-4.1.md) bổ sung thao tác PUT từ Android và đề xuất tra cứu chính xác theo số điện thoại cho ADMIN. Xem [tình trạng tích hợp](integration-proposal.md) và [hướng dẫn khởi động](../../backend/README.md).

## Xác thực và định danh

- Đăng ký bằng `POST /api/account/register` với `phone`, `displayName`, `password`. Đăng nhập bằng `POST /api/account/login` với `phone`, `password`. Account trả `{token,user}`. Số điện thoại khớp `^0[0-9]{9}$`. Chưa xác minh OTP.
- Gửi `Authorization: Bearer <token>` trên mọi route Groups. [Middleware](../../backend/middleware/require-user.js) chuyển nguyên header cho `account.authenticate` của Hải. Account kiểm tra chữ ký HS256, `exp`, `sub` và phiên `jti` còn hiệu lực trong `account_sessions`. Thời hạn mặc định là 24 giờ. `POST /api/account/logout` thu hồi riêng phiên hiện hành.
- Server lấy người thao tác từ `req.auth.userId`. ID trong đường dẫn thành viên là người đích. Quyền lấy từ `memberships.role` ở từng hội thoại. Khóa ngoại `memberships.user_id` và `messages.sender_id` trỏ thẳng đến `account_users.id`. Tên hiển thị được đọc từ `account_users.displayName`.
- ID đi qua API dưới dạng UUID String và lưu bằng SQLite TEXT. Server chuẩn hóa UUID đầu vào thành chữ thường. Không dùng ID số hay tiền tố `sample-` của prototype. `Conversation.id` là `conversationId` duy nhất để Groups, Contacts và Chat dùng chung sau này. Hai nhóm có thể trùng tên.

## Các route đã kiểm thử

Đường dẫn tương đối tính từ `http://127.0.0.1:8080` khi chạy với cấu hình mặc định. Gửi JSON với `Content-Type: application/json` cho POST và PATCH. Giới hạn body JSON của Groups là 16 KiB.

| Phương thức và đường dẫn | Điều kiện và dữ liệu gửi | Kết quả |
| --- | --- | --- |
| `POST /api/conversations` | Có phiên hợp lệ. Trường `type` phải là `GROUP`. Gửi `name`, tùy chọn `memberIds` và header `Idempotency-Key` dạng UUID. | 201 và tóm tắt nhóm. Gửi lại cùng khóa, cùng nội dung được 200 với cùng ID. |
| `GET /api/conversations?type=GROUP&limit=20` | Chỉ nhóm của người gọi. Bỏ `type` cũng chỉ trả GROUP. | 200 và trang tóm tắt nhóm. |
| `GET /api/conversations/{id}` | ADMIN hoặc MEMBER. | 200 và tóm tắt nhóm. |
| `GET /api/conversations/{id}/members?limit=20` | ADMIN hoặc MEMBER. | 200 và trang thành viên. |
| `PATCH /api/conversations/{id}` | ADMIN. Body chỉ có `{"name":"Ôn XML"}`. | 200 và tóm tắt mới. |
| `PUT /api/conversations/{id}/members/{userId}` | ADMIN. Body rỗng. Tài khoản đích phải tồn tại. | 204. Thêm lại người đã có giữ nguyên vai trò. |
| `DELETE /api/conversations/{id}/members/{userId}` | ADMIN. Body rỗng. Chỉ xóa MEMBER. | 204, kể cả khi đã vắng mặt. |

### Quy tắc đề xuất đã áp dụng

- Tên nhóm sau khi cắt khoảng trắng Unicode dài 1–100 ký tự Unicode, loại ký tự điều khiển. Cho phép tạo nhóm chỉ có ADMIN rồi mời sau, hoặc mời ngay tối đa 99 người khác. Tổng giới hạn 100 tính cả ADMIN. Danh sách ban đầu không lặp, không chứa người tạo.
- Dùng `Idempotency-Key` mới cho mỗi ý định tạo và dùng lại đúng khóa khi thử lại sau timeout. Khóa gắn với người tạo và nội dung đã chuẩn hóa, gồm tên và danh sách UUID đã sắp xếp. Khác nội dung trả 409. Khi bỏ header, mỗi lần POST hợp lệ tạo một nhóm mới. Chưa có cơ chế dọn các khóa cũ.
- Không cho xóa ADMIN, kể cả chính mình. Chưa có chuyển quyền hoặc rời nhóm. Người bị xóa mất quyền đọc Groups ngay, các phiên Account vẫn tồn tại. Chưa triển khai quyền nhận sự kiện WebSocket hoặc truy cập tin nhắn.
- Danh sách trả `items` và `nextCursor`, sắp tăng theo UUID nhóm hoặc UUID thành viên. Trang đầu bỏ `cursor`, trang sau truyền `cursor=<nextCursor>`. `limit` mặc định 20, từ 1 đến 100. Khi hết trang trả `nextCursor: null`. Sau 204, đọc lại chi tiết và danh sách để đồng bộ số thành viên.

### Ví dụ JSON

Tạo nhóm có một người được mời. UUID minh họa cần thay bằng ID từ Account.

```json
{
  "type": "GROUP",
  "name": "Ôn Java",
  "memberIds": ["9524bf10-3bea-4d75-b9a3-4459b935b796"]
}
```

Kết quả tạo cho ADMIN. Với B, cùng ID và số thành viên nhưng `myRole` là `MEMBER`.

```json
{
  "id": "9d09aa82-e04d-4a12-b66d-d0ba56a7fb09",
  "type": "GROUP",
  "name": "Ôn Java",
  "myRole": "ADMIN",
  "memberCount": 2
}
```

Danh sách thành viên chỉ chứa thông tin cần hiển thị.

```json
{
  "items": [
    {"userId":"10a09f7c-3c6c-45e5-b94f-ec0ea489873a","displayName":"An","role":"ADMIN"},
    {"userId":"9524bf10-3bea-4d75-b9a3-4459b935b796","displayName":"Minh","role":"MEMBER"}
  ],
  "nextCursor": null
}
```

### Lỗi Groups

Dạng phản hồi `{"error":{"code":"FORBIDDEN"}}`. Account có thể trả `{}` khi lỗi. Android cần đọc HTTP status trước khi đọc body.

| HTTP | Mã và nguyên nhân |
| --- | --- |
| 400 | `INVALID_INPUT` với tên, UUID, phân trang, danh sách mời hoặc trường không được phép. |
| 401 | `UNAUTHENTICATED` khi thiếu, sai, hết hạn hoặc đã thu hồi JWT. |
| 403 | `FORBIDDEN` khi MEMBER yêu cầu quản trị. |
| 404 | `NOT_FOUND` cho nhóm không tồn tại, DIRECT, người ngoài hoặc người đã bị xóa. |
| 409 | `ADMIN_PROTECTED`, `IDEMPOTENCY_CONFLICT`, `MEMBER_UNAVAILABLE` hoặc `GROUP_FULL`. |
| 413 | `PAYLOAD_TOO_LARGE` khi JSON vượt giới hạn. |
| 500 / 503 | `INTERNAL_ERROR`, `AUTH_UNAVAILABLE` hoặc `DATABASE_UNAVAILABLE`. Giữ phiên và cho phép thử lại. |

## Tự kiểm tra

Chạy `node --test tests/groups.test.js` trong `backend/` tại thư mục gốc StudyTalk. Sáu kịch bản ở mốc 3.3 dùng đăng ký và đăng nhập HTTP qua module Hải, mỗi test có database và khóa tạm riêng.

Để thao tác thủ công, khởi động server với **file thử mới** theo [README backend](../../backend/README.md). Chạy đoạn sau ở cửa sổ PowerShell thứ hai. Mỗi tài khoản thử dùng mật khẩu ngẫu nhiên và nhận token từ Account. Các biến chứa token chỉ dùng trong phiên PowerShell này.

```powershell
$base = 'http://127.0.0.1:8080/api'
function New-StudyTestAccount($phone, $name) {
    $body = @{ phone = $phone; displayName = $name; password = [guid]::NewGuid().ToString() }
    Invoke-RestMethod -Method Post -Uri "$base/account/register" -ContentType 'application/json' -Body ($body | ConvertTo-Json)
}
$a = New-StudyTestAccount '0000000001' 'An'
$b = New-StudyTestAccount '0000000002' 'Binh'
$c = New-StudyTestAccount '0000000003' 'Chi'
$ha = @{ Authorization = "Bearer $($a.token)" }
$hb = @{ Authorization = "Bearer $($b.token)" }
$hc = @{ Authorization = "Bearer $($c.token)" }
$group = Invoke-RestMethod -Method Post -Uri "$base/conversations" -Headers $ha -ContentType 'application/json' -Body '{"type":"GROUP","name":"Java"}'
$url = "$base/conversations/$($group.id)"
$target = "$url/members/$($b.user.id)"
Invoke-RestMethod -Method Put -Uri $target -Headers $ha
Invoke-RestMethod -Uri "$base/conversations?type=GROUP" -Headers $hb
Invoke-RestMethod -Uri "$url/members" -Headers $ha
try { Invoke-RestMethod -Uri $url -Headers $hc } catch { [int]$_.Exception.Response.StatusCode }
Invoke-RestMethod -Method Patch -Uri $url -Headers $ha -ContentType 'application/json' -Body '{"name":"XML"}'
Invoke-RestMethod -Method Delete -Uri $target -Headers $ha
Invoke-RestMethod -Uri $url -Headers $ha
```

B thấy nhóm Java có hai người. C nhận 404. Sau khi A đổi tên và xóa B, nhóm XML còn một ADMIN. Không chia sẻ nội dung biến `$a`, `$b`, `$c` hoặc header. Codex hỗ trợ Nam triển khai và kiểm thử theo [báo cáo tích hợp](integration-proposal.md).
