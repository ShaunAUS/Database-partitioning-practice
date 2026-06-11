# PostgreSQL 선언적 파티셔닝 스터디 프로젝트

Spring Boot + JPA + Flyway 로 PostgreSQL 선언적 파티셔닝(RANGE / LIST / HASH)을 실습하는 학습용 프로젝트입니다.

---

## 1. 프로젝트 소개

이 프로젝트는 PostgreSQL의 **선언적 파티셔닝(Declarative Partitioning)** 을 직접 손으로 만들어 보면서, JPA 엔티티 매핑 방법과 파티션 프루닝(Partition Pruning) 효과를 관찰하기 위해 작성되었습니다.

Flyway DDL 로 파티션 테이블을 생성하고, Spring Data JPA 로 데이터를 저장/조회하며, `EXPLAIN ANALYZE` 결과를 REST API 로 확인할 수 있습니다.

---

## 2. 파티셔닝이란? 왜 쓰나?

**파티셔닝**이란 하나의 논리 테이블을 여러 개의 물리 테이블(파티션)로 분산 저장하는 기법입니다.

### 주요 이점

| 이점 | 설명 |
|------|------|
| **파티션 프루닝 (Partition Pruning)** | WHERE 조건이 파티션 키를 포함하면 쿼리 플래너가 관련 파티션만 스캔합니다. 데이터가 수억 건이어도 특정 월/지역 데이터만 읽으면 되므로 성능이 크게 향상됩니다. |
| **파티션 단위 관리** | 오래된 파티션을 `ALTER TABLE ... DETACH PARTITION` 으로 분리하거나 `DROP TABLE` 로 즉시 삭제할 수 있습니다. 수천만 건의 DELETE 없이 파티션 하나를 통째로 제거합니다. |
| **작은 인덱스** | 각 파티션의 인덱스 크기가 전체 테이블 인덱스보다 훨씬 작아, B-tree 탐색 비용이 줄어들고 메모리 효율도 개선됩니다. |

---

## 3. 파티셔닝 종류 3가지

### 3.1 RANGE 파티셔닝 — `orders` 테이블

날짜/숫자 범위로 행을 분배합니다.

```sql
PARTITION BY RANGE (created_at)
```

| 파티션 테이블 | 범위 |
|--------------|------|
| orders_2024_01 | 2024-01-01 ~ 2024-02-01 (미만) |
| orders_2024_02 | 2024-02-01 ~ 2024-03-01 (미만) |
| ... | ... |
| orders_2024_06 | 2024-06-01 ~ 2024-07-01 (미만) |
| orders_default | 위 범위에 해당하지 않는 모든 행 |

> **상한은 배타적(exclusive)** 입니다. `TO ('2024-02-01')` 은 2024-02-01 00:00:00 미만을 의미합니다.

### 3.2 LIST 파티셔닝 — `events` 테이블

열거 값(리스트)으로 행을 분배합니다.

```sql
PARTITION BY LIST (region)
```

| 파티션 테이블 | 값 |
|-------------|-----|
| events_kr | 'KR' |
| events_us | 'US' |
| events_eu | 'EU' |
| events_default | 위 목록에 없는 모든 region |

### 3.3 HASH 파티셔닝 — `metrics` 테이블

파티션 키의 **내부 해시값**(원본 값이 아님)을 모듈러 연산으로 분배합니다. 균등 분산이 목표일 때 사용합니다.

```sql
PARTITION BY HASH (device_id)
```

| 파티션 테이블 | 조건 |
|-------------|------|
| metrics_p0 | hash(device_id) mod 4 = 0 |
| metrics_p1 | hash(device_id) mod 4 = 1 |
| metrics_p2 | hash(device_id) mod 4 = 2 |
| metrics_p3 | hash(device_id) mod 4 = 3 |

> ⚠️ **주의**: HASH 파티셔닝은 `device_id % 4` 같은 단순 나머지가 아니라 PostgreSQL 내부 해시 함수(`hash(device_id) mod 4`)로 라우팅합니다. 따라서 `device_id = 4` 가 반드시 `metrics_p0` 으로 가지 않습니다. 값→파티션 매핑을 예측하지 말고 실제 분포는 `/api/demo/distribution/metrics` 로 확인하세요.

---

## 4. 핵심 규칙

