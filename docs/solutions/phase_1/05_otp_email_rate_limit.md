# Giải pháp 05 — OTP/email và rate limit khi cần

[Yêu cầu và tiêu chí nghiệm thu](../../phase_1/05_otp_email_rate_limit.md)

FinCore hiện đăng ký và đăng nhập bằng email/mật khẩu, sau đó dùng JWT để xác thực các request cần tài khoản. Repo đang dùng PostgreSQL và Flyway. [AuthService](../../../src/main/java/com/fincore/auth/service/AuthService.java) · [SecurityConfig](../../../src/main/java/com/fincore/auth/security/SecurityConfig.java) · [build.gradle](../../../build.gradle)

## Bước 1. Chốt luồng cần xác minh email

Xác minh email một lần trước khi cấp JWT cho tài khoản. Sau khi kiểm tra đúng mật khẩu, `POST /api/auth/login` yêu cầu OTP nếu `users.is_verified = false`. Khi người dùng gửi lại thông tin đăng nhập cùng mã hợp lệ, ghi `is_verified = true` rồi mới cấp JWT. Các lần đăng nhập sau dùng email và mật khẩu như hiện tại. [Giải pháp xác thực mục 02](02_dang_ky_dang_nhap_jwt_phan_quyen.md) · [NIST về mã xác nhận địa chỉ](https://pages.nist.gov/800-63-4/sp800-63a/ial-general/#requirements-for-confirmation-codes)

## Bước 2. Tạo bảng mẫu và lịch sử gửi email

Trong `src/main/resources/db/migration`, thêm `V2__add_email_tables.sql` sau migration hiện có. Tạo `email_templates` để lưu mẫu và `emails` để lưu từng email gửi đi. Cả hai bảng dùng chung cho OTP và các loại email khác. [Migration V1](../../../src/main/resources/db/migration/V1__create_users.sql)

### Bảng `email_templates`

| Cột | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `id` | `UUID PRIMARY KEY DEFAULT gen_random_uuid()` | ID dùng để chọn mẫu |
| `subject` | `TEXT NOT NULL` | Mẫu tiêu đề, có thể chứa biến như `{{transaction_id}}` |
| `body` | `TEXT NOT NULL` | Mẫu nội dung văn bản, có thể chứa biến như `{{customer_name}}` |
| `created_at` | `TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP` | Thời điểm tạo mẫu |

### Bảng `emails`

| Cột | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `id` | `UUID PRIMARY KEY DEFAULT gen_random_uuid()` | ID của email |
| `template_id` | `UUID NOT NULL REFERENCES email_templates(id)` | Mẫu dùng để tạo email |
| `recipient_emails` | `TEXT[] NOT NULL` | Danh sách một hoặc nhiều địa chỉ nhận tại thời điểm gửi |
| `subject` | `TEXT NOT NULL` | Tiêu đề sau khi điền biến. Với thư có dữ liệu chỉ dùng lúc gửi, lưu tiêu đề mẫu |
| `bindings` | `JSONB NOT NULL DEFAULT '{}'::jsonb` | Đối tượng JSON chứa dữ liệu riêng của email để điền vào mẫu |
| `status` | `TEXT NOT NULL DEFAULT 'PENDING'` | `PENDING` khi tạo, `SENT` khi SMTP chấp nhận thư, `FAILED` khi SMTP báo lỗi |
| `created_at` | `TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP` | Thời điểm tạo bản ghi |
| `sent_at` | `TIMESTAMPTZ NULL` | Thời điểm SMTP chấp nhận thư. Để `NULL` ở trạng thái `PENDING` hoặc `FAILED` |

Thêm ràng buộc `CHECK` cho danh sách người nhận có ít nhất một phần tử (`cardinality(recipient_emails) > 0`), cho ba giá trị `status`, cho `sent_at` chỉ có giá trị khi `status = 'SENT'` và cho `bindings` có kiểu đối tượng JSON. Dùng khóa ngoại để giữ mẫu đang được tham chiếu bởi lịch sử gửi. Trong module `email`, ánh xạ hai bảng thành `EmailTemplate` và `Email` cùng repository tương ứng. Module `user` gọi service của module `email` để chuẩn bị và gửi thư. [Quy ước module](../../ARCHITECTURE.md#quy-tắc-module)

Thêm mẫu OTP mặc định trong migration với ID `f5483332-3847-4b5c-9c1d-b040182b7036`, `subject` là `Xác minh địa chỉ email` và `body` là `Mã xác minh của bạn là {{otp}}. Mã có hiệu lực trong {{expires_in_seconds}} giây.` Chọn mẫu theo UUID cấu hình ở bước 3.

### Cột xác minh trên `users`

Trong cùng migration, chỉ thêm `users.is_verified BOOLEAN NOT NULL DEFAULT FALSE`. Tài khoản cũ và mới đều bắt đầu với `false`. Ánh xạ cột vào `User` bằng trường `boolean verified`. Chỉ đặt `true` sau khi người dùng nhập đúng mã còn hạn. [User](../../../src/main/java/com/fincore/user/entity/User.java)

## Bước 3. Cấu hình tính năng và SMTP

Trong `build.gradle`, thêm `implementation 'org.springframework.boot:spring-boot-starter-mail'` vào `dependencies` và dùng phiên bản do Spring Boot quản lý. Đặt adapter SMTP trong `email/integration`, dùng `JavaMailSender` để gửi email văn bản từ địa chỉ gửi, danh sách địa chỉ nhận, tiêu đề và nội dung mà service email truyền vào. Chốt kết nối SMTP cổng `587` với xác thực và STARTTLS bắt buộc. Trong `application.properties`, dùng các khóa dạng `spring.mail.properties[mail.smtp.<tên>]`. Đặt `auth`, `starttls.enable`, `starttls.required` và `ssl.checkserveridentity` thành `true`. Đặt `sendpartial=false` để SMTP từ chối một người nhận thì cả lần gửi báo lỗi. Đặt `connectiontimeout`, `timeout` và `writetimeout` lần lượt là `5000`, `3000` và `5000` ms. [Spring Boot 4.2 — Sending Email](https://docs.spring.io/spring-boot/reference/io/email.html) · [Cấu hình SMTP của Angus Mail](https://eclipse-ee4j.github.io/angus-mail/docs/api/org.eclipse.angus.mail/org/eclipse/angus/mail/smtp/package-summary.html)

Thêm nhóm `fincore.email-verification` vào cuối `application.properties`. Ánh xạ các biến dưới đây vào cấu hình nhóm bằng placeholder và ghi các giá trị mặc định hoặc placeholder trống trong `.env.example`. [application.properties](../../../src/main/resources/application.properties) · [.env.example](../../../.env.example)

| Biến môi trường | Khóa sau prefix | Mặc định |
| --- | --- | --- |
| `EMAIL_VERIFICATION_ENABLED` | `enabled` | `false` |
| `EMAIL_OTP_TTL_SECONDS` | `ttl-seconds` | `600` |
| `EMAIL_OTP_RATE_LIMIT` | `rate-limit` | `5` lượt gửi và thử mã cộng lại, tính theo tài khoản |
| `EMAIL_OTP_RATE_WINDOW_SECONDS` | `rate-window-seconds` | `300` giây (5 phút) |
| `EMAIL_OTP_FROM` | `from` | Trống, bắt buộc khi bật. Địa chỉ gửi do dịch vụ SMTP cho phép |
| `EMAIL_OTP_TEMPLATE_ID` | `template-id` | `f5483332-3847-4b5c-9c1d-b040182b7036`, UUID của mẫu OTP được tạo ở bước 2 |

Ánh xạ `EMAIL_SMTP_HOST`, `EMAIL_SMTP_USERNAME`, `EMAIL_SMTP_PASSWORD` và `EMAIL_SMTP_PORT` vào `spring.mail.host`, `spring.mail.username`, `spring.mail.password` và `spring.mail.port`. Cổng mặc định là `587`, ba giá trị còn lại mặc định trống. Cấp cấu hình theo môi trường hoặc qua `.env` local. File mẫu chỉ có giá trị mặc định và các trường bí mật để trống.

Khi dùng Mailpit để thử OTP ở máy local, chuẩn bị chứng chỉ `smtp.crt`, khóa `smtp.key` và file `smtp.env` có `MP_SMTP_AUTH` trong `.env.mailpit/`. Cấu hình FinCore kết nối `127.0.0.1:1025` với thông tin xác thực tương ứng và tin cậy chứng chỉ local qua `spring.mail.ssl.bundle`. Thêm `COMPOSE_PROFILES=otp` vào `.env` để `docker compose up -d` khởi động cả Mailpit. Mở hộp thư tại `http://localhost:8025`. Dữ liệu hộp thư được lưu trong `.env.mailpit/data/`. [Docker Compose](../../../docker-compose.yml) · [Cấu hình SMTP của Mailpit](https://mailpit.axllent.org/docs/configuration/smtp-authentication/)

Đăng ký `com.fincore.email.config.EmailAutoConfiguration` trong `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` để Spring Boot nạp lớp này khi khởi động. `@AutoConfiguration(after = MailSenderAutoConfiguration.class)` bảo đảm Spring Boot xử lý cấu hình mail trước khi kiểm tra `@ConditionalOnBean(JavaMailSender.class)`. Khi có bean `JavaMailSender`, cấu hình tạo adapter dùng chung `SmtpEmailSender`. [EmailAutoConfiguration](../../../src/main/java/com/fincore/email/config/EmailAutoConfiguration.java) · [AutoConfiguration.imports](../../../src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports)

Đặt lớp bind cấu hình trong `user/config` với `@ConfigurationProperties` và `@Validated`. Chỉ đăng ký cấu hình và service xác minh OTP khi `fincore.email-verification.enabled=true` bằng `@ConditionalOnProperty`. Khi bật OTP, ứng dụng dừng lúc khởi động nếu thiếu cấu hình SMTP hoặc địa chỉ gửi, giới hạn hoặc thời lượng không dương, mẫu không tồn tại hoặc cú pháp biến sai. Giá trị ứng với từng biến được kiểm tra khi dựng thư. Khi tắt, API đăng nhập cấp JWT sau khi kiểm tra mật khẩu.

## Bước 4. Cấp mã và xác minh trong service

Trong `email/service`, tạo `EmailService` để đọc mẫu theo `template_id`, gọi `EmailTemplateRenderer.render(template, bindings)` và cập nhật lịch sử gửi. Truyền một `Map` chứa các cặp key và value để dựng cả `subject` lẫn `body`. Với mỗi `{{key}}`, renderer tìm `bindings.get(key)` và thay một lần bằng giá trị văn bản. Tên key chứa chữ ASCII, số hoặc dấu gạch dưới và bắt đầu bằng chữ hoặc dấu gạch dưới. Báo lỗi trước khi ghi dòng `emails` nếu thiếu mẫu hoặc một key trong mẫu có giá trị thiếu hoặc `null`. Ví dụ, với `bindings` là `{"transaction_id":"TX-1024"}`, cả tiêu đề và nội dung đều có thể dùng `{{transaction_id}}`. [EmailTemplateRenderer](../../../src/main/java/com/fincore/email/service/EmailTemplateRenderer.java)

Service email kiểm tra danh sách người nhận có ít nhất một địa chỉ và từng địa chỉ hợp lệ trước khi lưu. Một dòng `emails` dùng chung một bộ `bindings` cho toàn bộ người nhận trong trường `To`. Nếu cần cá nhân hóa nội dung cho từng người hoặc giữ riêng địa chỉ người nhận, tạo một dòng email cho mỗi người.

Với thư có dữ liệu chỉ dùng lúc gửi, truyền renderer một map gồm cả dữ liệu lưu được và dữ liệu tạm. Lưu tiêu đề mẫu cùng các binding được phép lưu. Chuyển tiêu đề và nội dung đã điền giá trị trực tiếp cho adapter SMTP. Ví dụ, với email OTP gửi đến email của tài khoản, lưu `expires_in_seconds` từ cấu hình. Mẫu mặc định dùng key `otp` cho mã thật, giá trị này chỉ có trong map truyền renderer.

Trong `EmailVerificationService`, nhận ID tài khoản sau khi `AuthService` đã kiểm tra mật khẩu. Đọc email và trạng thái xác minh từ `users`. Nếu tài khoản đã xác minh, tiếp tục cấp JWT. Dùng `Clock` để xác định hạn mã và các mốc giới hạn. [EmailVerificationService](../../../src/main/java/com/fincore/user/service/EmailVerificationService.java)

- **Cấp mã.** Kiểm tra giới hạn chung rồi tạo sáu chữ số bằng `SecureRandom`, giữ cả số 0 ở đầu. Dựng thư và lưu dòng `emails` ở trạng thái `PENDING`. Sau khi lưu thành công, tính một lượt và giữ HMAC của mã cùng hạn sử dụng theo ID tài khoản trong bộ nhớ. Mỗi lần cấp thay thế mã cũ. Dùng khóa HMAC ngẫu nhiên chỉ tồn tại trong tiến trình và đưa email của tài khoản vào dữ liệu tính HMAC.
- **Gửi email.** Gọi SMTP sau khi đã lưu dòng `emails`. Khi SMTP chấp nhận thư, đặt `SENT` và ghi `sent_at`. Khi SMTP báo lỗi, đặt `FAILED`, giữ `sent_at = NULL` và trả `503`. Lượt cấp vẫn được tính.
- **Xác minh.** Tính một lượt cho mỗi lần thử hợp lệ về định dạng và còn trong giới hạn. So khớp HMAC của mã nhập với mã hiện tại bằng `MessageDigest.isEqual` và kiểm tra mã còn hạn. Khi mã hợp lệ, ghi `users.is_verified = true` trong transaction. Sau khi commit thành công, xóa trạng thái OTP của tài khoản khỏi bộ nhớ.
- **Giới hạn tần suất.** Mỗi tài khoản có một bộ đếm chung trong bộ nhớ cho cả gửi và thử mã. Mặc định, một lượt gửi và bốn lượt thử dùng hết 5 lượt trong cùng 5 phút. Khoảng đếm bắt đầu từ lượt đầu tiên được tính. Xin mã mới dùng thêm một lượt trong khoảng hiện tại. Khi hết lượt, cả hai thao tác trả `429` đến khi khoảng đếm kết thúc. Lượt tiếp theo mở một khoảng mới. Dọn trạng thái khi cả mã và khoảng đếm đều hết hạn.

Tuần tự hóa thao tác cấp và xác minh theo tài khoản trong ứng dụng để hai yêu cầu đồng thời dùng chung mã và bộ đếm. Thực hiện SMTP ngoài đoạn xử lý tuần tự. Luồng OTP chạy trên một instance vì dùng bộ nhớ cục bộ. Khởi động lại làm mất mã đang chờ và bộ đếm. Kết quả `is_verified` đã ghi vẫn được giữ trong PostgreSQL.

Dùng lại cơ chế log theo request ID và route của mục 03. Tránh log body request, nội dung thư, dữ liệu SMTP, MAC và khóa HMAC, kể cả ở nhánh lỗi. [Hợp đồng lỗi và logging mục 03](03_cau_hinh_validation_exception_logging.md)

## Bước 5. Xác minh OTP trong API đăng nhập

`POST /api/auth/login` nhận `email`, `password` và trường tùy chọn `otp` gồm đúng sáu chữ số ASCII. Giữ mã dưới dạng chuỗi để giữ số 0 ở đầu. Cả lần xin mã và lần nhập mã đều phải cung cấp đúng mật khẩu. Bỏ trường `otp` khi xin mã. Thêm trường `otp` khi xác minh. [LoginRequest](../../../src/main/java/com/fincore/auth/dto/request/LoginRequest.java) · [AuthService](../../../src/main/java/com/fincore/auth/service/AuthService.java)

| Trường hợp | HTTP và phản hồi |
| --- | --- |
| Sai email hoặc mật khẩu | `401` theo hợp đồng đăng nhập hiện tại |
| Mật khẩu đúng, OTP tắt hoặc tài khoản đã xác minh | `200` với `accessToken`, `tokenType` và `expiresIn` |
| Mật khẩu đúng, chưa xác minh, chưa nhập mã | Gửi mã và trả `202` với `{"status":"OTP_REQUIRED"}` và `Cache-Control: no-store` |
| Mật khẩu đúng và OTP hợp lệ | Ghi `is_verified = true`, dùng mã một lần rồi trả `200` kèm JWT |
| Request sai định dạng | `400` theo handler validation hiện tại |
| Mã sai, đã hết hạn hoặc chưa có mã | `400`, detail `Verification code is invalid or expired.` |
| Hết lượt trong giới hạn OTP chung | `429`, detail `Too many requests.`, `Cache-Control: no-store` và `Retry-After` bằng số giây còn lại của khoảng đếm, làm tròn lên và tối thiểu `1` |
| Thiếu mẫu, lỗi dựng thư hoặc SMTP báo lỗi khi cấp mã | `503`, detail `Email delivery is temporarily unavailable.` |

JWT đã cấp trước khi bật OTP vẫn có hiệu lực đến hạn hiện tại. Các lần đăng nhập mới của tài khoản chưa xác minh đi qua bước OTP. Ánh xạ lỗi bằng `ApiProblems` để giữ định dạng lỗi và request ID. [AuthExceptionHandler](../../../src/main/java/com/fincore/auth/controller/AuthExceptionHandler.java) · [ApiProblems](../../../src/main/java/com/fincore/common/response/ApiProblems.java)

Định dạng lỗi dùng `application/problem+json` và request ID theo hợp đồng hiện tại. [RFC 6585 về HTTP 429](https://www.rfc-editor.org/rfc/rfc6585.html#section-4) · [RFC 9110 về Retry-After](https://www.rfc-editor.org/rfc/rfc9110.html#section-10.2.3)

## Bước 6. Nghiệm thu

Chạy `./gradlew test` với PostgreSQL kiểm thử. `EmailVerificationLoginTests` dùng MockMvc, adapter SMTP giả và `Clock` điều khiển được. [EmailVerificationLoginTests](../../../src/test/java/com/fincore/auth/EmailVerificationLoginTests.java)

| Ca kiểm tra | Kết quả kỳ vọng |
| --- | --- |
| Migration trên DB mới và trên DB có tài khoản cũ | Flyway tạo `email_templates`, `emails` và mẫu OTP mặc định. Cả tài khoản cũ và mới có `is_verified = false`. Khi bật OTP, họ xác minh ở lần đăng nhập tiếp theo |
| Dùng cùng mẫu thông báo giao dịch với hai bộ `bindings` khác nhau | Cả hai email có cùng `template_id`. Tiêu đề đã lưu và nội dung gửi hiển thị dữ liệu riêng của từng email |
| Gửi cùng nội dung cho hai địa chỉ | Một dòng `emails` lưu cả hai địa chỉ, thư có cả hai người nhận trong `To` và có trạng thái `SENT` sau khi SMTP chấp nhận |
| Danh sách người nhận rỗng hoặc có địa chỉ sai định dạng | Service báo lỗi trước khi lưu dòng `emails` hoặc gọi SMTP |
| SMTP từ chối một địa chỉ trong nhóm người nhận | SMTP không nhận nội dung thư. Dòng `emails` có trạng thái `FAILED` và `sent_at = NULL` |
| Mẫu OTP có cú pháp sai hoặc dùng key chưa được truyền giá trị sau khi ứng dụng đã khởi động | Gửi trả `503`. Dữ liệu gửi thư, mã đang chờ và lượt cấp giữ nguyên |
| Dùng mã xác minh trong tiêu đề mẫu và truyền giá trị tương ứng khi dựng thư | Tiêu đề gửi qua SMTP có mã. `emails.subject` lưu tiêu đề mẫu và `emails.bindings` chỉ chứa dữ liệu được phép lưu |
| Xin mã rồi đăng nhập với OTP đúng trước khi hết hạn | Lần đầu trả `202` và `is_verified` còn `false`. Thư gửi đúng tài khoản, mã có đủ sáu chữ số và lịch sử ghi `SENT`. Lần sau trả `200`, đặt `is_verified = true` và cấp JWT dùng được với `/api/users/me`. Đăng nhập tiếp theo dùng mật khẩu |
| Nhập mã sai, nhập mã khi chưa xin mã, hoặc nhập mã đúng tại thời điểm hết hạn | Trả `400`, tính một lượt thử và giữ `is_verified = false` |
| Gửi một lần, thử sai bốn lần rồi thử cả gửi lẫn xác minh trong cùng 5 phút | Hai yêu cầu tiếp theo đều trả `429` với `Retry-After`. Số dòng `emails`, số thư gửi và mã đang chờ giữ nguyên. Đủ 5 phút thì yêu cầu tiếp theo mở khoảng đếm mới |
| Xin hai mã liên tiếp có giá trị khác nhau rồi thử mã đầu tiên | Hai lần gửi dùng hai lượt. Mã cũ trả `400` và dùng thêm một lượt trong cùng khoảng đếm |
| Hai request gửi đồng thời khi chỉ còn một lượt | Trả `202` và `429`, adapter nhận đúng một thư |
| SMTP báo lỗi | Gửi trả `503`, dòng email có `FAILED` và `sent_at = NULL`. Lượt gửi vẫn được tính vào giới hạn chung |
| Tắt tính năng và bỏ cấu hình SMTP | Ứng dụng khởi động. Đăng nhập đúng mật khẩu trả `200` kèm JWT cho tài khoản chưa xác minh |
| Bật tính năng với cấu hình SMTP thiếu hoặc UUID mẫu không tồn tại | App báo lỗi lúc khởi động |
| Khởi động lại ứng dụng sau khi một tài khoản đã xác minh và một tài khoản còn mã chờ | Tài khoản đã xác minh giữ `is_verified = true`. Tài khoản còn chờ cần yêu cầu mã mới |
| Gửi qua SMTP kiểm thử có STARTTLS | Hộp thư thử nghiệm nhận mã. Gửi mã kèm thông tin đăng nhập để nhận JWT |
| Kiểm tra dữ liệu, response và log trong các ca trên | `users` chỉ có thêm `is_verified`. PostgreSQL, response và log không chứa mã OTP thực tế, bản HMAC hoặc khóa HMAC. Thư nhận được có mã ở vị trí mẫu khai báo |
