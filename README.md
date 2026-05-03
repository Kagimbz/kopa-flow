# KopaFlow - Lending Application

A Java 21 / Spring Boot 4.0.6 microservices lending platform covering loan product configuration, customer management, loan disbursement, repayment, automated sweep jobs, and async multichannel notifications.

---

## Architecture

```
                    ┌─────────────────────────┐
                    │   API Gateway  :1738    │
                    └────────────┬────────────┘
          ┌─────────────┬────────┴──────┬──────────────────┐
          ▼             ▼               ▼                  ▼
  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
  │Product Svc   │ │Customer Svc  │ │  Loan Svc    │ │Notification  │
  │  :8081       │ │  :8082       │ │  :8083       │ │  Svc :8084   │
  │              │ │              │ │              │ │              │
  │kopa_flow_    │ │kopa_flow_    │ │kopa_flow_    │ │kopa_flow_    │
  │products(MySQL│ │customers(MySQL││loans (MySQL) │ │notifications │
  └──────────────┘ └──────────────┘ └──────┬───────┘ │   (MySQL)    │
                                           │  Kafka  └──────────────┘
                                           └─► loan-events topic
```

**Loan Service -> Product/Customer Service:** Synchronous HTTP (WebClient) with Resilience4j circuit breakers.  
**Loan Service -> Notification Service:** Async Kafka (`loan-events` topic). All external calls fire via `@TransactionalEventListener(AFTER_COMMIT)` - never inside an open transaction.  
Each service owns its own MySQL database. No shared tables or cross-service foreign keys.

---

## Tech Stack

|                    |                                   |
|--------------------|-----------------------------------|
| Java / Spring Boot | 21 / 4.0.6                        |
| Database           | MySQL 8+ (one schema per service) |
| Messaging          | Apache Kafka                      |
| Circuit Breaker    | Resilience4j 2.4.0                |
| Tracing            | Micrometer + Brave (Zipkin)       |
| API Docs           | SpringDoc OpenAPI (Swagger UI)    |
| Gateway            | Spring Cloud Gateway 2025.1.1     |
| Build              | Maven multi-module                |

---

## Prerequisites

- Java 21, Maven 3.8+
- MySQL 8+
- Kafka 3.x (or Docker)
- Docker (optional, for Kafka + Zipkin + MailHog)

---

## Quick Start

### 1. MySQL setup

```bash
mysql -u `username` -p
```

```sql
CREATE DATABASE IF NOT EXISTS kopa_flow_products CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS kopa_flow_customers CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS kopa_flow_loans CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS kopa_flow_notifications CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Hibernate creates all tables automatically on first startup (`ddl-auto: update`). No migration scripts needed.
Once created, tables can be accessed using:

```sql
USE kopa_flow_loans;
SHOW TABLES;
SELECT * FROM loans;
```

### 2. Kafka setup

```bash
docker run -d --name kopa-kafka -p 9092:9092 \
  -e KAFKA_CFG_NODE_ID=1 \
  -e KAFKA_CFG_PROCESS_ROLES=broker,controller \
  -e KAFKA_CFG_LISTENERS=PLAINTEXT://:9092,CONTROLLER://:9093 \
  -e KAFKA_CFG_ADVERTISED_LISTENERS=PLAINTEXT://localhost:9092 \
  -e KAFKA_CFG_CONTROLLER_QUORUM_VOTERS=1@localhost:9093 \
  -e KAFKA_CFG_CONTROLLER_LISTENER_NAMES=CONTROLLER \
  bitnami/kafka:latest

docker exec kopa-kafka kafka-topics.sh --create --topic loan-events \
  --bootstrap-server localhost:9092 --partitions 3 --replication-factor 1