1. **파티션 키는 반드시 PK/UNIQUE 에 포함되어야 합니다.**
   - `orders` 의 PK: `(id, created_at)` — created_at 이 파티션 키이므로 포함.
   - `events` 의 PK: `(id, region)` — region 이 파티션 키이므로 포함.
   - `metrics` 의 PK: `(id, device_id)` — device_id 가 파티션 키이므로 포함.

2. **RANGE 상한은 배타적([start, end))** 입니다. `FROM ('2024-01-01') TO ('2024-02-01')` 은 1월 데이터만 포함합니다.

3. **DEFAULT 파티션** 을 만들어 두면 정의된 범위/목록 밖의 행이 삽입 오류 없이 저장됩니다.

4. JPA 엔티티는 **부모(논리) 테이블만 매핑** 합니다. 물리 파티션 라우팅은 PostgreSQL 이 내부적으로 처리합니다.

5. **복합 PK 는 `id` 단독의 전역 유일성을 보장하지 않습니다.** PK 가 `(id, created_at)` 이므로 DB 는 두 컬럼 조합의 유일성만 검사합니다. 즉 같은 `id` 가 다른 `created_at` 으로 중복 삽입되어도 DB 제약으로는 막지 못합니다. `id` 의 실질적 유일성은 시퀀스(`orders_id_seq`)가 보장하는 구조입니다.

6. 이 프로젝트는 학습 편의상 `TIMESTAMP`(time zone 없음)를 사용합니다. 실무에서는 타임존 이슈를 피하기 위해 보통 `TIMESTAMPTZ` 를 권장합니다.

---

## 5. 기술 스택

| 기술 | 버전 |
|------|------|
| Spring Boot | 4.0.6 |
| Java | 21 |
| JPA / Hibernate | 7 (Jakarta Persistence 3.2) |
| Flyway | 최신 (pom.xml 기준) |
| Testcontainers | 최신 (pom.xml 기준) |
| PostgreSQL | 16 |

---

## 6. 디렉토리 구조

```
partition/
├── src/
│   ├── main/
│   │   ├── java/com/study/partition/
│   │   │   ├── PartitionStudyApplication.java
│   │   │   ├── domain/            # 엔티티, 열거형
│   │   │   │   ├── Order.java
│   │   │   │   ├── OrderStatus.java
│   │   │   │   ├── Event.java
│   │   │   │   └── Metric.java
│   │   │   ├── repository/        # Spring Data JPA 리포지토리
│   │   │   ├── service/           # OrderService, DemoService
│   │   │   └── api/               # REST 컨트롤러
│   │   │       ├── OrderController.java
│   │   │       ├── DemoController.java
│   │   │       └── dto/           # 요청/응답 DTO
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/migration/
│   │           ├── V1__orders_range_partitioning.sql
│   │           ├── V2__events_list_partitioning.sql
│   │           └── V3__metrics_hash_partitioning.sql
│   └── test/
│       └── java/com/study/partition/
│           ├── PartitionStudyApplicationTests.java
│           ├── PartitionRoutingTest.java
│           ├── TestcontainersConfiguration.java
│           └── TestPartitionStudyApplication.java   # 로컬 실행용 (Testcontainers DB)
├── docker-compose.yml
└── pom.xml
```

---

## 7. 실행 방법

### A) PostgreSQL 컨테이너 시작

```bash
docker compose up -d
```

컨테이너가 healthy 상태가 될 때까지 기다린 후 다음 단계로 진행합니다.

### B) 애플리케이션 실행

```bash
./mvnw spring-boot:run
```

Flyway 가 자동으로 마이그레이션을 실행하고 파티션 테이블을 생성합니다.

### C) 통합 테스트 실행 (Docker 필요, Testcontainers 사용)

```bash
./mvnw test
```

Testcontainers 가 `postgres:16-alpine` 이미지를 자동으로 기동하여 테스트를 수행합니다.

---

## 8. 실습 시나리오

### 더미 데이터 삽입

```bash
curl -X POST "http://localhost:8080/api/demo/seed?count=500"
```

500건의 orders / events / metrics 를 각각 삽입합니다.

### 파티션별 행 분포 확인

```bash
curl "http://localhost:8080/api/demo/distribution/orders"
curl "http://localhost:8080/api/demo/distribution/events"
curl "http://localhost:8080/api/demo/distribution/metrics"
```

