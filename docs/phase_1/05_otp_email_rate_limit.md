# Requirement: OTP/email và rate limit khi cần

[Giải pháp triển khai](../solutions/phase_1/05_otp_email_rate_limit.md)

## Mục tiêu

Bổ sung xác minh OTP qua email và giới hạn tần suất cho các luồng cần bảo vệ khi use case được xác định.

## Yêu cầu

- Chỉ triển khai khi luồng nghiệp vụ cần xác minh email/OTP hoặc cần hạn chế lạm dụng.
- OTP có thời hạn, chỉ sử dụng được theo chính sách đã chọn và không lưu hoặc ghi log ở dạng có thể bị lộ.
- Giới hạn số lần gửi OTP và số lần thử xác minh trong khoảng thời gian cấu hình được.
- Khi vượt giới hạn, API từ chối request bằng response nhất quán và không gửi thêm email.
- Cấu hình dịch vụ email và giới hạn qua môi trường; không lưu credential thật trong repository.

## Tiêu chí nghiệm thu

- OTP hợp lệ trong thời hạn được chấp nhận; OTP sai hoặc hết hạn bị từ chối.
- Vượt ngưỡng gửi hoặc xác minh bị giới hạn theo cấu hình.
- Có thể bật/tắt hoặc cấu hình các giới hạn theo môi trường mà không lộ secret.
