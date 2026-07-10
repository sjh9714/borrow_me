# Product list performance evidence

상품 목록 성능은 현재 저장소에서 다시 확인할 수 있는 두 종류의 근거만 사용합니다.

## 자동 회귀 가드

`ProductQueryTest`는 MySQL Testcontainers와 Hibernate statistics를 사용해 다음 경계를 검증합니다.

- `getAllProductsWithDetails()`의 fetch-join 조회가 상수 개수의 SQL로 유지되는지
- 인증·비인증 `GET /api/products` 변환 경로의 query-count 상한
- 팔로우 여부를 bulk 조회해 상품 수에 따라 SQL이 증가하지 않는지
- 검색·해시태그·랭킹 조회 뒤 DTO 접근에서 추가 쿼리가 발생하지 않는지

이 테스트는 현재 코드의 회귀를 잡는 근거이며, 과거 버전과의 개선율을 증명하지 않습니다.

## 현재 local k6 snapshot

2026-05-23의 clean repeat3 실행은 다음 artifact에 보존되어 있습니다.

- 경로: `docs/evidence/k6/20260523T004642Z-product-listing/`
- 조건: 30 VU, 30초, local app과 throwaway Docker MySQL fixture
- p50: 121.6ms
- p95: 358.1088ms
- p99: 557.66ms
- HTTP 실패율: 0.00%
- checks: 10,683 / 10,683

위 값은 해당 로컬 환경의 snapshot입니다. production 성능, SLO, 다른 실행 조건과의 개선율로
확장하지 않습니다.

## 제외한 주장

원본 실행 로그·환경·fixture가 보존되지 않은 과거 수치와 Before/After 개선율은 공개 문서에서
제외했습니다. 새 비교를 추가하려면 동일한 fixture와 명령으로 양쪽 버전을 반복 실행하고 raw
artifact와 commit SHA를 함께 보존해야 합니다.
