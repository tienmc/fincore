# Requirement: Health check, Actuator và OpenAPI

## Mục tiêu

Cho phép kiểm tra trạng thái ứng dụng và cung cấp tài liệu tương tác cho REST API.

## Yêu cầu

- Tích hợp Spring Boot Actuator và cung cấp health endpoint.
- Health phản ánh trạng thái ứng dụng và các dependency được cấu hình health indicator.
- Tích hợp OpenAPI/Swagger để mô tả và thử các endpoint REST.
- Chỉ công khai các endpoint vận hành cần thiết; không để lộ thông tin nhạy cảm qua Actuator hoặc tài liệu API.

## Tiêu chí nghiệm thu

- Health endpoint trả trạng thái phù hợp khi ứng dụng sẵn sàng và khi dependency thiết yếu không khỏe.
- OpenAPI hiển thị endpoint, phương thức, cấu trúc request/response và mã lỗi đã triển khai.
- Endpoint vận hành không công khai thông tin cấu hình hoặc bí mật.
