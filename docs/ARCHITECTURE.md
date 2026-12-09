# Kiến trúc và cấu trúc thư mục FinCore

Tài liệu này mô tả cấu trúc mục tiêu cho FinCore và lộ trình mở rộng từ project Spring Boot hiện tại. Đây là modular monolith: một ứng dụng có thể deploy, bên trong chia thành các module nghiệp vụ. Chưa cần tách microservice.

## Hiện trạng

Project đã có nền tảng Spring Boot, PostgreSQL, Flyway và các module `auth`, `user` cho đăng ký, đăng nhập và phân quyền. Cấu trúc bên dưới bao gồm cả những module dự kiến. Tạo thêm package khi bắt đầu triển khai module tương ứng.

## Cấu trúc đích

```text
fincore/
├── docs/
│   ├── ARCHITECTURE.md
│   ├── CORE.md
│   ├── phase_1/                        # Yêu cầu Phase 1
│   └── solutions/                      # Giải pháp đã triển khai, theo phase
├── gradle/
├── src/
│   ├── main/
│   │   ├── java/com/fincore/
│   │   │   ├── FincoreApplication.java
│   │   │   ├── config/                 # Cấu hình Spring dùng chung
│   │   │   ├── common/                 # Tiện ích thật sự dùng chung giữa module
│   │   │   │   ├── exception/
│   │   │   │   ├── response/
│   │   │   │   └── web/
│   │   │   ├── auth/                   # Đăng ký, đăng nhập, xác thực
│   │   │   ├── user/                   # Hồ sơ người dùng và tra cứu user
│   │   │   ├── wallet/                 # Ví và số dư
│   │   │   ├── transaction/            # Giao dịch và ledger
│   │   │   ├── payment/                # Tích hợp cổng thanh toán
│   │   │   ├── notification/           # Email/OTP/thông báo khi cần
│   │   │   └── analytics/              # Báo cáo khi có use case
│   │   └── resources/
│   │       ├── application.properties
│   │       └── db/migration/           # SQL Flyway: V1__..., V2__...
│   └── test/
│       ├── java/com/fincore/           # Test theo package/module tương ứng
│       └── resources/                  # Cấu hình/dữ liệu riêng cho test
├── .env.example
├── docker-compose.yml
├── build.gradle
└── settings.gradle
```

Package cấp đầu tiên theo module nghiệp vụ. Bên trong mỗi module, đặt class vào package theo vai trò để khi thêm một tính năng có thể tìm thấy API, xử lý nghiệp vụ và truy cập dữ liệu của tính năng đó trong cùng module. Ví dụ `com.fincore.wallet`:

```text
wallet/
├── controller/
│   └── WalletController.java
├── service/
│   └── WalletService.java
├── repository/
│   └── WalletRepository.java
├── entity/
│   └── Wallet.java
├── dto/
│   ├── request/
│   └── response/
├── mapper/
│   └── WalletMapper.java
├── enums/
│   └── WalletStatus.java
├── exception/
│   └── InsufficientBalanceException.java
└── event/
```

Các module như `auth`, `user` và `transaction` áp dụng cùng quy ước. Chỉ tạo package con khi có class thuộc vai trò đó.

## Vai trò các phần

| Folder | Nên chứa | Không nên chứa |
| --- | --- | --- |
| `config` | Cấu hình Spring cấp ứng dụng: serialization JSON, OpenAPI, CORS, cấu hình client dùng chung và wiring bean khi cần | Quy tắc nghiệp vụ, controller, repository nghiệp vụ hoặc cấu hình riêng của một adapter nếu có thể đặt trong module đó |
| `common` | Exception/response/web component thật sự dùng chung giữa nhiều module và không thuộc riêng nghiệp vụ nào | Mọi class chưa biết đặt đâu; entity, repository, DTO hoặc service nghiệp vụ; tiện ích chỉ có một nơi dùng |
| `<module>/controller` | REST endpoint, validation theo DTO và ánh xạ kết quả hoặc lỗi riêng của module sang HTTP | Truy vấn database, gọi broker trực tiếp hoặc điều phối nghiệp vụ |
| `<module>/service` | Điều phối use case, đặt ranh giới transaction và kiểm tra quyền theo nghiệp vụ | Chi tiết HTTP, câu truy vấn SQL, listener hoặc lịch chạy |
| `<module>/repository` | Spring Data repository và truy vấn dữ liệu do module sở hữu | Điều phối use case hoặc truy cập bảng do module khác sở hữu |
| `<module>/entity` | JPA entity, quan hệ và quy tắc gắn với trạng thái của chính entity | Response HTTP, gọi repository hoặc gọi dịch vụ ngoài |
| `<module>/dto/request` | Dữ liệu nhận từ API và annotation validation đầu vào | Quy tắc cần tra cứu dữ liệu hoặc điều phối nghiệp vụ |
| `<module>/dto/response` | Dữ liệu API trả về cho client | JPA entity hoặc chi tiết schema lưu trữ |
| `<module>/mapper` | Chuyển đổi giữa DTO và entity hoặc kết quả của service | Truy vấn dữ liệu hoặc quyết định nghiệp vụ |
| `<module>/enums` | Các tập giá trị cố định thuộc module, ví dụ `WalletStatus` | Trạng thái chỉ thuộc module khác |
| `<module>/exception` | Exception nghiệp vụ riêng của module, ví dụ `InsufficientBalanceException` | Quyết định mã trạng thái HTTP |
| `<module>/event` | Kiểu dữ liệu mô tả sự kiện nghiệp vụ của module | Chi tiết kết nối hoặc cấu hình Kafka/NATS |
| `<module>/messaging` | Producer, consumer và outbox relay của module khi có tích hợp broker | Quy tắc nghiệp vụ trong listener |
| `<module>/scheduling` | `@Scheduled` job, thiết lập lịch và cơ chế chống chạy trùng | Quy tắc nghiệp vụ hoặc cập nhật dữ liệu trực tiếp từ job |
| `<module>/integration` | Adapter gọi cổng thanh toán, dịch vụ email, Redis hoặc hệ thống ngoài | Điều phối use case nghiệp vụ |
| `auth/security` | Cấu hình Spring Security riêng cho xác thực, bộ lọc và xử lý JWT | Điều phối luồng đăng ký hoặc đăng nhập |
| `resources/db/migration` | Migration SQL có version; mỗi thay đổi schema được bổ sung migration mới | Sửa migration đã áp dụng ở môi trường dùng chung hoặc đặt SQL migration trong package Java |
| `src/test` | Unit test và integration test theo package/module; fixture riêng cho test | Bí mật, dữ liệu cá nhân thật hoặc phụ thuộc vào database cá nhân |

