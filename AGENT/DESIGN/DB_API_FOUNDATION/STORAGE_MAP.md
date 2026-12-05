# 데이터 저장 위치·원본·파생값

**6사안 보완 — 2026-12-05:** 현재 저장 구조73개·조회 구조7개·HTTP115개. 추가3개는 AUD03 음원 분할, ANA06 작성자별 영속 순번, ANA07 집계 입력 cut이다. [기술 계약](../DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)에 소유·권한·수명·조건부 범위를 기록했다. 아래 70개는 직전 통합 이력이다.

**영역5 현재 배치 — 2026-12-04:** [DB 상세](../DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md)의 NOT01~08·ANA01~05·SYS02를 PostgreSQL에 배치한다. ANA03/04는 측정/보존 정책 조건부, SYS02는 채택했다. ANA05는 원본 글의 snapshot 파생 구조다. 기기 proof/generation은 보안 저장소, OS 권한은 OS, UI 선택은 화면, 원격 결과는 공급자 원본이다. Auth/Storage에 알림·통계 중복 원본을 만들지 않는다. 아래 SYS02 조건부 설명은 변경 전 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 상세 반영 — 2026-12-04:** [목록·소통·탐색·공유](../DB_API_DETAIL/LIBRARY_COMMUNITY.md)에 현재 컬럼·DTO·소유권·Undo/삭제 경계를 구체화했다. 서버 작업 수명 DB-LIB-09/API-LIB-023과 CAT-05의 문맥별 배치가 추가됐다. 기존 후보는 검토 출발점이며 최신 계약/검토는 이 상세와 [체크리스트](../../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)를 따른다.

