# Trang chủ bảng tin học tập

Theo yêu cầu mới, mọi tài khoản StudyTalk đã đăng nhập có thể đọc bài và trả lời trên cùng backend. Trang Trò chuyện vẫn là một tab riêng. Phần này đang phát triển trên `gia-huy`; chỉ coi là có trên `main` sau khi PR được merge.

## Luồng người dùng

- Sau đăng nhập, Trang chủ hiển thị các bài mới trước; người dùng có thể hỏi bài, đánh dấu nội dung chia sẻ AI, xem và viết trả lời. Bấm **Làm mới** để tải lại và **Bài cũ hơn** để xem trang tiếp.
- Trong Trợ lý AI, nút chia sẻ chỉ đưa câu hỏi và câu trả lời được chọn vào **bản nháp**. Người dùng có thể sửa trước khi đăng. Mỗi bài giới hạn 4.000 mã Unicode; nếu đoạn AI dài hơn cần tự rút gọn. Không tự gửi toàn bộ lịch sử AI.
- Khi bấm Đăng, ứng dụng yêu cầu xác nhận rằng mọi tài khoản đăng nhập có thể đọc nội dung. Chỉ đưa dữ liệu được phép chia sẻ vào bảng tin.

## Dữ liệu và API

Backend tạo `feed_posts` và `feed_replies` chung trong SQLite của StudyTalk. `author_id` tham chiếu `account_users`; không gửi token hay thông tin riêng của người khác trong phản hồi. Trên database cũ, `open.js` sao lưu bằng `VACUUM INTO` với hậu tố `.before-feed-<UUID>.sqlite` rồi tạo bảng trong transaction. Bản sao chứa dữ liệu nhạy cảm, để trên máy, không commit.

API yêu cầu `Authorization: Bearer`, chỉ cho tài khoản đã đăng nhập. Các endpoint đặt dưới `/api/feed`:

| Phương thức | Mục đích |
| --- | --- |
| `GET /posts?before=<id>` | Tải tối đa 30 bài, mới trước; `nextCursor` dùng để xem trang sau. |
| `POST /posts` | `{id, kind, body}` với UUID do client tạo, kind `QUESTION` hoặc `AI_SHARE`, nội dung 1–4.000 mã Unicode. Gửi lại cùng ID, tác giả và nội dung trả 200; xung đột trả 409. |
| `GET /posts/{id}/replies` | Tối đa 100 trả lời, cũ trước. |
| `POST /posts/{id}/replies` | `{id, body}`; gửi lại cùng ID/tác giả/bài/nội dung không tạo trùng. Tối đa 100 trả lời mỗi bài. |
| `DELETE /posts/{id}` | Chỉ tác giả được xóa, kèm các trả lời; Android yêu cầu xác nhận trước khi xóa. |

## Giới hạn và việc tiếp theo

Chưa có ảnh/tệp, lượt thích, sửa bài, báo cáo nội dung, lọc nội dung, thông báo realtime hoặc Room cache cho bảng tin. Làm mới thủ công để xem bài và trả lời mới. Sau khi tiến trình Android bị kết thúc, bản nháp và khóa gửi lại chưa được lưu bền vững. Hiện chưa có phân quyền theo nhóm, bài viết hiển thị cho mọi tài khoản đăng nhập. Nếu kết nối các máy tính khác nhau, cần dùng cùng backend; không dùng SQLite/Git để đồng bộ dữ liệu trực tiếp.

Gia Huy phụ trách toàn bộ bảng tin: giao diện, bài đăng, trả lời, chia sẻ AI, API, dữ liệu và kiểm thử. Nhiệm vụ hiện có của Hải, Nhân và Nam giữ nguyên; không tự giao phần bảng tin cho các bạn. Mọi thay đổi API/schema phải cập nhật hợp đồng và kiểm thử, giữ nguyên quyền truy cập và dữ liệu cũ.