Ví dụ với nghiệp vụ trừ số dư, `WalletService` mở transaction và tải ví qua `WalletRepository`. `Wallet` kiểm tra số dư trước khi cập nhật và ném `InsufficientBalanceException` nếu số dư không đủ. Khi có endpoint trả thông tin ví, `WalletMapper` chuyển kết quả sang DTO trong `wallet/dto/response`. Nếu nghiệp vụ cần phát sự kiện sau khi trừ số dư, kiểu sự kiện thuộc `wallet/event`.

Với Kafka/NATS, đặt consumer trong `messaging` của module nhận sự kiện và producer trong `messaging` của module phát sự kiện. Listener chuyển đổi message và gọi `service`. Với luồng tiền, ghi outbox cùng transaction nghiệp vụ rồi để relay của module phát sự kiện lên broker. Đặt cấu hình kết nối broker dùng chung ở `config`.

Cron job thuộc `scheduling` của module sở hữu công việc. Ví dụ, job đối soát nằm trong `payment/scheduling` và gọi use case đối soát trong `payment/service`. Nếu outbox relay chạy theo lịch, phần kích hoạt theo lịch nằm trong `scheduling` của module sở hữu outbox.

Các module không truy cập trực tiếp repository/entity persistence nội bộ của nhau. Hãy gọi use case/API nội bộ được module sở hữu công khai hoặc trao đổi qua event nếu phù hợp với nghiệp vụ. Không tạo package `messaging`, `scheduling`, `payment` hoặc `analytics` trước khi có use case tương ứng.

Service có thể gọi trực tiếp Spring Data repository của cùng module. Chỉ thêm interface hoặc adapter khi có nhu cầu tách một phụ thuộc cụ thể.

## Quy tắc module

- Mỗi module sở hữu quy tắc nghiệp vụ và dữ liệu của nó. Ví dụ `wallet` sở hữu việc kiểm tra số dư; `transaction` điều phối chuyển tiền và ghi ledger theo thiết kế nghiệp vụ.
- Module khác gọi use case/service công khai của module, không truy cập repository nội bộ của nhau tùy tiện.
- Đưa code vào `common` chỉ khi có từ hai nơi dùng chung và ý nghĩa thực sự chung. Nếu chỉ dùng trong một nghiệp vụ, giữ ở module đó.
- Dùng `BigDecimal`/`NUMERIC` cho tiền; PostgreSQL là nguồn dữ liệu chuẩn về số dư. Thay đổi số dư và ledger cần được thiết kế cùng transaction database.
- Đặt test gần package production tương ứng; unit test kiểm tra quy tắc, integration test kiểm tra Spring/database và ranh giới ngoài.
- Giữ endpoint, DTO và entity persistence tách nhau để có thể đổi schema mà không vô tình đổi API.

## Tạo dần theo lộ trình

1. **Foundation:** giữ `FincoreApplication`, `config`, `common/exception`, `common/response`, cấu hình, migration và test nền tảng. Không tạo folder cho các tính năng chưa làm.
2. **Auth và user:** thêm module `auth` và `user`, DTO riêng, security/JWT và migration users theo yêu cầu phase 1.
3. **Wallet và transaction:** thêm hai module khi bắt đầu MVP; xác định ledger, concurrency, idempotency và migration trước khi triển khai luồng tiền.
4. **Payment/notification/analytics:** chỉ thêm package và adapter khi use case tương ứng bắt đầu. Redis, broker, ClickHouse là tích hợp hạ tầng bổ sung, không phải folder phải có từ ngày đầu.
5. **Vận hành:** thêm `Dockerfile`, CI workflow, monitoring/deployment manifests khi đã chốt cách build và môi trường deploy. Không cần dựng Kubernetes hoặc chia microservice cho project hiện tại.

## Ghi chú phiên bản

`docs/CORE.md` ghi định hướng Spring Boot 3.x tương thích Java 21, trong khi `build.gradle` hiện khai báo Spring Boot 4.2.0. Đây là một điểm cần thống nhất trước khi thêm các dependency/tích hợp tiếp theo; tài liệu cấu trúc này không tự đổi phiên bản dự án.
