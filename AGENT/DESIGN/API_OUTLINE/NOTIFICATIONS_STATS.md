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

2026-12-05 통합 추적 보완: REQ-SET-002의 계정 설정 → 이메일 수신 설정 진입도 이 API의 소비 경로다. FE SettingsExtrasScreen의 email 진입과 NotificationSettingsScreen을 대조했으며 endpoint/동작 변경은 없다.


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

2026-12-05 통합 추적 보완: REQ-SET-002의 계정 설정 → 이메일 수신 설정 진입도 이 API의 소비 경로다. FE SettingsExtrasScreen의 email 진입과 NotificationSettingsScreen을 대조했으며 endpoint/동작 변경은 없다.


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

<a id="stats-contract"></a>

## 통계 공개 정의·조회·측정 경계 — 2026-12-05

최신 [기능 명세](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001)·[논리 관계](../DATA_MODEL.md#analytics)와 FE의 [타입](../../../FE/src/features/story-stats/types.ts)·[전체 배열 검증](../../../FE/src/features/story-stats/statsValidation.ts)·[mock 소유 범위](../../../FE/src/features/story-stats/createMockStoryStatsSource.ts)를 대조했다. **STA-001/002는 조회 후보이고 STA-003은 측정 주장 접수 후보**다. 세 후보 모두 통계 인정/완료 계약의 미확인 부분을 포함하여 윤곽 판정은 조건부다. 3단계 STATS-001/002를 완료된 입력으로 취급하지 않는다.

- View 5초 이상·Read 30초 이상, 공개 사용자/일 단위 중복 제거 의미를 적용한다. fixture의 `userId`는 작성자 소유 필터이며 독자 식별/실측 dedup 구현의 근거가 아니다. 로그인/guest 식별, 활성 시간 누적·세션 간 결합, story 차원을 포함한 중복 키, 일 경계와 UTC 표시의 관계는 아직 확정되지 않았다.
- 글별 일별 수를 작성자 통계로 단순 합산할 수 있는 것은 **독자/일 중복 범위가 글별이고 동일 대상·기간·집계 세대가 완결된 경우**다. 작가 범위로 같은 독자를 한 번 세는 정의라면 글 사이 교집합 제거가 필요하다. 공개 문구만으로 어느 범위인지 결정하거나 fixture 합계를 증거로 삼지 않는다. Monthly의 완료된 일 합계 규칙은 유지하되 그 일 수치를 만드는 관계는 조건부다.
- 접수·인정·집계·공개 가능한 완료는 다른 단계다. `asOf`나 인정 사실 watermark만으로 수집 단절/미판정 입력까지 완료됐다고 표시하지 않는다. 늦은 입력은 재검증·재집계 세대를 거쳐 같은 조회 snapshot에 공개해야 한다. 삭제/접근 철회는 현재 조회 권한에 반영하고, 사실/중복 최소표식/원문 정리 수명을 따로 검토한다. 임의 보존 일수·지연 상한은 추가하지 않는다.
- 기술 선택: 현재 FE의 전체 배열 계약을 보존하기 위해 페이지를 도입할 경우 동일 snapshot의 전체 합성을 기준안으로 둔다. 대안은 점진 로딩 source 계약을 별도로 재검토하는 것이며, 페이지별 최솟값을 전체 기간으로 표시하는 방식은 제외한다. 수치만 고정하고 글 목록을 최신 상태로 섞으면 중복/누락·기간 불일치가 생기므로 대상 집합/표시 정보도 함께 고정한다. 현재 권한 철회는 snapshot보다 우선하며 안정적으로 이어갈 수 없으면 다시 조회한다. 최종 DTO/구현을 정한 것은 아니다.

공식 확인일 **2026-12-05**, [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)·[Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats), 문서 표시 갱신일 2026-11-13. Web/App 안내의 공개 정의와 단기 수치가 중복 제거 후 달라질 수 있다는 설명을 확인했다. 현재 공식 Monthly는 시간 단위, Lifetime은 발행 시점에 따라 시간/일 단위 갱신을 안내하지만 **보관 medium·FE의 UTC·Updated daily·Latest/Views/Reads·0/null 표시를 유지**한다. 새 지표/탭/수익 정렬을 추가하지 않는다. 이 도움말은 Medium 내부 API·식별 키·우리 집계 완료/보존 규칙의 증거가 아니다. [이번 검토·5단계 인계](../../../TODO/API_OUTLINE_CHECKLIST.md#recheck-20261205)를 따른다.

<a id="api-sta-001"></a>

## API-STA-001 — 작성자 월간 통계 조회

`GET /v1/me/story-stats/monthly`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002)

FE 사용 지점: [story-stats/types.ts](../../../FE/src/features/story-stats/types.ts) · [story-stats/statsValidation.ts](../../../FE/src/features/story-stats/statsValidation.ts) · [story-stats/StoryStatsScreen.tsx](../../../FE/src/features/story-stats/StoryStatsScreen.tsx)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인의 Public/Unlisted 발행 글 중 publishedAt≤asOf인 대상만. 초안·타인 글·같은 UTC 날짜라도 asOf 이후 발행은 제외. 작성자 소유 범위와 측정 독자 식별은 별개이며 응답에 원시 독자/측정 자료를 포함하지 않는다. |
| 주요 입력·검증 | UTC month 유효·미래 금지. 선택 일자는 응답 일별 자료의 로컬 선택이며 별도 저장 없음. |
| 성공 결과 | ownerId·UTC [start,end)·asOf·일별 views/reads 둘다 null 또는0이상 안전정수·정수 합계·집계 완료 범위. |
| 논리 데이터·상태·함께 확정할 효과 | StoryDayAggregate/AggregationCoverage/AuthorStatsView 읽기. 같은 대상 글 집합·기간·집계 세대의 인정 사실과 완료 근거가 필요하며 글별→작가 합산은 [통계 경계](#stats-contract)의 중복 범위 조건을 따른다. 조회로 측정 이벤트 생성 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 합계=집계된 날짜 합. 전부null이어도 DTO 정수합계0 유지, 화면 합계 표시는 미집계. 일부 글 행 부재를 그날 완료0으로 처리 금지. |
| 검색·정렬·페이지 | 월 일별 자료, 페이지 불필요. 다른 월 선택·Refresh는 독립 query key. |
| 외부 의존·관련 영향·상세 설계 | T05: 공개 View 5초 이상·Read 30초 이상 및 사용자/일 중복 제거 정의는 채택. 식별/시간 누적/중복 키/일 경계/지연·재집계·완료 근거는 조건부. UTC·Updated daily 표시는 유지하며 운영 SLA로 해석하지 않는다. |

<a id="api-sta-002"></a>

## API-STA-002 — 작성자 누적 글별 통계 조회

`GET /v1/me/story-stats/lifetime`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002)

FE 사용 지점: [story-stats/types.ts](../../../FE/src/features/story-stats/types.ts) · [story-stats/statsValidation.ts](../../../FE/src/features/story-stats/statsValidation.ts)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자 본인. STA-001과 같은 Public/Unlisted·publishedAt≤asOf 범위이며 초안·타인/미래 발행은 제외. |
| 주요 입력·검증 | sort=latest/views/reads·cursor·limit. |
| 성공 결과 | 본인 소유 범위·sort·asOf·전체 대상의 firstPublishedAt(해당 snapshot의 대상 발행 글이 없을 때만 null)·글별 ID/제목/publishedAt/Unlisted 표시·views/reads 안전정수·nextCursor. 중복 ID 불가. 제목 길이는 기존 발행 문서 제한을 따르며 별도 통계 전용 제한을 추가하지 않는다. |
| 논리 데이터·상태·함께 확정할 효과 | AuthorStatsView 읽기. 대상 글 집합/순서·표시 정보·기간·수치를 같은 조회 snapshot으로 묶고 각 페이지의 현재 소유권/접근을 재검사한다. Lifetime 수치 nullable로 확대하지 않으며 미완료 집계는 완성된 0으로 꾸미지 않고 조회 불가/재시도 경계로 남긴다. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. Monthly/Lifetime 중 한쪽 실패는 성공한 다른 쪽 보존; Refresh시 각각 기존결과 제외/loading·실패한쪽만 Retry. |
| 검색·정렬·페이지 | Latest publishedAt DESC→ID ASC; views/reads 해당 수 DESC→publishedAt DESC→ID ASC. cursor는 작성자·sort·같은 대상/집계 snapshot에 결속. firstPublishedAt은 현재 페이지 최솟값이 아니다. 현재 FE는 전체 stories 배열의 최솟값·유일성·정렬을 검사하므로 페이지를 도입하면 source adapter가 같은 snapshot의 전체를 합성한 뒤 검증해야 한다. 후속 점진 로딩 계약 변경 시에도 기존 기간/순서/빈 결과 의미를 보존하고 재검토한다. |
| 외부 의존·관련 영향·상세 설계 | 원문 방문/개인 이력과 별도. 미집계 대응을 일별 null 정책과 혼용 금지. 인정을 거친 글별 누계/완료 조건 및 삭제·철회 중 snapshot 무효화/재시작 계약은 T05/T08 조건부로 남긴다. |

<a id="api-sta-003"></a>

## API-STA-003 — 측정 후보 입력 수신

`POST /v1/measurement-events`

요구·기능: [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001)

FE 사용 지점: [story-stats/createMockStoryStatsSource.ts](../../../FE/src/features/story-stats/createMockStoryStatsSource.ts) · [reading-history/ReadingHistoryProvider.tsx](../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 실제 측정 방식을 정한 뒤 필요한 조건부 endpoint. 로그인/guest 식별·허용 수집 범위는 T05. |
| 주요 입력·검증 | eventId·storyId·관찰 시각/시간 근거·본문 version 등 최소 측정 주장. 작성자 ID를 독자 신원으로 사용하지 않고 검증된 수집 문맥과 연결한다. 클라이언트 read=true/체류 초/총수 자체를 인정 사실로 신뢰하지 않음. 공개 5초/30초 정의를 검증할 시간 누적·관측 계약은 T05. |
| 성공 결과 | 접수/같은 전송의 중복 확인 상태. 접수는 View/Read 인정도 집계 완료도 아니다. 확정된 인정/집계 상태를 표현할 때에는 그 별도 근거가 필요하다. |
| 논리 데이터·상태·함께 확정할 효과 | MeasurementInput의 주장·MeasurementReceipt의 접수·RecognizedMeasurement의 검증된 인정 사실·StoryDayAggregate·AggregationCoverage의 완료 근거를 분리한다. 같은 전송 중복과 독자/일 기준 중복은 별도 검사. ReadingHistory 저장과 분리하며 원시 이벤트 전량 영구 보존이나 새 독자 공개 조회 API를 추가하지 않는다. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 같은 전송 재시도는 새 인정/증가를 만들지 않는다. 다른 전송이어도 독자/일 중복 검사가 필요하다. 조작/속도 제한·계정 전환의 늦은 입력·삭제/철회·늦은 측정/재집계·보존 뒤 재전송은 검증 문맥/세대와 함께 처리한다. 정확한 키/일 경계/허용 지연/폐기 규칙은 T05/T08. Refresh·본문 GET·알림 읽음·읽기 기록 변경을 측정 인정으로 쓰지 않는다. |
| 검색·정렬·페이지 | 이벤트 묶음 전송 필요/상한 T05/T08. |
| 외부 의존·관련 영향·상세 설계 | T05에서 서버 관측만으로 충분하면 이 endpoint 제거 가능. 현재 mock은 주입 수치만 집계하며 실제 이벤트 수집 미구현. 현재 실제 FE 호출 지점은 없고 명세의 실측 집계를 충족할 때의 추가 adapter 후보다. |

<a id="api-not-010"></a>

## API-NOT-010 — 설치 현재 세대 복구

`GET /v1/me/device-registrations/{installationId}`. REQ-NOTI-003·REQ-AUTH-004, FE 후속 native token adapter(현재 미구현). JWT+기기 proof로 현재 generation/version/state·본인 연결 여부·본인 pending challenge만 확인한다. 다른 계정 ID/token/nonce는 노출하지 않는다. GET은 등록/해제를 실행하지 않고 서버 상태 확인 후 더 높은 세대로 명령한다. NOT02/08 원본, OS/기기 보안 저장 및 Auth session과 연결한다. 오류·복구·정상 JSON은 [상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-010)를 따른다. NFR001~009 공통 적용.
