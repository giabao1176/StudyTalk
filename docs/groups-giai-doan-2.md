# Quản lý thành viên StudyTalk giai đoạn 2

> Tài liệu lịch sử của prototype tại `dabe8ed`. Các liên kết Java trỏ đến phiên bản mẫu. Xem [hướng dẫn tích hợp hiện tại](groups/handover.md) để chạy với Account và dữ liệu thật.

Phần Groups của Nguyễn Thành Nam trên nhánh `thanh-nam` cho phép tạo nhóm mẫu, mở thông tin nhóm, đổi tên, tìm kiếm, thêm và xóa thành viên. Màn hình danh sách và màn hình thông tin đọc cùng dữ liệu. Khi một thành viên được thêm hoặc xóa, tổng thành viên trên cả hai màn hình đổi theo.

## Dữ liệu và quy tắc demo

- Có bốn học viên mẫu với ID từ 1 đến 4. Mỗi nhóm có ID riêng trong phiên sử dụng. Hai nhóm có thể cùng tên và vẫn được sửa độc lập.
- Tạo nhóm cần một tên hợp lệ và ít nhất một học viên. Sau khi tạo, có thể xóa đến người cuối cùng. Nhóm rỗng vẫn giữ tên, ID và có thể nhận thành viên mới.
- Thẻ **Thành viên** tìm trong người đã tham gia. Thẻ **Thêm thành viên** tìm trong số học viên mẫu còn lại. Repository cũng kiểm tra trùng ID nếu có hai yêu cầu thêm cùng người. Số thứ tự hiển thị là số của học viên mẫu.
- Dữ liệu nằm trong bộ nhớ của Activity, giữ được khi đổi tab hoặc xoay máy. Khi phiên Activity kết thúc hoặc tiến trình bị hệ thống hủy, danh sách sẽ bắt đầu lại. Hai thiết bị chạy hai phiên độc lập.
- Các thao tác quản lý dùng để demo cục bộ. Vai trò quản trị viên, xác thực, quyền thành viên và hợp đồng API còn chờ nhóm thống nhất. AI và WebSocket thuộc giai đoạn sau.

## Tệp Java và trách nhiệm

Cột thay đổi so với bản giai đoạn 1 có sẵn trong thư mục làm việc. Một số tệp của giai đoạn 1 vốn chưa được Git theo dõi.

