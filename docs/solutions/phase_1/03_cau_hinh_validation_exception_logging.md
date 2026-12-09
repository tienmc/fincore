# Giải pháp 03 — Cấu hình môi trường, validation, exception handling, API response và logging

[Yêu cầu và tiêu chí nghiệm thu](../../phase_1/03_cau_hinh_validation_exception_logging.md)

## Phần đã làm ở mục 02

- Ứng dụng đã đọc cấu hình cổng HTTP, PostgreSQL và JWT từ môi trường, có hỗ trợ `.env` khi chạy local. Response mặc định của Spring Boot đã ẩn stack trace, thông báo exception và chi tiết binding. [application.properties](../../../src/main/resources/application.properties)
- Đăng ký và đăng nhập đã dùng `@Valid`. Lỗi body thiếu, JSON sai và validation đã trả `400` theo `ProblemDetail`. [AuthController](../../../src/main/java/com/fincore/auth/controller/AuthController.java) · [ValidationExceptionHandler](../../../src/main/java/com/fincore/common/exception/ValidationExceptionHandler.java)
- Email trùng đã trả `409`. Mật khẩu sai và email chưa đăng ký đã trả cùng một response `401`. [AuthExceptionHandler](../../../src/main/java/com/fincore/auth/controller/AuthExceptionHandler.java)

## Phần còn thiếu và thứ tự làm

| Bước | Hiện trạng | File và việc cần làm | Dấu hiệu hoàn thành |
| --- | --- | --- | --- |
| 1. Hoàn thiện file mẫu | `.env.example` thiếu biến cổng và JWT, đồng thời bật Hibernate tự cập nhật schema và in SQL. | Sửa [`.env.example`](../../../.env.example) theo mục **Bắt đầu ở đây** bên dưới. | File mẫu liệt kê biến cần thiết để chạy local và dùng Flyway quản lý schema. |
| 2. Tắt SQL theo mặc định | `spring.jpa.show-sql` mặc định là `true` khi môi trường không đặt biến. | Sửa [application.properties](../../../src/main/resources/application.properties) thành `spring.jpa.show-sql=${JPA_SHOW_SQL:false}`. | Khởi động với biến này chưa được đặt thì Hibernate dùng mặc định `false`; dev có thể bật bằng `JPA_SHOW_SQL=true`. |
| 3. Cấp mã truy vết | Response hiện chưa có `X-Request-Id`. | Tạo `src/main/java/com/fincore/common/web/RequestIdFilter.java`. | Mỗi request API nhận một `X-Request-Id` do server tạo, kể cả request bị Security từ chối. |
| 4. Chuẩn hóa lỗi Security | `401` do JWT và `403` do thiếu quyền đi qua filter chain; handler MVC đã xử lý `401` do đăng nhập sai. | Cấu hình `AuthenticationEntryPoint` và `AccessDeniedHandler` trong [SecurityConfig](../../../src/main/java/com/fincore/auth/security/SecurityConfig.java) để trả `ProblemDetail`. | Client nhận đúng mã HTTP, `detail` và `requestId`. Lỗi xác thực Bearer giữ header `WWW-Authenticate`. |
| 5. Hoàn thiện lỗi ở tầng web | Lỗi validation và nghiệp vụ đã có `ProblemDetail`; fallback của Spring Boot vẫn dùng body mặc định. | Thêm fallback cho `/error` trong `common/web` và bổ sung `requestId` cho response từ các handler MVC hiện có. | Lỗi `400`, `401`, `404`, `409` và `500` ở tầng web dùng cùng contract lỗi. |
| 6. Ghi log theo request | Chưa có log kết thúc request với mã truy vết. | Bổ sung log hoàn tất vào filter ở bước 3. | Mã trong log, header và error body khớp nhau. Log chứa method, status và thời gian xử lý. |

### Bắt đầu ở đây

Mở [`.env.example`](../../../.env.example) ở thư mục gốc và thêm các dòng sau:

```dotenv
APP_PORT=3000
JWT_SECRET=
JWT_EXPIRATION_SECONDS=3600
```

Trong cùng file, sửa hai dòng hiện có thành `JPA_DDL_AUTO=none` và `JPA_SHOW_SQL=false`. Secret thật được cấp qua biến môi trường hoặc file `.env` local.

