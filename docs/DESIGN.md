# 설계 메모

BorrowMe의 현재 핵심은 상품 조회 회귀 가드와 대여 생명주기입니다.
2024년 팀 기여와 2026년 개인 보강은 [`PROVENANCE.md`](../PROVENANCE.md)를 기준으로 나눕니다.

## 대여 설계

| 문제 | 현재 판단 |
| --- | --- |
| 동시 요청이 같은 재고를 차감 | `Product` pessimistic row lock |
| 중복 취소·반납 | 잠금 후 목표 상태이면 그대로 반환 |
| 역할이 다른 사용자의 상태 변경 | 대여자·소유자 action 분리 |
| 누가 상태를 바꿨는지 알 수 없음 | actor, 이전/다음 상태, 사유를 transition으로 저장 |
| 상품 삭제가 진행 중 대여를 제거 | hard delete 대신 archive |

API에서는 엔티티를 직접 반환하지 않습니다.
`ReservationResponse`가 상품·대여자·소유자 정보, transition, `allowedActions`를 제공합니다.

## 조회 설계

상품 목록·검색은 응답 변환에 필요한 User, Role, Hashtag를 fetch join합니다.
`ProductQueryTest`는 조회 수가 다시 늘어나는 회귀를 감시합니다.
이 테스트를 운영 응답 시간으로 해석하지 않습니다.
