# 알림·발송·통계 — DB 상세

[영역 기준](../NOTIFICATIONS_STATS.md) · [알림 API](API_NOTIFICATIONS.md) · [발송](DELIVERY.md) · [통계](ANALYTICS.md)

## 공통 표기·무결성

모든 표는 실제 생성 전 명세다. schema `app`, UUID v4, 사건 시각 `timestamptz(3)`, 날짜 `date`, 버전/집계 bigint의 CHECK는0..9007199254740991(저장 version은1 이상), API는 JSON 안전 정수다. `N`=NOT NULL, `Y`=NULL 허용, `—`=자동 기본값 없음. enum은 varchar+CHECK로 두고 알 수 없는 값은 거절한다. 문자열 길이는 codepoint, 비밀/ciphertext의 상한은 byte다. 생성 ID는 application이 발급한다. `now`는 CURRENT_TIMESTAMP 기본값이지만 실제 업무 변경은 ACCOUNT의 잠금 후 단일 처리 시각 규칙을 적용한다.

표의 한글 의미는 후속 COMMENT ON TABLE/COLUMN의 원문이다. SQL COMMENT·DDL은 [내부 순서6 통합본](../../DB_API_INTEGRATION.md)에 작성했다. PostgreSQL 적용·제약·EXPLAIN은 미실행이다. 별도 언급 없는 FK는 UPDATE NO ACTION / DELETE RESTRICT, 식별자 변경/삭제 연쇄 없음이다. 토큰·주소·설치 비밀은 오류/일반 로그/receipt 원문에 복사하지 않는다. 암호문은 key version을 포함한 envelope이며 복호화 권한을 발송 adapter로 제한한다. HMAC 검색 키 회전은 과거 키를 삭제하기 전에 재색인/중복 충돌을 검증한다.

<a id="db-not-01"></a>

## DB-NOT-01 `notification_preference`

notification 소유. REQ-NOTI-002/003·AUTH-006, API-NOT-004/005, INT-03. 정해진17개 필드만 허용하는 원본이며 범용 EAV가 아니다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 선호 소유 AppUser FK이며 복합 PK의 첫 열이다. |
| preference_key | varchar(24) | N | — | API 필드명을 그대로 저장하는17개 허용 키이며 복합 PK의 둘째 열이다. |
| boolean_value | boolean | Y | — | boolean 키의 값이며 선택형 키에서는 NULL이다. |
| choice_value | varchar(8) | Y | — | 선택형 키의 값이며 boolean 키에서는 NULL이다. |
| version | bigint | N | 1 | 해당 필드에만 적용되는 저장 버전이다. |
| updated_at | timestamptz(3) | N | now | 해당 필드의 마지막 승인 변경 시각이다. |

PK(user_id,preference_key). CHECK: digestPush/topStory/editors/featured/applause/saves/emailEnabled/emailDigest/emailWriters/emailSocial은 boolean_value만 non-null; writers/claps/highlights/responses/mentions는 choice_value IN(tailored,all,off)만; digestFrequency/emailFrequency는 IN(daily,weekly,off)만. 잘못된 두 값 동시존재/둘다NULL 금지. 해당 행이 없으면 기본 boolean=true/선택=tailored/빈도=daily 및 version0을 GET으로 합성한다. DB 장애를 가상값으로 대체하지 않는다.

PK가 본인17필드 조회·한 필드 CAS 인덱스다. 새 필드 쓰기는 AppUser 잠금으로 version0 경합을 직렬화하며 원본+SYS01을 같은 TX에 확정한다. 다른 필드 version을 증가시키지 않는다. 이메일 master off/빈도off로 Follow·Digest·OS 상태를 삭제하지 않는다.

<a id="db-not-02"></a>

## DB-NOT-02 `device_registration`

notification 소유. REQ-NOTI-003·AUTH-004/006, NOT006/007/010. 설치 ID가 기기 하드웨어 ID나 계정 ID는 아니다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| installation_id | uuid | N | — | 안전 난수로 생성한 앱 설치 식별자 PK다. |
| proof_digest | bytea | N | — | 설치 비밀32byte의 서버 HMAC32byte 검증값이다. |
| proof_key_version | integer | N | — | 설치 비밀 검증용 서버 키 버전이며 양수다. |
| generation | bigint | N | — | 설치가 영속 증가시키고 서버가 승인한 마지막 명령 세대이며1 이상이다. |
| user_id | uuid | Y | — | 현재 수신 AppUser FK이며 해제/토큰 무효이면 NULL이다. |
| auth_session_id | uuid | Y | — | 현재 수신 연결의 검증 JWT session_id이며 해제 상태에서는 NULL이다. |
| platform | varchar(7) | N | — | ios/android 설치 플랫폼이다. |
| environment | varchar(11) | N | — | development/production 전송 구성의 구분이다. |
| provider | varchar(8) | N | expo | 이번 기술안의 토큰 공급자이며 expo만 허용한다. |
| token_digest | bytea | Y | — | 활성 목적지 토큰의 HMAC32byte 검색값이며 미등록이면 NULL이다. |
| token_ciphertext | bytea | Y | — | 활성 토큰의 암호문으로 최대8192byte이며 미등록이면 NULL이다. |
| token_key_version | integer | Y | — | 토큰 검색/암호화 envelope 버전이며 활성 토큰에서 양수다. |
| permission | varchar(13) | N | — | granted/denied/undetermined/unsupported라는 마지막 OS 관찰값이다. |
| state | varchar(10) | N | unbound | unbound/pending/active/invalid 등록 상태다. |
| version | bigint | N | 1 | 서버 등록 상태 버전이며 client generation과 구별한다. |
| last_observed_at | timestamptz(3) | N | now | 서버가 현재 설치 관찰을 접수한 시각이다. |
| updated_at | timestamptz(3) | N | now | 마지막 등록 전이의 서버 시각이다. |

