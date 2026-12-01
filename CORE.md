# FinCore --- Core Project Plan

## 1. Mục tiêu

Xây dựng backend fintech bằng Java Spring Boot, hỗ trợ quản lý ví điện tử, nạp/rút tiền, chuyển tiền, tích hợp thanh toán và thống kê giao dịch. Ưu tiên tính chính xác của số dư, bảo mật, khả năng xử lý lỗi và mở rộng.

## 2. Project configuration

  Config            Value
  ----------------- --------------------------------
  Project           Gradle - Groovy
  Language          Java 21
  Spring Boot       Stable 3.x tương thích Java 21
  Group             `com.fincore`
  Artifact / Name   `fincore`
  Package           `com.fincore`
  Packaging         JAR
  Repository        `fincore-backend`

Dependencies ban đầu: Spring Web MVC, Spring Data JPA, PostgreSQL Driver, Lombok, Validation, Flyway Migration, Spring Boot DevTools, Spring Boot Actuator. Kiểm tra dependency Flyway PostgreSQL theo phiên bản sử dụng.

Bổ sung theo nhu cầu: Spring Security, OAuth2 Resource Server, Spring Data Redis, Spring for Apache Kafka, Java Mail Sender, NATS Java Client (jnats), ClickHouse JDBC, MapStruct, Springdoc OpenAPI, Testcontainers.

## 3. Kiến trúc định hướng

Bắt đầu với modular monolith, phân chia theo nghiệp vụ: `auth`, `user`, `wallet`, `transaction`, `payment`, `notification`, `analytics`, `common`. Mỗi module có controller, service, repository, entity và DTO khi cần. Chỉ tách service khi có nhu cầu độc lập về tải hoặc vận hành.

``` text
Client -> Spring Boot REST API -> PostgreSQL
                 |-> Redis (cache / rate limit)
                 |-> Transactional Outbox -> Kafka -> Analytics -> ClickHouse
                 |-> NATS (service messaging / request-reply, khi cần)
                 |-> Payment Provider / Webhook
```

PostgreSQL là source of truth. Redis và ClickHouse không quyết định số dư ví. Luồng Kafka/NATS là định hướng mở rộng, chưa bắt buộc trong MVP.

## 4. Roadmap triển khai

### Phase 1 --- Foundation & Authentication

-   [ ] Khởi tạo project, PostgreSQL, Docker Compose, Flyway.
-   [ ] Cấu hình môi trường, validation, exception handling, API response và logging.
-   [ ] User registration, login, password hashing, JWT, phân quyền USER/ADMIN.
-   [ ] Health check với Actuator; OpenAPI/Swagger.
-   [ ] OTP/email và rate limit khi cần.

### Phase 2 --- Wallet & Transactions (MVP)

-   [ ] Tạo ví, xem số dư, lịch sử giao dịch, phân trang và filter.
-   [ ] Nạp/rút tiền nội bộ hoặc mô phỏng; chuyển tiền giữa hai ví.
-   [ ] Ledger entries ghi nhận debit/credit; audit trail.
-   [ ] Database transaction, pessimistic locking hoặc optimistic locking phù hợp.
-   [ ] Lock các ví theo thứ tự nhất quán để giảm deadlock.
-   [ ] Idempotency key với unique constraint trong PostgreSQL; lưu kết quả xử lý và kiểm tra payload khi retry.
-   [ ] Kiểm tra số dư, currency, amount dương; dùng BigDecimal/NUMERIC, không dùng float/double cho tiền.
-   [ ] Test concurrent transfers, duplicate requests, rollback và insufficient balance.

### Phase 3 --- Payment Integration

-   [ ] PSP simulator, tạo payment request và theo dõi trạng thái.
-   [ ] Webhook nhận kết quả, xác minh HMAC signature theo giao thức provider.
-   [ ] State machine: PENDING / PROCESSING / COMPLETED / FAILED (điều chỉnh theo nghiệp vụ).
-   [ ] Chống webhook trùng, retry, reconciliation; không ghi nhận tiền hai lần.
-   [ ] Không giữ database transaction mở trong lúc gọi HTTP bên ngoài.

### Phase 4 --- Messaging & Redis

-   [ ] Redis cache cho dữ liệu đọc nhiều, TTL và invalidation; rate limiting.
-   [ ] Transactional outbox: ghi event cùng transaction nghiệp vụ; relay publish và retry.
-   [ ] Kafka topic `transaction.completed`, consumer group độc lập cho analytics/notification khi cần.
-   [ ] Consumer idempotency theo event ID; commit offset/ACK sau khi xử lý bền vững; retry/DLQ.
-   [ ] NATS request/reply hoặc JetStream cho luồng service messaging có nhu cầu riêng; không thêm chỉ để trùng chức năng Kafka.
-   [ ] Nếu cần ordering, chọn partition key theo thực thể nghiệp vụ; ordering không thay thế idempotency.

