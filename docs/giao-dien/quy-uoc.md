# Giao diện StudyTalk · Loop 4.0

## Lựa chọn tích hợp ngày 23/12/2026

PR #17 đã đưa [giao diện Loop của Nguyễn Thành Nam](../loop-4/ARCHITECTURE.md) vào `main` tại `daa3774`. Chế độ sáng và tối áp dụng toàn ứng dụng. Các mục Auralis và Loop UI 2.0 bên dưới lưu lại quyết định ở từng giai đoạn. Khi có khác biệt về màu, chế độ hiển thị hay vị trí tab, áp dụng phần này cho Loop 4.0.

| Thành phần | Quy ước Loop và cách kiểm tra |
|---|---|
| Nhận diện | Giữ tên và logo Loop. Dùng Emerald `@color/study_primary`, sáng `#007B61` và tối `#2DD4AA`, thay cho màu chính đen của Auralis. Đọc màu từ tài nguyên theo chế độ. |
| Chủ đề | Dùng `Theme.StudyTalk` trên Material 3 DayNight, `study_design.xml` và các tài nguyên `values`, `values-night`. Thử theo hệ thống, sáng và tối từ Hồ sơ. Kiểm tra cả hộp thoại, AI, phòng chat và màn gọi sau khi đổi chế độ. |
| Điều hướng | Giữ một `MainActivity` và `FragmentManager`. `LoopDock` dùng `main_navigation.xml` theo thứ tự Trang chủ, Chat, **AI**, Nhóm, Hồ sơ. Mở Danh bạ bằng một lần chạm nút tạo chat. AI ở giữa thay vị trí Danh bạ trên thanh cũ. |
| Trở về | Ẩn thanh nổi khi bàn phím mở, trong phòng chat và màn chi tiết. Thử Back từ chi tiết, trở về Trang chủ từ tab khác, xoay màn hình và kiểm tra không tạo thêm host hoặc tab. |
| Tài khoản | Giữ ảnh bìa, ảnh đại diện, chỉnh sửa và nhận diện người gửi. Mở hộp thoại đổi mật khẩu từ Cài đặt hồ sơ qua `AccountViewModel`, kiểm tra thu hồi phiên và đổi tài khoản. |

Giữ Java, XML, View Binding và MVVM. Dùng `GroupChatContract.arguments(conversationId)` cho DIRECT và GROUP. Giữ kênh báo hiệu cuộc gọi riêng. Quick Camera nằm ngoài phạm vi. Trước khi merge, một thành viên khác cần kiểm tra ảnh sáng và tối, chuỗi Anh và Việt, cỡ chữ lớn, vùng chạm tối thiểu 48dp và màn hẹp.

## Lịch sử · Auralis

Thiết kế tham khảo là phong cách tối giản ấm áp của Auralis, được chuyển đổi phù hợp cho ứng dụng di động Android StudyTalk. Đọc kèm **[../dong-nhat-4-nhanh.md](../dong-nhat-4-nhanh.md)** để xem đầy đủ các điểm lệch hiện tại giữa 4 nhánh và checklist sửa cho từng màn hình.

## 1. Bảng tài nguyên chuẩn & Quy tắc Theme toàn ứng dụng

Các màu và khoảng cách nằm trong `android/app/src/main/res/values/study_design.xml`; theme gốc nằm trong `values/themes.xml`. Mọi màn hình dùng tài nguyên chung, không tự đặt mã màu riêng.

| Vai trò | Tên tài nguyên | Giá trị | Ánh xạ Material 3 trong `Theme.StudyTalk` |
| --- | --- | --- | --- |
| Nền trang | `study_background` | `#F7F7F5` | `android:colorBackground`, `colorSurface` |
| Nền nhóm / vùng phụ | `study_panel` | `#F3F2EF` | `colorSurfaceVariant`, `colorSecondaryContainer` |
| Thẻ nổi (Card) | `study_card` | `#FCFCFB` | `colorSurfaceContainerLow`, `colorSurfaceContainerHigh` |
| Đường viền mảnh | `study_border` | `#E7E7E4` | `colorOutlineVariant` |
| Nút chính / chữ chính | `study_primary` / `study_text` | `#111111` | `colorPrimary`, `colorOnSurface`, `colorOnSecondaryContainer` |
| Chữ trên nút chính | `study_on_primary` | `#FFFFFF` | `colorOnPrimary` |
| Chữ phụ / chú thích | `study_secondary` | `#616161` | `colorSecondary`, `colorOnSurfaceVariant` |
| Lỗi / cảnh báo | `study_error` | `#BA1A1A` | `colorError` |

