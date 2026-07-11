# Flyway migration 전략

BorrowMe의 migration은 현재 schema를 재현하는 V1 baseline과 대여 생명주기를 추가하는 V2로 구성됩니다.
V1을 과거 운영 DB에 순차 적용한 이력으로 설명하지 않습니다.

## V1 baseline

`V1__baseline_schema.sql`은 현재 코드의 주요 엔티티와 제약조건을 빈 MySQL 8 DB에 생성합니다.

## V2 대여 생명주기

`V2__reservation_lifecycle.sql`은 다음을 추가합니다.

- `products.archived_at`
- `reservation_transitions`
- 예약 알림의 `reservation_id`, `reservation_event_key`
- transition과 알림의 reservation event unique constraint

기존 상태는 다음처럼 변환합니다.

| V1 | V2 |
| --- | --- |
| `PENDING` | `REQUESTED` |
| `CONFIRMED` | `APPROVED` |
| `COMPLETED` | `BORROWED` |
| `RETURNED` | `RETURNED` |
| `CANCELED` | `CANCELED` |

기존 reservation마다 `MIGRATED` transition을 하나 만들어 V2 이후 이력 조회에서 출발 상태를 알 수 있게 합니다.

## 테스트 방법

`FlywayMigrationTest`는 두 개의 독립 DB를 사용합니다.

1. 빈 DB에 V1과 V2를 적용해 테이블·컬럼·migration history를 확인합니다.
2. V1만 적용한 DB에 기존 상태를 넣은 뒤 V2를 적용해 상태와 transition 변환을 확인합니다.

```bash
./gradlew test --tests com.ardkyer.borrowme.FlywayMigrationTest
```

## 주장 경계

- V1은 현재 schema baseline이지, 과거 production migration history가 아닙니다.
- V2 자동 테스트는 MySQL 8 Testcontainers에서 실행됩니다.
- production DB에 V2를 적용했다고 주장하지 않습니다.
