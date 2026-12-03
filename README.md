# BorrowMe

> 교내 물품 대여의 **요청 → 승인 → 인도 → 반납** 6상태 생명주기와 재고 동시성 · 멱등성 보장을 다룬 Spring Boot API

2024년 GGUM 해커톤(11인 팀)에서 댓글 · 답글 알림 REST API와 프론트엔드 연동을 맡았던 프로젝트입니다. 2026년에 코드를 다시 열어 단순 예약 차감에 머물던 구조를 6상태 생명주기와 동시성 · 멱등성 보장으로 완성했습니다. 2024년 팀 기여와 2026년 개인 보강의 경계는 [`PROVENANCE.md`](PROVENANCE.md)에 분리해 기록했습니다.

| 항목 | 내용 |
|---|---|
| 배경 | 2024 GGUM 해커톤(댓글 · 답글 알림 REST API) + 2026 개인 보강(대여 생명주기 · 동시성 · Flyway V2) |
| 기술 | Java 17 · Spring Boot 3.1.5 · Spring Data JPA · MySQL · Flyway · Spring Security · JWT · Testcontainers |

## 대여 생명주기와 역할 권한

기존 코드는 예약 요청 즉시 재고를 차감하고 취소 시 복원하는 수준이라 소유자의 승인 · 인도 · 반납 경로와 상태 변경 이력이 없었습니다. 6개 상태와 역할별 허용 작업을 정의하고 응답 DTO에 `allowedActions`와 전이 이력을 함께 내려 줍니다.

```mermaid
stateDiagram-v2
  [*] --> REQUESTED : 대여자 요청 (PESSIMISTIC_WRITE · 재고 차감)
  REQUESTED --> APPROVED : 소유자 승인
  REQUESTED --> REJECTED : 소유자 거절 (재고 복원)
  REQUESTED --> CANCELLED : 대여자 취소 (재고 복원)
  APPROVED --> PICKED_UP : 소유자 인도 확인
  APPROVED --> CANCELLED : 대여자 취소 (재고 복원)
  PICKED_UP --> RETURNED : 소유자 반납 확인 (재고 복원 · 보관 상품 허용)
  REJECTED --> [*]
  CANCELLED --> [*]
  RETURNED --> [*]
```

| 행위자 | 허용 작업 |
|---|---|
| 대여자 (`BORROWER`) | 대여 요청 · `REQUESTED` / `APPROVED` 취소 |
| 상품 소유자 (`OWNER`) | 승인 · 거절 · 인도 확인 · 반납 확인 |
| 관계없는 사용자 | 목록 · 상세 · 상태 변경 전부 차단 |

## 시스템 구조

```mermaid
flowchart LR
  Client["API 클라이언트<br/>JWT · 역할 권한 (BORROWER / OWNER)"] --> Controller["Spring Boot 3.1.5<br/>Reservation · Product API"]
  Controller --> Service["ReservationService<br/>PESSIMISTIC_WRITE · 멱등 종료"]
  Service -->|단일 트랜잭션| MySQL["MySQL · Flyway V2<br/>product · reservation · transition · notification"]
  Service -.->|UNIQUE event_key| Audit["전이 이력 · 알림 중복 0건"]
```

## 주요 설계 결정과 트레이드오프

### 1. 동시 요청 · 중복 취소 방어 (`PESSIMISTIC_WRITE` + 이벤트 키 유니크)

- **배경**: 같은 상품에 동시 대여가 몰리거나 취소 · 반납이 두 번 들어오면 재고가 음수가 되거나 이중 복원됩니다.
- **설계**: `Product` · `Reservation`을 `PESSIMISTIC_WRITE` 잠금으로 조회해 상태 · 재고 · 전이 이력 · 알림을 단일 트랜잭션에 저장했습니다. 이미 도달한 종료 action 재시도는 현재 상태를 멱등 반환하고, 전이 이력 · 알림에 예약별 event key 유니크 제약을 걸었습니다.

### 2. 상품 물리 삭제 대신 `archived_at` 소프트 보관 & 활성 hold 보호

