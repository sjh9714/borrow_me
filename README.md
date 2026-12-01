# BorrowMe

> 물건 대여 · 승인 · 인도 · 반납 생명주기와 재고 정합성을 다룬 Spring Boot API

2024년 GGUM 해커톤(11인 팀)에서 댓글 · 답글 알림 REST API와 프론트엔드 연동을 맡았던 프로젝트입니다. 2026년에 코드를 다시 열어 단순 예약 차감에 머물던 구조를 요청 → 승인 → 인도 → 반납 생명주기와 동시성 · 멱등성 보장으로 완성했습니다.

2024년 팀 작업과 2026년 개인 보강의 경계는 [`PROVENANCE.md`](PROVENANCE.md)에 분리해 기록했습니다.

| 문제 | 한 일 | 결과 |
|---|---|---|
| [예약 요청만으로 재고가 끝나고 승인 · 인도 · 반납 경로가 없다](#1-예약-요청만으로-재고가-끝나고-승인--인도--반납-경로가-없다) | 6상태 생명주기(`REQUESTED` ~ `RETURNED` / `REJECTED` / `CANCELED`)와 행위자별 권한 · `allowedActions` · 전이 이력 설계 | 대여자 · 소유자 외 접근 차단 · 종료 시 재고 정확히 1회 복원 |
| [동시 요청 · 중복 취소 · 상품 삭제 시 재고와 대여 이력이 깨진다](#2-동시-요청--중복-취소--상품-삭제-시-재고와-대여-이력이-깨진다) | `PESSIMISTIC_WRITE` 잠금 · event key 유니크 제약 · `archived_at` 소프트 보관 · Flyway V2 마이그레이션 | 재고 50개 동시 100건 → 성공 50 · 최종 재고 0 · 보관 상품 진행 중 반납 허용 |

## 1. 예약 요청만으로 재고가 끝나고 승인 · 인도 · 반납 경로가 없다

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/architecture/story-lifecycle-dark.svg"><img src="docs/assets/architecture/story-lifecycle-light.svg" alt="BorrowMe 대여 6상태 전이와 재고 hold 및 정확히 1회 복원 규칙" width="880"/></picture>

**문제**

- 기존 코드는 예약 요청 즉시 재고를 차감하고 취소 시 복원하는 수준이라, 소유자의 승인 · 인도 확인 · 반납 확인 경로와 누가 언제 상태를 바꾸었는지 남는 이력이 없었습니다.

**해결**

- `ReservationServiceImpl`에 6개 상태(`REQUESTED`, `APPROVED`, `BORROWED`, `RETURNED`, `REJECTED`, `CANCELED`)와 역할별 허용 작업을 정의하고, 응답 DTO에 현재 사용자가 실행 가능한 `allowedActions`와 전이 이력을 함께 내려 줍니다.
- `REQUESTED`에서 수량을 hold하고 `APPROVED` · `BORROWED` 동안 유지한 뒤, 종료 전이(`RETURNED` · `REJECTED` · `CANCELED`)에서만 재고를 정확히 한 번 복원합니다.

**결과**

| 행위자 | 허용 작업 |
|---|---|
| 대여자 | 대여 요청 · `REQUESTED` / `APPROVED` 취소 |
| 상품 소유자 | 승인 · 거절 · 인도 확인 · 반납 확인 |
| 관계없는 사용자 | 목록 · 상세 · 상태 변경 전부 차단 |

## 2. 동시 요청 · 중복 취소 · 상품 삭제 시 재고와 대여 이력이 깨진다

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/architecture/story-concurrency-archive-dark.svg"><img src="docs/assets/architecture/story-concurrency-archive-light.svg" alt="PESSIMISTIC_WRITE 재고 잠금 · 이벤트 키 유니크 제약 · 상품 보관 시 진행 중 반납 허용 구조" width="880"/></picture>

**문제**

- 같은 상품에 동시 대여 요청이 몰리거나 취소 · 반납 요청이 두 번 들어오면 재고가 음수가 되거나 이중 복원될 수 있습니다.
- 상품을 물리 삭제하거나 전체 재고를 활성 대여 수량보다 작게 줄이면 진행 중인 대여의 반납과 이력이 깨집니다.

**해결**

- `Product` · `Reservation`을 `PESSIMISTIC_WRITE` 잠금으로 조회하고 상태 · 재고 · 전이 이력 · 알림을 같은 트랜잭션에 저장했습니다.
- 이미 도달한 종료 action 재시도는 현재 상태를 멱등 반환하고, 전이 이력 · 알림에 예약별 event key 유니크 제약을 두었습니다.
- `DELETE /api/products/{id}`는 물리 삭제 대신 `archived_at` 보관 처리하고, 전체 재고 수정 시 활성 hold(`전체 - 가용`)보다 작은 값은 거절합니다. 기존 DB는 Flyway [`V2__reservation_lifecycle.sql`](src/main/resources/db/migration/V2__reservation_lifecycle.sql)로 이행합니다.

**결과**

| 시나리오 | 검증 결과 |
|---|---|
| 재고 50개 · 동시 요청 100건 | 성공 50건 · 실패 50건 · 최종 재고 0 ([`ReservationConcurrencyTest`](src/test/java/com/ardkyer/borrowme/ReservationConcurrencyTest.java)) |
| 요청 → 승인 → 인도 → 반납 | 상태 · 재고 · 이력 · 알림 단일 트랜잭션 반영 ([`ReservationLifecycleIntegrationTest`](src/test/java/com/ardkyer/borrowme/ReservationLifecycleIntegrationTest.java)) |
| 중복 · 동시 취소/반납 | 재고 · 이력 · 알림 1회만 반영 |
| 상품 보관 · 재고 수정 | 활성 hold 미만 축소 거절 · 보관 상품의 진행 중 대여 반납 허용 |
| V1 → V2 마이그레이션 | 기존 상태 변환 · 최초 전이 생성 ([`FlywayMigrationTest`](src/test/java/com/ardkyer/borrowme/FlywayMigrationTest.java)) |

## API

```text
POST /api/products/{productId}/reservations
GET  /api/reservations?perspective=BORROWER|OWNER
GET  /api/reservations/{reservationId}
POST /api/reservations/{reservationId}/actions   # APPROVE | REJECT | MARK_BORROWED | MARK_RETURNED | CANCEL
```

기존 `POST /api/products/{id}/reserve`는 새 서비스로 위임하며 `Deprecation` · `Link` 헤더로 새 API를 안내합니다.

## 실행 방법

Java 17 · MySQL · Docker(Testcontainers 실행 시)가 필요합니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew test
```

## 한계

- 2024년 GGUM 해커톤에서는 댓글 · 답글 알림 생성/조회/읽음/삭제 및 `NotificationController` REST 전환 · 프론트 연동을 맡았으며, 당시 예약 기능 전체를 혼자 구현했다고 주장하지 않습니다.
- 기존 팀 저장소는 비공개이므로 접근할 수 없는 PR을 근거로 제시하지 않으며, 과거 성능 개선율 · 운영 사용자 수 · 장기 가용성은 주장하지 않습니다.

## 사용 기술

Java 17 · Spring Boot 3.1.5 · Spring Data JPA · MySQL · Flyway · Spring Security · JWT · AWS S3 · Spring Mail · JUnit 5 · Testcontainers

## 문서

- [`PROVENANCE.md`](PROVENANCE.md) · [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · [`docs/RESERVATION_CONSISTENCY.md`](docs/RESERVATION_CONSISTENCY.md)
- [`docs/MIGRATION_STRATEGY.md`](docs/MIGRATION_STRATEGY.md) · [`docs/TESTING.md`](docs/TESTING.md) · [`docs/RUNBOOK.md`](docs/RUNBOOK.md) · [`docs/LIMITATIONS.md`](docs/LIMITATIONS.md)
