# 백엔드 공통 기반·계정·관계·읽기·목록 API

**인증·계정 FE 연결 첫 묶음 — 2026-12-15.** FE adapter→Auth 대역→Spring/PostgreSQL 계정 복구를 격리 검증하고 Session pooler 계정 형식·migration CA 설정을 보완했다. 사용자 승인 후 원본 V1~V5를 실제 Supabase에 적용하고 제한 runtime 계정으로 Mac Spring을127.0.0.1:8080에서 실행했다. 실제 휴대폰 로그인·기기 확인은 남아 있다. [현재 인계·설정 보존·서버 재시작](../TODO/CURRENT_WORK_HANDOFF.md)과 [실행 범위·실제 연결 잔여](../TODO/FE_AUTH_ACCOUNT_CONNECTION_RESULT.md)를 참고한다. 이전929개와 이번 대상149개 검사를 구분한다.

**R01 후속 — 2026-12-15.** 승인한 V5 확장으로 멤버십 구독별 주기 재검증과 Apple 통지/거래 이력 복구를 구현했다. [R01 설계·실패 보존·새 검증·운영 잔여](../TODO/BACKEND_MEMBERSHIP_REFRESH_RESULT.md)를 최신 후속으로 사용한다. 최종929개 검사 통과와 제품 API115개 유지를 확인했다. 두 worker는 기본 비활성이며 실제 공급자·운영 적용은 별도다. 아래 전체 검수의 R01 미구현 표기는 수정 전 이력이다.