각 파티션 테이블에 몇 건이 저장되었는지 확인합니다.

> seed 데이터는 `orders` 50건당 1건(약 2%)을 범위 밖(2024-07)으로 넣어 `orders_default` 를, `events` 7건당 1건을 `JP` 로 넣어 `events_default` 를 채웁니다. DEFAULT 파티션이 실제로 동작하는 것을 분포에서 확인할 수 있습니다.

### EXPLAIN — 파티션 프루닝 (일부 파티션만 스캔)

```bash
curl "http://localhost:8080/api/demo/explain/pruned?from=2024-02-01T00:00:00&to=2024-02-28T23:59:59"
```

`created_at` 이 파티션 키이므로 플래너가 `orders_2024_02` 만 스캔합니다. 범위 밖 월별 파티션은 `never executed` 로 표시됩니다.

> ⚠️ **단, `orders_default` 는 보통 스캔에 남습니다.** 플래너는 경계가 열린 DEFAULT 파티션이 `BETWEEN` 범위를 벗어남을 증명할 수 없어 프루닝하지 못합니다. 즉 "정의된 월 파티션은 프루닝되지만 DEFAULT 는 스캔될 수 있다" 가 정확한 표현입니다.

### EXPLAIN — 전체 파티션 스캔 (비교용)

```bash
curl "http://localhost:8080/api/demo/explain/full?customerId=1"
```

`customer_id` 는 파티션 키가 아니므로 모든 파티션을 순차 스캔합니다. 프루닝 없이 전체를 탐색하는 것을 확인할 수 있습니다.

### EXPLAIN — PK(id) 단독 조회 (JPA `findById` 의 함정)

```bash
curl "http://localhost:8080/api/demo/explain/by-id?id=1"
```

`id` 는 PK 의 일부이지만 **파티션 키가 아니므로** 모든 파티션을 스캔합니다. "PK 조회니까 빠르겠지"라는 직관이 파티션 테이블에서는 깨지는 지점입니다. JPA 의 `findById()`, 그리고 Hibernate 가 생성하는 `UPDATE ... WHERE id=?` / `DELETE ... WHERE id=?` 도 모두 같은 패턴이므로 프루닝이 불가능합니다. (각 파티션의 PK 인덱스를 타므로 풀스캔보다는 빠르지만, 파티션 수만큼 인덱스 탐색이 반복됩니다.)

### 주문 생성

```bash
curl -X POST "http://localhost:8080/api/orders" \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"amount":150.00,"status":"NEW","createdAt":"2024-03-15T10:00:00"}'
```

### 기간별 주문 조회

```bash
curl "http://localhost:8080/api/orders?from=2024-03-01T00:00:00&to=2024-03-31T23:59:59"
```

---

## 9. EXPLAIN 결과 읽는 법

`EXPLAIN (ANALYZE, BUFFERS)` 출력에서 주목할 포인트:

```
Append  (cost=... rows=... width=...)
  ->  Seq Scan on orders_2024_02  (cost=... actual rows=... loops=1)
        Filter: ((created_at >= ...) AND (created_at <= ...))
  ->  Seq Scan on orders_2024_01  (never executed)
  ->  Seq Scan on orders_2024_03  (never executed)
  ...
```

| 항목 | 의미 |
|------|------|
| **Append 노드** | 여러 파티션의 결과를 합치는 노드입니다. |
| **스캔된 파티션 수** | `actual rows` 가 표시된 파티션만 실제로 읽혔습니다. |
| **`never executed`** | 플래너가 해당 파티션을 건너뛰었음을 의미합니다. 이것이 파티션 프루닝입니다. |

> `orders_default` 는 범위 쿼리에서도 프루닝되지 않고 스캔될 수 있습니다(위 ⚠️ 참고). 정의된 월 파티션이 `never executed` 로 빠지는지를 보세요.

전체 스캔(`full`) 에서는 모든 파티션이 `never executed` 없이 실행된 것을 확인할 수 있습니다.

---

## 10. JPA 매핑 포인트