**파일 상세 연결 — 2026-12-04:** [파일 준비·참조·정리](../DB_API_DETAIL/CONTENT_ASSETS.md#assets)는 PostgreSQL의 보호/명령 원본, private Storage의 staging/final, 외부 사진의 hotlink, 기기/편집 세션 상태를 구분한다. QRY-01은 확정 참조·active hold뿐 아니라 준비의 임시 보호도 검사한다. 방치 보호 자동 만료·기기 복구·최소 표식 수명은 [후속 보존 계약](../DB_API_DETAIL/CONTENT_ASSETS.md#retention)에 정했다. active 보호는 만료 worker의 원자 종결 전까지 GC에서 유효하며 실제 Storage 설정은 변경하지 않았다.

[공통 기준](../DB_API_FOUNDATION.md) · [전체 구성표](TABLE_CATALOG.md) · [양방향 추적](TRACEABILITY.md) · [검토 기록](../../../TODO/DB_API_FOUNDATION_CHECKLIST.md#review-evidence)

아래 객체 이름은 [DATA_MODEL](../DATA_MODEL.md)의 논리 이름을 보존한다. DB 행과 1:1이 아닌 항목은 합침/분리/조회/비서버로 명시한다. PostgreSQL은 업무 메타데이터의 원본이며 Supabase Auth가 물리적으로 같은 PostgreSQL을 쓰더라도 관리 책임과 쓰기 통로를 분리한다. 기기/화면 상태를 Spring DB로 옮겨야 현재 기능이 완성되는 것은 아니다.

## 논리 객체 → 저장 위치

| 논리 객체·기능 | 원본 위치·구성 후보 | 파생값·캐시·수명 경계 |
| --- | --- | --- |
| 인증 사용자·provider identities·challenge·refresh session | **Supabase Auth**; 업무 연결은 DB-ACC-01 | 앱에는 공급자 SDK의 안전한 세션 저장만. 비밀번호/OTP/token DB 중복 없음; issuer/sub와 provider identity 구분 |
| AppUser | PostgreSQL DB-ACC-01 | provider profile/email 자동 복사·병합 없음; JWT 검증 결과는 요청 문맥 |
| Profile | PostgreSQL DB-ACC-02, 사진 메타 DB-AST-01·실파일 Storage | 폼/대명사/사진 하위 Done은 화면 초안, 최종 Save 후 원본 변경 |
| OnboardingProgress | PostgreSQL DB-ACC-03 | showWelcome/showMembership/알림선택은 진행값. 관심사는 Follow 원본; OS 알림 허용은 OS 원본 |
| DisplayPreference / ReadingPreference | PostgreSQL DB-ACC-04/05 | guest 기본값은 기기, 현재 글 수준·미제출 시트는 세션. guest값 자동 회원 이관 정책 없음 |
| ExternalConnection — 범위 제외·보관 | 신규 서버 저장 없음; DB-ACC-06/07 제외 | Facebook 전체 제외 결정. 기존 FE 모의 상태는 후속 제거 대상이며 다른 인증 제공자의 Auth identity 저장과 별개 |
| Publication / PublicationWriteAccess | PostgreSQL DB-CAT-01/02 | 권한 선택 목록은 조회 projection. 별도 허가 신청/관리 UI/워크플로 테이블 없음 |
| Topic / RelatedTopic | PostgreSQL DB-CAT-03/04 | 관련 토픽의 방향·순서는 저장; 대명사/아이콘 같은 정적 사전과 구분 |
| DiscoveryPlacement | PostgreSQL DB-CAT-05 | Featured·고정·추천 등의 선택/순서 원본. 유저 클릭로그/ML 학습 원본을 자동 추가하지 않음 |
| Curation | PostgreSQL DB-CAT-06 및 topic 연결 DB-CAT-07 | public StoryList를 참조; 미리보기 선정 순서는 placement, 실제 list 항목순서는 ListItem. 리스트 복제 없음 |
| Draft / DraftTopic | PostgreSQL DB-CNT-01/02 | 현재 최신 문서·옵션 원본. 문서의 schemaVersion·편집 documentVersion과 DB 저장 mutationVersion을 구분하며 documentVersion 컬럼을 두면 payload의 검증된 투영. 화면 IME/선택/Undo는 세션. 처음 빈 editor는 아직 저장된 draft 아님 |
| PublishReceipt | PostgreSQL DB-CNT-07 | draft당 최종 Story/revision 결과; Draft 본문 정리 여부와 terminal 증거 수명 구분 |
| Story / PublishedRevision / LevelContent / StoryTopic | PostgreSQL DB-CNT-03/04/05/06 | identity/공개 범위·불변 문서·선택적 수준별 표현을 구분. UI fixture 출처별 표시를 보존하되 콘텐츠 타입별 별도 DB를 강제하지 않음 |
| 보관 본문 강조·발췌·카드 축약 수치 | 현재 FE 정적/seed 표시 자료. 서버 재현 시 Story/revision의 출처별 표시 메타 또는 query fixture 경계([현재 본문 자료](../../../FE/src/features/article/data/referenceArticleContent.ts), [카드 타입](../../../FE/src/features/feed/types.ts)) | 실제 개인 Highlight/반응 원본으로 변환하지 않음. 미수록 원문/댓글을 채우거나 임의 타인 강조 집계 정책을 만들지 않음. 서버로 옮길 필드와 fixture 유지 범위는 콘텐츠 상세에서 명시 |
| DocumentReference | PostgreSQL DB-CNT-08 | 문서의 사진/멘션 발생 위치·FK. 본문 JSON과 원자 검증. 같은 asset 여러 occurrence 허용 |
| Asset | PostgreSQL DB-AST-01의 소유/출처/검증 메타 + **Storage** 또는 검증된 외부 공급자의 바이너리 | signed URL은 일시 접근 자료, 영속 파일 identity가 아님. 준비/완료/hold는 DB-AST-02~04 |
| AssetReference | **조회 QRY-01**, Profile/DocumentReference에서 파생 | 독립 사용처 원본 테이블 없음; hold까지 합쳐 안전한 정리 판정 |
| StoryList / ListItem | PostgreSQL DB-LIB-01/02 | bookmark/saved 표시 QRY-02; 독립 Bookmark flag 없음. Reading list는 user당1, Publication owner 별도 XOR |
| SavedList | PostgreSQL DB-LIB-03 | 타인 목록 참조; 글 복사 아님. 비공개/삭제 후 inactive 경계는 남길 수 있으나 저장 표시 자동 부활 없음 |
| ListItem 제거/Undo | PostgreSQL DB-LIB-04 + 목록 version/incarnation | 메모/인접/index snapshot은 특정 제거 수명만. 창의 Undo banner 자체는 세션 |
| Highlight | PostgreSQL DB-LIB-05 + DB-LIB-07 집합 version | 당시 quote/title/author snapshot은 의도된 개인 원본, 현재 Story 표시 캐시와 다름. 선택 위치는 본문표현과 결속 |
| ReadingHistory | PostgreSQL DB-LIB-06 | user/story별 최신 방문; 목록/Viewed는 파생. 접근 불가면 제목 숨김; 통계 사실 아님 |
| HistoryMutationBoundary | PostgreSQL DB-LIB-07의 clear 세대 + DB-LIB-08 글별 경계, 필요한 DB-SYS-01 | 활성 이력이 없어도 삭제 이전 요청과 실제 새 방문을 구별. 방문 전량이력 보관 아님 |
| Follow | PostgreSQL DB-COM-01 | writerEmailEnabled는 writer 관계 안에 포함. 별도 Interest/WriterEmailSubscription 원본 없음 |
| Mute / Block / HiddenStory | PostgreSQL DB-COM-02/03/04 | 개인 필터 원본; Follow 보존. 목록/글/댓글 필터 적용 맥락은 기존 API 계약; 공통 전역숨김으로 합치지 않음 |
| ClapContribution | PostgreSQL DB-COM-05 | 합계 QRY-07; counted 0..50. 신규 tap/재전송/내 전체 기여 Undo 구분 |
| Discussion | PostgreSQL DB-COM-06 | 없는 상태의 open은 조회 기본값. owner는 대상Story/List에서 도출; 독립 owner 필드 이중원본 없음 |
| Response / ResponseQuote / ResponseReaction | PostgreSQL DB-COM-07/08/09 | 삭제 자리/작성자/자식 보존; quote는 생성 시 고정된 snapshot. 반응수·답글수는 조회, 펼침상태는 세션 |
| Report | PostgreSQL DB-COM-10 | 신고와 선택Block의 원자적 확정/명령 증거. report-operation API 때문에 동일 원문 별도 테이블 복제 안 함 |
| ProductOffer | PostgreSQL DB-MEM-01의 검증 매핑, 실제 상품/가격 계약은 **Apple/Google 공급자** | 로컬 표시가격/플랜선택은 세션; 판매가/결제성공 원본으로 사용 안 함 |
| PurchaseOperation / VerifiedTransaction / Subscription / ProviderEvent | PostgreSQL DB-MEM-02/03/04/05; 실제 거래 사실 검증은 공급자 | 사용자 소유권·검증 적용상태 원본과 외부사실 구분. 단일 UI tier에 거래이력 손실 금지; 복원 DB-MEM-06 |
| MembershipAccount / SubscriptionItem / ReconciliationItem | PostgreSQL DB-MEM-07/08/09 | 구매자 결속·현재/예약 상품·부분 복원 결과. Auth/클라이언트 tier 복제 아님 |
| EntitlementView | **조회 QRY-03**, 검증 Subscription/Transaction 기반 | 캐시를 두면 기준version/검증시점·만료/환불 동기화 필요. 공개 작가의 멤버십 표시/회원 이력도 비밀거래를 제외한 검증 projection으로 제공. 별도 app_user.tier 원본 없음 |
| ShareAddress | **조회 QRY-06** + 운영 도메인 설정 | Story/구절·작가·Publication·Topic·공개 목록에서 파생. 일반 주소 매번 저장 안 함. 공유 클릭 로그/전달확인 테이블 없음 |
| FriendLinkGrant | PostgreSQL DB-SHR-01 | 발급명령/grant/검증 근거와 기존 URL 복구 근거. digest만으로 token을 복구할 수 없으므로 고정 payload·키 버전 기반 재구성 또는 보호된 token 자료가 필요. 임의 만료·회수·무료읽기 횟수 정책 없음 |
| QuoteShareValue / ShareImageFile | **화면 세션 / 기기 임시파일**, 사용자가 저장한 이미지는 앨범 | 색상/캡처파일이 서버 Story 원본 아님. 임시파일 정리와 사용자 저장본 삭제 구분 |
| NotificationPreference | PostgreSQL DB-NOT-01 | 한필드 하나의 제한된키·값·version. 통합 응답은 projection; FE 전체snapshot을 전체 PUT로 바꾸지 않음 |
| DeviceRegistration | PostgreSQL DB-NOT-02의 수신자/설치 세대, **OS** 실제 권한/현재토큰 | 두기기별 권한은 별개. 공급자 token의 갱신/수신실패와 선호설정 별개 |
| Notification / NotificationTarget | PostgreSQL DB-NOT-03에 **병합** | 현재 다섯 종류의 actor는 필수이며 수신자/대상 소유자와 구분. typed target+현재접근 검증. notification readAt은원본; unread count는파생. 알림함은발송성공증거아님 |
| DeliveryAttempt | PostgreSQL DB-NOT-04 + 발송 공급자 결과 | 외부전송후 응답유실·재시도·중복 비용 추적. 일반 로그와 분리된 최소기록 |
| DigestIssue / DigestEntry | PostgreSQL DB-NOT-05/06 | 발행분과편성순서원본. 최신10개는 조회범위; 예전호/원문을무조건10일뒤삭제안함 |
| AudioResource | **PostgreSQL DB-AUD-01/02 + private Storage/공급자** | 영역4 서버 방식 채택. 정확한 contentVersion/voice/resource generation으로 준비, 영구재생이력 아님 |
| 음성 목록 | **엔진/공급자 카탈로그·검증된 설정**, 필요시 캐시 | MED001은 사용 가능한 voice 조회이며 DB-AUD-01/02의 준비/음원 행을 전제로 하지 않음. 서버 방식이면 현재 자격 QRY-03 검사, 온디바이스면 N05 |
| PlaybackSession | **기기 플레이어/화면 세션** | 위치·속도·voice선택·미니/확장·일시정지. 이전/다음 큐 등 미지원 기능 서버화 금지 |
| DownloadManifest / DownloadEntry | **기기 영속 저장**: 설치+계정+목록/version·파일검증·부분완료/job | MED004/005는 원본/혜택 snapshot 공급. server download job/table없음; 앱 재실행 파일읽기는 미래 실제검증 |
| InstalledAppState | **OS/설치 기기** | 권한·아이콘 실제적용이 원본. user프로필 단일아이콘으로 모든기기 덮지 않음; 로그아웃 자동초기화없음 |
| MeasurementInput | **검증 입력 계약**; 중복/인정 근거는 조건부 DB-ANA-03 또는 동등한 처리저장 | 서버 관측만으로 충분하면 STA003 제거 가능. 무조건 모든 원시이벤트 저장하는 테이블 아님. guest·실제 View/Read 정의 T05; history·박수로 대체안함 |
| StoryDayAggregate / AggregationCoverage | PostgreSQL DB-ANA-01/02 **집계/완료 근거** | 원시내용과중복저장아님. 완성0·미집계 null 구분; 상세화시 병합가능하지만 완료증거 생략불가. 원본 보존 범위의 재집계와 그 밖의 checkpoint/백업 복구 근거는 T05/T08에서 함께 확정 |
| AuthorStatsView | **조회 QRY-05** | 본인 public/unlisted 글, UTC기간. 선택월/일은세션. Lifetimeint·Monthly일별null/정수 의미보존 |
| Search/FeedView | **조회 QRY-04**, 원본각영역+개인관계 | FTS/캐시/물리화는 성능근거 뒤 선택, 독립원본아님. 캐시지연으로 private/blocked자료 허용금지 |
| 공통 명령결과 / 업무 후속 전달 | PostgreSQL DB-SYS-01 및 **조건부 DB-SYS-02** | 모든 HTTP요청/클릭에 행강제없음. 전문receipt가 있는 경우 참조, 중복 원문없음. 명령 판정 자료에는 body뿐 아니라 정규 대상·행동·기대 version/세대도 결속([BASE-05](../DB_API_FOUNDATION.md#base-05)) |
| Web 브라우저/정적 파일 | **현재 Web 코드/정적 데이터·브라우저 설정·메일 앱** | Story DB 연동으로 자동승격없음. 문의·삭제안내는 mailto/복사이지 서버접수/삭제실행 아님 |

위 ID의 역할/키/관계와 API/요구 역방향은 [구성표](TABLE_CATALOG.md)에 한 번만 정의한다. 실제 DB 스키마의 존재를 주장하지 않는다.

<a id="non-server"></a>

## 서버 저장이 필요 없는 범위

| 경계 | 서버에 저장하지 않는 것 | 필요한 연계 |
| --- | --- | --- |
| N01 인증 SDK | 비밀번호·OTP challenge·토큰 재발급 로직을 앱 업무DB에 복제하지 않음 | Auth 성공 후 앱 bootstrap, 사용자프로필·연결조율·기기수신자만 서버영역 |
| N02 편집/화면 | 커서·IME·선택·Undo/Redo stack·사진경계모드·미제출토픽/Publication/Save to·댓글펼침·검색어·정렬탭·통계선택·구매welcome | 최종문서/참조·부모Save·실제변경만 해당 API; 사진Undo보호는Hold. 목록항목Undo는영속receipt와별개 |
| 외부 사진 검색 | AST001의 공급자 검색 결과는 자체 asset 행 생성 없이 반환 가능. 실제 선택/준비 후 필요한 메타데이터만 저장 | Unsplash 실제 계약/출처는 T02; fixture 검색을 실제 외부 연동으로 주장하지 않음 |
| N03 OS/외부 | 권한팝업·설정열기·Clipboard·OS Share·캡처/앨범·앱평가·웹링크열기·아이콘적용결과 | 서버대상/혜택은검증. OS returned는전달성공아님. 계정/요청세대확인 |
| N04 Web | 홈/Contents/Launch/Privacy/Terms/Support·Kor/Eng·테마·문의초안/mailto·삭제주제안내 | 출시운영값 T09. SupportTicket·계정삭제요청테이블 없음 |
| N05 기기미디어 | 재생위치/속도·다운로드시작/취소/부분파일·파일제거·outdated·설치아이콘 | 원본snapshot/현재자격은 서버; 새 서버재생이력·download job 없음 |
| N06 정적/미지원 | 대명사사전·아이콘8종·정책안내·설명만있는혜택·미지원기능 | 현명세의전체재현범위유지; payout/Publication운영/AI/RSS/paywall/HistoryUndo 등 새DB없음 |

경계 원본: [N01~N06](../API_OUTLINE/BOUNDARIES.md). 로그아웃·계정전환 때 민감 캐시/요청결과는 계정으로 격리하고 영속 다운로드는 설치+계정으로 식별한다. 캐시를 지웠다는 이유로 서버데이터를 삭제하지 않고, 서버삭제가 오프라인기기에 즉시 알려진다고 주장하지 않는다.

## 조건부 구조와 결정 시점

| 후보 | 필요한 조건 | 조건이 성립하지 않을 때 | 다음 책임 |
| --- | --- | --- | --- |
| DB-AUD-01/02 — 채택 | 영역4에서 서버 준비/음원으로 선정 | 온디바이스 대안은 비교 후 미채택 | MM-P01 voice 매핑/대형 입력·실제 합성은 잔여 |
| DB-ANA-03 | 측정인정·중복배제·재처리에 별도 최소증거 필요 | 동등한 검증/중복저장 프로토콜 사용. 수신 API가 무검증 count증가로 변하는 것은 불가 | T05 측정계약/개인정보·T08 보존 |
| DB-SYS-02 | 업무확정 후 실패해도 반드시 이어져야 하는 외부/비동기효과 | 같은 DB transaction의 동기효과로 충분하면 없음 | T05/T08 전달/worker/실패복구 |
| 별도 검색색인·materialized view | 현실적 query 측정으로 병목이 확인됨 | 기본 query DTO/view | T05/T08 필터·권한·복구·인덱스 |
| ProviderEvent↔VerifiedTransaction 연결 보조표 | 공급자 한 event가 여러 거래/적용결과와 연결되고 개별추적이 필요함 | 현재 event의 subscription/result 참조로 충분하면 추가 안 함 | T03 실제 payload/적용수명 |
| Asset 정리 작업 보조표 | 후보상태+직접재시도로 불충분한 비동기 정리 필요 | Asset/preparation/hold 상태에서 재시도 추적 | T02/T08 파일삭제경합/재처리 |

조건부 구조는 누락이 아니라 선택의 근거와 대안을 남긴 항목이다. 공통 기준 당시에는 전체 컬럼·구체 TTL·처리수치를 확정하지 않았으며 이후 작성한 각 영역 상세의 선택/보존 계약이 해당 범위의 현재 원본이다. 데이터 수명/사용자 권리를 바꾸는 조건은 기술선택으로 자동승인하지 않는다.

<a id="internal-storage"></a>

## 내부 처리와 원본 연결

아래 INT 연결은 공개 HTTP 요청의 읽기/쓰기 목록과 구분한다. 내부 전용 후보도 요구사항에 직접 연결하며, 연결 수를 맞추기 위해 조회 API가 내부 기록을 읽거나 변경한다고 표시하지 않는다. 각 INT의 실제 입력/권한 계약은 [기존 내부 유스케이스](../API_OUTLINE/BOUNDARIES.md#internal)를 따른다.

| 기존 내부 유스케이스 | 쓰기 소유·참조 | 확인할 불변식 |
| --- | --- | --- |
| INT-01 확정사건→알림함 | 각업무 원본/선택 outbox → DB-NOT-03 | 어떤행동을 실제알림으로만들지는 T05; event/recipient중복방지; 확정전알림금지 |
| INT-02 구독 검증/복구 | DB-MEM-02~06 → QRY-03 | 외부승인·서버반영분리, verified효력기준·역순복구 |
| INT-03 발송/Digest | DB-NOT-01/02·DB-COM-01·현재접근 → DB-NOT-04~06 | 선호·작가이메일·현재수신자검사; 발행과전송성공분리 |
| INT-04 파일 정리 | QRY-01+DB-AST-01~04 → asset상태/외부파일 | 현재참조/Undo/제출 보호. 새 참조와 정리 확보는 같은 자산 상태를 원자적으로 검사; 외부 삭제 실패/불명 재처리. 상세 [BASE-08](../DB_API_FOUNDATION.md#base-08) |
| INT-05 집계/검색투영 | 측정계약→DB-ANA-01/02·QRY-04/05 | 개인이력독립·미집계보존·조회권한현재검사. 검색은 현 원본에서 재생성, 통계는 보관 근거 범위 내 재집계와 그 밖의 집계 복구를 구분([BASE-09](../DB_API_FOUNDATION.md#base-09)) |

## 영역3 상세 저장 보완

PostgreSQL: LIB-01~09·COM-01~10·SHR-01와 기존 CAT/SYS. 보관 표시 JSON은 ACC-02/CAT-01/03/CNT-04/LIB-01 소유에 한정한다. count/bookmark/public profile/card/search는 원본의 query이며 중복 원본 테이블이 아니다. Supabase Auth는 세션 원본이며 account 읽기 adapter만 auth.sessions를 확인하고 업무 FK cascade를 두지 않는다. Storage의 사진은 AST 경계를 그대로 사용한다.

기기/배포 bundle: Explore 칩 라벨과 미수록 Staff Pick 조각, 검증 avatar bundle, 캡처 임시파일/앨범·Web 전달. 화면 세션: SaveTo 선택·정렬 초안·검색/탭/scroll·답글 펼침·Share 색상/ready. scopeId는 작업 수명 식별자만 서버에 결속하며 해당 UI 상태 전체를 저장하지 않는다. [scope/삭제 수명](../DB_API_DETAIL/LIBRARY_COMMUNITY.md#undo)은 사진 보유 임대와 다르다.

## 6사안 내부 구조 추가 추적

| 구조 | 근거·원본 책임 | 연결 |
| --- | --- | --- |
| DB-AUD-03 audio_segment | 긴 본문 전체 재생·불명 합성 결과 복구. media 소유, 원본 revision에서 파생 | MEDIA-001·MEM-009·NFR-005/007 → MED-002/003 → AUD02/03 |
| DB-ANA-06 measurement_author_state | purge 뒤에도 입력/인정/보고서 순번을 재사용하지 않음. analytics 소유 | STATS-001/002·NFR-003/007 → STA-001~003 → ANA03/04/06 |
| DB-ANA-07 measurement_intake_cut | 인정 사실과 접수/수집 완료를 구별. analytics 소유 | STATS-001/002·NFR-003/007 → STA-001~003 → ANA02/03/06/07 |

새 화면·공급자 API·SQL view는 추가하지 않는다. 물리 구조의 자세한 제약/컬럼은 각 영역 DATABASE 문서와 통합 DDL, 기계 추적은 validation/traceability.json을 따른다.
