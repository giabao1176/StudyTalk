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

## Nhánh và PR

Mỗi bạn làm trên nhánh cá nhân trong [phân công](phan-cong.md), rồi mở PR trực tiếp vào `main`. Chọn người khác review, sửa góp ý, kiểm tra và merge theo thống nhất nhóm. Phần việc lớn có thể chia nhánh nhỏ nếu cả nhóm đồng ý; PR vẫn nêu rõ nhánh đích.

Trong PR ghi: **Mục đích**; **Thay đổi** và luồng ảnh hưởng; **Kiểm chứng** gồm lệnh/kịch bản, kết quả thực tế, phần chưa chạy hoặc bị chặn; ảnh nếu thay đổi giao diện; ghi nhận việc dùng AI khi có.

## Rà file trước khi đưa lên GitHub

```bash
git diff --cached --name-status
git diff --cached
git fetch origin
git diff --name-status origin/main...HEAD
```

Kiểm tra tab **Files changed** của PR sau mỗi lần cập nhật. Không đưa `.env`, mật khẩu, token, keystore, dữ liệu cá nhân, `local.properties`, thư mục build hay `node_modules` lên Git. Nếu dữ liệu nhạy cảm đã được theo dõi, thông báo nhóm để xử lý phù hợp; không tự viết lại lịch sử hoặc xóa file của người khác. Tuân theo `.gitignore` và `AGENTS.md`.