- **Xóa màu tím mặc định của Material 3:** Ánh xạ đầy đủ các thuộc tính container/outline vào `Theme.StudyTalk` (`values/themes.xml`) để `BottomNavigationView`, `MaterialAlertDialogBuilder` và cả 4 tab đồng bộ tông giấy ấm – đen trắng của Auralis.
- **Quy tắc Sáng / Tối đồng nhất:** Ứng dụng chuẩn hóa **chế độ Sáng (Light Mode)** đồng bộ trên toàn bộ `MainActivity`, Toolbar, `BottomNavigationView` và cả 4 tab. Tuyệt đối không bật `values-night` cục bộ cho riêng một Fragment khiến khung ngoài sáng trắng còn ruột bên trong tối đen; nếu nhóm quyết định hỗ trợ Dark Mode về sau thì phải mở đồng bộ ở cấp `Theme.StudyTalk` cho toàn ứng dụng.
- **Kích thước & chữ:** Khoảng cách chuẩn `8dp` (`study_space_small`), `16dp` (`study_space_medium`), `24dp` (`study_space_large`); bo góc thẻ `24dp` (`study_corner_card`), ô nhập và nút bấm `12dp` (`study_corner_control`). Dùng font `sans` / `sans-serif-medium` hệ thống, đơn vị chữ `sp`, vùng chạm tối thiểu `48dp × 48dp`.

## 2. Cấu trúc màn hình thống nhất (5 tab cùng một ngôn ngữ)

1. **Thanh tiêu đề màn hình:** Tiêu đề rõ ràng (`HeadlineSmall` / `sans-serif-medium`, `#111111`) bên trái + nút icon hành động phụ/làm mới (`48dp × 48dp`, có `contentDescription` và `tooltipText`) bên phải.
2. **Tiến trình & Thông báo trạng thái:** Thanh `LinearProgressIndicator` mảnh ngay dưới tiêu đề khi đang xử lý mạng; hộp thông báo trạng thái/lỗi nền `#F3F2EF` viền `1dp #E7E7E4` bo `12dp` (`accessibilityLiveRegion="polite"`), chữ lỗi màu `@color/study_error`.
3. **Thẻ nội dung (Card) & Ô nhập:** Đặt các cụm nhập liệu/hồ sơ/thông tin trong `MaterialCardView` nền `#FCFCFB`, viền `1dp #E7E7E4`, `cardElevation="0dp"`, bo `24dp`. Ô nhập dùng `TextInputLayout` OutlinedBox bo `12dp` có nhãn gợi ý rõ ràng; nút chính nền `#111111` chữ `#FFFFFF` bo `12dp`, nút phụ dùng viền OutlinedButton bo `12dp`. Không đặt nút không có tác dụng.
4. **Danh sách & Vòng tròn Avatar chữ cái đầu:** Mọi danh sách người dùng, liên hệ, thành viên nhóm, hội thoại dùng `RecyclerView` + `ListAdapter` kèm **vòng tròn Avatar `48dp`** nền `#F3F2EF` hiển thị chữ cái đầu viết hoa của tên, dòng tiêu đề rõ và trạng thái rỗng (`empty state`) dễ hiểu.
5. **Bong bóng Chat (`ChatFragment`):**
   - Tin gửi (bên phải): nền `#111111`, chữ `#FFFFFF`, kèm thời gian và trạng thái (`Đang gửi…`, `Đã gửi`, `Lỗi · Thử lại`).
   - Tin nhận & Trợ lý AI trong phòng chat (bên trái): nền thẻ `#FCFCFB`, viền `1dp #E7E7E4`, chữ `#111111`, hiện tên người gửi (trong nhóm) hoặc nhãn `Trợ lý AI`.
