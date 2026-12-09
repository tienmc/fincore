# Requirement: Đăng ký, đăng nhập, JWT và phân quyền

[Giải pháp đã triển khai](../solutions/phase_1/02_dang_ky_dang_nhap_jwt_phan_quyen.md)

## 1. Mục tiêu

Cung cấp đăng ký và đăng nhập bằng email/mật khẩu, xác thực request bằng JWT, và bảo vệ API theo vai trò `USER`/`ADMIN`.

## 2. Phạm vi triển khai

- Dùng Spring Security và JWT trong ứng dụng Spring Boot hiện tại.
- Lưu người dùng trong PostgreSQL; dùng Flyway để tạo và quản lý schema.
- Mật khẩu phải được băm trước khi lưu.
- API đăng ký chỉ tạo tài khoản có vai trò `USER`. Client không được tự chọn hoặc tự nâng vai trò.
- Chưa bao gồm xác minh email, quên/đổi mật khẩu, refresh token, đăng nhập OAuth hoặc quản trị người dùng qua giao diện.

## 3. Schema và migration

Tạo migration Flyway trong `src/main/resources/db/migration` theo convention `V<version>__<mo_ta>.sql`. Hiện chưa có migration nào trong repository, nên migration đầu tiên dự kiến là `V1__create_users.sql`. Nếu đã có migration trước khi triển khai, dùng version kế tiếp thay vì sửa migration đã chạy.

Migration tạo bảng `users` với các cột:

| Cột | Ràng buộc / mục đích |
| --- | --- |
| `id` | Khóa chính kiểu UUID, sinh ở ứng dụng hoặc database. |
| `email` | Bắt buộc, duy nhất; chuẩn hóa khoảng trắng và chữ hoa/thường trước khi lưu và tra cứu. |
| `password_hash` | Bắt buộc; chỉ lưu kết quả password hashing, không lưu mật khẩu gốc. |
| `role` | Bắt buộc; chỉ nhận `USER` hoặc `ADMIN`; tài khoản đăng ký mới mặc định là `USER`. |
| `created_at` | Bắt buộc; thời điểm tạo tài khoản. |

Không cần bảng `roles` riêng trong phạm vi này vì mỗi người dùng chỉ cần một trong hai vai trò đã nêu. Thêm unique constraint ở database cho email để ngăn đăng ký trùng kể cả khi có request đồng thời.

## 4. API cần triển khai

### `POST /api/auth/register`

- Request JSON: `{ "email": "user@example.com", "password": "..." }`.
- Validate email và mật khẩu ở biên API bằng Jakarta Bean Validation.
- Chuẩn hóa email, kiểm tra email chưa được sử dụng, băm mật khẩu, rồi lưu user với role `USER`.
- Không nhận trường `role` từ request và không trả `password_hash` trong response.
- Trả `201 Created` khi tạo thành công; trả lỗi validation có cấu trúc khi dữ liệu sai; trả `409 Conflict` khi email đã tồn tại.

### `POST /api/auth/login`

- Request JSON: `{ "email": "user@example.com", "password": "..." }`.
- Tra cứu user theo email và xác minh mật khẩu bằng password encoder.
- Trả `401 Unauthorized` với thông báo chung khi email không tồn tại hoặc mật khẩu sai; không tiết lộ trường hợp nào sai.
- Khi hợp lệ, phát hành JWT có thời hạn và trả JSON: `{ "accessToken": "...", "tokenType": "Bearer", "expiresIn": <seconds> }`.
- JWT mang định danh user và role cần cho authorization; không đưa mật khẩu hoặc dữ liệu nhạy cảm vào claims.

### `GET /api/users/me`

- Yêu cầu JWT hợp lệ.
- Trả thông tin user hiện tại tối thiểu gồm `id`, `email`, `role`; không trả hash mật khẩu.
- Dùng endpoint này để xác nhận danh tính trong security context được lấy từ token.

### Endpoint kiểm tra quyền ADMIN

- Tạo `GET /api/admin` (hoặc một endpoint quản trị tương đương trong module hiện có) chỉ cho `ADMIN` truy cập.
- Tài khoản `USER` đã đăng nhập nhận `403 Forbidden`; request thiếu hoặc có JWT không hợp lệ nhận `401 Unauthorized`.
- Nếu endpoint quản trị nghiệp vụ chưa được triển khai, endpoint này chỉ cần trả một response tối thiểu để kiểm tra authorization.

## 5. Thành phần ứng dụng cần có

