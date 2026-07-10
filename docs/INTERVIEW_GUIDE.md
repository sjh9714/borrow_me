# Interview Guide

## 30초 요약

BorrowMe는 공개 팀 저장소에서 시작한 물건 대여 API입니다. 2024년 본인 기여로 확인되는 알림 기능과,
2026년 개인적으로 보강한 조회·예약 회귀 검증을 분리합니다. 현재 보존된 상품 목록 local snapshot은
p95 `358.1088ms`이고, 자동 검증은 query-count guard와 reservation concurrency test입니다.

## 예상 질문과 답변 포인트

| 질문 | 답변 포인트 |
| --- | --- |
| 팀 프로젝트인데 어디까지 직접 했나요? | 2024년에는 알림 기능과 REST 전환, 2026년에는 조회/query-count와 예약 동시성 회귀 검증을 보강했습니다. 원본 PR과 커밋은 `PROVENANCE.md`에 연결했습니다. |
| 성능 수치를 어떻게 해석하나요? | raw artifact가 있는 현재 local snapshot만 해당 실행 환경의 관측값으로 설명하고, production 성능이나 과거 대비 개선율로 확장하지 않습니다. |
| N+1은 어떻게 막았나요? | 목록/검색/단건 응답에 필요한 Product/User/Role/Hashtag를 fetch join으로 가져오고, Hibernate statistics와 MockMvc로 SQL 수와 응답 변환 경로를 guard합니다. |
| 검색 부하에서 500이 난다면 어디를 보나요? | 같은 사용자/키워드 recent search 동시 저장이 중복 row를 만들 수 있으므로 `(user_id, keyword)` unique constraint와 MySQL upsert, `ProductQueryTest` concurrency guard를 확인합니다. |
| 예약 재고 초과는 어떻게 막나요? | Product row를 `PESSIMISTIC_WRITE`로 잠그고 재고 확인/차감/예약 저장을 하나의 transaction에서 처리합니다. |
| 왜 `entityManager.detach()`를 쓰나요? | 예약 서비스에서 기존 Product entity를 detach한 뒤 lock query로 재조회해 L1 cache가 재고 재조회 결과를 가리지 않게 합니다. |
| 아직 약한 부분은 무엇인가요? | 상품 검색, recent search, 인증 상품 목록 follow-aware guard, ranking data path guard, Flyway baseline validation은 추가했지만 HTTP 렌더링 성능과 운영 성능 반복 측정은 아직 남아 있습니다. |

## 피해야 할 표현

- 팀 전체 서비스를 혼자 설계/구현했다고 말하지 않습니다.
- raw artifact가 없는 과거 수치를 말하지 않습니다.
- clean repeat3 p95 `358.1088ms`를 production 성능이나 개선율처럼 말하지 않습니다.
- 운영 성능이나 autoscaling을 주장하지 않습니다.