CHECK: user/session은 함께NULL 또는 함께존재, token3열도 함께NULL/존재. active는 user/session/token이 모두있고 permission=granted. unbound/invalid는 user/session/token=NULL. pending은 아직 발송 가능한 binding이 아니며 새 토큰은 NOT08에만 둔다. 등록 해제/토큰 무효는 암호문을 즉시 제거하고 generation/proof/version은 유지한다. managed auth.sessions에 FK를 만들지 않는다.

UNIQUE(provider,environment,token_digest) WHERE token_digest IS NOT NULL로 같은 목적지의 활성 연결 중복을 막는다. KEY 변경이 동반되는 token confirm은 기존 연결과 새 설치를 정렬 잠금한 뒤 이전 연결을 unbound로 만들고 새 연결만 active로 전환한다. `(user_id,state)` partial active는 발송 수신 설치 조회, `(auth_session_id)` partial user non-null은 폐기 세션 정리에 사용한다. 토큰 무효 결과 적용에도 발송 당시 version/generation/token_digest 일치를 검사한다.

<a id="db-not-03"></a>

## DB-NOT-03 `notification`

notification 소유. REQ-NOTI-001·AUTH-004, NOT001~003·INT-01. 알림 생성과 전달 성공의 원본을 분리한다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 수신자 알림 PK다. |
| recipient_id | uuid | N | — | 수신 AppUser FK다. |
| actor_id | uuid | N | — | 검증된 사건의 행위 AppUser FK이며 수신자와 다를 수 있다. |
| event_id | uuid | N | — | producer의 불변 업무 사건 식별자다. |
| source_task_id | uuid | N | — | 이 알림을 생성한 SYS02 작업 FK다. |
| kind | varchar(10) | N | — | follow/list-story/clap/response/mention 중 표시 종류다. |
| target_kind | varchar(8) | N | — | writer/story/list/response 목적지 종류다. |
| writer_id | uuid | Y | — | writer 목적지의 AppUser FK이며 다른 종류는 NULL이다. |
| story_id | uuid | Y | — | story 또는 response 목적지의 Story FK다. |
| list_id | uuid | Y | — | list 목적지의 StoryList FK이며 다른 종류는 NULL이다. |
| list_owner_id | uuid | Y | — | list 목적지 소유자 식별이며 owner_kind와 함께 의미를 가진다. |
| list_owner_kind | varchar(11) | Y | — | list 목적지의 writer/publication 소유 종류이며 다른 종류는 NULL이다. |
| response_id | uuid | Y | — | response 목적지의 Response FK이며 다른 종류는 NULL이다. |
| occurred_at | timestamptz(3) | N | — | producer가 확인한 사건 발생 시각이다. |
| created_at | timestamptz(3) | N | now | 알림 행이 생성된 서버 처리 시각이다. |
| read_at | timestamptz(3) | Y | — | 최초 읽음 확정 시각이며 미읽음이면 NULL이다. |
| version | bigint | N | 1 | 알림 읽음 원본의 저장 버전이다. |

UNIQUE(recipient_id,event_id). target CHECK: writer면 writer만; story면 story만; list면 list+owner_kind+owner_id만; response면 story+response만 non-null. list owner는 `(list_id,owner_kind,owner_id)`에 대응하는 기존 StoryList 키/소유 컬럼과 transaction에서 일치 검사한다. Publication owner를 AppUser FK로 오인하지 않는다. response는 discussion→Story를 확인하며 목록 response를 story 알림으로 허용하지 않는다. 이는 교차표 CHECK로 가장하지 않고 소유 port+후속 통합 DB검사로 검증한다.

kind/target 허용 matrix는 follow→writer, list-story→list, clap→story/list, response→response, mention→story/response다. **가능한 DTO 조합이며 발생 조건/수신자 결정 아님**. actor는 삭제돼도 원본 FK를 유지하는 기존 account 수명을 따르며 표시에는 현재 권한에 맞춘 마스킹을 적용한다. 제목/댓글 본문/과거 사진/actorName을 원본으로 복제하지 않는다.

인덱스 `(recipient_id,occurred_at DESC,id ASC)`는 알림 페이지, `(recipient_id) WHERE read_at IS NULL`은 전체 미읽음 집계다. 대상별 partial FK 인덱스(writer/story/list/response)는 삭제 영향/정합성 점검용이며 실제 규모에서 비용을 검토한다. read는 NULL→시각 한 번, 원래 read_at 불변, 새 성공 명령 version/NOT07/receipt는 같은 TX다. 알림 삭제 UI/자동 기간 정책을 추가하지 않는다.

<a id="db-not-04"></a>

## DB-NOT-04 `delivery_attempt`

