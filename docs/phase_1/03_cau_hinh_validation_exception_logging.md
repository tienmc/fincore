# Requirement: Cấu hình môi trường, validation, exception handling, API response và logging

[Giải pháp triển khai](../solutions/phase_1/03_cau_hinh_validation_exception_logging.md)

## Mục tiêu

Chuẩn hóa cấu hình ứng dụng và cách API kiểm tra đầu vào, trả lỗi và ghi log.

## Yêu cầu

- Cấu hình theo môi trường, nhận giá trị thay đổi qua environment variables; không đưa secret thật vào repository.
- Dùng Jakarta Bean Validation để kiểm tra dữ liệu đầu vào tại biên API.
- Xử lý lỗi tập trung, ánh xạ lỗi validation và lỗi nghiệp vụ thành HTTP status phù hợp.
- API dùng cấu trúc response nhất quán cho kết quả thành công và lỗi; lỗi trả về không làm lộ stack trace hoặc thông tin nhạy cảm.
- Logging có thông tin đủ để truy vết request và lỗi, nhưng không ghi password, token hoặc dữ liệu nhạy cảm.

## Tiêu chí nghiệm thu

- Cấu hình có thể thay đổi theo môi trường mà không sửa mã nguồn.
- Request không hợp lệ trả lỗi có cấu trúc và mã HTTP phù hợp.
- Exception được xử lý tập trung; log có thông tin chẩn đoán nhưng response không chứa chi tiết nội bộ.
