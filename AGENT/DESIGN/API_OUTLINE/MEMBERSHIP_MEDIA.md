# 구매·구독·혜택·듣기·오프라인·공유 API 윤곽

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](../DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**콘텐츠 영역 인계 — 2026-12-04:** MED-004/005는 [오프라인 자산 조건](../DB_API_DETAIL/CONTENT_ASSETS.md#offline-sharing)의 offlineDisposition/evidenceRef와 현재 자격·완전성을 함께 검사한다. Unsplash 권리 미확인 사진을 누락한 채 전체 완료로 표시하지 않는다. SHR-001~003/SHARE-004의 현재 카드는 본문 사진을 받지 않으므로 해당 공급자 확인과 독립이다. 미디어·공유 전체 상세 DTO는 여기서 추가하지 않는다.

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 영역4 상세를 따른다. 아래 윤곽 작성 당시의 T03/T06 미정 표기는 상세에서 해결한 부분과 구분한다. MEM-001~009의 신원/복원/검증/재처리는 현재 상세로 구체화했으며 실제 판매 설정은 MM-U01이다. MED-001~005는 서버 음원·기기 저장 방식을 채택했고 실제 음성 매핑 MM-P01·오프라인 공급자 CA-P03·실기기 MM-E03은 잔여다.

<a id="api-mem-001"></a>

## API-MEM-001 — 판매 상품 매핑·혜택 조회

`GET /v1/membership/offers`

요구·기능: [REQ-MEM-001](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-001) · [REQ-MEM-002](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-002) · [REQ-MEM-003](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) · [REQ-MEM-008](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) · [REQ-MEM-012](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012)

FE 사용 지점: [membership/MembershipSheet.tsx](../../../FE/src/features/membership/MembershipSheet.tsx) · [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 구매 준비 계정. |
| 주요 입력·검증 | platform·storefront/locale 맥락·선택 tier/cycle. 지역/가격 입력은 검증 근거가 아님. |
| 성공 결과 | Member/Friend × monthly/annually 상품 매핑·판매 가능성·공급자 가격 조회 참조·혜택·offerVersion. |
| 논리 데이터·상태·함께 확정할 효과 | ProductOffer 읽기. 실제 현지화 가격은 검증된 공급자 상품 조회 결과와 매칭; 캡처 SGD/미기록 연간 가격으로 청구하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 상품 미조회/불일치면 결제 시작 불가. 선택 변경은 로컬이며 성공/환영 단계 전환 조건 보존. |
| 검색·정렬·페이지 | 작은 카탈로그, 검색/페이지 불필요. |
| 외부 의존·관련 영향·상세 설계 | E03/E04는 구매 이벤트 경계만 확인. 실제 상품·가격·구독 그룹/플랜 변경 설정은 미확인 T03, SDK 상품 조회와 역할 분담 필요. |

<a id="api-mem-002"></a>

## API-MEM-002 — 현재 구독·혜택 조회

`GET /v1/me/membership`

요구·기능: [REQ-MEM-001](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-001) · [REQ-MEM-004](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) · [REQ-MEM-009](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009) · [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011) · [REQ-MEM-012](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012) · [REQ-MEDIA-001](../FUNCTIONAL_SPEC/MEDIA.md#req-media-001) · [REQ-MEDIA-002](../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-MEDIA-004](../FUNCTIONAL_SPEC/MEDIA.md#req-media-004) · [REQ-SHARE-002](../FUNCTIONAL_SPEC/SHARING.md#req-share-002)

FE 사용 지점: [membership/MembershipProvider.tsx](../../../FE/src/features/membership/MembershipProvider.tsx) · [membership/createMembershipSession.ts](../../../FE/src/features/membership/createMembershipSession.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. guest 안내는 로컬, 타 계정 거래 조회 금지. |
| 주요 입력·검증 | 현재 계정; 재조회는 읽기이며 외부 동기화 명령과 구분. |
| 성공 결과 | tier·cycle·유효 상태/기간·확정 근거·entitlementVersion·기능별 capability·기록의 원래 requestId/confirmedAt. |
| 논리 데이터·상태·함께 확정할 효과 | VerifiedTransaction/Subscription에서 자격 도출, pending을 paid로 표시하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. UI 캐시 tier만으로 승인 금지. 갱신 확인 지연/실패를 Free 확정으로 오인하지 않음; 계정 전환 격리. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 현재 플랜 비활성·Friend→Member 직접 선택 제한 유지. 자격 재확인 주기/효력은 T03. |

<a id="api-mem-003"></a>

## API-MEM-003 — 구매 시도 준비

`POST /v1/me/purchase-operations`

요구·기능: [REQ-MEM-003](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) · [REQ-MEM-004](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) · [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008)

FE 사용 지점: [membership/createMembershipSession.ts](../../../FE/src/features/membership/createMembershipSession.ts) · [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인, 실제 선택 가능한 상품/현재 구독 변경 조건 검사. |
| 주요 입력·검증 | operationId·tier·cycle·platform·providerProductId·offerVersion. 표시 amount는 신뢰 입력 아님. |
| 성공 결과 | purchaseOperationId·고정 구매 대상·공급자 계정 연결 참조·진행 상태. |
| 논리 데이터·상태·함께 확정할 효과 | PurchaseOperation 생성, 청구/유료 자격 확정 아님. 동일 키·다른 상품 충돌. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 결과 불명은 기존 시도 조회, 확인 없이 새 구매창을 반복 시작하지 않음. 닫기/주기 변경은 UI 수명만 종료. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 실제 구매창은 StoreKit/Play Billing SDK. 변경 효력/가격 조정/동시 구매 허용 및 계정 binding T03 미확정. |

<a id="api-mem-004"></a>

## API-MEM-004 — 공급자 구매 증거 검증·확정

`POST /v1/me/purchase-operations/{purchaseOperationId}/verification`

요구·기능: [REQ-MEM-003](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) · [REQ-MEM-004](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) · [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010)

FE 사용 지점: [membership/createMembershipSession.ts](../../../FE/src/features/membership/createMembershipSession.ts) · [membership/createMockMembershipSource.ts](../../../FE/src/features/membership/createMockMembershipSource.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 구매 시도 소유자. provider transaction의 실제 계정 연결 재검증. |
| 주요 입력·검증 | 거래 식별·서명된 증거/구매 token 등 공급자별 입력·operationId. 계정/상품/주기/환경·확정 시각 대조; raw proof 로그 금지. |
| 성공 결과 | verified/pending/rejected/확인 필요·검증 거래 ID·원래 확정 requestId·이번 attempt ID·confirmedAt·최신 구독 version. |
| 논리 데이터·상태·함께 확정할 효과 | 검증 거래와 구독/자격 및 명령 결과를 함께 확정. 여러 operation이 같은 거래 결과를 참조 가능. tier/cycle 동일만으로 거래 dedup 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 같은 거래 중복 자격/청구 없음, 다른 계정 거부. 외부 승인 후 DB 실패는 재검증/재처리, 거래 취소로 거짓 보고 금지. 역순 결과로 최신 구독 퇴행 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 공급자 검증은 DB transaction 밖, 확정 적용만 application 경계. acknowledge/finish 필요한 플랫폼 절차·재처리 T03. E04 확인, Apple 증거 필드/검증 구현 미확인. |

<a id="api-mem-005"></a>

## API-MEM-005 — 구매 시도 결과 조회

`GET /v1/me/purchase-operations/{purchaseOperationId}`

요구·기능: [REQ-MEM-004](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010)

FE 사용 지점: [membership/createMembershipSession.ts](../../../FE/src/features/membership/createMembershipSession.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 시도 소유자. |
| 주요 입력·검증 | purchaseOperationId. |
| 성공 결과 | 시도 상태·최초/연결 확정 결과·현재 자격 version·재확인 필요 여부. |
| 논리 데이터·상태·함께 확정할 효과 | PurchaseOperation/VerifiedTransaction 읽기. 화면 success는 응답과 확정 기록을 대조한 뒤. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 닫힌 시트에는 성공 안내 없음. 과거 성공 결과와 지금 만료된 현재 자격을 동시에 표현, 과거 결과로 현재 자격 복구 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | provider 확인 지연은 내부 INT-02; GET마다 외부 청구/새 검증 명령 자동 발행 없음. |

<a id="api-mem-006"></a>

## API-MEM-006 — 구매 복원·공급자 재동기화 요청

`POST /v1/me/membership-reconciliations`

요구·기능: [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011) · [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007)

FE 사용 지점: [membership/MembershipProvider.tsx](../../../FE/src/features/membership/MembershipProvider.tsx) · [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인·복원 증거 소유권 검사. |
| 주요 입력·검증 | operationId·platform·SDK 복원 거래 식별/검증 증거. 일반 재로그인 조회와 사용자 복원 명령 구분. |
| 성공 결과 | reconciliationId·진행/검증 결과·현재 자격. |
| 논리 데이터·상태·함께 확정할 효과 | 기존 거래를 재검증하고 같은 계정 구독에 연결, 새 청구 없음. 다른 계정으로 자동 이전 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 부분 검증 결과와 완료 구분, 네트워크 실패 Retry·같은 거래 재복원 안전. 새 복원 UI는 여기서 설계하지 않음. |
| 검색·정렬·페이지 | 거래 집합 크기/분할 T03. |
| 외부 의존·관련 영향·상세 설계 | 스토어별 restore UI/동기화 호출·계정 소유 근거 미확인 T03. |

<a id="api-mem-007"></a>

## API-MEM-007 — 복원·동기화 결과 조회

`GET /v1/me/membership-reconciliations/{reconciliationId}`

요구·기능: [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011)

FE 사용 지점: [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 복원 요청자 본인. |
| 주요 입력·검증 | reconciliationId. |
| 성공 결과 | 진행/실패/완료·검증 결과 요약·현재 entitlementVersion. |
| 논리 데이터·상태·함께 확정할 효과 | 동기화 결과 읽기. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. pending을 복원 완료로 표시하지 않음; 일부 공급자 실패는 숨기지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 재처리/보존 T03/T08. 과거 작업 완료는 현재 자격 유효 보장 아님. |

<a id="api-mem-008"></a>

## API-MEM-008 — Apple 구독 서버 이벤트 수신

`POST /v1/provider-events/apple/subscriptions`

요구·기능: [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011)

FE 사용 지점: [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공급자 인증/서명·환경 검증; 앱 Bearer 사용자 인증 경로 아님. |
| 주요 입력·검증 | Apple 이벤트 원문과 이벤트/거래 식별·검증 가능한 서명. 상세 payload는 공식 계약 후 확정. |
| 성공 결과 | 안전하게 수신/중복 확인한 acknowledgement. 앱 자격 완료 응답과 구분. |
| 논리 데이터·상태·함께 확정할 효과 | ProviderEvent 저장/중복 판정→거래 상태 검증→INT-02 적용. notification id와 transaction id 구분. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-X. 공급자 재전송 안전, 역순/누락은 현재 거래 상태로 수렴. 파싱/인증 실패와 일시 처리 실패 구분. |
| 검색·정렬·페이지 | 해당 없음. |
| 외부 의존·관련 영향·상세 설계 | E03: 서버 URL·sandbox/production·V2 존재 확인. 실제 서명/JWS·재전송 응답·상태별 필드는 T03 추가 확인. FE 직접 호출 없음: 이 파일은 자격 소비 타입 근거이고 공급자→서버 수신 후보다. |

<a id="api-mem-009"></a>

## API-MEM-009 — Google 구독 변경 알림 수신

`POST /v1/provider-events/google/subscriptions`

요구·기능: [REQ-MEM-007](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) · [REQ-MEM-010](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011)

FE 사용 지점: [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / membership](../DATA_MODEL.md#membership) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 검증된 Pub/Sub 전송/프로젝트/앱 맥락. 앱 사용자 token 아님. |
| 주요 입력·검증 | messageId·RTDN 원문/구매 식별. 실제 인증/decoder는 T03. |
| 성공 결과 | durable 수신 acknowledgement, 중복도 안전하게 응답. |
| 논리 데이터·상태·함께 확정할 효과 | ProviderEvent→Developer API로 현재 구매 상태 검증→INT-02. RTDN만으로 전체 자격을 결정하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-X. 전달 ID dedup와 거래 ID dedup 별개, 누락/순서 역전 재조회로 복구. |
| 검색·정렬·페이지 | 해당 없음. |
| 외부 의존·관련 영향·상세 설계 | E04 공식 RTDN/보안 문서 확인. 실제 Pub/Sub 인증/ack·개별 API 버전/플랜 변경/환불 매핑은 미확인 T03. FE 직접 호출 없음: 이 파일은 자격 소비 타입 근거이고 공급자→서버 수신 후보다. |

<a id="api-med-001"></a>

## API-MED-001 — 제공 음성 후보 조회

`GET /v1/audio/voices`

요구·기능: [REQ-MEDIA-001](../FUNCTIONAL_SPEC/MEDIA.md#req-media-001)

FE 사용 지점: [listening/listeningOptions.ts](../../../FE/src/features/listening/listeningOptions.ts) · [listening/ListeningOptionSheet.tsx](../../../FE/src/features/listening/ListeningOptionSheet.tsx)

논리 관계: [DATA_MODEL / media](../DATA_MODEL.md#media) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·듣기 가능 Member/Friend. 현재 논리 모델의 서버 음원 선택에 따른 카탈로그 조회. native 전용 엔진은 이전 대안이다. |
| 주요 입력·검증 | q ≤100 UTF-16; NFC/trim/lowercase 부분 일치 name/section/country, 빈값 전체. |
| 성공 결과 | 실제로 사용 가능한 voiceId·표시명·섹션·국가·기본 대응. |
| 논리 데이터·상태·함께 확정할 효과 | AudioResource 공급 엔진 카탈로그 query. mock Emma가 실제 공급자 ID라고 가정하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 실패 재검색, 0건 표시; 옵션 제출 중 검색 중지/취소는 UI. |
| 검색·정렬·페이지 | 후보 검색 필요, 규모에 따른 페이지 T06. |
| 외부 의존·관련 영향·상세 설계 | 서버 음원 방식을 적용하되 실제 공급자의 15음성 매핑/긴 본문 합성 MM-P01과 실기기 검증은 미완료 E05/T06. 속도0.5~4 step0.5는 현재 FE 옵션; 공급자 지원 대조 필요. |

<a id="api-med-002"></a>

## API-MED-002 — 재생 자료 준비

`POST /v1/me/audio-preparations`

요구·기능: [REQ-MEDIA-001](../FUNCTIONAL_SPEC/MEDIA.md#req-media-001) · [REQ-MEM-009](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009)

FE 사용 지점: [listening/createListeningStore.ts](../../../FE/src/features/listening/createListeningStore.ts) · [listening/types.ts](../../../FE/src/features/listening/types.ts)

논리 관계: [DATA_MODEL / media](../DATA_MODEL.md#media) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 계정·Story 접근·Member/Friend 검사. |
| 주요 입력·검증 | storyId·contentVersion·voiceId·operationId. 플레이어 위치/속도는 서버 원문 쓰기 아님. |
| 성공 결과 | preparationId·ready/pending/error·duration·음원/스트림 참조·허용 자격 근거. |
| 논리 데이터·상태·함께 확정할 효과 | 채택한 서버 음원 방식의 AudioResource 준비. 같은 자료 재사용도 요청자 자격 재검사. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 같은 글 loading 중 중복 준비 방지, 다른 글/계정으로 바뀐 응답 무시. 준비 완료 전 성공 재생 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 영역4에서 서버 준비/음원 AUD-01/02 채택. 온디바이스 TTS는 비교한 미채택 대안. 실제15음성·긴 본문 공급자 매핑 MM-P01, fake timer는 실제 재생 근거 아님. |

<a id="api-med-003"></a>

## API-MED-003 — 재생 자료 준비 결과 조회

`GET /v1/me/audio-preparations/{preparationId}`

요구·기능: [REQ-MEDIA-001](../FUNCTIONAL_SPEC/MEDIA.md#req-media-001)

FE 사용 지점: [listening/createListeningStore.ts](../../../FE/src/features/listening/createListeningStore.ts)

논리 관계: [DATA_MODEL / media](../DATA_MODEL.md#media) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 준비 요청자·현재 접근/자격. |
| 주요 입력·검증 | preparationId. |
| 성공 결과 | pending/ready/failed·자료 version·재생 접근 정보. |
| 논리 데이터·상태·함께 확정할 효과 | 준비 결과 읽기, playback 위치 저장 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 자격 상실 시 준비된 URL을 무조건 재발급하지 않음. close는 로컬 재생 종료; 외부 생성 작업 취소 보장은 별도 T06. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | seek/10초뒤로/30초앞으로/pause/background 수동 재개는 N05. 채택한 서버 음원 준비의 pending/실패/ready 복구 조회다. 실제 공급자·재생 검증은 T06/MM-P01 잔여이며 비동기 결과를 FE 무음 mock 성공으로 입증하지 않는다. |

<a id="api-med-004"></a>

## API-MED-004 — 오프라인용 현재 목록 스냅샷 조회

`GET /v1/me/lists/{listId}/download-manifest`

요구·기능: [REQ-MEDIA-002](../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-MEM-009](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009)

FE 사용 지점: [downloads/createDownloadStore.ts](../../../FE/src/features/downloads/createDownloadStore.ts) · [downloads/types.ts](../../../FE/src/features/downloads/types.ts)

논리 관계: [DATA_MODEL / media](../DATA_MODEL.md#media) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 확정된 비어있지 않은 목록·Member/Friend, pending 목록 변경 중 시작 금지. |
| 주요 입력·검증 | listId·knownListVersion 선택. |
| 성공 결과 | 전체 항목 ID/순서·글/표현/이미지 version·현재 자격/목록 접근 검증 정보·snapshotId. |
| 논리 데이터·상태·함께 확정할 효과 | 서버 원본 snapshot을 반환, 기기 DownloadManifest/job 자체를 서버 행으로 만들지 않음. 타인 SavedList/Publication 다운로드 추가 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 구성 변경은 outdated·새 snapshot, Retry는 같은 version 부분 사본만 재사용. 페이지 도중 snapshot 섞지 않음. |
| 검색·정렬·페이지 | 전 항목 메타데이터 필요, 대규모 분할해도 동일 snapshot 보장 T06. |
| 외부 의존·관련 영향·상세 설계 | 기기 영속 저장/오프라인 권한 자료 수명·재검증 T06. 임의 유예 일수나 무기한 허용 미확정. |

<a id="api-med-005"></a>

## API-MED-005 — 오프라인 글 자료 획득

`GET /v1/me/lists/{listId}/download-stories/{storyId}`

요구·기능: [REQ-MEDIA-002](../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [downloads/createDownloadStore.ts](../../../FE/src/features/downloads/createDownloadStore.ts) · [downloads/types.ts](../../../FE/src/features/downloads/types.ts)

논리 관계: [DATA_MODEL / media](../DATA_MODEL.md#media) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 목록의 현재 구성원·Story 접근·Member/Friend. |
| 주요 입력·검증 | snapshotId·story/content/asset version. |
| 성공 결과 | 해당 버전 본문·이미지 참조·완전성 검증 자료·현재 권한 근거. |
| 논리 데이터·상태·함께 확정할 효과 | 원문 읽기; 받은 수만으로 전체 완료 판정하지 않음. 목록 변경/권한 상실 시 정합성 재조정. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 파일 실패는 누락분 Retry, 실제 저장/검증 후에만 기기 complete. 취소 job 늦은 결과 폐기. |
| 검색·정렬·페이지 | 단건/파일 분할, 전체 목록은 MED-004. |
| 외부 의존·관련 영향·상세 설계 | 캐시 remove·cancel은 기기 명령(N05), 자격 상실 후 자기 사본 제거 허용. Asset 접근 AST-004와 공동 검증. |

<a id="api-shr-001"></a>

## API-SHR-001 — 검증된 일반 공유 주소 조회

`POST /v1/share-addresses/query`

요구·기능: [REQ-SHARE-001](../FUNCTIONAL_SPEC/SHARING.md#req-share-001) · [REQ-SHARE-003](../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-SHARE-004](../FUNCTIONAL_SPEC/SHARING.md#req-share-004) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004)

FE 사용 지점: [sharing/ShareSheet.tsx](../../../FE/src/features/sharing/ShareSheet.tsx) · [sharing/types.ts](../../../FE/src/features/sharing/types.ts)

논리 관계: [DATA_MODEL / sharing](../DATA_MODEL.md#sharing) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 읽기 가능한 허용 공유 대상. private 목록/Draft는 소유자도 공유 불가. |
| 주요 입력·검증 | typed target·선택 quote(version/start/end/text) 원문 일치. written/article은 같은 Story로 매핑. 서로게이트 경계·본문 평문 투영 규칙을 LIB-017과 동일 적용. |
| 성공 결과 | canonical URL·제목/텍스트·종류·현재 공유 가능성·카드용 공개 metadata. |
| 논리 데이터·상태·함께 확정할 효과 | ShareAddress/QuoteShareValue 읽기 전용. 구절이 request body에 있어 POST query 초안; 매 공유마다 영속 행 생성 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 대상/자격 변경 재검사. OS 공유·Copy 취소/실패는 서버 상태 변경 없음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 실제 도메인/딥링크 T07/T09; kostolany.invalid는 운영 주소 아님. 일반 URL 로컬 생성이면 기존 대상 조회로 대체 가능. |

<a id="api-shr-002"></a>

## API-SHR-002 — Friend Link 발급

`POST /v1/stories/{storyId}/friend-links`

요구·기능: [REQ-SHARE-002](../FUNCTIONAL_SPEC/SHARING.md#req-share-002) · [REQ-SHARE-003](../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-MEM-009](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009)

FE 사용 지점: [sharing/ShareSheet.tsx](../../../FE/src/features/sharing/ShareSheet.tsx) · [membership/types.ts](../../../FE/src/features/membership/types.ts)

논리 관계: [DATA_MODEL / sharing](../DATA_MODEL.md#sharing) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·memberOnly 글·작성자 본인 또는 Friend·현재 Story 접근. 공개 글은 일반 링크. |
| 주요 입력·검증 | storyId·operationId·현재 자격 검증 맥락. |
| 성공 결과 | 실제 검증 가능한 link/grant와 대상 ID·발급 결과. 비밀 token 로그 제외. |
| 논리 데이터·상태·함께 확정할 효과 | FriendLinkGrant 발급과 권한 근거 연결. 회원 작성자 예외를 전체 Free 혜택으로 확대하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 발급 응답 유실 동일 명령 조회/재전송, Copy 실패는 이미 발급한 URL 복사만 재시도. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T07: DB/서명 방식·도메인·수신 검증. 만료 기간/회수 화면/구독 종료 후 기발급 정책을 임의로 확정하지 않음. |

<a id="api-shr-003"></a>

## API-SHR-003 — 공유 링크 해석·접근 검증

`POST /v1/share-links/resolve`

요구·기능: [REQ-SHARE-001](../FUNCTIONAL_SPEC/SHARING.md#req-share-001) · [REQ-SHARE-002](../FUNCTIONAL_SPEC/SHARING.md#req-share-002) · [REQ-SHARE-003](../FUNCTIONAL_SPEC/SHARING.md#req-share-003)

FE 사용 지점: [sharing/types.ts](../../../FE/src/features/sharing/types.ts) · [sharing/ShareSheet.tsx](../../../FE/src/features/sharing/ShareSheet.tsx)

논리 관계: [DATA_MODEL / sharing](../DATA_MODEL.md#sharing) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 게스트/로그인 수신자, 대상의 현재 공개·차단·grant 검사. |
| 주요 입력·검증 | 허용 도메인의 canonical target/검증 token/선택 범위. 임의 외부 URL fetch·redirect 금지. |
| 성공 결과 | 정규 목적지 typed ID·검증된 읽기 맥락 또는 접근 불가. 본문은 CNT/LIB/DIS 공통 조회. |
| 논리 데이터·상태·함께 확정할 효과 | ShareAddress/FriendLinkGrant 검증, 발급자의 전체 계정 권한을 수신자에게 넘기지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. preview=friend를 증거로 수락 금지. 같은 링크 재해석 부작용 없음; private/삭제/차단 재검사. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T07 앱 Universal/App Link·브라우저 fallback 설정 필요. resolve/본문 사이 권한 변경도 본문 요청에서 재검사; 실제 외부 열림 미검증. |
