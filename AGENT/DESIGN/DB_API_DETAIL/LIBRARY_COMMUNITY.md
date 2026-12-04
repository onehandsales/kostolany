# 목록·소통·탐색·공유 DB·API 상세 설계

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-04 · 입력 HEAD: `3f0524c` · 상태: 영역3 작성·문서 대조 검토 완료; 실제 연동·전체 상세 설계 미완료.

[전체 목차](../DB_API_DETAIL.md) · [DB](LIBRARY_COMMUNITY/DATABASE.md) · [공통 DTO](LIBRARY_COMMUNITY/CONTRACTS.md) · [목록 API](LIBRARY_COMMUNITY/API_LIBRARY.md) · [소통 API](LIBRARY_COMMUNITY/API_COMMUNITY.md) · [탐색·공유 API](LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md) · [진행·검토](../../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)

서비스 10단계 중 **5 상세 설계의 세 번째 영역**이다. 모바일 재현 7단계와 번호를 합치지 않는다. 멤버십·구독·결제·혜택을 유지한다. 문서 검토는 실제 PostgreSQL·Supabase·iOS·Android 검증이 아니다. 제품 코드·환경·DB 변경, 전체 DDL·최종 OpenAPI·커밋은 이번 범위가 아니다.

<a id="scope"></a>

## 1. 범위와 책임

| 소유 책임 | 이번 계약 | 다른 영역 연결 |
| --- | --- | --- |
| library | LIB-001~022와 작업 수명 LIB-023; LIB-01~09의 목록·메모·순서·개인 강조·이력·Undo | 다운로드 파일/manifest는 media, 원문은 content |
| community | COM-001~022; COM-01~10의 관계·박수·토론·신고 | 실제 발송/알림 정의는 영역5. Publication 운영 권한 신설 없음 |
| catalog/discovery | DIS-001~013, 기존 CAT-01~07의 조회와 CAT-05 배치 확장 | 프로필은 account, 글은 content, 회원 표시 이력은 membership |
| sharing | SHR-001~003, SHR-01 grant·주소 해석 | 혜택 검증 port는 membership. OS 공유/캡처/앨범은 기기 |

기능 원본은 [요구사항](../REQUIREMENTS.md), [기능 명세](../FUNCTIONAL_SPEC.md)의 LIBRARY/SOCIAL/DISCOVERY/SHARING/READING이다. [데이터 관계](../DATA_MODEL.md), [API 윤곽](../API_OUTLINE.md), [공통 기준](../DB_API_FOUNDATION.md), [계정](ACCOUNT.md), [콘텐츠](CONTENT_ASSETS.md)를 구체화한다. API 수에 맞춰 테이블을 만들지 않는다. 새 LIB-023은 현재 FE의 scope 종료·늦은 Undo 차단을 서버로 연결하는 기술 계약이다.

기존 결정: 모든 회원의 작성·발행, Reading list 고정 private, 일반 목록 생성 기본 public, 목록 전체 삭제/History 삭제에는 Undo 없음, 댓글 삭제 자리의 **작성자 표시 유지**, 차단은 개인 관계이며 타인 데이터 삭제가 아니다. public/Unlisted 직접 읽기·memberOnly 표시를 유지하고 새 paywall/무료 횟수/AI/RSS 정책을 추가하지 않는다. 보관 Medium에 없는 실패/취소 분기는 현재 FE와 이미 확정한 명세를 근거로 한다.

<a id="protocol"></a>

## 2. 공통 계약

