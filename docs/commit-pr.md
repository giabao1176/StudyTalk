# Quy ước commit và pull request

Áp dụng cho StudyTalk. Đọc thêm [AGENTS.md](../AGENTS.md), [phân công](phan-cong.md) và [quy ước giao diện](giao-dien/README.md).

## Tiêu đề

Dùng cùng định dạng cho commit tự viết và tiêu đề PR:

```text
[dd/mm/yyyy] - Author - Action - Description
```

- Ngày là ngày tạo commit hoặc PR, ví dụ `[08/12/2026]`.
- Author dùng một trong bốn tên không dấu: `ThanhHai`, `GiaHuy`, `HieuNhan`, `ThanhNam`. Tên trong tiêu đề không thay thế thông tin tác giả thực tế của Git.
- Action: `Fix` sửa lỗi; `Improve` cải thiện chức năng có sẵn; `Add` thêm chức năng; `Refactor` thay cấu trúc không đổi hành vi; `Docs` sửa tài liệu; `Test` thêm/sửa kiểm thử; `Merge` cho commit gộp thủ công khi cần.
- Description ngắn bằng tiếng Anh, bắt đầu bằng động từ và nêu hành vi hoặc thành phần thay đổi.

```text
[08/12/2026] - ThanhHai - Add - Create login screen
[08/12/2026] - GiaHuy - Docs - Define collaboration conventions
[08/12/2026] - HieuNhan - Test - Verify message sending states
[08/12/2026] - ThanhNam - Add - Create group screen
```

Một commit ưu tiên một mục đích. Tiêu đề và tác giả phải phản ánh người thực sự làm; ghi rõ phần có dùng AI theo quy định nhóm. Không sửa commit lịch sử của người khác để đồng nhất mẫu.

## Chuẩn bị thông tin Git cho từng thành viên

Mỗi người cấu hình tên và email **của chính mình** trên máy của mình. Email nên là email đã thêm và xác minh trong tài khoản GitHub, hoặc địa chỉ GitHub `noreply` của người đó, để GitHub nhận diện đóng góp. Không dùng tên/email của bạn khác. Các lệnh sau chạy trong thư mục gốc repository; thay phần trong dấu ngoặc kép bằng thông tin của bạn:

```bash
git config --local user.name "Tên của bạn"
git config --local user.email "email GitHub của bạn"
git config --local --get user.name
git config --local --get user.email
```

`--local` chỉ áp dụng cho bản clone hiện tại. Người làm và thông tin tác giả của commit phải đúng thực tế; trường `Author` trong tiêu đề là quy ước đọc nhanh, còn Git lưu tác giả và thời điểm commit riêng. Không chia sẻ mật khẩu hoặc token qua chat.

## Ví dụ commit và push

Giả sử Gia Huy đang làm trên nhánh `gia-huy`, ngày hiện tại là 08/12/2026 và chỉ thay đổi tài liệu phân công:

```bash
git status
git add docs/phan-cong.md
git diff --cached --name-status
git diff --cached
git commit -m "[08/12/2026] - GiaHuy - Docs - Update team assignments"
git push -u origin gia-huy
```

Các bạn khác thay tên, ngày, nội dung và nhánh bằng công việc thực tế. `git commit` lưu một bản thay đổi trên máy; `git push` đưa những commit đó lên nhánh GitHub. **Push không tạo một tiêu đề riêng**: thông tin ngày, tác giả và nội dung nằm trong các commit được push. Xem lại commit bằng `git log -1 --format=fuller` trước khi đẩy. Không thay đổi commit cũ của người khác.

## Nhánh và PR

Mỗi bạn làm trên nhánh cá nhân trong [phân công](phan-cong.md), rồi mở PR trực tiếp vào `main`. Chọn người khác review, sửa góp ý, kiểm tra và merge theo thống nhất nhóm. Ưu tiên chỉ dùng bốn nhánh cá nhân và `main`; không tự tạo thêm nhánh cho tác vụ. Đồng bộ `origin/main` vào nhánh của mình trước khi tích hợp, xử lý conflict và kiểm tra lại.

Trong PR ghi: **Mục đích**; **Thay đổi** và luồng ảnh hưởng; **Kiểm chứng** gồm lệnh/kịch bản, kết quả thực tế, phần chưa chạy hoặc bị chặn; ảnh nếu thay đổi giao diện; ghi nhận việc dùng AI khi có.

Ví dụ PR được tạo ngày 08/12/2026: `[08/12/2026] - GiaHuy - Add - Implement contact search`. Ngày trong tiêu đề PR là ngày mở PR, có thể khác ngày của các commit bên trong. Trước khi merge, reviewer cần đối chiếu tác giả, nhánh đích `main`, thay đổi và kết quả kiểm chứng.

Đây là quy ước nhóm được ghi trong tài liệu. GitHub **chưa tự kiểm tra hay chặn** tiêu đề sai định dạng; nhóm cần tự kiểm tra khi review. Có thể bổ sung kiểm tra tự động sau khi cả nhóm thống nhất.

## Rà file trước khi đưa lên GitHub

```bash
git diff --cached --name-status
git diff --cached
git fetch origin
git diff --name-status origin/main...HEAD
```

Kiểm tra tab **Files changed** của PR sau mỗi lần cập nhật. Không đưa `.env`, mật khẩu, token, keystore, dữ liệu cá nhân, `local.properties`, thư mục build hay `node_modules` lên Git. Nếu dữ liệu nhạy cảm đã được theo dõi, thông báo nhóm để xử lý phù hợp; không tự viết lại lịch sử hoặc xóa file của người khác. Tuân theo `.gitignore` và `AGENTS.md`.
