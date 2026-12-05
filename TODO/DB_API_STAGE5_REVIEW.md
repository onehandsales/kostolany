# 서비스 5단계 전체 재검토 — 2026-12-05

**최신 실행 후속:** [fd77045 통합 DDL 실제 검증](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md). 일반 PG 17.12에서 검증 범위를 실행하고 NULL 우회2건을 보완했다. 전체 영역 재실사와 구분하며 기존 조건부9행/6사안은 유지한다.

**최신 후속:** [6사안 보완·별도 재검토](#six-conditions-20261205)에서 기술 잔여를 좁혔다. 앞부분의 70테이블 및 기술 미작성 설명은 직전 b22653b 전체 검토 시점의 기록이며, 현재 통합은73테이블·831컬럼이다.

기준 커밋: `b22653bdbfa078a5a153f3e185a148a6ff14674b`. 시작 Git 상태는 clean이었다. 공통 기준·영역1~5·통합 DDL/OpenAPI·추적표와 체크리스트를 대상으로 했다. FE·보관 medium을 우선하고 로컬 공백에만 공식 자료를 사용했다. 멤버십·구독·결제·혜택 유지, Facebook/P01 제외와 기존 미지원 범위를 변경하지 않았다.

**판정: 서비스5의 문서·통합 계약을 재대조하고 아래 결함을 보완했다. 작성135/135·문서 계약 검토126/135·조건부9행/6사안은 유지한다. 서비스5 전체 종료나 실제 실행 성공 판정은 아니다.** 이전의 완료 표시를 정답 근거로 사용하지 않았다. 3·4단계의78/80을 서비스5의 최종 계약 확정 수로 옮기지 않는다.

[상세 체크리스트](DB_API_DETAIL_CHECKLIST.md#stage5-full-review-20261205) · [통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md) · [전체 검토 목록](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-inventory.json) · [검증 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-result.json)

## 검토 입력과 직접 근거

최신 REQUIREMENTS·FUNCTIONAL_SPEC 전체·DATA_MODEL·API_OUTLINE 및1~4단계의2026-12-05 결과를 입력으로 삼고, 기능 명세의 F01~F63·FE27영역 연결을 통해 실제 타입·검증 함수·source/store·실패/취소/계정 전환 테스트 코드를 대조했다. 보관 분석의 화면 관찰과 설계 가정을 구분했다. COMMON의 API/품질/엔지니어링, BACKEND의 transaction/외부 효과, DB의 Supabase 관리 경계·제약·주석 규칙을 적용했다.

| 기능 묶음 | 직접 확인한 근거와 검토 경계 |
| --- | --- |
| AUTH001~006 | auth types·emailAuthSource/createAuthStore·테스트, onboardingSource/OnboardingScreen·테스트, F52~54/61. Auth↔AppUser, 신규/기존, same-step·관심사 부분 성공, 알림 선택≠OS 권한, 로그아웃/늦은 결과 |
| SOC001·SET001/002·READ002 | profile types/profileValidation/pronouns·테스트, settings displayTypes/reading store·테스트, F24/55~59/62. 50/160 코드 포인트·최대4 대명사·부모Save·5필드 설정·임시 수준·사진 참조 |
| WRITE001~007·READ001 | editorModel/publishing/draftSource·draftSession/publishing/publishedSelection 테스트, article types/설명 수준 테스트, F07~11/16. UTF-16 본문·사진·멘션, 저장 버전과 문서 버전, 원자 발행·초안 종결·Unlisted |
| DISC001~005 | feed/search mock source·catalogSearch/useFeed/useSearch 테스트, topics·recommendations, F01~05/12~13. 종류별 ID·검색 정규화·현재 필터·고정 배치와 관련 토픽 방향·페이지/빈 결과 |
| LIST001~006 | listTypes/createMockUserListSource/createUserListStore, public-lists types/store·테스트, F37/41~42/45~51. Save to 부분 확정·기본 목록 보호·공개 epoch·저장 관계·Remove/Undo·메모/순서·원문 보존 |
| READ003~005 | highlights types/mock source·PassageReader 테스트, reading-history source/store·삭제 테스트, F14~15/25/29. 구절 버전/범위·현재 접근, 기록≠통계, 개별/전체 삭제 경계·삭제 후 새 방문 |
| SOC002~004/007 | community/moderation/reactions types·source, F17~23/38. Follow≠email≠Mute/Block, 개인 관계 소유, 박수0~50, 신고 접수+선택 차단과 제재 결과 구별 |
| SOC005/006/008/009 | responses types/responseVisibility/mock source·ResponseModeration/responseComparison 테스트, F30~36. 직접 부모/조상·삭제 자리·자식 보존·토론 상태·작성자/소유자·반응 구분 |
| SHARE001~004 | sharing types/adapters·테스트, F39~40. private 공유 금지·현재 권한·Friend 자격·카드 사진/본문 구분·OS returned≠전달 성공 |
| MEM001~012 | membership types/createMockMembershipSource/createMembershipSession 테스트, F54. 선택·구매 요청·검증 거래·현재 혜택·역순/유실을 구분. mock 가격·확정 시각은 실제 결제 증거가 아님 |
| MEDIA001~004 | listeningOptions/store·테스트, downloads types/store/publishedDownload 테스트, app-icon types, F26~28/48/60. 15음성·속도·실제 합성 차이, 모든 파일/사본·계정·철회·설치 아이콘 |
| NOTI001~004 | notifications types/store·테스트, digest types/store/패널 테스트, F06/43~44/59. 17필드·필드별 확정·읽음≠도착·기기 generation·최근10호≠보존 기간 |
| STATS001/002 | story-stats types/statsValidation·테스트와 F63. 작성자 범위·UTC·0/null·정렬·전체 Lifetime 범위·firstPublishedAt와 페이지 일관성, 5초/30초 정의와 실측 잔여 |
| SET003/004·WEB001~003 | settingsDestinations, Web contact/createMailto·정책/테마/언어 경계. 안내·OS 이동·문의 초안/메일 전달에 서버 endpoint/SupportTicket/탈퇴 업무를 추가하지 않음 |
| NFR001~009 | 위 전 영역의 인증/소유·임시/확정·중복/유실·복귀·본문/파일·플랫폼·관측·성능/복구·증거 분리. DB/application/기기/공급자 책임과 미실행 시나리오를 대조 |

F 번호의 정확한 경로와 개별 요구의 연결은 기존 [기능 대조 색인](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md)을 사용한다. 위 묶음은 독립 요구를 새로 만드는 분류가 아니다. 이미지200장을 다시 모두 시각 검사한 작업이나 Medium 계정을 실행한 작업은 아니다. 이번 판단은 코드·테스트 소스와 보관 분석의 관찰 범위이며 미수록 동작은 채우지 않았다.

## 발견·보완과 별도 재검토

| ID | 수정 전 → 수정 후 | 근거·이유·영향·재검토 |
| --- | --- | --- |
| S5-R01 | DELETE6개가 operationId/CAS/generation을 JSON body에 의존 → body 없는 명시적 scalar header 전송 | 고정 OAS3.0.4 소비 도구는 DELETE body를 무시한다. COM016·LIB006/009/018/021·NOT007의 method/path/업무 명령/receipt는 유지. 새 POST endpoint/버전 업그레이드 대안보다 변경 범위를 줄임. LIB009 scope 생략은 명시적 null로 정규화, NOT007 설치 proof 유지. 정상6·필수 누락·숫자 문자열·Undo 없는 제거 총59사례 검증. 실제 HTTP/프록시는 미실행 |
| S5-R02 | 개인 관계·기록 API21곳에 목록 소유권 공통 문구 반복 → 실제 변경 주체/대상별 권한 명시 | FE의 개인 Follow/Mute/Block/Highlight/History와 SavedList를 직접 대조. 특히 타인 목록 저장은 대상 소유자가 아닌 본인 저장 관계 변경. 실제 목록 변경의 소유권 조건은 유지. 상세와 OpenAPI 설명을 함께 수정 |
| S5-R03 | 기존 프로필 Save가 버전0도 허용, 가상/저장 설정·온보딩 상태의 모순 허용 → 명시된 버전·시각·완료 상태 조합을 스키마에 반영 | ACCOUNT의 expectedVersion>=1, 무행0/null, 신규/기존·완료 규칙을 적용. 과거 단계→다음 전이·시각 대소 비교는 서버 검증 책임으로 유지 |
| S5-R04 | 부재 목록 항목·이메일 Follow·삭제 댓글·공개 회원/사진 DTO의 모순 허용 → 기존 계약의 상태별 제한 보완 | incarnation/null·itemVersion, active writer만 email, 삭제 자리 본문/quote/반응/편집·답글 마스킹, Free/Member/Friend와 Publication, 실사진과 번들 사진 배타성. 새 정책가 아니라 기존 DTO/FE/DB 규칙의 통합 누락. S5-R03/04 정상27 유지·기존에 허용된 반례36 거절 |
| S5-R05 | 공통 문서 본문의114HTTP·64+2 저장과 최신 상단115·68+2가 혼재 → 현재 집계 통일 | 80/70/115 추적과 양방향 대조. 기존 날짜가 있는 과거 이력은 보존 |
| S5-R06 | DDL 타입/NULL 검사가 주로 통합 manifest와 일치하는지만 확인 → 상세 원문728컬럼 타입/NULL 독립 대조 추가 | 전체789컬럼 연결은 유지. 나머지61은 C/W 공통 열과 SYS01의 공통 명령 계약으로 관리. DDL+manifest를 동시에 잘못 바꾼 반례2건도 원문 대조에서 거절. SQL 문법 실행/제약 강제 검사로 과장하지 않음 |
| S5-R07 | NS-U01/03 공개 근거 한계가 포괄적으로 남음 → 공식 이메일 종류/빈도와 유럽지역 계정 종료14일 문맥을 기록 | 최신 공식 기능을 로컬17설정에 추가하지 않음. 14일은 모든 NOT/ANA 원본 TTL이 아니며 주소록30일도 비대상. 정확한 편성/시각·자료별 보존/완료 근거는 미확인 유지. [출처·적용 범위](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/PROVIDERS.md) |

**별도 검토:** 수정 후 원본→상세→OpenAPI와 역방향, 문서→DDL→원본 타입/NULL, 요구↔API/테이블을 다시 대조했다. DELETE에서 필수 명령 필드가 전부 헤더로 연결되는지, scope 생략이 잘못된 UUID를 묵인하지 않는지, 계정 전환 proof와 세대가 보존되는지 확인했다. 새 Publication 빈 배열 분기에 items가 빠진 정적 오류와 OpenAPI 설명에 남은 JSON body 문구를 수정한 뒤 재검사했다. 최종 검사 범위의 추가 실패는 없다. 권한·페이지/시각 간 관계·실제 원자성·도착·측정의 성공을 스키마 통과로 판정하지 않는다.

## 영역별 판정과 집계

| 범위 | 이번 판정 | 작성 / 문서 계약 검토 / 조건부 |
| --- | --- | --- |
| 공통 기준·전체 구성 | 현재 수치·원본/투영·Auth/OS/기기/외부 경계 대조, S5-R05/06 보완 | 요구 연결80/80; 실제 환경 검증 별도 |
| 영역1 | S5-R03 및 공개 프로필 연결 보완 후 문서 판정 유지 | 12 / 12 / 0 |
| 영역2 | 본문·발행·파일·카탈로그와 공통 참조 대조; CA-P03 유지 | 17 / 16 / 1 |
| 영역3 | S5-R01/02/04 보완 후 권한·삭제/Undo·공개 회원·수명 재대조 | 62 / 62 / 0 |
| 영역4 | 요청/검증/혜택·미디어/사본·공개 회원 port 대조; 독립 조건부 유지 | 20 / 17 / 3 |
| 영역5 | NOT007 전송·기기 경계 보완, 통계·발송·수명 재대조 | 24 / 19 / 5 |
| 내부 순서6 | 통합 작성·정적 대조와 이번 재검토 수행 | 요구80·저장70(기본68/조건부2)·HTTP115; 전체 계약 확정/실행 미완료 |

영역 합계135/126/9는 검토 행 단위이며 기능71+품질9와 다르다. HTTP113앱+2공급자, STA001~003 조건부와 그 밖의 공급자/자료 수명 잔여를 별도로 읽는다. 조회7·비HTTP6·내부5는 새 테이블/view/endpoint로 강제하지 않았다. 개별80요구·70테이블·115API의 연결/판정/수정 영향은 검토 목록과 기존 통합 추적표에 기록했다.

## 남은 조건부9행·6사안

| 사안 / 행 | 이미 정해진 범위 | 문서·기술 잔여 | 공급자 또는 실제 실행에 필요한 근거 |
| --- | --- | --- | --- |
| CA-P03 / CA-F17·MM-F15 | 목록 다운로드/제거·완전한 본문/사진·접근 철회. 같은 사안을2개로 중복 집계하지 않음 | 승인 조건에 맞는 오프라인 자산 수명·재연결 처리 연결 | 우리 앱의 Unsplash API 이미지 영속 사본 적용 조건. 선택 event=오프라인 view라고 가정하지 않음. 실제 파일/기기 검증 별도 |
| MM-P01 / MM-F13 | 기존15음성·기본 Emma·선택/속도·현재 자격 | 공급자 버전/매핑·긴 본문 분할/합성·결과 불명 복구 상세 | 계정에서 접근 가능한 실제 음성 카탈로그/ID·모델·입력/출력 제한·보관 조건, 긴 본문/다국어/취소 재생 증거 |
| MM-U01 / MM-F08 | Member/Friend·월/연·현재 선택 제한·구매/복원·혜택 | 실제 SKU/기본플랜/offer·변경/효력 매핑 | App Store/Play 등록 상품·판매 지역·현지화 가격·Google 교체 설정과 sandbox 검증. 웹 USD/fixture SGD를 임의 운영가로 확정하지 않음 |
| NS-U01 / NS-F12·17 | 17선호·UI 알림 종류·최근10호·개인화/일·주 빈도 공개 의미 | 알려진 사건/채널 연결과 미확인 선정 규칙 분리, fan-out 진행 근거·편성/일정 변경 중복 방지 상세 | 공개 자료에 없는 자기 알림/묶음·tailored·정확한 수신자/편성/시각. Expo/Resend 설정과 실제 발송 검증도 별도. 모든 알림을 all이나 UTC00시로 대체하지 않음 |
| NS-U02 / NS-F20·21 | View5초/Read30초·사용자/일 의미·UTC/Updated daily·전체 Lifetime·0/null | 독자 식별/누적/중복 key·일 경계, 미판정 입력/수집 단절까지 포함한 완료 근거, 늦은 입력·새 generation·재집계 | 현재 ANA04 fact watermark만으로 입력 완료를 증명할 수 없음. 측정/집계 기술 잔여를 사용자의 새 제품 선택으로 넘기지 않음. 실제 수집 hook·기기/DB 측정은 미실행 |
| NS-U03 / NS-F22 | 기술 만료≠자료 보존, 최근10호≠보관10호, 재POST 원문≠최소 receipt | 알림/발송/측정별 목적·보존/폐기·익명화, 중복 fence/집계 checkpoint·늦은 입력과 삭제 순서 | 공식 공개의 특정 계정 삭제 문구만으로 모든 자료별 기간/예외를 알 수 없음. 공급자 사본 수명과 실제 삭제/복구 시험 별도. 미확정 전 자동 purge/무기한 수집 승인 없음 |

이6사안 외에도 기존 P/E·운영값·권한/동시성/성능 검증은 남는다. 조건부 행이0인 영역도 실제 실행이 완료된 뜻은 아니다. 확인할 수 없는 공개 알고리즘/기간을 새 정책으로 채우거나, 이번 검토를 위해 사용자에게 기능을 다시 선택하게 하지 않았다.

## 실행한 검사와 미실행

- OpenAPI3.0.4 공식 스키마·115operation·256schema·279원문 JSON 예시, 기존64사례와 새63사례를 검사했다. 새63은 정상27/반례36이며, DELETE 헤더 변환59사례는 별도다.
- DDL70표·789컬럼·168FK·151인덱스·589테이블 제약·전체 한글 주석을 정적으로 대조했다. 명시 타입/NULL 원문728컬럼, 부정 대조10건. DDL 자체 변경은 없다.
- source hash·요구305개 API 연결·로컬 링크/앵커·9행/6사안 집계를 재검사했다. 상세 결과는 [검증 안내](../AGENT/DESIGN/DB_API_INTEGRATION/VALIDATION.md)를 따른다.
- PostgreSQL 실행 파일이 없어 SQL 파싱/함수 컴파일/적용/실제 CHECK/FK·경합·EXPLAIN은 미실행이다. Docker 시작·설치·설정 변경이나 운영/공유 DB 접속을 하지 않았다.
- FE 제품 테스트 재실행, 실제 HTTP/프록시·Auth·스토어 결제·TTS·Storage·push/email·오프라인 기기·실제 통계 수집은 수행하지 않았다. 소스/합성 검사 성공과 실제 연동 증거를 구분한다.

## 사용자가 준비할 것과 다음 순서

지금 기능·가격·알림 정책을 다시 정하는 설문은 필요하지 않다. 사용자가 접근 권한을 갖는 자료만 후속 확인에 필요하다. 이미 준비된 것이 있으면 그 자료의 위치/환경 종류를 연결하면 되고, 이 검토에서 새 설정을 만들지 않았다.

1. 전용 로컬 검증 환경의 Supabase/PostgreSQL 버전·관리 Auth 제공 여부와 격리 범위. 현재 설계는 PostgreSQL17/UTF8이며 다른 실제 버전이면 호환성을 먼저 검토한다.
2. 보유한 App Store Connect/Play Console의 상품·지역·변경 설정 자료와 sandbox 가능 여부, TTS 계정의 실제 음성 목록/제한 자료, Unsplash 앱 적용 조건 자료. 비밀키를 문서나 채팅에 복사할 필요는 없다.
3. 후속 기기 검증용 iOS/Android 개발 빌드·기기와 Expo/APNs/FCM·메일 발신 환경의 준비 여부. 실제 발송/결제는 이번 작업에 포함하지 않는다.

다음 작업은 **NS-U02/03의 수집 완료·중복 근거·보존 관계를 함께 좁히고, NS-U01의 공개 근거/미확인 편성 경계를 정리하는 기술 잔여 검토**다. 동시에 CA-P03·MM-P01·MM-U01의 실제 공급자 자료를 확인하면 독립 진행할 수 있다. 확정 근거가 생긴 범위만 DDL/OpenAPI에 반영하고 조건부 행을 재판정한다. 준비된 전용 환경에서 적용·제약/경합·복구를 검증한 뒤 서비스6단계 전체 설계 검토의 종료 조건을 판정한다. 서비스6 검토 자체는 잔여를 명시하고 시작할 수 있지만 서비스5 전체 완료·무조건 구현 가능으로 표시하지 않는다.

Git 커밋·push·외부 문의/발송/배포는 하지 않았다. 제품 코드·FE/medium/Web·환경·실제 DB/공급자 설정은 변경하지 않았다. [기준 파일 보존 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-preservation.json)를 최종 상태로 읽는다.

<a id="six-conditions-20261205"></a>

## 조건부 6사안 전체 보완·별도 재검토 — 2026-12-05

기준은 b22653b에 이전 터미널의 미커밋 검토 변경30파일이 더해진 상태다. 시작 시 1,373개 파일의 hash와 설계/TODO 사본을 임시 경로에 보관했다. 제품 코드·환경·실제 DB·공급자 설정을 변경하지 않으며 commit/push하지 않는다.

### 검토 범위와 변경

[기술 결정·대안·영향](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)과 [사안별 근거/필요 자료](../AGENT/DESIGN/DB_API_INTEGRATION/validation/conditional-register.json)를 원본으로 삼는다. 다운로드 완전성, 재생 음성/속도/위치, 구매 선택/효력, 알림 선호, Digest10호, 통계 UTC·0/null의 FE 코드·테스트를 확인하고 기존 보관 분석·직접 확인한 공식 자료와 대조했다. 테스트 코드를 읽은 것과 실제 테스트 실행을 구분한다.

| 사안 | 보완 전 | 보완 후·잔여 |
| --- | --- | --- |
| CA-P03 | 영속 오프라인 조건이 포괄적인 공급자 확인 항목 | origin/권리 근거 버전·모든 파일 완전성·전달 시 철회 port를 명시. 실제 적용 허용 자료/기기 실행은 잔여 |
| MM-P01 | 한 번 합성 한도 초과 시 상세 분할/복구 구조 부재 | AUD03, 전체 입력 범위·불변 분할 버전·조각별 unknown·전체 파일 검사 후 ready. 실제15개 binding/계정 조건/출력 시험 잔여 |
| MM-U01 | 실제 SKU/가격/변경 설정 필요라는 일반 항목 | 플랫폼별 필수 구성 내역·불변 카탈로그·변경 경로·진행 중 구매 보호·sandbox 확인 순서 구체화. 실제 값은 채우지 않음 |
| NS-U01 | fan-out/일정 중복 상세 잔여 | 기존 SYS02 원자 수신자 집합과 안정 schedule_key UNIQUE·슬롯 겹침 잠금. 미공개 tailored/편성/정확한 시각 및 실제 실행 잔여 |
| NS-U02 | fact watermark만 있고 미판정 입력·수집 완료의 영속 구조 없음 | ANA06 접수/인정/보고서 high-water, ANA07 cut, ANA03 접수 순번. 사실·접수 이중 상한과 실제 수집 근거 필요. 식별/시간/중복 의미와 실제 수집은 잔여 |
| NS-U03 | purge 후 순번 재사용·기술 수명/제품 보존 혼동 가능 | 최소표식과 payload 분리, 접수 종료 fence·build/cursor 보호·목적별 정리 순서. 실제 보존 근거/완전한 checkpoint/복구·실제 폐기는 잔여 |

### 별도 재검토에서 발견·수정한 사항

- Digest의 안정 event ID 계산만으로는 기존 UUIDv4 규칙과 실제 DB 중복 방지를 동시에 만족시키지 못했다. 임의 event ID 생성 방식 대신 schedule_key 별도 열·UNIQUE를 추가하고, 기존 task/event ID를 조회하도록 수정했다. 최소 slot payload도 제거하지 못하도록 CHECK와 보존 예외를 추가했다.
- fact watermark 이하라도 cut 이후 receipt에서 나온 사실이 포함될 수 있다. receipt의 author/intake_sequence를 함께 검사하도록 통계 집계와 별도 반례를 보완했다.
- PostgreSQL CHECK는 NULL이 통과할 수 있으므로 sealed cut의 gap_count IS NOT NULL과 증거4열 존재를 명시했다. unknown gap과0을 구분하는 실제 PG 실행용 반례를 추가했다.
- 합성 조각이 모두 ready여도 범위 누락·겹침·옛 generation이면 전체 성공이 아니다. ordinal/범위/세대 불변식 및 최종 decode/연결/encode·파일 재검사를 보완했다. 단순 MP3 bytes 연결을 완료로 취급하지 않는다.
- 원본 사실을 지운 뒤 MAX(sequence)+1을 쓰던 잔여 설명을 ANA06 영속 순번 계약으로 갱신했다. 이는 숫자 보존 기간이나 원본 purge 승인과 다르다.

- 보완 초안의 카탈로그 버전 명칭이 기존 API 필드와 달랐다. 새 catalogVersion 필드를 만들지 않고 기존 상품별 mappingVersion·활성 집합 offerVersion으로 정리했다.

- 조건부 활성 설명을 조회 API에 일괄 적용하면 본문/선호/음성 메뉴/기존 혜택까지 차단할 수 있었다. CNT-001은 readerContext 생략, 신규 수집 503은 STA-003에만 적용하고 나머지는 기존 조회와 외부 효과의 조건을 API별로 분리했다.

### 판정과 인계

기술 보완 작성 범위는6/6, 추가 내부 구조3개와 기존6개 열을 반영하여 통합73테이블·831컬럼·115HTTP다. 조건부는9행·6사안을 유지한다. 문서/정적 검토 결과는 아래 결과 파일의 실제 검사 범위만 적용하며 전체 계약 확정·실제 실행 완료로 승격하지 않는다.

- [DDL 정적 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/ddl-static-result.json)
- [OpenAPI 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/openapi-result.json)
- [추적·링크 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/trace-result.json)
- [기존 회귀 검사 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-result.json)
- [6사안 추가 계약 검사](../AGENT/DESIGN/DB_API_INTEGRATION/validation/conditional-result.json)

PostgreSQL 실행 파일이 없고 Docker 데몬에 연결되지 않았다. 설치/시작하지 않았다. PG 문법·함수 컴파일·제약 강제·경합·실행계획, 실제 구매·기기·음원·발송·수집·폐기는 미실행이다. 공개 자료의 공백을 모두 공급자 설정 탓으로 돌리지 않으며 register에서 public-evidence-gap/provider/runtime을 구분했다. 사용자에게 이미 정한 기능을 다시 선택하도록 질문하지 않았다.

후속 순서는 실제 공급자 구성 자료 대조 → 인식/편성/보존의 공개 근거 공백 확인 → 허용된 격리 PG 적용·반례/경합 검증 → 해당 adapter 구현 뒤 sandbox/기기 실행이다. 독립적인 확정 계약의 설계 검토·구현 준비는 진행할 수 있으나 조건부 기능 활성화나 서비스5 전체 완료/서비스6 완료로 간주하지 않는다.

**추가 검사 결과:** DDL73테이블·831컬럼(원문 타입/NULL 독립 대조770열)·FK173·인덱스154·한글 주석73+831, OAS115operation/256schema/예시279개, 기존 회귀63건·헤더59건, 추가 계약 불변식23건·부정 변형8건이 통과했다. 통계/음성/일정의 합성 메타 검사는 실제 수집/합성/DB 실행 성공이 아니다. 최종 추적 링크 수는 trace-result.json을 따른다.
