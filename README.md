# StudyTalk - khung ứng dụng chat học tập

Đây là **dự án khởi đầu mới**, gồm ứng dụng Android Java, bốn khu vực để chia việc và ví dụ nhỏ về kiến trúc UI → ViewModel → Repository. Các màn hình chỉ là nội dung mẫu: đăng nhập, danh bạ, chat, nhóm, AI, máy chủ và lưu dữ liệu chưa được triển khai.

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
  backend/                         Chỗ dành cho back end riêng, chưa có code
  docs/                            Quy ước giao diện và hợp đồng API dự kiến
```

Trong `data/`, `ScreenRepository` là hợp đồng và `SampleScreenRepository` trả nội dung cố định. `ScreenViewModel` giữ trạng thái để `PlaceholderFragment` quan sát. Đây là ví dụ giảng dạy nhỏ; từng bạn phát triển Repository, ViewModel và layout riêng cho tính năng của mình sau khi nhóm chốt thiết kế.

Chuyển tab hiện dùng `FragmentManager` để giữ khung gọn; chưa cài Jetpack Navigation, Room, Retrofit, WebSocket hay WorkManager. Nhóm sẽ thêm và kiểm tra các thành phần cần thiết khi phát triển thật.

## Bộ công nghệ định hướng của StudyTalk

Thành Nam ghi lại định hướng đã thông báo cho nhóm theo yêu cầu của Gia Huy. Trên `main` tại `8eb12d8`, ứng dụng có bốn tab, dùng Java/XML, Material 3, View Binding và ví dụ ViewModel–LiveData–Repository. Thư mục `backend/` trên nhánh này mới có README. Ở nhánh riêng `thanh-nam`, Groups đã quản lý nhóm bằng dữ liệu mẫu. Bản thử nghiệm backend giai đoạn 3.2 trong thư mục làm việc của Nam đã chạy `GET /api/health` với SQLite. Ứng dụng Groups vẫn đọc dữ liệu mẫu.

| Thành phần | Định hướng sử dụng |
| --- | --- |
| Công cụ và giao diện Android | Phát triển trong Android Studio bằng Java và XML. Dùng Material 3 và View Binding cho màn hình, RecyclerView và DiffUtil để cập nhật danh sách theo ID. Giữ AGP **9.0.1**, Gradle Wrapper **9.1.0**, `minSdk 26`, `compileSdk 36` và `targetSdk 36` theo cấu hình hiện có. |
| Kiến trúc và dữ liệu cục bộ | Dùng MVVM. ViewModel giữ trạng thái và cung cấp LiveData cho giao diện. Repository phối hợp nguồn mạng với Room trên Android để ứng dụng đọc được dữ liệu đã lưu khi mất mạng. |
| Backend và REST API | Dùng một backend Node.js với Express 5, lưu dữ liệu chung bằng SQLite trên server. Android dùng Retrofit khai báo REST API, OkHttp gửi HTTP và Gson chuyển đổi JSON. Server phát triển chạy cổng `8080`. Emulator trên cùng máy dùng địa chỉ gốc `http://10.0.2.2:8080/`. |
| Realtime và gửi lại tin | Dùng WebSocket chuẩn, thư viện `ws` phía Node.js và WebSocket của OkHttp phía Android. Socket.IO nằm ngoài bộ công nghệ đã chọn. Khi mất mạng, lưu tin chờ gửi trong Room và dùng WorkManager để gửi lại với cùng `clientMessageId`. |
| Xác thực và AI | Dùng JWT Bearer Token cho API được bảo vệ. Android Keystore quản lý khóa dùng để bảo vệ token lưu trên thiết bị. Khi gọi AI API, Android gửi yêu cầu đến backend. Khóa API của nhà cung cấp chỉ được cấu hình phía server. |
| Kiểm thử | Dùng JUnit cho logic Android và Node.js Test Runner cho API, ràng buộc SQLite và hành vi gửi lại. |

### Căn cứ từ môn học

| Nội dung đề cương và slide do Thành Nam cung cấp | Áp dụng vào đồ án |
| --- | --- |
| Chương 12 · Socket Programming và NodeJS | Chọn Node.js để tự xây dựng server và thực hành kết nối socket. |
| Session 4 · MVVM, Repository và Room | Tách trạng thái màn hình khỏi việc đọc, ghi dữ liệu trên thiết bị. |
| Session 5 · Retrofit, OkHttp, WebSocket, offline-first và WorkManager | Dùng REST cho yêu cầu có phản hồi, WebSocket cho tin đến khi đang kết nối và hàng đợi bền vững cho tin gửi lúc mất mạng. |
| Session 6 · Token authentication và Android Keystore | Xác thực yêu cầu bằng token và bảo vệ khóa mã hóa trên Android. |

## Quy ước phối hợp

| Thành viên | Phụ trách |
| --- | --- |
| Thanh Hải | Account, xác thực và quản lý phiên. |
| Gia Huy | Contacts, danh sách hội thoại và điểm mở Chat. |
| Hiếu Nhân | Chat và multimedia, gồm gửi nhận tin nhắn, ảnh, âm thanh và tệp. |
| Thành Nam | Groups và AI, phối hợp với Hiếu Nhân về realtime và gửi lại tin khi kết nối được khôi phục. |

Cả bốn người phát triển trên một backend và một mô hình dữ liệu chung. Chat cá nhân và chat nhóm cùng dùng `Conversation` (loại `DIRECT` hoặc `GROUP`), `Membership` (người dùng thuộc hội thoại) và `Message` (tin trong hội thoại). Định hướng cho các ID dùng chung là UUID dạng String. Khi tích hợp, màn hình Groups và danh sách hội thoại sẽ chuyển cùng `conversationId` khi mở Chat.

Mỗi thành viên bổ sung chức năng vào backend chung. Người đề xuất đổi API phối hợp với người phụ trách client và server, ghi thay đổi vào hợp đồng và thống nhất trước khi triển khai. Chi tiết endpoint, dữ liệu gửi/nhận, thời hạn token và quyền quản trị nhóm vẫn chờ cả nhóm duyệt. [Hợp đồng API đang phác thảo](docs/api-contract.md)

Mỗi người làm giao diện, logic, API, kiểm thử và tài liệu của phần được giao trên nhánh riêng. Nhóm đối chiếu các quyết định về kiến trúc và quyền với yêu cầu của giảng viên. Khi đưa cấu hình hoặc dữ liệu kiểm thử lên Git, dùng cấu hình mẫu và dữ liệu giả. Giữ mật khẩu, token, API key, keystore, cấu hình máy cá nhân, `.env`, `node_modules/`, database chứa dữ liệu thật và thư mục build ngoài Git. Mỗi thành viên ghi rõ phần được AI hỗ trợ, phần đã tự kiểm tra và kết quả thực tế trong README hoặc báo cáo theo yêu cầu môn học. [Quy tắc dự án](AGENTS.md) · [Quy ước giao diện](docs/ui-guidelines.md)

**Khai báo AI cho tài liệu này.** Codex hỗ trợ Thành Nam đối chiếu hiện trạng các nhánh, cấu hình Android và soạn phần công nghệ, căn cứ môn học cùng quy ước phối hợp.

**Khai báo dùng AI:** khung Android, các file hướng dẫn và quy tắc trong phiên bản khởi đầu được tạo với sự hỗ trợ của Codex. Nhóm cần xem lại, hiểu, tự kiểm tra, điều chỉnh và cập nhật việc sử dụng AI khi phát triển/nộp bài theo quy định môn học.