```

### 3. Environment variables

| Variable                  | Default                              | Notes                                  |
|---------------------------|--------------------------------------|----------------------------------------|
| `DB_USERNAME`             | `root`                               | MySQL username                         |
| `DB_PASSWORD`             | `secret`                             | MySQL password                         |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092`                     | Kafka broker                           |
| `MAIL_HOST`               | `localhost`                          | Required for real email                |
| `MAIL_PORT`               | `1025`                               | Required for real email                |
| `MAIL_USERNAME`           | —                                    | Required for real email                |
| `MAIL_PASSWORD`           | —                                    | App Password (Required for real email) |
| `ZIPKIN_URL`              | `http://localhost:9411/api/v2/spans` | Tracing collector                      |

Set using:
```bash
export DB_USERNAME=root
export DB_PASSWORD=mypassword
```

### 4. Start services (in order)

```bash
mvn install -pl common-lib          # build shared library first

mvn spring-boot:run -pl product-service       # :8081
mvn spring-boot:run -pl customer-service      # :8082
mvn spring-boot:run -pl notification-service  # :8084
mvn spring-boot:run -pl loan-service          # :8083
mvn spring-boot:run -pl api-gateway           # :1738
```

Or build JARs and run them:

```bash
mvn clean package -DskipTests
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar customer-service/target/customer-service-1.0.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-1.0.0-SNAPSHOT.jar
java -jar loan-service/target/loan-service-1.0.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar
```

Seed data (products, customers, notification templates) is inserted automatically on first startup.

---

## Service Ports & Gateway Routes

| Service              | Port | Gateway prefix      |
|----------------------|------|---------------------|
| API Gateway          | 1738 | —                   |
| Product Service      | 8081 | `/products/**`      |
| Customer Service     | 8082 | `/customers/**`     |
| Loan Service         | 8083 | `/loans/**`         |
| Notification Service | 8084 | `/notifications/**` |

All requests can be made directly to service ports or via the gateway:
```
GET http://localhost:1738/products/api/v1/products
 -> http://localhost:8081/api/v1/products
```

---

## Swagger UI

| Service              | URL                                         |
|----------------------|---------------------------------------------|
| Product Service      | http://localhost:8081/swagger-ui/index.html |
| Customer Service     | http://localhost:8082/swagger-ui/index.html |
| Loan Service         | http://localhost:8083/swagger-ui/index.html |
| Notification Service | http://localhost:8084/swagger-ui/index.html |

---

## API Reference

### Product Service

| Method | Endpoint                | Description          |
|--------|-------------------------|----------------------|
| POST   | `/api/v1/products`      | Create product       |
| GET    | `/api/v1/products`      | List active products |
| GET    | `/api/v1/products/all`  | List all products    |
| GET    | `/api/v1/products/{id}` | Get product          |
| PUT    | `/api/v1/products/{id}` | Update product       |
| DELETE | `/api/v1/products/{id}` | Deactivate product   |

**Example - create product:**
POST /api/v1/products
```json
{
  "name": "30-Day Payday Loan",
  "tenureValue": 30,
  "tenureType": "DAYS",
  "minimumAmount": 1000,
  "maximumAmount": 50000,
  "interestRate": 0.05,
  "loanStructure": "LUMP_SUM",
  "gracePeriodDays": 3,
  "fees": [
    { "feeType": "SERVICE_FEE", "calculationType": "PERCENTAGE", "amount": 0.03 },
    { "feeType": "LATE_FEE",    "calculationType": "FIXED",      "amount": 500, "daysAfterDue": 1 },
    { "feeType": "DAILY_FEE",   "calculationType": "PERCENTAGE", "amount": 0.001 }
  ]
}
```

- `tenureType`: `DAYS` | `MONTHS`
- `loanStructure`: `LUMP_SUM` | `INSTALLMENT`
- `feeType`: `SERVICE_FEE` | `DAILY_FEE` | `LATE_FEE`
- `calculationType`: `FIXED` | `PERCENTAGE`

---

### Customer Service