notification 소유. NOTI001~004·NFR003/007, INT-03. 이름은 유지하되 **한 논리 발송 한 행**이며 안전한 전송 재시도는 attempt_count로 추적한다. 시도마다 새 발송 ID를 만들어 중복 방지를 깨지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 논리 발송과 공급자 멱등 키의 기준 PK다. |
| source_task_id | uuid | N | — | SYS02의 검증된 발송 후보 작업 FK다. |
| recipient_id | uuid | N | — | 수신 AppUser FK다. |
| channel | varchar(5) | N | — | push/email 채널이다. |
| destination_key | bytea | N | — | 목적지와 결속 세대의 HMAC32byte이며 중복 발송의 업무 키 일부다. |
| installation_id | uuid | Y | — | push의 NOT02 FK이며 email이면 NULL이다. |
| registration_generation | bigint | Y | — | push 준비 당시 설치 세대이며 email이면 NULL이다. |
| registration_version | bigint | Y | — | push 준비 당시 서버 등록 버전이며 email이면 NULL이다. |
| auth_session_id | uuid | Y | — | push 준비 당시 Auth session_id이며 email이면 NULL이다. |
| destination_ciphertext | bytea | Y | — | 발송 주소/토큰 보호 사본이며 허용 재전송 종료 뒤 제거하는 최대8192byte 암호문이다. |
| payload_ciphertext | bytea | Y | — | 정확한 재전송 payload의 최대65536byte 보호 사본이며 허용 재전송 종료 뒤 NULL이다. |
| payload_hash | bytea | N | — | 공급자에 보내는 정규 payload의 SHA-256 32byte다. |
| policy_version | varchar(64) | N | — | 발송 대상/문구/선호 적용을 결정한 배포 정책 버전이다. |
| provider | varchar(8) | N | — | push=expo 또는 email=resend 공급자다. |
| provider_id | varchar(256) | Y | — | 확인된 ticket/email 식별자이며 응답 유실이면 NULL이다. |
| state | varchar(20) | N | queued | queued/sending/accepted/handedOff/delivered/rejected/suppressed/unknown의 상태다. |
| attempt_count | integer | N | 0 | 실제 공급자 호출 시도 수로0 이상이다. |
| lease_generation | bigint | N | 0 | worker 확보 세대로 늦은 worker 결과를 차단한다. |
| lease_until | timestamptz(3) | Y | — | 실행 소유 만료 시각이며 미확보이면 NULL이다. |
| next_attempt_at | timestamptz(3) | Y | — | 안전한 재시도/결과 조회 예정 시각이며 자동 작업이 없으면 NULL이다. |
| first_attempt_at | timestamptz(3) | Y | — | 최초 외부 호출 전 기록한 시각이며 호출 전이면 NULL이다. |
| last_result_at | timestamptz(3) | Y | — | 마지막 검증 응답 관찰 시각이며 아직 없으면 NULL이다. |
| last_error_code | varchar(64) | Y | — | 안전한 내부 오류 코드이며 원문 주소/토큰을 담지 않는다. |
| created_at | timestamptz(3) | N | now | 논리 발송 생성 시각이다. |
| updated_at | timestamptz(3) | N | now | 마지막 처리 전이 시각이다. |

