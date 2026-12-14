# StudyTalk - khung ứng dụng chat học tập

Đây là dự án Android Java theo kiến trúc UI → ViewModel → Repository. Tài khoản có ứng dụng và server thử nghiệm với SQLite; danh bạ và hội thoại dùng dữ liệu mẫu trong bộ nhớ. Chat, nhóm và AI chưa tích hợp chức năng thật vào phiên bản này. Xem [hướng dẫn account](docs/account-hai.md) để chạy server cục bộ và biết giới hạn trước khi dùng.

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

## Cấu trúc và phân công gợi ý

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
  backend/account/                 Server tài khoản thử nghiệm với SQLite
  docs/                            Quy ước giao diện và hợp đồng API dự kiến
```

Trong `data/`, `ScreenRepository` là hợp đồng và `SampleScreenRepository` trả nội dung cố định. `ScreenViewModel` giữ trạng thái để `PlaceholderFragment` quan sát. Đây là ví dụ giảng dạy nhỏ; từng bạn phát triển Repository, ViewModel và layout riêng cho tính năng của mình sau khi nhóm chốt thiết kế.

Chuyển tab hiện dùng `FragmentManager`; account sử dụng Retrofit. Chưa cài Jetpack Navigation, Room, WebSocket hay WorkManager. Nhóm sẽ thống nhất và kiểm tra các thành phần còn lại khi tích hợp.

## Làm việc nhóm

Đọc `AGENTS.md`, `docs/phan-cong.md`, `docs/commit-pr.md`, `docs/giao-dien/` và `docs/api-contract.md` trước khi code. Mỗi bạn làm trên nhánh cá nhân và mở PR vào `main`; chốt giao diện, back end, mô hình dữ liệu, API và quyền với cả nhóm/giảng viên. Không commit khóa, thông tin đăng nhập, cấu hình máy cá nhân, keystore hoặc thư mục build.

Tiêu đề commit và PR: `[dd/mm/yyyy] - Author - Action - Description`. Ví dụ `[08/12/2026] - GiaHuy - Docs - Update team assignments`. Xem [quy ước commit và PR](docs/commit-pr.md) để cấu hình đúng tên/email Git, kiểm tra file và push lên nhánh cá nhân.

**Khai báo dùng AI:** khung Android, các file hướng dẫn và quy tắc trong phiên bản khởi đầu được tạo với sự hỗ trợ của Codex. Nhóm cần xem lại, hiểu, tự kiểm tra, điều chỉnh và cập nhật việc sử dụng AI khi phát triển/nộp bài theo quy định môn học.