[ACCOUNT 저장 규칙](ACCOUNT.md#write-protocol)의 UUID v4, 안전 정수 version, UTC 밀리초, 검증 JWT→AppUser, canonical SHA-256 fingerprint와 오류 객체를 재사용한다. SQL은 snake_case, JSON은 camelCase. 모든 요청의 알 수 없는 필드·중복 key·단독 surrogate·U+0000은400이다. 요청의 actor/owner/author를 권한으로 사용하지 않는다. 토큰을 보낸 공개 조회의 인증 실패는401이며 guest로 낮추지 않는다.

쓰기의 `operationId`는 최초 전송에 고정한다. fingerprint는 actor·명령 종류·정규 대상/경로·행동·정규화 입력·기대 version·scope를 포함한다. 동일 ID/다른 지문409, 같은 성공 명령은 재실행 없이 결과 참조를 조회한다. **현재 권한은 current 데이터 공개에 다시 적용**한다. 권한이 철회된 과거 성공은 완료 사실과 ID/버전만 확인하고 current.status=unavailable로 반환한다. 옛 성공의 body/메모/신고 내용을 다시 공개하지 않는다.

형식·인증·receipt 주체 검사→기존 결과 확인→잠금→receipt 재확인→새 요청의 현재 권한/CAS/불변식→원본+receipt 원자 확정 순이다. 실패 rollback에는 완료 receipt가 없다. 결과 불명은 같은 요청으로 확인하고 반대 의도는 먼저 확정 결과를 해소한다. FE는 첫 편집의 기준값을 유지하며 최신 version만 붙여 오래된 내용을 덮지 않는다. 서로 다른 기기의 충돌409은 입력 보존·재조회·재확정한다.

GET/조회 POST는 DB를 변경하지 않는다. Reading list는 ACC-002와 같은 초기화 transaction의 library.ensureReadingList 포트에서 생성한다. 이전 초기화 계정의 누락은 명시적 bootstrap 재호출로 보충한다. 없는 기본 목록을 GET이 쓰거나 전 계정에 같은 PK를 쓰지 않는다. Discussion 무행 조회는 id=null/state=open/version=0이며 최초 변경은 대상 잠금 아래 한 번 생성한다.

일반 요청64KiB, reorder 요청2MiB, 메모는 NFC 후 UTF-8 32KiB, 응답1MiB를 초기 기술 보호값으로 제안한다. 제품의 메모280자 제한으로 표현하지 않는다. 큰 reorder는413과 입력 보존이며 누락 항목을 버려 성공시키지 않는다. 각 API는 본문/배열/문자 길이와 별도로 이 한도를 적용한다. 한계값의 실제 기기·부하 측정은 LC-E01이다.

401 재인증,400 입력수정,403 행동권한,404 존재은닉,409 충돌/상태변화,413 크기,429 Retry-After,503 같은 명령 확인을 구분한다. 자동 재시도 예산은 CONTENT_ASSETS §2.2를 따르며 추가 계층에서 곱하지 않는다. 공개 조회도 개인 필터 때문에 `Cache-Control: private,no-store`가 기본이다.

<a id="access"></a>

## 3. 현재 접근·소유권

| 진입/행동 | 현재 판정 |
| --- | --- |
| 일반 본문·저장 글·Stories 검색·History 원문 열기 | viewer가 해당 writer를 차단했으면 불가. mute/hiddenStory를 직접 접근 금지로 확대하지 않음 |
| 홈·토픽 글·본문 관련 글 | public만; viewer의 writer Block, writer/Publication Mute, 해당 HiddenStory 제외 |
| People·Lists 검색 | 현재 writer Block/목록 owner Block, private/삭제 제외. Publication 검색을 개인 writer Block으로 전역 금지하지 않음 |
| 공개 writer 소개/About | Block 이후에도 공개 소개 조회 허용; Stories/Lists는 별도 거절 |
| 목록 항목 조회 | 내 Library(view=library)는 소유자의 저장 구성과 현재 직접 읽기 권한을 사용한다. 공개 목록(view=public)은 Unlisted 카드를 해당 글 저자에게만 표시한다. guest/다른 독자의 단순 목록 URL이 Unlisted 발견 경로가 되지 않는다. 원문 직접 링크 읽기 허용과 구분한다 |
| 내 Highlight | 저장 당시 인용/제목/작가명 읽기·본인 삭제 허용. 새 저장/원문 열기는 현재 접근 검사 |
| 내 History | 차단/미가용 글은 ID/방문 시각+unavailable만. 제목·사진·작가 상세는 반환하지 않음; 본인 삭제 허용 |
| 목록 | 소유자 private 읽기/관리; 방문자 public 읽기. Publication 목록은 카탈로그 읽기만, 현재 AppUser에 Publication 관리권 자동 부여 금지 |
| 팔로우/이메일 | 본인 writer 금지. 차단된 작가의 새 Follow/이메일 변경 거절, 기존 Unfollow 허용. unfollow와 email=false 원자 확정 |
| 응답 읽기 | individual hidden 및 그 하위 제외. viewer=discussion owner일 때만 그 viewer가 차단한 작성자와 하위 제외. 타 독자에게 owner Block 전파 금지 |
| 응답 쓰기 | 상위 대상·직접 작성자에 대한 행위자 Block 검사. 답글은 직접 부모 비삭제/비숨김·같은 토론, hidden 조상 제외. 소유자 작성이면 조상 writer Block도 검사. 삭제된 조상 아래 정상 자식에 답글 허용 |
| 응답 delete/react | 전체 discussion closed/hidden만으로 일괄 금지하지 않음. 상위 접근·행위자별 Block·개별 대상 비삭제/비숨김·작성자 권한으로 판정. 읽기 목록에 안 보인다고 이 두 명령의 권한을 일괄 변경하지 않음 |
| 응답 관리 | 대상 Story의 author 또는 개인 List owner. 개별 숨김/해제는 owner Block과 별개로 허용. Publication 소유 List 관리 주체는 현 범위에 없어 canManage=false |

각 query는 필터 후 정렬·count·page를 적용한다. 개인 설정 원본 조회 장애를 빈 설정으로 바꿔 콘텐츠를 노출하지 않는다. 표시 canX는 편의이며 쓰기에서 다시 검사한다. 이미 전송된 화면을 원격으로 회수할 수 있다는 보장은 하지 않는다. focus/액션 직전 재조회·403/404 시 캐시 제거, 다른 계정 캐시 격리와 서버 현재 검사를 함께 적용한다.

<a id="transactions"></a>

## 4. 원자성·동시성

Application transaction과 모듈 public port를 사용한다. 기존 account/content 잠금 순서를 확장하여 **행위자 AppUser FOR NO KEY UPDATE → library scope(해당 시) → StoryList(해당 시) → catalog 대상 → discussion → response/관계/개인 집합 → receipt** 순으로 잡는다. 같은 단계 다수는 UUID 오름차순. PK를 바꾸지 않는 scope/list/catalog/discussion/response도 FOR NO KEY UPDATE로 직렬화하고 FK KEY SHARE와의 불필요한 충돌을 줄인다. 계정 profile/온보딩과 함께 동작할 때는 기존 소유 aggregate를 actor 다음에 먼저 잠그고 이 영역의 scope→list→catalog→discussion→relation 순서에 합류한다. 참조 대상의 AppUser까지 배타 잠그지 않는다. 신고+block도 신고자의 AppUser만 잠그고 대상 작성자 FK의 KEY SHARE와 충돌을 만들지 않는다. targetID가 response이면 잠금 전 읽기로 부모를 찾되 잠근 뒤 불변 부모/대상 일치를 재검사한다. 현재 scope 종료 처리도 actor→scope 순이다.

이 영역 명령과 Block/Follow/멤버십 자격 반영은 같은 actor 잠금에 참여한다. list private/delete와 방문자의 clap/response/save는 같은 list 잠금을 공유한다. 응답 create/edit/delete/react/hide/discussion state는 상위 list(있는 경우)→discussion으로 직렬화한다. 목록 삭제는 response 테이블의 값을 바꾸지 않으므로 discussion을 역순으로 기다리지 않는다. 읽기는 한 SQL 또는 짧은 REPEATABLE READ snapshot, 쓰기는 READ COMMITTED+위 잠금/unique/CAS다. FK 암묵 잠금·deadlock 재시도 실행은 LC-E01에 남는다.

| 변경 | 같이 확정되는 효과 |
| --- | --- |
| 목록 메타/공개/삭제 | metadataVersion+전체 version. private 전환마다 publicEpoch 증가; delete는 terminal+항목/메모/Undo payload 제거·SavedList 효력 종료. 원문 보존 |
| 항목 add/remove/restore/order/note | list 잠금, membership incarnation·메모·순서·목록 version. add/remove/restore/order는 compositionVersion 증가. note는 itemVersion와 전체 version만 증가 |
| Save to 여러 목록 | 변경한 목록별 명령, 성공분 보존. 새로 생성한 목록은 시트 취소로 삭제하지 않음 |
| Follow/email | 동일 관계 version·active/email, follower 집계는 관계 원본 query |
| clap | actor 기여0..50+version+receipt. 합계는 snapshot SUM, 중복 aggregate 원본 없음 |
| response | parent/quote/권한 검증과 원본/quote/receipt. 삭제는 body=null·quote 제거·reaction 효력 제거, 자식/author 보존 |
| report+block | report unique 명령+당시 blockedWriterId+선택 Block version 하나의 transaction. replay는 후일 Unblock을 취소하지 않음 |
| history | clearGeneration·storyBoundary·활성 최신 방문·집합 version·receipt. 통계/북마크와 독립 |
| friend grant | 현재 접근·memberOnly·author/Friend 자격 검증+grant/발급명령. 공급자 네트워크 호출 없음 |

알림 event는 기존 INT-01 인계다. 수신자/발송 조건은 영역5에서 정한다. 이번에는 outbox 전체 컬럼이나 임의 ‘모든 행동 알림’을 추가하지 않는다. 확정 eventId/actor/target/명령 결과만 내부 port로 넘기며 원문을 일반 로그에 남기지 않는다. 직접 DB 확정과 외부 push/mail 성공을 같은 것으로 표시하지 않는다.

<a id="undo"></a>

## 5. 제거 Undo·삭제 경계·수명

목록 항목은 활성 행의 UUID incarnation과 목록 compositionVersion을 함께 검사한다. 삭제한 항목을 메모 저장으로 재생성하지 않는다. remove는 원래 note·previous/next story ID·index와 제거 명령의 적용 전체 version을 DB-LIB-04에 기록한다. 다른 항목의 이동/추가는 Undo를 무조건 무효화하지 않는다. 동일 pair의 재추가/별도 소속 명령은 기존 제거를 invalidated로 바꾸고 payload를 지운다. restore는 active receipt·같은 actor/Auth session_id/scope·현재 목록 접근과 Story 접근을 검사하고 새 incarnation으로 한 번 삽입한다. 위치는 남은 next 앞→prev 뒤→min(oldIndex,length)다. 이미 restored면 재삽입 없고, 새 add가 먼저면409 UNDO_INVALIDATED이며 새 메모를 덮지 않는다.

FE `setScope`는 단순 화면 이동이 아니라 인증/해당 store 작업 수명 교체다. 서버의 `library_undo_scope`는 이 수명을 연결한다. LIB-023 active 확정 후에만 Undo 가능한 제거를 제출한다. ordinary SaveTo 해제에는 scopeId=null로 Undo payload를 만들지 않는다. 종료는 ended 종결이며 같은 ID 재활성화 금지. 앱의 정상 scope 교체/로그아웃에서 end를 전송하고 결과 불명은 같은 명령으로 확인한다. 새 Auth session은 옛 scope를 사용할 수 없다. 단순 상세 뒤로가기로 현재 인증 수명을 끝내지 않는다. 프로세스 종료로 end 전달이 안 된 경우 복구되는 UI Undo는 없지만, 서버는 임의 시간으로 다른 활성 세션의 근거를 지우지 않는다.

**방치 scope 정리:** 계정 소유의 읽기 전용 adapter가 `auth.sessions.id=session_id AND user_id=검증 sub`의 존재를 확인한다. 공급자 관리 schema를 이 영역 repository가 직접 변경하거나 앱 외부로 노출하지 않는다. 조회 성공으로 최종 폐기(행 부재)를 확인한 때만 scope를 ended로 전이하고 snapshot을 제거한다. 공급자 확인 불가면 보류한다. session_id는 식별 값이지 refresh token이나 영구 권한이 아니다. 이미 발급된 JWT의 로그아웃 후 유효 기간 한계는 ACCOUNT와 동일하다. 토큰 검증만으로 즉시 공급자 revoke를 확인했다고 하지 않는다. Auth는 기본 무기한 세션이므로 오래됐다는 이유로 끝내지 않는다. 존재하지만 timebox 등 만료 판정이 불분명하면 정리하지 않는다. 구현은 scope 생성 때 actor/sub/session 결속, 명시 종료 우선, 주기적 계정 adapter 확인(초기 배치100·5분 간격 기술값)을 사용하고 오류는 다음 회차에 재조회한다. 공급자 세션 row의 app_user 연관 정보는 account port가 제공하며 FK는 두지 않는다. 실제 읽기 권한과 종료 조회/스케줄 동작은 LC-E02; 의도적 사용자 TTL을 신설하지 않는다.

| 자료 | 보존·정리 기준 | 과거 요청 안전성 |
| --- | --- | --- |
| 일반 목록 삭제 | 최소 list ID/owner/kind/version/deletedAt/publicEpoch만 남기고 이름·설명 null, 활성 항목/notes 제거. discussion/신고 참조는 유지하되 비공개 | ID 재사용·undelete 없음. tombstone/receipt는 AppUser 또는 Publication 신원 수명 |
| ListItemRemoval | active scope·현재 제거 동안만 note/위치 snapshot. 소비·무효화·scope 종료·목록 삭제 시 즉시 payload null | 최소 ID/actor/list/story/incarnation/상태/명령은 소유 신원 수명. 옛 remove/restore 재실행 없음 |
| Follow/Mute/Block/HiddenStory/SavedList/clap/react | inactive/0 최소 version 행 유지. 해제된 원본을 화면 활성 집합에서 제외 | 삭제→재생성 v0 방지, 옛 CAS 거절. 사진30일 임대 미적용 |
| 개인 Highlight | 사용자 제거 시 quote/title/author snapshot 삭제, SYS receipt만 최소 ID/적용버전 유지 | 새 저장은 새 UUID. 미도착 옛 create는 expectedCollectionVersion으로 거절 |
| ReadingHistory | 삭제 시 방문 행 제거. clear 세대/글별 최소 경계·명령만 유지 | 제목/인용/전 방문 로그 보존 아님. 옛 visit·delete·clear가 새 방문을 변경하지 않음 |
| 삭제 response | body/quote 제거, 반응 행은 inactive·최소 version으로 정리, author/parent/ID 자리 유지 | 자식/신고/알림 참조 보존; 삭제 parent 부활 없음 |
| Report | 접수 원본과 명령/fingerprint/당시 차단 결과는 처리 책임 접근만. 현재 UI에 운영 종결/삭제 workflow가 없어 자동 시각 purge 없음 | 법정 보존 기간을 임의 결정하지 않음. 운영 처리·개인정보 보존 검토는 LC-H03; DB 상세 완료를 출시 정책 완료로 확대하지 않음 |
| SYS receipt·scope 종료 표식 | 최소 식별/지문/버전/결과 참조, 신원 수명. 원문 응답·token 저장 없음 | 시간 경과로 operationId를 신규로 만들지 않음. 실제 계정 영구 폐기는 별도 설계 |

기본 Reading list의 저장 이름은 고정된 식별용 표시값이고, 언어별 UI 라벨은 기기에서 매핑한다. 두 예약 이름의 비교는 FE처럼 locale 독립 Unicode 소문자이며 full case folding을 사용하지 않는다.

이 수명은 업무 기술 기본안이다. CA-T01 파일 bytes 만료·CA-P02 외부 사용 event 재시도 기간을 목록/신고/개인 이력에 복사하지 않는다. report 원문을 영구 보존해야 한다는 제품 결정을 내린 것은 아니며 운영 종결 기준 수립 전 임의 purge를 하지 않는 한계를 명시한다.

<a id="history"></a>

## 6. 개인 강조·방문·본문 버전

Passage는 [불변 선택 표현](CONTENT_ASSETS.md#document)의 storyId/contentVersion/start/end/text와 동일하다. NFC/trim을 구절에 다시 적용하지 않는다. start/end는 UTF-16, surrogate 중간·비선택 block 교차·타 Story revision·정책 글 선택은400/409로 거절한다. Highlight의 제목·작가 snapshot은 서버 읽기 포트에서 만들며 현재 공개 프로필 수정으로 바꾸지 않는다. 삭제/재저장에는 collectionVersion과 새 UUID를 사용한다. 같은 활성 범위의 새 저장은 기존 시각/내용을 유지한다.

LIB-019의 `contextStoryId` 조회는 활성 본문 방문 직전에 현재 읽기 권한과 clearGeneration·storyBoundaryVersion을 읽어 **서명 visitContext**를 반환한다. GET 부작용 없음. payload=actor/Auth session_id/storyId/clearGeneration/storyBoundaryVersion/serverObservedAt/nonce; HMAC-SHA256 전용 키와 `visit-v1` 용도 구분. 클라이언트 시각을 정렬 원본으로 받지 않는다. token은 방문 명령의 고정 입력이며 로그에 제외한다. 재시도용으로만 보관하고 과거 방문의 재시도에서 token을 새로 발급받아 삭제 경계를 우회하지 않는다.

LIB-020은 이 서명과 세대를 검사하고 방문 operation을 한 번 확정한다. DB visitedAt은 서명된 serverObservedAt, 서로 다른 글의 동일 시각은 storyId ASC를 안정 순서로 사용한다. 개별 delete는 storyBoundaryVersion을 증가시켜 미도착 token도 무효화한다. clear는 actor 잠금 아래 clearGeneration+1/모든 활성 행 삭제로 선형화한다. clear보다 먼저 확정된 방문은 삭제되고, 이전 세대 token의 늦은 도착은409 HISTORY_BOUNDARY_CHANGED다. 삭제 후 실제 새 진입만 새 token/operation을 만든다. 병렬 새 방문이 먼저 확정되어 경계가 달라진 경우 옛 방문은 덮지 않고 재조회한다. ‘실제 활성 화면’은 기기 신호이며 서버가 사람의 완독을 증명하지 않는다. Stats 인정과 별개다.

<a id="queries"></a>

## 7. 조회·검색·페이지·표시 자료

limit 기본20/최대100, cursor≤2048 ASCII; 타입/필터/actor/정렬버전/마지막키/관련 snapshot fingerprint에 결속한 서명 opaque cursor. nullable nextCursor=null이 끝이다. 검색·관계·순서 결과가 페이지 중 바뀌면409 COLLECTION_CHANGED로 첫 페이지부터 재조회한다. 같은 snapshot 전체를 받은 경우에만 reorder를 허용한다. 서버는 물리 MVCC transaction을 모바일 페이지 사이에 계속 열어 두지 않는다.

fingerprint는 해당 query가 사용하는 원본 ID/정렬키/version/현재 접근 조건/관련 표시 원본을 한 snapshot에서 canonical 정렬 후 SHA-256으로 계산한다. 빈 집합에도 세대/부모 version이 들어간다. 따라서 권한 철회·집합 추가/삭제·이름/정렬 변경을 감지한다. 초기 재현 데이터 규모에서는 전체 후보 digest를 허용하며 별도 영속 검색/집계 원본은 추가하지 않는다. 큰 데이터에서 측정 후 query revision/색인으로 교체할 때도 현재 권한 검사와 순서 계약을 유지한다. snapshot 변경 감지는 요청 시작 시점 기준이며 이미 전달한 bytes 회수 보장이 아니다.

| 조회 | 정렬·필터 기준 |
| --- | --- |
| 내 목록 | Reading list 먼저, 일반 생성시각 ASC→id ASC. FE Map 삽입 순서 대응, updatedAt은 표시용이며 편집했다고 위로 이동시키지 않음 |
| 목록 항목 | position ASC→storyId ASC. owner는 unavailable 항목도 ID/position으로 받아 제거/전체 reorder 가능, 카드/메모는 접근 가능한 정보만 구분. 방문자는 원문 불가 카드 비노출 |
| Saved lists | 현재 publicEpoch와 저장 epoch가 일치하는 active만, savedAt ASC→listId ASC; Block은 조회만 제외 |
| Highlight/History | createdAt DESC→id ASC / visitedAt DESC→storyId ASC |
| Following/Muted | Following 표시명 고정 ICU en sort key→typed key; Muted 카탈로그 순서. 관리 목록에 추천용 제외를 다시 적용하지 않음 |
| 댓글 | Relevant 본인 root 우선→relevance DESC→createdAt DESC→id ASC; Recent/직접 답글 createdAt DESC→id ASC. 신규 response relevance=0(현재 FE), 보관 수치는 import 표시 순위이며 새 ML 계산 아님 |
| 검색 | NFC→trim→연속 ECMAScript 공백 한 칸→소문자, 모든 단어 contains. 원시 q≤100 UTF-16. Stories는 written 우선→보관 catalog 순서. 상세 검색 필드는 DIS-003에 고정 |
| 홈/추천/관련 | CAT-05 문맥별 명시 배치 순서. ForYou·Featured·온보딩·refine·Explore·본문 related를 같은 배열로 합치지 않음. 운영 자동 선정 모델은 도입하지 않음 |
| 공개 신원 | pinned 먼저(현재 public 접근만), written publishedAt DESC NULLS LAST→id, 보관 catalog 순서. Unlisted 목록은 writer 본인만 |

count는 page 이전 같은 권한 집합의 실제 관계 수다. `referenceDisplay`의 캡처된 축약 숫자·미수록 responseCount는 별도 표시 메타데이터이며 사용자/응답 행으로 생성하지 않는다. 검색 Stories에 reference가 섞이면 total은 실제 수를 계산하되 `showTotal=false`. 실패/미완료를0으로 반환하지 않는다. 신규 댓글은 실제 root count에 추가하며 referenceMissingRootCount와 분리한다. 원본에 없는 Followers 실체를 seed하지 않는다. Publication following은 현재 원본 관계가 없어 빈 결과이고 사용자 acting-as-Publication 명령을 추가하지 않는다.

<a id="sharing"></a>

## 8. 공유·Friend Link·기기 경계

일반 주소는 운영 설정의 HTTPS origin+typed route(UUID)에서 파생한다. article/written→`/article/{storyId}`, writer/publication/topic/list는 해당 경로. 구절 fragment는 `#cv=<contentVersion>&start=<n>&end=<n>`를 percent encode하며 quote 원문은 URL에 싣지 않는다. body에 URL 전체를 받는 resolve는 allowlist origin·scheme·port·경로·query 중복/알 수 없는 key를 검사한다. fragment도 FE가 body로 전달해야 서버 검증 가능하다. 임의 외부 fetch/redirect 없음. `.invalid`는 예시뿐이고 실제 origin 미설정은503 SHARE_ORIGIN_NOT_CONFIGURED다.

Friend Link는 SHR-01에 발급 actor/story/operation/fingerprint/issuedAt/자격 근거 종류/키버전/발급 origin을 고정한다. token=`fl1.<keyId>.<grantUUID>.<base64url(HMAC-SHA256(key, 'friend-link-v1\n'+grantUUID+'\n'+storyUUID))>`로 재구성한다. digest는 검증 보조이고 URL 복구 수단은 고정 payload+보호된 키다. token 원문을 receipt·일반 로그에 저장하지 않는다. 키는 용도별 분리한 최소32 random bytes이며 전체256bit MAC·constant-time 비교를 사용한다. keyId는 ASCII 영숫자/underscore/hyphen 1..64자로 제한한다. 전용키는 DB 밖 보호 설정, retired key는 기존 grant 검증/재응답에만 보존한다. 키 분실/침해는503 또는 운영 사고 대응이며 무검증 token으로 fallback하지 않는다. 링크 보유는 해당 글 맥락만 제공한다.

발급 시 memberOnly이고 **본인 저자 또는 검증 Friend**여야 한다. Member인 타인/Free 타인은403 FRIEND_LINK_NOT_ALLOWED, 일반 공개 글은409 USE_GENERAL_LINK. replay는 새 grant를 만들거나 현재 발급 자격을 재실행하지 않고 원래 grant를 찾되 URL 제공 전에 현재 대상 접근을 확인한다. 발급자의 이후 tier 변화로 자동 만료하는 정책·사용 횟수·회수 UI는 자료에 없어 넣지 않는다. 현재 memberOnly는 추가 paywall이 아니므로 grant 유무로 기존 일반 읽기 경로를 막지 않는다. resolver와 CNT-001/002는 매번 current 접근/대상/grant를 확인한다. token keyId=grant.key_id와 token_digest까지 대조하며 invalid/타 글 token은404 SHARE_TARGET_UNAVAILABLE이며 grant가 Block/private를 우회하지 않는다.

ShareCard는 제목·부제/인용·작성자·프로필 사진·배경만 사용하고 **본문 사진은 포함하지 않는다**. 프로필 사진은 ACC/AST의 public profile 문맥과 capture 가능 출처만 사용하며 실패 시 현재 이니셜 fallback. 색상·ready·캡처파일은 기기 상태, 서버 파일 업로드/저장 테이블 없음. Share via는 title/text/url, Save image는 native 앨범 또는 Web 다운로드 전달이다. cancel/권한거부/준비실패는 성공 안내 금지, temp release는 사용자 앨범 파일 삭제가 아니다. CA-P03의 Unsplash 영속 오프라인 확인을 이 카드의 선행조건으로 만들지 않는다. 본문 사진을 나중에 카드에 넣는다면 기존 검토를 다시 연다.

<a id="decisions"></a>

## 9. 기술 선택·대안·영향

| ID | 이번 선택과 이유 | 대안·영향 |
| --- | --- | --- |
| LC-D01 | typed nullable FK+kind/XOR, 부모 same-discussion 복합 FK | 범용 targetId만 두면 DB 무결성 약화. 종류별 중복 테이블은 조회/변경 비용 증가 |
| LC-D02 | list publicEpoch로 SavedList 영구 효력 종료 | 전 saver를 전환 transaction에서 UPDATE하는 대안보다 잠금/행 수 감소. 모든 saved query에 epoch 검사 필수 |
| LC-D03 | 목록 저장/메타/구성·항목 version 분리와 incarnation | 전체 list JSON 한 version은 메모·소속 충돌 과다. 순서/구성은 같은 aggregate에서 검사 |
| LC-D04 | DB 제거 receipt+scope 종결 API/표 | 클라이언트 snapshot은 변조 가능, 임의30초 TTL은 현재 동작을 바꿈. 신규20번째 영역 테이블·61번째 HTTP 계약 필요 |
| LC-D05 | 강조 집합 CAS·서명 방문 context·삭제 경계 | receipt만으로 미도착 옛 명령 방지 불가. 클라이언트 시간 신뢰 대신 서버 관측 시각 사용, 활성 진입 adapter 추가 필요 |
| LC-D06 | 실제 반응/관계의 SQL 집계와 reference 표시 분리 | 중복 count 원본보다 단순. 큰 규모는 측정 후 집계 도입; fixture 계정을 만들지 않음 |
| LC-D07 | snapshot digest 기반 cursor와 명시 배치 | offset/무기한 snapshot보다 변경 감지 명확. 전체 후보 digest 비용은 실행 검증 필요 |
| LC-D08 | grant+고정 HMAC URL 재구성 | digest만은 유실 URL 복구 불가. 암호화 random token 저장 대안보다 저장 민감값 감소, 키 유지/복구 필요 |
| LC-D09 | 삭제 자리·명령 최소 표식은 업무 신원 수명 | 임의 TTL 뒤 ID 재사용/옛 명령 재실행 방지. 원문 보존/법정 보존은 별개 |

<a id="evidence"></a>

## 10. 근거·공식 자료·한계

추가 대조에서 Explore의 미등록 토픽 라벨/부분 Staff Pick은 기존 배포 UI 자료로 남기고, 홈/토픽 미배치 신규 글을 자동 편성하지 않도록 수정했다. 공개 신원 avatar/가입월 label, 목록의 capturedStoryCount·baseline 표시, 글 반응 표시의 저장 원천도 기존 JSON과 목록 원본에 한정했다. 실제 회원 자격/집계와 구분하며 CA-E02 import 검증을 건너뛰지 않는다.

현재 FE 정적 대조: bookmarks의 createUserListStore/listEditing.test/validateListName/SaveToListSheet, public-lists store/tests, highlights source/tests/selectionDocument, reading-history source/Deletion.test, community relationship source/ConnectionsScreen, moderation types/articleModeration, reactions source, responses source/responseVisibility/responseRows/ResponseModeration.test, search/catalogSearch, RefineRecommendationsScreen, sharing types/ShareSheet/ShareCard. 구체 기능별 연결은 체크리스트와 API의 FE 경로를 따른다. 테스트 본문은 현재 동작의 근거로 읽었으며 이번 문서 작업에서 FE 테스트를 실행했다고 표시하지 않는다.

보관 medium: Library/Create/List detail의 note/reorder/remove/private/delete, Explore/Search/Topic/curation, Refine/filters/history/clear, Story detail의 Author/follow/unfollow/connections/mute/block/report, Responses/create/edit/delete/reply/sort/policy, highlight/quote response/claps/share/image ANALYSIS의 단계표·관찰·미수록 분기를 대조했다. 캡처의 Follow email On을 새 가입 기본값으로 일반화하지 않고 FE의 off를 유지한다. 이번 PNG 시각 대조·Gummble 재조회는 하지 않았으며 UI 픽셀 검토 완료로 세지 않는다.

| 대조 주제 | FE 본문/테스트 근거 | 보관 흐름 근거 | 적용 내용 |
| --- | --- | --- | --- |
| 목록 이름·메모·순서·제거/Undo | [listEditing.test.ts](<../../../FE/src/features/bookmarks/listEditing.test.ts>) | [ANALYSIS](<../../../medium/flows/Library/List detail/Removing a story/ANALYSIS.md>) | incarnation·순서 이웃·새 추가 우선·scope 종료·기본 Reading list 보호 |
| 공개/비공개·타인 저장 | [PublicListScreen.tsx](<../../../FE/src/features/public-lists/PublicListScreen.tsx>) | [ANALYSIS](<../../../medium/flows/Library/List detail/Making a list private/ANALYSIS.md>) | publicEpoch와 재공개 미복원·원문/Unlisted 목록 경로 차이 |
| 개인 구절·본문 버전 | [createHighlightStore.test.ts](<../../../FE/src/features/highlights/createHighlightStore.test.ts>) | [ANALYSIS](<../../../medium/flows/Home/Story detail/Highlighting a phrase/ANALYSIS.md>) | 불변 revision/UTF16·저장 snapshot·현재 원문 권한 |
| 읽기 기록 삭제 | [ReadingHistoryDeletion.test.ts](<../../../FE/src/features/reading-history/ReadingHistoryDeletion.test.ts>) | [ANALYSIS](<../../../medium/flows/Home/Refine recommendations/Reading history/Clearing history/ANALYSIS.md>) | clear/글별 경계·늦은 방문·Undo 없음 |
| 토론·삭제·관리 | [ResponseModeration.test.ts](<../../../FE/src/features/responses/ResponseModeration.test.ts>) | [ANALYSIS](<../../../medium/flows/Home/Story detail/Responses/Commenting a story/Deleting a response/ANALYSIS.md>) | 작성자 자리·같은 discussion 부모·owner Block·직접 자식 표시 |
| 추천/숨김 | [createRecommendationStore.test.ts](<../../../FE/src/features/recommendations/createRecommendationStore.test.ts>) | [ANALYSIS](<../../../medium/flows/Home/Refine recommendations/Filtering suggestions/ANALYSIS.md>) | 필터·새 숨김과 옛 Undo·확정 데이터 유지 |
| Explore/검색 | [SearchScreen.tsx](<../../../FE/src/features/search/SearchScreen.tsx>) | [ANALYSIS](<../../../medium/flows/Explore/Searching Medium/ANALYSIS.md>) | 종류/검색어/칩 fallback·fixture8 비정책·현재 배치 |
| 공유·기기 | [ShareSheet.test.tsx](<../../../FE/src/features/sharing/ShareSheet.test.tsx>) | [ANALYSIS](<../../../medium/flows/Home/Story detail/Sharing a story/Downloading an image/ANALYSIS.md>) | 카드 본문사진 제외·저장/OS 취소·서버 주소와 기기 효과 분리 |

공식 문서 확인일 **2026-12-04**. 다음은 기술 제약 확인이며 실제 프로젝트 버전/설정/접속 검증이 아니다.

| 출처 | 확인·적용 범위 |
| --- | --- |
| [PostgreSQL 제약](https://www.postgresql.org/docs/current/ddl-constraints.html) | FK/unique/NULL·다른 행을 참조하는 CHECK의 한계. parent 동일 토론은 복합 FK, cross-row 소유권은 transaction 검증 |
| [PostgreSQL 행 잠금](https://www.postgresql.org/docs/current/explicit-locking.html) | NO KEY UPDATE와 KEY SHARE의 호환, 잠금 순서·deadlock 재시도 필요 |
| [Supabase sessions](https://supabase.com/docs/guides/auth/sessions) | session_id와 auth.sessions의 대응·기본 무기한·종결 설정과 refresh 시점의 차이. 존재 조회 adapter는 기술 선택이며 실제 권한/정리 시점은 미검증 |
| [RFC 2104](https://www.rfc-editor.org/rfc/rfc2104) | HMAC 구성과 비밀 키 보호 근거. SHA-256/용도 분리/키 수명은 이번 기술 선택이고 실제 암호 구현은 후속 검증 |
| [Supabase JWT claims](https://supabase.com/docs/guides/auth/jwt-fields) | sub/session_id/exp 구분. session_id만으로 세션 현재 유효성을 증명하지 않음 |
| [Apple Universal Links](https://developer.apple.com/documentation/xcode/supporting-universal-links-in-your-app) | 앱과 사이트 연결 설정 필요. 우리 associated domains/AASA 배포와 실제 열림은 미검증 |
| [Android App Links 검증](https://developer.android.com/training/app-links/verify-applinks) | host association·기기 검증 절차. 우리 assetlinks.json/앱 서명 지문/실행 확인 없음 |

<a id="handoff"></a>

## 11. 미해결 분류·인계·실제 검증

| ID·종류 | 남은 일·영향·완료 조건 |
| --- | --- |
| LC-E01 실제 환경 | DDL/FK/partial unique·Unicode 비교·cursor 변경·deadlock·부하. 후속 격리 PG와 API 구현에서 경합/실패 주입 후 확인. 이번 문서 통과는 실행 통과 아님 |
| LC-E02 실제 환경/계정 통합 | JWT 세션 확인·scope end 유실/로그아웃·토큰 갱신·폐기 worker. 계정 P01의 Facebook과 독립이며 auth.sessions 읽기 전용 account adapter의 실제 권한·지연·무행 판정과 배치 종료 처리를 실제 Auth 구성 때 검증 |
| LC-E03 실제 운영 구성 | 실제 HTTPS origin·키 보호/회전/복구·AASA/assetlinks·설치/미설치 fallback. 준비 전 외부 공개 링크 운영 가능으로 표시 금지 |
| LC-H01 영역4 문서 인계 반영 | [현재 자격·공개 표시](MEMBERSHIP_MEDIA.md#entitlement)와 actor 잠금/시각 경계 재대조. MEM-07 version+MEM-03/04/08 원본, 발급자 author 예외·기존 grant 유지. 실제 연동은 MM-E01/02 |
| LC-H02 다음 영역5 | eventId/대상·공개 접근 port, 알림 생성/발송 조건·Stats 인정·대규모 조회/집계. 개인 History 삭제와 통계 삭제 분리 |
| LC-H03 운영 인계 | 신고 처리 종결·민감 원문 보존/삭제와 목록 폐기 후 연결 기록 purge. 현재 명세에 관리자 workflow가 없으므로 자동 제재·법정 기간을 만들지 않음. 출시 전 운영 범위에서 처리 책임/수명 검토 필요 |
| 기존 계정 P01 | 사용자 결정으로 Facebook 전체 제외·종결(N/A). 다시 공급자/사용자 결정 대기로 열지 않음 |
| 기존 CA-P03 | Unsplash 영속 오프라인 공급자 허용 확인. CA-T01/현재 T08·CA-P02 복구 계약은 그대로 유지 |

확인한 범위에서 새 사용자 제품 선택을 필수로 요구하지 않는다. 운영 도메인·상품·키 등 실제 값은 후속 환경 준비 대상이다. 영역4 연결 계약 반영 후 다음은 **알림·발송·통계 영역 DB/API 상세**이며 전체 상세 설계 완료 선언은 하지 않는다.

## 영역5 연결 보완 — 2026-12-04

LC-H02의 내구 사건 전달·수신 연결·현재 접근 검사는 영역5에서 상세화했다. 알림의 실제 발생/선정 정책 NS-U01 및 측정 인정 NS-U02는 조건부이며 모든 소통 행동을 알림/통계로 바꾸지 않는다. [상세](NOTIFICATIONS_STATS.md) · [재검토 기록](../../../TODO/DB_API_DETAIL_CHECKLIST.md#ns-review).