**서비스7 백엔드·DB 전체 재검수 — 2026-12-15.** [전수 목록·규칙 추적·결함 재현과 수정·이번 실행](../TODO/BACKEND_DB_FULL_REVIEW_RESULT.md#backend-db-full-review-20261215)을 현재 검수 원본으로 사용한다. 아래 기능별 수치는 각 실행 당시의 이력이며, API 등록·격리 검증과 조건부 정책·실제 운영 연결의 완료 여부를 구분한다. 멤버십 주기 재조회·Apple 누락 이력 보충의 구현 누락 R01은 별도 설계/구현 잔여로 추적한다. 사진 준비 소진 경보의 추가 재검토는 같은 결과 문서 K절에 보존한다.

**서비스7 마흔다섯 번째 묶음 — 2026-12-15.** 읽기 관찰 후보의 조건부 접수·중복 복구와 정책 미설정 차단을 기록한다. [STA-003 구현과 격리 검증](../TODO/BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-20261215) · [커밋 전 재검토](../TODO/BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-precommit-20261215)

**서비스7 마흔네 번째 묶음 — 2026-12-15.** 작성자 월간 완료일, 고정 누적 집계 세대와 소유권 재확인을 기록한다. [STA-001·002 구현과 격리 검증](../TODO/BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-20261215) · [커밋 전 재검토](../TODO/BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-precommit-20261215)

**서비스7 마흔세 번째 묶음 — 2026-12-14.** Digest 최근 발행분·선택 호 조회와 페이지별 현재 접근을 기록한다. [NOT-008·009 검증](../TODO/BACKEND_DIGEST_RESULT.md#digest-reads-20261214) · [커밋 전 재검토](../TODO/BACKEND_DIGEST_RESULT.md#digest-reads-precommit-20261215)

**서비스7 마흔두 번째 묶음 — 2026-12-14.** 알림 기기 등록·소유 확인, 해제 및 현재 세대 복구를 기록한다. [NOT-006·007·010 구현과 격리 검증](../TODO/BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-20261214) · [커밋 전 재검토](../TODO/BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-precommit-20261214)

**서비스7 마흔한 번째 묶음 — 2026-12-14.** NOT-004·005의 수신 선호 17개와 필드별 버전, 같은 명령의 결과 복구를 기록한다. [알림 수신 선호 구현과 격리 검증](../TODO/BACKEND_NOTIFICATION_PREFERENCES_RESULT.md#notification-preferences-20261214) · [커밋 전 재검토](../TODO/BACKEND_NOTIFICATION_PREFERENCES_RESULT.md#notification-preferences-precommit-20261214)

**서비스7 마흔 번째 묶음 — 2026-12-14.** 알림함·미읽음 조회, 현재 목적지 검증, 같은 세션의 읽음 확정과 명령 복구를 기록한다. [NOT-001~003 구현과 격리 검증](../TODO/BACKEND_NOTIFICATION_INBOX_RESULT.md#notification-inbox-20261214), [커밋 전 재검토](../TODO/BACKEND_NOTIFICATION_INBOX_RESULT.md#notification-inbox-precommit-20261214)

**서비스7 서른아홉 번째 묶음 — 2026-12-14.** 목록 전체 지문, 현재 자격과 ES256 grant, 파일 완전성 및 늦은 서명 재검증을 기록한다. 검증한 키와 배포 파일 자료는 `app.offline-grants`와 `app.offline-bundles`에서 연결한다. [MED-004·005 구현](../TODO/BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-20261214), [커밋 전 재검토](../TODO/BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-precommit-20261214)

**서비스7 서른여덟 번째 묶음 — 2026-12-14.** [MED-002·003 음원 준비와 재생 권한](../TODO/BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-20261214)에 불변 본문·매핑 결속, 작업 임대, 합성 응답 유실 복구와 파일 검증·서명 근거를 기록한다. [커밋 전 재검토](../TODO/BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-precommit-20261214)에 조각 경로 결속, 자동 확인 예산, 버킷 설정 격리와 공유 음원 신청자별 자격을 기록한다. FFmpeg 실행 파일, 비공개 음원 버킷과 실제 TTS 어댑터는 검증한 배포 구성에서 연결한다.

**서비스7 서른일곱 번째 묶음 — 2026-12-14.** [MED-001 듣기 음성 후보 조회](../TODO/BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-20261214)에 QRY-03의 현재 듣기 자격, 고정 사전의 검색·버전 및 실제 음성 매핑 인계를 기록한다. 검증된 배포 매핑은 `app.media.voice-bindings`로 주입한다. 미설정 배포는 15개 논리 음성을 `unconfigured`로 표시한다. [커밋 전 재검토](../TODO/BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-precommit-20261214)에 환경 변수 치환 실패와 계정별 호출 제한 검증을 기록한다.

**서비스7 서른여섯 번째 묶음 — 2026-12-14.** [MEM-008·009 공급자 통지 수신과 현재 자격 재검증](../TODO/BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-20261214)에 별도 인증·커밋 후 ACK·검증 거래·재처리·실제 스토어 설정 인계를 기록한다. [커밋 전 재검토](../TODO/BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-precommit-20261214)에 결제 취소·수신 세대·미디어 유형 보완 근거를 기록한다.

**서비스7 서른다섯 번째 묶음 — 2026-12-14.** [MEM-006·007 구매 복원과 본인 조정 결과](../TODO/BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-20261214)에 계정 결속·부분 성공·공유 검증 임대·버전 결속 페이지의 구현과 격리 검증 근거를 기록한다. [커밋 전 재검토](../TODO/BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-precommit-20261214)에 조회 장애·버전 상한·장기 미확정 경보 보완을 기록한다.

**서비스7 서른네 번째 묶음 — 2026-12-14.** [MEM-004·005 구매 증거 검증과 본인 결과 조회](../TODO/BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-20261214)에 공급자 결속, 경제 거래 중복 방지, 저장·재처리와 응답 유실 복구의 격리 근거를 기록한다. [커밋 전 재검토](../TODO/BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-precommit-20261214)에 Google 확인 작업의 임대·HTTP 전체 기한·조회 종료 검증을 기록한다.

**서비스7 서른세 번째 묶음 — 2026-12-13.** [MEM-003 구매 준비·구매자 결속·같은 명령 복구](../TODO/BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-20261213)에 구현, 실패 복구, 격리 검증과 실제 스토어 연결의 선행 조건을 기록한다.

**서비스7 서른두 번째 묶음 — 2026-12-13.** [멤버십 상품·혜택과 본인 구독 조회](../TODO/BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-20261213)에 MEM-001·002, 기존 공개 자격과의 연결 및 MEM-003 선행 조건을 기록한다. 예약과 공개 가입 이력의 수정 근거는 [커밋 전 재검토](../TODO/BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-precommit-20261213)를 따른다.

**서비스7 서른한 번째 묶음 — 2026-12-13.** [공유 주소·Friend Link·수신자 접근](../TODO/BACKEND_SHARING_RESULT.md#sharing-implementation-20261213)에 SHR-001~003, 현재 본문 권한과 멱등 복구의 격리 검증을 기록한다. [커밋 전 재검토](../TODO/BACKEND_SHARING_RESULT.md#sharing-precommit-review-20261213)에 입력·응답 상한·자격 증명의 수정과 전체 737개 검사를 기록했다.

**서비스7 서른 번째 묶음 — 2026-12-13.** [Unsplash 외부 사진 준비와 선택 사용 기록](../TODO/BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-20261213)에 기존 AST 경로의 준비 완료, 전송 불명 복구와 보존 검증을 기록한다. 개별 거래 실패 뒤 다음 후보 처리와 최종 검증은 [추가 재검토](../TODO/BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-review-20261213)를 따른다.

**서비스7 스물아홉 번째 묶음 — 2026-12-13.** [AST-005·006 편집 사진 임시 보유](../TODO/BACKEND_ASSET_HOLD_RESULT.md#asset-hold-20261213)에 CAS 갱신, 명시 해제, 요청 시 만료와 참조 보호 검증을 기록한다. 해제 대상의 404 판정과 커밋 재시도는 [추가 재검토](../TODO/BACKEND_ASSET_HOLD_RESULT.md#asset-hold-review-20261213)를 따른다.

**서비스7 스물여덟 번째 묶음 — 2026-12-13.** [AST-004 사진 읽기 권한](../TODO/BACKEND_ASSET_ACCESS_RESULT.md#asset-access-20261213)에 문맥별 접근, 60초 읽기 서명과 철회 경합을 기록한다. 출처 검증 보완과 최종 검사는 [추가 재검토](../TODO/BACKEND_ASSET_ACCESS_RESULT.md#asset-access-rereview-20261213)를 따른다.

**서비스7 스물일곱 번째 묶음 — 2026-12-12.** [AST-003·007 확인과 준비 상태 조회](../TODO/BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-20261212)에 로컬 사진 검증·임대·최종 저장 복구와 검증 근거를 기록한다. 마감에 따른 임대와 재시도 상한은 [추가 재검토](../TODO/BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-rereview-20261212)를 따른다.

**서비스7 스물여섯 번째 묶음 — 2026-12-12.** [AST-002 사진 자산 준비 결과](../TODO/BACKEND_ASSET_PREPARATION_RESULT.md#asset-preparation-20261212)에 준비 접수·서명 업로드 권한·선택 사용 기록 예약과 실제 연결 전제 조건을 기록한다.

**서비스7 스물다섯 번째 묶음 — 2026-12-12.** [AST-001 Unsplash 사진 후보 결과](../TODO/BACKEND_ASSET_CANDIDATES_RESULT.md#asset-candidates-20261212)에 후보 조회·페이지·선택 토큰과 공급자 격리 검증을 기록한다.

**서비스7 스물네 번째 묶음 — 2026-12-12.** [CNT-010 편집기 멘션 후보](../TODO/BACKEND_MENTION_RESULT.md#mentions-20261212)에 공개 작가 조회·검색·페이지 및 저장·발행·본문 연결을 기록한다.

**서비스7 스물세 번째 묶음 — 2026-12-11.** 저장된 초안의 발행 확정, 같은 명령 재확인, 초안 종결과 공개 범위는 [CNT-006·007 결과](../TODO/BACKEND_PUBLISH_RESULT.md#publish-20261211)를 따른다.

**서비스7 스물두 번째 묶음 — 2026-12-11.** 발행 토픽 사전과 본인 Publication 작성권의 조회·페이지 일관성·비용 및 FE 연결 조건은 [CNT-008·009 결과](../TODO/BACKEND_PUBLISHING_OPTIONS_RESULT.md#publishing-options-20261211)를 따른다.

**서비스7 스물한 번째 묶음 추가 재검토 — 2026-12-11.** [초안 사진의 준비 보호 이전과 검증](../TODO/BACKEND_DRAFT_RESULT.md#drafts-rereview-20261211)에 수정·회귀 및 커밋 인계를 기록한다.

**서비스7 스물한 번째 묶음 — 2026-12-11.** [CNT-003~005 본인 초안 목록·재개·저장](../TODO/BACKEND_DRAFT_RESULT.md#drafts-20261211)에 버전·참조·receipt와 격리 검증 및 실제 연결 인계를 기록한다.

**서비스7 스무 번째 묶음 추가 재검토 — 2026-12-11.** [검색 개수 표시·Unicode 일치 수정과 회귀](../TODO/BACKEND_DISCOVERY_RESULT.md#discovery-rereview-20261211)에 재현, 수정, 최종 검사와 커밋 인계를 기록한다.

**서비스7 스무 번째 묶음 — 2026-12-11.** [홈 피드·Explore·종류별 검색](../TODO/BACKEND_DISCOVERY_RESULT.md#discovery-20261211)에 DIS-001~003의 배치·검색·공개 권한과 격리 검증 및 실제 연결 후속을 기록한다.

**서비스7 열아홉 번째 묶음 추가 재검토 — 2026-12-11.** [토픽 공개 수명·집계 snapshot·Publication 차단 경계](../TODO/BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-rereview-20261211)에 HTTP/PostgreSQL 회귀 보강과 커밋 인계를 기록한다.

**서비스7 열아홉 번째 묶음 — 2026-12-11.** [토픽 상세·글·큐레이션 미리보기](../TODO/BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-20261211)에 DIS-005~007의 현재 접근·배치·페이지 검증과 실제 연결 후속을 기록한다.

**서비스7 열여덟 번째 묶음 추가 재검토 — 2026-12-11:** [공개 회원 유효 시작·앱 결속과 전체 검사](../TODO/BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-rereview-20261211). 기존 공개 신원 4개 API의 최종 검증과 커밋 인계는 위 기록을 따른다.

**서비스7 열여덟 번째 묶음 — 2026-12-11:** [작가·Publication 공개 신원·글·목록·관계](../TODO/BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-20261211). DIS-009~012의 제품 구현·검증과 실제 연결 잔여는 위 기록을 따른다.

**서비스7 열일곱 번째 묶음 — 2026-12-11:** [신고·선택적 차단·확정 결과 조회](../TODO/BACKEND_REPORT_RESULT.md#report-backend-20261211). COM-021/022의 구현·실제 검증·현재 잔여는 위 기록을 따른다. 아래의 API·시험 수치는 과거 실행 근거다.

**서비스7 추가 재검토 — 2026-12-11:** [S7-D06 토론 관리의 삭제 결과·최초 생성 실패·동시 조회 검증](../TODO/BACKEND_DISCUSSION_RESULT.md#discussion-management-rereview-20261211). 제품58개와 기존 구현을 유지하고 실제 HTTP/PG 시험3개를 보강했다. 최신 검증·사용자가 요청한 로컬 커밋 인계는 위 기록을 따른다. 실제 공급자/FE/기기와 조건부9행/6사안은 잔여다.

**서비스7 열여섯 번째 묶음 — 2026-12-11:** [S7-D05 응답 반응·토론 상태·개별 숨김·숨김 관리 조회](../TODO/BACKEND_DISCUSSION_RESULT.md#discussion-management-20261210). 제품 HTTP58개이며 단계별 실행·전체 검사·발견/수정과 최종 판정은 단일 기록을 따른다. 실제 FE/공급자·기기 연결과 조건부9행/6사안은 잔여다. 아래54개/506개는 이전 실행 근거다.

**서비스7 추가 재검토 — 2026-12-10:** [S7-D04 응답 본문 trim 경계 수정·회귀·커밋 인계](../TODO/BACKEND_DISCUSSION_RESULT.md#response-commands-rereview-20261210). FE와 다른 NEL 앞 공백 처리 오류를 재현·수정했으며 현재 검사 결과와 원본 보존·실제 연결 잔여는 위 기록을 따른다. 아래502개는 S7-D03의 실행 근거다.

**서비스7 열다섯 번째 묶음 — 2026-12-10:** [S7-D03 응답 작성·편집·삭제3개 API](../TODO/BACKEND_DISCUSSION_RESULT.md#response-commands-20261210). 현재 제품 HTTP54개이며 기능별 실행·전체 검사·별도 검토의 최신 판정은 단일 기록을 따른다. FE/실제 공급자·기기 연결과 조건부9행/6사안은 잔여다. 아래51개/466개와 커밋 인계는 이전 실행 이력이다.

**최신 추가 재검토 — 2026-12-10:** [S7-D02 토론 버전·상태 변경 경합·구절 무결성 시험3개 보강](../TODO/BACKEND_DISCUSSION_RESULT.md#discussion-rereview-20261210). 제품51개·제품 코드/DDL/OpenAPI는 불변이며 이번 실행·커밋 인계와 실제 연결 잔여는 위 기록을 따른다. 아래463개는 최초 구현 실행이다.

**최신 서비스7 열네 번째 묶음 — 2026-12-10:** [S7-D01 토론·응답 조회4개 API와 검증·후속 조건](../TODO/BACKEND_DISCUSSION_RESULT.md#discussion-final-20261210). 제품 API51개이며 실행 결과·현재 권한/표시/집계/페이지·실제 연결 잔여는 단일 기록을 따른다. 아래47개/434개와 이전 수치는 당시 실행 근거다.

**최신 서비스7 열세 번째 묶음 — 2026-12-10:** [S7-R02 박수 추가 재검토·실행·인계](../TODO/BACKEND_REACTION_RESULT.md#reactions-rereview-20261210). COM008/009의 제품 코드는 유지하고 집계/경합/미확정 쓰기 중 조회 시험3개를 보강했다. 현재 검증 결과와 실제 FE/프로젝트/기기·조건부 잔여는 위 단일 기록을 따르며 아래45개/408개는 이전 묶음의 실행 근거다.

**최신 서비스7 추가 재검토 — 2026-12-10:** [S7-L14 읽기 이력 문맥 페이지·receipt·독립 집합 검증](../TODO/BACKEND_LIBRARY_RESULT.md#history-rereview-20261210). 실제 HTTP/PG 시험3개 보강·전체check408개 성공·실패/오류/JUnit skip0. 제품/DDL 불변·bootJar UP-TO-DATE·기존 해시/main305개 byte 일치이며 제품45개와 실제 프로젝트/FE/기기·조건부 잔여는 유지한다. 아래405개는 최초 구현 실행이다.

**최신 서비스7 열두 번째 묶음 — 2026-12-10:** [S7-L13 읽기 이력·서명 방문·개별/전체 삭제](../TODO/BACKEND_LIBRARY_RESULT.md#history-20261210). 네 제품 API를 추가해 누적45개이며 전체check405개 성공·실패/오류/JUnit skip0이다. bootJar는 이번 작업에서 재생성했고 최종 실행은 UP-TO-DATE·현재 main305개 byte 일치다. 실제 Supabase/FE/기기·측정·조건부9행/6사안은 남으며 아래 결과는 과거 근거다.

방문 문맥은 독립 설정 `app.visit-context.active-key-id`와 `app.visit-context.keys`의 keyId→Base64 비밀키(32~64bytes)를 배포 환경의 비밀 주입 경로로 제공한다. JWT/cursor/Friend Link 키를 공유하지 않는다. 미설정 일반 조회는 가능하지만 문맥 발급/방문은503으로 거절한다. 키 교체 때 옛 token의 동일 명령 확인에 필요한 검증 키를 유지해야 한다. wire 형식·세션 결속·회전 영향과 FE adapter는 위 S7-L13을 따른다. 설정값·token을 Git/로그에 남기지 않는다.

**최신 서비스7 하이라이트 추가 재검토 — 2026-12-10:** [S7-L12 실패 복구·페이지 검증 보강](../TODO/BACKEND_LIBRARY_RESULT.md#highlights-rereview-20261210). 제품41개·실제 HTTP/PG 시험3개 추가·전체check369개 성공(실패/오류/JUnit skip0). 제품/DDL 불변·bootJar UP-TO-DATE·기존 해시/main287개 byte 일치다. 실제 FE/프로젝트/기기·조건부9행/6사안은 잔여다. 검증 종료 HEAD는 bc21ff8이며 사용자 요청으로 하이라이트 검증본을 로컬 커밋에 인계한다. 다음 읽기 이력은 미착수다. 아래366개/332개는 과거 실행이다.

**최신 추가 재검토 — 2026-12-10:** [S7-L10 저장 집계·replay·commit 실패·숨김 연결 시험4개 보강](../TODO/BACKEND_LIBRARY_RESULT.md#library-saved-rereview-20261210). 제품/DDL 불변·전체check332개 성공·실패/오류/JUnit skip0, bootJar UP-TO-DATE·기존 해시/main272개 byte 일치. 제품38개와 실제 연결/조건부 잔여는 유지한다. 아래328개는 최초 구현 실행이다.

**최신 서비스7 열 번째 묶음 — 2026-12-10:** [S7-L09 타인 공개 목록 저장 조회·저장/해제](../TODO/BACKEND_LIBRARY_RESULT.md#library-saved-20261210). 두 제품 API를 추가해 누적38개이며 전체check328개 성공·실패/오류/JUnit skip0, bootJar 재생성·main272개 byte 일치를 확인했다. 실제 FE/프로젝트/기기·조건부9행/6사안은 남는다. 아래36개/304개 등은 과거 실행이며 다음 개인 하이라이트 후보는 이번에 시작하지 않는다.

**최신 추가 재검토 — 2026-12-10:** [S7-L08 메모/순서 replay·정규 지문·결과 조회 장애 검증](../TODO/BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210). 제품 코드 불변, 실제 HTTP/PG 시험3개 보강·전체check304개 성공(실패/오류/JUnit skip0), bootJar UP-TO-DATE·기존 해시/main267개 byte 일치. 아래301개는 S7-L07 실행 근거다. 실제 FE/공급자/기기·조건부 잔여와 LIB-013/015 미착수는 유지한다.

**아홉 번째 묶음 — 2026-12-10:** [S7-L07 메모·전체 순서 구현/검증](../TODO/BACKEND_LIBRARY_RESULT.md#library-editing-20261210). LIB-011 `PUT /v1/lists/{listId}/items/{storyId}/note`와 LIB-012 `PUT /v1/lists/{listId}/item-order`를 추가했다. 제품36개·전체check301개 성공·실패/오류/JUnit skip0, bootJar UP-TO-DATE·이번 생성본/main267개 byte 일치. 실제 FE/프로젝트/기기·조건부9행/6사안은 잔여다. 다음 LIB-013/015는 미착수이며 커밋/push하지 않았다. Docker/Supabase 현재 자원과 과거 기록의 차이는 결과 원본을 따른다.

**여덟 번째 묶음 추가 재검토 — 2026-12-09:** [S7-L06 기능 간 회귀3개 보강](../TODO/BACKEND_LIBRARY_RESULT.md#library-management-rereview-20261209). 생성/이름 수정 경쟁·삭제한 이름 재사용 뒤 옛 receipt·공개 철회 rollback을 실제 HTTP/PG로 검증했다. 제품 불변·전체check276개 성공·실패/오류/JUnit skip0, bootJar UP-TO-DATE·기존 해시/main264개 일치. 제품34개와 실제 연결/조건부 잔여는 유지한다. 아래273개는 최초 구현 이력이다.

**여덟 번째 묶음 — 2026-12-09:** [목록 메타 수정·공개 범위·전체 삭제 구현과 S7-L05 검증](../TODO/BACKEND_LIBRARY_RESULT.md#library-management-20261209). LIB-005/007/006을 추가하여 제품 HTTP34개다. 전체check273개 성공·실패/오류/JUnit skip0, 최종 bootJar는 UP-TO-DATE·이번 생성본/main264개 byte 일치. metadata CAS와 전체 CAS·publicEpoch·삭제 payload/receipt·기존 목록 경합을 검증했다. DDL/migration·FE·보존 Supabase는 불변이며 다음 메모/재정렬과 실제 연결은 후속이다. 아래31개/251개는 이전 이력이다.

**일곱 번째 묶음 추가 재검토 — 2026-12-09:** [S7-L04 검토·수정·검증](../TODO/BACKEND_LIBRARY_RESULT.md#library-rereview-20261209). Restore receipt의 결과 참조를 복구 incarnation으로 수정하고 회귀3개를 추가했다. 최신check251개 성공·실패/오류/JUnit skip0, bootJar 재생성·main262개 일치. 아래248개는 이전 실행이며 제품31개·실제 연결/조건부 잔여는 유지한다.

**일곱 번째 묶음 — 2026-12-09:** [목록 조회·생성·저장·Remove/Restore 구현·검증](../TODO/BACKEND_LIBRARY_RESULT.md#library-final-review). LIB-001/002/003/004/008/009/010/014의8개를 추가하여 제품 HTTP31개다. 전체check248개 성공·실패/오류/JUnit skip0, bootJar 재생성·현재 main class262개 byte 일치. 새로운 환경 설정이나 migration은 없다. FE/실제 자료·프로젝트 연결과 목록 관리/메모/재정렬/타인 목록 저장 쓰기는 후속이며 기존 Supabase 볼륨을 보존했다. 아래23개/214개 등은 과거 실행이다.

**여섯 번째 묶음 — 2026-12-09:** [본문·설명·관련 글 결과](../TODO/BACKEND_READING_RESULT.md#reading-rereview-20261209). 새3개를 포함한 제품 HTTP23개, 전체check214개 성공·실패/오류/JUnit skip0, 이번 bootJar 재생성·현재 main class 일치. `GET /v1/stories/{storyId}`, `/explanations/{level}`, `/related-stories`를 실제 Spring/일반PG와 검증했다. 기존20개·175개는 당시 이력이다. 실제 자료 반영·Storage/Friend 발급·FE/기기와 조건부9행/6사안은 남는다.

읽기 추가 설정은 `app.reading.bundle-keys`(기본 빈 집합: 검증된 배포 manifest 키만 허용), `app.friend-links.keys.<keyId>`(기본 빈 맵: 별도 비밀 경로에서 Base64 32~64bytes 주입)다. 잘못된 키는 시작 실패하며 값은 오류에 포함하지 않는다. 키 없이 일반 읽기는 허용하고 Friend token을 제시한 요청은503 `SHARE_KEY_UNAVAILABLE`로 거절한다. 페이지/JWT 키와 공유하지 않고 기존 grant 검증용 retired key는 유지한다. 실제 키/token을 명령 인자·예제·Git에 넣지 않는다. 자세한 MAC wire·원본 준비·수명·검증 한계는 결과 기록을 따른다.

공유 주소에는 `app.sharing.origin`으로 배포 HTTPS origin을 지정한다. 해석 시 함께 허용할 이전 origin은 `app.sharing.allowed-origins`에 지정하며 신규 주소는 현재 발급 origin으로 만든다. `app.friend-links.issuing-key-id`는 신규 발급에서만 사용하며 같은 값으로 설정된 검증 키가 있어야 한다. 이전 grant 재확인에는 당시 origin과 키가 필요하다. [공유 설정·기기 인계](../TODO/BACKEND_SHARING_RESULT.md#sharing-implementation-20261213)를 따른다.

**다섯 번째 묶음 추가 재검토 — 2026-12-09:** [S7-H08 검토·실행](../TODO/BACKEND_HIDDEN_STORY_RESULT.md#hidden-story-rereview-20261209). 시험2개 보강 후 전체check175개 성공. 제품 코드는 불변이며 bootJar는 UP-TO-DATE·기존 해시/현재 클래스 일치다. 아래173개는 이전 실행이고 제품 API20개·조건부9행/6사안·실제 연결 잔여는 유지한다.

**최신 서비스7 다섯 번째 묶음 — 2026-12-09:** 전체check173개 성공(실패/오류/skip0). [Show less/Undo·작업 수명 결과](../TODO/BACKEND_HIDDEN_STORY_RESULT.md). LIB-023·COM-007 제품 API와 명시 종료의 removal 원문 정리를 구현했다. 누적 제품 HTTP20개이며 전체 검사의 실제 수치·해시·미실행 범위는 결과 기록을 따른다. FE/실제 프로젝트·방치 scope worker·목록/본문/피드 전체는 후속이다. 아래18개 및 이전 시험 수치는 각 실행 당시 이력이다.

**최종 추가 검토:** [S7-M07 순서 고정 경합 검증](../TODO/BACKEND_RELATIONSHIP_RESULT.md#relationship-finalpass-20261207), 최신check150개 성공. 제품 코드 불변·bootJar UP-TO-DATE/해시 일치. 이번 범위의 발견된 미해결 제품 오류0, 실제 연결 잔여는 유지한다.

**최신 추가 재검토:** [관계 검증2개 보강](../TODO/BACKEND_RELATIONSHIP_RESULT.md#relationship-rereview-20261207), 전체check149개 성공. 제품 코드 불변·bootJar UP-TO-DATE와 기존 해시/현재 클래스 일치 확인. 아래147개는 최초 구현 실행 이력이다.

서비스7 네 번째 묶음의 [작가 이메일·개인 설정 조회·Mute/Block4개 API](../TODO/BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review)를 구현했다. COM-004는 mutes/blocks/hiddenStories를 모두 조회한다. 실제 제품 HTTP↔일반PG·별도 재검토 후 전체check147개 성공, bootJar 새 생성. 발송·Show less/Undo 변경·FE/기기·실제 공급자는 후속이다. 아래 이전 수치는 당시 실행 이력이다.

서비스7 세 번째 묶음의 [토픽·추천·팔로우·온보딩6개 API](../TODO/BACKEND_ONBOARDING_RESULT.md#onboarding-rereview-20261207)를 추가했다. 추가 재검토 후 전체check123개 성공은 일반PG/Spring 범위이며 실제 카탈로그 입력·Supabase/FE/OS/기기 연결은 후속이다.

서비스7 첫 묶음에 이어 ACC-001/002/003/004/007/008/009/010의 실제 제품 API를 구현했다. 이번 검증과 제한은 [계정 구현 기록](../TODO/BACKEND_ACCOUNT_RESULT.md)이 원본이다. FE 연결·실제 Supabase 프로젝트 인증/Storage 연동은 미검증이다. [실행·검토 기록](../TODO/BACKEND_FOUNDATION_RESULT.md)과 [현재 단계](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261204)를 함께 읽는다.

## 구조와 실행 경계

`com.kostolany.server` 한 애플리케이션의 모듈형 모놀리스다. `shared`는 전송·인증 신원·설정·JDBC/migration을 소유하고 업무 권한 판정은 소유 모듈에 둔다. `account`는 계정·프로필·설정, `library`는 목록·항목·강조·방문 이력·scope 원본을 소유한다. `collections`는 현재 접근과 library/community 공개 계약을 조율한다. `content`는 초안·불변 발행 revision·문서 참조, `reading`은 현재 본문 표현·관련 글·참조 문맥의 사진 접근을 담당한다. `assets`는 사진 후보·준비·검증·hold·Storage 및 Unsplash 경계, `membership`은 구매·복원·공급자 수신함과 단일 검증 자격 원본, `media`는 음성·음원·오프라인 조합을 담당한다. `notification`은 알림함·선호·설치 세대·Digest 조회, `analytics`는 집계 조회와 조건부 관찰 접수를 담당한다. `catalog`·`community`·`discovery`·`onboarding`·`sharing`은 각 원본과 공개 application/query 계약을 사용한다. application service가 거래를 소유하고 다른 모듈 repository 직접 접근이나 순환 의존은 추가하지 않는다.

- 제품 Controller는 **48개**, HTTP 연산은 **115개**다. `RestControllerAdvice`는 Controller 수에서 제외한다. 업무 저장은 blocking JDBC이며 제품 JPA Entity는 0개다. 실제 Spring의 메서드·경로 전체를 OpenAPI와 대조하고 `AppEndpointPolicy`가 제품 경로를 허용한다. 시험 경로 `/_test/*`와 시험 Entity/service는 `src/test`에 있다.
- FE → Spring MVC → JDBC → PostgreSQL 방향이다. 직접 업무 Data API, 앱 자체 JWT 발급, Auth 테이블 JPA 쓰기는 사용하지 않는다. 공급자 adapter의 실제 네트워크 경계는 통제 대역으로 검증했고 운영 공급자 접속은 별도다.
- `VerifiedIdentity.authSubject/sessionId`는 검증된 Auth 문맥이다. AppUser ID, 계정 활성, 소유권·관리자·현재 혜택으로 해석하지 않는다. 원문 JWT·수정 가능한 metadata는 검증 후 Authentication 객체에 보존하지 않는다.
- 외부 Auth/Storage/결제/발송은 JDBC rollback 대상이 아니다. 사진·Unsplash·구매/복원/공급자 통지·음원·설치 challenge의 구현된 작업은 거래 밖 외부 호출과 lease/generation을 격리 대역에서 검증한다. 실제 공급자 연결, 주기 구독 재검증/누락 이력 보충, 일반 알림 발송·Digest 발행·통계 인정/집계·운영 GC는 [전체 검수 잔여](../TODO/BACKEND_DB_FULL_REVIEW_RESULT.md#f-운영-잔여와-다음-연결-조건)를 따른다.

## 빌드와 검사

JDK21, Gradle Wrapper8.14.3, Kotlin2.2.21, Spring Boot3.5.16을 사용한다. 이 저장소의 FE Android Gradle과 무관하다. 이번 Mac에서는 기존 Corretto21.0.5를 명령별 `JAVA_HOME`으로 선택했으며 시스템 기본 Java를 바꾸지 않았다.

작업 디렉터리 `BE/`, JDK21을 선택한 shell에서:

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar
```

위 명령은 **DB가 없는 빠른 검사**다. 실제 PostgreSQL·Spring transaction·Supabase 검사 통과를 뜻하지 않는다. `test`는 실제 loopback HTTP/JWKS 서버를 열며 종료 시 닫는다. 기존 통합 OpenAPI 검사에는 저장소의 Node와 `FE/node_modules/ajv`를 읽기 전용으로 사용한다. 없으면 설치나 검사를 건너뛰지 않고 실패한다.

| Task | 검사와 결과 |
| --- | --- |
| formatCheck / formatApply | ktlint1.7.1 검사 / 승인한 BE 소스의 포맷 적용 |
| koreanDocCheck | Kotlin PSI의 실제 선언·인접 KDoc·한 줄 한글 문장, 검사기 반례 |
| architectureTest | 제품 bytecode 의존·실제 컴파일 반례·금지 계층/모듈 순환 |
| test | 설정·Boot 시작/실패·HTTP·실제 시험 서명·전송·MDC·원본 SQL 동등성·OpenAPI 회귀 |
| integrationTest | 독립 PostgreSQL, 실제 Spring proxy/JPA/JDBC commit·rollback·권한·겹친 UNIQUE/version 충돌 |
| migrationTest | 네 SQL·기존 검증 SQL·신규 설치·재실행·중간 파일 실패·checksum 불일치·기존 app 거절 |
| schemaCommentTest | 실제 catalog 전체 테이블/컬럼 주석과 null/빈/영문/여러 줄 반례 |
| check | 위 필수 검사 전부. DB 미준비를 silent skip하지 않음 |
| supabaseTest | 별도 명시 실행. 고정 로컬Supabase 신규 프로젝트의 실제 관리객체/FK·역할·migration·Spring 검증 |
| localEnvironmentGuardTest | Supabase CLI의 명시적 loopback 포트 변환·거절 반례와 Python 선언 주석. koreanDocCheck에 연결 |

환경 승인 후에만, 정상 Docker가 준비된 전용 Mac에서:

```sh
DOCKER_HOST=unix:///absolute/path/to/approved/docker.sock KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true ./gradlew --no-daemon check
```

승인 플래그는 환경 승인을 대신하지 않는다. Testcontainers1.21.4가 `postgres:17.12-bookworm` 전용 컨테이너와 `kostolany_integration_stage7` DB를 생성한다. 포트는 `127.0.0.1`의 임시 포트이며 코드가 다른 Docker host를 거절한다. 시험은 순차 실행하고 각 시험이 자기 컨테이너를 `close`한다. Ryuk의 별도 관리 listener는 시작하지 않는다. 강제 프로세스 종료로 남은 자원은 실행 시 기록한 해당 컨테이너 ID만 확인·정리하며 기존 컨테이너/볼륨을 일괄 삭제하지 않는다.

위 socket 경로는 승인 후 실제 확인한 로컬 Unix socket으로 바꾼다. 미지정/TCP/원격 주소는 Docker 탐색 전에, 선택된 transport 불일치와 원격 host는 이미지 pull/컨테이너 생성 전에 거절한다. DB Test JVM의 `user.home`과 Docker 설정 경로는 `build/tmp/<task>/testcontainers-home`으로 격리하여 Testcontainers가 실제 사용자 홈 설정을 자동 저장하지 않게 한다. 시스템 HOME이나 Docker 설정은 바꾸지 않는다. DB task는 이전 결과의 UP-TO-DATE로 실행을 대신하지 않는다.

합성 `auth.users(id)`는 시험 bootstrap이 별도 관리자로 생성한다. 이는 Supabase Auth의 trigger·권한·삭제·발급 동작 대체물이 아니다. **일반 PostgreSQL 성공을 Supabase 호환성으로 올리지 않는다.** 2026-12-06 첫 묶음에서는 별도 로컬Supabase의 관리객체·역할·Auth FK·migration·Spring 범위를 시험했다. 2026-12-07 계정/온보딩 묶음에서는 이를 재실행하지 않았다. 원격 프로젝트·로그인·Storage 정책·TLS/pooler는 여전히 미검증이며 아래 전용 실행 절차와 구현 기록을 따른다.

결과는 `build/test-results/<task>/`, `build/reports/tests/<task>/`, `build/reports/contracts/`에 둔다. 각 Test task가 실행 직전 입력 SHA-256과 UTC 시각을 `build/reports/verification/`에 기록한다. 원본 DDL/OpenAPI/검증 SQL이 바뀌면 입력 의존성으로 재실행한다. 실패한 검사나 미실행 DB를 다른 task의 성공으로 합치지 않는다. 생성물과 `.gradle`은 Git 대상이 아니다.

## 설정 계약

기본 profile은 원격 환경의 안전 조건이다. `local`/`test`를 **명시**한 경우에만 loopback HTTP JWKS와 비TLS 로컬 PostgreSQL을 허용한다. 테스트가 실제 공급자·공유 DB 주소를 받는 경로는 없다. 제품 실행 전 아래 설정을 환경이나 승인된 비밀 관리 경로로 주입한다. 예제 비밀값은 저장소에 제공하지 않는다.

| Typed property / 환경 이름 | 필수·단위·기본/범위 |
| --- | --- |
| `app.auth.issuer` / `APP_AUTH_ISSUER` | 필수, HTTPS, user-info/query/fragment 금지 |
| `app.auth.jwks` / `APP_AUTH_JWKS` | 필수, 신뢰한 고정 HTTPS 주소. token의 jku/x5u로 교체하지 않음 |
| `app.auth-user.publishable-key` / `APP_AUTHUSER_PUBLISHABLEKEY` | 필수, 해당 프로젝트의 `sb_publishable_` 형식 공개 키. secret/service-role·legacy anon JWT 자동 대체 없음; 실제 값은 환경 주입 |
| `app.auth.audience` / `APP_AUTH_AUDIENCE` | 필수, 실제 프로젝트 값 확인 필요 |
| `app.auth.algorithms` / `APP_AUTH_ALGORITHMS` | 필수 RS256/ES256 명시 목록. HS256 자동 대체/검증 생략 없음 |
| `app.auth.clock-skew-seconds` / `APP_AUTH_CLOCKSKEWSECONDS` | 초,30 기본,0~60 |
| `app.auth.connect-timeout-millis` / `APP_AUTH_CONNECTTIMEOUTMILLIS` | ms,3000 기본,1~10000 |
| `app.auth.read-timeout-millis` / `APP_AUTH_READTIMEOUTMILLIS` | socket read ms,10000 기본,1~30000 |
| `app.database.url` / `APP_DATABASE_URL` | 필수 JDBC PostgreSQL URL. 원격은 `sslmode=verify-full`, user-info/비밀 query 금지 |
| `app.database.username/password` / `APP_DATABASE_USERNAME/PASSWORD` | 필수 runtime 자격. 관리자·DDL owner·관련 고권한 역할은 시작 거절 |
| Session pooler의 runtime 계정 형식 | 공식 `*.pooler.supabase.com`의5432에서만 `역할.프로젝트ref`를 허용한다. 역할은 기존 PostgreSQL 식별자, 프로젝트ref는 소문자 영숫자20자다. `postgres`·`supabase_admin`은 접미사가 있어도 거절하고 연결 후 실제 역할의 관리 권한도 검사한다. 접속 대상·역할 이름은 Dashboard 원본을 확인한다 |
| `app.database.maximum-pool-size` / `APP_DATABASE_MAXIMUMPOOLSIZE` | 개수,5 기본,1~20, minimumIdle0 |
| `app.database.connection-timeout-millis` / `APP_DATABASE_CONNECTIONTIMEOUTMILLIS` | pool 획득 ms,3000 기본,250~30000 |
| `app.database.statement-timeout-millis` / `APP_DATABASE_STATEMENTTIMEOUTMILLIS` | SQL ms,5000 기본,lock timeout 이상~30000 |
| `app.database.lock-timeout-millis` / `APP_DATABASE_LOCKTIMEOUTMILLIS` | 잠금 ms,2000 기본,1~10000 |
| `app.database.connect-timeout-seconds` / `APP_DATABASE_CONNECTTIMEOUTSECONDS` | TCP 연결 초,3 기본,1~10 |
| `app.database.socket-timeout-seconds` / `APP_DATABASE_SOCKETTIMEOUTSECONDS` | JDBC socket 초,40 기본,statement 시간+5초 이상~120 |
| `app.database.ssl-root-certificate-path` / `APP_DATABASE_SSLROOTCERTIFICATEPATH` | 선택, 읽을 수 있는 CA 파일 경로. 미지정 시 driver 기본 신뢰 설정; 실제 원격 TLS 시험 필요 |
| `app.pagination.signing-key` / `APP_PAGINATION_SIGNINGKEY` | 필수, 표준 Base64로 주입한32~64 random bytes. 모든 서버 인스턴스 공유, 기본 키 없음; 교체 시 기존 cursor 재조회 |
| `app.notification-read-proof.key-id/signing-key/previous-keys` | 알림 읽음 전용 HMAC의 현재 ID·발급 키·이전 검증 키 매핑이다. ID는 소문자 영숫자·`_`·`-` 1~32자다. 초기 ID는 `v1`이며 명시 키가 없으면 기존 필수 페이지 키를 알림 읽음 용도로 분리해 사용한다. 키는 표준 Base64 32~64바이트다. 회전할 때 현재 ID를 변경하고 이전 Auth 세션의 증거에 필요한 검증 키를 유지한다. |
| `app.unsplash.access-key` / `APP_UNSPLASH_ACCESSKEY` | 사진 후보 조회용 서버 비밀. 미설정 시 AST-001은 `503 PROVIDER_NOT_CONFIGURED`를 반환한다. |
| `app.unsplash.connect-timeout-millis`, `app.unsplash.request-timeout-millis` | 외부 연결과 전체 응답의 기본 예산은 3,000ms와 10,000ms다. `app.unsplash.origin`은 운영에서 `https://api.unsplash.com`으로 고정하고 test 프로필에서만 임시 loopback 대역을 허용한다. |
| `app.storage-signing.origin/api-key/bucket/final-bucket` | Storage 프로젝트·서버 자격·staging/final 버킷이다. 기본 버킷은 `private-staging`과 `private-final`이다. `test`에서만 loopback 대역을 허용한다. |
| `app.offline-grants.issuer/signing-jwk/previous-public-jwks` | 오프라인 발급 배포에 issuer와 비공개 P-256 JWK를 함께 넣는다. issuer는 공백 없는 인쇄 가능 ASCII 1~256자다. 공개 검증 키를 교체하는 동안 이전 공개 JWK를 배열에 제공할 수 있다. `kid`는 서로 다른 영숫자·`_`·`-` 1~64자다. 발급 키는 비밀 저장소에서 주입하며 기본 키가 없다. 전체 미설정 상태의 오프라인 발급은 503이다. |
| `app.offline-bundles.version/files` | 앱과 서버의 동일 배포 카탈로그다. `files`에 key·byte-length·sha256·mime-type을 지정한다. 파일이 있을 때 version은 양의 안전 정수다. 파일 자료의 길이와 SHA-256은 실제 배포 바이트로 확인한다. 필수 파일의 자료가 누락된 다운로드는 503이다. |
| `app.asset-verification.scheduled` | 자동 로컬 사진 검증을 제어한다. 기본 true이며 Storage가 구성됐을 때 로컬 작업을 가져온다. |
| `app.onboarding.show-welcome` / `APP_ONBOARDING_SHOWWELCOME` | boolean, true 기본. 가상 시작 단계에 사용하며 최초 저장 후 고정 |
| `app.onboarding.show-membership` / `APP_ONBOARDING_SHOWMEMBERSHIP` | boolean, true 기본. false 분기도 지원; 구매/혜택 정책이 아님 |
| `app.membership.store.environment` / `APP_MEMBERSHIP_STORE_ENVIRONMENT` | `production` 기본, 격리 배포는 `sandbox`로 지정. 요청에서 재정의할 수 없다. |
| `app.membership.store.apple-app-identifier` / `APP_MEMBERSHIP_STORE_APPLEAPPIDENTIFIER`, `app.membership.store.google-app-identifier` / `APP_MEMBERSHIP_STORE_GOOGLEAPPIDENTIFIER` | 해당 배포가 허용하는 정확한 앱 식별자. 공급자의 앱 설정을 비워 두면 해당 카탈로그는 비어 있다. 자격 범위와 실제 매핑 확인은 [멤버십 인계](../TODO/BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-20261213)를 따른다. |
| `SERVER_ADDRESS/PORT` | loopback/8080 기본. 배포 bind 변경은 별도 환경 설정 |

위 수치는 연결 자원과 실패 대기의 **기술 기본값**이다. 상품·발송 일정·제품 자료 보존 정책이 아니다. 실제 연결 예산은 `(rolling 배포 중 살아 있는 API 수 × pool 상한) + worker + migration + Supabase 관리 연결 + 예비`로 별도 확인한다. JDBC direct를 기본안으로 두며 IPv4 제약 때 session pooler는 별도 검증 후 선택한다. transaction pooler는 세션 SET/prepared statement/transaction 호환성을 확인하기 전 사용하지 않는다.

설정 타입은 미지 필드를 거절한다. Boot 바인딩 실패 진단은 원문 값을 숨긴다. JWT 캐시·서명 검증은 Spring Security/Nimbus를 사용하며 JWKS 응답은1MiB 이하로 제한한다. 키 조회 실패/잘못된 응답/timeout은503, 잘못된 토큰은401이고 임의 Retry-After는 만들지 않는다. 이미 검증 가능한 캐시 키의 사용과 원격 로그아웃의 즉시 반영은 별개다.

주소의 명시 포트는1~65535다. JWKS의 redirect는 추적하지 않고 키 공급자 실패로 반환한다. 관리자가 확인한 고정 키 주소를 사용하는 계약이며 실제 공급자 주소가 redirect를 요구하면 설정 근거와 적용 조건을 먼저 검토한다. 입력 검증은400, 서버 반환값 검증은500으로 구분한다. Security firewall의 거절도 error 경로 재진입으로401이 되지 않게 공통400을 반환한다. 이 서버에 도달하기 전 proxy/TLS/HTTP parser 거절은 별도 배포 경계다.

지원하지 않는 응답 형식만 요구하는 Accept 헤더는 HTTP406/NOT_ACCEPTABLE이며500으로 숨기지 않는다. 이 공통 HTTP 협상 거절은 업무 오류·200 자원 상태와 별개다. 실제 endpoint를 구현할 때 적용되는 공통 프로토콜 오류도 해당 구현 명세에 연결하며, 이번에는115개 업무 API의 구현/검증 완료나 공급자 수신 응답으로 확대하지 않는다.

앱 JSON에는 unknown field·중복 key·잘못된 타입·정수 범위·null·UTC 밀리초를 검사한다. nullable 필수 필드는 `@param:JsonProperty(required=true)`로 생략과 null을 구분한다. 부분 PATCH의 존재 여부 모델은 해당 실제 endpoint에서 구현한다. UUID 입력은 ACCOUNT 계약대로 대소문자를 정규화하고 응답은 소문자다. 문자열 trim/정규화는 공통 파서에서 수행하지 않는다.

본문 한도는 각 `AppEndpointPolicy`에 명시한다. JSON의 크기는 실제 읽은 bytes로 검사하며 body 없는 명령과 구별한다. 현재는 압축 요청을415로 거절한다. FE의 JSON 전송 동작을 바꾸지 않으며 압축 지원이 필요하면 해당 입력 계약과 해제 후 한도를 함께 검증한다. MEM-008·009 공급자 callback은 별도 인증 경로와 2MiB UTF-8 JSON 한도를 적용한다. Google push 설정은 `app.membership.google-push.audience`, `email`, `subscription`이며 `local-origin`은 로컬·시험 루프백 전용이다.

앱 JSON은 `application/json`과 UTF-8만 받으며 다른 charset·잘못된 charset·wildcard media type은415다. 시각 입력은 네 자리 연도/밀리초 UTC이고24시·윤초를 다른 시각으로 보정하지 않는다. 응답 시각도 이 범위와 정밀도를 벗어나면 내부 오류로 처리한다. 이는 기존 전송 계약의 보존이며 새로운 제품 일정/보존 정책이 아니다.

## Migration과 권한

`prepareMigrations`가 기존 통합 원본 SQL을 읽어 **외곽 BEGIN/COMMIT만** 제거하고 `build/generated/migration-resources/db/migration/V1..V5`로 생성한다. 파일 순서는000→010→020→030→040이다. 기존 V1~V4 checksum은 보존하고 승인된 R01 확장을 V5로 추가한다. Flyway가 파일 단위 transaction과 history를 함께 소유한다. 동등성 시험은 나머지 본문·주석이 byte 단위 문자열로 같은지 검사한다.

제품 서버의 Flyway 자동 실행은 꺼져 있다. migration은 별도 명령이다.

```sh
# 승인된 전용 신규 DB의 설정을 비밀 관리 경로로 주입한 뒤 실행한다.
./gradlew --no-daemon migrateDatabase
```

필수 환경 이름은 `MIGRATION_JDBC_URL`, `MIGRATION_USERNAME`, `MIGRATION_PASSWORD`다. 공식 CA가 필요한 원격 DB는 선택 `MIGRATION_SSLROOTCERTIFICATEPATH`로 읽을 수 있는 인증서 파일을 전달한다. JDBC의 `sslrootcert`에만 설정하며 URL의 `sslmode=verify-full`은 유지한다. 로컬 전용일 때만 `MIGRATION_LOCAL=true`를 명시한다. 비밀값을 인자로 쓰거나 결과에 출력하지 않는다. 이 명령은 운영/공유 DB 적용 승인이 아니다.

`MIGRATION_LOCAL`은 미지정/`false`와 `true`만 허용하며 오타는 거절한다. CA 경로를 지정했다면 읽을 수 있는 일반 파일이어야 한다. runtime 시작 검사는 app·auth·storage·migration history의 CREATE/스키마 소유권·테이블/함수 소유권과 고권한 역할을 확인한다. S7-R07의 추가 권한 SQL과 두 거절 반례는 이번 일반PG에서 실제 실행했고 원인 메시지를 각각 확인했다.

- migration owner: `app`과 `app_migrations`를 생성·소유할 권한, 선행 관리 `auth.users`의 USAGE/REFERENCES. Auth·Storage 관리 객체를 생성·변경하는 권한은 요구하지 않는다.
- runtime: 필요한 app schema USAGE·DML·함수 EXECUTE. 앱/관리 객체 소유·CREATE·고권한 역할을 거절한다. 역할 생성/grant는 일반PG와 전용 로컬Supabase에만 적용했으며 원격 프로젝트에는 적용하지 않았다.
- V1~V4는 신규 설치 원본이며 history 없는 기존 `app`이면 실패한다. R01 V5는 유효한 V4 history를 가진 DB의 additive 이행을 격리 검증했다. 자동 baseline/repair/clean은 없다. 성공 파일은 남고 실패 파일 transaction은 rollback된다. 미적용 파일의 원인을 고친 뒤 재실행하며 이미 적용한 파일의 checksum은 변경하지 않는다.
- 최초 실제 환경에 적용한 뒤 원본 SQL을 계속 고쳐 migration 이력을 덮어쓰지 않는다. 이후는 검토한 별도 forward migration이 필요하다. V4→V5 합성 기존 데이터 이행은 시험했으며 실제 운영 데이터 적용은 별도 승인·부하 검증 대상이다. V5의 `app.apple_history_scan`에는 배포 runtime 역할의 필요한 DML을 별도 권한 절차로 부여하고, worker를 켜기 전에 확인한다. DDL에서 운영 역할명을 추정하거나 새 고권한 역할을 만들지 않는다.
- 조건부 측정/내부 지원 구조 생성은 기능 활성화가 아니다. 기존 조건부9행·6사안은 유지한다.

## 계정 API와 다음 기능 묶음

현재 제품 경로는 GET `/v1/me`, PUT `/v1/me/bootstrap`, GET/PUT `/v1/me/profile`, GET/PUT `/v1/me/preferences/reading`, GET/PUT `/v1/me/preferences/display`다. 현재 Auth 사용자 adapter는 검증된 요청 bearer와 고정 issuer의 `/user`를 사용한다. `/me`와 bootstrap에서만 DB 잠금 밖의 HTTP 조회를 한다. 실제 공급자를 호출하는 제품 코드와 자동 시험의 loopback 대역을 구분한다. body의 권한/사용자 ID를 받지 않는다.

프로필·설정은 `app.command_receipt`(논리 MutationReceipt)를 소비하고 원문·토큰을 저장하지 않는다. bootstrap은 Auth subject 자연 키와 같은 거래의 사용자/프로필/Reading list를 보장한다. 사진 연결은 assets 공개 서비스로 잠금과 준비 보호만 이전하며 업로드나 Storage URL을 만들지 않는다. 정규화 후 길이의 OpenAPI 확장 `x-normalized-maxLength`는 내장 AJV 검사기에 연결했다. 일반 OpenAPI 코드 생성기는 이 확장을 자동 강제하지 않으므로 FE의 기존 정규화와 서버 검증을 유지해야 한다.

추가 제품 경로는 GET `/v1/topics`, GET `/v1/recommendations`, GET `/v1/me/follows`, PUT `/v1/me/follows/{kind}/{targetId}`, GET `/v1/me/onboarding`, POST `/v1/me/onboarding/transitions`다. 추천은 explore/onboarding/refine 모두 지원한다. 카탈로그는 실제 persistence를 읽으며 운영 fixture 자동 입력은 없다. COM-002가 Follow 설정·해제를 담당하고 COM-003 작가 이메일 선택은 다음 후보다. 다음 관계 API의 범위·FE adapter·실제 카탈로그 준비는 [인계](../TODO/BACKEND_ONBOARDING_RESULT.md)를 따른다. 실제 로그인/원격 연결 전 프로젝트 signing key·issuer/audience/JWKS·publishable key, Auth 설정, 역할·FK·TLS/접속 방식을 확인한다. FE 연결·실제 로그인·기기 검사는 별도 범위다.


<a id="local-supabase-stage7"></a>

## 전용 로컬 Supabase 검증과 자원 수명

[2026-12-06 C/D 실행 결과](../TODO/BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206)는 첫 묶음 당시 근거다. 이번 계정/온보딩 구현에서는 보존된 Supabase를 시작/초기화하지 않았고 해당 시험을 재실행하지 않았다. 전체 명령 `check supabaseTest bootJar --continue`에서 JUnit71/71·실패/skip0이었다. 제품 소스/DDL 불변으로 bootJar는 UP-TO-DATE였으며 jar hash와 test fixture 미포함을 확인했다. 일반PG9시험·Supabase1시험의 검증 범위를 합쳐 전체 업무 연동으로 표현하지 않는다.

이 시험은 **전용 신규 Supabase 프로젝트에서 한 번 적용하는 시험**이다. 이미 app/app_migrations/foundation_fixture 또는 시험 역할이 있으면 거절하며 재실행하려고 자동삭제/clean/reset하지 않는다. 첫 시험 내 migration replay=0 검사는 기존 설치에 중복 적용하지 않는다는 뜻이다. 현재 보존 볼륨에는 이미 적용 결과가 있으므로 다시 supabaseTest를 실행하면 신규 조건에서 실패하는 것이 정상이다. 보존 데이터가 필요 없는지 확인하고 전용 볼륨의 명시적 정리 승인을 받은 뒤에만 새 상태 재현을 준비한다. 일반PG의9시험은 매번 새 일회성 컨테이너에서 자동 재현된다.

이번 고정 구성:

- CLI3.5.0: `build/tools/supabase-3.5.0/supabase`, 공식 darwin_arm64 archive/checksum 확인. 전역 설치하지 않음.
- 프로젝트/위치: kostolany-stage7 / `build/supabase-stage7/supabase/config.jsonc`(CLI init 생성 후 해당 build 경로에서만 설정).
- 설정: project_id=kostolany-stage7, db.major_version=17, api.port=55431, db.port=55432, db.shadow_port=55439, db.seed.enabled=false, db.pooler.enabled=false. api.schemas는public/graphql_public, auto_expose_new_tables=false. 실제 업무Data API 비노출 검증의 대체 근거는 아님.
- 미사용 서비스: studio/smtp/realtime/edge_runtime/analytics 비활성, storage는유지, auth는로컬 기본설정. site_url과 redirect는로컬만 사용. 외부 공급자 키/계정 없음.
- 네트워크: 전용 bridge kostolany-stage7-local, label kostolany.validation=stage7, host_binding_ipv4=127.0.0.1. **이 옵션만으로 충분하지 않았으므로 아래 명시적 포트 변환도 필수다.**
- CLI에만 `PATH="$PWD/validation:$PATH"`를 명령별 지정해 `validation/docker`가 공개 포트를127.0.0.1:55431~55439로 제한한다. 실제 Docker 바이너리/홈 설정은 바꾸지 않는다. 이 PATH를 Gradle/JVM 실행에 전역 적용하지 않는다.

작업 위치 BE에서, 승인한 새 프로젝트 설정과 네트워크를 준비한 뒤 사용하는 시작 명령의 형태다. 실제 socket과 충돌/환경을 먼저 확인하며 이 예시 자체는 새 환경 변경 승인이 아니다.

```sh
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock KOSTOLANY_DB_TEST_APPROVED=true DOCKER_CONFIG="$PWD/build/tmp/docker-cli" XDG_CONFIG_HOME="$PWD/build/tmp/supabase-config" XDG_CACHE_HOME="$PWD/build/tmp/supabase-cache" PATH="$PWD/validation:$PATH" build/tools/supabase-3.5.0/supabase start --workdir "$PWD/build/supabase-stage7" --network-id kostolany-stage7-local --exclude realtime,studio,postgres-meta,edge-runtime,logflare,vector,supavisor,mailpit
```

CLI의 원문 출력은 로컬 키/접속 비밀을 포함할 수 있으므로 로그/보고서에 그대로 저장하지 않는다. 이번 실행은 메모리에서 진행/오류 행만 선별하고 secret/token/password/JWT/접속URL 행을 제외했다. `status` 원문도 공유하지 않는다. start 완료 후 inspect에서 DB/Kong의 **실제** 바인딩127.0.0.1:55432/55431을 확인해야 한다. 고정 이미지 `public.ecr.aws/supabase/postgres:17.12.0.006`·project/workdir label·전용 network·관리 객체를 시험 코드에서도 다시 검사한다.

```sh
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true ./gradlew --no-daemon check supabaseTest bootJar --continue
```

runtime/migration 비밀은 시험 중 메모리에 만들고 외부 인자로 받지 않는다. Supabase bootstrap은 전용 컨테이너 내부 psql stdin만 사용한다. 합성 auth.users 행은 관리 API 대신 준비한 fixture이며 시험 뒤 해당UUID만 제거한다. 실제 로그인·메일·Storage 업로드를 실행하지 않는다.

종료는 같은 명령별 도구 환경에서 `supabase stop --workdir "$PWD/build/supabase-stage7" --project-id kostolany-stage7`를 사용한다. `--all`이나 `--no-backup`은 사용하지 않는다. 이번에는13:21:44 UTC에 정지 성공했고 전용 DB/Storage 볼륨2개와 네트워크를 보존했다. Docker Desktop은 계속 켜 둔다.

- Docker VM 내부 볼륨 위치: `/var/lib/docker/volumes/supabase_db_kostolany-stage7/_data`, `/var/lib/docker/volumes/supabase_storage_kostolany-stage7/_data`. Mac 프로젝트 폴더의 데이터 디렉터리가 아니다.
- 보존 자원 제거가 별도로 승인되면 이름/label·사용 중 컨테이너 없음·백업 필요 여부를 확인하고 이2개 볼륨과 전용 네트워크만 지정한다. Docker 전체 prune/reset 또는 기존 프로젝트 자원을 정리하지 않는다.
- 이미지 cache·도구·build 검증 결과는 재현 자료로 남겼다. 실제 사용자 홈 Docker 설정 및 전역 CLI/JDK를 수정하지 않았다.
