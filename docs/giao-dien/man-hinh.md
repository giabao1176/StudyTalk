# Danh sách màn hình & Yêu cầu đồng nhất giao diện

Đọc kèm [quy-uoc.md](quy-uoc.md) và [../dong-nhat-4-nhanh.md](../dong-nhat-4-nhanh.md) trước khi thiết kế hoặc chỉnh sửa layout XML.

Trang chủ trên nhánh phát triển là bảng tin học tập; sau đăng nhập ứng dụng mở tab này, còn Trò chuyện là tab riêng. Bài hiển thị cho mọi tài khoản đã đăng nhập và người dùng xác nhận trước khi đăng. Ảnh bàn học ở màn đăng nhập/đăng ký được tạo bằng AI, là ảnh trang trí. Chỉ coi các thay đổi này có trên main sau khi PR được merge.

| Phụ trách (Nhánh) | Màn hình & Thành phần | Chuẩn bàn giao đồng nhất theo Auralis |
| --- | --- | --- |
| Khung chung (`gia-huy` phối hợp cả nhóm) | `MainActivity`, `Theme.StudyTalk`, `BottomNavigationView`, luồng mở Trang chủ | Ánh xạ đủ token màu Auralis vào `Theme.StudyTalk` (xóa ám tím Material 3), thống nhất Light Mode toàn app, thay 4 icon vector `24dp` đồng bộ; chưa đăng nhập hướng về màn Đăng nhập, đã đăng nhập mở màn Hội thoại/Trang chủ. |
| Nguyễn Thanh Hải (`thanh-hai`) | Đăng nhập, Đăng ký, Hồ sơ cá nhân (`AccountFragment`) | Bọc form trong `MaterialCardView` bo `24dp` viền `#E7E7E4`, ô nhập Outlined bo `12dp`, nút `48dp`, thanh `LinearProgressIndicator` khi tải, vòng tròn Avatar chữ cái đầu `48dp` khi xem Hồ sơ; giữ nguyên `Session` & `recheckSession()`. |
| Đặng Gia Huy (`gia-huy`) | Danh bạ, Tìm người theo SĐT, Danh sách hội thoại `DIRECT` (`ContactsFragment`) | Thẻ tìm kiếm Auralis, banner trạng thái/ngoại tuyến, vòng tròn Avatar chữ cái đầu `48dp`, ô lọc nhanh danh bạ đã lưu, trạng thái rỗng/lỗi/rate-limit, mở phòng Chat qua `GroupChatContract.CONVERSATION_ID`. |
| Nguyễn Hiếu Nhân (`hieu-nhan`) | Phòng Chat chung cho cả `DIRECT` & `GROUP` (`ChatFragment`) | Thanh đầu phòng chat có tên & Avatar, `RecyclerView` bong bóng 2 phía (`#111111` chữ trắng cho tin gửi; thẻ `#FCFCFB` viền `#E7E7E4` cho tin nhận/AI), trạng thái gửi/thử lại, gửi ảnh/âm thanh/tệp, cuộn mượt với bàn phím & xoay ngang. |
| Nguyễn Thành Nam (`thanh-nam`) | Danh sách nhóm, Tạo/Chi tiết nhóm, Trợ lý AI (`GroupsFragment`, `AssistantFragment`) | Thêm nút mở phòng Chat nhóm qua `GroupChatContract`, đồng bộ `Theme.StudyTalk.Groups` / `values-night` khớp chế độ Sáng/Tối của `MainActivity`, chuẩn bị điểm tích hợp AI dùng chung trong hội thoại sau khi Chat hoàn tất. |

Khi mở PR có thay đổi giao diện, kiểm tra trên cả tiếng Anh (`values/`) và tiếng Việt (`values-vi/`), thử trên máy ảo màn nhỏ (`Small Phone`), xoay ngang màn hình và đính kèm ảnh chụp thực tế để nhóm review chéo.
