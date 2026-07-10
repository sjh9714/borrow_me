# BorrowMe provenance

이 문서는 2024년 팀 작업과 2026년 이후 개인 후속 작업을 같은 기여로 섞지 않기 위한
근거 목록입니다. 팀 규모나 서비스 전체 소유권은 공개 저장소만으로 확정하지 않습니다.

저장소 소유자는 당시 작업이 **GGUM 해커톤 11인 팀 프로젝트**였고 프론트엔드 연동과 팀 시연까지
진행했다고 확인했습니다. 이 사실은 소유자 확인 정보이며 아래 GitHub 링크가 증명하는 코드 기여 범위와
구분합니다.

## 2024: 원본 팀 저장소

- 원본 저장소: [`ardkyer/borrow_me`](https://github.com/ardkyer/borrow_me)
- BorrowMe 제품 전환 구간: 2024-10-23부터 2024-10-26까지의 공개 이력
- 이 구간에는 여러 작성자의 커밋과 병합 기록이 있으므로 팀 결과물을 개인 단독 구현으로
  설명하지 않습니다.

현재 `sjh9714` 계정이 당시 `jinhyuk9714` 이름으로 작성한 것으로 GitHub에서 확인되는 범위는
알림 기능입니다.

| 공개 근거 | 확인되는 범위 |
| --- | --- |
| [원본 PR #1: notification 기능 추가](https://github.com/ardkyer/borrow_me/pull/1) | 알림 도메인·서비스·화면 흐름과 읽은 알림 삭제를 포함한 네 커밋 |
| [현재 이력의 최초 알림 커밋](https://github.com/sjh9714/borrow_me/commit/88a572d5100c0957e32104e5f36e21c2910ab170) | 알림 기능 시작 |
| [읽은 알림 삭제 커밋](https://github.com/sjh9714/borrow_me/commit/cd7637d0988ec9fb7f43412b5a324608171d6120) | 읽은 알림 삭제 처리 |
| [원본 PR #4: NotificationController REST API 수정](https://github.com/ardkyer/borrow_me/pull/4) | 알림 controller를 REST API 형태로 조정 |
| [현재 이력의 대응 커밋](https://github.com/sjh9714/borrow_me/commit/fbb81bd47541721b012145df24df9f350e9ba5de) | NotificationController REST API 수정 |

예약 기능의 2024년 최초 작성은 다른 팀원의 공개 커밋에 나타납니다. 따라서 2024년 당시
예약 시스템 전체를 본인이 구현했다고 주장하지 않습니다.

## 2026: 개인 후속 hardening

2026년 작업은 해커톤 기간의 공동 작업이 아니라, 과거 코드를 다시 검토하고 현재 저장소에서
개인적으로 보강한 작업입니다.

| 공개 근거 | 확인되는 범위 |
| --- | --- |
| [코드 리뷰 후속 수정](https://github.com/sjh9714/borrow_me/commit/e79f71fdbfbed0b20928022061d48dfbe6a9bc98) | 보안·버그·동시성·구조 문제의 후속 수정 시작 |
| [PR #2: query evidence guards](https://github.com/sjh9714/borrow_me/pull/2) | MySQL Testcontainers 기반 상품 조회·query-count 회귀 가드와 관련 검증 |
| [PR #3: clean local snapshot](https://github.com/sjh9714/borrow_me/pull/3) | 현재 코드의 product-listing local k6 snapshot과 실행 metadata 보존 |

현재 저장소에서 본인 기여로 안전하게 설명할 수 있는 후속 범위는 다음과 같습니다.

- 상품 조회 경로와 query-count 회귀 가드
- 예약 재고 동시성 및 취소 재고 복원 회귀 테스트
- 테스트·CI·evidence 문서 정리
- 기존 알림 기능의 REST 경계

## 주장 경계

- 서비스 전체를 혼자 설계하거나 구현했다고 주장하지 않습니다.
- 11인 팀·프론트 연동·시연은 소유자 확인 사실로만 설명하고, 역할 분포·수상·배포·실사용자 수는 만들지 않습니다.
- 원본 실행 artifact가 없는 과거 성능 수치와 개선율은 공개 주장에 사용하지 않습니다.
- 현재 보존된 local snapshot과 자동 테스트가 보장하는 범위만 별도로 설명합니다.
