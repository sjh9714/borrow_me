# 대여 생명주기와 재고 정합성

BorrowMe는 대여 요청 시 재고를 hold하고, 거절·취소·반납에서 한 번만 복원합니다.
상태, 재고, 이력, 알림은 같은 transaction에서 바뀐다는 것이 핵심 불변식입니다.

## 상태와 권한

```text
REQUESTED -> APPROVED -> BORROWED -> RETURNED
    |            |
    +-> REJECTED +-> CANCELED
    +----------------> CANCELED
```

- 대여자는 요청하고, 인도 전에 취소할 수 있습니다.
- 상품 소유자는 승인, 거절, 인도 확인, 반납 확인을 수행합니다.
- 관계없는 사용자는 목록, 상세, action API에 접근할 수 없습니다.

## 잠금 순서

### 새 요청

1. `Product` row를 `PESSIMISTIC_WRITE`로 잠글니다.
2. archive 여부와 사용 가능 재고를 검사합니다.
3. 재고를 hold하고 `REQUESTED` reservation을 저장합니다.
4. 최초 transition과 소유자 알림을 저장합니다.

### 상태 변경

1. `Reservation` row를 잠글니다.
2. 행위자 역할과 현재 상태를 확인합니다.
3. 재고가 바뀐다면 같은 `Product` row를 잠글니다.
4. 상태, transition, 알림을 저장합니다.

같은 action을 다시 보내면 목표 상태를 그대로 반환합니다.
`(reservation_id, event_key)` unique constraint가 transition과 알림의 중복 저장을 막습니다.

## 자동 검증

| 조건 | 기대 결과 |
| --- | --- |
| 재고 50, 동시 요청 100 | 성공 50, 실패 50, 최종 재고 0 |
| 재고보다 큰 요청 | reservation row 없음, 재고 유지 |
| 같은 취소 동시 재시도 | 재고 1회 복원 |
| 같은 반납 동시 재시도 | 재고·transition·알림 1회 반영 |
| 서로 다른 reservation 동시 취소 | 두 복원 결과를 모두 보존 |
| 허용되지 않은 전이 | 409, side effect 없음 |

실행:

```bash
./gradlew test --tests com.ardkyer.borrowme.ReservationConcurrencyTest
./gradlew test --tests com.ardkyer.borrowme.ReservationLifecycleIntegrationTest
```

## 해석 범위

이 테스트는 MySQL 8 Testcontainers의 정합성 시나리오입니다.
운영 처리량, 응답 시간, 장기 가용성을 증명하지 않습니다.
