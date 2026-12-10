---
name: fincore-solution-docs
description: Viết, cập nhật hoặc review tài liệu giải pháp triển khai FinCore theo từng bước từ một yêu cầu trong docs/phase_*. Dùng khi người dùng nhờ viết solution, làm rõ phương án hoặc chuẩn hóa tài liệu để các lần triển khai tạo cùng hành vi có thể kiểm chứng.
---

# Tài liệu giải pháp FinCore

Viết tiếng Việt theo convention trong `docs/solutions/README.md`. Lưu solution tại `docs/solutions/<phase>/<tên-file-yêu-cầu>.md`. Khi thêm tài liệu, nối liên kết hai chiều với yêu cầu và bổ sung mục lục giải pháp.

## Đọc yêu cầu và mã nguồn

- Đọc yêu cầu, tiêu chí nghiệm thu và solution liên quan. Đối chiếu repo hiện tại để xác định phần đã có, phần cần làm và điều nào mới là giả định. Dẫn link tới các file có bằng chứng.
- Kiểm tra phiên bản dependency và hành vi framework có ảnh hưởng đến phương án. Khi đề xuất API hoặc property phụ thuộc phiên bản, kiểm tra trong tài liệu chính thức hoặc mã nguồn đúng phiên bản.
- Chọn một phương án chính bám convention dự án. Nêu lý do cho quyết định ảnh hưởng đến contract, phạm vi thay đổi hoặc khả năng bảo trì. Giữ thay đổi ở phạm vi tài liệu khi yêu cầu chỉ là viết solution.

## Viết hướng dẫn triển khai

- Mở đầu bằng hiện trạng ngắn. Sau đó viết các mục `Bước 1`, `Bước 2` theo thứ tự người đọc thực hiện. Mỗi bước ưu tiên một file hoặc một việc nhỏ. Chỉ nhóm nhiều file khi chúng cần cùng một thay đổi, rồi liệt kê rõ từng file.
- Trong mỗi bước, chỉ rõ file và vị trí cần mở, dòng hoặc đoạn cần thêm hay sửa, ý nghĩa của thay đổi và cách nhận biết nó đã hoạt động. Nếu bước này phụ thuộc bước sau mới chạy được, ghi số bước cần đọc tiếp.
- Giải thích ngắn các dòng mới và dùng ví dụ cụ thể khi có ích. Đặt bảng tóm tắt hoặc thông tin tham chiếu bên cạnh bước liên quan để người đọc vẫn theo được thứ tự. Với phần đã triển khai, trình bày các bước để đọc lại hoặc tái hiện và ghi rõ trạng thái hiện tại.
- Ghi rõ logic hoặc DTO hiện có cần tái sử dụng và các contract phải được giữ. Đặt nghiệm thu tổng hợp sau các bước triển khai.
- Chốt các giá trị quyết định hành vi như route, method, quyền, config key, giá trị mặc định, status, header, schema và trường bắt buộc. Dùng bảng khi từng trường hợp có kết quả khác nhau.
- Đặt quy tắc tại đúng điểm thực thi. Ví dụ, với Spring Security, ghi rõ thứ tự matcher nếu đổi vị trí có thể đổi quyền truy cập. Nếu body phải chỉ chứa một trường, kiểm tra cấu hình mặc định có sinh thêm trường hay không.
- Dùng đoạn code ngắn cho phần dễ hiểu sai. Ưu tiên cách sẵn có của framework đã được xác nhận. Bỏ chú thích, annotation hoặc lớp trung gian lặp lại thông tin mà framework đã suy ra đúng.
- Chốt chi tiết triển khai khi khác biệt ảnh hưởng đến kết quả hoặc độ dễ đọc. Nếu người dùng cần cùng patch qua nhiều lần sinh, ghi patch hoặc bản triển khai tham chiếu khi họ yêu cầu. Ở mức hành vi, so sánh contract đã chuẩn hóa và xác định rõ nội dung nào có thể khác, như thứ tự key hoặc mô tả hiển thị.

## Xác nhận kết quả

- Liên kết từng tiêu chí nghiệm thu với ca kiểm thử và kết quả kỳ vọng cụ thể. Với API, chọn ca thành công, lỗi đại diện và những nhánh cấu hình thay đổi hành vi. Dùng lệnh hoặc assertion có thể chạy lại cho kết quả cần đối chiếu giữa nhiều lần sinh.
- Kiểm tra liên kết nội bộ và rà soát snippet theo mã nguồn hiện tại. Ghi rõ nội dung đã xác minh trên repo, phần chỉ đọc tài liệu và phần đã thử qua runtime. Khi đánh giá nhiều lần sinh, báo riêng diff mã nguồn, diff tài liệu API và hành vi HTTP. Gọi đúng tên hai biến thể viết trong cùng phiên khi phép thử không có các lần sinh độc lập.
