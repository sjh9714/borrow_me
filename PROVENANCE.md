# BorrowMe 기여 근거

이 문서는 2024년 팀 프로젝트와 2026년 개인 보강을 같은 기여로 섞지 않기 위해 작성했습니다.
저장소 소유자가 확인한 팀 맥락과 GitHub에서 확인할 수 있는 코드 근거를 구분합니다.

## 소유자 확인 사실

다음은 코드 커밋이 증명하는 사실이 아니라, 저장소 소유자의 확인을 근거로 합니다.

- 2024년 GGUM 해커톤 11인 팀 프로젝트
- 약 2개월 진행
- 첫 백엔드 팀 프로젝트
- 프론트엔드와 API 연동
- 팀 시연 진행

당시 팀 저장소는 현재 비공개입니다.
접근할 수 없는 저장소나 PR URL은 공개 근거로 연결하지 않습니다.

## 2024년: 팀에서 맡은 코드

2024년 작업 중 현재 공개 저장소에서 확인할 수 있는 범위는 알림입니다.

| 공개 커밋 | 확인되는 범위 |
| --- | --- |
| [88a572d](https://github.com/sjh9714/borrow_me/commit/88a572d5100c0957e32104e5f36e21c2910ab170) | 댓글·답글 알림 도메인과 서비스 작업 시작 |
| [cd7637d](https://github.com/sjh9714/borrow_me/commit/cd7637d0988ec9fb7f43412b5a324608171d6120) | 읽은 알림 삭제 처리 |
| [fbb81bd](https://github.com/sjh9714/borrow_me/commit/fbb81bd47541721b012145df24df9f350e9ba5de) | `NotificationController` REST API 전환 |

예약 기능의 2024년 최초 구현은 팀 결과물입니다.
당시 예약 시스템 전체를 제가 혼자 만들었다고 설명하지 않습니다.

## 2026년: 코드를 다시 열어 보강한 범위

2026년 작업은 해커톤 기간의 팀 결과물과 별개입니다.
이 저장소에서 개인적으로 코드와 테스트를 추가했습니다.

| 공개 커밋 | 확인되는 범위 |
| --- | --- |
| [e79f71f](https://github.com/sjh9714/borrow_me/commit/e79f71fdbfbed0b20928022061d48dfbe6a9bc98) | 보안·버그·동시성 문제의 후속 수정 시작 |
| [01c255a](https://github.com/sjh9714/borrow_me/commit/01c255a1bed0a1643478022ec30bcb42dd9b911fe) | MySQL Testcontainers 조회 회귀 가드 |
| [b42ca3d](https://github.com/sjh9714/borrow_me/commit/b42ca3d6e9f4e1f134869607ba014058277c4851) | 동시 예약·취소 재고 불변식과 공개 기여 정리 |

현재 보강 범위:

- `REQUESTED -> APPROVED -> BORROWED -> RETURNED` 대여 생명주기
- 거절·취소·반납 시 재고 1회 복원
- 대여자·소유자·비관계자 권한 경계
- transition history와 예약 알림
- 중복·동시 action 멱등성
- 활성 hold를 보존하는 재고 수정과 상품 archive
- V1 상태를 V2 상태와 migration history로 전환하는 Flyway 테스트

새 생명주기의 코드 근거는 현재 브랜치의 서비스, migration, Testcontainers 테스트입니다.
main에 합쳐진 뒤 포트폴리오는 최종 merge commit의 permalink만 사용합니다.

## 주장 경계

- 11인 팀, 약 2개월, 프론트엔드 연동, 팀 시연은 소유자 확인 사실로만 사용합니다.
- 수상, 배포 여부, 실사용자 수, 운영 기간은 작성하지 않습니다.
- 2024년 팀 결과물과 2026년 개인 보강을 같은 기여로 표현하지 않습니다.
- 접근할 수 없는 원본 팀 저장소와 PR은 공개 evidence로 사용하지 않습니다.
- 과거 성능 수치와의 비교, 운영 성능, 성능 개선율은 주장하지 않습니다.
