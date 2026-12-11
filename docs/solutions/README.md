# Giải pháp triển khai FinCore

[CORE.md](../CORE.md) mô tả mục tiêu và lộ trình. [ARCHITECTURE.md](../ARCHITECTURE.md) mô tả cấu trúc dự án và ranh giới module. Các thư mục phase ở cấp `docs/` chứa yêu cầu và tiêu chí nghiệm thu.

Trong `solutions/`, mỗi tài liệu mô tả cách triển khai một yêu cầu, gồm hiện trạng, quyết định kỹ thuật và cách kiểm tra. Đặt file theo cùng thư mục phase, số thứ tự và tên với file yêu cầu tương ứng để dễ đối chiếu.

## Phase 1

- [02 — Đăng ký, đăng nhập, JWT và phân quyền](phase_1/02_dang_ky_dang_nhap_jwt_phan_quyen.md)
- [03 — Cấu hình môi trường, validation, exception handling, API response và logging](phase_1/03_cau_hinh_validation_exception_logging.md)
- [04 — Health check với Actuator](phase_1/04_health_check_actuator_openapi.md)
- [05 — OTP/email và rate limit khi cần](phase_1/05_otp_email_rate_limit.md)