- **설계**: `DELETE /api/products/{id}`는 물리 삭제 대신 `archived_at` 보관으로 처리해 진행 중인 대여의 반납과 감사 이력이 깨지지 않게 했습니다. 전체 재고 수정 시 활성 hold(`전체 - 가용`)보다 작은 값은 거절하며, 기존 DB는 Flyway [`V2__reservation_lifecycle.sql`](src/main/resources/db/migration/V2__reservation_lifecycle.sql)로 이행합니다.

| 검증 시나리오 | 결과 · 근거 테스트 |
|---|---|
| 재고 50개 · 동시 요청 100건 | 성공 50건 · 실패 50건 · 최종 재고 0 ([`ReservationConcurrencyTest`](src/test/java/com/ardkyer/borrowme/ReservationConcurrencyTest.java)) |
| 요청 → 승인 → 인도 → 반납 | 상태 · 재고 · 이력 · 알림 단일 트랜잭션 반영 ([`ReservationLifecycleIntegrationTest`](src/test/java/com/ardkyer/borrowme/ReservationLifecycleIntegrationTest.java)) |
| 중복 · 동시 취소/반납 & 상품 보관 | 재고 · 이력 · 알림 1회만 반영 · 보관 상품 반납 허용 |
| V1 → V2 마이그레이션 | 기존 상태 변환 · 최초 전이 생성 ([`FlywayMigrationTest`](src/test/java/com/ardkyer/borrowme/FlywayMigrationTest.java)) |

## 핵심 API & 코드 읽기 지도 (Start Here)

```text
POST /api/products/{productId}/reservations
GET  /api/reservations?perspective=BORROWER|OWNER
GET  /api/reservations/{reservationId}
POST /api/reservations/{reservationId}/actions
# action: APPROVE | REJECT | MARK_BORROWED | MARK_RETURNED | CANCEL
```

*(기존 `POST /api/products/{id}/reserve`는 새 서비스로 위임하며 `Deprecation` · `Link` 헤더로 새 API를 안내합니다.)*

| 관심 주제 | 핵심 파일 | 확인할 내용 |
|---|---|---|
| 6상태 전이 · 행 잠금 | [`ReservationServiceImpl.java`](src/main/java/com/ardkyer/borrowme/service/ReservationServiceImpl.java) | `PESSIMISTIC_WRITE`, `allowedActions`, 멱등 종료 처리 |
| 도메인 · 전이 로그 | [`Reservation.java`](src/main/java/com/ardkyer/borrowme/entity/Reservation.java) · [`ReservationTransition.java`](src/main/java/com/ardkyer/borrowme/entity/ReservationTransition.java) | 상태 모델 및 예약별 event key 감사 이력 |
| 소프트 보관 · 재고 보호 | [`ProductServiceImpl.java`](src/main/java/com/ardkyer/borrowme/service/ProductServiceImpl.java) | `archived_at` 보관 및 활성 hold 미만 재고 축소 차단 |
| 스키마 마이그레이션 | [`V2__reservation_lifecycle.sql`](src/main/resources/db/migration/V2__reservation_lifecycle.sql) | 기존 예약 데이터 변환 및 유니크 제약 추가 |

## 실행 방법

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew test
```

## 한계

- 2024년 GGUM 해커톤에서는 댓글 · 답글 알림 생성/조회/읽음/삭제 및 `NotificationController` REST 전환 · 프론트 연동을 맡았으며, 당시 예약 기능 전체를 혼자 구현했다고 주장하지 않습니다.
- 기존 팀 저장소는 비공개이므로 접근할 수 없는 PR을 근거로 제시하지 않으며, 과거 성능 개선율 · 운영 사용자 수 · 장기 가용성은 주장하지 않습니다.

## 문서

- [`PROVENANCE.md`](PROVENANCE.md) · [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · [`docs/RESERVATION_CONSISTENCY.md`](docs/RESERVATION_CONSISTENCY.md) · [`docs/MIGRATION_STRATEGY.md`](docs/MIGRATION_STRATEGY.md) · [`docs/TESTING.md`](docs/TESTING.md) · [`docs/RUNBOOK.md`](docs/RUNBOOK.md) · [`docs/LIMITATIONS.md`](docs/LIMITATIONS.md)
