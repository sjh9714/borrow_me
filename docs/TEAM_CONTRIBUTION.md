# Team contribution

기여 귀속의 단일 설명은 저장소 루트의 [`PROVENANCE.md`](../PROVENANCE.md)에 둡니다.

## 2024 팀 작업

- BorrowMe는 여러 작성자의 공개 이력이 있는 팀 저장소에서 시작했습니다.
- 본인의 공개 원본 PR로 확인되는 당시 범위는 알림 기능과 NotificationController REST 전환입니다.
- 예약 기능의 2024년 최초 구현을 본인 단독 작업으로 설명하지 않습니다.

## 2026 개인 후속 작업

- 과거 코드를 다시 검토해 상품 조회 경로와 query-count 회귀 가드를 보강했습니다.
- MySQL Testcontainers로 재고 동시성 및 취소 재고 복원 불변식을 검증합니다.
- 현재 local k6 snapshot은 해당 실행 환경의 관측값일 뿐 운영 성능이나 과거 대비 개선율이 아닙니다.

## 주장하지 않는 것

- 확인되지 않은 팀 인원과 역할 분포
- 서비스 전체 단독 설계·구현
- raw artifact가 없는 과거 성능 수치
- production SLO, 장기 운영 성능, 실사용자 규모
