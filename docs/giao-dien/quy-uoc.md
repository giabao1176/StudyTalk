# Giao diện chung StudyTalk — cảm hứng Auralis

Thiết kế tham khảo là trang web Auralis do Gia Huy cung cấp. StudyTalk là app Android chat học tập: giữ tinh thần tối giản, nền sáng ấm, chữ tối, khối bo tròn và ít bóng; bố cục, cỡ chữ và nội dung được điều chỉnh cho màn hình điện thoại. Đây là phương án theo yêu cầu Gia Huy, cần nhóm review khi tích hợp.

## Tài nguyên đã có

Các màu và khoảng cách nằm trong `android/app/src/main/res/values/study_design.xml`; theme và nút mặc định nằm trong `values/themes.xml`. Dùng tài nguyên chung thay vì viết lại mã màu. Theme hiện dùng chế độ sáng; chưa có thiết kế tối, không tuyên bố hỗ trợ dark mode.

| Vai trò | Tên tài nguyên | Giá trị |
| --- | --- | --- |
| Nền | `study_background` | `#F7F7F5` |
| Nền nhóm nội dung | `study_panel` | `#F3F2EF` |
| Thẻ | `study_card` | `#FCFCFB` |
| Đường viền | `study_border` | `#E7E7E4` |
| Nút chính / chữ chính | `study_primary` / `study_text` | `#111111` |
| Chữ trên nút chính | `study_on_primary` | `#FFFFFF` |
| Chữ phụ | `study_secondary` | `#616161` |
| Lỗi | `study_error` | `#BA1A1A` |

Khoảng cách thường dùng là 8, 16 và 24dp qua `study_space_small`, `study_space_medium`, `study_space_large`; bo góc thẻ 24dp, điều khiển 12dp. Đây là kích thước cho mobile, không sao chép cỡ 84px và khoảng trắng lớn của website. Phông hiện tại là `sans` hệ thống; Auralis tham khảo dùng Geist/Inter nhưng dự án chưa thêm font đó. Các hiệu ứng màu của mẫu chỉ là gợi ý trang trí, không cần thiết cho thao tác chính.

## Quy tắc khi làm màn hình

- Mỗi màn hình có tiêu đề rõ ràng, nội dung chính dễ đọc, khoảng đệm khoảng 16dp; dùng `sp` cho chữ. Dùng Material text appearance; ưu tiên trọng lượng chữ hơn là phóng tiêu đề quá lớn.
- Nút chính nền tối, chữ sáng, bo 12dp, vùng chạm ít nhất 48dp. Nút phụ dùng kiểu viền Material; ô nhập cần nhãn, nội dung gợi ý và lỗi rõ ràng. Không đặt nút không có tác dụng.
- Thẻ sáng đặt trên nền ấm, đường viền mảnh; danh sách có trạng thái rỗng và phân cách rõ. Hiển thị tiến trình, lỗi và thử lại khi có thao tác mạng.
- Chat: tin gửi nền tối chữ sáng, tin nhận nền thẻ chữ tối; căn hai phía, có thời gian/trạng thái dễ đọc. Hai kiểu phải được Nhân và cả nhóm kiểm tra trước khi chốt chi tiết.
- Văn bản giao diện có tài nguyên tiếng Anh và tiếng Việt tương ứng; không viết cứng. Nút biểu tượng có mô tả accessibility. Kiểm tra màn nhỏ, xoay ngang, tăng cỡ chữ và độ tương phản.

## Áp dụng cho từng phần

| Thành viên | Việc khi áp dụng |
| --- | --- |
| Hải | Áp dụng theme, nút và ô nhập chung cho đăng nhập, đăng ký, hồ sơ; giữ logic xác thực hiện có. |
| Huy | Áp dụng cho danh bạ, tìm người và danh sách hội thoại; duy trì trạng thái rỗng/lỗi. |
| Nhân | Dùng theme chung cho danh sách tin và màn chat; thiết kế hai kiểu bong bóng theo quy tắc trên. |
| Nam | Áp dụng cho danh sách, tạo/sửa nhóm và trợ lý AI; giữ các trạng thái và thao tác đã có. |

Nhánh `gia-huy` đang chứa bộ tài nguyên này. Để các nhánh khác có cùng phiên bản, cần đưa thay đổi dùng chung vào `main` qua PR và review, sau đó mỗi bạn đồng bộ `main` vào nhánh của mình; tự chỉnh phần màn hình của mình và xử lý xung đột cùng người liên quan. Việc có tài liệu/theme trên nhánh này chưa có nghĩa các nhánh khác đã được cập nhật.
