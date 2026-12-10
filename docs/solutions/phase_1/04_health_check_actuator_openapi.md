# Giải pháp 04 — Health check với Actuator

[Yêu cầu và tiêu chí nghiệm thu](../../phase_1/04_health_check_actuator_openapi.md)

FinCore đã có Spring Boot Actuator trong [build.gradle](../../../build.gradle) và datasource PostgreSQL. Mục 04 dùng hai thành phần này để công khai trạng thái tổng hợp qua `GET /actuator/health`. Cấu hình đã được triển khai theo các bước dưới đây.

## Bước 1. Cấu hình health trong application.properties

Nhóm Actuator ở cuối [application.properties](../../../src/main/resources/application.properties) có các giá trị sau.

```properties
management.endpoints.web.exposure.include=health
management.endpoints.web.discovery.enabled=false
management.endpoint.health.show-details=never
management.endpoint.health.show-components=never
management.endpoint.health.probes.enabled=false
management.health.db.enabled=true
```

Hai dòng đầu chỉ đưa health ra HTTP và tắt trang liệt kê tại `/actuator`. Các dòng tiếp theo ẩn chi tiết, thành phần và tắt các nhóm probe mặc định để phản hồi chỉ có `status`. Dòng cuối bật health indicator cho datasource để trạng thái tổng hợp phản ánh kết nối PostgreSQL. [Tài liệu Spring Boot Actuator](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.health)

## Bước 2. Cấp quyền truy cập trong SecurityConfig.java

Trong `authorizeHttpRequests` của [SecurityConfig.java](../../../src/main/java/com/fincore/auth/security/SecurityConfig.java), giữ các rule sau theo thứ tự.

1. Cho phép `DispatcherType.ERROR` để bộ xử lý `/error` hiện có xử lý lỗi.
2. Cho phép `GET /actuator/health`.
3. Dùng `denyAll()` cho `/actuator` và `/actuator/**`.
4. Áp dụng các rule hiện có cho đăng ký, đăng nhập, role `ADMIN` và các request cần xác thực.

Rule cho phép health phải đứng trước rule chặn chung vì đường dẫn health cũng khớp `/actuator/**`. Dùng lại chuỗi bảo mật và handler JWT hiện có để trả `401` hoặc `403` cho các request bị chặn.

## Bước 3. Nghiệm thu với PostgreSQL

Khởi động PostgreSQL và FinCore, rồi gọi health. Đổi cổng `3000` theo `APP_PORT` nếu cần.

```bash
curl -i http://localhost:3000/actuator/health
```

| Ca kiểm tra | Kết quả kỳ vọng |
| --- | --- |
| Gọi health không kèm JWT khi PostgreSQL hoạt động | `200` với `{"status":"UP"}` |
| Ngắt kết nối PostgreSQL trong môi trường kiểm thử sau khi FinCore đã khởi động | `503` với `{"status":"DOWN"}` |
| Khôi phục PostgreSQL và gọi lại health | `200` với `{"status":"UP"}` |
| Gọi `/actuator`, `/actuator/env`, `/actuator/configprops`, `/actuator/heapdump` và `/actuator/health/db` | `401` nếu thiếu JWT, `403` nếu JWT hợp lệ |

Flyway cần kết nối PostgreSQL lúc khởi động, vì vậy thực hiện ca ngắt kết nối sau khi ứng dụng đã lên. Chạy `./gradlew test` với PostgreSQL hoạt động để kiểm tra ứng dụng khởi tạo thành công.
