# Đề xuất tích hợp Groups · Giai đoạn 3.1

## Điểm xuất phát trên nhánh `thanh-nam`

Khi mở tab Nhóm, Android tạo `GroupsViewModel` bằng constructor không tham số. Constructor này chọn `SampleGroupRepository`. Các Fragment lấy cùng ViewModel theo Activity nên cùng thấy danh sách và bản nháp khi xoay máy. Nhóm và bốn học viên mẫu chỉ tồn tại trong bộ nhớ của phiên ứng dụng. Xem [báo cáo giai đoạn 2](../groups-giai-doan-2.md).

`GroupRepository` mô tả bảy thao tác màn hình cần dùng: đọc danh sách nhóm, đọc một nhóm, đọc ID ứng viên, tạo nhóm, đổi tên, thêm và xóa thành viên. Constructor thứ hai của ViewModel nhận interface này. Trong unit test, một fake cung cấp dữ liệu và kết quả cho từng tình huống. Khi thao tác thành công, ViewModel đọc lại danh sách rồi phát qua `LiveData`. Khi bị từ chối, màn hình nhận mã lỗi và giữ danh sách trước đó.

Interface hiện trả kết quả đồng bộ, dùng `SampleGroup` và ID `int` cục bộ. Mã lỗi mô tả các trường hợp của prototype. Muốn đọc dữ liệu thật, nhóm cần thiết kế lại cách trả kết quả bất đồng bộ, trạng thái tải, lỗi phiên và lỗi mạng trước khi nối nguồn dữ liệu vào ViewModel. Dự án mới có [phác thảo API](../api-contract.md) và [thư mục dành cho backend](../../backend/README.md).

## Các đề xuất chờ cả nhóm duyệt

| Phần phối hợp | Đề xuất để thảo luận | Quyết định cần chốt |
| --- | --- | --- |
| Account và Groups | Lấy người dùng hiện tại và phiên đăng nhập từ Account. Khi đổi tài khoản, bỏ dữ liệu Groups của phiên cũ. Backend xác định người thực hiện từ phiên đã xác thực. | Nơi lấy phiên, kiểu `userId`, cách báo hết phiên và phạm vi cache theo tài khoản. |
| Contacts và Groups | Contacts cung cấp ID và tên hiển thị của từng ứng viên. Groups lọc theo tên để hiển thị và dùng ID để phân biệt hai người trùng tên. | Chọn từ danh bạ hay tìm toàn hệ thống, cách tìm kiếm, phân trang và xử lý tài khoản hết khả dụng. |
| Conversation và Membership | Xem một nhóm như một `Conversation` loại nhóm. Đổi tên cập nhật tên hội thoại. Mỗi `Membership` gắn một người với hội thoại. Thêm hoặc xóa thành viên cập nhật quan hệ đó và số thành viên. Tạo nhóm cùng danh sách thành viên trong một thao tác toàn vẹn. | Kiểu và nguồn cấp ID, quan hệ giữa `groupId` và `conversationId`, tên trường, người tạo có tự tham gia hay không, quy tắc cho thành viên cuối. Mô hình và cách lưu trong database đều đang mở. |
| Quyền quản trị | Backend kiểm tra quyền với từng thao tác đọc, đổi tên, thêm và xóa. Hai màn hình Groups và Chat cần phản ánh việc tài khoản vừa bị xóa khỏi nhóm. | Ai được quản lý, có được tự xóa hoặc xóa người tạo hay không, quyền đọc lịch sử và nhận sự kiện sau khi rời nhóm. |
| Groups, Contacts và Chat | Đề xuất hai điểm vào dùng chung một cách mở Chat bằng `conversationId` do backend cấp. Chat đọc ID từ arguments và tải đúng hội thoại sau khi xoay. Tab Chat hiện mở `new ChatFragment()` chưa kèm ID. | Thống nhất kiểu ID, khóa arguments, nơi điều phối điều hướng, hành vi khi thiếu ID hoặc mất quyền với người phụ trách Chat và danh sách hội thoại. |
| API Groups | Cần các thao tác lấy danh sách, xem chi tiết và thành viên, tạo nhóm, đổi tên, thêm và xóa người. Server trả trạng thái đã lưu để Groups và danh sách hội thoại có thể cập nhật cùng kết quả. | Backend, database, đường dẫn, phương thức, xác thực, request/response, lỗi, phân trang và xử lý yêu cầu gửi lại sau timeout. |

## Thứ tự tích hợp và tiêu chí kiểm tra sau khi được duyệt

1. **Chốt hợp đồng.** Nhóm cùng ghi ví dụ thành công và lỗi cho từng thao tác vào tài liệu API chung. Thử trên giấy các trường hợp hai nhóm trùng tên, hai người trùng tên, thêm trùng, thiếu quyền và gửi lại yêu cầu tạo nhóm.
2. **Nối dữ liệu thật.** Sau khi có API chạy được, Nam bổ sung nguồn dữ liệu bất đồng bộ và cấp repository qua `ViewModelProvider.Factory` theo Activity. Kiểm tra tải chậm, xoay lúc đang tải, mất mạng và hết phiên. Giao diện chỉ báo thành công khi thao tác có kết quả xác nhận.
3. **Kiểm tra liên tính năng bằng hai tài khoản.** Tạo nhóm, đổi tên, thêm rồi xóa một người. Đối chiếu tên và số thành viên giữa Groups và danh sách hội thoại. Mở Chat từ cả hai màn hình và kiểm tra cùng một `conversationId`. Dùng tài khoản đã bị xóa để kiểm tra backend từ chối thao tác theo quyền đã chốt.
4. **Phối hợp realtime và gửi lại với Chat.** Nam và Nhân thống nhất cách thông báo thay đổi thành viên, kiểm tra quyền khi kết nối lại và dùng lại cùng `clientMessageId` khi gửi lại một tin. Tiêu chí là một tin xuất hiện đúng một lần và người mất quyền ngừng nhận sự kiện theo quy tắc đã duyệt.

**Khai báo AI giai đoạn 3.1.** Codex hỗ trợ đọc mã Groups, tách interface, bổ sung constructor nhận repository, viết unit test với fake và soạn đề xuất này. Các quyết định tích hợp trong bảng cần được nhóm xem xét trước khi triển khai.