Đặt code theo module nghiệp vụ hiện tại/định hướng trong `../CORE.md`; tên lớp có thể điều chỉnh theo convention khi triển khai:

- `User` entity và `Role` enum (`USER`, `ADMIN`).
- `UserRepository`: tìm user theo email và kiểm tra email tồn tại.
- DTO request/response riêng cho đăng ký, đăng nhập và thông tin user; không dùng entity làm request/response API.
- `AuthController` và `AuthService`: xử lý đăng ký, đăng nhập và quy tắc nghiệp vụ.
- Password encoder dùng thuật toán chuyên cho password hashing, ví dụ BCrypt. Không dùng mã hóa có thể giải ngược hoặc hash nhanh như SHA-256 thuần.
- `JwtService`: tạo và xác minh access token, kiểm tra chữ ký và thời hạn.
- JWT authentication filter: đọc header `Authorization: Bearer <token>`, xác minh token và thiết lập principal/authorities cho request.
- `SecurityConfig`: để mở đăng ký và đăng nhập; yêu cầu xác thực với API còn lại; giới hạn `/api/admin/**` cho role `ADMIN`. Vô hiệu hóa session cho API stateless.
- Controller cho `/api/users/me` lấy user hiện tại từ principal đã xác thực, không tin user ID do client tự gửi.

Thêm dependency Spring Security và thư viện JWT tương thích với phiên bản Spring Boot đang dùng. Chỉ thêm các dependency cần cho cách triển khai đã chọn.

## 6. Cấu hình và bảo mật

- Đọc secret ký JWT từ biến môi trường, ví dụ `JWT_SECRET`; không đặt secret thật trong `application.properties`, file mẫu hoặc repository.
- Đọc thời hạn access token từ cấu hình môi trường, ví dụ `JWT_EXPIRATION_SECONDS`; chọn giá trị mặc định phù hợp cho local và ghi rõ trong cấu hình.
- Không ghi password, password hash, JWT hoặc secret vào log.
- Không trả stack trace, nội dung token hay chi tiết xác minh mật khẩu trong lỗi API.
- Đăng ký không được tạo ADMIN. Việc khởi tạo tài khoản ADMIN phải là thao tác riêng có kiểm soát ngoài API đăng ký công khai; không thêm cơ chế bootstrap ADMIN nếu chưa có yêu cầu vận hành cụ thể.
- Không lưu JWT trong database trong phạm vi access token stateless này.

## 7. Validation và xử lý lỗi

- Request thiếu/sai định dạng trả `400 Bad Request` theo cấu trúc lỗi API chung của dự án.
- Email đã tồn tại trả `409 Conflict`.
- Thông tin đăng nhập sai hoặc thiếu/sai/hết hạn JWT trả `401 Unauthorized`.
- Người dùng đã xác thực nhưng không đủ quyền trả `403 Forbidden`.
- Dùng exception handling tập trung của dự án nếu đã có; không tạo một định dạng response lỗi riêng cho auth.

## 8. Tiêu chí nghiệm thu

1. Flyway tạo được bảng `users` trên PostgreSQL mới; unique constraint ngăn email trùng.
2. Đăng ký hợp lệ tạo user role `USER`; email trùng và input không hợp lệ bị từ chối với HTTP status phù hợp.
3. Database chỉ chứa password hash; đăng nhập hợp lệ xác minh được bằng password encoder.
4. Đăng nhập sai trả `401` và không phân biệt email không tồn tại với mật khẩu sai trong response.
5. Đăng nhập đúng trả access JWT có hạn dùng; secret được lấy từ môi trường.
6. JWT hợp lệ truy cập được `/api/users/me`; response không chứa password hash.
7. Token thiếu, sai chữ ký hoặc hết hạn bị từ chối ở API cần xác thực.
8. `USER` không truy cập được API ADMIN; `ADMIN` truy cập được; lỗi trả lần lượt `403` và `401` theo trạng thái xác thực.
9. Repository và log không chứa secret, password, password hash hoặc JWT.

## 9. Những điểm chưa thuộc phạm vi / cần chốt khi có nhu cầu

- Chính sách độ dài và độ phức tạp mật khẩu cần thống nhất với yêu cầu sản phẩm; hiện chỉ bắt buộc validate đầu vào và lưu an toàn.
- Cách cấp quyền ADMIN cho môi trường thật chưa được quy định; không cấp quyền này qua đăng ký công khai.
- Refresh token, thu hồi token trước khi hết hạn, xác minh email và giới hạn số lần đăng nhập chưa thuộc phạm vi yêu cầu hiện tại.