## Thiết kế

### Cấu hình môi trường

Giữ các placeholder trong `application.properties` và bổ sung biến JWT còn thiếu vào `.env.example`. Ghi rõ cách cấp `JWT_SECRET` cho local, để trống giá trị trong file mẫu. Các biến bắt buộc như `POSTGRES_USER`, `POSTGRES_PASSWORD` và `JWT_SECRET` được cấp qua môi trường chạy. `APP_PORT` mặc định là `3000`, còn `JWT_EXPIRATION_SECONDS` mặc định là `3600`.

Đặt mặc định `JPA_SHOW_SQL=false` và bật qua cấu hình local khi cần. Giữ logging giá trị tham số SQL ở trạng thái tắt. [File cấu hình mẫu](../../../.env.example)

### Validation và response

Dùng `@Valid` với request DTO tại biên API. Các quy tắc cần dữ liệu, ví dụ kiểm tra email trùng, thuộc service. Ràng buộc unique trong PostgreSQL bảo đảm quy tắc này cả khi ghi đồng thời.

Response thành công tiếp tục trả JSON từ DTO riêng của từng endpoint, với HTTP status theo hành vi của endpoint. Ví dụ `201` cho đăng ký và `200` cho đăng nhập hoặc đọc hồ sơ. Response lỗi dùng `ProblemDetail` với `status`, `title`, `detail` và `requestId` khi có. Lỗi validation theo field bổ sung `errors`, mỗi phần tử có `field` và `message`.

| Trường hợp | HTTP | Nơi xử lý |
| --- | --- | --- |
| Body thiếu, JSON lỗi hoặc DTO không hợp lệ | `400` | `ValidationExceptionHandler` |
| Email trùng | `409` | `AuthExceptionHandler` |
| Sai thông tin đăng nhập | `401` | `AuthExceptionHandler`, với cùng thông báo cho email chưa đăng ký và mật khẩu sai |
| JWT thiếu hoặc không hợp lệ | `401` | `AuthenticationEntryPoint` trong Spring Security, giữ header `WWW-Authenticate` của Bearer |
| Đã xác thực nhưng thiếu quyền | `403` | `AccessDeniedHandler` trong Spring Security |
| Không có route hoặc lỗi ngoài dự kiến | `404` hoặc `500` | Xử lý fallback tập trung ở tầng web, với thông báo chung cho lỗi `500` |

Giữ lỗi nghiệp vụ của từng module ở handler tương ứng. Đặt phần dựng response lỗi dùng chung trong `common/response` khi cả MVC và Spring Security cần dùng. Chỉ đưa thông báo công khai vào `detail`; lỗi nội bộ được đối chiếu qua `requestId`.

### Logging và truy vết

Đặt filter cho API trong `common/web` và chạy trước Spring Security. Mỗi request được cấp một UUID, trả lại qua header `X-Request-Id` và đưa vào MDC để log cùng request dùng chung ID. Xóa giá trị MDC trong `finally` vì thread có thể được tái sử dụng.

Ghi một dòng log khi request hoàn tất với request ID, HTTP method, mẫu route nếu có, HTTP status cuối cùng và thời gian xử lý. Ghi loại exception cho lỗi ngoài dự kiến để đối chiếu với `requestId` trong response. Giới hạn nội dung log vào các trường này để loại trừ body request/response, query string, giá trị bị từ chối, mật khẩu, hash, token và secret.

## Kiểm tra nghiệm thu

- Chạy cùng bản build với hai giá trị `APP_PORT` khác nhau. Kiểm tra ứng dụng nhận cấu hình từ môi trường.
- Kiểm tra success DTO và các mã `400`, `401`, `403`, `404`, `409`, `500`. Gọi route không tồn tại với JWT hợp lệ cho ca `404`. Dùng lỗi giả lập trong test cho ca `500`. Xác nhận JWT thiếu hoặc sai vẫn có header `WWW-Authenticate`.
- Gửi request test chứa các giá trị đánh dấu để dò log. Kiểm tra `requestId` trong header và response lỗi khớp với log. Xác nhận response và log không chứa dữ liệu đánh dấu, stack trace trong response hoặc chi tiết nội bộ.