- **엔티티는 부모 테이블만 매핑합니다.** `@Table(name="orders")` 처럼 논리 테이블 이름을 사용하면 PostgreSQL 이 자동으로 올바른 파티션에 INSERT/SELECT 합니다. 파티션 테이블을 별도로 매핑할 필요가 없습니다.
- **`ddl-auto=validate`** 로 설정하여 Hibernate 가 DDL 을 변경하지 않고, Flyway 가 생성한 테이블 구조를 검증만 합니다.
- **시퀀스 ID**: `PARTITION BY` 테이블에서 `SERIAL`/`IDENTITY` 대신 별도 시퀀스(`orders_id_seq` 등)를 사용하고, JPA 에서 `@SequenceGenerator` 로 매핑합니다.
- **복합 PK 제약**: PostgreSQL 파티션 테이블의 PK/UNIQUE 에는 파티션 키가 반드시 포함되어야 합니다. 단, JPA `@Id` 는 단일 컬럼(`id`)만 지정하고 나머지 파티션 키 컬럼은 일반 `@Column` 으로 둡니다.
- **ID 발급 이중 장치**: DDL 의 `id` 컬럼에 `DEFAULT nextval('..._id_seq')` 가 있고, JPA `@SequenceGenerator` 도 같은 시퀀스를 씁니다. JPA 로 저장할 땐 Hibernate 가 `id` 를 직접 채우므로 컬럼 DEFAULT 는 발동하지 않습니다. DEFAULT 는 `psql` 등에서 **id 없이 raw INSERT** 할 때를 위한 안전장치입니다(실습 중 직접 INSERT 해보기 좋음). `allocationSize=1` 은 시퀀스 `INCREMENT 1` 과 일치시킨 값입니다.
- **`findById` / UPDATE / DELETE 는 프루닝되지 않습니다.** Hibernate 는 `@Id` 컬럼만으로 `WHERE id = ?` SQL 을 생성하는데, `id` 는 파티션 키가 아니므로 모든 파티션을 탐색합니다. JPA + 파티셔닝 조합에서 가장 흔한 실무 함정입니다. 우회 방법: 파티션 키를 함께 조건에 넣는 파생 쿼리(예: `findByIdAndCreatedAt`)나 네이티브 쿼리를 사용합니다. `/api/demo/explain/by-id` 로 직접 확인해 보세요.

---

## 11. 더 해보기

- **파티션 추가**: `CREATE TABLE orders_2024_07 PARTITION OF orders FOR VALUES FROM ('2024-07-01') TO ('2024-08-01');` 실행 후 7월 데이터를 삽입해 보세요.
- **파티션 DETACH**: `ALTER TABLE orders DETACH PARTITION orders_2024_01;` 으로 분리하면 orders 조회에서 1월 데이터가 제외됩니다.
- **파티션 DROP**: DETACH 후 `DROP TABLE orders_2024_01;` 로 즉시 삭제합니다. 수천만 건 DELETE 보다 훨씬 빠릅니다.
- **파티션 키 UPDATE (row movement)**: PostgreSQL 11+ 는 파티션 키를 수정하면 행을 다른 파티션으로 자동 이동시킵니다. `UPDATE orders SET created_at = '2024-05-01 10:00:00' WHERE id = 1 AND created_at = '2024-02-15 10:00:00';` 실행 후 `SELECT tableoid::regclass, * FROM orders WHERE id = 1;` 로 이동 전후 파티션을 비교해 보세요. (내부적으로 DELETE + INSERT 로 처리되므로 동시성 환경에서는 직렬화 오류가 날 수 있습니다.)
- **pg_partman**: 파티션 자동 생성/관리 확장 모듈입니다. 날짜 기반 파티션을 자동으로 추가/삭제할 수 있습니다.
- **인덱스 전략**: 파티션 테이블 상위에 생성한 인덱스는 각 파티션에 자동으로 생성됩니다. 파티션 키 + 자주 쓰는 필터 컬럼의 복합 인덱스를 실험해 보세요.

---

## 12. 참고

- [PostgreSQL 공식 문서 — 테이블 파티셔닝](https://www.postgresql.org/docs/current/ddl-partitioning.html)
- [Spring Data JPA 공식 문서](https://docs.spring.io/spring-data/jpa/reference/)
- [Flyway 공식 문서](https://documentation.red-gate.com/flyway)
- [Testcontainers PostgreSQL 모듈](https://java.testcontainers.org/modules/databases/postgres/)
# Database-partitioning-practice
