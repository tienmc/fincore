# Giải pháp 02 — Đăng ký, đăng nhập, JWT và phân quyền

[Yêu cầu và tiêu chí nghiệm thu](../../phase_1/02_dang_ky_dang_nhap_jwt_phan_quyen.md)

## Cách triển khai

- `auth` xác thực thông tin đăng nhập bằng BCrypt và phát hành JWT. `user` sở hữu bảng `users` và cung cấp các thao tác tạo tài khoản, đọc thông tin đăng nhập và tra cứu hồ sơ qua `UserService`. [AuthService](../../../src/main/java/com/fincore/auth/service/AuthService.java) · [UserService](../../../src/main/java/com/fincore/user/service/UserService.java)
- Flyway tạo bảng `users` và đặt unique constraint cho email để PostgreSQL chặn trùng khi các request đăng ký chạy đồng thời. Đăng ký chuẩn hóa email, băm mật khẩu và gán `Role.USER`. JPA lưu role theo tên enum. [Migration V1](../../../src/main/resources/db/migration/V1__create_users.sql) · [User](../../../src/main/java/com/fincore/user/entity/User.java)
- JWT ký bằng HS256, dùng UUID của user cho claim `sub` và tên enum cho claim `role`. Spring Security xác minh chữ ký và thời hạn, rồi ánh xạ role thành quyền có tiền tố `ROLE_`. API chạy stateless. [JwtService](../../../src/main/java/com/fincore/auth/security/JwtService.java) · [JwtConfig](../../../src/main/java/com/fincore/auth/security/JwtConfig.java) · [SecurityConfig](../../../src/main/java/com/fincore/auth/security/SecurityConfig.java)
- `JWT_SECRET` nhận chuỗi Base64 có ít nhất 32 byte sau khi giải mã. `JWT_EXPIRATION_SECONDS` mặc định là 3600 giây. [Cấu hình ứng dụng](../../../src/main/resources/application.properties)

## Hành vi API

| Endpoint | Thành công | Ca lỗi đã kiểm tra |
| --- | --- | --- |
| `POST /api/auth/register` | `201`, hồ sơ có role `USER` | `400` khi body thiếu hoặc dữ liệu sai, `409` khi email trùng |
| `POST /api/auth/login` | `200` với `accessToken`, `tokenType` và `expiresIn` | `401` với cùng thông báo cho email chưa đăng ký và mật khẩu sai |
| `GET /api/users/me` | `200` với `id`, `email`, `role` và `createdAt` | `401` khi thiếu token, token sai định dạng, sai chữ ký hoặc hết hạn |
| `GET /api/admin` | `200` với JWT của `ADMIN` | `403` với JWT của `USER`, `401` khi thiếu token |

Lỗi validation và lỗi nghiệp vụ đăng ký, đăng nhập dùng `ProblemDetail`. Với lỗi từng field, response chỉ đưa tên field và thông báo validation. [ValidationExceptionHandler](../../../src/main/java/com/fincore/common/exception/ValidationExceptionHandler.java) · [AuthExceptionHandler](../../../src/main/java/com/fincore/auth/controller/AuthExceptionHandler.java)

## Cách kiểm tra lại

1. Chạy Flyway trên database PostgreSQL trống. Kiểm tra bảng `users` được tạo và PostgreSQL từ chối bản ghi có email trùng.
2. Tạo tài khoản qua API đăng ký, đăng nhập và dùng JWT gọi `/api/users/me`. Đối chiếu hồ sơ với response đăng ký.
3. Thử `/api/admin` với JWT của tài khoản `USER`, JWT của tài khoản `ADMIN` đã được cấp quyền riêng và request thiếu JWT. Đối chiếu các mã HTTP trong bảng.
