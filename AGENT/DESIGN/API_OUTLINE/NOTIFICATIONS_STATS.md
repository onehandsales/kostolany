# 알림·기기 등록·Digest·작성자 통계 API 윤곽

**2026-12-04 후속 상세:** [알림·발송·통계](../DB_API_DETAIL/NOTIFICATIONS_STATS.md)에서 기존12개와 설치 복구 NOT010을 상세화했다. NOT006은 register/confirm, NOT003은 읽음 전용 증거, 통계는 고정 집계 세대다. 아래 윤곽보다 구체 필드·오류·수명은 상세를 따른다. STA003의 활성화는 NS-U02/03 조건부다.

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-not-001"></a>

## API-NOT-001 — 알림함·미읽음 조회

`GET /v1/me/notifications`

요구·기능: [REQ-NOTI-001](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 수신자 본인. |
| 주요 입력·검증 | cursor·limit·조회 snapshot. |
| 성공 결과 | 알림 ID/eventId·actor·유효 UTC 시각·대상·읽음·전체 미읽음 요약·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Notification 읽기. 수신자/eventId 중복 없음, 목록 owner 일치·글 응답 parent 연결 검사. 비공개/차단/삭제 내용을 알림 문구로 우회 노출 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 같은 세션 단순 재진입은 기존 상태, pull refresh/Retry/새 세션은 재조회. 늦은 A 응답 B에 적용 금지. |
| 검색·정렬·페이지 | occurredAt DESC→ID ASC. 전체 미읽음은 현 페이지 수가 아님. 이벤트 발생 시각이며 서버 수신/행 생성 시각과 다름. |
| 외부 의존·관련 영향·상세 설계 | 알림함 저장과 실제 Push/email 전달 성공은 별개 INT-01/03. |

<a id="api-not-002"></a>

## API-NOT-002 — 알림 이동 대상 검증

`GET /v1/me/notifications/{notificationId}/destination`

요구·기능: [REQ-NOTI-001](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 알림 수신자, 개인 접근 설정 확인. |
| 주요 입력·검증 | notificationId. |
| 성공 결과 | 현재 유효한 typed destination·원문/목록 소유자/응답 조상 맥락·선택적 검증 proof. |
| 논리 데이터·상태·함께 확정할 효과 | 원본 공개 query를 통해 writer 존재, list owner/공개/차단, story 접근, story의 표시 가능한 미삭제 response 확인. 읽음 변경 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 검사 실패/비활성/계정 변경이면 이동·읽음 없음. 차단 작가 프로필 자체는 허용, 글/목록은 제한. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 중복 검증 API는 공통 대상 query 조합으로 대체 가능. 검증과 실제 이동 사이 접근 변경/증거 수명은 T05. |

<a id="api-not-003"></a>

## API-NOT-003 — 이동 완료 알림 읽음 기록

`PUT /v1/me/notifications/{notificationId}/read`

요구·기능: [REQ-NOTI-001](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 수신자 본인, 대상 검사와 화면 이동 성공 이후에만 클라이언트가 제출. |
| 주요 입력·검증 | read=true·operationId·필요한 대상 검증 증거(NOT-002). |
| 성공 결과 | 확정 readAt·미읽음 요약·version. |
| 논리 데이터·상태·함께 확정할 효과 | Notification 읽음만 변경. ReadingHistory/Reads 이벤트 생성 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C. 읽음 저장 실패는 이동을 반복하지 않고 같은 읽음만 Retry. 최초 검증/이동 실패와 이동 후 대상 변경을 구분, 이미 성공한 읽음 명령 재전송은 현재 목적지가 사라져도 같은 확정 결과. |
| 검색·정렬·페이지 | 단건. 읽음 해제/전체 읽음 새 UI 없음. |
| 외부 의존·관련 영향·상세 설계 | 서버가 UI 이동 자체를 관찰하는 것은 아님. 최초 저장의 유효 증거·대상 변화 처리 T05; 단순 GET로 자동 읽음 금지. |

<a id="api-not-004"></a>

## API-NOT-004 — 수신 선호 조회

`GET /v1/me/notification-preferences`

요구·기능: [REQ-NOTI-002](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-003](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) · [REQ-AUTH-006](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | 푸시6 boolean 기본true; 활동5 tailored/all/off 기본tailored; 이메일4 boolean 기본true; digest/email frequency 각각 daily/weekly/off 기본daily; 필드별 version. |
| 논리 데이터·상태·함께 확정할 효과 | NotificationPreference 읽기. 초기 기본값은 첫 저장/초기화 규칙으로 명시, 실패 대체값으로 원본 덮어쓰기 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 설정 로딩/실패와 default 확정 구분, OS 권한은 별도. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 필드명 enum은 types.ts와 최종 DTO 매핑; 전역 이메일off가 Follow/개별 수신/기존 Digest 삭제 아님. |

<a id="api-not-005"></a>

## API-NOT-005 — 수신 선호 한 필드 저장

`PUT /v1/me/notification-preferences/{field}`

요구·기능: [REQ-NOTI-002](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | 허용 field·정확한 타입/enum value·expectedFieldVersion·operationId. |
| 성공 결과 | 확정 필드 값·fieldVersion. |
| 논리 데이터·상태·함께 확정할 효과 | 필드별 독립 변경. Digest 빈도와 이메일 빈도를 별도 필드로 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 다른 필드 동시 성공 보존, 같은 필드 오래된 결과로 최신 선택 덮어쓰기 금지. Done 전 취소/즉시 스위치/제출 후 닫기 구분. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 표시 설정 전체 snapshot API-ACC-010과 혼용 금지. 실제 발송 적용 T05. |

<a id="api-not-006"></a>

## API-NOT-006 — 설치 기기 수신 계정 등록·갱신

`PUT /v1/me/device-registrations/{installationId}`

요구·기능: [REQ-NOTI-003](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) · [REQ-AUTH-006](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 로그인 계정·실제 설치의 등록 권한 확인. OS 허용 상태는 기기 관찰값이며 서버 인증 자격 아님. |
| 주요 입력·검증 | platform·providerToken·OS permission 관찰·installation 증거·registrationGeneration·operationId. |
| 성공 결과 | 현재 계정 연결·등록 version·전송 가능 상태. 토큰 원문 응답/로그 제한. |
| 논리 데이터·상태·함께 확정할 효과 | DeviceRegistration 활성 설치당 현재 수신자 최대1, 여러 설치는 허용. A→B 재등록 시 A 발송 경로 차단. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V/G-X. 토큰 회전/재설치/늦은 이전 계정 요청이 현재 등록 탈취하지 않도록 설치 세대 검증. 실패 시 성공 등록 표시 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | Push 공급자/APNs/FCM 실제 설정 미확인 E05/T05. OS 권한 팝업은 N03, 자동 요청 없음. A→B→A에서 계정 ID만으로 예전 등록 명령의 유효성을 판단하지 않음. |

<a id="api-not-007"></a>

## API-NOT-007 — 현재 계정 기기 연결 해제

`DELETE /v1/me/device-registrations/{installationId}`

요구·기능: [REQ-NOTI-003](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004)

FE 사용 지점: [notifications/types.ts](../../../FE/src/features/notifications/types.ts) · [auth/createAuthStore.ts](../../../FE/src/features/auth/createAuthStore.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 계정에 귀속된 해당 등록만 해제; 새 B 등록을 오래된 A 해제로 제거할 수 없음. |
| 주요 입력·검증 | operationId·기대 registrationGeneration·설치 확인 근거. |
| 성공 결과 | 해당 세대 연결 해제 결과. |
| 논리 데이터·상태·함께 확정할 효과 | DeviceRegistration 연결 종료, 계정 선호/다른 기기/OS 권한 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 로그아웃 실패면 기존 세션 상태를 오인하지 않음. Auth 종료 전 해제 또는 종료 후 검증된 정리 방식과 재등록 복구를 함께 설계. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T01/T05: token 소멸·오프라인 로그아웃·재등록 경합을 포함한 프로토콜 필수. 해제 실패를 허위 완료 처리하지 않음. |

<a id="api-not-008"></a>

## API-NOT-008 — 최근 Digest 발행 목록

`GET /v1/me/digest-issues`

요구·기능: [REQ-NOTI-004](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004)

FE 사용 지점: [digest/types.ts](../../../FE/src/features/digest/types.ts)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 수신자 본인. |
| 주요 입력·검증 | 최근 발행 목록 요청; 임의 타인 recipient 입력 없음. |
| 성공 결과 | 최신10 발행분 issueId·날짜·publishedAt. |
| 논리 데이터·상태·함께 확정할 효과 | DigestIssue 읽기, 최근10일/전체10개보존 아님. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 목록 실패/발행 없음 구분. 기존 선택이 유효하면 유지, 아니면 최신 선택은 로컬. |
| 검색·정렬·페이지 | publishedAt DESC, 동점 T05. 현재 최근10 UI 외 과거 조회 추가 없음. |
| 외부 의존·관련 영향·상세 설계 | 생성/발송/보존 일정은 INT-03/T05. frequency off가 과거 발행분 삭제 아님. |

<a id="api-not-009"></a>

## API-NOT-009 — 선택 Digest 내용 조회

`GET /v1/me/digest-issues/{issueId}`

요구·기능: [REQ-NOTI-004](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004)

FE 사용 지점: [digest/types.ts](../../../FE/src/features/digest/types.ts) · [digest/DigestPanel.tsx](../../../FE/src/features/digest/DigestPanel.tsx)

논리 관계: [DATA_MODEL / notifications](../DATA_MODEL.md#notifications) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 해당 발행분 수신자. 각 Story 현재 공개/차단 검사. 현재 DigestPanel처럼 작가/Publication Mute도 표시에서 제외하며 HiddenStory(Show less)는 이 경로에 적용하지 않음. |
| 주요 입력·검증 | issueId·필요하면 cursor/limit. |
| 성공 결과 | 발행 metadata·순서 있는 접근 가능 Story 카드·내용 비어 있음·다음 페이지 필요 정보. |
| 논리 데이터·상태·함께 확정할 효과 | DigestEntry 읽기, 다른 계정 issue 조회 금지. 과거 카드 snapshot으로 철회된 원문 노출 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 목록 조회 실패와 내용 실패 분리, 늦은 이전 날짜 응답 폐기. 같은 발행분 글 왕복 스크롤 보존은 로컬. |
| 검색·정렬·페이지 | 발행분 내 고정 순서, 대규모 페이지 분할 필요 여부 T05. |
| 외부 의존·관련 영향·상세 설계 | 발행 당시 내용 보존 방식과 최신 접근 필터는 구분, 원문 무제한 복사본 미확정. |

<a id="api-sta-001"></a>

## API-STA-001 — 작성자 월간 통계 조회

`GET /v1/me/story-stats/monthly`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002)

FE 사용 지점: [story-stats/types.ts](../../../FE/src/features/story-stats/types.ts) · [story-stats/statsValidation.ts](../../../FE/src/features/story-stats/statsValidation.ts) · [story-stats/StoryStatsScreen.tsx](../../../FE/src/features/story-stats/StoryStatsScreen.tsx)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인의 Public/Unlisted 발행 글만. |
| 주요 입력·검증 | UTC month 유효·미래 금지. 선택 일자는 응답 일별 자료의 로컬 선택이며 별도 저장 없음. |
| 성공 결과 | ownerId·UTC [start,end)·asOf·일별 views/reads 둘다 null 또는0이상 안전정수·정수 합계·집계 완료 범위. |
| 논리 데이터·상태·함께 확정할 효과 | StoryDayAggregate/AggregationCoverage/AuthorStatsView 읽기, 조회로 측정 이벤트 생성 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 합계=집계된 날짜 합. 전부null이어도 DTO 정수합계0 유지, 화면 합계 표시는 미집계. 일부 글 행 부재를 그날 완료0으로 처리 금지. |
| 검색·정렬·페이지 | 월 일별 자료, 페이지 불필요. 다른 월 선택·Refresh는 독립 query key. |
| 외부 의존·관련 영향·상세 설계 | T05: 실제 View/Read 인정·중복/guest·집계지연·재집계; Updated daily는 운영 SLA 근거 아님. |

<a id="api-sta-002"></a>

## API-STA-002 — 작성자 누적 글별 통계 조회

`GET /v1/me/story-stats/lifetime`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002)

FE 사용 지점: [story-stats/types.ts](../../../FE/src/features/story-stats/types.ts) · [story-stats/statsValidation.ts](../../../FE/src/features/story-stats/statsValidation.ts)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자 본인. |
| 주요 입력·검증 | sort=latest/views/reads·cursor·limit. |
| 성공 결과 | 본인 글 ID·publishedAt·views/reads 정수·asOf·nextCursor. 중복 ID 불가. |
| 논리 데이터·상태·함께 확정할 효과 | AuthorStatsView 읽기. Lifetime 수치 nullable로 확대하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. Monthly/Lifetime 중 한쪽 실패는 성공한 다른 쪽 보존; Refresh시 각각 기존결과 제외/loading·실패한쪽만 Retry. |
| 검색·정렬·페이지 | Latest publishedAt DESC→ID ASC; views/reads 해당 수 DESC→publishedAt DESC→ID ASC. 동일 집계 snapshot cursor 필요. |
| 외부 의존·관련 영향·상세 설계 | 원문 방문/개인 이력과 별도. 미집계 대응을 일별 null 정책과 혼용 금지. |

<a id="api-sta-003"></a>

## API-STA-003 — 측정 후보 입력 수신

`POST /v1/measurement-events`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001)

FE 사용 지점: [story-stats/createMockStoryStatsSource.ts](../../../FE/src/features/story-stats/createMockStoryStatsSource.ts) · [reading-history/ReadingHistoryProvider.tsx](../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 실제 측정 방식을 정한 뒤 필요한 조건부 endpoint. 로그인/guest 식별·허용 수집 범위는 T05. |
| 주요 입력·검증 | eventId·storyId·관찰 시각/행동 근거·본문 version 등 최소 입력. 클라이언트 read=true/총수 자체를 인정 사실로 신뢰하지 않음. |
| 성공 결과 | 수신/중복 확인 상태. 통계 반영 완료와 구분. |
| 논리 데이터·상태·함께 확정할 효과 | MeasurementInput 검증→내부 인정/집계. ReadingHistory 저장과 분리. 원시 이벤트 전량 영구 보존 미확정. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 재전송 dedup·조작/속도 제한·늦은 이벤트 처리 필요. 화면 Refresh로 측정 이벤트 발행 금지. |
| 검색·정렬·페이지 | 이벤트 묶음 전송 필요/상한 T05/T08. |
| 외부 의존·관련 영향·상세 설계 | T05에서 서버 관측만으로 충분하면 이 endpoint 제거 가능. 현재 mock은 주입 수치만 집계하며 실제 이벤트 수집 미구현. 현재 실제 FE 호출 지점은 없고 명세의 실측 집계를 충족할 때의 추가 adapter 후보다. |

<a id="api-not-010"></a>

## API-NOT-010 — 설치 현재 세대 복구

`GET /v1/me/device-registrations/{installationId}`. REQ-NOTI-003·REQ-AUTH-004, FE 후속 native token adapter(현재 미구현). JWT+기기 proof로 현재 generation/version/state·본인 연결 여부·본인 pending challenge만 확인한다. 다른 계정 ID/token/nonce는 노출하지 않는다. GET은 등록/해제를 실행하지 않고 서버 상태 확인 후 더 높은 세대로 명령한다. NOT02/08 원본, OS/기기 보안 저장 및 Auth session과 연결한다. 오류·복구·정상 JSON은 [상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-010)를 따른다. NFR001~009 공통 적용.
