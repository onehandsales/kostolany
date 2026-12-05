# 서버 API 외 경계와 내부 처리

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**INT-04 후속 — 2026-12-04:** 사진 자동 만료·정리의 시간/소유권/재검증은 [보존 계약](../DB_API_DETAIL/CONTENT_ASSETS.md#retention)에 연결한다. active hold/준비 보호를 worker가 원자적으로 끝내기 전 GC가 단순 시각 비교로 건너뛰지 않는다. 늦은 외부 객체는 prefix inventory로 재조정한다.

[전체 윤곽](../API_OUTLINE.md) · [추적표](TRACEABILITY.md) · [검토](../../../TODO/API_OUTLINE_CHECKLIST.md)

<a id="n01"></a>

## N01 — 인증 공급자·앱 계정 경계

[REQ-AUTH-001](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-003](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) · [NFR-001](../FUNCTIONAL_SPEC/COMMON.md#nfr-001)

Supabase Auth/공급자 SDK가 OAuth·이메일 코드 요청/검증/재전송·세션 복원/갱신·현재 기기 로그아웃을 담당한다. 우리 /login·/otp·비밀번호 DB를 중복 설계하지 않는다. 가입 Google·Apple·이메일 3수단/로그인 X 포함 4수단과 이메일6자리 UI는 현재 계약이며 실제 공급자 활성화·OTP 템플릿·만료/횟수는 T01 검증 대상이다. provider identity와 Supabase sub, AppUser ID를 구분한다. 로그인 후 기존 화면으로 돌아가도 저장/댓글을 자동 재실행하지 않는다. Auth 성공과 앱 bootstrap 실패는 분리하여 ACC-002만 안전하게 재시도한다. 로그아웃 실패는 기존 세션 유지, 성공 후 A의 늦은 요청/캐시/기기 연결을 B와 분리한다. 이메일/가입 이름은 trim 후 빈값 거부, 이름 최대40 UTF-16·코드 숫자6자리. 코드 재전송은 새 challenge로 교체/입력 초기화, 만료·오입력·이전 challenge는 성공 거부. 이메일/이름 변경·뒤로/닫기·세션 변경은 이전 시도 무효화하며 입력 보존·실패 Retry를 구분한다. 실제 이메일 형식/한도·challenge 만료 수치와 재전송 제한은 공급자 T01에서 검증한다.

FE: [auth/createAuthStore.ts](../../../FE/src/features/auth/createAuthStore.ts) · [auth/types.ts](../../../FE/src/features/auth/types.ts)

서버 연결: [API-ACC-001](ACCOUNT.md#api-acc-001) · [API-ACC-002](ACCOUNT.md#api-acc-002) · [API-NOT-006](NOTIFICATIONS_STATS.md#api-not-006) · [API-NOT-007](NOTIFICATIONS_STATS.md#api-not-007) · [API-NOT-010](NOTIFICATIONS_STATS.md#api-not-010). Facebook/P01 제외를 적용한 연결이며 FE에 남은 Facebook 타입/버튼은 후속 구현 제거 대상이다.

<a id="n02"></a>

## N02 — 편집·선택·시트의 앱 내부 상태

[REQ-WRITE-001](../FUNCTIONAL_SPEC/WRITING.md#req-write-001) · [REQ-WRITE-002](../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-READ-002](../FUNCTIONAL_SPEC/READING.md#req-read-002) · [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004) · [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-003](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-MEM-002](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-002) · [REQ-MEM-004](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) · [REQ-DISC-002](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) · [REQ-STATS-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [NFR-002](../FUNCTIONAL_SPEC/COMMON.md#nfr-002) · [NFR-004](../FUNCTIONAL_SPEC/COMMON.md#nfr-004) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

서식·커서·드래그·선택·Undo/Redo stack·멘션 삽입·사진 경계 삭제·사진 복원·댓글 펼침·정렬 탭·미제출 시트·프로필 하위 Done·현재 설명 수준·통계 선택 일자·구매 welcome은 자체 API를 만들지 않는다. 최종 문서/프로필/목록 변경은 해당 도메인 명령에 반영한다. 편집 Undo와 목록 항목 Undo는 별개이며 후자는 LIB-009/010. 초안 재개 때 Undo stack을 서버에서 복원하지 않는다. 자동 저장 중간값과 발행 snapshot, 사진 임시 보유를 구분한다. 긴 본문/답글 추가 데이터는 COM-011~013 조회를 사용하고 펼침 상태만 로컬이다.

FE: [editor/editorModel.ts](../../../FE/src/features/editor/editorModel.ts) · [editor/StoryEditorScreen.tsx](../../../FE/src/features/editor/StoryEditorScreen.tsx) · [responses/ResponseCard.tsx](../../../FE/src/features/responses/ResponseCard.tsx) · [profile/ProfileEditorSheet.tsx](../../../FE/src/features/profile/ProfileEditorSheet.tsx)

서버 연결: [API-CNT-005](CONTENT_ASSETS.md#api-cnt-005) · [API-CNT-006](CONTENT_ASSETS.md#api-cnt-006) · [API-AST-005](CONTENT_ASSETS.md#api-ast-005) · [API-AST-006](CONTENT_ASSETS.md#api-ast-006) · [API-LIB-010](LIBRARY.md#api-lib-010) · [API-COM-011](COMMUNITY.md#api-com-011) · [API-COM-012](COMMUNITY.md#api-com-012) · [API-COM-013](COMMUNITY.md#api-com-013)

<a id="n03"></a>

## N03 — OS·브라우저·외부 목적지

[REQ-AUTH-006](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006) · [REQ-NOTI-003](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) · [REQ-SET-003](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-003) · [REQ-SET-004](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-004) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004) · [REQ-SHARE-001](../FUNCTIONAL_SPEC/SHARING.md#req-share-001) · [REQ-SHARE-004](../FUNCTIONAL_SPEC/SHARING.md#req-share-004) · [REQ-SOC-007](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · [REQ-MEDIA-004](../FUNCTIONAL_SPEC/MEDIA.md#req-media-004) · [NFR-006](../FUNCTIONAL_SPEC/COMMON.md#nfr-006)

Camera/Library 선택·클립보드·OS Share·카드 캡처/앨범 저장·알림 권한 조회/요청·설정 열기·아이콘 적용·웹사이트/정책/앱 평가 열기는 기기 adapter 책임이다. OS returned는 전달 완료가 아니다. 거부/취소/실패/미지원/재시도를 구분하며 최신 요청·계정에만 결과 반영한다. 설정 메뉴는 내부 안내→사용자 외부 열기→복귀 순서. 알림 진입/foreground는 권한 조회이며 자동 팝업 요청 아님. 아이콘은 실제 OS 결과 일치 확인·설치 단위, 로그아웃 자동 초기화 없음. 공유 카드 색상/미리보기는 로컬이고 임시 캡처와 사용자가 저장한 파일 수명을 분리한다. 서버 대상 권한/혜택 검사는 관련 API를 사용한다.

FE: [sharing/shareAdapter.ts](../../../FE/src/features/sharing/shareAdapter.ts) · [sharing/ShareCard.tsx](../../../FE/src/features/sharing/ShareCard.tsx) · [settings/settingsDestinations.ts](../../../FE/src/features/settings/settingsDestinations.ts) · [app-icon/createAppIconStore.ts](../../../FE/src/features/app-icon/createAppIconStore.ts)

서버 연결: [API-SHR-001](MEMBERSHIP_MEDIA.md#api-shr-001) · [API-SHR-002](MEMBERSHIP_MEDIA.md#api-shr-002) · [API-MEM-002](MEMBERSHIP_MEDIA.md#api-mem-002) · [API-AST-002](CONTENT_ASSETS.md#api-ast-002) · [API-NOT-006](NOTIFICATIONS_STATS.md#api-not-006)

<a id="n04"></a>

## N04 — Web 여섯 페이지·문의 메일

[REQ-WEB-001](../FUNCTIONAL_SPEC/WEB.md#req-web-001) · [REQ-WEB-002](../FUNCTIONAL_SPEC/WEB.md#req-web-002) · [REQ-WEB-003](../FUNCTIONAL_SPEC/WEB.md#req-web-003) · [NFR-006](../FUNCTIONAL_SPEC/COMMON.md#nfr-006)

현재 홈/Contents/Launch/Privacy/Terms/Support는 정적 React Web 자료이며 앱의 Story 목록 API와 자동 연결하지 않는다. 푸터 Kor/Eng·아이콘 테마는 브라우저 설정이다. 문의 폼 검증 후 mailto 또는 주소/본문 복사는 브라우저/메일 앱 작업이며 서버 접수 완료 표시나 SupportTicket을 만들지 않는다. 계정 삭제 요청 안내는 현재 정책 문구/연락 경로의 범위다. 정책/문의/스토어 실제 운영값은 T09에서 확인한다. Web 더미 콘텐츠를 실발행 데이터로 취급하지 않는다.

Web: [현재 앱 라우트](../../../Web/src/app/App.tsx) · [기능 명세/세부 근거](../FUNCTIONAL_SPEC/WEB.md)

<a id="n05"></a>

## N05 — 플레이어·다운로드·설치 캐시

[REQ-MEDIA-001](../FUNCTIONAL_SPEC/MEDIA.md#req-media-001) · [REQ-MEDIA-002](../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-MEDIA-004](../FUNCTIONAL_SPEC/MEDIA.md#req-media-004) · [REQ-MEM-009](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005) · [NFR-006](../FUNCTIONAL_SPEC/COMMON.md#nfr-006)

재생 위치·속도·미니/확장·seek·close·background 정지/수동 재개는 기기 플레이어 상태. 현재 논리 모델의 서버 음원 선택에 따라 카탈로그/음원 준비/결과 조회가 MED-001~003이다. 기기 전용 엔진은 이전 대안이며 현재 채택안이 아니다. 실제 15음성 매핑·긴 본문 합성 MM-P01과 기기 재생 검증은 여전히 잔여다. 다운로드 job 시작/취소/부분 완료/사본 remove/outdated/재시도·파일 검증은 설치+계정+목록 캐시 상태이며 /downloads/cancel 서버 업무 API를 억지로 만들지 않는다. 원본 snapshot/자격 자료는 MED-004/005. 받은 파일을 앱 재실행 후 읽을 수 있는지는 실제 기기 연동 검증 대상이다. 오프라인 상태에서 서버의 최신 철회를 즉시 안다고 주장하지 않고 T06에서 검증 자료/시간/재조정 프로토콜을 정한다.

FE: [listening/createListeningStore.ts](../../../FE/src/features/listening/createListeningStore.ts) · [downloads/createDownloadStore.ts](../../../FE/src/features/downloads/createDownloadStore.ts) · [app-icon/createAppIconStore.ts](../../../FE/src/features/app-icon/createAppIconStore.ts)

서버 연결: [API-MED-001](MEMBERSHIP_MEDIA.md#api-med-001) · [API-MED-002](MEMBERSHIP_MEDIA.md#api-med-002) · [API-MED-003](MEMBERSHIP_MEDIA.md#api-med-003) · [API-MED-004](MEMBERSHIP_MEDIA.md#api-med-004) · [API-MED-005](MEMBERSHIP_MEDIA.md#api-med-005) · [API-MEM-002](MEMBERSHIP_MEDIA.md#api-mem-002)

<a id="n06"></a>

## N06 — 정적 사전·미지원·범위 제외

[REQ-MEM-012](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012) · [REQ-SET-003](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-003) · [REQ-SOC-004](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-WEB-003](../FUNCTIONAL_SPEC/WEB.md#req-web-003) · [NFR-009](../FUNCTIONAL_SPEC/COMMON.md#nfr-009)

대명사 사전·아이콘8종·일부 정책 안내는 앱 정적 자료가 가능하다. 회원 혜택 설명만 있는 작가 정산/Mastodon/도메인/Publication 생성은 새 실행 API가 아니다. 미수록 박수 전체 명단·재생 Queue/AirPlay·초안 목록 직접 삭제·발행 후 글 편집/삭제·Reading history Undo·새 paywall·무료 횟수·AI/RSS 생성·지원 접수 테이블·계정 탈퇴/삭제 실행·Web 유료 결제를 이번 API로 추가하지 않는다. 이 제외는 기능 삭제 결정이 아니라 현재 명세의 재현 범위다.

FE: [profile/profileValidation.ts](../../../FE/src/features/profile/profileValidation.ts) · [membership/MembershipSheet.tsx](../../../FE/src/features/membership/MembershipSheet.tsx)

서버 연결: [API-MEM-001](MEMBERSHIP_MEDIA.md#api-mem-001) · [API-CNT-001](CONTENT_ASSETS.md#api-cnt-001)

<a id="internal"></a>

## 서버 내부 유스케이스

아래는 공개 앱 HTTP API가 아니라 application/worker 책임이다. 영역5에서 SYS02 outbox를 채택했고 발송/집계의 구체 계약은 [상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md)를 따른다. 실제 일정·발생/측정 정책은 NS-U01/02 조건부이며 별도 queue 제품은 추가하지 않는다. 업무 확정과 외부 효과의 실패/재처리 근거는 보존한다.

<a id="int-01"></a>

### INT-01 — 확정 업무 이벤트→알림함

COM-002/009/014/017, LIB-008/015, CNT-006 등 확정 결과가 알림 후보 입력이다. Notification eventId/recipient 중복 방지, 현재 지원 target만 전달. 실제 어떤 행동을 어떤 활동 알림으로 만들지·tailored 선택·자기 알림 제외 등 미확정 조건은 T05. 모든 버튼 누름이 자동 알림이라는 정책을 만들지 않는다. 확정 전 외부 전송 없음.

<a id="int-02"></a>

### INT-02 — 구독 검증·재동기화·누락 복구

MEM-004/006/008/009 입력과 공급자 재조회. 검증 증거→VerifiedTransaction/Subscription→현재 entitlement version. 웹훅 수신/앱 시도/거래 식별을 분리하고 역순·중복·누락을 재처리한다. 구체 scheduler/queue/ack/재시도 수치는 T03/T08; 클라이언트 admin endpoint 불필요.

<a id="int-03"></a>

### INT-03 — Push/email 전송·Digest 편성

NotificationPreference·Follow의 개별 작가 writerEmailEnabled·DeviceRegistration·현재 접근·발송 이벤트 검증. 별도 WriterEmailSubscription 원본을 중복 생성하지 않는다. 외부 전송 시도/응답 유실/중복 제어와 DigestIssue/Entry 편성은 서버 운영 책임. 알림함 생성/발행/전송을 같은 성공으로 취급하지 않음. 공급자·스케줄·tailored 산정 미확정 T05.

2026-12-05 영역5 재검증: delivery.prepare는 정책/목적지와 고정 payload/hash를 queued와 함께 확정한다. 내부 후속 작업 producer에는 notification/analytics가 포함된다. 활동 push의 notificationId와 Digest push의 issueId는 서로 다른 현재 권한 조회를 사용하며 Digest 발행을 활동 알림 생성으로 강제하지 않는다. [발송 상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#dispatch). 원본에 없는 편성/수신 정책은 추가하지 않았다.

<a id="int-04"></a>

### INT-04 — 자산 정리·보류 회수

Profile/DocumentReference를 원본으로 AssetReference 사용 투영과 임시 Hold를 조회, 참조/Undo/제출 보호가 사라진 자료만 정리 후보. DB 실패·파일 삭제 실패·동시 참조 생성은 재검증/재처리. retention/고아 판정/업로드 보안은 T02/T06/T08.

<a id="int-05"></a>

### INT-05 — 통계 인정·집계·검색/피드 투영

측정 주장/접수→검증된 인정 사실→StoryDayAggregate→AggregationCoverage에 의한 공개 가능 범위를 분리한다. 공개 5초/30초·사용자/일 중복 제거를 채택하되 전송 dedup과 독자/일 dedup·글별→작가 합산 가능 조건·수집 완료 근거는 [통계 경계](NOTIFICATIONS_STATS.md#stats-contract)를 따른다. 개인 이력과 수명 분리. public/private·Block/HiddenStory 변경을 query 접근 검사에 반영하고 비동기 색인 지연이 접근 허가가 되지 않도록 한다. 재집계/색인 복구/페이지 안정성 T05/T08.

2026-12-05 영역5의 기존 연결 기록(이번 4단계에서 최종 수집 키를 확정하지 않음): STA003의 visitId/sequence는 조건부 ANA03에 최소 재처리 근거로 연결한다. 인정 사실 watermark만으로 미판정 입력/수집 단절의 완료를 선언할 수 없어 NS-F21은 기술 잔여와 원본 미확인 범위를 함께 유지한다. [측정·집계 상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#aggregation). History 삭제·알림 읽음은 측정/통계 삭제·증가 명령으로 바꾸지 않는다.