### Phase 5 --- Analytics & Reporting

-   [ ] Dashboard tổng nạp/rút/chuyển tiền, số lượng giao dịch, thống kê theo thời gian và currency.
-   [ ] Bắt đầu bằng PostgreSQL và index phù hợp; đo hiệu năng.
-   [ ] Khi workload OLAP đủ lớn, đồng bộ event qua Kafka sang ClickHouse, ưu tiên batch insert.
-   [ ] Thiết kế ClickHouse ORDER BY/partition theo query pattern; xử lý event trùng để không cộng sai số liệu.
-   [ ] Báo cáo theo user, top users, CSV export; không cộng trực tiếp các currency khác nhau.
-   [ ] Benchmark PostgreSQL và ClickHouse trên dữ liệu mô phỏng; đo latency, throughput, CPU/RAM, storage.

### Phase 6 --- Quality & Deployment

-   [ ] JUnit 5, Mockito, Spring Boot Test, Testcontainers.
-   [ ] Dockerfile, Docker Compose, GitHub Actions build/test.
-   [ ] Actuator health/metrics, bảo vệ endpoint nội bộ; Prometheus/Grafana nếu cần.
-   [ ] Quản lý secrets qua biến môi trường; không commit credentials.
-   [ ] Load test, EXPLAIN ANALYZE, theo dõi connection pool, thread pool và consumer lag.

## 5. Lý do lựa chọn công nghệ

  ----------------------------------------------------------------------------------------------------------------------------------------------------------------
  Công nghệ               Mục đích / lý do                                                                 Thay thế
  ----------------------- -------------------------------------------------------------------------------- -------------------------------------------------------
  PostgreSQL              OLTP, ACID, constraints, locking cho nghiệp vụ tài chính                         MySQL

  Redis                   Cache chia sẻ giữa instances, TTL, rate limit                                    Caffeine (local), Memcached (cache đơn giản)

  NATS                    Messaging độ trễ thấp, request/reply; JetStream khi cần persistence/redelivery   RabbitMQ, Redis Streams, Kafka tùy workload

  Kafka                   Event log, retention/replay, consumer group độc lập, scale theo partition        NATS JetStream, RabbitMQ, Kinesis tùy yêu cầu

  ClickHouse              OLAP, đọc theo cột, nén và tổng hợp lượng lớn dữ liệu                            PostgreSQL materialized view, Druid, Pinot, StarRocks

  Flyway                  Migration có version, quản lý schema nhất quán                                   Liquibase
  ----------------------------------------------------------------------------------------------------------------------------------------------------------------

Không có công nghệ nào bắt buộc chỉ vì hệ thống fintech. Kafka không tự tính thống kê; consumer thực hiện xử lý. NATS không tự đảm bảo idempotency nghiệp vụ. Kafka transactions không bao gồm transaction PostgreSQL. Chỉ bổ sung broker/OLAP khi có use case và kết quả đo phù hợp.

## 6. Data model dự kiến

  Table              Vai trò
  ------------------ --------------------------------------------------
  users              Người dùng, thông tin xác thực
  wallets            Chủ sở hữu, currency, balance
  transactions       Loại giao dịch, amount, status, reference
  ledger_entries     Các bút toán debit/credit
  payments           Payment provider, external reference, trạng thái
  idempotency_keys   Request key, payload fingerprint, kết quả
  outbox_events      Event chờ publish
  processed_events   Event đã xử lý theo consumer

Schema chi tiết, API contract, quy tắc ledger và state transition sẽ được thiết kế trước khi triển khai từng module.

## 7. Tiêu chí hoàn thành MVP

-   Đăng ký/đăng nhập, tạo ví, nạp tiền mô phỏng, chuyển tiền và xem lịch sử qua REST API.
-   Không âm số dư, không mất tiền khi rollback, không trừ tiền hai lần khi retry hoặc concurrent requests.
-   Migration chạy được trên database mới; có integration tests cho luồng tiền.
-   Có README hướng dẫn chạy local và API documentation.

## 8. Nguyên tắc cập nhật tài liệu

Đây là roadmap dự kiến, không phải danh sách tính năng đã hoàn thành. Đánh dấu checklist sau khi code và test thành công. Các quyết định chưa chốt (schema, API, broker topology, retention, SLA, deployment) được bổ sung theo từng phase; không giả định quy mô production khi chưa benchmark.
