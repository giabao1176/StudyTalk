# StudyTalk · Ứng dụng chat học tập

StudyTalk dùng Java trên Android. Groups, trợ lý học tập, danh bạ và hội thoại riêng dùng chung phiên [Account](docs/account-hai.md). Trên nhánh `gia-huy`, danh bạ và hội thoại riêng đã kết nối backend SQLite và Room; màn Chat vẫn là mẫu cho đến khi tích hợp phần của Nhân. Xem [trạng thái tích hợp](docs/tich-hop-contacts-chat.md).

## Chạy Groups và AI trên nhánh `thanh-nam`

PR [#5](https://github.com/giabao1176/StudyTalk/pull/5) đã vào `main` tại `64bfb7e`. Nam làm việc trên `thanh-nam` ở thư mục gốc StudyTalk. Mở `android/` bằng Android Studio và chạy máy chủ từ `backend/` trong cùng bản mã theo [hướng dẫn chạy thử](docs/groups/handover.md#5-hướng-dẫn-chạy-lại). Các nhánh tích hợp trong báo cáo giai đoạn 3–7 chỉ ghi lại lịch sử thử nghiệm.

Dùng một [backend Express](backend/README.md) cho Account, Groups, đồng bộ WebSocket và trợ lý. Không chạy thêm server Account riêng trên cùng cổng. Bắt đầu với SQLite thử và MockAiProvider. Xem [bàn giao, kết quả kiểm thử và ảnh](docs/groups/handover.md) cùng [hợp đồng API](docs/api-contract.md). Trợ lý đã kiểm thử bằng phản hồi mô phỏng. Chưa gọi OpenAI thật.

## Mở bằng Android Studio

1. Cài Android Studio, Android SDK Platform 36 và JDK tương thích với Android Gradle Plugin của dự án (Android Studio thường dùng JDK đi kèm).
2. Chọn **File → Open**, chọn thư mục `android` trong repository này, rồi đợi Gradle Sync. Trên máy đầu tiên có thể phải tải các phụ thuộc.
3. Tạo/chọn máy ảo API 26 trở lên hoặc kết nối điện thoại, chọn cấu hình `app`, nhấn **Run**. Có thể chuyển bốn tab ở dưới màn hình.
4. `local.properties` được Android Studio tạo theo SDK của từng máy và không được đưa lên Git.

Trên Windows, có thể biên dịch bằng PowerShell trong thư mục `android`:

```powershell
.\gradlew.bat assembleDebug
```

APK debug nằm tại `android/app/build/outputs/apk/debug/app-debug.apk` sau khi biên dịch thành công.

## Cấu trúc dự án

```text
StudyTalk/
  AGENTS.md                       Quy tắc làm việc của nhóm và AI
  android/                        Dự án mở trong Android Studio
    app/src/main/java/vn/edu/course/studytalk/
      ui/MainActivity.java         Màn hình chứa điều hướng 4 tab
      ui/common/                   Màn hình và ViewModel minh họa dùng chung
      ui/account/                  A: tài khoản
      ui/contacts/                 B: danh bạ và danh sách hội thoại
      ui/chat/                     C: màn hình chat
      ui/groups/                   D: nhóm và trợ lý AI
      data/                        Repository và dữ liệu mẫu
    app/src/main/res/              XML, văn bản và giao diện
  backend/                         Express, SQLite, Account, Groups, WebSocket và trợ lý
  docs/                            Quy ước giao diện và hợp đồng API dự kiến
```

Trong `data/`, `ScreenRepository` là hợp đồng và `SampleScreenRepository` trả nội dung cố định. `ScreenViewModel` giữ trạng thái để `PlaceholderFragment` quan sát. Đây là ví dụ giảng dạy nhỏ; từng bạn phát triển Repository, ViewModel và layout riêng cho tính năng của mình sau khi nhóm chốt thiết kế.

## Công nghệ và phạm vi tích hợp

Trạng thái ngày 14/12/2026 tại `64bfb7e`. Bản này cập nhật định hướng công nghệ của Thành Nam tại `b022b1e` theo mã đã chạy. Xem [phân công](docs/phan-cong.md) và [bàn giao](docs/groups/handover.md).

| Thành phần | Đã triển khai trên nhánh này |
| --- | --- |
| Android | Java, XML, Material 3, View Binding, FragmentManager và RecyclerView. Giữ AGP 9.0.1, Gradle 9.1.0, minSdk 26, compileSdk và targetSdk 36. |
| Dữ liệu | ViewModel và LiveData giữ trạng thái màn hình. Repository gọi REST qua Retrofit, OkHttp và Gson. Room 2.8.4 lưu nhóm, thành viên, danh bạ và hội thoại riêng theo tài khoản trên nhánh này. |

| Backend | Một server Node.js, Express 5 và SQLite (`node:sqlite`) dùng chung module Account của Hải. Debug trên emulator gọi `http://10.0.2.2:8080/`. Xem [cấu hình](backend/README.md). |
| Phiên và AI | Server xác thực JWT Bearer và phiên SQLite. Android bảo vệ token bằng AES-GCM với khóa trong Android Keystore. Trợ lý chạy qua backend, mặc định tắt. Test dùng mock. |
| Đồng bộ nhóm | `ws` phía server và WebSocket của OkHttp báo thay đổi. Sau khi kết nối lại, Android đọc đủ các trang REST để cập nhật Room. |
| Kiểm thử | Node.js Test Runner, JUnit và instrumentation trên Android. [Cách chạy và kết quả](docs/groups/handover.md). |

### Phần còn chờ tích hợp

Groups dùng `conversationId` là chuỗi UUID chữ thường. Toàn bộ hồ sơ rà soát độ lệch giữa 4 nhánh, quy chuẩn đồng nhất từ Giao diện (Theme Auralis, luồng Trang chủ) đến Android (MVVM, Room `accountId`, phiên) và Backend (SQLite, `memberships`, WebSocket một chiều, AI trong hội thoại) kèm checklist từng thành viên nằm tại **[docs/dong-nhat-4-nhanh.md](docs/dong-nhat-4-nhanh.md)**. Bảng `messages` và `attachments` mới có schema; dự kiến lưu tin chờ gửi trong Room (Outbox) và dùng WorkManager gửi lại với cùng `clientMessageId`.

Các chủ đề môn học liên quan gồm Socket Programming và Node.js (chương 12), MVVM và Room (buổi 4), Retrofit, WebSocket và xử lý ngoại tuyến (buổi 5), xác thực bằng token và Android Keystore (buổi 6).

## Làm việc nhóm

Đọc `AGENTS.md`, **[docs/dong-nhat-4-nhanh.md](docs/dong-nhat-4-nhanh.md)**, `docs/phan-cong.md`, `docs/commit-pr.md`, `docs/giao-dien/` và `docs/api-contract.md` trước khi code. Mỗi bạn làm trên nhánh cá nhân, luôn `git fetch origin` và `git merge origin/main` trước khi sửa mã, rồi mở PR vào `main`; chốt giao diện, back end, mô hình dữ liệu, API và quyền với cả nhóm/giảng viên. Không commit khóa, thông tin đăng nhập, cấu hình máy cá nhân, keystore hoặc thư mục build.

Tiêu đề commit và PR: `[dd/mm/yyyy] - Author - Action - Description`. Ví dụ `[08/12/2026] - GiaHuy - Docs - Update team assignments`. Xem [quy ước commit và PR](docs/commit-pr.md) để cấu hình đúng tên/email Git, kiểm tra file và push lên nhánh cá nhân.

**Khai báo dùng AI:** khung Android, các file hướng dẫn và quy tắc trong phiên bản khởi đầu được tạo với sự hỗ trợ của Codex. Nhóm cần xem lại, hiểu, tự kiểm tra, điều chỉnh và cập nhật việc sử dụng AI khi phát triển/nộp bài theo quy định môn học.

Nguyễn Thành Nam sử dụng Codex để hỗ trợ triển khai và kiểm thử Groups, đồng bộ nhóm và trợ lý học tập. Codex cũng hỗ trợ đối chiếu lịch sử Git và cập nhật tài liệu bàn giao. Xem phạm vi đóng góp trong [báo cáo bàn giao](docs/groups/handover.md).
