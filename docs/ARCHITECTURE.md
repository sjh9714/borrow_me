# 대여 경계

BorrowMe의 대여 경계는 사용자 화면을 가상한 전체 시스템 구조도 대신,
실제로 구현하고 테스한 상태와 트랜잭션을 중심으로 설명합니다.

## 요청

```text
authenticated borrower
  -> ReservationController
  -> ReservationService
  -> Product row lock
  -> Reservation + initial transition + owner notification
```

요청을 저장하기 전에 상품이 archive 상태인지, 자기 상품인지, 재고가 있는지 확인합니다.

## 상태 변경

```text
authenticated participant
  -> ReservationController
  -> Reservation row lock
  -> role + transition validation
  -> Product row lock when stock changes
  -> status + stock + transition + notification
```

재고를 복원하는 action은 `REJECT`, `CANCEL`, `MARK_RETURNED`입니다.
같은 action이 다시 도착하면 목표 상태를 반환하고 재고나 이력을 다시 쓰지 않습니다.

## 스토리지

| 테이블 | 역할 |
| --- | --- |
| `products` | 전체/사용 가능 재고와 archive 시각 |
| `reservations` | 대여자, 수량, 현재 상태 |
| `reservation_transitions` | 행위자, 이전/다음 상태, action, 사유 |
| `notification` | 상대 사용자에게 전달할 예약 상태 알림 |

## 근거

- [`ReservationServiceImpl`](../src/main/java/com/ardkyer/borrowme/service/ReservationServiceImpl.java)
- [`ReservationLifecycleIntegrationTest`](../src/test/java/com/ardkyer/borrowme/ReservationLifecycleIntegrationTest.java)
- [`ReservationConcurrencyTest`](../src/test/java/com/ardkyer/borrowme/ReservationConcurrencyTest.java)

이 문서는 production 배포 토폴로지나 운영 성능을 설명하지 않습니다.