| Tệp | Giai đoạn 2 | Trách nhiệm |
| --- | --- | --- |
| [SampleGroup.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/data/groups/SampleGroup.java) | Dùng lại | Đại diện cho một phiên bản của nhóm gồm ID, tên và danh sách ID thành viên. Hàm khởi tạo sao chép danh sách và chỉ cho phép đọc. |
| [SampleGroupRepository.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/data/groups/SampleGroupRepository.java) | Sửa | Sở hữu các nhóm và bốn ID học viên mẫu. Kiểm tra tên, ID, thành viên trùng và thành viên cần xóa. Khi sửa thành công, thay đối tượng nhóm ở đúng vị trí trong danh sách. |
| [GroupsViewModel.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupsViewModel.java) | Sửa | Giữ Repository và bản nháp tạo nhóm trong phạm vi Activity. Sau thao tác thành công, phát danh sách mới qua LiveData để các màn hình cùng cập nhật. |
| [GroupsFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupsFragment.java) | Sửa | Là điểm vào tab Nhóm & AI. Chứa vùng điều hướng riêng cho danh sách và thông tin nhóm. |
| [GroupListFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupListFragment.java) | Mới | Tiếp nhận mã danh sách và tạo nhóm từ GroupsFragment của giai đoạn 1. Bấm thẻ nhóm sẽ mở màn hình chi tiết bằng ID và lưu màn hình trước vào ngăn xếp quay lại. |
| [GroupListAdapter.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupListAdapter.java) | Sửa | Gắn tên và tóm tắt thành viên vào từng thẻ. DiffUtil nhận biết cùng nhóm qua ID. Thẻ chuyển ID của nhóm được bấm đến Fragment. |
| [GroupListHeaderAdapter.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupListHeaderAdapter.java) | Mới | Hiển thị tiêu đề, nút tạo nhóm và thông báo rỗng trong hàng đầu tiên. Header cuộn cùng các nhóm, kể cả trên màn hình ngang. |
| [CreateGroupDialogFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/CreateGroupDialogFragment.java) | Sửa | Hiển thị form giai đoạn 1, chuyển tên và lựa chọn sang ViewModel, giữ form mở nếu dữ liệu sai. Giai đoạn 2 dùng chung cách theo dõi văn bản và tạo layout theo theme của hộp thoại. |
| [GroupMemberAdapter.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupMemberAdapter.java) | Dùng lại | Hiển thị các checkbox chọn học viên khi tạo nhóm. Trạng thái chọn nằm trong ViewModel nên danh sách có thể vẽ lại sau khi xoay. |
| [GroupInfoFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupInfoFragment.java) | Mới | Đọc nhóm theo ID, hiển thị tên và tổng thành viên, điều khiển hai thẻ Thành viên và Thêm thành viên. Tách danh sách ứng viên khỏi những người đã tham gia trước khi áp dụng bộ lọc. |
| [GroupRosterAdapter.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupRosterAdapter.java) | Mới | Gắn tên và nút Thêm hoặc Xóa vào từng dòng. Nút mang ID của học viên và có mô tả hành động kèm tên dành cho trình đọc màn hình. |
| [GroupMemberFilter.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupMemberFilter.java) | Mới | Chuẩn hóa cả từ khóa và tên hiển thị. Các khoảng trắng Unicode liền nhau được đổi thành một dấu cách trước khi bỏ khoảng trắng hai đầu, chuyển chữ thường và bỏ dấu. Gõ hoặc dán `hoc vien 2` đều tìm được Học viên 2. |
| [GroupTextWatcher.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/GroupTextWatcher.java) | Mới | Thu gọn TextWatcher thành một hàm nhận văn bản sau khi thay đổi. Các ô tạo tên, đổi tên và tìm kiếm dùng chung giao diện này. |
| [RenameGroupDialogFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/RenameGroupDialogFragment.java) | Mới | Điền sẵn tên hiện tại. Nút Lưu chuyển tên sang ViewModel. Tên rỗng hoặc toàn khoảng trắng khiến form báo lỗi ngay bên dưới ô nhập. |
| [RemoveGroupMemberDialogFragment.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/main/java/vn/edu/course/studytalk/ui/groups/RemoveGroupMemberDialogFragment.java) | Mới | Nhận ID nhóm và học viên, hiện tên người sắp xóa. Chỉ nút xác nhận mới gọi ViewModel để sửa danh sách. |
| [SampleGroupRepositoryTest.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/test/java/vn/edu/course/studytalk/data/groups/SampleGroupRepositoryTest.java) | Sửa | Giữ 5 test tạo nhóm và thêm 7 test cho sửa nhóm. Các ca kiểm tra cả ID, thứ tự, tổng thành viên và danh sách trước khi sửa. |
| [GroupMemberFilterTest.java](https://github.com/giabao1176/StudyTalk/blob/dabe8ed401a1979c572082f2e965a7a1dd3f1a86/android/app/src/test/java/vn/edu/course/studytalk/ui/groups/GroupMemberFilterTest.java) | Mới | Năm test bao phủ tên tiếng Việt có dấu và không dấu, tiếng Anh, số thứ tự, danh sách rỗng và văn bản dán chứa khoảng trắng Unicode. Hai ca hồi quy gồm U+00A0 và U+202F ở giữa, hai đầu, trong nhãn hiển thị và trong truy vấn chỉ có khoảng trắng. |

## Tệp giao diện và tài liệu

| Thay đổi | Tệp | Công dụng |
| --- | --- | --- |
| Mới | `res/layout/fragment_groups_host.xml` | Chứa các Fragment của riêng tab Groups. |
| Sửa | `res/layout/fragment_groups.xml` | Một RecyclerView quản lý vùng cuộn của toàn bộ danh sách nhóm. |
| Mới | `res/layout/item_groups_header.xml` | Bố cục hàng đầu tiên của danh sách nhóm. |
| Mới | `res/layout/fragment_group_info.xml` | Tên nhóm, tổng số người, đổi tên, hai thẻ thành viên, ô tìm và danh sách kết quả. |
| Mới | `res/layout/item_group_roster_member.xml` | Dòng học viên có nút hành động đạt kích thước chạm tối thiểu 48dp. |
| Mới | `res/layout/dialog_rename_group.xml` | Ô tên có chỗ hiển thị lỗi trong hộp thoại Material. |
| Sửa | `res/layout/item_study_group.xml` | Cho phép bấm và lấy tiêu điểm trên toàn thẻ nhóm. |
| Sửa | `res/values/groups_strings.xml` và `res/values-vi/groups_strings.xml` | Nhãn, lỗi, xác nhận, trạng thái rỗng và cách hiển thị số thành viên bằng hai ngôn ngữ. |
| Mới | `docs/groups-giai-doan-2.md` | Báo cáo, hướng dẫn chạy và ghi nhận sử dụng AI cho phần Groups. |

Đường dẫn `res/` trong bảng nằm dưới `android/app/src/main/`.

## Cách giải thích luồng dữ liệu khi bảo vệ

Giả sử nhóm **Ôn Java** đang có Học viên 1. Khi người dùng bấm **Thêm** cạnh Học viên 2, `GroupRosterAdapter` trả về ID 2. `GroupInfoFragment` biết ID nhóm đang mở nên có đủ hai ID để gọi `GroupsViewModel.addMember(groupId, 2)`. Đổi tên nhóm hoặc tìm kiếm lại danh sách đều không làm thay đổi hai ID này.

Repository kiểm tra nhóm có tồn tại, số 2 có trong danh sách mẫu và người đó đã tham gia chưa. Nếu hợp lệ, Repository tạo một `SampleGroup` mới cùng ID, có danh sách thành viên `[1, 2]`. Bản cũ vẫn là `[1]`. Nhờ vậy `DiffUtil` có hai phiên bản để so sánh và vẽ lại đúng dòng. Nếu thao tác bị từ chối, Repository trả mã lỗi và giữ nguyên dữ liệu.

ViewModel phát danh sách mới. Màn hình thông tin đếm `group.getMemberIds().size()` được 2, còn thẻ **Thêm thành viên** loại ID 2 ra khỏi ứng viên. Khi quay lại màn hình trước, danh sách nhận giá trị mới nhất từ LiveData. Tổng thành viên luôn tính từ danh sách đầy đủ, kể cả khi người dùng đang lọc còn một kết quả.

Khi xoay, Android tạo lại phần giao diện. ViewModel gắn với Activity giữ dữ liệu nhóm và bản nháp tạo nhóm. Fragment lưu thẻ đang mở, ô nhập có ID để Android khôi phục văn bản, còn FragmentManager khôi phục hộp thoại với đúng ID nhóm và người. Các màn hình quan sát LiveData theo vòng đời của view.

Ở màn hình danh sách, `ConcatAdapter` ghép hàng tiêu đề với các thẻ nhóm trong một `RecyclerView`. `LinearLayoutManager` lưu vị trí hàng và độ lệch đến mép vùng hiển thị. Nhờ vậy, các thẻ phía trên có thể đổi chiều cao khi xoay mà nhóm đang đọc vẫn ở đúng chỗ. `PREVENT_WHEN_EMPTY` trên adapter thẻ nhóm cho RecyclerView đợi dữ liệu trước khi khôi phục vị trí.

## Thử trên máy ảo

1. Trong Android Studio, mở thư mục `android`, chọn cấu hình **app**, chọn AVD và nhấn **Run**. Chọn **Nhóm & AI**.
2. Chọn **Tạo nhóm**, nhập **Ôn Java**, chọn **Học viên 1**, xoay máy rồi bấm **Tạo nhóm**. Bấm vào thẻ vừa tạo. Màn hình thông tin phải hiển thị **1 thành viên**.
3. Chọn **Đổi tên nhóm**. Xóa hết tên rồi bấm **Lưu** để thấy lỗi. Nhập **Ôn Java và XML**, xoay máy rồi lưu. Kiểm tra tiêu đề mới.
4. Chọn **Thêm thành viên**. Gõ `hoc vien 2` hoặc `2`, bấm **Thêm**. Bộ đếm lên 2. Xóa từ khóa rồi kiểm tra Học viên 2 đã biến mất khỏi danh sách ứng viên.
5. Chọn **Thành viên**, gõ `999` để thấy thông báo tìm kiếm rỗng. Xóa từ khóa để thấy hai người và tổng vẫn bằng 2.
6. Bấm **Xóa** cạnh Học viên 2, xoay máy và bấm **Hủy**. Tổng vẫn bằng 2. Lặp lại và xác nhận xóa để tổng về 1. Xóa người cuối cùng để xem nhóm rỗng, rồi thêm lại một người.
7. Dùng nút quay lại của Android hoặc **Về danh sách nhóm**. Đối chiếu tên, số người, rồi chuyển sang tab khác và trở lại. Thêm cả bốn học viên để kiểm tra thông báo đã thêm hết.
8. Đổi ngôn ngữ hệ thống của máy ảo giữa tiếng Việt và tiếng Anh. Mở lại thẻ nhóm và đối chiếu nhãn, số lượng, thông báo rỗng và xác nhận xóa.
9. Để thử vị trí cuộn, tạo đủ nhóm cho vài màn hình, xen kẽ tên ngắn và tên dài xuống dòng. Cuộn đến giữa danh sách, ghi lại tên thẻ đầu còn nhìn thấy. Mở chi tiết rồi bấm Back, xoay dọc sang ngang rồi về dọc, sau đó thử xoay trong chi tiết trước khi quay lại. Kiểm tra cùng thẻ và phần thẻ còn nhìn thấy ở mép trên.

## Kết quả kiểm tra

Chạy từ thư mục `android` với Gradle Wrapper 9.1.0 và AGP 9.0.1.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --console=plain
```

| Kiểm tra | Trước khi sửa | Sau giai đoạn 2 |
| --- | --- | --- |
| `assembleDebug` | Thành công | Thành công |
| `testDebugUnitTest` | 5/5 đạt | 17/17 đạt, gồm 12 test Repository và 5 test tìm kiếm |
| `lintDebug` | 0 lỗi, 12 cảnh báo | 0 lỗi, 11 cảnh báo trong cấu hình hoặc tài nguyên dùng chung |

Lần kiểm tra ban đầu ở chế độ offline thiếu `androidx.graphics:graphics-shapes-desktop:1.0.1` cho lint. Chạy lại với các kho đã cấu hình đã tải được phụ thuộc. Bản cuối chạy thành công với lệnh trên có thêm `--offline`. Lint đã hết cảnh báo tạo layout trong hộp thoại tạo nhóm. Các cảnh báo còn lại liên quan phiên bản SDK, Gradle và thư viện, khai báo ứng dụng, tài nguyên chuỗi chung và cách khai báo phụ thuộc.

Sau khi chạy lệnh trên từ thư mục `android`, có thể mở APK tại `app/build/outputs/apk/debug/app-debug.apk`, báo cáo unit test tại `app/build/reports/tests/testDebugUnitTest/index.html` và báo cáo lint tại `app/build/reports/lint-results-debug.html`.

Trên máy ảo Android API 37, đã thử tạo và đổi tên nhóm, tìm kiếm, thêm hết bốn học viên, hủy hoặc xác nhận xóa, xóa đến nhóm rỗng rồi thêm lại. Sau khi quay lại hoặc đổi tab, thẻ nhóm hiển thị tên và số người mới. Xoay máy khi nhập tên, lọc danh sách hoặc đang xác nhận xóa đều giữ được trạng thái. Đã kiểm tra cả tiếng Anh và tiếng Việt bằng cách đổi ngôn ngữ của máy ảo.

Ở cấu hình màn hình 800 × 1520 px, giao diện tối và cỡ chữ 130%, đã xoay ngang, cuộn đến học viên cuối, mở xác nhận xóa và bấm Hủy.

Trong lượt sửa sau review, bài kiểm tra trên máy ảo API 37 tạo 24 nhóm qua ViewModel, cứ ba nhóm có một tên dài. Trước khi sửa, từ `Team-14` quay lại hoặc xoay máy đều trở về đầu danh sách ở `Team-24`. Chỉ gắn ID cho vùng cuộn cũ giữ được vị trí khi quay lại nhưng khi xoay ngang lại hiện `Team-12`. Trên APK cuối, mép trên thẻ `Team-14` giữ cùng độ lệch −167 px so với mép trên RecyclerView sau cả ba thao tác ở bước 9.

Ảnh chụp trên máy ảo dùng nhóm mẫu JavaXML và các học viên đánh số. Xem [thông tin nhóm tiếng Việt](groups/screenshots/group-info-vi.png), [tìm học viên không dấu](groups/screenshots/group-search-vi.png), [thêm thành viên](groups/screenshots/group-add-vi.png), [xác nhận xóa](groups/screenshots/group-remove-vi.png) và [thông tin nhóm tiếng Anh](groups/screenshots/group-info-en.png).

## Ghi nhận sử dụng AI

**Giai đoạn 1.** Theo báo cáo của phiên triển khai trên nhánh `thanh-nam`, Codex hỗ trợ xây dựng giao diện danh sách và tạo nhóm bằng Java/XML, xử lý tên nhóm và lựa chọn học viên bằng ViewModel, viết Repository dữ liệu mẫu và 5 unit test. Codex đã chạy build debug, kiểm tra 5/5 test đạt và thử luồng tạo nhóm bằng tiếng Việt và tiếng Anh trên máy ảo API 37.

**Giai đoạn 2.** Codex viết phần thông tin nhóm và quản lý thành viên bằng Java/XML, bổ sung test, chạy Gradle, thử trên máy ảo và soạn hướng dẫn demo. Sau review, Codex xử lý khoảng trắng Unicode và vị trí cuộn, kiểm tra lại danh sách dài và chuẩn bị ảnh minh chứng. Nguyễn Thành Nam phụ trách Groups theo phân công. Các thao tác tự lập trình, kiểm tra hoặc review của Nam được ghi theo công việc thực tế.
