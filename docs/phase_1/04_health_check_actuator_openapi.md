# Yêu cầu 04 — Health check với Actuator

[Giải pháp triển khai](../solutions/phase_1/04_health_check_actuator_openapi.md)

## Mục tiêu

Cho phép hệ thống giám sát kiểm tra trạng thái của FinCore và kết nối PostgreSQL.

## Yêu cầu

- Dùng Spring Boot Actuator để cung cấp `GET /actuator/health` công khai.
- Bật health indicator cho PostgreSQL để trạng thái tổng hợp phản ánh khả năng kết nối cơ sở dữ liệu.
- Giới hạn phản hồi health ở trường `status` và chặn các đường dẫn Actuator còn lại.

## Tiêu chí nghiệm thu

- Khi ứng dụng đã khởi động, gọi `GET /actuator/health` không cần JWT. PostgreSQL hoạt động thì endpoint trả `200` với `{"status":"UP"}`. Khi mất kết nối, endpoint trả `503` với `{"status":"DOWN"}`. Khi kết nối phục hồi, endpoint trả lại `200` với `{"status":"UP"}`.
- Các đường dẫn Actuator còn lại, gồm cả `/actuator` và `/actuator/health/db`, trả `401` nếu thiếu JWT và `403` nếu JWT hợp lệ.
