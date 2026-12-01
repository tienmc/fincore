# Requirement: Khởi tạo project, PostgreSQL, Docker Compose và Flyway

## 1. Mục tiêu

Chuẩn bị nền tảng chạy local cho FinCore để developer có thể khởi động PostgreSQL bằng Docker Compose, chạy ứng dụng Spring Boot và quản lý schema database bằng Flyway. Cấu hình phải nhất quán, có thể tái tạo và không lưu thông tin nhạy cảm trong repository.

## 2. Phạm vi

- Project backend Java 21, Spring Boot, Gradle Groovy, package gốc `com.fincore`.
- PostgreSQL làm database quan hệ và source of truth của ứng dụng.
- Docker Compose quản lý dịch vụ PostgreSQL dùng khi phát triển local.
- Flyway quản lý các thay đổi schema theo migration có version.
- Tài liệu hướng dẫn cấu hình và khởi chạy môi trường local.

## 3. Ngoài phạm vi

- Triển khai production, HA, backup/restore và giám sát database.
- Thiết kế schema nghiệp vụ cho user, wallet, transaction hoặc payment.
- Docker hóa ứng dụng backend và thiết lập CI/CD.
- Tạo dữ liệu mẫu nghiệp vụ.

## 4. Yêu cầu chức năng

### REQ-01 — Project

- Project build bằng Gradle Groovy và sử dụng Java 21.
- Ứng dụng khởi chạy được bằng Gradle wrapper, không yêu cầu cài Gradle toàn cục.
- Group, artifact và package gốc lần lượt là `com.fincore`, `fincore` và `com.fincore`.
- Các dependency cần có cho giai đoạn nền tảng: Spring Web MVC, Spring Data JPA, PostgreSQL JDBC driver, Flyway, Validation và Actuator.

### REQ-02 — Cấu hình kết nối database

- Ứng dụng kết nối PostgreSQL qua cấu hình bên ngoài, có thể truyền bằng environment variables.
- URL JDBC, username và password không được hard-code trong mã nguồn.
- Có thể cấu hình host/port, database name, username và password riêng cho môi trường local.
- Ứng dụng phải báo lỗi khởi động rõ ràng nếu không kết nối được database hoặc migration thất bại.

### REQ-03 — PostgreSQL với Docker Compose

- Có Docker Compose file để khởi động PostgreSQL phục vụ phát triển local.
- Phiên bản PostgreSQL phải được pin rõ ràng, không dùng tag `latest`.
- Database, user và password được cấu hình bằng biến môi trường; cung cấp file mẫu không chứa secret thật.
- Dữ liệu PostgreSQL được lưu trong named volume để không mất khi container dừng hoặc được tạo lại.
- Chỉ mở cổng PostgreSQL cần thiết cho local development.
- Có health check để xác định khi PostgreSQL sẵn sàng nhận kết nối.
- Có hướng dẫn khởi động, xem trạng thái và dừng dịch vụ.

### REQ-04 — Flyway migrations

- Flyway tự chạy khi ứng dụng khởi động và kết nối được database.
- Migration được đặt theo convention Flyway trong `src/main/resources/db/migration`.
- Tên migration theo dạng `V<version>__<mo_ta>.sql`; version tăng dần và tên mô tả dùng dấu gạch dưới.
- Migration đã áp dụng không được sửa lại; thay đổi schema mới phải được thêm bằng migration version mới.
- Flyway quản lý schema ngay từ database mới tạo. Không dùng Hibernate tự tạo hoặc cập nhật schema ngoài migration (`ddl-auto` phải ở chế độ kiểm tra, như `validate`, hoặc tắt).
- Migration nền tảng ban đầu có thể chỉ tạo schema rỗng; không tạo bảng nghiệp vụ trước khi có yêu cầu riêng.

### REQ-05 — Hướng dẫn local

- Tài liệu phải nêu điều kiện tiên quyết: JDK 21 và Docker có Docker Compose.
- Tài liệu phải chỉ rõ cách tạo cấu hình môi trường local từ file mẫu, khởi động PostgreSQL, chạy ứng dụng, xác nhận trạng thái và dừng PostgreSQL.
- Tài liệu phải giải thích volume có giữ dữ liệu giữa các lần chạy và cách xóa dữ liệu local khi chủ động cần reset.

## 5. Yêu cầu bảo mật và vận hành

- Không commit password, token hoặc credential dùng thật. File môi trường local có secret phải được gitignore.
- Không dùng credential mặc định hoặc cấu hình local cho production.
- Tách cấu hình database theo môi trường; không để thông tin nhạy cảm xuất hiện trong log.
- Khi cần reset database local, thao tác xóa volume phải được ghi rõ là sẽ xóa dữ liệu.

## 6. Tiêu chí nghiệm thu

1. Project build thành công bằng Gradle wrapper với Java 21.
2. Developer có thể cấu hình local theo file mẫu và khởi động PostgreSQL bằng Docker Compose.
3. Health check chuyển sang trạng thái healthy khi database sẵn sàng.
4. Ứng dụng kết nối được database bằng cấu hình môi trường và khởi động thành công.
5. Khi database mới được tạo, Flyway chạy migration tự động và ghi nhận version đã áp dụng trong bảng lịch sử của Flyway.
6. Khởi động lại ứng dụng không chạy lại hoặc làm thay đổi migration đã áp dụng.
7. Nếu migration lỗi, ứng dụng không khởi động như thể schema hợp lệ; lỗi được thể hiện trong log khởi động.
8. Dừng rồi khởi động lại PostgreSQL không làm mất dữ liệu trong named volume.
9. Repository không chứa credential local thực tế.
10. Hướng dẫn trong repository đủ để developer mới chạy ứng dụng và database local theo các bước đã nêu.

## 7. Giả định và quyết định cần giữ nhất quán

- Docker Compose cung cấp PostgreSQL; ứng dụng Spring Boot hiện được chạy trực tiếp qua Gradle wrapper.
- Phiên bản image PostgreSQL được chọn và pin trong Compose khi triển khai yêu cầu này.
- Migration schema nghiệp vụ sẽ được bổ sung ở các yêu cầu/module tiếp theo.
- PostgreSQL là nguồn dữ liệu chuẩn; các hệ thống cache hoặc analytics trong roadmap không thay thế database này.