| Method | Endpoint                            | Description             |
|--------|-------------------------------------|-------------------------|
| POST   | `/api/v1/customers`                 | Register customer       |
| GET    | `/api/v1/customers`                 | List active customers   |
| GET    | `/api/v1/customers/{id}`            | Get customer            |
| PUT    | `/api/v1/customers/{id}`            | Update customer         |
| PATCH  | `/api/v1/customers/{id}/loan-limit` | Set loan limit          |
| PATCH  | `/api/v1/customers/{id}/balance`    | Sync balance (internal) |
| DELETE | `/api/v1/customers/{id}`            | Deactivate customer     |

**Example — create customer:**
POST /api/v1/customers
```json
{
  "firstName": "Alice",
  "lastName": "Mwangi",
  "email": "alice@example.com",
  "phoneNumber": "+254700000001",
  "dateOfBirth": "1990-05-15",
  "nationalId": "KE-001-1990",
  "city": "Nairobi",
  "country": "Kenya",
  "preferredNotificationChannel": "EMAIL"
}
```

**Example - set loan limit:**
PATCH /api/v1/customers/1/loan-limit
```json
{ 
  "loanLimit": 100000,
  "reason": "Credit approved"
}
```

---

### Loan Service

| Method | Endpoint                              | Description             |
|--------|---------------------------------------|-------------------------|
| POST   | `/api/v1/loans`                       | Create loan (PENDING)   |
| POST   | `/api/v1/loans/{id}/disburse`         | Disburse → ACTIVE       |
| POST   | `/api/v1/loans/{id}/repayments`       | Process repayment       |
| POST   | `/api/v1/loans/{id}/cancel`           | Cancel loan             |
| POST   | `/api/v1/loans/{id}/write-off`        | Write off loan          |
| GET    | `/api/v1/loans/{id}`                  | Get loan + installments |
| GET    | `/api/v1/loans/customer/{customerId}` | Loans by customer       |
| GET    | `/api/v1/loans/{id}/transactions`     | Loan ledger             |

**Loan status lifecycle:**
```
PENDING -> CANCELLED   (before disbursement)
PENDING -> ACTIVE      (after disbursement)
ACTIVE  -> CANCELLED   (within grace period)
ACTIVE  -> OVERDUE     (sweep job; missed payment)
ACTIVE  -> CLOSED      (fully repaid)
OVERDUE -> CLOSED      (late repayment received)
OVERDUE -> WRITTEN_OFF (sweep job; uncollectable)
```

**Example - create loan:**
POST /api/v1/loans
```json
{ 
  "customerId": 1,
  "productId": 1,
  "principalAmount": 20000
}
```

**Example - repayment:**
POST /api/v1/loans/1/repayments
```json
{ 
  "amount": 5000,
  "reference": "MPESA-ABC123"
}
```

**Cancellation policy:** A disbursed loan can only be cancelled within the product's grace period. When cancelled, the outstanding balance is set to zero and a REPAYMENT ledger entry is recorded. Actual fund recovery (bank reversal) is an operational concern outside this system.

---

### Notification Service

| Method | Endpoint                                   | Description                   |
|--------|--------------------------------------------|-------------------------------|
| POST   | `/api/v1/notifications/send`               | Manually trigger notification |
| GET    | `/api/v1/notifications/logs/loan/{loanId}` | Logs for a loan               |
| GET    | `/api/v1/notifications/logs/customer/{id}` | Logs for a customer           |
| POST   | `/api/v1/notification-templates`           | Create template               |
| GET    | `/api/v1/notification-templates`           | List templates                |
| GET    | `/api/v1/notification-templates/{id}`      | Get template                  |
| PUT    | `/api/v1/notification-templates/{id}`      | Update template               |
| DELETE | `/api/v1/notification-templates/{id}`      | Deactivate template           |

Templates use `{{variable}}` syntax. Available variables: `{{loanId}}`, `{{customerName}}`, `{{principalAmount}}`, `{{outstandingBalance}}`, `{{dueDate}}`, `{{amount}}`.