UNIQUE(source_task_id,channel,destination_key). push의 설치/세대/version/session은 모두 필수, email은 모두NULL. provider/channel 일치 CHECK. payload/주소를 제거해도 hash/ID/최종상태는 유지한다. 새 상태로 덮기 전 lease fence 및 [상태 전이](DELIVERY.md#dispatch)를 검사한다. `(next_attempt_at,id)` partial queued/sending/accepted/unknown는 due 작업, `(provider,provider_id)` partial non-null unique는 결과 매핑, `(recipient_id,created_at)`는 운영 조사 인덱스다. 실제 수신 확인 없는 push를 delivered로 만들지 않는다.

queued 삽입 시 정책·목적지와 전송할 payload/hash를 함께 확정한다. sending claim은 현재 허용 여부를 다시 확인하고 고정 payload를 사용하며, hash 없는 queued 행이나 임시 hash를 저장하지 않는다. 미설정 정책/템플릿이면 NOT04 생성 전 SYS02를 격리한다. 이 순서는 NOT04의 필수 hash/정책 컬럼과 발송 재시도 동일성을 맞추는 기술 보완이며 문구·발송 대상을 새로 정하지 않는다. Digest 전송은 NOT05 issueId를, 활동 알림은 NOT03 notificationId를 참조하는 서로 다른 payload이다. 둘 모두 source_task_id로 추적하며 Digest를 새로운 NOT03 kind로 만들지 않는다. unknown도 재POST 불가가 확정되면 주소/본문 암호문을 지울 수 있고, provider ID/hash/불명 상태의 보존은 별도다. [수명 계약](DELIVERY.md#retention)을 따른다.

<a id="db-not-05"></a>

## DB-NOT-05 `digest_issue`

notification 소유. NOTI004/002, NOT008/009·INT-03. 한 수신자에게 완성해 발행한 묶음이다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 개인 Digest 발행분 PK다. |
| recipient_id | uuid | N | — | 수신 AppUser FK다. |
| source_task_id | uuid | N | — | 확정 편성 작업 SYS02 FK다. |
| issue_date | date | N | — | 편성 정책이 정한 표시 날짜이며 서버 수신일로 대체하지 않는다. |
| published_at | timestamptz(3) | N | — | 완성된 발행분의 발행 시각이다. |
| policy_version | varchar(64) | N | — | 편성·표시 날짜·선정의 적용 정책 버전이다. |
| version | bigint | N | 1 | 불변 발행 구성 버전이며 현재는1이다. |

UNIQUE(recipient_id,source_task_id), 인덱스 `(recipient_id,published_at DESC,id ASC)`로 최신10호. 날짜 unique는 강제하지 않는다. 빈 발행분은 허용하되 `발행 없음`과 구분한다. 모든 entry와 issue 및 선택 발송 작업을 같은 TX에 생성한다. 부분 편성은 issue로 공개하지 않는다. 편성 초안/일정은 SYS02 상태와 digest.schedule의 안정 slot 키에 두며 제품 일정은 NS-U01이다. 구성 버전 변경만으로 같은 slot을 재발행하지 않는다.

<a id="db-not-06"></a>

## DB-NOT-06 `digest_entry`

notification 관계. NOTI004, NOT009. 카드 내용의 원본은 현재 Story다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| issue_id | uuid | N | — | DigestIssue FK이며 복합 PK 첫 열이다. |
| story_id | uuid | N | — | 편성된 Story FK이며 복합 PK 둘째 열이다. |
| position | integer | N | — | 발행분 안의0부터 시작하는 고정 순서다. |

PK(issue_id,story_id), UNIQUE(issue_id,position), position>=0. 인덱스 `(issue_id,position)`는 필터 후 페이지 순서, `(story_id)`는 참조 영향 조회다. issue 원본의 통제된 영구 정리 때만 자식 CASCADE를 허용하며 Story FK는 RESTRICT. 10개 조회/빈도off로 issue를 지우지 않는다. block/mute 현재 필터를 적용하고 Show less는 적용하지 않는다.

<a id="db-not-07"></a>

## DB-NOT-07 `notification_account_state` — 추가

notification 보조. NOTI001, NOT001/003·INT-01. 목록을 안정적으로 읽기 위한 최소 원본 버전이다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 수신 AppUser FK이자 PK다. |
| inbox_version | bigint | N | 1 | 알림 삽입/읽음 변경마다 증가하는 목록 세대다. |
| updated_at | timestamptz(3) | N | now | 마지막 알림 원본 변경 시각이다. |

행이 없으면 version0/알림0을 가상 조회한다. 최초 알림/읽음 쓰기에만 생성하며 AppUser로 경합을 직렬화한다. 미읽음 count는 NOT03 SUM이다. 공개 상태/차단 변경은 과거 알림 행을 삭제하지 않고 현재 표시를 마스킹하므로 여기의 버전 원본을 다른 모듈이 수정하지 않는다.

<a id="db-not-08"></a>

## DB-NOT-08 `device_binding_challenge` — 추가

notification 보조. NOTI003·AUTH004, NOT006/010. 설치 비밀만으로 다른 설치의 토큰을 빼앗지 못하도록 새 토큰의 수신 능력을 확인한다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 일회성 소유 확인 challenge PK다. |
| installation_id | uuid | N | — | 연결하려는 NOT02 FK다. |
| user_id | uuid | N | — | 요청한 현재 AppUser FK다. |
| auth_session_id | uuid | N | — | 요청한 인증 세션이며 확인 시 동일성을 검사한다. |
| generation | bigint | N | — | 요청한 설치 세대이며1 이상이다. |
| token_digest | bytea | N | — | 대상 토큰의 HMAC32byte다. |
| token_ciphertext | bytea | Y | — | 확인 전 대상 토큰 암호문 최대8192byte이며 종결 후 NULL이다. |
| nonce_digest | bytea | N | — | challenge 응답 비밀32byte의 SHA-256 검증값이다. |
| nonce_ciphertext | bytea | Y | — | 동일 challenge 재전송용 비밀의 암호문 최대1024byte이며 종결 후 NULL이다. |
| expires_at | timestamptz(3) | N | — | 생성 후10분의 소유 확인 기술 기한이다. |
| state | varchar(10) | N | pending | pending/confirmed/expired/superseded 종결 상태다. |
| created_at | timestamptz(3) | N | now | challenge 생성 시각이다. |

UNIQUE(installation_id,generation), partial UNIQUE(installation_id) WHERE state=pending. 새 세대는 이전 pending을 superseded로 만들고 보호 사본을 제거한다. `(expires_at) WHERE state=pending`은 기한 정리. SYS02에는 challengeId 참조만 저장하고 발송 adapter가 NOT08의 보호 nonce를 읽어 데이터 메시지의 challengeId/nonce/installationId/generation으로 전송하며 계정/본문/알림 문구 없음. 서버 API는 nonce를 응답하지 않는다. 확정과 이전 활성 토큰 연결 해제·새 active·receipt는 같은 TX다. 기한 경과/알 수 없는 응답은 활성화하지 않는다. 만료가 모든 사진/업무 기록의10분 보존을 뜻하지 않는다.

<a id="db-sys-02"></a>

## DB-SYS-02 `outbox_event` — 조건부에서 채택

공통 persistence, producer/consumer가 업무를 소유한다. NOTI001~004·STATS001/002·NFR003/007, INT01/03/05. 사건 원본을 두 번 소유하지 않고 확정 후 처리할 작업을 내구 저장한다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 소비 작업 PK이며 업무 event_id와 구별한다. |
| producer | varchar(32) | N | — | account/content/library/community/membership/notification/analytics 중 등록된 내부 producer 모듈이다. |
| event_id | uuid | N | — | producer가 원본 commit에 부여한 사건 ID다. |
| consumer | varchar(32) | N | — | notification.create/delivery.prepare/digest.publish/analytics.build/device.challenge/notification.fanout/digest.schedule 중 소비 종류다. |
| scope_id | uuid | N | — | 수신자/작성자/설치 등 소비 단위의 ID이며 consumer가 종류를 판정한다. |
| source_id | uuid | N | — | 검증된 업무 원본 식별자다. |
| source_version | bigint | N | — | 확정 업무 원본 버전이다. |
| occurred_at | timestamptz(3) | N | — | 원본 사건의 발생 시각이다. |
| payload | jsonb | Y | — | 허용 schema의 최소 내부 전달값이며 종결 후 제거할 수 있다. |
| payload_hash | bytea | N | — | 변하지 않는 전달값 SHA-256 32byte다. |
| state | varchar(12) | N | pending | pending/processing/done/suppressed/quarantined 상태다. |
| generation | bigint | N | 0 | worker claim 세대로0 이상이다. |
| lease_until | timestamptz(3) | Y | — | worker 소유 기한이며 미확보/종결이면 NULL이다. |
| attempts | integer | N | 0 | 처리 시도 횟수로0 이상이다. |
| next_attempt_at | timestamptz(3) | Y | now | 다음 claim 가능 시각이며 종결이면 NULL이다. |
| last_error_code | varchar(64) | Y | — | 비밀 없는 마지막 오류 분류다. |
| created_at | timestamptz(3) | N | now | 작업 생성 시각이다. |
| completed_at | timestamptz(3) | Y | — | done/suppressed 확정 시각이며 미종결이면 NULL이다. |
| schedule_key | bytea | Y | — | digest.schedule에만 필수인 32byte 예약 키다. 수신자·채널·빈도·슬롯을 결속하며 정책 버전 변경으로 재발행하지 않는다. |

UNIQUE(producer,event_id,consumer,scope_id). 한 사건의 여러 수신자/소비를 허용하므로 event_id 단독unique로 만들지 않는다. 동일 키/다른 hash는 quarantine·경보이며 새 알림을 만들지 않는다. payload는 JSON object 4096byte 이하, 소비별 고정 허용 키/타입/ID를 검증한다. 본문·이메일·token·nonce 원문은 금지하고 device.challenge는 challengeId만 둔다. PostgreSQL CHECK는 object/크기/소비 enum을, 업무 port는 교차표 의미를 검사한다. 범용 source FK를 가장하지 않는다.

인덱스 `(next_attempt_at,id) WHERE state IN(pending,processing)`는 skip locked claim, `(producer,source_id,source_version)`은 원본 추적이다. source commit과 삽입, 소비 결과+done을 각각 한 TX에 둔다. consumer를 추가할 때 정규화/수명/멱등 key 계약을 추가한다. source version 하나에서 여러 사건이면 event_id를 분리한다. NOT03/05/04의 FK가 있는 최소 완료 작업을 임의 purge하지 않는다.

<a id="db-ana-01"></a>

## DB-ANA-01 `story_day_aggregate`

analytics 집계. STATS001/002, STA001/002·INT05. 세대별 불변 값을 만들어 페이지 도중 수치가 바뀌지 않게 한다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| coverage_id | uuid | N | — | 집계 세대 ANA02 FK이며 복합 PK 첫 열이다. |
| story_id | uuid | N | — | 소유 글 Story FK이며 복합 PK 둘째 열이다. |
| utc_date | date | N | — | 집계 대상 UTC 날짜이며 복합 PK 셋째 열이다. |
| views | bigint | Y | — | 인정 조회 수이며 미집계면 NULL이다. |
| reads | bigint | Y | — | 인정 읽기 수이며 미집계면 NULL이다. |
| complete | boolean | N | false | 해당 글/날짜가 세대 watermark까지 전부 계산됐는지 표시한다. |

PK(coverage_id,story_id,utc_date), CHECK complete=true면 두 수 non-null/비음수 안전정수, false면 둘다NULL. Reads<=Views를 근거 없이 CHECK로 추가하지 않는다. `(coverage_id,utc_date,story_id)`는 월간 합산, PK는 글별 누적이다. coverage의 user가 story owner와 일치하고 발행일 이전/coverage 끝 이후 행을 금지하는 application 검증을 한다. 집계 없는 글을 행 부재=0으로 해석하지 않는다. coverage의 통제된 캐시 정리 시만 자식 CASCADE, Story RESTRICT다.

<a id="db-ana-02"></a>

## DB-ANA-02 `aggregation_coverage`

analytics 집계 완료 근거. STATS001/002, STA001/002·INT05. 이전의 scope/date 후보를 **작성자 전체 보고서 세대**로 구체화한다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 집계 snapshot PK다. |
| user_id | uuid | N | — | 통계 소유 AppUser FK다. |
| generation | bigint | N | — | 작성자별 증가 집계 세대다. |
| state | varchar(8) | N | building | building/ready/failed 세대 상태다. |
| policy_version | varchar(64) | N | — | 인정/집계 규칙의 불변 버전이다. |
| as_of | timestamptz(3) | N | — | 이 보고서의 계산 기준 시각이다. |
| start_date | date | N | — | 대상 전체 기간의 UTC 시작 날짜다. |
| end_date_exclusive | date | N | — | 대상 기간의 UTC 끝 제외 날짜다. |
| source_watermark | bigint | N | — | 포함한 인정 사실의 작성자별 확정 순번 상한이다. |
| story_set_hash | bytea | N | — | 대상 글 ID/author ID/불변 revision ID/발행 시각/공개 범위 집합의 SHA-256이다. |
| story_count | integer | N | — | 대상 글 수로0 이상이다. |
| expected_cell_count | bigint | N | — | 발행일부터 보고서 끝까지 계산해야 할 글/날짜 셀 수다. |
| complete_cell_count | bigint | N | 0 | 실제 완료를 검증한 셀 수다. |
| published_at | timestamptz(3) | Y | — | ready로 원자 공개한 시각이며 미공개이면 NULL이다. |
| expires_at | timestamptz(3) | Y | — | 대체된 세대의 페이지 유예 종료 시각이며 최신 세대는 NULL이다. |

UNIQUE(user_id,generation). CHECK start<end,0<=complete<=expected; ready는 published_at 필수. ready는 월간 부분 집계도 가능하며 Lifetime 성공에는 모든 대상 셀이 complete여야 한다. 글이0개면 expected/complete=0이고 명시적 빈 보고서다. 대상 글 집합은 ANA05의 고정 manifest를 원본으로 삼고 ANA01의 story_id 집합 및 현재 소유/발행 query의 hash/count로 대조한다. worker는 빠진 글을0으로 메우지 않는다.

`(user_id,generation DESC) WHERE state=ready`는 최신 읽기, `(expires_at) WHERE expires_at IS NOT NULL`은 캐시 정리다. 같은 author의 생성 순번은 AppUser→ANA06 잠금 아래 last_report_generation에서 발급하고 공개도 같은 잠금 순서를 따른다. building 도중 late 사실/새 글은 다음 세대로 넘기며 최신 원본 집합과 달라진 보고서는 새 조회에서 부분/재계산으로 표시한다. 오래된 build가 최신 ready를 대체하지 못한다. 세대/기간/완료의 실제 공개 프로토콜은 [통계](ANALYTICS.md#aggregation)를 따른다.

<a id="db-ana-03"></a>

## DB-ANA-03 `measurement_receipt` — 조건부 유지

analytics 보조. STATS001/002·READ001, STA003. NS-U02/03 전에는 실측 수집을 활성화하지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| event_id | uuid | N | — | 클라이언트가 고정한 측정 입력 PK다. |
| reader_scope_hash | bytea | N | — | 확인한 로그인/guest 측정 범위를 나타내는 HMAC32byte다. |
| visit_id | uuid | Y | — | 접수한 방문 식별자로 신규 접수 시 필수이며 승인된 측정 근거 정리 후 NULL이다. |
| visit_sequence | bigint | Y | — | 방문 내 관찰 순번으로 신규 접수 시1 이상 안전정수이며 근거 정리 후 NULL이다. |
| story_id | uuid | N | — | 현재 접근을 검증한 Story FK다. |
| revision_id | uuid | N | — | 관찰한 불변 본문 revision FK다. |
| payload_hash | bytea | N | — | 같은 입력 재전송을 판정하는 SHA-256이다. |
| policy_version | varchar(64) | N | — | 판단 당시의 불변 인정 정책 버전이다. |
| observed_at | timestamptz(3) | N | — | 검증 범위 안의 관찰 시각이며 서버 접수 시각과 구별한다. |
| received_at | timestamptz(3) | N | now | 서버가 입력을 접수한 시각이다. |
| evidence | jsonb | Y | — | 허용한 최소 관찰 근거이며 처리/보존 정책에 따라 제거한다. |
| state | varchar(11) | N | pending | pending/accepted/rejected/quarantined 인정 처리 상태다. |
| result_code | varchar(64) | Y | — | 확정 판단 코드이며 pending이면 NULL이다. |
| author_id | uuid | N | — | 접수 당시 글 소유자이며 입력 순번 발급 범위다. |
| intake_sequence | bigint | N | — | 작성자 잠금 아래 영속 상태에서 발급한 접수 순번이다. |

event_id 충돌은 reader 범위/hash까지 일치해야 동일 입력이다. 타 범위 요청에는 존재/결과를 노출하지 않는다. evidence JSON object<=2048byte, 본문/IP/email/경로 탐색 로그 금지, schema는 STA003 허용 필드만. `(state,received_at,event_id)` pending index는 인정 worker, `(story_id,observed_at)`는 제한된 재평가다. 본문 revision의 story 일치를 FK 또는 기존 복합키로 강제한다. receipt 존재가 인정된 View/Read라는 뜻이 아니다.

2026-12-05 API↔DB 대조 보완: STA003의 visitId/sequence는 payload_hash만으로 복원할 수 없어 visit_id/visit_sequence에 보관한다. CHECK로 방문2열/evidence의 동시 존재 또는 동시NULL, visit_sequence의1..9007199254740991을 검사한다. pending·quarantined는 세 값이 모두필수이며 재처리 근거를 제거하지 않는다. accepted/rejected 뒤 NS-U03에서 허용한 근거 정리 때 evidence와 방문2열을 함께 비울 수 있다. 최소 eventId/hash/reader 범위와 ANA04 FK는 유지한다. visitId/sequence만으로 같은 사람·View/Read·합산 시간을 확정하지 않고 새로운 인정 unique를 추가하지 않는다. 이미 수신한 입력의 재처리 근거를 보존하는 기술 선택이며 무기한 방문 이력 저장 승인이 아니다.

<a id="db-ana-04"></a>

## DB-ANA-04 `recognized_measurement` — 추가·정책 조건부

analytics 최소 인정 원본. STATS001/002, STA003·INT05. 모든 클릭/원시 시간 샘플의 영구 로그가 아니다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 인정 사실 PK다. |
| author_id | uuid | N | — | 인정 당시 글 소유 AppUser FK다. |
| author_sequence | bigint | N | — | 작성자 잠금 아래 발급한 확정 순번이며1 이상이다. |
| source_event_id | uuid | N | — | 최초 인정 입력 ANA03 FK다. |
| story_id | uuid | N | — | 인정된 Story FK다. |
| utc_date | date | N | — | 인정 정책으로 결정한 UTC 집계 날짜다. |
| metric | varchar(4) | N | — | view/read 중 한 지표다. |
| recognition_key | bytea | N | — | 정책이 정한 중복 인정 범위의 HMAC32byte다. |
| policy_version | varchar(64) | N | — | 인정 기준 버전이다. |
| accepted_at | timestamptz(3) | N | now | 인정 사실이 확정된 서버 시각이다. |

UNIQUE(author_id,author_sequence), UNIQUE(policy_version,metric,recognition_key). 한 행은1회 인정이며 클라이언트 증가량을 받지 않는다. recognition_key는 공개 사용자/일 중복 제거 의미를 따른다. 실제 독자 범위·일 경계와 글 식별자 포함 범위는 NS-U02에서 확정해야 하며 방문별 키로 대체하지 않는다. 현재 story별 사실만으로 작성자 전체 합산이 항상 가능하다고 판단하지 않는다. 같은 행의 날짜/metric을 제자리 수정하지 않고 정책별 재평가는 새 generation으로 분리한다. 다른 정책 세대 사실을 합산하지 않는다.

`(author_id,author_sequence)`는 watermark, `(author_id,policy_version,utc_date,story_id,metric)`는 재집계다. AppUser→ANA06 잠금 아래 영속 last_fact_sequence를 증가시켜 발급하며 PK/unique로 방어한다. 정리된 사실의 MAX를 순번 원본으로 사용하지 않는다. ANA06의 접수 종료 경계는 승인된 폐기 구간의 재인정을 막지만, 그 자체로 원본 purge나 완전한 비식별 checkpoint를 승인하지 않는다. receipt 확정+사실 insert+SYS02 build 예약을 한 TX로 처리한다. source receipt 정리 시 FK가 가리키는 최소표식은 보존하고 근거 원문만 분리한다. 인정 원본 영구 삭제/익명화/정정은 NS-U03에 의한 별도 운영 계약 없이는 실행하지 않는다.

<a id="db-ana-05"></a>

## DB-ANA-05 `aggregation_story` — 추가·집계 세대의 글 목록

analytics 파생 조회 구조. STATS001/002, STA001/002. 원본 Story와 다른 업무 원본을 만들지 않고 보고서 세대가 포함한 글·정렬 정보를 고정한다. ANA02의 hash만으로는 다음 transaction에서 같은 글 집합을 복원할 수 없어 별도 행이 필요하다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| coverage_id | uuid | N | — | 보고서 ANA02 FK이며 복합 PK 첫 열이다. |
| story_id | uuid | N | — | Story FK이며 복합 PK 둘째 열이다. |
| revision_id | uuid | N | — | 당시 title을 읽은 불변 StoryRevision FK다. |
| title | text | N | — | 해당 세대의 글 제목이며 nonblank·10,000 UTF-16 이하의 콘텐츠 원문 한도를 따른다. |
| published_at | timestamptz(3) | N | — | 해당 세대의 최초 발행 시각이다. |
| unlisted | boolean | N | — | 해당 세대의 공개 범위 표시다. |

PK(coverage_id,story_id), 복합 FK(story_id,revision_id)→StoryRevision(story_id,id). title의 UTF-16 한도는 콘텐츠 검증 함수를 재사용하며 SQL char_length만으로 동등하다고 하지 않는다. ANA02 통제된 캐시 정리 시 CASCADE, Story는 RESTRICT, ID UPDATE는 RESTRICT. 인덱스 `(coverage_id,published_at DESC,story_id ASC)`는 latest 페이지/전체 최초 발행 조회에 사용한다. 숫자 정렬은 같은 세대 ANA01 합계와 join하며 전 범위 DDL 단계에서 실행계획을 검증한다. ANA01의 `(coverage_id,story_id)`는 이 복합키를 참조한다. current ownership/deletion은 매 조회 별도로 검사하며 과거 snapshot이 삭제된 글 접근을 되살리지 않는다. 글 집합·발행시각·제목이 바뀌면 새 보고서에서 갱신한다.

ANA02 building 생성과 ANA05 전체 삽입, 대상 hash/count 계산은 짧은 동일 REPEATABLE READ transaction이다. 이후 batch는 ANA05와 불변 fact watermark만 읽는다. 글0건은 ANA05 0행과 명시 count0으로 구분한다. 필요 셀은 이 manifest에서 도출하고 최종 공개 전에 빠짐/중복을 검사한다. 데이터 규모 때문에 이 snapshot transaction이 기술 시간 한도를 넘으면 timeout으로 실패시켜 조정·검증하며 부분 manifest를 공개하지 않는다.

## 기존 SYS01 명령 기록과 저장 제외

기존 [SYS01 최소 열](../LIBRARY_COMMUNITY/DATABASE.md#기존-저장-구조와-연결)을 재사용한다. command_kind는 `notification.read`, `notification.preference.set`, `notification.device.set`, `notification.device.confirm`, `notification.device.remove`. target_id는 notificationId/설치ID/선호의 actorId이고 preferenceKey·action·generation은 fingerprint에 포함한다. result_kind=notification/preference/device/challenge, result_id는 해당 UUID(선호는actorId), applied_version은 각 자원의 서버 버전이다. device set의pending 결과는 challenge ID로 복구하며 사용 nonce/토큰 원문은 receipt에 넣지 않는다.

선호/읽음/기기 최소 명령 표식은 AppUser·대상 식별자 수명 동안 유지한다. 같은 ID를 보존 기간이 지났다고 새 명령으로 실행하지 않는다. 이 선택은 원문 payload 무기한 저장이나 법정 보존 기간 승인이 아니다. 상세 정리는 [수명표](DELIVERY.md#retention)를 따른다.

OS 권한 원본·알림 시트 초안·대상 이동 중 표시·Stats 월/일 선택/정렬·Digest 선택/스크롤·실제 설치 수신 여부는 추가 서버 원본 테이블이 아니다. Storage에 알림 본문/통계 JSON 사본을 만들지 않는다.


<a id="db-ana-06"></a>

## DB-ANA-06 `measurement_author_state` — 조건부 내부 복구 구조

analytics 소유 영속 순번·접수 종료 경계. 개인 독자 식별자를 추가 저장하지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| author_id | uuid | N | — | 통계 작성자 PK이며 AppUser를 참조한다. |
| last_intake_sequence | bigint | N | 0 | 마지막 접수 순번으로 자료 정리 후에도 감소하거나 재사용하지 않는다. |
| last_fact_sequence | bigint | N | 0 | 마지막 인정 순번으로 원본 최대값을 다시 계산하지 않는다. |
| last_report_generation | bigint | N | 0 | 마지막 보고서 세대로 캐시 정리 후에도 감소하지 않는다. |
| admission_closed_before | date | Y | — | 승인된 폐기 절차가 신규 접수를 영구 종료한 UTC 날짜 경계다. |
| closure_policy_version | varchar(64) | Y | — | 종료 경계의 목적별 보존 근거 버전이며 숫자 기본값은 없다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 상태 생성 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 잠금 아래 마지막 변경 시각이다. |

제약: PRIMARY KEY (author_id); CHECK (last_intake_sequence BETWEEN 0 AND 9007199254740991 AND last_fact_sequence BETWEEN 0 AND 9007199254740991 AND last_report_generation BETWEEN 0 AND 9007199254740991); CHECK (num_nonnulls(admission_closed_before,closure_policy_version) IN (0,2)); CHECK (updated_at >= created_at). FK: author_id → app_user(id), DELETE RESTRICT. ID UPDATE는 NO ACTION이다.

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)의 잠금·원자 확정·삭제 순서를 함께 적용한다. 선언 제약만으로 교차 행 완료 판정이나 외부 실행을 보장하지 않는다.


<a id="db-ana-07"></a>

## DB-ANA-07 `measurement_intake_cut` — 조건부 내부 복구 구조

analytics 소유 보고서별 접수 범위·미판정·수집 단절 근거. 인정 사실 watermark와 별개다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| coverage_id | uuid | N | — | ANA02 보고서 세대 PK이며 하나의 고정 입력 범위를 가진다. |
| author_id | uuid | N | — | 해당 보고서 소유자이며 복합 FK로 소유를 결속한다. |
| intake_watermark | bigint | N | — | 보고서 생성 시 잠금 아래 고정한 접수 순번 상한이다. |
| covered_from | timestamptz(3) | Y | — | 검증한 수집 범위 시작이며 알 수 없으면 NULL이다. |
| covered_until | timestamptz(3) | Y | — | 검증한 수집 범위 끝이며 보고서 기준 시각 이하이다. |
| collector_version | varchar(64) | Y | — | 실제 수집 adapter와 운영 관측 계약의 불변 버전이다. |
| collector_evidence_hash | bytea | Y | — | 내부 관측 근거 묶음의 SHA-256이며 그 자체로 완전성을 증명하지 않는다. |
| pending_count | bigint | N | — | 고정 범위의 아직 미판정 입력 수다. |
| quarantined_count | bigint | N | — | 고정 범위의 격리되어 미해결인 입력 수다. |
| gap_count | bigint | Y | — | 확인된 수집 단절 구간 수이며 감시 미구성은 NULL이다. |
| sealed_at | timestamptz(3) | Y | — | 입력 판정과 수집 근거를 검증하여 고정한 시각이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 입력 범위 생성 시각이다. |

제약: PRIMARY KEY (coverage_id); CHECK (intake_watermark BETWEEN 0 AND 9007199254740991); CHECK (pending_count BETWEEN 0 AND 9007199254740991 AND quarantined_count BETWEEN 0 AND 9007199254740991 AND gap_count BETWEEN 0 AND 9007199254740991); CHECK (num_nonnulls(covered_from,covered_until,collector_version,collector_evidence_hash) IN (0,4)); CHECK (octet_length(collector_evidence_hash) = 32); CHECK (covered_from <= covered_until AND sealed_at >= created_at); CHECK (sealed_at IS NULL OR (pending_count=0 AND quarantined_count=0 AND gap_count IS NOT NULL AND gap_count=0 AND covered_from IS NOT NULL AND covered_until IS NOT NULL AND collector_version IS NOT NULL AND collector_evidence_hash IS NOT NULL)). FK: coverage_id,author_id → aggregation_coverage(id,user_id), DELETE CASCADE; author_id → measurement_author_state(author_id), DELETE RESTRICT. ID UPDATE는 NO ACTION이다.

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)의 잠금·원자 확정·삭제 순서를 함께 적용한다. 선언 제약만으로 교차 행 완료 판정이나 외부 실행을 보장하지 않는다.
