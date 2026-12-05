# 기능 명세서 — 현재 FE·Medium 전체 재현

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-05 · 대조 HEAD: `24cd7c2` · 상태: 작성 80/80 · 문서 검토 80/80(기존 계약 유지 78·통계 보완 2). 최신 판정은 [12월 5일 검토](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#review-20261205)를 따른다.

후속 설계: [데이터 관계 초안](DATA_MODEL.md) · [관계 작성·검토 체크리스트](../../TODO/DATA_MODEL_CHECKLIST.md) · [전체 API 윤곽](API_OUTLINE.md) · [API 작성·검토](../../TODO/API_OUTLINE_CHECKLIST.md). 기존 기능 계약과 검토 근거를 입력으로 사용하며 논리 관계 작성과 DB·API 상세 설계 완료를 구분한다.

후속 상세 설계 첫 작업: [공통 기준·전체 테이블 구성](DB_API_FOUNDATION.md) · [작성·검토](../../TODO/DB_API_FOUNDATION_CHECKLIST.md). 기존 기능 계약은 유지하고 전체 상세 설계 완료와 구분한다.

[요구사항 정의서](REQUIREMENTS.md)의 기능 71개와 품질 9개를 구체화한다. [체크리스트](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md)에서 요구 ID별 작성·검토를 관리한다. 전체 기능 명세와 검토를 마친 뒤 DB·API 설계로 진행하며 이번 문서는 테이블·endpoint·외부 공급자 설정을 확정하지 않는다.

<a id="reading-guide"></a>

## 읽는 방법과 기준

- 각 기능의 진입/권한, 입력/검증, 처리/성공 상태, 실패/취소/복귀/재시도, 소유·저장·삭제/다른 기능 영향, 수용 기준을 함께 읽는다. 공통 상태와 검증 조건은 [COMMON](FUNCTIONAL_SPEC/COMMON.md)을 적용한다.
- 현재 FE와 보관 medium을 우선하고, 두 자료에 없는 내용은 Medium 공식 문서를 직접 확인해 보완한다. 공식 자료의 출처·확인일·플랫폼·차이·한계를 남기며 최신 공식 동작으로 로컬 동작을 덮어쓰거나 기능을 늘리지 않는다. 최신 사용자 결정에 따라 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외를 적용한다.
- [1단계 2026-12-05 재검토](../../TODO/REQUIREMENTS_01_RESULT.md#handoff-20261205)를 입력으로 사용한다. View 5초 이상·Read 30초 이상과 공개된 사용자/일 단위 중복 제거 의미는 [통계 명세](FUNCTIONAL_SPEC/SETTINGS_STATS.md#stats-definition-boundary)에 반영한다. 수집·식별·시간 누적·집계 완료·자료 수명까지 확정됐다는 뜻은 아니다.
- **현재 FE 계약:** 코드에 존재하는 화면·명령·모의 source의 동작이다. **실제 연동 목표:** 영속 저장·공급자 결과처럼 앞으로 구현할 조건이다. **기술 인계:** 상세 계약에서 정할 사항이다. 원본의 안내 문구만 있는 혜택과 기존 미지원은 별도 경계로 유지한다.
- 실제 인증·구독·결제·발송·음성·공개 URL·영속 오프라인은 이 문서의 작성/검토만으로 구현 완료가 되지 않는다. 수용 기준은 후속 구현에서 확인할 기대 결과다.
- 원본 63개 흐름은 보관된 ANALYSIS의 상태·업무 규칙·미수록 경계를 대조한다. 이번에 Gummble 재조회나 원본 이미지 전수 재관찰, 앱 실행을 했다는 뜻이 아니다.
- 요구사항 정의서 5절에서 이어진 [DB·API/외부 연동 확인 항목](FUNCTIONAL_SPEC/COMMON.md#design-handoff)은 기존 요구 출처와 연결한다. T01~T09는 구현 정보의 분류이며 새 기능이나 지금 답해야 할 정책 질문 목록이 아니다. 현재 FE로 확인되는 동작은 각 기능 본문에서 정의한다.
- 현재 범위 밖인 발행 글 수정/삭제·초안 직접 삭제·읽기 기록 Undo·Publication 운영·신규 paywall·무료화·AI 생성·새 문의/탈퇴 정책은 추가하지 않는다. 알려진 지원 경계는 [요구사항 범위](REQUIREMENTS.md#req-editor)와 제품 결정을 따른다.

## 기능 영역

| 명세 | 포함 요구 | 내용 |
| --- | --- | --- |
| [인증·온보딩](FUNCTIONAL_SPEC/AUTH_ONBOARDING.md) | REQ-AUTH-001~006 | 로그인 수단·이메일·세션·관심사·알림 선택 |
| [멤버십](FUNCTIONAL_SPEC/MEMBERSHIP.md) | REQ-MEM-001~012 | 상품 선택·구매·확정·중복·복원·혜택 |
| [탐색](FUNCTIONAL_SPEC/DISCOVERY.md) | REQ-DISC-001~005 | 홈·검색·토픽·추천 조정·글 숨김 |
| [읽기](FUNCTIONAL_SPEC/READING.md) | REQ-READ-001~005 | 본문·수준·하이라이트·구절·읽기 기록 |
| [작성](FUNCTIONAL_SPEC/WRITING.md) | REQ-WRITE-001~007 | 문서·서식·사진·초안·발행 |
| [목록](FUNCTIONAL_SPEC/LIBRARY.md) | REQ-LIST-001~006 | 저장·목록·메모·순서·공개·Undo |
| [소통](FUNCTIONAL_SPEC/SOCIAL.md) | REQ-SOC-001~009 | 프로필·관계·박수·댓글·토론·신고 |
| [공유](FUNCTIONAL_SPEC/SHARING.md) | REQ-SHARE-001~004 | 링크·Friend Link·접근·이미지 |
| [알림·Digest](FUNCTIONAL_SPEC/NOTIFICATIONS.md) | REQ-NOTI-001~004 | 알림 이동·읽음·수신 선호·발행분 |
| [미디어](FUNCTIONAL_SPEC/MEDIA.md) | REQ-MEDIA-001~004 | 듣기·목록 다운로드·오프라인·아이콘 |
| [설정·통계](FUNCTIONAL_SPEC/SETTINGS_STATS.md) | REQ-SET-001~004, REQ-STATS-001~002 | 표시·계정·OS/외부 이동·집계 |
| [기존 Web](FUNCTIONAL_SPEC/WEB.md) | REQ-WEB-001~003 | 여섯 페이지·언어/테마·문의 안내 |
| [공통 계약](FUNCTIONAL_SPEC/COMMON.md) | NFR-001~009 | 상태·소유권·정합성·품질·기술 인계 |
| [대조 색인](FUNCTIONAL_SPEC/TRACEABILITY.md) | F01~F63·FE 27개 영역·C01~C72 | 원본/구현과 상세 명세의 연결 |

<a id="review-status"></a>

## 검토 상태와 변경 관리

최신 판정은 [2026-12-05 전체 재검토](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#review-20261205)에 기록한다. 기능 71개·품질 9개를 모두 다시 열어 FE 코드·테스트의 기대값·보관 원본과 양방향 대조하고 수정 후 별도 검토했다. [12월 3일 반복 검토](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#repeat-review-20261203)와 [이전 재검토](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#recheck-20261203)는 당시 이력으로 보존한다. 수정하지 않은 하위 문서의 기준일/HEAD도 당시 본문 작성 정보이며 최신 검토 여부는 체크리스트의 각 요구 ID에서 확인한다.

이번 범위는 2단계 기능 명세와 검토 기록이다. 다음 작업은 **3단계 데이터 관계 초안 재검토**이며, 1단계·3~5단계의 영향은 체크리스트에만 인계한다. 기존 상세 설계의 완료/조건부 상태, 전체 DDL·최종 OpenAPI, 실제 연동 완료를 이번 검토로 갱신하지 않는다.

진행·발견 사항·실제 검증 결과는 [체크리스트의 최신 검토 기록](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#review-20261205)을 기준으로 한다. 검토 체크는 실제 대조 후 갱신하며, 체크 자체로 실행 테스트를 대체하지 않는다. [지속 검증 규칙](../SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification)에 따라 누락이 발견되면 같은 요구 ID의 명세와 체크리스트를 함께 수정하고 영향받은 검토를 다시 연다.
