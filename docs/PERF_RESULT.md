# Performance evidence index

이 저장소는 raw output과 실행 metadata가 남아 있는 local snapshot, 그리고 자동 회귀 테스트만
공개 근거로 사용합니다.

| 항목 | 현재 근거 | 해석 범위 |
| --- | --- | --- |
| 상품 목록 | `docs/evidence/k6/20260523T004642Z-product-listing/` | 2026-05-23 local snapshot |
| 검색 | `docs/evidence/k6/20260522T073727Z-search/` | 해당 실행 시점의 local snapshot |
| 동시 예약 | `ReservationConcurrencyTest`와 `docs/evidence/k6/20260522T074050Z-concurrent-reserve/` | 재고 불변식 테스트와 local 부하 실행 |
| SQL 회귀 | `ProductQueryTest` | MySQL Testcontainers query-count 상한 |

## 해석 원칙

- local k6 결과를 production 처리량이나 SLO로 표현하지 않습니다.
- 서로 다른 날짜·fixture·commit의 결과를 직접적인 개선율로 비교하지 않습니다.
- raw artifact가 없는 과거 성능 수치는 공개 주장에 사용하지 않습니다.
- query-count 테스트는 지정된 코드 경로의 SQL 상한만 보장하며 전체 HTTP 성능을 대신하지 않습니다.
