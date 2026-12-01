# Kiến trúc và cấu trúc thư mục FinCore

Tài liệu này mô tả cấu trúc mục tiêu cho FinCore và lộ trình mở rộng từ project Spring Boot hiện tại. Đây là modular monolith: một ứng dụng có thể deploy, bên trong chia thành các module nghiệp vụ. Chưa cần tách microservice.

## Hiện trạng

Project hiện mới có application entry point, cấu hình Spring, một test khởi động, Gradle, Docker Compose và tài liệu phase. Chưa có nghiệp vụ auth, user, wallet hoặc transaction. Vì vậy các package nghiệp vụ dưới đây là cấu trúc đích; chỉ tạo package khi bắt đầu triển khai module tương ứng.

## Cấu trúc đích

```text
fincore/
├── docs/
│   ├── ARCHITECTURE.md
│   ├── CORE.md
│   └── phase_1/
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
│   │   │   │   ├── api/                # Controller và DTO HTTP
│   │   │   │   ├── application/        # Use case / service
│   │   │   │   ├── domain/             # Quy tắc nghiệp vụ, kiểu domain
│   │   │   │   └── infrastructure/    # Adapter, cấu hình bảo mật/JWT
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

Các thư mục `api/application/domain/infrastructure` là ranh giới trách nhiệm bên trong module, không phải yêu cầu phải có đủ ở mọi module. Chỉ tạo package con khi đã có code thuộc trách nhiệm đó. Module đơn giản có thể bắt đầu với ít package hơn; không tạo folder rỗng để hoàn thiện sơ đồ.

## Vai trò các phần

| Folder | Nên chứa | Không nên chứa |
| --- | --- | --- |
| `config` | Cấu hình Spring cấp ứng dụng: serialization JSON, OpenAPI, CORS, cấu hình client dùng chung và wiring bean khi cần | Quy tắc nghiệp vụ, controller, repository nghiệp vụ hoặc cấu hình riêng của một adapter nếu có thể đặt trong module đó |
| `common` | Exception/response/web component thật sự dùng chung giữa nhiều module và không thuộc riêng nghiệp vụ nào | Mọi class chưa biết đặt đâu; entity, repository, DTO hoặc service nghiệp vụ; tiện ích chỉ có một nơi dùng |
| `<module>/api` | REST controller, request/response DTO, validation đầu vào ở biên HTTP, ánh xạ lỗi và kết quả sang HTTP | Truy vấn database, gọi broker trực tiếp, entity JPA làm response hoặc xử lý nghiệp vụ nhiều bước |
| `<module>/application` | Use case/service điều phối nghiệp vụ, ranh giới transaction, kiểm tra quyền ở mức use case khi phù hợp; interface phụ thuộc chỉ khi cần tách khỏi adapter | Chi tiết HTTP, SQL/JPA, annotation/listener Kafka/NATS hoặc lịch chạy; không tạo interface cho mọi class theo khuôn mẫu |
| `<module>/domain` | Quy tắc và trạng thái nghiệp vụ, value object, domain event khi có ý nghĩa nghiệp vụ; entity domain nếu mô hình cần tách khỏi persistence | Controller/DTO HTTP, JPA entity/configuration, gọi framework hoặc dịch vụ ngoài |
| `<module>/infrastructure/persistence` | JPA entity, Spring Data repository, mapper/adapter persistence và truy vấn đặc thù module | Điều phối use case, trả entity persistence trực tiếp ra API, truy cập bảng sở hữu bởi module khác tùy tiện |
| `<module>/infrastructure/messaging` | Producer/consumer Kafka hoặc NATS của module; chuyển message thành lệnh/use case; cấu hình/adapter message đặc thù module; outbox relay nếu module sở hữu việc phát sự kiện | Quy tắc nghiệp vụ dài trong listener, coi message broker là nguồn dữ liệu chuẩn cho số dư, hoặc logic dùng chung không thuộc module này |
| `<module>/infrastructure/scheduling` | `@Scheduled` job hoặc scheduler adapter; xác định lịch, khóa/chống chạy trùng ở mức vận hành và gọi application use case | Quy tắc nghiệp vụ trong job, xử lý trực tiếp dữ liệu thay use case, lịch chạy không có chủ sở hữu nghiệp vụ rõ ràng |
| `<module>/infrastructure` (các adapter khác) | Tích hợp provider thanh toán, email, JWT, Redis hoặc hệ thống ngoài; triển khai interface được application/domain yêu cầu khi thực sự cần | Luồng điều phối nghiệp vụ cấp cao hoặc phụ thuộc chéo vào implementation nội bộ module khác |
| `resources/db/migration` | Migration SQL có version; mỗi thay đổi schema được bổ sung migration mới | Sửa migration đã áp dụng ở môi trường dùng chung hoặc đặt SQL migration trong package Java |
| `src/test` | Unit test và integration test theo package/module; fixture riêng cho test | Bí mật, dữ liệu cá nhân thật hoặc phụ thuộc vào database cá nhân |

Với Kafka/NATS, consumer nằm trong `infrastructure/messaging` của module nhận sự kiện; producer nằm trong module phát sự kiện. Listener chỉ chuyển tiếp và gọi use case trong `application`. Với luồng tiền, ghi outbox cùng transaction nghiệp vụ rồi relay publish để tránh mất đồng bộ giữa PostgreSQL và broker. Cấu hình kết nối broker dùng chung có thể đặt ở `config`; không gom toàn bộ consumer nghiệp vụ vào một package global `messaging`.

Cron job là adapter kích hoạt use case: đặt trong `infrastructure/scheduling` của module sở hữu công việc, ví dụ payment reconciliation trong `payment`. Job chỉ quản lý lịch và gọi application service; logic đối soát nằm trong use case. Nếu có lịch kỹ thuật dùng chung như outbox relay, đặt ở module sở hữu outbox hoặc package infrastructure tương ứng, không tạo một `jobs` toàn cục không có ownership.

Các module không truy cập trực tiếp repository/entity persistence nội bộ của nhau. Hãy gọi use case/API nội bộ được module sở hữu công khai hoặc trao đổi qua event nếu phù hợp với nghiệp vụ. Không tạo package `messaging`, `scheduling`, `payment` hoặc `analytics` trước khi có use case tương ứng.

Trong ứng dụng Spring Boot quy mô hiện tại, việc dùng Spring Data repository từ application service là lựa chọn đơn giản và chấp nhận được. Không cần tạo interface/adapter cho mọi lớp chỉ để áp dụng một mẫu kiến trúc. Giữ controller mỏng; đặt transaction ở use case/service phù hợp; không trả JPA entity trực tiếp ra API.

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
