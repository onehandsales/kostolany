# Medium Parity 실행 계획

**프로필 연결 커밋 후속 — 2026-12-16.** 아이폰 저장·재실행·Cancel·통신 실패 Retry·A→B→A 격리를 사용자 확인했고 로컬 커밋 요청을 받았다. [입력 일치·커밋 범위](../FE_PROFILE_CONNECTION_RESULT.md#h-커밋-전-확인)를 따른다. 아래 미커밋 표시는 최초 작업 당시 이력이다. push·사진 연결·UX 문구 정리는 이번 범위에 추가하지 않는다.

**서비스7 본인 프로필 FE 연결 — 2026-12-16.** 앞선 온보딩은 `b9887d1`로 커밋했고 이번 프로필 변경은 미커밋으로 유지한다. 기존 UI에서 ACC-003/004 이름·소개·대명사 조회/저장, Cancel·CAS·응답 유실 복구·계정 전환 격리를 연결했다. [실제 시험·수정·아이폰 확인·잔여](../FE_PROFILE_CONNECTION_RESULT.md)를 따른다. 사진 업로드와 실제 사진 표시는 별도이며 텍스트 저장에서 기존 사진 ID를 보존한다. 전체 회귀에서 확인한 공개 표시 cache/사진 수명 문제를 보완했고 실제 기기 확인은 자동 검증과 분리한다. 아래 온보딩 미커밋 표시는 당시 이력이다.

**서비스7 관심사·Follow·온보딩 FE 연결 — 2026-12-16.** 기존 UI에서 실제 DIS-004/008·COM-001/002·ACC-005/006을 연결하고 저장·재개·같은 명령 복구를 검증했다. 사용자 승인으로 실제 Supabase에 기존 관심사38개만 등록했다. 실기기에서 발견한 UUID 등록·native 권한 조회 결함을 수정했고, **16:43 KST 기록 기준 아이폰의 관심사 저장·중간 재개·온보딩 완료·완료 후 재실행은 사용자 확인 완료**다. [실행 근거·아이폰 확인 순서·잔여](../FE_ONBOARDING_CONNECTION_RESULT.md)를 따른다. 추천 배치와 실제 작가/Publication Follow, 통신 실패·계정 전환의 기기 검증, Android 및 다른 FE 기능 연결은 별도다. 커밋·push는 하지 않는다.

**다음 세션 시작점 — 2026-12-15.** [현재 작업 상태·설정 경계·서버 재시작·다음 휴대폰 연결](../CURRENT_WORK_HANDOFF.md)을 먼저 확인한다. 실제 Supabase V1~V5 최초 적용은 끝났으므로 반복 초기화하지 않는다.

**서비스7 인증·계정 FE 연결 첫 묶음 — 2026-12-15.** 기존 이메일 인증 화면의 실제 source·세션 복원/갱신/로그아웃·Spring 계정 bootstrap·온보딩 조회를602dacc로 커밋했다. 승인 후 실제 Supabase에 V1~V5와 제한 runtime 역할을 적용하고 Mac Spring을127.0.0.1:8080에서 실행했다. [격리 검증·실제 DB/서버·기기 미검증](../FE_AUTH_ACCOUNT_CONNECTION_RESULT.md)을 구분한다. 사용자 시험 대상은 실제 휴대폰이며 기종·API 연결 주소·OTP/로그인·기기 검증은 남아 있다. 관심사·Follow·온보딩 전이 저장은 다음 연결 범위다.

**R01 후속 — 2026-12-15.** Medium 재현의 확정 계약 누락인 주기 멤버십 재조회와 Apple 누락 이력 복구를 승인한 V5로 보완했고 최종929개 격리 검사 통과를 확인했다. [R01 구현·독립 재검토·격리 실행·잔여](../BACKEND_MEMBERSHIP_REFRESH_RESULT.md)를 최신 후속으로 사용한다. 기존 전체 검수의 실패와 미구현 판단은 당시 이력으로 보존하며 실제 운영 활성화·공급자/FE/기기 연결과 조건부9행6사안은 별개다.

**서비스7 백엔드·DB 전체 재검수 — 2026-12-15.** [전체 API/DB 목록·규칙·재현/수정·새 실행 근거](../BACKEND_DB_FULL_REVIEW_RESULT.md#backend-db-full-review-20261215)를 확인한다. 115개 경로 등록과 격리 검증은 운영 준비 완료를 뜻하지 않는다. 조건부 9행·6사안, 실제 공급자/FE/기기 연결 및 운영 작업 잔여를 별도로 유지한다. 서비스8~10과 배포·커밋/push는 진행하지 않는다. 멤버십 주기 재조회·Apple 누락 이력 보충의 구현 누락 R01은 별도 설계/구현 잔여로 추적한다. 사진 준비 소진 경보의 추가 재검토는 같은 결과 문서 K절에 보존한다.

**서비스7 마흔다섯 번째 묶음 — 2026-12-15.** STA-003의 조건부 접수와 승인된 격리 입력을 기록한다. 실제 수집·인정·집계 운영의 승인 상태를 별도로 추적한다. [STA-003 구현과 격리 검증](../BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-20261215) · [커밋 전 재검토](../BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-precommit-20261215)

**서비스7 마흔네 번째 묶음 — 2026-12-15.** 작성자 월간·누적 통계, `null`과 완료 0의 구분, 누적 세대·커서 검증을 기록한다. STA-003과 실사용 수집·집계 운영은 후속이다. [STA-001·002 구현과 격리 검증](../BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-20261215) · [커밋 전 재검토](../BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-precommit-20261215)

**서비스7 마흔세 번째 묶음 — 2026-12-14.** Digest 최근 발행분과 본인 호 상세를 조회하고 각 페이지에 현재 공개 범위·차단·음소거를 적용한다. [NOT-008·009 검증](../BACKEND_DIGEST_RESULT.md#digest-reads-20261214) · [커밋 전 재검토](../BACKEND_DIGEST_RESULT.md#digest-reads-precommit-20261215)

**서비스7 마흔두 번째 묶음 — 2026-12-14.** 설치 proof·토큰 소유 확인·등록 세대·연결 해제 및 복구를 기록한다. 실제 발송과 FE·기기 연결은 후속이다. [NOT-006·007·010 구현과 격리 검증](../BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-20261214) · [커밋 전 재검토](../BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-precommit-20261214)

**서비스7 마흔한 번째 묶음 — 2026-12-14.** 알림 수신 선호 17개 조회, 필드별 저장과 동일 명령 복구를 기록한다. 기기 등록·Digest·실제 발송과 FE 연결은 후속이다. [NOT-004·005 구현과 격리 검증](../BACKEND_NOTIFICATION_PREFERENCES_RESULT.md#notification-preferences-20261214)

**서비스7 마흔 번째 묶음 — 2026-12-14.** 알림함·미읽음, 현재 목적지와 읽음 증거, 동일 읽음 명령 복구를 기록한다. 알림 생성·실제 발송·FE 및 기기 연결은 별도 범위다. [NOT-001~003 구현과 격리 검증](../BACKEND_NOTIFICATION_INBOX_RESULT.md#notification-inbox-20261214)

**서비스7 서른아홉 번째 묶음 — 2026-12-14.** 스냅샷·서명된 자격·완전한 자료 전달의 구현과 격리 검증을 기록한다. 실제 키·Storage·FE·기기 저장 연결과 CA-P03 확인은 후속 범위다. [MED-004·005 구현](../BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-20261214), [커밋 전 재검토](../BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-precommit-20261214)

**서비스7 서른여덟 번째 묶음 — 2026-12-14.** [MED-002·003 음원 준비와 재생 권한](../BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-20261214)에 불변 입력과 분할, 재사용, 유료 작업 결과 복구, 검증된 파일의 현재 재생 권한을 기록한다. [커밋 전 재검토](../BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-precommit-20261214)에 조각 경로·자동 확인 예산·버킷 격리·공유 음원 신청자별 자격을 기록한다. 실제 TTS 매핑·Storage 및 FE·기기 연결은 후속이다.

**서비스7 서른일곱 번째 묶음 — 2026-12-14.** [MED-001 듣기 음성 후보 조회](../BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-20261214)에 현재 멤버십 듣기 자격·검색·설정 상태·카탈로그 버전과 실행 근거를 기록한다. [커밋 전 재검토](../BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-precommit-20261214)에 미해결 배포 설정과 계정별 호출 제한을 검증했다. 실제 음성 매핑과 합성 및 FE·기기 연결은 후속 범위다.

**서비스7 서른여섯 번째 묶음 — 2026-12-14.** [MEM-008·009 공급자 통지 수신과 현재 자격 재검증](../BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-20261214)에 영속 접수와 공유 원장 반영 및 실제 스토어 연결 인계를 기록한다. [커밋 전 재검토](../BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-precommit-20261214)에서 결제 취소·수신 세대·미디어 유형 보완을 확인한다.

**서비스7 서른다섯 번째 묶음 — 2026-12-14.** [MEM-006·007 구매 복원과 본인 조정 결과](../BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-20261214)에 계정 결속·부분 성공·공유 검증 임대·버전 결속 페이지의 구현과 격리 검증 근거를 기록한다. [커밋 전 재검토](../BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-precommit-20261214)에 조회 장애·버전 상한·장기 미확정 경보 보완을 기록한다.

**서비스7 서른네 번째 묶음 — 2026-12-14.** [MEM-004·005 구매 검증과 본인 결과](../BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-20261214)에 검증 증거·거래·현재 권리의 원자성, Google acknowledge, 응답 유실 복구를 기록한다. [커밋 전 재검토](../BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-precommit-20261214)에서 작업 세대·전체 호출 기한·조회 종료 처리를 보완했다.

**서비스7 서른세 번째 묶음 — 2026-12-13.** [MEM-003 멤버십 구매 준비](../BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-20261213)에 구매 의도와 계정 결속, 현재 자격 재검사, 동일 명령 복구의 구현과 검증 근거를 기록한다. [커밋 전 재검토](../BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-precommit-20261213)에 확인 거래와 예약 구독의 원본 결속 검증을 기록한다.

**서비스7 서른두 번째 묶음 — 2026-12-13.** [MEM-001·002 멤버십 상품·현재 자격 조회](../BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-20261213)에 제품 구현, 검증 거래의 효력 경계, 공개 표시·Friend Link 회귀와 MEM-003 선행 조건을 기록한다. [커밋 전 재검토](../BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-precommit-20261213)에 예약 결속과 공개 가입 이력 시각의 검증을 기록한다.

**서비스7 서른한 번째 묶음 — 2026-12-13.** [SHR-001~003 공유 주소·Friend Link·현재 링크 접근](../BACKEND_SHARING_RESULT.md#sharing-implementation-20261213)에 제품 88/115개와 초기 격리 검증을 기록한다. [커밋 전 재검토](../BACKEND_SHARING_RESULT.md#sharing-precommit-review-20261213)에서 입력·응답 상한·자격 증명을 보완했고 전체 737개를 실행해 통과했다.

**서비스7 서른 번째 묶음 — 2026-12-13.** [Unsplash 외부 사진 준비와 선택 사용 기록](../BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-20261213)에 기존 사진 경로 연결, 전송·복구와 격리 검증 근거를 기록한다. 임대·회수 거래 실패 시 계속 처리하는 동작은 [추가 재검토](../BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-review-20261213)를 따른다.

**서비스7 스물아홉 번째 묶음 — 2026-12-13.** [AST-005·006 편집 사진 임시 보유](../BACKEND_ASSET_HOLD_RESULT.md#asset-hold-20261213)에 생명주기·경합·복구와 격리 검증 근거를 기록한다.

**서비스7 스물여덟 번째 묶음 — 2026-12-13.** [AST-004 사진 읽기 권한](../BACKEND_ASSET_ACCESS_RESULT.md#asset-access-20261213)에 문맥별 접근과 서명 및 철회 검증을 기록한다. 출처 검증 보완과 커밋 인계는 [추가 재검토](../BACKEND_ASSET_ACCESS_RESULT.md#asset-access-rereview-20261213)를 따른다.

**서비스7 스물일곱 번째 묶음 — 2026-12-12.** [AST-003·007 확인과 준비 상태 조회](../BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-20261212)에 로컬 사진 검증·임대·최종 저장 복구와 검증 근거를 기록한다. 준비 마감 경계와 최종 검사는 [추가 재검토](../BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-rereview-20261212)를 따른다.

**서비스7 스물여섯 번째 묶음 — 2026-12-12.** [AST-002 사진 자산 준비](../BACKEND_ASSET_PREPARATION_RESULT.md#asset-preparation-20261212)에 로컬 준비·복구·서명 발급, Unsplash 선택 접수와 검증 근거를 기록한다. 서명 후 DB 조회 실패와 앱 연결 유실은 [추가 재검토](../BACKEND_ASSET_PREPARATION_RESULT.md#asset-preparation-rereview-20261212)를 따른다.

**서비스7 스물다섯 번째 묶음 — 2026-12-12.** [AST-001 Unsplash 사진 후보](../BACKEND_ASSET_CANDIDATES_RESULT.md#asset-candidates-20261212)에 조회·선택 토큰·공급자 대역 및 준비 구현의 선행 조건을 기록한다. 공급자 오류·페이지 신호의 수정과 검증은 [추가 재검토](../BACKEND_ASSET_CANDIDATES_RESULT.md#asset-candidates-rereview-20261212)를 따른다.

**서비스7 스물네 번째 묶음 — 2026-12-12.** 기존 77개에 CNT-010을 추가했다. 멘션 검색·저장·발행·본문 연결은 [멘션 후보 결과](../BACKEND_MENTION_RESULT.md#mentions-20261212), 추가 시험과 커밋 인계는 [재검토 기록](../BACKEND_MENTION_RESULT.md#mentions-rereview-20261212)을 따른다.

**서비스7 스물세 번째 묶음 — 2026-12-11.** CNT-006·007을 포함한 제품 경로는 77/115개다. 발행 자격·참조·결과 재확인과 격리 증거는 [발행 결과 인계](../BACKEND_PUBLISH_RESULT.md#publish-20261211)를 따른다.

**서비스7 스물두 번째 묶음 — 2026-12-11.** CNT-008·009 제품 경로를 포함해 구현 대상은 75/115개다. 현재 토픽·Publication 작성권과 저장 재검증, 격리 결과와 발행 선행 조건은 [발행 옵션 조회 인계](../BACKEND_PUBLISHING_OPTIONS_RESULT.md#publishing-options-20261211)를 따른다.

**서비스7 스물한 번째 묶음 추가 재검토 — 2026-12-11.** [초안 사진의 준비 보호 이전과 검증](../BACKEND_DRAFT_RESULT.md#drafts-rereview-20261211)에 수정·회귀 및 커밋 인계를 기록한다.

**서비스7 스물한 번째 묶음 — 2026-12-11.** [초안 제품 API와 실행 근거](../BACKEND_DRAFT_RESULT.md#drafts-20261211)에 CNT-003~005의 소유권·재개·최초 저장·자동 저장과 남은 실제 연결 범위를 기록한다.

**서비스7 스무 번째 묶음 추가 재검토 — 2026-12-11.** [DIS-003 결함 수정과 커밋 인계](../BACKEND_DISCOVERY_RESULT.md#discovery-rereview-20261211)에 검색과 전체 회귀 근거를 기록한다. 제품은 70/115개다.

**서비스7 스무 번째 묶음 — 2026-12-11.** [DIS-001~003 홈 피드·Explore·검색](../BACKEND_DISCOVERY_RESULT.md#discovery-20261211)에 제품 70/115개와 격리 검증 근거를 기록한다. 실제 카탈로그·FE·공급자·기기와 조건부 9행·6사안은 후속이다.

**서비스7 열아홉 번째 묶음 추가 재검토 — 2026-12-11.** [DIS-005~007 커밋 인계](../BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-rereview-20261211)에 토픽 집계·큐레이션·글 공개 수명의 회귀를 기록한다. 제품은 67/115개다.

**서비스7 열아홉 번째 묶음 — 2026-12-11.** [DIS-005~007 토픽 상세·글·큐레이션 미리보기](../BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-20261211)에 제품 67/115개와 검증 근거를 기록한다. 실제 공급자·FE·기기 연결과 조건부 9행·6사안은 후속이며 서비스8~10은 미착수다.

**서비스7 열여덟 번째 묶음 추가 재검토 — 2026-12-11:** [공개 회원 유효 시작·앱 결속 수정과 커밋 인계](../BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-rereview-20261211). 제품 64/115개이며 최종 전체 check 586개를 실제 재실행해 통과했다. 실제 연결과 조건부 잔여는 인계를 따른다.

**서비스7 열여덟 번째 묶음 — 2026-12-11:** [DIS-009~012 공개 신원·글·목록·관계](../BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-20261211). 제품 64/115개와 이번 전체 check 584개 실제 실행·통과 근거는 위 기록을 따른다. 서비스7과 실제 연결·조건부 9행/6사안은 진행 중이며 서비스8~10은 미착수다.

**서비스7 열일곱 번째 묶음 — 2026-12-11:** [COM-021/022 신고 접수와 확정 조회](../BACKEND_REPORT_RESULT.md#report-backend-20261211). 제품60/115 및 격리 검증과 잔여는 위 기록을 따른다. 서비스7 진행 중이며 실제 프로젝트/FE/기기·조건부9행/6사안·8~10 미착수 판단을 유지한다.

**서비스7 추가 재검토 — 2026-12-11:** [S7-D06 토론 관리 추가 검증·로컬 커밋 인계](../BACKEND_DISCUSSION_RESULT.md#discussion-management-rereview-20261211). 제품58/115와 서비스7 진행 상태를 유지하며 시험3개 보강·최신 검사와 사용자 요청 커밋은 위 기록을 따른다. 실제 프로젝트/FE/기기·조건부9행/6사안·8~10 미착수는 유지한다. push·다음 신고 묶음은 수행하지 않는다.

**서비스7 열여섯 번째 묶음 — 2026-12-11:** [S7-D05 COM017~020 구현·검증·인계](../BACKEND_DISCUSSION_RESULT.md#discussion-management-20261210). 제품58/115이며 최신 실행과 잔여 판정은 위 단일 기록을 따른다. 서비스7 진행 중·실제 프로젝트/FE/기기·조건부9행/6사안·8~10 미착수는 유지한다. 다음 후보는 신고 접수/선택적 차단과 확정 결과 조회이며 자동 착수·커밋/push하지 않는다. 아래 수치는 과거 기록이다.

**서비스7 추가 재검토 — 2026-12-10:** [S7-D04 응답 원문·지문 경계 수정과 추가 회귀](../BACKEND_DISCUSSION_RESULT.md#response-commands-rereview-20261210). 제품54개와 서비스7 진행 상태를 유지하며 최신 검증·사용자가 요청한 로컬 커밋 인계는 위 기록을 따른다. 실제 프로젝트/FE/기기·조건부9행/6사안 및8~10 미착수는 유지한다. push·다음 기능은 자동 수행하지 않는다.

**서비스7 열다섯 번째 묶음 — 2026-12-10:** [S7-D03 댓글·답글·구절 응답 작성·본인 편집·삭제](../BACKEND_DISCUSSION_RESULT.md#response-commands-20261210). 제품54/115이며 기능별 검증·전체 검사·현재 잔여는 위 단일 기록을 따른다. 서비스7은 진행 중이고 실제 프로젝트/FE/기기·조건부9행/6사안과8~10 미착수는 유지한다. 다음 후보는 응답 반응·토론 관리이며 자동 착수하지 않는다. 아래51개/466개 및 커밋은 과거 근거다.

**최신 서비스7 추가 재검토 — 2026-12-10:** [S7-D02 토론·응답 조회의 버전/경합/구절 경계 보강](../BACKEND_DISCUSSION_RESULT.md#discussion-rereview-20261210). 제품51개와 서비스7 진행 상태는 유지한다. 제품 코드·DDL/OpenAPI는 불변이며 이번 검증·사용자 요청의 로컬 커밋 인계는 단일 기록을 따른다. 다음 응답 작성/편집/삭제와8~10은 미착수다.

**최신 서비스7 열네 번째 묶음 — 2026-12-10:** [S7-D01 COM010~013 제품 구현·검증·인계](../BACKEND_DISCUSSION_RESULT.md#discussion-final-20261210). 제품 API51개이며 서비스7은 계속 진행 중이다. 실제 프로젝트/FE/기기·조건부9행/6사안과8~10 미착수는 유지한다. 아래47개/434개 등은 과거 실행 근거다. 다음 기능·커밋/push를 자동 수행하지 않는다.

**최신 서비스7 열세 번째 묶음 — 2026-12-10:** [S7-R02 박수 추가 재검토·검증·후속 조건](../BACKEND_REACTION_RESULT.md#reactions-rereview-20261210). 제품 API는47개이며 제품 코드 불변·시험3개 보강과 이번 실행 결과는 단일 기록을 따른다. 실제 프로젝트/FE/기기·조건부9행/6사안은 유지하고 다음 기능·커밋/push는 수행하지 않는다. 아래45개/408개와 박수 미착수는 당시 이력이다.

**열두 번째 묶음 커밋 승인 — 2026-12-10:** 사용자 요청으로 S7-L13/14 읽기 이력 구현·추가 검토의 검증본을 로컬 커밋에 인계한다. 대상19파일의 최종 해시를 확인했고 제품/시험 변경과 검사 재실행은 없다. 아래 커밋 제외 표기는 당시 작업 조건으로 보존하며 push/배포·다음 COM008/009 구현은 시작하지 않는다.

**최신 서비스7 추가 재검토 — 2026-12-10:** [S7-L14 읽기 이력 시험3개 보강](../BACKEND_LIBRARY_RESULT.md#history-rereview-20261210). 제품45/115·전체check408개 성공·실패/오류/JUnit skip0, 제품/DDL 불변·bootJar UP-TO-DATE·기존 해시/main305개 byte 일치. 실제 프로젝트/FE/기기·측정·조건부9행/6사안은 유지한다. 커밋/push·다음 묶음은 수행하지 않으며 아래405개 등은 과거 실행이다.

**최신 서비스7 열두 번째 묶음 — 2026-12-10:** [S7-L13 LIB019~022 구현·검증·후속 인계](../BACKEND_LIBRARY_RESULT.md#history-20261210). 제품45/115·전체check405개 성공·실패/오류/JUnit skip0, 이번 생성 bootJar와 현재 main305개 byte 일치(최종 실행 UP-TO-DATE). 방문 문맥·글별 삭제 경계·전체 삭제 세대와 실제 HTTP/일반PG 연결을 확인했다. 실제 읽기 측정·프로젝트/FE/기기·조건부9행/6사안은 잔여다. 다음 박수 조회/명령 COM008/009는 후보이며 착수하지 않는다. 이번 커밋/push는 제외하고 아래 수치는 당시 이력으로 보존한다.

**최신 서비스7 추가 재검토 — 2026-12-10:** [S7-L12 개인 강조 실패 복구·페이지 검증 보강](../BACKEND_LIBRARY_RESULT.md#highlights-rereview-20261210). 제품41/115·전체check369개 성공·실패/오류/JUnit skip0, 제품/DDL 불변·bootJar UP-TO-DATE·기존 해시/main287개 byte 일치. 실제 프로젝트/FE/기기·조건부9행/6사안은 남았다. 검증 종료 HEAD는 bc21ff8이며 사용자 요청으로 S7-L11/12 검증본을 로컬 커밋에 인계한다. 다음 후보 LIB019~022는 착수하지 않는다.

**열 번째 묶음 커밋 승인 — 2026-12-10:** 사용자 요청에 따라 S7-L09/10의 검증본을 로컬 커밋으로 인계한 뒤 하이라이트 LIB-016~018 구현을 시작한다. commit 대상19파일의 마지막 검증본 해시를 확인했으며 push/배포와 새 묶음의 자동 커밋은 하지 않는다.

**최신 추가 재검토 — 2026-12-10:** [S7-L10 타인 공개 목록 저장 시험4개 보강](../BACKEND_LIBRARY_RESULT.md#library-saved-rereview-20261210). 제품/DDL 불변·전체check332개 성공·실패/오류/JUnit skip0, bootJar UP-TO-DATE·기존 해시/main272개 byte 일치다. 제품38개와 실제 FE/프로젝트/기기·조건부9행/6사안은 유지한다. 다음 묶음 미착수는 해당 검토 종료 시점의 판정이다.

**서비스7 열 번째 묶음 최초 구현 — 2026-12-10:** [S7-L09 타인 공개 목록 저장 조회·저장/해제](../BACKEND_LIBRARY_RESULT.md#library-saved-20261210). 두 제품 API를 추가해 누적38개이며 당시 전체check328개 성공·실패/오류/JUnit skip0, bootJar 재생성·main272개 byte 일치를 확인했다. 아래36개/304개 등은 더 이전 실행 근거다.

**아홉 번째 묶음 후속 커밋 승인 — 2026-12-10:** 사용자 요청으로 [메모·전체 순서 구현 및 S7-L08 추가 검토](../BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210)를 로컬 커밋에 포함한다. 마지막304개 통과본과 제품/시험/계약·bootJar 해시/main267개 일치를 확인했다. 아래 커밋 제외 문장은 당시 이력이며 push·배포·다음 기능 착수 승인은 아니다. 다음 후보는 LIB-013 저장한 타인 목록 조회 → LIB-015 타인 공개 목록 저장·해제다.

**아홉 번째 묶음 추가 재검토 — 2026-12-10:** [S7-L08 항목 집합 변경 후 replay·공백 지문·결과 조회 장애](../BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210)에 실제 HTTP/PG 시험3개를 보강했다. 제품36/115·제품 코드 불변, 전체check304개 통과·실패/오류/JUnit skip0. bootJar UP-TO-DATE·기존 해시/main267개 일치, 실제 FE/프로젝트/기기·조건부9행/6사안은 남는다. 다음 기능·커밋/push는 수행하지 않는다.

**서비스7 아홉 번째 묶음 — 2026-12-10:** [S7-L07 메모·전체 순서 구현/검증](../BACKEND_LIBRARY_RESULT.md#library-editing-20261210). 두 제품 API를 추가해36/115, 전체check301개 성공·실패/오류/JUnit skip0이다. 실제 FE/프로젝트/기기·조건부9행/6사안은 남았다. 다음 후보는 LIB-013/015 타인 목록 저장이며 이번에는 미착수다. 커밋/push·배포하지 않는다. [이직 목적과 재현 우선순위](#career-reproduction-20261210)를 유지한다.

**여덟 번째 묶음 후속 커밋 승인 — 2026-12-09:** 사용자 요청으로 [목록 관리 구현·S7-L06 추가 검토](../BACKEND_LIBRARY_RESULT.md#library-management-rereview-20261209)를 로컬 커밋에 포함한다. 마지막276개 통과본의 제품/시험/계약·bootJar 일치를 확인했다. 아래 커밋 제외 표현은 당시 이력이며 push·배포·다음 묶음 착수 승인은 아니다. 현재는 서비스7 내부 여덟 번째 묶음까지의 승인된 백엔드 격리 검증이며 다음 후보는 LIB-011 메모·LIB-012 재정렬이다.

**여덟 번째 묶음 추가 재검토 — 2026-12-09:** [S7-L06 이름 경쟁·삭제 후 이름 재사용·공개 철회 rollback](../BACKEND_LIBRARY_RESULT.md#library-management-rereview-20261209)에 실제 HTTP/PG 시험3개를 추가했다. 제품 코드 불변·전체check276개 성공, bootJar UP-TO-DATE·기존 해시/main264개 일치. 제품34/115·실제 연결 잔여·조건부9행/6사안을 유지하고 다음 묶음/커밋/push는 진행하지 않는다.

**서비스7 여덟 번째 묶음 — 2026-12-09:** [목록 이름·설명/공개 범위/삭제3개 API와 S7-L05 검증](../BACKEND_LIBRARY_RESULT.md#library-management-20261209). 실제 Spring HTTP↔일반PG·전체check273개 성공(실패/오류/JUnit skip0), 제품34/115. 최종 bootJar는 UP-TO-DATE·이번 생성본/main264개 일치다. DDL·FE·보존 Supabase 불변, 실제 프로젝트/기기·조건부9행/6사안 유지. 다음 후보는 LIB-011 메모→LIB-012 재정렬이며 이번에 시작하지 않는다. 커밋/push·배포 없이 보고 후 정지한다. 아래251개와 커밋 승인은 이전 묶음의 이력이다.

**일곱 번째 묶음 후속 커밋 승인 — 2026-12-09:** 사용자 요청으로 [목록 구현·S7-L04 재검토](../BACKEND_LIBRARY_RESULT.md#library-rereview-20261209)를 로컬 커밋에 포함한다. 마지막251개 통과본과 제품/시험/계약·bootJar 해시 일치를 확인했다. 아래 커밋 제외 표현은 당시 이력이며 push·배포·다음 묶음 착수 승인은 아니다. 다음 후보는 LIB-005/006/007 목록 관리3개다.

**일곱 번째 묶음 추가 재검토 — 2026-12-09:** [S7-L04 Restore receipt 보완](../BACKEND_LIBRARY_RESULT.md#library-rereview-20261209). 상세의 복구 incarnation 참조와 실제 저장의 불일치를 재현·수정했고 시험3개를 추가했다. 전체check251개 성공·실패/오류/JUnit skip0, bootJar 새 생성·main262개 byte 일치. 아래248개는 이전 실행 이력이다. 제품31/115·조건부9행/6사안·실제 FE/공급자 잔여를 유지하며 commit/push·다음 묶음은 하지 않는다.

**서비스7 일곱 번째 묶음 — 2026-12-09:** [목록 조회·생성·글 저장·Remove/Restore 구현·별도 재검토](../BACKEND_LIBRARY_RESULT.md#library-final-review). LIB-001/002/003/004/008/009/010/014의8개 제품 API를 추가해 누적31/115다. 실제 Spring HTTP↔일반PG·전체check248개 통과(실패/오류/JUnit skip0), bootJar 재생성·현재 main class262개 일치. 기존23개/214개는 이전 실행이다. FE/실제 프로젝트·카탈로그·기기와 조건부9행/6사안은 유지한다. 다음 후보는 목록 관리→메모/재정렬→타인 목록 저장이며 이번에 시작하지 않는다. 커밋/push·배포 없이 보고 후 정지한다.

**여섯 번째 묶음 후속 커밋 승인 — 2026-12-09:** 사용자 요청으로 [본문·설명·관련 글 구현과 S7-RD10 재검토](../BACKEND_READING_RESULT.md#reading-rereview-20261209)를 로컬 커밋한다. 직전 검증본과 제품/시험/계약 해시의 일치를 확인했다. 아래 커밋 제외 문장은 당시 이력이며 push·배포·다음 목록 묶음 착수 승인은 아니다.

**서비스7 여섯 번째 묶음 — 2026-12-09:** [본문·수준별 설명·관련 글 구현·최종 검증](../BACKEND_READING_RESULT.md#reading-rereview-20261209). CNT-001/002·DIS-013의3개 제품 GET과 실제 Spring/일반PG를 연결했다. 전체check214개 성공(실패/오류/JUnit skip0), 이번 bootJar 재생성·221개 현재 main class 일치. 누적 제품 API23/115이며 서비스7 전체 완료가 아니다. 실제 카탈로그·Friend Link 발급·Storage/실제Supabase·FE/기기·측정 및 조건부9행/6사안은 유지한다. 다음 후보는 목록 조회·저장·Remove/Restore이며 이번에는 시작하지 않는다. Git commit/push·배포 없이 보고 후 정지한다. 아래20개/175개는 이전 실행 이력이다.

**다섯 번째 묶음 후속 커밋 승인 — 2026-12-09:** 사용자 요청으로 [숨김·scope 구현과 추가 검토](../BACKEND_HIDDEN_STORY_RESULT.md#hidden-story-rereview-20261209)를 로컬 커밋한다. 아래 해당 작업의 커밋 제외 문장은 당시 이력이며 push·배포·다음 묶음 착수 승인은 아니다.

**다섯 번째 묶음 추가 재검토 — 2026-12-09:** [S7-H08 추가 시험·검토](../BACKEND_HIDDEN_STORY_RESULT.md#hidden-story-rereview-20261209)에서 서로 다른 scope Undo 차단과 실제 배치된 작가/Publication 추천 보존을 확인했다. 제품 불변·시험2개 추가·전체check175개 성공. 서비스7은 공통 기반과20/115 제품 API의 승인된 백엔드 격리 검증까지이며 전체 기능/FE 연동 완료가 아니다. 다음 후보는 콘텐츠 읽기·카드 조회 기반, 이후 목록 저장·Remove/Restore다. 이번에는 다음 묶음·커밋/push를 진행하지 않는다.

**서비스7 다섯 번째 묶음 — 2026-12-09:** 전체check173개 성공(실패/오류/skip0). [LIB-023 작업 수명·COM-007 Show less/Undo 구현과 검증](../BACKEND_HIDDEN_STORY_RESULT.md). 실제 제품 HTTP/일반PG의 scope 종료·removal 원문 정리·숨김/Undo·receipt·세션 격리를 연결했다. 새2개를 포함한 제품 API20개이며 서비스7 전체 완료가 아니다. 최종 검사 수치·미실행·조건부9행/6사안은 결과 기록을 따른다. 실제 Supabase/FE/기기·방치 scope worker·목록 Remove/Restore/피드 전체는 후속이다. 이번 커밋/push/배포·다음 묶음은 하지 않는다. 아래18개/다음 Show less 안내는 당시 이력이다.

**네 번째 묶음 후속 커밋 승인 — 2026-12-07:** 사용자 요청으로 [관계 API 구현·최종 검토](../BACKEND_RELATIONSHIP_RESULT.md#relationship-finalpass-20261207)를 로컬 커밋한다. 아래 해당 작업의 커밋 제외 표현은 당시 이력이며 push·배포·다음 묶음은 시작하지 않는다.

**네 번째 묶음 최종 추가 검토 — 2026-12-07:** [S7-M07](../BACKEND_RELATIONSHIP_RESULT.md#relationship-finalpass-20261207)의 차단 선행 경합을 실제 HTTP/DB로 확인하고 전체check150개 성공. 제품 불변·별도 검토 후 이번 범위의 발견된 미해결 오류0. 조건부·실제 연결 잔여를 유지하고 다음 묶음/커밋 없이 종료한다.

**네 번째 묶음 추가 재검토 — 2026-12-07:** [S7-M06](../BACKEND_RELATIONSHIP_RESULT.md#relationship-rereview-20261207) 조회/rollback 시험2개를 보강하고 전체check149개 성공을 확인했다. 새 제품 결함은 확인되지 않아 제품 코드·DDL/OpenAPI는 그대로이며 bootJar는 UP-TO-DATE·해시 일치다. API18개·조건부9행/6사안·다음 후보와 미검증 경계 유지, 다음 묶음/커밋/push 미실행.

**서비스7 네 번째 묶음 — 2026-12-07:** `aa6c45d` 기준 [COM-003~006 제품 구현·최종 검증](../BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review). A 개인 설정 세 종류 조회→B 작가 이메일→C 음소거→D 차단→E 연결·별도 검토 완료. 새4개 포함 제품 API18개, 전체check147개 성공·bootJar 새 생성. 실제 카탈로그·Supabase 프로젝트·메일·FE/기기·조건부9행/6사안은 유지한다. 다음 후보는 COM-007 Show less/Undo·LIB-023 scope와 선행 Story 접근 계약이며 이번에 시작하지 않는다. 커밋/push/배포 없이 보고 후 정지한다. 아래 이전 안내는 당시 이력이다.

**세 번째 묶음 후속 커밋 승인 — 2026-12-07:** 사용자 요청으로 [구현·추가 검토 결과](../BACKEND_ONBOARDING_RESULT.md#onboarding-rereview-20261207)를 로컬 커밋한다. 아래 해당 작업의 커밋 제외 문구는 당시 이력이며 push·배포·다음 관계 기능 착수는 승인 범위가 아니다.

**서비스7 세 번째 묶음 구현·검증 — 2026-12-07:** `ab290aa` 기준 [토픽·추천·팔로우·온보딩6개 API 결과](../BACKEND_ONBOARDING_RESULT.md#onboarding-rereview-20261207). A→B→C→D 완료, 실제 제품 HTTP↔일반PG·추가 경계2시험 보강 후 전체check123개 성공(이전121개 이력은 결과 문서에 보존). 제품 API는 기존8개 포함14개이며 전체115개 완료는 아니다. 실제 카탈로그 입력·Auth/Storage·FE/OS/기기와 조건부9행/6사안은 유지한다. 다음 후보는 COM-003 작가 이메일 선택과 Mute/Block 관계 API이며 이번에 시작하지 않는다. 커밋/push 없이 보고 후 정지한다. 아래 과거 미착수/다음 안내는 당시 이력이다.

**계정 커밋 후 추가 검토 — 2026-12-07:** `a2b5d7c` 구현 커밋과 [추가 경계 시험·재검토](../BACKEND_ACCOUNT_RESULT.md#account-post-commit-review-20261207)를 연결한다. 실제 공급자·FE/기기 및 조건부9행/6사안은 유지하고 다음 기능은 시작하지 않는다.

**서비스7 두 번째 묶음 구현·검증 — 2026-12-07:** `48b70cd` 기준 [계정·프로필·기본 설정8개 API 결과](../BACKEND_ACCOUNT_RESULT.md#account-final-review). A→B→C→D→E를 마쳤고 실제 제품 HTTP/일반PG·Auth 대역을 검증했다. 조건부9행/6사안·실제 Auth/Storage·FE/기기 잔여 유지. 다음 후보는 온보딩과 필요한 카탈로그/Follow 계약이며 이번에 시작하지 않는다. Git 커밋/push 없이 결과 보고 후 정지한다. 아래 첫 묶음 및 과거 미착수 판정은 당시 이력이다.

**서비스7 C/D 최신 실행 — 2026-12-06:** `a7fb1f0` 기준 [공통 기반 DB 실행·인계](../BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206). 일반PG9·로컬Supabase1·실제Spring 및 전체check/bootJar 확인, JUnit71/71. 승인된 첫 묶음A~D 완료다. 실제 프로젝트/기기/공급자·업무 API/FE 연결은 미완료이며 조건부9행/6사안은 유지한다. 다음 후보는 계정/bootstrap·프로필·설정 구현이고 이번에는 시작하지 않았다. 아래 환경 대기/미실행은 이전 기록이다.

**서비스7 최신 진행 — 2026-12-06:** `b307c4a` 기준 [백엔드 공통 기반 첫 묶음](../BACKEND_FOUNDATION_RESULT.md)을 착수했다. BE 빌드·JWT/HTTP·오류/설정 및 자동 검사를 구현했고, JDBC/Flyway·실제 Spring transaction 시험 코드를 작성했다. DB 환경 승인 대기로 이번 실제 DB/Supabase 실행은0이며 전체check는 DB 사전조건에서 실패한다. 첫 묶음/서비스7 전체 완료가 아니다. 조건부9행/6사안·기존 서비스6 인계를 유지하고 다음 계정/bootstrap·프로필·설정은 아직 시작하지 않는다. 아래 과거 “7 미착수”와 진행표는 당시 이력이다.

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](../../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](../../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

Facebook 제외 결정은 문서에 반영됐으며 현재 FE 모의 기능 제거는 [후속 구현 잔여](../FE_MEDIUM_BACKEND_HANDOFF.md#facebook-removal-20261204)다. P01을 공급자 대기로 다시 열지 않는다. 현재 상세 설계의 다음 영역은 결제·구독·혜택·미디어이며 CA-P03 확인은 별도 진행한다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**최신 상세 설계 — 2026-12-04:** 서비스10단계의5 내부 영역3 [목록·소통·탐색·공유](../../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 문서 작성·대조 검토를 마쳤다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)다. 20테이블·61 API·기기 공유 경계이며 판정은 [전용 체크리스트](../DB_API_DETAIL_CHECKLIST.md#library-community-progress)를 따른다. 다음은 결제·구독·혜택·미디어 상세다. 모바일 재현7단계와 아래 서비스9단계 과거 기록은 구분하며 전체 상세·실제 연동 완료가 아니다.

<a id="current-progress"></a>

## 선행 설계 진행 기록 — 2026-12-03

이 문서를 전체 진행 상태의 기준으로 사용한다. **1~6단계와 추가 iOS 안내 검사 순회는 종료했다. 7단계의 요구사항·[전체 기능 명세](../../AGENT/DESIGN/FUNCTIONAL_SPEC.md) 작성/검토에 이어 [데이터 관계 초안](../../AGENT/DESIGN/DATA_MODEL.md)을 작성·문서 대조 검토했다. [전체 API 윤곽](../../AGENT/DESIGN/API_OUTLINE.md)에 이어 [공통 설계 기준·전체 테이블 구성](../../AGENT/DESIGN/DB_API_FOUNDATION.md) 작성·문서 검토를 마쳤다. 다음은 영역별 DB·API 상세 설계다. 이번은 상세 설계 첫 작업 완료이며 전체 완료가 아니다. 새 사용자 검사 결과 대기는 0개다.** 이번 작업은 [원복 후 다시 확정한 기준](../../AGENT/PROJECT_SCOPE.md#reproduction-baseline-20261202)을 적용하며 실제 연동 완료와 구분한다. [요구사항 결과](../REQUIREMENTS_01_RESULT.md), [기능 명세 체크리스트](../FUNCTIONAL_SPEC_CHECKLIST.md#review-evidence), [데이터 관계 체크리스트](../DATA_MODEL_CHECKLIST.md), [API 윤곽 체크리스트](../API_OUTLINE_CHECKLIST.md)를 따른다.

**2026-12-03 진행 결정:** 요구사항 작성·재검토를 바탕으로 [전체 기능 명세 작성 → 전체 명세 검토 → DB·API 설계·검토 → 기능별 구현·연동 → 전체 통합 검증·수정 반복 → 출시·운영](#service-delivery-20261203)을 진행한다. 현재 기능 71개·품질 9개의 명세 작성/검토를 마쳤고 전체 DB·API 설계에서 데이터 관계 초안과 API 윤곽의 작성·문서 검토까지 진행했다. 관계 초안→API 윤곽→공통 기준/전체 테이블 구성→영역별 DB·API 동시 상세화/즉시 검토→DDL/OpenAPI 전체 대조 순서로 구체화하며, 누락 발견 시 문서·설계·구현과 검증 결과를 함께 보완한다.

**기존 추가 작업 — 공개 안내 Web:** 사용자의 요청으로 루트 `Web/`에 React + TypeScript 기반 홈·콘텐츠·출시 안내·개인정보·약관·지원/계정 삭제 안내 여섯 페이지를 구현했다. [당시 서비스 방향과 색상 결정](../../AGENT/PROJECT_SCOPE.md#public-web-20261202), [구현·검증 및 공개 전 잔여](../WEB_SUPPORT_01_RESULT.md)를 따른다. 기존 Web은 유지하며 무료화·AI 추가·새 문의/탈퇴 정책은 현재 앱 재현 이후 별도로 다룬다. 이 작업으로 기존 모바일 1~6단계 판정이나 7단계 설계 완료 여부를 바꾸지 않는다.

**현재 제품 결정:** 현재 FE 전체와 보관 Medium의 멤버십·구독·결제 흐름·혜택까지 그대로 재현한다. 무료화·AI 추가·새 문의/탈퇴 정책은 후속 작업이며 현재 요구를 바꾸지 않는다. 픽셀·폰트·크기 보정을 설계의 필수 선행 조건으로 삼지 않고 [기존 지원 경계](../../AGENT/PROJECT_SCOPE.md#optional-scope-20261202)를 유지한다.

기존 단계 종료의 진척 근거는 `20ebc81`(2026-12-02)에 포함된 기록이다. 사용자의 `git pull origin main` 직후 로컬 `main`과 `origin/main`이 해당 커밋으로 일치함을 확인하고, AGENT·TODO 진척 문서를 정리해 `211ef74`로 커밋했다. 당시 문서 정리는 제품 실행 검증이나 7단계 설계 작성을 포함하지 않았다.

이후 HEAD `211ef74`에서 실행한 기능 재검토·336 suites/1,939 tests 통과·1 skip은 [별도 실행 근거](../../AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md#functional-review-20261202)를 따른다. 과거 자동 검사 수치를 새 실행 결과로 사용하지 않는다. 당시 제품 범위 문서 갱신은 AGENT·TODO에 한정했으며 이후 별도로 승인된 Web 구현·검증은 위 추가 작업 결과에서 확인한다.

<a id="stage-status-20261127"></a>

### 현재 7단계 상태와 다음 작업

| 단계 | 현재 판정 | 다음 조건 |
| --- | --- | --- |
| 1. 모바일 실행 환경 | **Android·iOS 시뮬레이터 준비·실행 확인 완료** | Mac의 native 빌드·설치와 [iOS 후속 검사 결과](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-user-checks-finished-20261202)를 추가했다. 기존 Android 확인을 보존하고 같은 검사를 반복하지 않는다. |
| 2. 공통 디자인 | **보정·차이 정리 종료** | [잔여6분류/근거/담당](../FE_COMMON_DESIGN_02_RESULT.md#stage-2-closeout-20261127)을 유지한다. 새 공통 결함/원본 근거가 있을 때 해당 항목만 재검토한다. |
| 3. 핵심 조작 | **안내한 현 구현 범위 Android·iOS 사용자 검사 종료** | 기존 Android31개와 iOS 순차 확인을 보존한다. 별도 미해결·세부 미확인·모드 차이는 유지하며 일괄 통과로 변경하지 않는다. |
| 4. 나머지 화면·흐름 | **안내한 현 구현 범위 Android·iOS 사용자 확인 완료** | 전체 원본 목록과의 매핑·차이 판정은6단계에서 정리했다. 사용자 확인을200화면 전수 동일성으로 확대하지 않는다. |
| 5. 종합 실행 검증 | **에뮬레이터 기준 종료·추가 iOS 1~34번 순회 종료** | 마지막33/34번까지 사용자 확인을 기록했다. 실제 휴대폰·외부 효과 검증과 구분하며 같은 사용자 검사를 반복하지 않는다. |
| 6. 전수 완료 판정 | **연결·항목별 판정 완료·iOS 실행 근거 추가** | [기존 감사 및 iOS 후속 기록](../FE_MEDIUM_PARITY_22_RESULT.md#decision)을 연결했다. 기존 미지원/차이/미확인과 새 간헐 경고 등을 유지하며 전체 원본 동일성 통과로 확대하지 않는다. |
| 7. 공식 기능 확인→요구사항·기능 명세·DB·API | **진행 중 — 요구사항·기능·관계·API 윤곽 및 공통 기준/전체 테이블 구성 완료·계정 작성12/12·계약 대조11/12, 콘텐츠 작성17/17·계약 대조16/17·조건부1(Unsplash 오프라인), 영역3 작성/대조62/62·계정 P01/다른 영역 T08·실제 환경 잔여** | [공통 기준·구성](../../AGENT/DESIGN/DB_API_FOUNDATION.md)·[검토](../DB_API_FOUNDATION_CHECKLIST.md)를 입력으로 영역별 DB/API 상세 설계. 영역별 최신 판정은 [전용 체크리스트](../DB_API_DETAIL_CHECKLIST.md)를 따른다. 공식 자료 조회는 공급자의 일부 외부 경계이며 실제 설정/실거래·제품 실행·Gummble 재조사는 미수행. |

<a id="stage7-deliverables-20261127"></a>

### 7단계 산출물 — 요구사항 정의·기능 명세·DB·API

현재 FE 전체와 6단계의 지원/미지원·모의·외부 미연결·미확인 기록을 입력으로 삼는다. 확인된 Medium 기능을 먼저 재현하고 기능·UX/UI 축소는 이후 별도 결정으로 진행한다. 요구사항에는 구현 상태와 현재 필수 범위 여부를 각각 표시한다. Medium 공식 설명에서 확인한 사실과 우리 서비스가 채택할 정책을 구분한다. 화면이나 FE mock 타입만으로 Medium 내부 API/DB 구조를 확정하지 않는다.

| 산출물 | 현재 상태 | 정리할 내용 |
| --- | --- | --- |
| [요구사항 정의서](../../AGENT/DESIGN/REQUIREMENTS.md) | 현재 FE·Medium 재현 기준 작성 | 사용자·기능·권한·멤버십/결제/혜택·수용 기준·원본/FE 추적 |
| [전체 기능 명세서](../../AGENT/DESIGN/FUNCTIONAL_SPEC.md) | 작성 80/80·문서 검토 80/80 | 12개 기능 영역·공통 품질·63개 흐름/27개 FE 영역/C72 대조, [기술 인계 T01~T09](../../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#design-handoff)와 변경 시 검토 재개 |
| [데이터 관계 초안](../../AGENT/DESIGN/DATA_MODEL.md) | 작성·문서 대조 검토 완료 | 전체 요구 ID별 논리 객체·개수/선택 여부·소유권·공개/삭제·저장 위치·확정 단위 |
| DB 상세 설계 | 진행 중 — [공통 기준·전체 구성](../../AGENT/DESIGN/DB_API_FOUNDATION.md) 완료; [계정](../../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md)·[콘텐츠/파일](../../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md) 작성·대조 및 조건부 잔여, 전체 컬럼/DDL 미완료 | API 윤곽과 대조해 물리 식별자·키·제약·조회/인덱스·버전/충돌·보존/삭제·migration 구체화 |
| [API 윤곽](../../AGENT/DESIGN/API_OUTLINE.md) | 요구80개 작성·문서 대조 검토 완료 | 116개 HTTP 후보·비API/내부 처리, 권한·입력/결과·논리 데이터·실패/재시도·외부 의존 |
| API 상세 설계 | 진행 중 — 공통 기준 완료; 계정 JSON·조건부 외부 계약 작성·대조, 전체 최종JSON/OpenAPI 미완료 | 최종 DTO/JSON·HTTP/오류·한도·정렬/페이지·멱등/버전·공급자 계약을 DB 상세와 함께 확정 |

**전체 기능 명세 작성·검토를 마친 뒤 DB와 API를 함께 설계·검토한다.** 요구 ID별로 기능 명세 → 데이터 관계 → API 계약 → 검증 근거를 연결하며, 요구사항 작성과 네 산출물 전체 완료는 구분한다. 실제 서버/DB·OAuth·발송·결제·업로드는 후속 구현 대상이며 이번 문서 작업에서 실행하지 않는다.

<a id="service-delivery-20261204"></a>

### 현재 서비스 10단계 — 2026-12-04

**최신 판정 — 2026-12-15.** 1~2 검토 완료, 3~4 STATS 조건부 2건, 5 조건부 9행·6사안, 6 조건부 구현 인계를 유지한다. 서비스7은 STA-003을 포함해 Spring 등록 115/115개와 커밋 전 전체 검사 900개를 격리 검증했다. STA-003은 합성 설정에서 접수·복구를 확인했고 운영 기본 설정에서는 접수가 비활성이다. 실사용 수집·인정·집계 운영과 실제 외부 서비스·프로젝트·FE·기기 연결은 후속이다. 서비스8~10은 미착수다. [STA-003 커밋 전 재검토](../BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-precommit-20261215)

**직전 판정 — 2026-12-15.** STA-001·002를 포함해 제품 114/115개 경로와 커밋 전 전체 검사 889개를 격리 검증했다. [STA-001·002 커밋 전 재검토](../BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-precommit-20261215)

**직전 판정 — 2026-12-15.** NOT-008·009까지 제품 112/115개 경로와 커밋 전 전체 검사 880개를 격리 검증했다. [NOT-008·009 커밋 전 재검토](../BACKEND_DIGEST_RESULT.md#digest-reads-precommit-20261215) · [직전 기기 등록 재검토](../BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-precommit-20261214)

**직전 판정 — 2026-12-14.** MED-004·005까지 제품 102/115개 경로를 구현하고 커밋 전 전체 검사 837개를 격리 검증했다. [MED-004·005 커밋 전 재검토](../BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-precommit-20261214)

**직전 판정 — 2026-12-14.** [MED-001 커밋 전 재검토](../BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-precommit-20261214)까지 제품 98/115개 경로와 전체 검사 808개를 격리 검증했다.

**직전 판정 — 2026-12-14.** [MEM-008·009 공급자 통지 수신과 현재 자격 재검증](../BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-20261214)까지 제품 97/115개 경로를 격리 검증했다. 커밋 전 전체 검사 802개가 통과했다.

**이전 판정 — 2026-12-10 S7-D03:** 1~2 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지한다. 7은 [응답 작성·편집·삭제까지의 BE 구현·검증](../BACKEND_DISCUSSION_RESULT.md#response-commands-20261210) 제품54/115이며 현재 실행 근거와 잔여는 해당 기록을 따른다. 실제 FE/프로젝트/기기 연결은 남고 8~10은 미착수다.

**직전 판정 — 2026-12-10 S7-L12:** 1~2 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계 유지. 7은 [개인 강조까지 승인된 BE 구현/격리 검증](../BACKEND_LIBRARY_RESULT.md#highlights-rereview-20261210) 제품41/115·전체check369개 성공이며 실제 FE/프로젝트/기기는 남았다. 8~10은 미착수다.

**직전 판정 — 2026-12-10 S7-L10:** 1~2 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계 유지. 7은 [타인 목록 저장까지 승인된 구현/추가 재검토](../BACKEND_LIBRARY_RESULT.md#library-saved-rereview-20261210) 제품38/115·전체check332개 성공이며 실제 FE/프로젝트/기기는 남았다. 8~10은 미착수다.

**직전 판정 — 2026-12-10 S7-L08:** 1~2 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계 유지. 7은 메모/순서 추가 재검토까지 제품36/115·전체check304개 성공이며 실제 FE/프로젝트/기기는 남았다. 8~10은 미착수다. 근거는 [S7-L08](../BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210)이다.

**직전 판정 — 2026-12-10 아홉 번째 묶음 최초 검증:** 1~2 문서 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지한다. 7은 [메모/전체 순서 구현·격리 검증](../BACKEND_LIBRARY_RESULT.md#library-editing-20261210)까지 제품36/115·전체check301개 성공이며 실제 프로젝트/FE/기기 연결은 남았다. 8~10은 미착수다.

**직전 판정 — 2026-12-09 여덟 번째 묶음:** 1~2 문서 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지한다. 7은 [목록 메타 수정·공개 범위·삭제의 승인된 구현/S7-L06 추가 검증](../BACKEND_LIBRARY_RESULT.md#library-management-rereview-20261209)까지 누적34/115 제품 API·전체check276개 성공이며 실제 프로젝트/FE/기기 연동은 남았다. 8~10은 미착수다.

**직전 판정 — 2026-12-09 일곱 번째 묶음:** 1~2 문서 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지한다. 7은 [목록 조회·저장·Remove/Restore의 승인된 구현·S7-L04 재검토](../BACKEND_LIBRARY_RESULT.md#library-rereview-20261209)까지 누적31/115 제품 API·전체check251개 성공이며 실제 프로젝트/FE/기기 연동은 남았다. 8~10은 미착수다.

**직전 판정 — 2026-12-09 여섯 번째 묶음:** 1~2 문서 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지했다. 7은 [본문·설명·관련 글의 승인된 구현·격리 검증](../BACKEND_READING_RESULT.md#reading-rereview-20261209)까지 누적23/115 제품 API·전체check214개 성공이었으며 실제 프로젝트/FE/기기 연동은 남았다. 8~10은 미착수였다.

**직전 판정 — 2026-12-09 다섯 번째 묶음:** 1~2 문서 검토 완료,3~4 STATS2조건부,5 조건부9행/6사안,6 조건부 구현 인계를 유지한다. 7은 [공통 기반과 다섯 묶음의 백엔드 구현·추가 검토](../BACKEND_HIDDEN_STORY_RESULT.md#hidden-story-rereview-20261209)까지 진행했으며 제품 API20/115·전체check175개 성공이다. 일반PG/Spring 실행과 첫 묶음의 제한된 로컬Supabase 근거는 있으나 실제 프로젝트·공급자·FE/기기 연결은 남았다. 8~10은 미착수다. 아래 과거 판정과12월4일 표는 현재 구현 상태가 아닌 이력이다.

**당시 판정 — 2026-12-06:** 기준3699379의 [서비스6 전체 검토](../DB_API_STAGE6_REVIEW.md)를 수행했다. 아래 12월4일 표의 상태는 당시 이력이다. 현재1~2는 문서 재검토 완료,3~4는80개 대조/78적합·STATS2조건부,5는 상세135작성/126계약검토·조건부9행/6사안 및73테이블/831컬럼/115HTTP 통합·정적/일반PG 제한 실행 근거가 있다. 6은 문서 대조·보완 후 조건부 인계이며 전체 계약 동결이 아니다. 7은 미착수이고 확정 부분의 구현과 해당 환경/공급자 선행 조건을 구분해 진행할 수 있다. 실제 Supabase·Spring·공급자·기기 미검증은 유지한다.

대화에서 합의한 아래 10단계를 현재 서비스 진행 기준으로 사용한다. **기존 모바일 재현 7단계와 다른 분류**이며, 모바일 7단계 안에서 시작한 설계를 서비스 1~6으로 세분한 것이다. 모바일 1~6단계의 기존 확인 결과를 변경하거나 실제 서버 연동 검증으로 확대하지 않는다.

| 서비스 단계 | 작업·문서 | 현재 판정 |
| --- | --- | --- |
| 1 | [요구사항 정의](../../AGENT/DESIGN/REQUIREMENTS.md) | 기존 작성·문서 검토 완료 |
| 2 | [전체 기능 명세와 검토](../../AGENT/DESIGN/FUNCTIONAL_SPEC.md) | 기존 작성·문서 검토 완료 |
| 3 | [데이터 관계 초안](../../AGENT/DESIGN/DATA_MODEL.md) | 기존 작성·문서 검토 완료 |
| 4 | [전체 API 윤곽](../../AGENT/DESIGN/API_OUTLINE.md) | 기존 작성·문서 검토 완료 |
| 5 | [DB·API 상세 설계](../../AGENT/DESIGN/DB_API_DETAIL.md) | **진행 중**. 공통 기준 완료, 계정·콘텐츠/카탈로그/파일에 이어 영역3 목록·소통·탐색·공유 작성·대조 완료(62/62). 기존 기술/공급자 조건부 항목은 별도 유지. [전용 체크리스트](../DB_API_DETAIL_CHECKLIST.md) 참조 |
| 6 | 전체 상세 설계 검토 | 전체 영역·DDL/OpenAPI 정리 후 수행. 각 영역의 문서 검토와 별개 |
| 7 | 기능별 구현·연동 검증 | 예정. 실제 DB/API·FE·공급자 결과 확인 |
| 8 | 전체 통합 검증·수정·재검증 | 예정. iOS·Android 및 기능 간 흐름 반복 검증 |
| 9 | 출시 준비·배포·스토어 심사 | 예정. 운영·복구·정책/지원·제출·승인·배포 결과 구분 |
| 10 | 운영·유지보수·개선 | 출시 후 지속. 문서·코드·검증 근거 함께 갱신 |

5단계 내부 순서는 공통 기준/전체 구성 → 영역별 DB·API 동시 상세화/즉시 검토 → 전체 DDL·OpenAPI 통합·검증이다. 과거 9단계의1·2는 현재2, 과거3은 현재3~6, 과거4는 현재7, 과거5·6은 현재8, 과거7·8은 현재9, 과거9는 현재10에 대응한다. 현재1 요구사항은 과거 표의 선행 작업이었다. 7~8에서 구현·보완을 반복하며 1~6과10에서도 누락이 생기면 영향받는 문서·검토를 다시 연다.

<a id="service-delivery-20261203"></a>

### 과거 서비스 9단계 기록 — 2026-12-03

아래 표와 당시 상태 설명은 이력으로 보존한다. 현재 단계 번호·판정에는 위 2026-12-04의 10단계를 적용한다.

아래 **서비스 순서 1~9는 기존 모바일 재현 1~7단계와 별개**다. 기존 재현 1~6단계의 종료를 유지하고, 7단계에서 시작한 요구사항 이후의 상세 설계·실제 연동·출시·운영을 연결한다. 현재 요구사항에 이어 아래 1·2번의 전체 기능 명세 작성·문서 검토를 완료했다. [기능 검토](../FUNCTIONAL_SPEC_CHECKLIST.md)와 [관계 초안 검토](../DATA_MODEL_CHECKLIST.md)의 근거를 따르며 3번은 데이터 관계/API 윤곽·공통 기준/전체 구성 검토 후 영역별 상세 설계가 남은 상태로 진행 중, 4~8번은 미착수, 9번은 출시 후 지속 작업이다. 이번 결과는 문서 작성/검토이며 DB/API 상세 설계·앱 실행·실제 연동·배포 완료가 아니다.

| 서비스 순서 | 작업 | 완료 또는 진행 기준 |
| --- | --- | --- |
| 1 | 전체 기능 명세 작성 | 현재 요구사항·FE·보관 Medium의 전체 범위를 기능 명세에 연결한다. 진입·권한·입력·상태·결과·취소·복귀·실패·재시도 및 기능 간 연계를 명시한다. 지원/미지원·모의·외부 미연결의 경계를 보존한다. |
| 2 | 전체 기능 명세 검토 | 요구 ID와 원본 흐름·FE 기능의 연결, 공통 권한·상태·삭제·저장 정책을 대조한다. 설계에 필요한 누락·모순을 해결하고 차이·제약·검토 근거를 기록한다. 공급자 설정 등 기술 설계에서 결정할 항목은 기능 범위 누락과 구분해 인계한다. |
| 3 | DB·API 설계 및 검토 | 전체 데이터 관계·소유권·상태·제약과 API 요청·응답·권한·오류·중복/충돌·외부 연동을 함께 설계한다. 기능 명세와 대조하고 구현에 필요한 결정 및 검증 시나리오를 정리한다. |
| 4 | 기능별 구현 및 연동 검증 | 설계에 따라 기능별로 실제 서버·DB·외부 연동과 FE를 연결한다. 관련 정상·실패·권한·저장/재조회·복구 동작을 실제 수행 범위와 환경별로 확인한다. |
| 5 | 전체 서비스 통합 검증 | 전체 기능의 연결된 흐름과 여러 사용자·세션·플랫폼 사이의 결과를 확인한다. iOS·Android에서 기능 간 영향, 재진입·재실행, 권한 변경·실패·재시도를 검증하고 실제 외부 효과와 mock을 구분한다. |
| 6 | 수정·보완 및 재검증 | 누락·충돌·결함의 근거를 기록하고 관련 문서·설계·코드를 보완한다. 수정한 동작과 영향받는 기존 기능을 재검증하며 필요하면 4·5를 반복한다. |
| 7 | 출시 준비 | 필수 수용 기준·출시 차단 결함·미검증 범위와 잔여 처리 계획을 확인한다. 운영 설정, 모니터링·복구, 공개 안내 페이지, 스토어 제출 자료와 당시 적용 요건을 점검한다. |
| 8 | 배포·앱 심사·출시 | 승인된 범위에서 서버·웹 배포와 핵심 동작을 확인하고 앱을 두 스토어에 제출·출시한다. 배포, 심사 제출, 승인, 사용자 배포의 실제 결과를 각각 기록한다. |
| 9 | 운영·개선 | 오류·사용자 제보·성능·데이터/외부 연동 이상을 지속 관찰한다. 발견 항목을 기록하고 복구·수정·재검증·배포 후 확인을 반복한다. 운영 시작을 유지보수 종료로 표시하지 않는다. |

**4~6은 구현·검증·보완을 반복하는 구간이다.** 수정은 6번까지 미루지 않으며 1~3에서도 누락과 충돌을 발견하면 바로 보완한다. 9번 운영에서도 같은 절차를 계속한다. 전체 범위를 명세한 뒤 설계한다는 순서는 문서가 다시 바뀌지 않는다는 뜻이 아니다. 기술적 실현 가능성은 명세 작성 중 확인할 수 있고, 설계·구현에서 새로 확인한 사실은 영향받는 요구·명세로 되돌려 반영한다.

발견 항목의 처리 기준은 [QLT-LOOP-001 지속 검증 규칙](../../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification), 항목별 상태와 근거는 [후속 항목 관리](../FE_MEDIUM_PARITY_BACKLOG.md#service-followups)를 따른다. `발견 → 근거·영향 확인 → 관련 문서/설계/코드 보완 → 해당 기능·연결 흐름 재검증 → 근거로 종료 또는 재개`를 유지한다. 현재 제품 범위의 누락 보완과 재현 후 무료화·AI 추가 같은 새 제품 변경은 구분한다.

### 문서별 책임과 읽는 순서

| 확인할 내용 | 기준 문서 | 읽는 방법 |
| --- | --- | --- |
| 현재 단계·다음 작업 | 이 문서의 현재 진행 | 날짜별 진행 메모보다 이 상태표를 우선한다. |
| 재현 요구사항 | [정의서](../../AGENT/DESIGN/REQUIREMENTS.md), [작성 결과](../REQUIREMENTS_01_RESULT.md) | 현재 기능 보존·연동 목표·원본 미수록 경계를 구분한다. |
| 전체 기능 명세·검토/재개 | [명세 색인](../../AGENT/DESIGN/FUNCTIONAL_SPEC.md), [체크리스트](../FUNCTIONAL_SPEC_CHECKLIST.md) | 명세는 AGENT/DESIGN, 작성/검토 상태·발견 사항은 TODO 한 곳에서 관리한다. |
| 데이터 관계·다음 상세 설계 | [관계 초안](../../AGENT/DESIGN/DATA_MODEL.md), [추적/검토](../DATA_MODEL_CHECKLIST.md) | 기능 명세→관계/저장 경계→API 윤곽·DB/API 상세로 연결하며 논리 초안과 실제 테이블을 구분한다. |
| Android·iOS 실행·사용자 확인 | [모바일 실행 결과](../FE_MOBILE_EXECUTION_01_RESULT.md#current-mobile-status) | 플랫폼별 실제 수행 범위와 세부 미확인을 구분한다. |
| 6단계 감사·지원 경계·설계 입력 | [Parity22](../FE_MEDIUM_PARITY_22_RESULT.md#decision) | 11월27일 감사와 12월2일 iOS 추가 근거를 구분한다. |
| 잔여 항목·처리 방향 | [현재 잔여](../FE_MEDIUM_PARITY_BACKLOG.md#current-residuals) | 결함·미확인·미지원·수용한 차이·외부 미연결을 구분한다. |
| 7단계 입력 | [H01~H11](../FE_MEDIUM_PARITY_22_RESULT.md#handoff), [FE 계약 인계](../FE_MEDIUM_BACKEND_HANDOFF.md) | FE mock 계약을 확정된 서비스 정책·DB·API로 간주하지 않는다. |
| 원본 관찰 요구·과거 계약 | REQUIREMENTS_01~08·FLOWS·UNKNOWN·CONTRACTS 및 기존 Goal 결과 | 원본 ID·질문·과거 검증을 보존한다. 7단계 자체 서비스 요구사항 정의서와 구분한다. |

### 다음 작업의 범위

다음은 **DB·API 상세 설계**다. [데이터 관계 초안](../../AGENT/DESIGN/DATA_MODEL.md)을 바탕으로 [검토한 API 윤곽](../../AGENT/DESIGN/API_OUTLINE.md)의 조회/명령·권한·입력/결과·실패/재시도와 맞춰 DB 물리 스키마와 API 상세 계약을 함께 구체화·전체 검토한다. [T01~T09](../../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#design-handoff)의 실제 상품/거래·기기/파일·발송/집계·공개 주소 계약을 확인하고, 자료에 없는 제품 선택이 실제로 필요할 때만 사용자에게 결정 근거를 제시한다. 무료화·AI·새 지원/탈퇴 운영을 선행 조건으로 추가하지 않는다.

편집기 기준선·간헐 경고·세부 미확인 및 원본/외부 서비스 차이는 [현재 잔여](../FE_MEDIUM_PARITY_BACKLOG.md#current-residuals)에서 찾는다. 새 결함이나 정책 결정이 필요한 항목만 해당 범위에서 검토하며 이미 확인한 검사 전체를 반복하지 않는다.

## 진행 결정과 실행 계획의 이력

아래 날짜별 '현재·최신·다음·대기'와 커밋/push 요청은 각 기록 시점의 상태다. 새로운 작업 승인이나 현재 실행 지시로 사용하지 않는다. 기존 검사 번호·명시적 앵커·묶음 배정은 추적을 위해 보존한다.

**2026-12-02 Git 반영·작업 종료 인계:** 사용자 요청에 따라 iOS 검사 중 누적된 보정·회귀 테스트·진행 문서를 `main`에 커밋하고 `origin/main`으로 반영하는 범위를 확정했다. [반영 범위와 다음 재개 위치](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-git-handoff-20261202)를 따르며 다음은 7단계 네 가지 설계 산출물이다. 이전 항목의 커밋/push 미수행 표현은 각 수정 당시 이력이다. iOS 시뮬레이터 종료도 이번 요청에 포함하며 실제 Git/종료 결과는 완료 보고에서 확인한다.

**2026-12-02 사용자 확인 — iOS 검사 순회 종료·다음 7단계:** 마지막 33번 OS 큰 글자/복원과 34번 로그아웃·로그인 취소·모의 재로그인을 사용자가 모두 정상 확인했다. [1~34번 안내 검사 종료 기록](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-user-checks-finished-20261202)을 기존 6단계 감사의 추가 실행 근거로 연결한다. 새로 요청한 사용자 검사 결과 대기는 0개이며 기존 별도 결함·미확인·미지원은 유지한다. 전체 계획상 1~6단계와 추가 iOS 확인을 마쳤고, 다음은 요구사항 정의·기능 명세·DB·API를 작성하는 7단계다. 이번에는 진행 문서만 갱신했으며 7단계 설계·커밋/push는 미수행이다.

**2026-12-02 사용자 확인 — 32번 통과·33/34번 대기:** 글꼴 변경과 저장 중 문구 제거를 사용자가 정상 확인했다. [32번 통과와 마지막 두 검사](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reader-font-accepted-last-checks-20261202)를 기록하고 OS 큰 글자/원상 복원 후 마지막 로그아웃·로그인 취소·모의 로그인 순서로 진행한다. 기존 별도 잔여를 전체 완료로 올리지 않으며 이번에는 문서만 갱신한다.

**2026-12-02 최신 — 27~31번 통과·32번 글꼴/저장 표시 보완:** 사용자 확인으로 통계·Digest·다운로드·다크 화면 27~31번을 통과 처리했다. 32번의 표시 설정 저장 중 문구를 제거하고 iOS에서 선택한 글꼴/크기가 본문에 남지 않던 문제와 줄바꿈 잘림을 수정했다. 실제 iOS의 Serif/Sans·100/200%·강조 보존·설정 재진입, 타입/lint 및 관련 양 플랫폼 최종 **12 suites/87 tests**를 확인했다(높이 측정 전용 Android 1건 skip). [원인 관찰·재실행·증거와 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reader-font-saving-20261202)를 따른다. 수정 두 항목은 사용자 재확인 대기이고 다음 새 검사는 33/34번 2개다. 기존 별도 잔여와 미커밋 변경은 유지하며 커밋/push는 없다.

**2026-12-02 최신 — 24번 통과·25/26번 기능 통과와 가장자리 수정:** 사용자 보고로 24번을 통과 처리하고 25/26번은 기능 정상과 시각 결함을 구분했다. 확장 플레이어 하단을 푸터 배경으로 연결하고 멤버십 독립 모달의 안전 영역을 측정해 X를 상태 표시줄 아래로 내렸다. 실제 iOS 캡처·닫기/재진입 콜백, 타입·lint·양 플랫폼 **4 suites/30 tests** 통과. [수정·원본·검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-listening-membership-safe-area-20261202)를 따른다. 두 화면의 최종 사용자 재확인 후 다음 새 검사는 27~34번 8개이며 기존 애니메이션 경고 등 별도 잔여는 유지한다. 추가 커밋/push는 없다.

**2026-12-01 최신 — 24번 알림 검사·Saving 표시 제거:** 알림 설정의 `Saving…` 행만 제거하고 저장·busy 상태·실패/Retry를 유지했다. 타입·lint·관련 양 플랫폼 **6 suites/70 tests** 통과, 실제 iOS 이메일 토글 저장 중 문구 없음과 원상 복원을 확인했다. `onAnimatedValueUpdate` 경고는 재현했으며 연결 안정화 실험 후에도 다시 나타나 실험 패치/의존성 변경을 전부 철회했다. [경고 로그·검증 한계·24번 미완료](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-notification-saving-warning-20261201)를 따르며 경고 해결이나 전체 통과로 기록하지 않는다.

**2026-12-01 최신 — 23번 통과·저장 스피너 적용:** 프로필 편집 X/Save와 소개 취소·저장·복원을 사용자 확인 통과로 갱신했다. 요청에 따라 `Saving…`을 ActivityIndicator로 바꾸고 기존 중복 제출 차단·추가 저장·재시도를 유지했다. 타입·lint·관련 양 플랫폼 **4 suites/36 tests** 통과. [검증 한계·다음 24번](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-profile-accepted-save-spinner-20261201)을 따르며 기존 별도 잔여는 유지한다.

**2026-12-01 최신 — 23번 진행 중·프로필 편집 안전 영역 수정:** ProfileEditorSheet 모달의 안전 영역 기준을 추가해 X/Save/Edit profile 겹침을 고치고 사진 메뉴 하단 여백도 보완했다. 실제 iOS 키보드 열림/닫힘 및 하위 메뉴를 캡처/측정했고 타입·lint·관련 양 플랫폼 **8 suites/64 tests**가 통과했다. [증거·보존·미검증](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-profile-editor-safe-area-20261201)을 따르며 23번 실제 취소/저장/복원 결과와 기존 별도 잔여는 대기다.

**2026-12-01 사용자 확인 — 22번 통과·다음 23번:** 하이라이트 원문 연결과 읽기 기록의 기사 열기/복귀를 사용자 확인 통과로 기록했다. [23번 프로필 소개 취소·저장·원상 복원](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-library-links-accepted-next-profile-20261201)으로 이어간다. 23번과 기존 별도 잔여는 대기이며 앱 코드는 변경하지 않았다.

**2026-12-01 최신 — 21번 기능 통과·삭제 창 막대 정렬 수정:** 삭제 취소/확정과 원래 기사 보존을 사용자 확인 통과로 기록했다. 원본에도 있는 회색 막대는 유지하고 LibrarySheet confirmation 헤더의 가로 중앙 정렬을 수정했다. 실제 iOS 캡처/측정·임시 목록 취소/삭제 콜백 확인·타입/lint·관련 양 플랫폼 **4 suites/40 tests** 통과. 임시 목록은 정리했고 기존 목록 내용 일치를 확인했다. [증거·한계·다음 22번 하이라이트/읽기 이력](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-delete-sheet-handle-centered-20261201)을 따르며 기존 별도 잔여는 유지한다.

**2026-12-01 사용자 확인 — 20번 수정 수용·다음 21번:** 손잡이 수정 후 사용자가 다음 검사를 요청했다. [21번 시험 목록 삭제 취소·확정·원래 기사 보존](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reorder-accepted-next-delete-20261201)으로 이어간다. 21번과 기존 경고 등 별도 잔여는 대기다.

**2026-12-01 최신 — 20번 기능 통과·손잡이 정렬 수정:** 사용자가 목록 이름/순서 편집의 정상 동작을 확인했다. 행 위로 치우친 손잡이는 공통 ReorderListEditor 스타일을 수정해 한 줄·두 줄 행의 중앙에 맞췄고 실제 iOS 캡처/측정과 타입·lint·양 플랫폼 관련 **2 suites/16 tests**가 통과했다. [증거·미검증·다음 21번](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reorder-handle-centered-20261201)을 따르며 기존 경고 등 별도 잔여는 유지한다.

**2026-12-01 사용자 확인 — 19번·Cancel 통과·다음20번:** 사용자가 목록 생성 취소/생성/기사 두 개 저장과 수정된 Cancel의 정상 동작을 모두 확인했다.19번과 해당 표시 결함을 사용자 통과로 갱신하고 [20번 목록 이름·순서 편집](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-list-create-accepted-next-reorder-20261201)으로 이어간다. Cancel은 기존 순서, Done은 바뀐 순서로 재진입 시 유지되는지 확인한다.20번 및 기존 경고 등 별도 잔여는 대기이며 이번에는 진행 기록만 갱신한다.

**2026-12-01 최신 — 19번 목록 창 Cancel 겹침 수정:** LibrarySheet 모달 내부 SafeAreaProvider와 하단 안전 영역을 보완했다. 실제 iOS Cancel48×48pt가 y14→72.333pt(키보드 닫힘),y68pt(키보드 열림)로 내려와 제목/Cancel/Create와 하단 배경을 확인했다. 타입·lint·관련 양 플랫폼 **14 suites/110 tests** 통과. [입력 복원·사용자 동시 조작·검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-library-sheet-safe-area-20261201)를 따른다.19번은 아직 진행 중이며 Cancel 실제 터치와 목록 생성/기사 두 개 저장을 이어간다. 기존 경고 등 별도 잔여와 이전 미커밋 변경을 유지한다.

**2026-12-01 사용자 확인 — 18번 통과·다음19번 목록:** 사용자가 작가 팔로우/옵션 닫기/재진입/해제/다른 작성자 상태 보존에 “정상”이라고 확인했다.18번을 통과로 갱신하고 [19번 목록 생성 취소·생성·기사 두 개 저장](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-author-accepted-next-list-20261201)으로 이어간다. 시험 목록은 다음20번 수정/정렬 확인까지 유지한다.19번 및 기존 경고 등 별도 잔여는 대기이며 이번에는 진행 기록만 갱신한다.

**2026-12-01 사용자 확인 — 17번 통과·다음18번 작가 팔로우:** Life 토픽의 팔로우/재진입/추천 기사 복귀/해제 유지에 사용자가 “전부 정상”이라고 확인했다.17번을 통과로 갱신하고 [18번 작가 검사](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-topic-accepted-next-author-20261201)로 이어간다. Kris Gage의 팔로우·옵션 닫기·재진입·해제와 Aleid ter Weel 상태 보존을 확인하며18번은 아직 대기다. 기존 경고 등 별도 잔여는 유지하고 이번에는 진행 문서만 갱신한다.

**2026-12-01 사용자 확인 — 사진 잘림 통과·다음17번:** 사용자가 작가 사진 잘림 해결을 확인했다.16번의 보고된 기능 정상 결과를 유지하고 다음은 Life 토픽의 팔로우→재진입 유지→추천 글 복귀→해제/재진입이다. 기존 Technology 예시는 실제 추천 글이 있는 Life로 바꿨다. [구체적인 다음 조작과 잔여 범위](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-profile-accepted-next-topic-20261201)를 따른다. 애니메이션 경고/진단 중 종료·앞선 별도 잔여는 해결로 올리지 않으며17번 결과는 대기다. 이번에는 진행 문서만 갱신한다.

**2026-12-01 최신 — 16번 검색 기능 동작 확인·작가 사진 잘림 보완:** 사용자가 기사 복귀/People 진입 등 기능은 정상이라고 보고했다. 프로필 첫 행의 음수 여백 때문에 사진 윗부분이 목록 경계에서 잘리는 문제를 수정하고 실제 iOS 사진 상단 y95.333→99.333pt와 전체 원형 표시를 확인했다. 타입·lint·관련 iOS/Android **6 suites/22 tests** 통과. [경고 원문·진단 중 종료·재실행 확인과 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-search-profile-warning-20261201)를 따른다. `onAnimatedValueUpdate` listener 경고는 새 실행의 기사 복귀에서 재발하지 않았으나 원인 수정 완료로 올리지 않는다. 사진 사용자 재확인·간헐 경고와 앞선 별도 잔여를 유지한다. 추가 커밋/push는 없다.

**2026-12-01 작업 종료 요청 — 공유창 수정 커밋·시뮬레이터 종료:** 사용자 요청에 따라 공유창 수정과 진행 기록3파일을 로컬 커밋하고 iOS 시뮬레이터를 종료한다. 다음 재개 위치는15번의 수정된 X 닫기 최종 확인이며 통과 후16번 검색으로 이어간다. 나머지15번 동작은 사용자 확인 완료다.16~34번19개와 앞선 별도 잔여를 유지하며 종료/커밋 요청을 X 정상 보고로 확대하지 않는다.

**2026-12-01 최신 — 15번 X 안전 영역 수정·마지막 사용자 확인 대기:** 사용자가 나머지 공유 동작은 정상이라고 확인했다. 공유 모달 내부 SafeAreaProvider와 상하단 배경/상태 표시를 보완해 실제 iOS X가y18→77pt로 이동하고48×48pt를 유지함을 확인했다. 닫기/재진입 콜백과 원문·선택 보존, 타입·lint·관련 **6 suites/76 tests** 통과. [변경·원본 근거·검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-share-safe-area-20261201)를 따른다. 사용자에게 실제 X 닫기만 재확인하며15번 전체 통과·16번 시작은 아직 대기다. 기존 입력/편집기 기준선/Close 경고 잔여를 유지하고 이번 커밋/push는 하지 않는다.

**2026-12-01 최신 — 14번 인용 응답 통과·다음15번 공유:** 사용자가 응답 취소/X 닫기/재진입, 기존 댓글과 인용문 보존, 하단 흰 배경과 중복·소실 없음을 확인했다. [14번 통과와15번 조작](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-quoted-response-accepted-20261201)을 따른다. 아래14번 대기는 해소됐으며 앞으로15~34번20개가 남는다. 다음은 Home 기존 기사에서 선택 구절 공유 카드 확인과 Share via...의 iOS 공유창 취소/복귀다. 기존 입력 검사 세부 미확인·Bold/부제 기준선·Close 경고는 유지한다. 이번에는 진행 기록만 갱신하며 추가 커밋/push는 없다.

**2026-12-01 최신 — 하이라이트 위치 수정 사용자 통과·다음14번 마무리:** 사용자가 문장 선택/강조 제거/재적용/해제의 정상 동작을 확인하고 커밋을 요청했다. [통과·남은 수·다음 조작](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reading-selection-accepted-20261201)을 따른다. 아래 위치 수정의 사용자 재확인 대기는 해소됐다. 새 검사는15~34번20개, 현재14번 취소/닫기/재진입 마무리까지 순서상21개다. 앞선 입력 검사의 미보고 세부 조작·편집기 Bold/부제 기준선·Close 경고는 별도 잔여로 유지한다. 기존 댓글을 보존해14번을 마무리하며 확인한 하이라이트 검사는 반복하지 않는다. 직전 검증 이후 실행 코드 추가 변경 없이 해당 수정과 진행 기록7파일을 로컬 커밋한다.

**2026-12-01 후속 — iOS 하이라이트 선택 시 글자 이동 수정:** 저장된 강조색 자체가 아니라 Text↔TextInput 전환에서 약5.67pt 이동이 재현됐다. 활성 iOS 읽기도 기존 Android처럼 같은 NativePassageText를 유지하도록 바꿨다. 실제 iOS 읽기/선택/해제의 글자 좌표 일치와 본문·하이라이트 보존, 타입·lint·관련 양 플랫폼 **8 suites/64 tests**를 확인했다. [원인·변경·기준선 선택과 검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-reading-selection-position-20261201)를 따른다. 실제 길게 누르기/Highlight·Remove highlight는 사용자 재확인 대기다. 편집기 Bold/부제 문제·14번 전체 판정은 유지하며 새 기능 검사로 넘기지 않는다.

**2026-12-01 후속 — 응답창 하단 회색 띠 보완:** 사용자의 양 플랫폼 하단 배경 요청에 따라 bottom 안전 여백을 흰 응답 시트 내부로 옮겼다. 실제 iOS에서 시트가 화면 끝까지 이어지고 X 위치/기존 응답이 유지됨을 확인했다. 타입·lint·관련 양 플랫폼 **6 suites/52 tests** 통과. [하단 배경 수정과 검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-responses-bottom-background-20261201)를 따른다. Android native 화면과 화면 키보드가 열린 새 배치는 이번 미검증이며14번 전체 사용자 확인은 대기다.

**2026-12-01 최신 — 14번 인용 응답 진행 중·응답창 X 안전 영역 수정:** 사용자 화면에서 인용문/`Ffff` 게시 결과를 확인했으나 상단 X가 상태 표시줄에 겹쳐 닫기 어려웠다. ResponsesPanel의 모달 내부 SafeAreaProvider를 추가해 X를 안전 영역 아래로 옮겼다. 실제 iOS 위치/키보드와 닫기 콜백→기사→말풍선 재진입·응답 보존을 확인했으며 타입·lint·관련 iOS/Android **6 suites/52 tests** 통과. [수정·실측·검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-responses-safe-area-20261201)를 따른다. 실제 X 터치와14번 전체 사용자 확인은 아직 대기이며 다음15번으로 넘기지 않는다. 같은 응답창을 열어 두고 기존 사용자 글/응답·초안을 보존한다.

**2026-12-01 최신 — 13번 사용자 확인 통과·다음14번:** 사용자가 현재 선택 창의 사진 표시/선택 제한을 설명받은 뒤 정상 동작을 확인하고 다음 검사를 요청했다. [13번 사용자 확인과 유지하는 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-passage-highlight-accepted-20261201)를 따른다. 하이라이트 생성/제거/재생성을 통과로 기록하며 사진 경계 읽기 선택 미지원과 별도 평문 선택 창의 원본 차이는 유지한다. 다음은14번 `사진 위 문장입니다.` 선택→Respond 취소→같은 구절 Respond/`iOS 응답 검사 01` 게시→닫기/재진입이다. 이번에는 진행 문서만 갱신한다.

**2026-12-01 최신 — 13번 선택 창 iOS 안전 영역 수정·사용자 확인 대기:** `Select a passage`의 X/제목이 상태 표시줄과 겹쳐 닫기 어려운 문제를 모달 내부 SafeAreaProvider로 보완했다. iOS의 사진 대체 문자 `OBJ`는 원문 좌표를 유지하는 사진 위치 기호로 표시한다. 실제 X/Done 위치, 닫기 콜백/재진입·본문 보존과 타입·lint·관련 **4 suites/44 tests**를 확인했다. [원인·변경·검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-passage-picker-safe-area-20261201)를 따른다. 실제 X 클릭과13번 사진 아래 두 문장 강조 생성/제거/재생성은 사용자 확인 대기이며14번으로 넘기지 않는다.

**2026-12-01 최신 — 12번 통과·Highlight 메뉴 정렬 수정·다음13번:** 사용자가 문장 선택·Copy/붙여넣기·선택 해제의 정상 동작을 확인했다. 메뉴의 Highlight만 두 줄 높이를 예약해9pt 위로 표시되는 문제를 실제 iOS에서 측정했고, 버튼 폭을 글자 길이에 맞춰 배분해 다섯 항목의 높이/위치가 일치함을 확인했다. 타입·수정 파일 lint·관련 **4 suites/50 tests** 통과. [원본·실측·큰 글자·보존 근거](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-passage-menu-alignment-20261201)를 따른다. 큰 글자에서 메뉴 재진입 시 두 행 배치는 확인했지만 실행 중 글자 크기를 바꾼 직후 기존 화면이 잘리는 문제는33번 확인 범위로 남긴다. 원래 글자 크기는 복원했다. 다음은13번 여러 문단 강조 생성/제거/재생성으로, 현재 글의 사진 아래 두 문장을 예시로 사용한다.

**2026-12-01 최신 — 11번 통과·검색창 위치 보완·다음12번:** 사용자가 발행 묶음1~6번의 정상 동작을 확인했으므로 기존 일괄 검사11번을 통과로 기록한다. 프로젝트 단계 번호와 구분한다. Drafts 상단 여백은 보관 원본에도 있는 배치라 유지하고, iOS 토픽 검색 안내 문구가 아래로 치우치는 문제는 입력란 상하 padding을 명시해 수정했다. 실제 iOS 안내 문구/검색어 표시, 타입·수정 파일 lint와 발행 이동 **2 suites/4 tests**를 확인했다. [원본 근거·검증·보존·미검증 범위](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-publish-topics-alignment-20261201)를 따른다. 같은 발행 글 읽기 화면으로 복귀했으며 다음은12번 문장 선택·Copy다. 기존 Close 경고·Bold/부제 기준선과 다른 미확인 검사는 유지한다.

**2026-12-01 최신 — 10번 기능 통과·Close 경고 별도 미해결:** 사용자가 초안 저장/재개·사진/본문 보존과 추가 문장 저장 후 재개까지 확인했다. Close 시 안내 배너의 원문은 `Sending onAnimatedValueUpdate with no listeners registered.`로, inspector console에 같은 경고9회/error0을 확인했다. [10번 결과·경고 근거/한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-draft-reopen-warning-20261201)를 따른다. 기능10번은 통과이며 정확한 animation/구독 종료 원인과 재발 방지는 미완료다. 실행 코드나 경고 숨김 설정은 바꾸지 않고 다음 기능 검사는11번 발행 옵션·모의 발행으로 둔다.

**2026-12-01 최신 — 7~9번 통과·다음10번:** 사용자가 사진 선택·삽입, 사진 선택/× 삭제/Undo, 사진 경계 선택/Cut/Undo/Redo/선택 모드 종료의 정상 동작을 확인했다. 삽입 뒤 간격과 선택 모드 진입 시 줄어드는 간격도 Android와 동일한 현 동작으로 수용했다. [7~9번 사용자 확인과 모드별 표시 근거](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-photo-insertion-accepted-20261201)를 통과로 기록하고 사진 간격은 변경하지 않는다. 다음은10번 Saved→Close→Profile/Stories/Drafts→초안 재개와 추가 입력 보존 확인이다. 나머지 미확인 항목의 판정은 유지한다.

**2026-11-30 다음 사용자 검사 — 사진·초안 재개(7~10번):** 커서 높이 수정과 진행 기록을 사용자 요청으로 로컬 커밋한다. 사진 선택 취소/삽입, 사진 삭제/Undo, 사진을 가로지르는 Cut/Undo/Redo, Saved→Close→Drafts 재개를 한 묶음으로 안내한다. 결과는 아직 대기이며 발행11번은 이후 진행한다. 기존1~3번의 미보고 세부 조작·Bold/부제 기준선 문제는 남고, 확인된 항목은 반복하지 않는다.

**2026-11-30 후속 — 커서 높이 사용자 확인·진단 경고 정리:** 사용자가 높이 수정의 정상 동작을 확인했다. 뒤이어 나온 Promise 오류는 원래 cause stack에서 복원 확인용 임시 코드의 해제된 입력 참조 호출로 확인했다. 현재 입력의 읽기 요청 정상·전체 EditorValue 보존을 확인하고 해당 알림1건만 정리했다. [오류 근거·조치·검증 범위](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-diagnostic-promise-20261130)를 따른다. 제품 코드 변경·재시작 없이 앱/Metro를 유지하며 기존 Bold·부제 기준선과 나머지 iOS 검사는 남는다.

**2026-11-30 최신 — 커서/빈 줄 높이 패치 적용:** 사용자 해결 요청에 따라 enriched-html1.2.0의 iOS 기본 paragraph style 소실을 로컬 패치로 수정하고 postinstall에 연결했다. 타입/lint·관련66 tests·iOS arm64 native 빌드 통과 후 같은 시뮬레이터에 설치했다. 문장 끝·사이의 Enter1과 Enter2→Backspace1에서 커서31.6667pt와 줄 높이가 일치하고 위치 이동·인용/목록/제목/일반을 포함한14개 native 관찰을 확인했다. [수정·검증·초안/Undo100단계 복원](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-line-height-patch-20261130)을 따른다. 재시작 직전 최신 백업은 제목과 빈 본문이었으며 그 상태와 이력을 복원했다. 이전 Bold·부제 기준선 문제와 나머지 iOS 검사는 남는다. 아래 미수정 판정은 조사 당시 이력이며 새 커밋/push·7단계는 진행하지 않는다.

**2026-11-30 최신 — 6번 사용자 확인·빈 줄 높이 원인 확인:** 직전 글자·Bold Undo/Redo는 사용자 확인 통과다. 새 보고의 Enter 한 번과 Enter 두 번→Backspace 한 번을 같은 iOS 편집기 시험 객체에서 비교해, 동일 본문/선택인데 빈 줄30→20.4521pt·커서31.6667→22.3333pt로 줄어드는 결함을 재현했다. 삭제 후 라이브러리의 typing paragraph style 재구성에서 최소 줄 높이30이0으로 소실되는 것이 원인이다. [측정·원인·구현 경계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-empty-line-height-20261130)를 따른다. 제품 수정은 아직 미적용이며 기존 Bold·부제 기준선 문제도 남는다. 사용자 초안 전체와 앱/Metro를 보존하고 시험 객체·디버거는 정리했다. 추가 시뮬레이터·native 수정·새 자동 검사·커밋/push는 없고 기존 문서만 갱신한다. 확인한6번을 반복시키거나34개 전체 완료로 확대하지 않는다.

**2026-11-30 최신 — 혼합 선택·멘션 확인·다음6번:** 직전 안내한 일반 문장·빈 인용·일반 문장 전체 선택과 인용/가운데 인용/일반 전환에 사용자가 “다 동작함”이라고 확인했다. 해당 조작과 내용·빈 줄 수·선택 범위 보존은 사용자 확인 통과로 수용하며 반복하지 않는다. 이어5번의 Jo Sevier 후보 삽입·이름 뒤 입력·없는 검색어의 빈 결과·검색어 삭제 후 입력과 도구 복귀도 사용자가 “전부 동작해”라고 확인했다. 해당 멘션 흐름을 사용자 확인 통과로 기록하며 다음은6번 글자·서식 Undo/Redo다. 기존 Bold·부제 기준선 미해결은 유지하며 전체34개 완료로 확대하지 않는다. 직전 수정/기록 커밋은 `fb0ae35`이고 이번에는 결과 문서만 갱신한다.

**2026-11-30 후속 — 빈 줄 인용 입력 사용자 확인:** 첫 글자에서 인용선이 사라진다는 보고를 조사하던 중 사용자가 “지금은 잘동작해”라고 확인했고 현재 초안의 해당 문단도 `quote`로 유지됐다. 이번 조사에서는 실행 코드를 바꾸지 않았으므로 재발 원인 해결로 판정하지 않는다. 시험 앱에서 문단 높이30pt와 커서 높이31.6667pt를 구분해 측정했으며 기존 Bold·부제 기준선 변화와의 동일 원인은 미확정이다. 시험 기기 안 MobileCal의 시작 시간 초과 보고를 확인해 추가 디버거·시험 기기를 정리하고 사용자 기기/초안·Metro는 유지한다. [상세 관찰과 검증 한계](../FE_MOBILE_EXECUTION_01_RESULT.md)를 따르며 후속 가운데 인용→일반 복귀 안내에도 사용자가 “동작해”라고 확인했다. 다음은 일반 문장·빈 인용·일반 문장의 혼합 선택이다. 이미 확인한 빈 줄 입력·단일 문단 인용 순환을 다시 요청하거나4번 전체 완료로 올리지 않는다.

**2026-11-30 묶음 A의4번 진행 중:** 본문 커서 및 글자/공백 없는 빈 줄의 Tᴛ 입력은 사용자 확인 완료다. 후속 보고의 목록 점·번호 누락은 iOS 기호 여백을 수정해 별도 시뮬레이터에서 표시를 확인하고 사용자 앱에도 초안을 보존해 반영했다. 타입·수정 파일 lint·관련4 suites/66 tests 통과. 부분 Bold·부제의 수직 움직임은 실제 앱 기준선 약1.45pt 변화로 재현했으며 **미해결**이다. 코드 적용의 가로 간격은 고정폭 글꼴 전환으로, 본문 공백 추가는 재현되지 않았다. [수정·실제 측정·보존·한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-editor-format-fix-20261130)를 따른다. 수정 후 사용자가 목록 `•→1.→일반` 순환의 정상 동작을 확인했다. 해당 목록 조작은 다시 요청하지 않으며 다음은 빈 인용·혼합 선택이다. 현재 묶음의 구체적인 예시로 안내하며 1·3·4번/묶음 A 전체 통과로 올리지 않는다.

**2026-11-30 최신 — 일괄 검사1번 한글 조합 사용자 확인:** 사용자 맥북 키보드 입력에서 제목은 완성형, 본문은 자모로 분리됨을 확인했다. HTML 우선 이벤트를 이전 텍스트와 비교해 본문을 재주입하던 처리를 수정하고 관련8 suites/94 tests·타입·수정 파일 lint를 통과했다. 열린 iOS 앱에 Fast Refresh로 반영하고 초안 session/값을 보존했다. 사용자가 수정 후 본문 한글 입력이 동작한다고 확인했다. [상세 원인 경로·검증·한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-hangul-event-order-20261130)를 따른다. 1번의 중간 삽입/삭제·이모지·Next→Edit 보존은 아직 결과 대기이며 나머지33개/7단계를 완료로 올리지 않는다.

**2026-11-28 최신 진행 — iOS 기본4개 조작 사용자 확인·표시 결함 보완:** 개발 빌드 실행 후 사용자가 탭 이동·기사/복귀·Save to 열기/닫기·편집기 포커스/닫기를 확인했다. 빈 본문의 `<p></p>` 노출과 로그인 상단 MOCK 문구·상태 표시줄 겹침을 수정해 실제 iOS 화면과 관련 자동 검사에서 확인했다. [수정·검증·상태 보존 근거와 한계](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-editor-auth-fix-20261128)를 따른다. 기본4개는 반복 요청하지 않고 다음은 아래 검사 묶음2의 한글 입력·키보드 상세 확인이다. 기존 Android 결과를 보존하고 남은 iOS 확인·보완 및6단계 근거 추가 후7단계로 진행한다. 아래8개는 기존 검사를 묶은 목록이며 단계 번호를 대체하지 않는다. iOS 1~6단계 전체 완료가 아니며, 아래 미착수·기본 조작 대기 표현은 당시 이력이다.

**후속 사용자 확인·일괄 검사 요청:** 사용자가 표시 개선을 수용하고 로컬 커밋과 남은 시뮬레이터 검사 전체 안내를 요청했다. [iOS 일괄 검사1~34](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-user-batch-20261128)는 기존8개 묶음의 남은 조작을 글쓰기→발행→읽기→기타 화면→화면 조건→마지막 로그아웃 순으로 펼친 보고용 번호다. 기본4개는 반복하지 않으며1~34의 상세 결과는 아직 대기다. 이 번호를 프로젝트 단계나 원본 전수 검사 수로 해석하지 않는다.

**이후 온보딩 후속:** 사용자 캡처의 온보딩 헤더 잘림을 모달 Safe Area 보완으로 수정하고 실제 iOS 환영/관심사 화면·완료 복귀와 관련42개 자동 검사를 확인했다. 애니메이션 listener 경고는 로그를 확인했으나 해당 가입 경로에서 재현되지 않아 원인 수정 완료로 올리지 않는다. [검증·경고 미확정 범위](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-onboarding-safe-area-20261128)를 따른다. 일괄 검사1~34는 같은 번호에 입력 예문·화면 경로·구체적인 기대 결과를 보강했으며 아직 사용자 결과 대기다.

**2026-11-27 최신 사용자 결정 — iOS 우선 확인:** 사용자가 7단계 전에 iOS를 먼저 진행하기로 했다. [iOS 실행·확인·보완 순서](#ios-before-stage7-20261127)와 [8개 검사 묶음](#ios-checklist-20261127)을 따른 뒤 [요구사항 정의서·기능 명세서·DB 설계·API 설계](#stage7-deliverables-20261127)로 진행한다. 기존 Android 확인과 6단계 종료는 유지한다. 이는 사용자가 선택한 진행 순서이며 모든 설계의 기술적 필수 조건이나 실제 휴대폰 필수 대기를 뜻하지 않는다. 이번에는 기존 문서만 갱신했고 iOS 실행·FE 수정·7단계 설계는 미착수다.

**2026-11-27 현재 판정 — 6단계 전수 감사 완료:** [Parity22 결과](../FE_MEDIUM_PARITY_22_RESULT.md#decision)의 S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 연결과 항목별 판정을 우선한다. Android 현 화면/조작은 사용자 확정 상태이며 같은 검사·iOS/실기기 필수 대기를 만들지 않는다. FE 코드/디자인/아이콘은 유지하고 Android 기본 선택 메뉴 제거는 보류한다. 모의/외부 미연결·미지원·원본 차이/미확인은 완료로 올리지 않았다. **7단계는 인계 입력만 정리했으며 설계 미착수다.** 아래 이전 ‘현재/다음/미착수/기기 대기’와 검사 수치는 당시 이력이다.


<a id="현재-진행-순서--2026-11-26-사용자-확정"></a>

## 당시 진행 순서 — 2026-11-26 사용자 확정

**최신 사용자 확정 — 다음6단계(2026-11-27):** [지금까지 안내한 항목 직접 확인 완료·에뮬레이터로 충분](../FE_MOBILE_EXECUTION_01_RESULT.md#emulator-acceptance-20261127)을 반영한다. 기존31개와 이후 안내한 변경/조작의 사용자 확인을 수용하며 반복 검사를 요청하지 않는다.3·4단계의 현 구현 범위 기능 확인과5단계 종합 검증을 에뮬레이터 기준으로 마무리하고, 실제 휴대폰/Mac/iOS를 필수 대기로 남기지 않는다. 기존 미실행 사실·알려진 미지원/디자인 차이는 기록으로 유지한다. 다음은6단계 코드/원본/검증 결과의 전수 판정, 이후7단계 공식 기능→요구사항·DB·API다. 현재 아이콘·기본 메뉴 제거 보류·사용자 데이터는 그대로 보존한다. 아래 과거 실기기/iOS 필수 대기·3단계 재확인 안내보다 이 결정이 우선한다.

<a id="ios-before-stage7-20261127"></a>

### iOS 화면·핵심 조작 우선 확인 — 사용자 선택

사용자가 iOS를 먼저 진행하기로 했으므로 **iOS 실행 → 화면·핵심 조작 확인 → 필요한 보완 → 6단계 근거 추가 → 7단계 설계** 순서로 진행한다. 현재 Android 확인과 6단계 전수 판정은 완료 상태로 유지한다. iOS 전체 작업 완료가 공통 설계의 기술적 필수 조건이라는 뜻은 아니며, 기존 종료 판정을 취소하거나 실제 휴대폰을 일괄 필수 대기로 다시 등록하지 않는다.

| 순서 | 수행 범위 | 남길 결과 |
| --- | --- | --- |
| 1. iOS 개발 빌드 실행 | Mac의 iOS 개발 환경에서 현재 FE를 실행하고 사용한 코드/빌드·OS·시뮬레이터 또는 기기를 기록 | 실행 여부와 환경·지원 제약. Jest iOS preset이나 JS 번들 생성만으로 실행 완료를 판정하지 않음 |
| 2. iOS 화면·핵심 조작 확인 | 아래 [8개 검사 묶음](#ios-checklist-20261127)에 따라 기존 Android 시나리오와 후속 수정 부분을 iOS에서 확인 | 확인한 동작과 iOS 차이·미지원·미확인을 구분. 시뮬레이터로 확인하지 못한 외부 효과는 미확인으로 기록 |
| 3. 필요한 보완 | iOS에서 발견한 문제와 플랫폼 차이를 분류하고 실제 결함의 필요한 수정·관련 검증을 진행 | 수정 범위·근거·결과. 현재 아이콘/디자인 확정을 전체 재설계나 아이콘 교체 작업으로 확대하지 않음 |
| 4. 6단계 근거 보완 | 기존 전수 판정에 iOS 실행 결과와 달라진 지원 범위만 추가 | 기존 S/R/T/U/C 연결·Android 통과를 보존하고 영향받는 항목의 근거를 갱신 |
| 5. 7단계 착수 | 확인된 화면/조작과 남은 정책 질문을 바탕으로 위 네 가지 산출물을 작성 | 공식 근거·자체 정책·미결정 사항과 설계 사이의 연결 |

여기서 먼저 확인할 대상은 **iOS 화면과 핵심 조작**이다. 현재 모의 로그인·발행·멤버십 UI 확인과 실제 OAuth·서버 저장·결제/영수증·Push/이메일 전송·업로드·음성 제공의 구현 완료를 구분한다. 실제 서비스 연동 구현은 관련 정책/DB/API 설계 이후의 후속 작업이며, 이를 모두 끝내야 7단계에 들어갈 수 있다는 순환 조건을 만들지 않는다.

원본 자체가 제공하지 않는 동작이나 알려진 미지원은 iOS 실행만으로 해결됐다고 기록하지 않는다. Android 기본 선택 메뉴 제거 보류와 기존 사용자 데이터를 유지하며 이미 통과한 Android 검사 전체를 다시 요청하지 않는다. **2026-12-02 iOS 추가 실행·안내 검사 순회와 결과 연결은 종료했다. 당시 7단계는 미착수였으며 후속 요구사항 작성과 현재 상태는 [상단 진행표](#current-progress)를 따른다.**

<a id="ios-checklist-20261127"></a>

### iOS 검사 순서·조작·판정 기준

기본 범위는 기존 [대표 시나리오24개](../FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126), [N1~N5](../FE_MOBILE_EXECUTION_01_RESULT.md#residual-review-20261126), [Undo/Redo·사진 경계 선택2개](../FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-user-pass-20261127)의 총31개와 이후 수정된 부분이다. 아래8개는 검사 순서를 정리한 묶음이며 새 통과 개수나 전체200화면의 동일성 판정이 아니다. Android 통과 결과를 유지한 채 iOS에서 수행한 결과만 추가한다. 연결 문서의 오래된 미지원/진행 상태는 각 문서 상단 최신 판정과6단계 결과를 우선한다.

준비 시 코드 commit/빌드, iOS 버전·시뮬레이터 종류/화면 크기, 테마, 기사/OS 글자 크기, 소프트웨어 키보드 사용 여부를 기록한다. iOS용 별도 검사 초안·목록을 사용하고 기존 Android 실행 환경·검사 데이터는 보존한다. 같은 제목·본문·사진과 스크롤 상태로 비교하며 모의 데이터의 앱 재시작 영속 보존을 전제로 하지 않는다.

| 순서 | 검사할 부분·기존 근거 | 구체적인 조작 | 정상 기준·지원 경계 |
| --- | --- | --- | --- |
| 1 | 실행·기본 화면 — 대표 화면/공통 배치 후속 | 앱 실행 → 홈·검색·라이브러리·프로필 이동 → 기사·Save to·빈 편집기 열기 → 뒤로가기/닫기 | 노치·홈 표시 영역에 상하단 버튼이 가려지지 않고 이동·복귀 가능. 현재 아이콘과 사용자 지정 Save to 구분선 유지 |
| 2 | 글쓰기·키보드 — 기존4/N1·한글 입력 후속 | 제목·본문에 한글 입력 → 줄바꿈·삭제 → 긴 본문 마지막 줄 입력 → 키보드 닫기/다시 열기 → 입력 직후 Next/Edit | 한글 조합·끝 글자·줄바꿈 보존. 마지막 글자·커서·서식 도구가 보이고 접근 가능. 소프트웨어 키보드 조건을 확인 |
| 3 | 서식·Undo/Redo — 기존1~3·이력 추가 검사 | 단어 선택 → 굵게/기울임 켜기·끄기 → 제목·인용·목록·코드 전환 → 멘션 후보 선택/빈 결과 → 입력·서식 변경 Undo/Redo | 선택 범위에 서식 적용, 다른 문단 보존, 본문·서식·선택 복원. 혼합/빈 인용 서식 후 선택 유지도 확인. 이력은 현재 편집 세션 범위 |
| 4 | 사진·사진 경계 선택 — N2·사진 추가 검사 | 사진 메뉴 → 사진 선택/취소 → 앞뒤 문장 입력 → 사진 삭제/Undo → `… → Select across photos` → 앞 문장·사진·뒤 문장 선택 → Cut/Undo/Redo/Undo → `Finish photo selection` → 기존 사진 선택·삭제 조작 | 사진과 앞뒤 본문 복원, 모드 종료 후 기존 조작 복귀. 사진 권한 허용·거절/취소 시 본문 보존과 복귀 확인. 읽기 화면의 사진 경계 선택은 기존 미지원으로 구분 |
| 5 | 저장·발행 — 기존5·저장/재개 후속 | Saved → Close → Drafts에서 재개 → Next → 토픽·Publication 선택/취소·저장 → Unlisted 전환/복원 → 모의 발행 → Profile/Stories에서 글 열기 | 제목·본문·사진·서식 유지, 취소/저장 구분, 발행 글 중복 없음. 새 편집 세션까지 Undo 이력 보존이나 실제 서버 발행을 뜻하지 않음 |
| 6 | 읽기·선택·공유 — 기존6~9·Copy/선택 메뉴 후속 | 글 위/중간/아래에서 길게 누르기 → 손잡이 이동 → Copy 후 다른 입력란에 붙여넣기 → Highlight/제거 → Respond 취소/작성 → Share 카드·OS 공유창 열기/닫기 → 선택 바깥 터치. `Select across paragraphs`도 별도 확인 | 선택·메뉴 위치 유지, 원문 변조 없음, 정확한 복사/강조/구절 응답, 바깥 터치로 해제. OS 메뉴 모양 차이는 별도 기록. 클립보드 미리보기는 통과 조건이 아니며 공유창 열기를 실제 전송 성공으로 확대하지 않음 |
| 7 | 나머지 화면·흐름 — 기존10~24 | 검색/빈 결과·토픽·작성자 팔로우 → 목록 생성/수정/정렬/삭제 → 강조·읽기 이력 → 프로필 수정 → 알림 설정 → 듣기 → 멤버십 → 통계 → Digest → 다운로드 표시/제거 → 로그아웃·로그인 취소/모의 재로그인 | 기존10~24의 각 취소·적용·뒤로가기·재진입 조건을 그대로 확인. iOS 화면의 닫기/뒤로가기와 지원되는 복귀 제스처를 사용. 모의 듣기·멤버십·다운로드·인증과 실제 외부 서비스 효과를 구분 |
| 8 | 다크·큰 글자·배치 — N3~N5·후속 배치 수정 | 앱 Dark에서 편집/인용 → 기사 Dark에서 Save to/목록 생성 취소 → 기사 글자200%로 읽기·메뉴 → 별도로 iOS 시스템 글자 확대 상태의 대표 화면 확인 → 검사 전 설정 복원 | 글자·커서·활성/비활성 도구 식별, 제목/본문 줄바꿈, 버튼·메뉴 잘림/겹침/접근 불가 여부 확인. 기사200%와 OS 확대 결과를 구분하고 전체 접근성 통과로 확대하지 않음 |

iOS 집중 항목은 한글 조합 입력, 선택 손잡이/기본 선택 메뉴, 키보드와 스크롤, 안전 영역, 사진 권한, 클립보드·공유창, 뒤로가기·닫기다. 카메라 등 시뮬레이터에서 재현할 수 없는 항목은 환경·이유와 함께 미확인으로 기록하며 실제 휴대폰 필수 대기를 새로 만들지 않는다. 현재 아이콘·디자인의 사용자 선택과 Android 기본 선택 메뉴 제거 보류를 유지한다. 실제 인증·결제·서버 저장·알림 발송·음성 제공은 위 검사 통과로 완료 처리하지 않는다.

결과는 기존 [모바일 실행 기록](../FE_MOBILE_EXECUTION_01_RESULT.md)에 `묶음/기존 항목 번호 · 환경/빌드 · 수행한 조작 · 정상/이상/미확인/미지원 · 관찰 근거 · 필요한 보완`으로 추가한다. 일부 동작만 확인한 묶음을 전체 통과로 올리지 않는다. 에이전트 검사와 사용자 확인을 구분하고 Android 기존 결과를 덮어쓰지 않는다. 발견한 결함은 관련 부분을 수정·재검증하고 남은 차이/지원 범위를6단계에 연결한 뒤7단계로 진행한다. **최신 iOS 실행 결과와 사용자 확인은 2026-12-02 안내 검사 종료 기록을 따른다.**

아래는 직전3단계 인계에 남겼던 문서 정리3묶음이다. 최신 사용자 확인으로 조작 검사를 다시 진행하지 않으며 필요한 근거/지원 범위 연결을6단계 전수 판정에 포함한다. 별도 구현/사용자 검사 대기가 아니다.

| 묶음 | 시작 근거와 남은 일 | 종료 조건 |
| --- | --- | --- |
| 핵심 흐름 근거 연결 | 작성→초안 저장/재개→발행→읽기→선택/구절 응답의 [사용자24개](../FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126), [N1~N5](../FE_MOBILE_EXECUTION_01_RESULT.md#residual-review-20261126), [이력/사진 추가2개](../FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-user-pass-20261127)와 최신 FE/자동 검사를 연결한다. | 오래된 미지원 문구를 갱신하고 현재 행동/코드/검증 범위가 일치한다. 새 결함이 있을 때만 수정·재검증한다. |
| 사진 경계/모드 지원 계약 | [편집기 명시적 모드·서식/이력 복원](../FE_COMMON_DESIGN_02_RESULT.md#dark-selection-20261127), 읽기 사진/구분선 경계의 현재 미지원 및 원본 미확인을 구분한다. | 편집·읽기 각각 지원/미지원·모드 전환 시 선택·앵커 보존 범위를 기존 계약에 명시한다. 원본에 없는 동작을 추정 구현하지 않는다. |
| OS 선택/실행 범위 기록 | Android 기본 메뉴 제거는 사용자 보류다. 현재 실행 수용 기준은 에뮬레이터다. | 사용자 확인·보류·실제 iOS/휴대폰 미실행을 구분해6단계에 기록한다. 실기기 대기나3·4단계 재검사 조건으로 만들지 않는다. |

공통 서체를 다시 바꾸거나 대표 화면 목록을 무제한 추가하는 작업은 다음 범위에 없다. 남은 디자인 차이는 삭제하지 않고2단계 종료표와 각 화면 담당에 유지한다.

**현재 작업 — 인용/사진 간격 후속(2026-11-27):** [native 인용 본문46→28dp·사진 위 여백24→48dp](../FE_COMMON_DESIGN_02_RESULT.md#quote-layout-20261127)를 적용하고, 검증 중 발견한 빈 인용의 줄 증가/마지막 사진 뒤 반복 저장을 수정했다. 최종 타입/lint·8 suites/72 tests와 별도 Android 서식·Undo/Redo·사진 포함 Cut/Undo·저장/재개를 확인했다. 원본 폰트와 인용선18dp 위치는 지원 근거를 남긴 미해결이다. 다음은 다크/큰 글자 시각 대조, 읽기 사진 경계와 혼합 빈 인용 서식/Redo 뒤 선택 접힘의3단계 검토다. [사용자 세션 보존](../FE_MOBILE_EXECUTION_01_RESULT.md#quote-layout-native-20261127)·현재 아이콘 확정·31개 사용자 통과·7단계 순서·Android 기본 메뉴 제거 보류를 유지한다. 같은 검사 묶음을 사용자에게 다시 요청하지 않는다. 아래 다음 작업은 당시 이력이다.

**현재 작업 인계·아이콘 확정(2026-11-27):** [타이포3곳 보정](../FE_COMMON_DESIGN_02_RESULT.md#representative-typography-20261127)에 이어 [사진/멘션16 PNG와 같은 콘텐츠의 인용 비교](../FE_COMMON_DESIGN_02_RESULT.md#editor-reference-assets-20261127)를 진행했다. 타입/lint·관련46 tests와 최종 사진 선택16 tests, 별도 Android 삽입/초안 재개/멘션을 확인했다. [기존 사용자 세션 보존과 별도 실행](../FE_MOBILE_EXECUTION_01_RESULT.md#reference-assets-native-20261127)에 따라 사용자 앱 자동 갱신은 멈춰 있으며 그 세션에 새 자산 반영을 주장하지 않는다. [잔여6개 표](../FE_COMMON_DESIGN_02_RESULT.md#visual-residual-status-20261127)의 다음은 인용선18dp 위치의 지원 범위·서체/줄바꿈·배치 보정이다. 현재 아이콘은 변경 대상에서 제외하며 Undo/Redo·편집기 사진 경계 선택·31개 사용자 통과·7단계 순서·Android 기본 메뉴 제거 보류를 유지한다. 원본 폰트/가려진 사진·읽기 사진 경계·다크/큰 글자·실제 iOS/실기기·전수 판정은 미완료다. 아래 다음 작업/아이콘 보류/추가 확인 문구는 당시 이력이다.

**지정 아이콘2종 후속(2026-11-27):** [박수→빨간 하트·편집기 사진 SVG](../FE_COMMON_DESIGN_02_RESULT.md#heart-photo-icons-20261127)를 사용자 요청으로 구현했다. 타입/lint·관련70 tests와 Android의 하트 반응/취소·사진 선택 창을 직접 확인했다. 전체 아이콘 통일을 재개한 것이 아니며 기존31개 사용자 통과와7단계·원본 차이 정리 방향은 유지한다. 추가 사용자 확인은 변경한 모양 두 곳에 한정한다.

**최신 사용자 결과 — 변경2개 정상(2026-11-27):** [Undo/Redo와 사진 경계 선택 사용자 확인 완료](../FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-user-pass-20261127). 기존29개와 이번2개, 총31개 안내 시나리오를 Android 에뮬레이터 사용자 확인 통과로 기록하며 현재 요청한 검사 결과 대기는0개다. 클립보드 미리보기 유무는 통과 조건이 아니며 같은 검사 묶음을 반복하지 않는다. 다음은 에이전트 담당 원본 서체·자산·정밀 배치 및 남은 구현/비교 항목 정리다.7단계 순서와 기본 메뉴 제거/전체 아이콘 통일 보류를 유지하며, 실제 iOS·실기기 근거·전수 판정·요구사항/DB/API는 별도 잔여다. 아래 추가 사용자 확인 요청은 당시 이력이다.

**최신 구현 후속 — Undo/Redo→사진 경계 선택→공통 보정(2026-11-26):** [구현·검증·실행 데이터 사고](../FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-20261126), [공통 디자인](../FE_COMMON_DESIGN_02_RESULT.md#editor-history-design-20261126). RN/TypeScript 문서 이력과 이미지 수명, 명시적 사진 연속 선택 모드, native Cut 중간 HTML 차단 및 도구 간격·대화상자 굵기를 보완했다. 기존29개 사용자 통과는 유지하며 같은 검사 묶음을 반복하지 않는다. 전체 아이콘/Android 기본 메뉴 제거 보류, 원본 폰트·사진·인용선 위치·모드 조작 차이·실제 iOS/전수 판정/요구사항·DB·API 잔여는 유지한다. 개발 메뉴 예외로 실행 중 메모리 검사 데이터 보존에 실패한 사실과 별도 검사 초안을 구분해 기록했다. 사용자 최신 요청으로 이번 변경 커밋 후 `origin/main` Push까지 수행한다. 아래 구현 부재/로컬 커밋만 표기는 이전 시점의 기록이다.

**최신 사용자 결과 — 추가5개까지 정상(2026-11-26):** [N1~N5](../FE_MOBILE_EXECUTION_01_RESULT.md#residual-review-20261126)에 대해 사용자가 모두 정상이라고 보고했다. 앞선24개와 추가5개의 Android 에뮬레이터 사용자 수동 확인을 마무리하며 현재 결과 대기는0개다. 같은 검사를 반복하거나 새 검사 묶음을 연달아 요청하지 않는다. 다음 담당은 에이전트의 Undo/Redo·이미지 경계 선택 구현 잔여와 원본 서체·자산·정밀 배치 처리다. 아래5개 결과 대기는 안내 당시 이력이고 이번 보고로 해소됐다. 기본 선택 메뉴 제거·Copy 사용자 재확인·전체 아이콘 통일 보류 및 iOS/실기기·전수 판정·요구사항/DB/API 잔여는 유지한다.

**최신 후속 — 지원 범위 분석과 조건별 검사5개(2026-11-26):** 대표24개 완료 기록3파일을 사용자 요청에 따라 `e2f2c2f`로 로컬 커밋했다. 이어 [편집기 지원 범위와 N1~N5](../FE_MOBILE_EXECUTION_01_RESULT.md#residual-review-20261126)를 정리했다. 현재 앱 Undo/Redo 명령·이력 부재와 이미지별 분리 입력으로 인한 경계 연속 선택 미지원은 에이전트 구현 잔여이며 사용자 통과로 대신하지 않는다. 사용자는 전체 폭 키보드·사진 삭제 후 텍스트 보존·다크 편집기·다크 저장 창·기사200%의5조건만 확인하며 모두 결과 대기다. 기존24개는 완료 상태를 유지하고 아이콘 통일·기본 선택 메뉴 제거·Copy 재확인은 보류한다. 원본 폰트/사진/정밀 배치 차이와 시스템 큰 글자·실기기는 별도 잔여다. 이번 후속은 코드·공식 문서·S183 원본 조사와 체크리스트 작성이며 새 제품 코드·패키지·native 빌드·테스트 실행은 없다.

**현재 위치 — 대표 검사24개 사용자 확인 완료(2026-11-26):** 사용자가23번 다운로드의 모의 동작을 확인한 뒤24번 로그아웃·로그인 취소·모의 재로그인까지 모두 정상이라고 보고했다. [기존24개 검사](../FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126)를 Android 에뮬레이터 사용자 확인 통과로 마무리하며 이 묶음의 결과 대기는0개다. 동일 검사를 반복 요청하지 않는다. 다음은 에이전트가3단계 Undo/Redo 지원·이미지 경계 선택 범위를 먼저 확인하고 기존2단계 시각 잔여를 보완/미해결로 정리하는 것이다. 기본 선택 메뉴 제거·Copy 사용자 재확인·전체 아이콘 통일은 보류한다. 실제 다운로드 파일/영속 저장·OAuth 연동, iOS·실기기, 원본 시각 동일성은 이번 결과에 포함하지 않는다.5단계 실기기→6단계 전수 판정→7단계 요구사항/DB/API 순서를 유지하며3·4단계 전체 완료로 확대하지 않는다. 이번 후속은 확인 기록 갱신이며 새 커밋·push는 하지 않는다.

**이전 위치 — 사용자 보류와 검사 재개(2026-11-26):** Android 기본 메뉴 제거/네이티브 예외 검토는 사용자가 나중으로 미뤘다. 해당 승인 질문은 지금 진행을 막지 않으며 사용자가 재개할 때 확인한다. Copy 추가·20% 균등 배치와 타입/lint·50 tests·Android 실제 복사 결과는 유지하고 사용자 재확인은 미보고로 둔다. 당시6번까지 진행했고7~24번18개가 결과 대기였다. 최신 사용자 결과와 현재 위치는 위24개 대표 검사 완료 보고를 따른다.

**읽기 메뉴 후속(2026-11-26):** 사용자의 표시 정상 보고 후 Highlight/Respond/Share/더보기를 각각25% 너비로 맞췄고 Android에서 동일83dp 영역을 확인했다. Translate/Cut/Copy/Paste는 OS 기본 메뉴다. 현재 숨김 옵션이 손잡이까지 종료하는 제한을 설명하고, 선택을 유지하면서 기본 항목만 제어할 컴포넌트 지원 확인을3단계 잔여로 유지한다. 기본 메뉴 제거 구현이나7~24 통과를 확정하지 않는다. [상세 실행 기록](../FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126).

**사용자 일괄 검사 안내와 현재 위치(2026-11-26):** [현재 에뮬레이터 검사24개](../FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126)의 번호와 순서를 유지한다.1~9는3단계,10~24는4단계다.5번 뒤로가기 왼쪽 배치 보정과6번 Android 선택 손잡이 소실 수정 이후 사용자가 동작 정상을 보고했다. 이어 요청한 Cancel 행 제거·바깥 터치 해제를 반영했다. 타입/lint·관련46 tests와 실제 에뮬레이터의 동작 메뉴만 표시·손잡이 이동·바깥 터치/범위 접기로 해제·Highlight 저장/제거를 확인했다. 앞선 검증 중 모의 데이터 초기화 사고와 별도 `선택 재검사` 글 생성은 실행 기록에 유지한다.1~5를 반복 요청하지 않고 이번 표시/닫기 방식 확인 후7번부터 이어간다.7~24·토픽/Publication 재확인·원본 전수/실기기 검증을 임의로 완료 처리하지 않는다. Undo/Redo 명시적 조작과 이미지 경계 선택은 에이전트 담당 잔여로 유지한다.

**현재 작업 인계 — 대표 화면1차 검토 마무리(2026-11-26):** 반복 수동 검사 대신 [2단계 잔여5묶음과 담당](../FE_COMMON_DESIGN_02_RESULT.md#stage-2-handoff)을 확정했다. 글꼴·정밀 배치·비교 자산·콘텐츠 조건·다크/큰 글자의 미해결을 유지하며2단계 전체 동일성 완료로 바꾸지 않는다. 현재 사용자에게 추가2단계 수동 검사를 요청하지 않는다. 다음 집중 작업은3단계 Undo/Redo·이미지 경계 선택·읽기 선택 메뉴의 지원/동작 확인이며 에이전트가 코드와 실행을 먼저 검토한다. 전체 아이콘 통일 보류·실기기 검증 대기를 유지하고 아래 당시 다음 작업/진행 중 문구와 구분한다.

사용자가 기존 구현을 기반으로 아래 순서의 연속 진행을 요청했다. 아래 과거 기록의 21/22 별도 요청 대기는 당시 범위이며, 현재 순서는 이 절을 따른다. 기존 담당 묶음과 수용 조건은 유지하고 실제 결과 없이 완료 상태를 올리지 않는다. 커밋·push·출시·실제 서비스 연결은 이 순서 확정에 포함하지 않는다.

**최신 사용자 지시 — S036 확정과 커밋(2026-11-26):** 사용자가 Save to·Create new list 아래 선을 유지하고 목록 항목 사이 선만 제거한 상태를 확인한 뒤 현재 변경을 로컬 커밋하도록 요청했다. 제목 강조·목록 구분선 코드2파일과 결과/비교 기준/실행 계획/자체 UI 정책4문서를 커밋 대상으로 확정한다. 아래 미커밋 표현은 요청 전 기록이다. 전체 아이콘·버튼 통일과 Lucide 도입은 계속 보류한다. 다음은2단계의 S042 빈 편집기→S183 인용 서식 화면 배치·타이포 대조→수정/미해결 정리 순서다. 이미 통과한 기능 검사는 유지한다. 이어3단계의 Undo/Redo·이미지 경계 선택 등 잔여를 다루며 이번 커밋으로2단계 전체 완료를 선언하지 않는다. push는 요청 범위에 포함하지 않는다.

**최신 실행 — S042/S183 편집기 부분 대조(2026-11-26):** S036 변경6파일은 `e8663a9`로 커밋했다. [S042 빈 화면](../FE_COMMON_DESIGN_02_RESULT.md#s042-empty-editor-followup)의 버튼·커서·도구를 확인하고 [S183 인용문](../FE_COMMON_DESIGN_02_RESULT.md#s183-quote-followup)의 선 굵기를3→4로 보정했다. 실제 Android에서 굵기 반영·제목/본문 보존, 타입/lint·관련26 tests를 확인했다. 원본 폰트·줄바꿈·native 인용선 바깥 위치·사진·하단 전체 폭 키보드 대조는 미해결이며 기존 담당에 유지한다. 전체 아이콘 통일은 보류하고2단계 전체 완료로 올리지 않는다. 이번 코드/기록은 미커밋이다.

| 순서 | 작업 | 완료 판단 |
| --- | --- | --- |
| 1 | 비교 조건과 iOS/Android 개발 빌드 실행 환경 | 모바일에서 현재 편집기와 주요 화면을 열고 조작; 플랫폼별 미검증 분리 |
| 2 | 공통 서체·타이포·색상·간격·이미지·시작 화면 보정 | 같은 상태의 대표 화면을 원본과 대조하고 차이 수정 또는 미해결 명시; 사용자 확정 아이콘은 변경 대상에서 제외 |
| 3 | 작성·읽기 입력/선택/서식/이미지/강조/구절 응답 보완 | 작성→저장→재개→발행→읽기→선택·응답의 모바일 연결; 이미지 경계 선택은 근거·지원 범위부터 판단 |
| 4 | 나머지 화면·흐름 보정 | 홈·탐색·목록·프로필·관계·인증·설정·알림·듣기·공유·멤버십·통계의 이동·취소·복귀·빈 상태·오류 확인 |
| 5 | 종합 실행 검증, 기존 묶음21 | 사용자 확정 Windows/Android 에뮬레이터 기준으로 종료. iOS/실기기 미실행은 이력이며 필수 대기 아님 |
| 6 | 전수 종료 판정, 기존 묶음22 | 200화면·63흐름·273단계와 R/T/U/C의 완료·차이·미확인 판정 및 FE 계약 갱신 |
| 7 | 공식 동작 확인과 요구사항 정의·기능 명세·DB·API 설계 | 화면 행동·권한·상태·오류를 요구사항/기능 명세와 우리 데이터 관계/API 계약에 연결 |

**최신 실행 — S036 부분 보정과 사용자 선택(2026-11-26):** 이전8파일은 `30e696e`로 로컬 커밋했다. Save to 제목 강조는 유지하며, 진하게 만든 구분선은 원복했다. 후속 사용자 지시에 따라 `Save to`·`Create new list...` 아래 선은 유지하고 목록 항목 사이의 선만 제거한다. 이는 의도된 디자인 차이다. 실제 선택/해제·관련50 tests는 원복 전 결과이며 [상세 결과](../FE_COMMON_DESIGN_02_RESULT.md#s036-save-sheet-followup)에 시점을 구분한다. 원본 서체·행 높이·배경/선택 상태·Dark/iOS 잔여를 유지한다. 다음은 S042/S183 편집기 배치·타이포 대조다. 이번 수정은 미커밋이며2단계 전체 완료나 아이콘/버튼 통일 재개를 뜻하지 않는다.

모바일 실행 확인은1부터 각 단계에서 반복하고5에서 종합한다. 원본 iOS 화면을 시각 기준으로 삼으며 Android OS 동작을 구분한다. 현재 UI를 바꾸는 미확인 동작은 해당 단계에서 먼저 확인한다. 자료 수집 범위와 FE 동일성 완료를 혼동하지 않는다.

현재 실행 기록: [모바일 실행 환경과 비교 조건](../FE_MOBILE_EXECUTION_01_RESULT.md). Android 에뮬레이터의 안내8항목은 사용자 수동 확인 통과 보고를 받았다. iOS·실기기 검증은 대기로 유지하고 [2단계 공통 디자인 첫 보정](../FE_COMMON_DESIGN_02_RESULT.md)을 진행한다. 단계1·2 전체나3~7의 완료를 선언하지 않는다.

**사용자 화면 후속(2026-11-26):** 프로필 `Continue setup`의 좌우 정렬·조작 표시를 수정했다. 기사 복귀 중 Expo CLI 연결 경고는 앱 번들 주소를 localhost8081로 변경한 뒤 같은 Android 홈/복귀 검사에서 재발하지 않았다. 프로필 재개/닫기·기사 스크롤 위치 보존과 관련46 tests를 확인했다. 자세한 결과와 미검증 범위는 [공통 디자인 결과](../FE_COMMON_DESIGN_02_RESULT.md)에 기록했으며2단계 진행 중 상태를 유지한다.

**커밋과 사용자 검사 결과(2026-11-26 후속):** 프로필 수정과 확인 기록5파일을 `2b84a7b`로 로컬 커밋했고 push는 수행하지 않았다. Gboard 한국어 두벌식 추가·재시작 후 안내한 한글 문장 입력·중간 삽입/삭제·문단 간 선택·링크 취소/적용·사진 선택 취소/삽입·초안 저장/재개·사진 먼저 삽입 후 위아래 입력8항목에 대해 사용자가 “전부 다 동작한다”고 보고했다. 이어 프로필 재개 버튼 정렬/이동, Custom app icon 카드 배치, 기사에서 Android 홈10초 후 복귀3항목에도 “전부 다 동작해”라고 보고했다. [모바일 실행 결과](../FE_MOBILE_EXECUTION_01_RESULT.md)에 두 묶음을 구분해 Android 에뮬레이터 사용자 확인 통과로 기록하며2·3단계 전체 완료로 확대하지 않는다. 현재 안내한 검사의 반복을 요청하지 않고 다음은2단계 원본 서체·배치·자산과 시작 화면 대조를 진행한다. 아이콘 실제 적용·cold start·원본 폰트/픽셀 대조는 별도 잔여다.

**현재 위치와 다음 확인(2026-11-26):** 2단계 진행 중이다. 공통 강조 굵기와 편집기의 아이콘 식별성·20 크기·Saved 중앙·하단7개 간격을 보정했고 사용자 기능8항목 및 표시/복귀3+3항목의 확인을 기록했다. 추가로 `brain` 기사의 글자120%·Dark·기본값 복귀3항목도 사용자 확인을 통과했다. S037 상단을 대조하고 기존 표지 파일과 원본 crop의 픽셀 일치를 확인했으며, 남은 원본 서체·시작 화면·동일 콘텐츠 비교를 정리한다. 3단계는 한글·사진·텍스트 문단 간 선택의 이번 선행 결과를 활용하고 Undo/Redo·이미지 경계 선택 등 잔여를 유지한다. 앞선 작업은 `d72c8bc`, 프로필 보정과 후속 기록은 `2b84a7b`, 최근11개 사용자 검사 기록은 `40b7aff`로 로컬 커밋했다. 이후 아이콘/시작3항목 통과 기록과 S037 로그아웃 박수 보정은 아래 후속에 해당하며 미커밋이다. push는 수행하지 않았다.

**아이콘·시작 사용자 확인과 다음 시각 대조(2026-11-26):** 최근11개 사용자 검사 기록은 `40b7aff`로 로컬 커밋했다. 이어 런처 아이콘 실제 변경→복원→Force stop 후 시작3항목에도 사용자가 모두 정상이라고 보고했다. Android 에뮬레이터 사용자 확인 통과이며 모의 로그인/초안의 영속 복구나 실제 휴대폰·iOS·원본 동일성까지 확대하지 않는다. 에이전트는100%·Default·System default (Light)의 S037 기사와 원본 PNG를 대조하고, 로그아웃 박수의 아이콘/숫자 간격0과 피드용 숫자 표시를8 간격·기존 toolbarCount로 보정했다. 실제 기사→로그인 열기/닫기 및 타입/lint·관련16 tests를 확인했다. [공통 디자인 결과](../FE_COMMON_DESIGN_02_RESULT.md)에 근거·남은 서체/아이콘/콘텐츠 차이를 기록했고 다음은 S036 저장 시트·S042/S183 편집기 공통 요소 대조다. 현재 수정과 결과 기록은 미커밋이며2단계 진행 중이다.

**2026-11-25 현재 잔여/후속 순서:** [Parity1~20 통합 검토](../FE_MEDIUM_PARITY_01_20_REVIEW.md).59개 D/Q/V의 기존 묶음 배정을 유지한다.9의 사진 앞 입력·저장 결함 보완과9/11 native 구현 잔여를 구분하며 각 잔여의 근거·종료 조건을 연결했다. 자산·지원 범위 결정, 허용된 실제 화면 환경과 native 구현 조건 확보가 다음 순서다.21/22 미착수·이전 묶음 전체 미완료를 유지하며 이번 커밋/push는 하지 않는다.

**Parity16~20 추가 재검토(2026-11-25):** [발견·수정·이번 검증과 한계](../FE_MEDIUM_PARITY_16_20_REVIEW.md). 차단 저장과 알림 응답 조회가 같은 렌더 배치에서 완료될 때 이전 정책으로 이동/읽음을 확정하는 결함을 수정했다. 이전 결과와 이번 자동 검사를 구분하며, 이번 브라우저 연결 부재·원본/시각/native 잔여를 유지한다. 사용자 요청 범위는 로컬 커밋까지이며 push·배포·21/22 시작은 제외한다. 아래 기록은 각 당시 결과다.

**Parity20 현재 결과:** [글 통계·날짜 선택·미집계와 현재 검사](../FE_MEDIUM_PARITY_20_RESULT.md). V34의3화면·15 R/3 T/4 U/15 C를 대조하고 웹 그래프/포커스·부분집계 안내·원형 범례를 보완했다. 실제8081 고정 UTC snapshot 부분 비교·자동 검사·원본/시각/native 잔여를 구분한다.9~19 잔여는 기존 담당에 유지한다. 승인 조건 충족 후20 로컬 커밋으로16~20 연속 작업 종료;21·22/push/배포 제외. 아래는 각 당시 이력이다.

**Parity19 현재 결과:** [멤버십 확정·source 수명·포커스와 현재 검사](../FE_MEDIUM_PARITY_19_RESULT.md). V31의5화면·24 R/6 T/7 U/15 C를 대조하고 모의 확정 검증·이전 자격 무효화·성공 배경/완료 스크롤을 보완했다. 실제8081 부분 비교·자동 검사·원본/시각/native 잔여를 구분하며9~18 잔여는 기존 담당에 유지한다. 승인 조건 충족 후19 로컬 커밋→20 진행; push/배포/21·22 제외. 아래는 각 당시 이력이다.

**Parity18 현재 결과:** [시작·설정·아이콘과 현재 검사](../FE_MEDIUM_PARITY_18_RESULT.md). D10/V33의5화면·60 R/9 T/11 U/16 C를 대조하고 시작 대체 자산/설정·아이콘 늦은 안내/큰 글자·Email 행을 보완했다. 두 차례 자기 검토·실제8081 부분 비교·최종 자동 검사와 원본/native 잔여를 구분한다.9~17 잔여 기존 담당 유지. 사용자 승인 조건 충족 후18 로컬 커밋→19 진행; push/배포/21·22 제외. 아래 진행 상태는 당시 이력이다.

**Parity17 현재 결과:** [홈·탐색·토픽·공개 목록과 실제 검사](../FE_MEDIUM_PARITY_17_RESULT.md). V01~04의18화면·139 R/31 T/33 U/21 C를 대조해 알림 점·빈 Featured·차단/개인 정책 실패·공개 조회 수명·목록 초안/메모를 보완했다. 기능·현재 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~16 잔여는 기존 담당에 유지한다. 사용자 승인 조건 충족 후17 로컬 커밋→18 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity16 현재 결과:** [알림 접근·계정 경계·설정과 실제 검사](../FE_MEDIUM_PARITY_16_RESULT.md). V05/V28의4화면·43 R/4 T/7 U/19 C를 대조하고 접근 실패·응답 대기 중 차단·동적 사용자 목적지와 좁은 폭을 보완했다. 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~15 잔여는 기존 담당에 유지한다. 사용자 승인에 따라 조건 충족 후16 로컬 커밋→17 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity15 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](../FE_MEDIUM_PARITY_15_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/76 tests를 새로 통과했다(40.771초,실패/skip/act 경고0). 앞선 전체1746건 이후 코드 변경·554 codeInputs 해시 불일치0. 사용자 요청으로30파일 로컬 커밋 범위를 확정했다. 원본/시각/native 및9~14 잔여는 유지하며 push·배포·16 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity15 현재 결과(2026-11-24):** [구현·검사·원본 차이·잔여](../FE_MEDIUM_PARITY_15_RESULT.md). D12의 게시 경과 시간/새 발행 조회 시계와 V32의 저장 중 자식 편집 수명을 보완했다. 타입/lint·최종 전체318 suites/1746 tests 통과(실패/skip/이번 act 경고0).18화면·118 R/23 T/25 U/17 C와 실제8081 부분 대조를 구분한다. 원본 시각/fixture·OS/native 대기 및9~14 잔여는 기존 담당에 유지한다. 커밋/push/배포·16 시작 없음. 아래 최신/미착수 표현은 각 당시 이력이다.

**Parity14 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](../FE_MEDIUM_PARITY_14_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/82 tests를 새로 통과했고 이번 act 경고0이다. 앞선 전체1722건 이후 코드 변경·552개 codeInputs 해시 불일치0. 사용자 요청에 따라36파일 로컬 커밋 범위를 확정했다. 원본/시각·S043/native 및9~13 잔여는 유지하며 push·배포·15 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity14 최초 구현·검증(2026-11-24):** [구현·이번 검사·원본 차이·담당](../FE_MEDIUM_PARITY_14_RESULT.md). V29/V30의16화면·99 R·19 T/U/C를 대조하고 이메일 약관/수명·추천 카탈로그/조회·온보딩 뒤로/source 경계를 보완했다. 타입/lint·최종 전체316 suites/1722 tests 통과, 이번 act 경고0. 실제8081 부분 대조와 자동 검증을 구분하며 S043은18/21, 원본 자산/시각/OS 대기는14 및 관련 담당에 유지한다.9~13의 잔여 이전·전체 종료 승인은 아니다. 커밋·push·배포·15 진행 없음.

**Parity13 커밋 전 추가 검토(2026-11-24):** [추가2건 수정·현재 검사·커밋 범위](../FE_MEDIUM_PARITY_13_RESULT.md#pre-commit-review). 프로필 목록 재조회 실패 중 공유와 복사 미지원 안내를 보완했다. 타입/lint·전체316 suites/1708 tests 통과, 이번 act 경고0. 앞선1706건/경고1건 이력과 구분하며 과거 경고의 원인 해결을 확정하지 않는다. 사용자 요청에 따른37파일 로컬 커밋 범위이며 push·배포·14 구현은 제외한다.9~13의 원본/시각/native 잔여는 기존 담당에 유지한다. 아래 미커밋 문장은 당시 이력이다.

**Parity13 최초 구현·검증(2026-11-24):** [공유 보완·현재 검사·잔여](../FE_MEDIUM_PARITY_13_RESULT.md). V23의4화면/5단계/32 R·6 U·18 C를 대조하고 공유 수명·권한·최신 데이터·web 복사 판정을 수정했다. 타입/lint·전체316 suites/1706 tests 통과(iOS act 경고1건)와 실제8081 clipboard/카드 PNG 생성·다운로드 요청을 확인했다. native/시각은 별도 잔여다. 원본 자산/미확인·실제 OS/파일 저장 잔여로13 전체 동일성 완료가 아니다.9~12 잔여는 기존 소유로 유지한다. 이번 시작 HEAD는1ac2baf이고 이전 미착수/미커밋/push 기록은 각 당시 이력이다. 이번 커밋/push/배포·14 시작 없음.

**Parity12 커밋·push 전 재검토(2026-11-24):** [추가 검토·새 검사·Git 범위](../FE_MEDIUM_PARITY_12_RESULT.md#pre-commit-review). 새 제품 코드 결함 없이 AGENT 진입 문서의12 상태 연결 누락을 수정했다. 새 관련14 suites/98 tests·타입/lint 통과. 사용자 요청에 따라35파일 커밋과 origin main push를 진행하며 실제 식별자/성공 여부는 Git 결과를 따른다.9~12 전체 미완료·실제 웹/기기 대기를 유지하고13/배포는 시작하지 않는다. 아래 미커밋/push 미실행은 각 당시 이력이다.

**Parity12 현재 인계(2026-11-24):** [결과·종료 판정](../FE_MEDIUM_PARITY_12_RESULT.md#next). Q11 Listen/V18/V19를 부분 보완했으며 실제 화면/시각 잔여와 기기 조건 때문에 전체 종료 미충족이다.9/10/11 잔여는 원래 담당에 유지한다.13은 미착수다.

**Parity10 커밋 전 재검토(2026-11-24):** [추가 결함·수정·현재 검사](../FE_MEDIUM_PARITY_10_RESULT.md#pre-commit-review). 소유자에게 숨겨진 상위 응답의 차단을 놓치는 답글 확정 누락을 수정했다. 새 관련118 tests·타입/lint 통과, 전체/JS 번들은 이번 수정 후 미재실행이며 과거 시간초과/실제 화면 잔여는 유지한다. 이번 사용자 요청으로42파일 로컬 커밋 범위를 확정했다. 아래 미커밋 기록은 당시 이력이며9/10 전체 완료·11 시작·push/배포 승인이 아니다.

**최신 — Parity10(2026-11-24):** [기사·응답 보완·재검토](../FE_MEDIUM_PARITY_10_RESULT.md). 사용자가9의 잔여를9 소유로 유지하는 순서 인계를 명시해10을 진행했다. 이는9 전체 종료 승인이나10의 시각/기기 완료가 아니다.10의 자산/fixture·실제 화면 잔여도10에 유지한다. 타입/lint·최종 관련54 tests 통과, 전체1637 통과/3 시간초과 후 해당3파일13 tests 단독 통과를 구분한다. 전체 실행 안정성은22와 관련 담당의 잔여다. 아래 미착수 문장은 최초 배정 이력이며 최신 판정을 우선한다.11은 시작하지 않았다.

**추가 상태 — Parity9(2026-11-24):** [부분 보완·잔여·선행 판정](../FE_MEDIUM_PARITY_09_RESULT.md#additional-review). 기존 변경 `30907e2` 커밋 후 native 표시를 부분 보완하고 관련90 tests를 통과했다.9의 웹/키보드 종료 조건과 구현 잔여가 남으므로10의 모든 선행 조건 충족으로 처리하지 않는다. 기능 계약 인계와 전체 종료를 분리하며10은 시작하지 않았다.

**최신 상태 — Parity9(2026-11-24):** [작성·초안·발행 결과](../FE_MEDIUM_PARITY_09_RESULT.md). 구현 보완·자동 검증 수행, 실제 웹 검증 차단·시각/native 구현 잔여·Q04/Q06 근거 대기·Q07 기기 대기를 구분한다. 아래9 미착수 문장은 이전 이력이다. 묶음10은 시작하지 않았으며9 전체 완료로 승격하지 않는다.

**최신 상태 — 2026-11-24:** [Parity1~8 잔여 정리](../FE_MEDIUM_PARITY_01_08_REVIEW.md)가 아래 과거 상태보다 우선한다. 7·8 추가 수정은59602be에 이미 포함되었다. 이번 V21/V27 자산·명시적 정수 집계 보완과 문서 정리는 후속 요청에 따라 [커밋 전 추가 검토](../FE_MEDIUM_PARITY_01_08_REVIEW.md#pre-commit-review)를 거쳐 로컬 커밋에 포함한다. Q01 전수 재현·Q02/Q12 전 소비 화면·원본 근거 부족·Q07 기기는 계속 추적하며9는 미착수다.

[Parity 1 결과](../FE_MEDIUM_PARITY_01_RESULT.md) · [Parity 2 결과](../FE_MEDIUM_PARITY_02_RESULT.md) · [Parity 3 결과](../FE_MEDIUM_PARITY_03_RESULT.md) · [Parity 4 결과](../FE_MEDIUM_PARITY_04_RESULT.md) · [Parity 5 결과](../FE_MEDIUM_PARITY_05_RESULT.md) · [Parity 6 결과](../FE_MEDIUM_PARITY_06_RESULT.md) · [Parity 7 결과](../FE_MEDIUM_PARITY_07_RESULT.md) · [Parity 8 결과](../FE_MEDIUM_PARITY_08_RESULT.md) · [보완 목록](../FE_MEDIUM_PARITY_BACKLOG.md) · [200화면 조건](COMPARISON_BASELINE.md)

이 번호는 새 실행 묶음이며 기존 Goal1~53 이력을 변경하지 않는다. **이전 실행 이력:** [묶음7](../FE_MEDIUM_PARITY_07_RESULT.md#additional-review)·[묶음8](../FE_MEDIUM_PARITY_08_RESULT.md#additional-review)의 호출부·초안 수명·비활성 사본 철회를 보완했다. 당시 타입/lint·전체302 suites/1590 tests 통과. 추가 수정은 당시 미커밋이었으며 아래 수치는 최초 실행 이력이다. 묶음7은 구현·두 검토·브라우저·타입/lint·전체298 suites/1560 tests·Hermes export를 통과해 `41aebaa`로 로컬 커밋했다. 묶음8의 D07/V26 구현·두 검토·웹 점검·타입/lint·전체302 suites/1578 tests·web/iOS/Android export를 통과했다. 이후 묶음8과 추가 수정은59602be에 포함되었다. 묶음9는 미착수다. 원본 차이·U 미확인·native 대기는 별도 유지한다.

공통: 각 묶음의 V에 연결된 모든 R·T와 U-S/U-F를 확인한다. Q02/Q03/Q08/Q12는 공통 소비자로 이어지고 Q09는 과거 문구 판정만 완료다. 단순히 작업을 배정한 것은 정책 확정이나 구현 승인이 아니다. 기능 검증과 화면 비교, OS/실서비스 효력을 별도 판정한다.

<a id="batch-01"></a>

## 묶음 1 — 비교 조건과 실행 배정

- 직접 대상: Q01, Q02, Q03, Q08, Q09. 상태: 기준·배정 완료; Q01 전수 재현 미완료.
- 선행: 없음.
- 구현/판정 범위: 200화면 조건/원본 해시/경로/미확인과 전 항목 배정; Q02는 기준 정리만.
- 검증·종료 조건: 기록·추적 검사와 도구 재현; 실제 준비 완료는 실행 증거가 있는 화면만.
- 결과 문서: [FE_MEDIUM_PARITY_01_RESULT.md](<../FE_MEDIUM_PARITY_01_RESULT.md>).
- 화면: 공통 기준 또는 전수/기기 검증 범위; 아래 배정표 참조.
- 흐름/단계: 대상 전체에 적용; 각 화면 추적과 JSON에서 조회.
- 미확인 담당: 각 화면 담당과 공통 경계 조율.
- 기존 C 계약: C01, C02, C03, C36, C58, C59, C60, C61, C66, C71.

<a id="batch-02"></a>

## 묶음 2 — 공통 서체·자산·레이아웃

- 직접 대상: Q02, Q12. 상태: 공통 보정·자체 UI 처리 기준 완료; Q02/Q12 화면별 잔여 및 native 검증 대기.
- 선행: 1.
- 구현/판정 범위: 대체 폰트·SVG·crop·48px hit영역/보이는 크기를 정리하고 확보된 근거로 공통 기반 보정; 자체 UI 노출 기준 판정.
- 검증·종료 조건: 영향 화면의 동일 fixture 전후 캡처·작은 폭/큰 글자; Q02/Q12 화면별 잔여는 후속 묶음에 유지.
- 결과 문서: [FE_MEDIUM_PARITY_02_RESULT.md](<../FE_MEDIUM_PARITY_02_RESULT.md>).
- 화면: 공통 기준 또는 전수/기기 검증 범위; 아래 배정표 참조.
- 흐름/단계: 대상 전체에 적용; 각 화면 추적과 JSON에서 조회.
- 미확인 담당: 각 화면 담당과 공통 경계 조율.
- 기존 C 계약: C01, C02, C03, C09, C36, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-03"></a>

## 묶음 3 — 정책 기사

- 직접 대상: D08, V21. 상태: D08 mock 연결·복귀 및 route 이탈/접근권 상실 보완; 1~8 재검토에서 로고/아바타·명시적 비교272 보완. 대체 서체/정확 간격·원본 미수록 U·native는 잔여.
- 선행: 2.
- 구현/판정 범위: Rules 보이는 기사 영역과 도구의 mock 연결 범위·복귀.
- 검증·종료 조건: Responses→Rules→복귀; 원본에 없는 전문/실행 결과 생성 금지.
- 결과 문서: [FE_MEDIUM_PARITY_03_RESULT.md](<../FE_MEDIUM_PARITY_03_RESULT.md>).
- 화면: S008.
- 흐름/단계: T-F34-02.
- 미확인 담당: U-S008, U-F34.
- 기존 C 계약: C01, C02, C03, C09, C14, C36, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-04"></a>

## 묶음 4 — 읽기 설정·이력·발행 링크

- 직접 대상: D01, D03, D05, Q05, Q11, V12, V16. 상태: D01/D03/D05 mock 연결 보완; Q05 미확인 유지·Q11 부분 판정; V12/V16 시각 잔여 및 native 대기.
- 선행: 2.
- 구현/판정 범위: 발행/일반 카탈로그 이력·Viewed·reader 설정 및 본문 링크 수명; Undo/읽기도구 범위 판정.
- 검증·종료 조건: 알림/발행→본문→이력→재열기; 늦은 실패·문서A→B→A·권한철회; Q05 근거대기는 완료 아님.
- 결과 문서: [FE_MEDIUM_PARITY_04_RESULT.md](<../FE_MEDIUM_PARITY_04_RESULT.md>).
- 화면: S001, S045, S052, S063, S119, S125, S168, S190, S198.
- 흐름/단계: T-F12-03, T-F14-01, T-F14-02, T-F15-01, T-F15-02, T-F24-02, T-F24-03, T-F24-04, T-F24-05, T-F24-06, T-F24-07.
- 미확인 담당: U-S001, U-S045, U-S052, U-S063, U-S119, U-S125, U-S168, U-S190, U-S198, U-F12, U-F14, U-F15, U-F24.
- 기존 C 계약: C01, C02, C03, C09, C11, C12, C13, C20, C25, C27, C36, C37, C40, C45, C53, C55, C58, C59, C60, C61, C65, C66, C67, C70, C71.

<a id="batch-05"></a>

## 묶음 5 — 관계·추천 관리

- 직접 대상: D06, V11, V14, V15. 상태: D06 mock 관계 카탈로그·관리 해제 연결 및 추가 재검토 완료; 차단 중 Unfollow·이름 조회 재시도·팔로우/신고 이탈 보완; V11/V14/V15 동작·부분 시각 보정, 원본 차이·U 미확인·native 대기.
- 선행: 2.
- 구현/판정 범위: 동적 A/B 사용자·follow/mute/block 관리 목록/숫자와 원본 상태.
- 검증·종료 조건: 검색B→Follow/Mute→세 관리목록→해제; B 이름변경·계정전환·신고·취소.
- 결과 문서: [FE_MEDIUM_PARITY_05_RESULT.md](<../FE_MEDIUM_PARITY_05_RESULT.md>).
- 화면: S022, S025, S033, S038, S048, S049, S083, S090, S093, S099, S103, S104, S127, S130, S143, S151, S152, S161, S170, S194, S199.
- 흐름/단계: T-F12-02, T-F12-04, T-F12-05, T-F13-01, T-F13-02, T-F13-03, T-F13-04, T-F17-02, T-F17-03, T-F17-04, T-F18-01, T-F18-02, T-F18-03, T-F18-04, T-F19-01, T-F19-02, T-F19-03, T-F19-04, T-F20-01, T-F20-02, T-F21-01, T-F21-02, T-F22-01, T-F22-02, T-F22-03, T-F23-01, T-F23-02, T-F23-03, T-F23-04, T-F23-05.
- 미확인 담당: U-S022, U-S025, U-S033, U-S038, U-S048, U-S049, U-S083, U-S090, U-S093, U-S099, U-S103, U-S104, U-S127, U-S130, U-S143, U-S151, U-S152, U-S161, U-S170, U-S194, U-S199, U-F12, U-F13, U-F17, U-F18, U-F19, U-F20, U-F21, U-F22, U-F23.
- 기존 C 계약: C01, C02, C03, C05, C07, C09, C12, C18, C21, C22, C23, C24, C25, C26, C36, C53, C58, C59, C60, C61, C65, C66, C67, C70, C71.

<a id="batch-06"></a>

## 묶음 6 — Digest

- 직접 대상: D02, D04, D11, V27. 상태: Digest 구현·mock 검증 완료; 1~8 재검토에서 S116 사진/아바타·비교17과 S132 전용 crop 보완. 서체/반올림 집계·원본 정책·native 대기. D04/D11 목록 소비는7에서 해결.
- 선행: 2, 5.
- 구현/판정 범위: D04/D11 중 Digest 소비자; 기존호/새호 mute 정책·날짜 fixture.
- 검증·종료 조건: Mute/Unmute·날짜왕복·늦은조회·0/양수/미확인시간·memberOnly·A/B.
- 결과 문서: [FE_MEDIUM_PARITY_06_RESULT.md](../FE_MEDIUM_PARITY_06_RESULT.md).
- 화면: S096, S116, S132, S193.
- 흐름/단계: T-F41-04, T-F43-01, T-F43-02, T-F43-03, T-F43-04, T-F44-01.
- 미확인 담당: U-S096, U-S116, U-S132, U-S193, U-F41, U-F43, U-F44.
- 기존 C 계약: C01, C02, C03, C09, C23, C31, C32, C36, C37, C38, C53, C58, C59, C60, C61, C65, C66, C67, C70, C71.

<a id="batch-07"></a>

## 묶음 7 — 저장·목록·메모·순서

- 직접 대상: D04, D11, D13, V22, V24, V25. 상태: 구현·mock 검증·두 차례 검토 완료; 시각 차이·원본 미확인·native 대기.
- 선행: 2, 4.
- 구현/판정 범위: D04 중 note, D11 중 ListStoryCard; 목록 시간 계약·저장/공개범위/메모/순서.
- 검증·종료 조건: 생성→저장→메모→reorder취소/확정→private/delete/removeUndo; 다중소속·늦은응답·A/B.
- 결과 문서: [FE_MEDIUM_PARITY_07_RESULT.md](../FE_MEDIUM_PARITY_07_RESULT.md). 로컬 커밋 `41aebaa` (39파일). 이후 추가 검토의 목록 응답/Profile Lists 보완은59602be에 포함됨.
- 화면: S002, S011, S036, S039, S056, S058, S066, S076, S077, S078, S081, S085, S095, S101, S105, S106, S108, S109, S114, S121, S145, S155, S157, S172, S177, S191, S195, S200.
- 흐름/단계: T-F37-02, T-F37-03, T-F41-02, T-F41-03, T-F41-05, T-F42-01, T-F42-02, T-F42-03, T-F42-04, T-F45-01, T-F45-02, T-F45-03, T-F45-04, T-F45-05, T-F46-01, T-F46-02, T-F46-03, T-F46-04, T-F47-01, T-F47-02, T-F47-03, T-F47-04, T-F48-01, T-F49-01, T-F49-02, T-F49-03, T-F49-04, T-F49-05, T-F50-01, T-F50-02, T-F51-01, T-F51-02, T-F51-03, T-F51-04, T-F51-05, T-F62-05, T-F62-06, T-F62-07.
- 미확인 담당: U-S002, U-S011, U-S036, U-S039, U-S056, U-S058, U-S066, U-S076, U-S077, U-S078, U-S081, U-S085, U-S095, U-S101, U-S105, U-S106, U-S108, U-S109, U-S114, U-S121, U-S145, U-S155, U-S157, U-S172, U-S177, U-S191, U-S195, U-S200, U-F37, U-F41, U-F42, U-F45, U-F46, U-F47, U-F48, U-F49, U-F50, U-F51, U-F62.
- 기존 C 계약: C01, C02, C03, C09, C20, C28, C29, C30, C31, C32, C33, C34, C35, C36, C37, C38, C53, C58, C59, C60, C61, C65, C66, C67, C70, C71.

<a id="batch-08"></a>

## 묶음 8 — 목록 다운로드

- 직접 대상: D07, V26. 상태: 기능/mock 구현·두 차례 검토/검증 완료; 시각 차이·원본 미확인·native 대기.
- 선행: 4, 7.
- 구현/판정 범위: 일반/발행 혼합 목록의 본문·이미지·version/접근권을 mock 사본에 공급.
- 검증·종료 조건: 진행/완료/취소/실패/재시도·수정/삭제/권한철회; 영속 offline 제외.
- 결과 문서: [FE_MEDIUM_PARITY_08_RESULT.md](../FE_MEDIUM_PARITY_08_RESULT.md). [추가 검토](../FE_MEDIUM_PARITY_08_RESULT.md#additional-review)의 비활성 사본 철회·발행 UI 수명 보완 포함,59602be에 반영됨.
- 화면: S089, S165.
- 흐름/단계: T-F48-02, T-F48-03.
- 미확인 담당: U-S089, U-S165, U-F48.
- 기존 C 계약: C01, C02, C03, C09, C36, C45, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-09"></a>

## 묶음 9 — 작성·초안·발행

- 커밋 전 재검토: [추가 결함 여부·새90 tests·범위 확인](../FE_MEDIUM_PARITY_09_RESULT.md#pre-commit-review). 사용자 요청으로 추가 보완분을 로컬 커밋 대상으로 확정했으며9의 전체 종료 판정은 그대로 미충족이다.

- 최신 추가 판정: [잔여 보완·종료 판단](../FE_MEDIUM_PARITY_09_RESULT.md#additional-review). native 인용 전용 구간·구분선 부분 보완/최종90 tests 통과, 혼합 문단/목록/자산·실제 웹/기기 잔여 유지. 전체 종료 미충족.

- 직접 대상: Q04, Q06, V06, V07, V08, V09, V10. 상태: 구현 보완·자동 검증 수행; 웹 실행 차단·시각/native 구현 잔여·Q04/Q06 근거/결정 대기·Q07 기기 대기, 전체 완료 아님.
- 선행: 2.
- 구현/판정 범위: 편집 서식·이미지·멘션·초안·발행 원본 상태; 삭제/연속선택의 근거 판정.
- 검증·종료 조건: autosave/exit/retry·발행멱등·범위보존·키보드/web; native IME Q07.
- 결과 문서: [FE_MEDIUM_PARITY_09_RESULT.md](../FE_MEDIUM_PARITY_09_RESULT.md). 원본29단계(직접27+진입/종료2)와 실제 navigation 자동 검증을 구분한다.
- 잔여 보완: [사진 우선 입력의 문서 경계·저장 회귀](../FE_MEDIUM_PARITY_01_20_REVIEW.md#editor-image-boundary). 기존 모델 안에서 해결하며 Q06 이미지 경계 연속 선택이나 native 문단 배치 완료로 확대하지 않는다.
- 화면: S015, S017, S018, S023, S029, S030, S031, S042, S044, S060, S065, S087, S115, S118, S126, S137, S139, S146, S148, S180, S183, S196.
- 흐름/단계: T-F07-01, T-F07-02, T-F07-03, T-F07-04, T-F07-05, T-F07-06, T-F08-02, T-F08-03, T-F08-04, T-F08-05, T-F08-06, T-F08-07, T-F08-08, T-F08-09, T-F08-10, T-F09-01, T-F09-02, T-F09-03, T-F09-04, T-F09-05, T-F10-01, T-F10-02, T-F10-03, T-F11-01, T-F11-02, T-F11-03, T-F11-04.
- 미확인 담당: U-S015, U-S017, U-S018, U-S023, U-S029, U-S030, U-S031, U-S042, U-S044, U-S060, U-S065, U-S087, U-S115, U-S118, U-S126, U-S137, U-S139, U-S146, U-S148, U-S180, U-S183, U-S196, U-F07, U-F08, U-F09, U-F10, U-F11.
- 기존 C 계약: C01, C02, C03, C09, C36, C40, C41, C42, C43, C44, C45, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-10"></a>

## 묶음 10 — 기사·응답

- **최신 인계:** 사용자가9 잔여 소유/미완료를 유지한10 진행을 명시했다. 아래 선행 인계 문장의 “미착수”는 과거 상태다.10 잔여 역시10에 유지하며11은 별도 요청 전 시작하지 않는다.

- 선행9 인계: [기능 계약과 전체 종료의 구분](../FE_MEDIUM_PARITY_09_RESULT.md#additional-review). 작성→재개→발행 문서/ID 자동 검증은 통과했으나9의 필수 웹/키보드·native 구현 잔여는 열려 있다. 현재 모든 선행 충족/10 착수로 기록하지 않는다. 순서를 바꾸려면9 잔여 소유를 유지하는 명시적 인계가 필요하다.

- 1~8 재검토 인계: Goodbye Notion 상세의 빈 발행일 뒤 ` · `가 남는 알려진 메타데이터 배치 차이. ReferenceArticleView에서 있는 항목 사이에만 구분자를 표시하고 발행일을 추정하지 않는 회귀를 포함한다.
- 직접 대상: V13, V20. 상태: 구현 보완·자동 검증 수행 / 자산·fixture·원본 미확인·실제 화면/기기 검증 잔여. [현재 판정](../FE_MEDIUM_PARITY_10_RESULT.md).
- 선행: 2, 3, 4, 9.
- 구현/판정 범위: 본문 상단/말미·반응832/833/834·reply/edit/delete/quote 원본 상태.
- 검증·종료 조건: 기사→응답→정렬/답글/편집/삭제→복귀; 본인소유권·수/시간·늦은응답.
- 결과 문서: [TODO/FE_MEDIUM_PARITY_10_RESULT.md](../FE_MEDIUM_PARITY_10_RESULT.md).
- 화면: S007, S009, S010, S019, S032, S037, S062, S071, S072, S092, S097, S100, S102, S111, S112, S124, S140, S142, S147, S158, S164, S175, S179, S181, S187, S189, S197.
- 흐름/단계: T-F16-02, T-F16-03, T-F16-04, T-F16-05, T-F16-06, T-F16-07, T-F17-01, T-F24-01, T-F24-08, T-F24-09, T-F25-01, T-F26-01, T-F29-02, T-F29-03, T-F29-04, T-F30-01, T-F30-02, T-F30-03, T-F31-01, T-F31-02, T-F31-03, T-F32-01, T-F32-02, T-F32-03, T-F33-01, T-F33-02, T-F33-03, T-F33-04, T-F33-05, T-F34-01, T-F35-01, T-F35-02, T-F35-03, T-F35-04, T-F36-01, T-F36-02, T-F36-03, T-F37-01, T-F38-01, T-F38-02, T-F38-03, T-F39-01.
- 미확인 담당: U-S007, U-S009, U-S010, U-S019, U-S032, U-S037, U-S062, U-S071, U-S072, U-S092, U-S097, U-S100, U-S102, U-S111, U-S112, U-S124, U-S140, U-S142, U-S147, U-S158, U-S164, U-S175, U-S179, U-S181, U-S187, U-S189, U-S197, U-F16, U-F17, U-F24, U-F25, U-F26, U-F29, U-F30, U-F31, U-F32, U-F33, U-F34, U-F35, U-F36, U-F37, U-F38, U-F39.
- 기존 C 계약: C01, C02, C03, C09, C10, C11, C12, C14, C15, C16, C17, C18, C20, C36, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-11"></a>

## 묶음 11 — 본문 선택·강조

- 직접 대상: D09, Q11, V17. 상태: 한 문단 선택·강조 전달·메뉴 실측 부분 보완, 타입/lint·18 suites/84 tests 통과. 본문 다중 문단·native 정확 플로팅/배치 이동은 구현 잔여, 실제 웹/기기·원본 미확인으로 전체 종료 미충족.
- 최신 인계: 사용자 승인으로9/10 잔여 소유를 유지한 독립11을 수행했다.9/10 완료 승인이 아니며11 잔여를21에 자동 이전하지 않는다.
- 선행: 4, 10.
- 구현/판정 범위: native 본문 선택 UX 구현과 발행 글 Highlight 적용 판정.
- 검증·종료 조건: version/UTF16·다중문단/한글·스크롤·취소·인용; 실제기기 별도 Q07.
- 결과 문서: [FE_MEDIUM_PARITY_11_RESULT.md](../FE_MEDIUM_PARITY_11_RESULT.md). 실제 원본15장 열람과 전체 목록 검사/자동 navigation/실제 화면 미검증을 구분한다.
- 화면: S012, S122.
- 흐름/단계: T-F25-02, T-F25-03, T-F29-01.
- 미확인 담당: U-S012, U-S122, U-F25, U-F29.
- 기존 C 계약: C01, C02, C03, C09, C19, C20, C36, C45, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-12"></a>

## 묶음 12 — 오디오 UI

- 직접 대상: Q11, V18, V19. 상태: 상대 이동/play·배속 연속 입력과 compact/Safe Area 부분 보완, 최종 타입/lint·14 suites/98 tests 통과. 자산/배치·독립 시간 조건·원본 미확인·실제 웹/기기 검증 잔여로 전체 종료 미충족.
- 선행: 2, 4, 10.
- 구현/판정 범위: 모의 시계의 플레이어·속도·음성; 발행 Listen 범위 판정.
- 검증·종료 조건: 각 duration/position fixture·Emma→Hans·Done/취소/복귀; TTS/AirPlay 제외.
- 결과 문서: [FE_MEDIUM_PARITY_12_RESULT.md](../FE_MEDIUM_PARITY_12_RESULT.md). 새 원본14장 열람과 자동 검사·실제 화면 미실행을 구분한다.
- 화면: S003, S016, S046, S050, S055, S088, S128, S131, S141, S154, S160, S192.
- 흐름/단계: T-F26-02, T-F26-03, T-F26-04, T-F26-05, T-F27-01, T-F27-02, T-F27-03, T-F27-04, T-F28-01, T-F28-02, T-F28-03, T-F28-04, T-F28-05, T-F28-06.
- 미확인 담당: U-S003, U-S016, U-S046, U-S050, U-S055, U-S088, U-S128, U-S131, U-S141, U-S154, U-S160, U-S192, U-F26, U-F27, U-F28.
- 기존 C 계약: C01, C02, C03, C09, C20, C36, C45, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-13"></a>

## 묶음 13 — 공유

- 직접 대상: V23. 상태: 공유 보완·실제 웹 부분 검증; 원본/시각/native 잔여로 전체 종료 미충족.
- 선행: 2, 7, 10, 11.
- 구현/판정 범위: 기사/인용/작성자/목록 공유 카드·행동.
- 검증·종료 조건: 실제 web clipboard/export 성공/실패/취소; OS공유/사진은Q07; returned≠delivered.
- 결과 문서: [FE_MEDIUM_PARITY_13_RESULT.md](../FE_MEDIUM_PARITY_13_RESULT.md). 현재 검사·실패/재실행과 두 차례 자기 검토를 구분한다.
- 화면: S028, S051, S073, S163.
- 흐름/단계: T-F39-02, T-F39-03, T-F39-04, T-F40-01, T-F40-02.
- 미확인 담당: U-S028, U-S051, U-S073, U-S163, U-F39, U-F40.
- 기존 C 계약: C01, C02, C03, C09, C23, C36, C53, C58, C59, C60, C61, C62, C63, C64, C65, C66, C67, C71.

<a id="batch-14"></a>

## 묶음 14 — 인증·온보딩

- Parity9 검증 인계: [AuthBoundaryNavigation의 간헐적인 VirtualizedList act 경고](../FE_MEDIUM_PARITY_09_RESULT.md#review). 전체 실행에서1건, 단독2 suites/10 tests 재실행에서는 재현 없음. 원인 확정 후 최종22에서도 확인하며 이번9의 인증 구현 확장으로 처리하지 않는다.

- 직접 대상: V29, V30. 상태: mock 기능 보완·타입/lint/전체316 suites·1722 tests 통과; 원본/시각·S043/native 잔여로 전체 동일성 완료 아님.
- 선행: 2.
- 구현/판정 범위: 모의 이메일/signup/login/code·기존/신규·관심사/추천/권한안내; S043 자산/시작은18에도 배정.
- 검증·종료 조건: guest→A·취소/실패·A/B/A·세션수명; 외부OAuth/메일제외; splash는18+21후판정.
- 결과 문서: [FE_MEDIUM_PARITY_14_RESULT.md](../FE_MEDIUM_PARITY_14_RESULT.md).
- 화면: S006, S013, S024, S034, S035, S041, S043, S054, S064, S067, S117, S134, S166, S171, S182, S184.
- 흐름/단계: T-F52-01, T-F52-02, T-F52-03, T-F52-04, T-F52-05, T-F52-06, T-F53-01, T-F53-02, T-F53-03, T-F53-04, T-F53-05, T-F53-06, T-F53-07, T-F53-08, T-F53-09, T-F53-10, T-F53-11, T-F61-02, T-F61-03.
- 미확인 담당: U-S006, U-S013, U-S024, U-S034, U-S035, U-S041, U-S043, U-S054, U-S064, U-S067, U-S117, U-S134, U-S166, U-S171, U-S182, U-S184, U-F52, U-F53, U-F61.
- 기존 C 계약: C01, C02, C03, C09, C36, C46, C47, C48, C49, C50, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-15"></a>

## 묶음 15 — 프로필·게시 경과 시간

- 직접 대상: D12, V32. 상태: mock 구현 보완·두 차례 자기 검토·타입/lint/전체318 suites·1746 tests 통과. 시각/동일 fixture·원본 미확인·native 검증 대기.
- 선행: 2, 9, 14.
- 구현/판정 범위: photo/pronouns/소개·Stories/Lists/About·Just now/23h ago.
- 검증·종료 조건: 자식Done/부모Cancel·Save재진입·시각경계·권한·A/B; OS사진Q07.
- 결과 문서: [FE_MEDIUM_PARITY_15_RESULT.md](../FE_MEDIUM_PARITY_15_RESULT.md). 사용자 요청의 [추가 검토·로컬 커밋 범위](../FE_MEDIUM_PARITY_15_RESULT.md#pre-commit-review)를 확정했으며 실제 해시는 Git 이력을 따른다.16은 시작하지 않음.
- 화면: S005, S020, S027, S047, S074, S080, S082, S094, S113, S120, S123, S136, S138, S144, S156, S167, S169, S178.
- 흐름/단계: T-F08-11, T-F55-02, T-F55-03, T-F55-04, T-F55-05, T-F55-06, T-F56-01, T-F56-02, T-F56-03, T-F56-04, T-F56-05, T-F56-06, T-F57-01, T-F57-02, T-F57-03, T-F57-04, T-F57-05, T-F57-06, T-F57-07, T-F57-08, T-F58-01, T-F62-08, T-F63-01.
- 미확인 담당: U-S005, U-S020, U-S027, U-S047, U-S074, U-S080, U-S082, U-S094, U-S113, U-S120, U-S123, U-S136, U-S138, U-S144, U-S156, U-S167, U-S169, U-S178, U-F08, U-F55, U-F56, U-F57, U-F58, U-F62, U-F63.
- 기존 C 계약: C01, C02, C03, C09, C36, C45, C51, C52, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-16"></a>

## 묶음 16 — 알림·설정

- 직접 대상: V05, V28. 상태: mock 연결 결함 수정·검사/부분 시각 대조; 원본 자산·U·native 잔여 유지.
- 선행: 2, 4, 6, 14.
- 구현/판정 범위: 원본 알림 사건 fixture와 목적지; Digest/Push/Email 설정.
- 검증·종료 조건: 각 알림→대상→복귀·삭제/불가목적지·설정롤백·A/B; 발송제외.
- 결과 문서: [FE_MEDIUM_PARITY_16_RESULT.md](../FE_MEDIUM_PARITY_16_RESULT.md).
- 화면: S040, S068, S162, S186.
- 흐름/단계: T-F06-02, T-F44-02, T-F59-02, T-F59-03.
- 미확인 담당: U-S040, U-S068, U-S162, U-S186, U-F06, U-F44, U-F59.
- 기존 C 계약: C01, C02, C03, C09, C36, C39, C50, C53, C55, C56, C57, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-17"></a>

## 묶음 17 — 홈·탐색·토픽·공개 목록

- 직접 대상: V01, V02, V03, V04. 상태: mock 보완·두 차례 자기 검토·현재 타입/lint/전체1766건 통과·웹 부분 비교. 원본/시각/native 잔여 유지.
- 선행: 2, 5, 7, 10.
- 구현/판정 범위: 원본 카드·탭·가로/세로위치·빈Featured·큐레이션/공개목록.
- 검증·종료 조건: 같은fixture/개인관계·검색복귀·선택/저장/공유·헤더접힘·Light/Dark.
- 결과 문서: [FE_MEDIUM_PARITY_17_RESULT.md](../FE_MEDIUM_PARITY_17_RESULT.md).
- 화면: S004, S014, S021, S026, S053, S057, S061, S069, S070, S079, S086, S091, S098, S107, S135, S174, S176, S185.
- 흐름/단계: T-F01-01, T-F01-02, T-F01-03, T-F01-04, T-F01-05, T-F01-06, T-F02-01, T-F02-02, T-F02-03, T-F03-01, T-F03-02, T-F04-01, T-F04-02, T-F04-03, T-F04-04, T-F04-05, T-F05-01, T-F05-02, T-F05-03, T-F05-04, T-F06-01, T-F08-01, T-F12-01, T-F16-01, T-F41-01, T-F52-07, T-F53-13, T-F54-06, T-F55-01, T-F62-03, T-F62-04.
- 미확인 담당: U-S004, U-S014, U-S021, U-S026, U-S053, U-S057, U-S061, U-S069, U-S070, U-S079, U-S086, U-S091, U-S098, U-S107, U-S135, U-S174, U-S176, U-S185, U-F01, U-F02, U-F03, U-F04, U-F05, U-F06, U-F08, U-F12, U-F16, U-F41, U-F52, U-F53, U-F54, U-F55, U-F62.
- 기존 C 계약: C01, C02, C03, C04, C05, C06, C07, C08, C09, C29, C30, C36, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-18"></a>

## 묶음 18 — 설정·시작 자산·아이콘

- 직접 대상: D10, V33. 상태: mock 보완·두 차례 자기 검토/실제 웹 부분 비교·타입/lint/전체1772 통과; 원본 자산/native 잔여.
- 선행: 2, 14.
- 구현/판정 범위: 설정상세·appIcon·S043 splash 자산/설정 차이; 자체K≠원본.
- 검증·종료 조건: 파일/설정/선택UI검사; cold start·launcher적용은21로 대기.
- 결과 문서: [FE_MEDIUM_PARITY_18_RESULT.md](../FE_MEDIUM_PARITY_18_RESULT.md).
- 화면: S043, S075, S110, S149, S173.
- 흐름/단계: T-F53-01, T-F58-02, T-F58-03, T-F59-01, T-F60-01, T-F60-02, T-F61-01, T-F62-01, T-F62-02.
- 미확인 담당: U-S043, U-S075, U-S110, U-S149, U-S173, U-F53, U-F58, U-F59, U-F60, U-F61, U-F62.
- 기존 C 계약: C01, C02, C03, C09, C36, C53, C58, C59, C60, C61, C65, C66, C67, C68, C69, C71.

<a id="batch-19"></a>

## 묶음 19 — 멤버십 UI

- 직접 대상: V31. 상태: mock 확정/수명/포커스 보완·두 자기 검토/실제 웹 부분 비교·타입/lint/전체1778통과; 원본/native 잔여.
- 선행: 2, 12, 14, 18.
- 구현/판정 범위: 보관가격·혜택·monthly/yearly·loading/success/welcome·자체모의안내.
- 검증·종료 조건: 원본상태별비교·선택/취소/실패·자격소비자; 실제결제 제외.
- 결과 문서: [FE_MEDIUM_PARITY_19_RESULT.md](../FE_MEDIUM_PARITY_19_RESULT.md).
- 화면: S059, S084, S129, S133, S159.
- 흐름/단계: T-F53-12, T-F54-01, T-F54-02, T-F54-03, T-F54-04, T-F54-05.
- 미확인 담당: U-S059, U-S084, U-S129, U-S133, U-S159, U-F53, U-F54.
- 기존 C 계약: C01, C02, C03, C09, C36, C50, C53, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-20"></a>

## 묶음 20 — 글 통계

- 직접 대상: V34. 상태: 웹 그래프/포커스·부분집계/범례 보완, 두 자기 검토·실제 웹 부분 비교·타입/lint·전체1782 통과. 원본/native 잔여 유지.
- 선행: 2, 9, 15.
- 구현/판정 범위: UTC/asOf 고정 Monthly/Lifetime·그래프·글 행.
- 검증·종료 조건: 독립11/2와0/0·날짜선택/정렬/복귀·null≠0; 실제analytics 제외.
- 결과 문서: [FE_MEDIUM_PARITY_20_RESULT.md](../FE_MEDIUM_PARITY_20_RESULT.md).
- 화면: S150, S153, S188.
- 흐름/단계: T-F63-02, T-F63-03, T-F63-04.
- 미확인 담당: U-S150, U-S153, U-S188, U-F63.
- 기존 C 계약: C01, C02, C03, C09, C36, C53, C54, C58, C59, C60, C61, C65, C66, C67, C71.

<a id="batch-21"></a>

## 묶음 21 — 실제 기기 검증

- 직접 대상: Q07. 상태: **기존 Android 에뮬레이터 검사 종료·추가 iOS 안내 검사 순회 종료**. 새 사용자 검사 결과 대기는 0개이며 같은 검사를 반복하지 않는다.
- 선행: 기존 구현/검증 기록, 2026-11-27 Android 최종 수용 및 2026-12-02 iOS 안내 검사 종료.
- 판정 범위: 기존 Android 결과와 추가 iOS 1~34번 순회 종료를 연결한다. 실제 휴대폰·전체 접근성·외부 서비스 효과의 검증 완료로 확대하지 않으며 별도 결함·세부 미확인은 보존한다.
- 종료 근거: [Android 사용자 수용](../FE_MOBILE_EXECUTION_01_RESULT.md#emulator-acceptance-20261127), [iOS 검사 종료](../FE_MOBILE_EXECUTION_01_RESULT.md#ios-user-checks-finished-20261202). Jest의 iOS preset과 실제 iOS 실행을 구분한다.
- 결과 문서: 별도 예정 파일을 새 대기로 남기지 않고 [모바일 실행 결과](../FE_MOBILE_EXECUTION_01_RESULT.md)와 [Parity22 Q07](../FE_MEDIUM_PARITY_22_RESULT.md#q07)에 연결.
- 화면: S043, S113.
- 흐름/단계: T-F53-01, T-F57-04.
- 미확인 담당: U-S043, U-S113, U-F53, U-F57.
- 기존 C 계약: C03, C41, C63, C71.

<a id="batch-22"></a>

## 묶음 22 — 전수 종료 판정

- Parity9 인계의 브라우저 차단·native 편집 배치·자산/원본 미확인과 묶음14의 간헐적인 테스트 act 경고를 [결과와 종료 조건](../FE_MEDIUM_PARITY_09_RESULT.md)에 따라 따로 확인한다.

- 직접 대상: Q10. 상태: **전수 연결·항목별 판정·인계 입력 정리 완료**.
- 근거: 기존 Parity1~20/후속 코드·검사·Android 사용자 확인과 2026-11-27 전수 감사에 2026-12-02 iOS 안내 검사 종료를 추가했다. 전수 감사를 새로 수행한 것은 아니다.
- 판정 범위: R1395/T273/U263/C72/G53·S200/F63 및 D/Q/V59 연결. FE 코드/디자인/아이콘 변경 없음.
- 종료 경계: 미지원·원본 차이/미확인·외부 미연결을 보존한 감사 종료다. 전체 원본 동일성은 미입증이며 iOS/실기기 필수 대기는 없다.
- 결과 문서: [Parity22 결과](../FE_MEDIUM_PARITY_22_RESULT.md). 다음7단계는 인계 입력만 준비했고 설계 미착수.
- 화면: 공통 기준 또는 전수/기기 검증 범위; 아래 배정표 참조.
- 흐름/단계: 대상 전체에 적용; 각 화면 추적과 JSON에서 조회.
- 미확인 담당: 각 화면 담당과 공통 경계 조율.
- 기존 C 계약: C70, C72.

## D/Q/V 전체 배정과 부분 완료 규칙

| ID | 작업 | 담당 묶음 | 종료 해석 |
| --- | --- | --- | --- |
| [D01](../FE_MEDIUM_PARITY_BACKLOG.md#d01) | 발행 본문 링크의 늦은 실패 차단 | 4 | 보완 구현 확인: DocumentReader의 문서/공급부/포커스·최신 요청 수명 보호. Parity4 및 읽기 회귀 근거; 과거 늦은 실패 재현은 수정 전 이력. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d01) |
| [D02](../FE_MEDIUM_PARITY_BACKLOG.md#d02) | 음소거의 기존/새 Digest 적용 정책과 연결 | 6 | 보완 구현 확인: 기존/새 Digest 조회에 최신 Mute/Block 정책 적용. 실제 발송/원본 캐시 정책은 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d02) |
| [D03](../FE_MEDIUM_PARITY_BACKLOG.md#d03) | 발행 글의 읽기 이력·Viewed·읽기 설정 연결 | 4 | 보완 구현 확인: 발행 글 이력·Viewed·표시 설정 연결. Q11 후속에서 Highlight·인용 응답·무음 Listen도 연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d03) |
| [D04](../FE_MEDIUM_PARITY_BACKLOG.md#d04) | 미확인 읽기 시간 0의 표시 통일 | 6, 7 | 보완 구현 확인: 읽기 시간 0을 미확인 값으로 구분해 표시. 전문이 없는 글의 실제 읽기 시간은 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d04) |
| [D05](../FE_MEDIUM_PARITY_BACKLOG.md#d05) | 일반 기사 읽기 이력의 ID 해석 누락 | 4 | 보완 구현 확인: 일반/정책/발행 기사 ID를 카탈로그에서 해석해 읽기 이력과 연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d05) |
| [D06](../FE_MEDIUM_PARITY_BACKLOG.md#d06) | 동적 mock 사용자의 관계 관리 목록 누락 | 5 | 보완 구현 확인: 동적 mock A/B 사용자 관계 관리 연결. 실제 사용자/서버 관계는 미연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d06) |
| [D07](../FE_MEDIUM_PARITY_BACKLOG.md#d07) | 발행 글이 들어간 목록의 mock 다운로드 | 8 | 보완 구현 확인: 발행 문서·사진을 포함한 목록의 메모리 다운로드 지원. 파일 다운로드/재시작 복원은 미지원. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d07) |
| [D08](../FE_MEDIUM_PARITY_BACKLOG.md#d08) | Medium Rules의 원본 기사 요소·기능 연결 | 3 | 연결 보완 확인: 정책 발췌·작성자·반응/응답·저장/공유·무음 Listen. 전문/현재 정책 미확인, 개인 본문 선택/Highlight 저장은 미지원. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d08) |
| [D09](../FE_MEDIUM_PARITY_BACKLOG.md#d09) | native 본문 안 선택·하이라이트 UX | 11 | 보완 구현 확인: 본문 내 선택 손잡이·Copy/Highlight/Respond/Share·바깥 해제. 다중 문단 picker/읽기 사진 경계 제한, Android 기본 메뉴 제거 보류. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d09) |
| [D10](../FE_MEDIUM_PARITY_BACKLOG.md#d10) | 브랜드 시작 화면과 앱 자산 차이 | 18 | 대체 자산 및 시작 UI 적용·사용자 수용으로 보정 종료. Medium 원본 시작 자산과 동일하지 않음; 실제 iOS 미실행은 필수 대기 아님. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d10) |
| [D11](../FE_MEDIUM_PARITY_BACKLOG.md#d11) | Digest·내 목록 카드의 회원용 글 표시 | 6, 7 | 보완 구현 확인: Digest·내 목록 카드의 회원용 글 표시. 실제 구독 자격/서버 paywall은 미연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d11) |
| [D12](../FE_MEDIUM_PARITY_BACKLOG.md#d12) | 발행 글 카드의 게시 경과 시간 | 15 | 보완 구현 확인: 발행 카드에 현재 발행 시각의 상대 시간 적용. 원본의 전체 시간·시차 정책은 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d12) |
| [D13](../FE_MEDIUM_PARITY_BACKLOG.md#d13) | 내 목록 상세의 상대 시간·글 개수 표시 | 7 | 보완 구현 확인: 내 목록 상대 시간·글 수 표시. 빈 상세와 Library 빈 카드를 구분; 원본 전체 시간 정책 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#d13) |
| [Q01](../FE_MEDIUM_PARITY_BACKLOG.md#q01) | 동일 비교 조건 고정 | 1 | 기준 정리 완료: 원본 ID/조건/콘텐츠/수명과 기존 비교 기록 연결. 현재 200개 FE 상태의 신규 동일 조건 캡처는 없으며 원본과 1:1 픽셀 일치 판정 아님. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q01) |
| [Q02](../FE_MEDIUM_PARITY_BACKLOG.md#q02) | 공통 서체·아이콘·자산·레이아웃 계약 보정 | 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20 | 2단계 보정·차이 정리 종료 및 Android 사용자 수용 유지. 원본 서체 0개·102 crop 자산·인용선/미수록 자산 차이 기록. 아이콘은 확정되어 잔여에서 제외. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q02) |
| [Q03](../FE_MEDIUM_PARITY_BACKLOG.md#q03) | 원본 미확인 263개 묶음의 개별 종료 판정 | 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20 | 263개 U 질문 묶음 모두 재분류·연결 완료. 남은 원본 정책 질문은 미확인 유지; 현재 mock 정책/자동 검사로 원본의 답을 확정하지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q03) |
| [Q04](../FE_MEDIUM_PARITY_BACKLOG.md#q04) | 초안 사용자 삭제의 범위 판정 | 9 | 미지원 유지: 초안 사용자 삭제 명령/버튼 없음. 발행 후 자동 초안 제거와 구분. 원본 삭제 동작 미확인, 7단계 범위 결정 입력. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q04) |
| [Q05](../FE_MEDIUM_PARITY_BACKLOG.md#q05) | 읽기 이력 삭제 후 Undo의 범위 판정 | 4 | 미지원 유지: 읽기 이력 삭제 후 Undo 없음. 확인/취소만 지원; 원본 Undo 근거 미확인. 편집기 Undo와 목록 Remove Undo는 별개. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q05) |
| [Q06](../FE_MEDIUM_PARITY_BACKLOG.md#q06) | 이미지 경계를 넘는 편집 선택 | 9 | 편집기 구현·사용자 통과: 명시적 Select across photos 모드. 일반 모드와 동일 조작은 아니며 읽기의 사진/구분선 경계 선택은 미지원. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q06) |
| [Q07](../FE_MEDIUM_PARITY_BACKLOG.md#q07) | 실제 iOS/Android 기기 검증 | 21 | 사용자 확정 Android 에뮬레이터 기준으로 종료. 실제 iOS/휴대폰 미실행 이력만 유지하고 필수 대기/반복 검사에서 제외. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q07) |
| [Q08](../FE_MEDIUM_PARITY_BACKLOG.md#q08) | 실제 외부 서비스와 mock 경계 | 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20 | 실제 구현·모의·외부 미연결 경계 기록 완료. 서버/DB/OAuth/발송/업로드/결제/TTS/영속 캐시는 미구현; 실제 OS 어댑터와 구분. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q08) |
| [Q09](../FE_MEDIUM_PARITY_BACKLOG.md#q09) | Goal53 세 중간 증거 문구의 최종 판정 | 1, 4, 9, 16 | 기존 Goal53 중간 증거 문구의 최종 판정 연결 완료. 과거 실행·현재 코드·현존하지 않는 캡처를 구분하고 오래된 증거를 새 실행으로 승격하지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q09) |
| [Q10](../FE_MEDIUM_PARITY_BACKLOG.md#q10) | 보완 구현 뒤 전수 종료 판정 | 22 | 6단계 전수 판정 작업 완료: S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 모두 연결. 미지원/차이/미확인 잔존을 포함한 감사 종료이며 전체 동일성 통과 아님. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q10) |
| [Q11](../FE_MEDIUM_PARITY_BACKLOG.md#q11) | 발행 글과 일반 기사의 읽기 기능 적용 범위 | 4, 11, 12 | 일반·발행 글의 표시 설정/이력/반응/저장·Highlight/인용 응답/무음 Listen 연결. 정책 발췌 개인 선택과 읽기 사진 경계는 미지원, 실제 음성은 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q11) |
| [Q12](../FE_MEDIUM_PARITY_BACKLOG.md#q12) | 원본에 없는 자체 추가 UI의 처리 | 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20 | 자체 UI·사용자 지정 차이 기록 완료 및 현 Android 수용. 하트/사진/도구 아이콘·Save to 목록 선 제거·모의 안내/추가 진입 유지; 원본과 동일하다고 주장하지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#q12) |
| [V01](../FE_MEDIUM_PARITY_BACKLOG.md#v01) | 홈 | 17 | 현 구현/근거 연결·Android 사용자 수용. 피드 탭·빈 Featured·알림 점·기사/작성/추천 이동이 로컬 카탈로그와 연결됨. 한계: 추천·개인화·페이지 데이터는 fixture; 원본 시점별 기사·집계·스크롤과 현재 상태의 일치는 별도 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v01) |
| [V02](../FE_MEDIUM_PARITY_BACKLOG.md#v02) | 탐색·검색 | 17 | 현 구현/근거 연결·Android 사용자 수용. Stories/People/Publications/Topics/Lists 검색과 빈 결과·유형별 목적지 연결. 한계: 검색 정렬·카테고리 계층은 자체 정책; 일부만 캡처된 Staff Pick은 안내로 처리하고 본문을 생성하지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v02) |
| [V03](../FE_MEDIUM_PARITY_BACKLOG.md#v03) | 토픽·큐레이션 미리보기 | 17 | 현 구현/근거 연결·Android 사용자 수용. 토픽 Follow/해제·관련 칩·추천 기사·curated list 이동. 한계: 토픽 집계·연관·추천은 보관 fixture/자체 정책, 실제 추천 서비스 미연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v03) |
| [V04](../FE_MEDIUM_PARITY_BACKLOG.md#v04) | 공개 목록 | 17 | 현 구현/근거 연결·Android 사용자 수용. 공개 목록 저장·반응·응답·소유자/글 이동·비공개/삭제 접근 철회. 한계: 목록/기사 저장과 반응은 서로 다른 메모리 자원; 타 계정 서버 권한·업데이트 알림 미연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v04) |
| [V05](../FE_MEDIUM_PARITY_BACKLOG.md#v05) | 알림 | 16 | 현 구현/근거 연결·Android 사용자 수용. 알림 대상 해석·읽음·Follow·닫힌/차단된 대상 오류·복귀. 한계: 알림 목록은 fixture; 녹색선의 원본 의미·실제 이벤트 전달 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v05) |
| [V06](../FE_MEDIUM_PARITY_BACKLOG.md#v06) | 발행·토픽 | 9 | 현 구현/근거 연결·Android 사용자 수용. Topics 최대 5개·취소/Save·Publication 선택·Unlisted·미리보기·모의 발행. 한계: 실제 Publication 심사/제출·공개 URL·서버 발행 없음; 유효성·멱등성은 현재 mock 계약. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v06) |
| [V07](../FE_MEDIUM_PARITY_BACKLOG.md#v07) | 편집기 서식 | 9 | 현 구현/근거 연결·Android 사용자 수용. 리치텍스트·한글 조합·서식·커서·Undo/Redo·명시적 사진 연속 선택 모드. 한계: 인용선 18dp·사진 선택 모드 여백/모드 전환 재선택 차이; 원본의 사진 경계 선택 방식은 미수록. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v07) |
| [V08](../FE_MEDIUM_PARITY_BACKLOG.md#v08) | 편집기 이미지 | 9 | 현 구현/근거 연결·Android 사용자 수용. Camera/Library 기기 선택·로컬 이미지 수명, Unsplash 형식 fixture 검색/삽입/삭제. 한계: 서버 업로드/Unsplash API 없음; 보관 이미지 7개+기존 예시 4개, 가려진 원본 2카드 미확보. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v08) |
| [V09](../FE_MEDIUM_PARITY_BACKLOG.md#v09) | 초안·작성 메뉴 | 9 | 현 구현/근거 연결·Android 사용자 수용. 자동 저장·재시도·Close·초안 목록/재개·모의 발행 후 초안 제거. 한계: 메모리 source 수명; 프로세스 재실행 복원·동기화 없음. 사용자가 기존 초안을 삭제하는 명령은 미지원(Q04). [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v09) |
| [V10](../FE_MEDIUM_PARITY_BACKLOG.md#v10) | 멘션 | 9 | 현 구현/근거 연결·Android 사용자 수용. @ 검색·동명이인 핸들·대상 ID 삽입·멘션 프로필 이동. 한계: 후보는 fixture; 실제 사용자 검색·알림 전송 없음. 멘션 삽입 중 Undo/Redo 숨김/복귀 보정. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v10) |
| [V11](../FE_MEDIUM_PARITY_BACKLOG.md#v11) | 추천 관리 | 5 | 현 구현/근거 연결·Android 사용자 수용. Suggestions/Following/Muted/Reading history·필터·동적 A/B 사용자 관리 연결. 한계: 추천 알고리즘·개인화 영속성 없음. 별도 원본 시점의 계정 상태를 한 세션 결과로 합치지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v11) |
| [V12](../FE_MEDIUM_PARITY_BACKLOG.md#v12) | 읽기 이력 | 4 | 현 구현/근거 연결·Android 사용자 수용. 일반·발행·정책 글 이력/Viewed·개별/전체 삭제·확인/취소. 한계: 이력 삭제 후 Undo는 미지원이며 원본 실행 근거도 없음(Q05); 보존 기간/기기 동기화 미정. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v12) |
| [V13](../FE_MEDIUM_PARITY_BACKLOG.md#v13) | 기사 읽기·반응 | 10 | 현 구현/근거 연결·Android 사용자 수용. 본문·반응·작성자·관련글·응답 미리보기·공유·읽기 도구 연결. 한계: 일부 기사는 전체 본문 미수록 안내만 제공. 누적 반응 모델은 유지하고 하트 모양은 사용자 확정; 서버 집계 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v13) |
| [V14](../FE_MEDIUM_PARITY_BACKLOG.md#v14) | 작성자·관계 | 5 | 현 구현/근거 연결·Android 사용자 수용. 공개 프로필·Follow/Unfollow·이메일 옵션·관계 목록. 한계: 원본 미수록 followers 명단·집계/배지 정책은 자체 범위; 실제 이메일 구독·서버 관계 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v14) |
| [V15](../FE_MEDIUM_PARITY_BACKLOG.md#v15) | 음소거·차단·신고 | 5 | 현 구현/근거 연결·Android 사용자 수용. Mute/Block/Report·해제·차단 대상 접근 제한·신고 실패/중복 보호. 한계: 앱 메모리 정책만 적용; 원본 차단 캡처의 글 잔존과 구현 접근 제한 차이, 실제 신고 접수/제재 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v15) |
| [V16](../FE_MEDIUM_PARITY_BACKLOG.md#v16) | 읽기 설정 | 4 | 현 구현/근거 연결·Android 사용자 수용. 앱 테마와 별도 reader 테마·80~200%·서체 선택·타인 강조 설정. 한계: 선택 옵션/80~200 경계는 자체 정책, 원본 실제 서체 파일 0개. 기사 확대와 OS 확대 구분. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v16) |
| [V17](../FE_MEDIUM_PARITY_BACKLOG.md#v17) | 본문 선택·하이라이트 | 11 | 현 구현/근거 연결·Android 사용자 수용. 본문 내 선택 손잡이·Copy/Highlight/Respond/Share·바깥 터치 해제·발행 글 강조. 한계: 다중 문단은 별도 picker; 읽기 사진/구분선 경계는 미지원. Android 기본 선택 메뉴 제거 보류; 정확 앵커 동일성 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v17) |
| [V18](../FE_MEDIUM_PARITY_BACKLOG.md#v18) | 오디오 플레이어 | 12 | 현 구현/근거 연결·Android 사용자 수용. 일반·정책·발행 글의 무음 Listen·미니/확장·seek·일시정지·닫기. 한계: silent-mock; 실제 TTS/음원·백그라운드/오프라인 재생 없음, 이전/다음 큐 버튼 비활성. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v18) |
| [V19](../FE_MEDIUM_PARITY_BACKLOG.md#v19) | 오디오 속도·음성 | 12 | 현 구현/근거 연결·Android 사용자 수용. 속도·WPM·음성 목록/검색·임시 선택·Done/취소, 기사 이동·추천 줄이기·음소거 확인·신고창 연결. 한계: 속도/음성 선택은 무음 mock 메타데이터; 기사 이동·추천·음소거·신고는 별도 로컬/모의 기능. 실제 발화/번역·AirPlay·재생 큐 미지원, WPM 산식은 자체 비교값. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v19) |
| [V20](../FE_MEDIUM_PARITY_BACKLOG.md#v20) | 응답·답글 | 10 | 현 구현/근거 연결·Android 사용자 수용. 응답/인용·답글·수정/삭제·정렬·숨김/닫힘·수명/권한 보호. 한계: source 메모리 저장·자체 깊이/정렬/집계; 실제 타 사용자 조회·서버 소유권 검증·알림 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v20) |
| [V21](../FE_MEDIUM_PARITY_BACKLOG.md#v21) | 정책 기사 | 3 | 현 구현/근거 연결·Android 사용자 수용. 응답→정책 기사·작성자/반응/Listen/공유·원래 화면 복귀. 한계: 보관 발췌·원본 강조 표시·공식 링크만 제공. 전문·현재 정책·실제 집계 미확인; PolicyArticle의 정적 Text에는 개인 구절 선택/Highlight 저장 경로가 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v21) |
| [V22](../FE_MEDIUM_PARITY_BACKLOG.md#v22) | 기사 저장 | 7 | 현 구현/근거 연결·Android 사용자 수용. Save to 복수 목록 선택·Done 확정·새 목록·취소/실패 복구. 한계: 사용자 결정대로 목록 사이 구분선만 제거, 헤더/Create new list 구분선 유지; 실제 서버 저장 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v22) |
| [V23](../FE_MEDIUM_PARITY_BACKLOG.md#v23) | 공유 | 13 | 현 구현/근거 연결·Android 사용자 수용. 실제 Clipboard·OS Share 호출·카드 PNG capture·사진 보관함 저장 adapter. 한계: OS 복귀 returned는 전달 완료 증거가 아님. 공유 URL은 kostolany.invalid 모의 주소이며 Friend 링크도 실제 발급하지 않음. 파일 이미지 저장과 목록 메모리 다운로드는 다름. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v23) |
| [V24](../FE_MEDIUM_PARITY_BACKLOG.md#v24) | Library·목록 카드 | 7 | 현 구현/근거 연결·Android 사용자 수용. Your/Saved lists·Digest·Highlighted·Reading history·빈/저장/다크 카드. 한계: 목록/강조/다운로드는 메모리 상태; 원본 계정·집계·콘텐츠 snapshot과 현재 사용자 데이터는 다름. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v24) |
| [V25](../FE_MEDIUM_PARITY_BACKLOG.md#v25) | 내 목록·편집 | 7 | 현 구현/근거 연결·Android 사용자 수용. 목록 생성/편집/메모·드래그/접근성 순서 이동·취소/Done·비공개·삭제·Remove/Undo. 한계: 자체 소유권/충돌/시간 정책; 기본 Reading list 삭제 제한. 실제 공유/다른 기기 정합성 미연결. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v25) |
| [V26](../FE_MEDIUM_PARITY_BACKLOG.md#v26) | 다운로드 | 8 | 현 구현/근거 연결·Android 사용자 수용. 일반+발행 문서/사진의 메모리 사본·진행/완료/취소/실패·철회·제거. 한계: 파일 Downloads 저장·디스크 영속화·실제 네트워크 단절 보장 없음. 앱 재시작 보존도 미지원. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v26) |
| [V27](../FE_MEDIUM_PARITY_BACKLOG.md#v27) | Digest | 6 | 현 구현/근거 연결·Android 사용자 수용. 최근 10호 날짜 초안/Done·기사/작성자/반응·설정 이동·Mute 필터. 한계: fixture 호/날짜·자체 필터 정책; 실제 배포/이메일 Digest 생성·전송 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v27) |
| [V28](../FE_MEDIUM_PARITY_BACKLOG.md#v28) | Digest·Push 설정 | 16 | 현 구현/근거 연결·Android 사용자 수용. Push/Email/Digest 선호·옵션 저장/복원·OS 알림 권한 adapter. 한계: OS 권한과 원격 토큰 등록/푸시 전송은 별개; 실제 메일/Push 미연결, 원본 잘린 하단 항목 미확인. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v28) |
| [V29](../FE_MEDIUM_PARITY_BACKLOG.md#v29) | 인증·로그아웃 | 14 | 현 구현/근거 연결·Android 사용자 수용. 소셜 모의 로그인 A/B·이메일/코드·오류/재전송·로그아웃/취소/계정 격리. 한계: 실제 OAuth·메일 발송/소유권 확인·Supabase 세션·프로세스 재시작 복원 없음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v29) |
| [V30](../FE_MEDIUM_PARITY_BACKLOG.md#v30) | 온보딩·시작 | 14 | 현 구현/근거 연결·Android 사용자 수용. 시작 자산/StartupBoundary·가입·관심사 최소 3개·추천 Follow·Skip/OS 권한·온보딩 재개. 한계: 시작은 대체 워드마크, 온보딩 저장은 mock; 캡처를 신규 가입 전용으로 단정하지 않음. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v30) |
| [V31](../FE_MEDIUM_PARITY_BACKLOG.md#v31) | 멤버십 | 19 | 현 구현/근거 연결·Android 사용자 수용. Member/Friend·월/연 선택·모의 확정/실패·혜택 자격·Welcome. 한계: 실제 스토어 구매/영수증/복원/갱신/해지 없음. 사용자 20번은 기간 선택/닫기이며 구매 Select 성공 증거가 아님. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v31) |
| [V32](../FE_MEDIUM_PARITY_BACKLOG.md#v32) | 내 프로필·편집 | 15 | 현 구현/근거 연결·Android 사용자 수용. 프로필 이름/bio·사진 기기 선택·대명사 최대 4개·부모 Save/Cancel·Stories/Lists/About. 한계: 사진은 로컬 URI/수명 관리, 업로드·서버 프로필 영속 저장 없음. 원본 OS 앨범과 Android picker 모습은 다름. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v32) |
| [V33](../FE_MEDIUM_PARITY_BACKLOG.md#v33) | 설정·앱 아이콘 | 18 | 현 구현/근거 연결·Android 사용자 수용. 설정 목적지·외부 링크·앱 테마·아이콘 선택과 native adapter. 한계: 계정/Facebook은 mock; 앱 아이콘 어댑터는 모듈 가용성에 따름. 현재 아이콘 모양 확정으로 수정 대상 아님. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v33) |
| [V34](../FE_MEDIUM_PARITY_BACKLOG.md#v34) | 글 통계 | 20 | 현 구현/근거 연결·Android 사용자 수용. 월간/일자 그래프·Lifetime·Latest/Views/Reads·빈/미집계·글 이동. 한계: 통계 fixture/자체 UTC 정책; 실제 이벤트 수집·분석/정산 없음, 과거 11/2와 현재 0/미집계 차이 유지. [현재 근거](../FE_MEDIUM_PARITY_22_RESULT.md#v34) |

D04는 Digest(6)와 note/기타 시간 소비자(7), D11은 Digest(6)와 내 목록(7)을 모두 확인해야 닫힌다. Q11은 적용 범위(4)·Highlight(11)·Listen(12)을 별도 판정한다. V30/S043은 온보딩(14), 자산·설정(18), 실제 cold start(21)로 나뉜다. Q02/Q12의 공통 작업(2)이 끝나도 각 화면의 남은 차이는 각 묶음과 최종22까지 추적한다.


<a id="career-reproduction-20261210"></a>

## 사용자 목적·완성 순서 재확인 — 2026-12-10

금융권·은행권·핀테크 백엔드 개발자 이직을 위해 트랜잭션·정합성·권한·동시성·실패 복구를 직접 구현·검증하고 선택 이유를 설명할 수 있는 근거를 남긴다. 이 목적은 현재 재현 범위의 축소나 계좌·송금·원장 등 새 업무의 승인이 아니다.

현재 FE·보관 Medium 재현 → 백엔드 구현/기능별 검증 → 별도 실제 FE API·Auth/Storage 연결 → 기능 간/기기 검증 → 재현 완료와 잔여 판정 → 이후 별도 결정한 UX/UI 개선·기능 추가/제거 순서다. 백엔드 API만으로 Medium 전체 재현을 완료했다고 하지 않는다. 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외는 그대로다.

Docker는 현재 로컬 격리 검증에 사용한다. 운영 Supabase와 운영 Spring 배포 방식은 별개이며 이번에 운영 배포를 확정하지 않는다. 실제 환경 설정·운영·성능·금융 업무를 수행하지 않은 검증으로 확대하지 않는다. 최신 구현 위치는 [현재 진행](#current-progress)을 따른다.