Event types: `LOAN_CREATED` `LOAN_DISBURSED` `LOAN_REPAYMENT` `LOAN_OVERDUE` `LOAN_CANCELLED` `LOAN_CLOSED` `LOAN_WRITTEN_OFF` `DUE_DATE_REMINDER` `LATE_FEE_APPLIED` `INTEREST_APPLIED`  
Channels: `EMAIL` `SMS` `PUSH`

---

## Sweep Jobs (Loan Service)

| Job                   | Schedule      | Action                                                   |
|-----------------------|---------------|----------------------------------------------------------|
| Mark Overdue Loans    | Daily 00:01   | ACTIVE loans past due date -> OVERDUE                    |
| Mark Due Installments | Daily 00:30   | PENDING installments due on that date -> DUE             |
| Apply Daily Fees      | Daily 01:00   | Accrues daily fee on ACTIVE + OVERDUE loans              |
| Apply Late Fees       | Daily 02:00   | Applies LATE_FEE when overdue ≥ `daysAfterDue`           |
| Due Date Reminders    | Daily 08:00   | Sends reminder for installments due in N configured days |
| Write-off Sweep       | Sundays 03:00 | OVERDUE > threshold days -> WRITTEN_OFF                  |

Configure cron schedules for the jobs, due-date reminder days & write-off threshold days in `loan-service/src/main/resources/application.yml`:
```yaml
kopa-flow:
  write-off-threshold-days: 90
  due-date-reminder-days: 3
  cron:
    mark-overdue-loans: 0 1 0 * * *
    mark-due-installments: 0 30 0 * * *
    apply-daily-fee: 0 0 1 * * *
    apply-late-fee: 0 0 2 * * *
    send-due-date-reminder: 0 0 8 * * *
    process_write-offs: 0 0 3 ? * SUN
```

---

## Email Setup

```bash
# Start MailHog
docker run -p 1025:1025 -p 8025:8025 mailhog/mailhog
```

Open http://localhost:8025 to view emails.

By default, emails are simulated using MailHog (runs a simulated SMTP server locally and gives you a web UI to view emails) or printed to console if `kopa-flow.email.enabled` is set to false in `notification-service/src/main/resources/application.yml`. To send real emails (e.g. using Gmail):

```bash
export MAIL_HOST=smtp.gmail.com
export MAIL_PORT=587
export MAIL_USERNAME=you@gmail.com
export MAIL_PASSWORD=your-app-password   # Gmail: Account -> Security -> App Passwords
```

Change `spring.mail.properties` in `notification-service/src/main/resources/application.yml` to reflect your SMTP provider.

---

## Distributed Tracing

```bash
# Start Zipkin
docker run -d -p 9411:9411 openzipkin/zipkin
```

Open http://localhost:9411. All services export traces automatically. Sampling is set to 100% for testing purposes.

---

## Running Tests

```bash
mvn test                              # all modules
mvn test -pl loan-service             # single service
mvn test -pl loan-service -Dtest=LoanServiceTest  # single class
```

Tests use Mockito to mock all repositories and external service clients. All four test classes are pure unit tests with no Spring context loaded.

| Service              | Test class                | Coverage                                  |
|----------------------|---------------------------|-------------------------------------------|
| product-service      | `ProductServiceTest`      | Create, validate, get, update, deactivate |
| customer-service     | `CustomerServiceTest`     | Create, uniqueness, limits, balance sync  |
| loan-service         | `LoanServiceTest`         | Full lifecycle + edge cases               |
| notification-service | `NotificationServiceTest` | Dispatch, template resolution, logging    |

---

## Project Structure

```
kopa-flow/
├── pom.xml                    ← parent POM
├── common-lib/                ← shared enums, DTOs, events, exceptions
├── product-service/           ← :8081 | kopa_flow_products
├── customer-service/          ← :8082 | kopa_flow_customers
├── loan-service/              ← :8083 | kopa_flow_loans
├── notification-service/      ← :8084 | kopa_flow_notifications
└── api-gateway/               ← :1738 | routes all traffic
```

---

*KopaFlow · Spring Boot 4.0.6 · Java 21 · MySQL 8 · Apache Kafka*