6. **Luồng mở ứng dụng & Điều hướng (Trang chủ thực tế):**
   - Dùng bộ icon vector `24dp` nét đồng bộ cho `res/menu/main_navigation.xml` thay cho các icon `@android:drawable/ic_menu_*` cũ.
   - Khi **chưa đăng nhập (`SIGNED_OUT` / `REJECTED`)**: giữ người dùng ở màn Đăng nhập/Đăng ký sạch sẽ, ẩn hoặc khóa chuyển sang các tab dữ liệu riêng tư.
   - Khi phiên đã được xác nhận `VALID`, mở **Trang chủ bảng tin học tập**; Trò chuyện, Danh bạ, Nhóm & AI và Tài khoản là các tab riêng. Giữ tab đang xem khi xoay màn hình. Lúc ngoại tuyến báo đúng trạng thái, không khẳng định có cache bảng tin khi chưa triển khai.
7. **Đa ngôn ngữ, Bàn phím & Khả năng truy cập:** Mọi văn bản khai báo song song trong `values/` (Anh) và `values-vi/` (Việt); cuộn mượt với `NestedScrollView` / xử lý đệm bàn phím IME khi xoay ngang và trên màn hình nhỏ (`Small Phone`).

## 3. Nhiệm vụ đồng bộ giao diện theo từng nhánh

| Thành viên (Nhánh) | Việc cần áp dụng để đồng nhất giao diện toàn app |
| --- | --- |
| Hải (`thanh-hai`) | Sau khi `merge origin/main`: bọc form Đăng nhập/Đăng ký/Hồ sơ trong `MaterialCardView` bo `24dp`, input bo `12dp`, nút `48dp`, thêm `LinearProgressIndicator` và vòng tròn Avatar chữ cái đầu ở màn Hồ sơ; giữ nguyên logic `Session` / `recheckSession()`. |
| Huy (`gia-huy`) | Bổ sung vòng tròn Avatar chữ cái đầu `48dp` + ô lọc nhanh cho Danh bạ & Hội thoại `DIRECT`; phối hợp đồng bộ `Theme.StudyTalk`, icon vector `BottomNavigationView` và luồng mở Trang chủ Hội thoại khi đã đăng nhập. |
| Nhân (`hieu-nhan`) | Sau khi `merge origin/main`: xây dựng `ChatFragment` theo đúng bảng màu Auralis, 2 kiểu bong bóng gửi/nhận, thanh tiêu đề phòng chat có Avatar, ô soạn tin + đính kèm tệp và trạng thái đang tải/rỗng/lỗi gửi lại. |
| Nam (`thanh-nam`) | Thêm nút mở Chat nhóm từ `GroupInfoFragment` (`GroupChatContract`); đồng bộ style dùng chung và cấu hình `values-night` với `Theme.StudyTalk` để không lệch chế độ Sáng/Tối với `MainActivity`. |

## 4. Đồng bộ Git trước và sau khi sửa giao diện

```bash
git switch ten-nhanh-cua-ban
git fetch origin
git merge origin/main
```

Thay `ten-nhanh-cua-ban` bằng `thanh-hai`, `gia-huy`, `hieu-nhan` hoặc `thanh-nam`. Sau khi chỉnh giao diện, kiểm tra cả tiếng Việt/tiếng Anh, màn nhỏ, xoay ngang, chạy `gradlew.bat testDebugUnitTest lintDebug assembleDebug` và đính kèm ảnh chụp màn hình vào PR để thành viên khác review trước khi merge vào `main`.


## Loop UI 2.0 · Bản thử tại StudyTalk-UI

Phạm vi riêng của bản Loop do Nam yêu cầu, chưa xác nhận đã vào main. Dùng Material 3 DayNight, Java, XML và View Binding. Dock 5 mục theo thứ tự Trang chủ, Chat, AI, Nhóm, Hồ sơ, ẩn trong phòng tin và màn chi tiết. Danh bạ ở nút nổi Chat. Trang chủ mở biểu mẫu bằng bảng trượt. Nhóm chỉ quản lý nhóm học. Loop AI dùng tab riêng và giữ xác nhận trước khi chia sẻ. Chủ hồ sơ chọn ảnh bằng trình chọn ảnh hệ thống, bìa 2:1, avatar 1:1. Cài đặt lưu giao diện theo hệ thống, sáng hoặc tối. Tránh hiệu ứng mờ theo từng dòng, lấy ảnh thu nhỏ và giới hạn bộ nhớ theo phiên. Giữ cả tiếng Việt và tiếng Anh.
