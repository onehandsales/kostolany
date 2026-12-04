# 콘텐츠·카탈로그·사진/파일 DB·API 상세 설계

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 영향 — 2026-12-04:** [공개 조회·목록·관계 상세](LIBRARY_COMMUNITY.md)와의 대조로 공개 신원/보관 표시·카탈로그 배치·관심사/Follow 포트·scope 종료 인계를 구체화했다. 영향받은 기존 검토 항목을 열어 [재검토 완료](../../../TODO/DB_API_DETAIL_CHECKLIST.md#lc-review)이다. 기존 P01·CA-P03과 파일 수명/CA-P02 계약은 유지한다.

기준일: 2026-12-04 · 최초 입력 HEAD: `5405fd5` · 후속 입력 HEAD: `571908f` · 상태: CA-T01/CA-P02 기술 계약 보완, CA-P03의 현재 공유 범위 해소·Unsplash 영속 오프라인 공급자 확인 잔여. 최종 대조 판정은 [체크리스트](../../../TODO/DB_API_DETAIL_CHECKLIST.md#content-followup) 참조.

[전체 목차](../DB_API_DETAIL.md) · [DB 컬럼/제약](CONTENT_ASSETS/DATABASE.md) · [HTTP 계약/JSON](CONTENT_ASSETS/API.md) · [작성·검토 기록](../../../TODO/DB_API_DETAIL_CHECKLIST.md#content-assets-progress)

이 문서는 서비스 10 단계 중 **5 DB·API 상세 설계의 두 번째 영역**이다. 모바일 재현 7 단계와 번호를 합치지 않는다. 전체 상세 설계·DDL·최종 OpenAPI·제품 구현·Supabase 연결 완료를 뜻하지 않는다. 현재 FE 와 보관 Medium 의 재현을 유지하며 멤버십·구독·결제·혜택을 제거하지 않는다.

<a id="scope"></a>

## 1. 범위·책임·기존 결정

| 책임 | 이번 상세 | 연결만 하고 전체 구현 계약은 넘기는 부분 |
| --- | --- | --- |
| content | CNT-001~007, Draft/불변 revision/수준별 설명/발행 receipt/사진·멘션 참조 | 개인 강조·구절 댓글·읽기 기록·통계는 동일 contentVersion 을 소비한다. GET 이 방문/Read 를 만들지 않음 |
| catalog | CNT-008/009 및 CAT-01~07 의 저장 계약, 온보딩 토픽 사전 연결 | DIS 공개 탐색·프로필·큐레이션 API 의 최종 DTO/개인 필터는 영역 3, 운영 선정 알고리즘·관리 화면 신설 없음 |
| account 공개 query | CNT-010 멘션 후보. 프로필의 공개 이름/handle/사진 사용 | 계정 원본은 [ACCOUNT](ACCOUNT.md). Facebook P01 을 이번 독립 설계의 선행조건으로 만들지 않음 |
| assets | AST-001~007, 업로드·검증·외부 사진·접근·hold·정리 | 음원/TTS·오프라인 manifest·구절 캡처는 media/sharing 소유. 파일 자격·수명 인계만 정의 |

기존 결정은 [요구사항](../REQUIREMENTS.md), [WRITING](../FUNCTIONAL_SPEC/WRITING.md), [READING](../FUNCTIONAL_SPEC/READING.md), [DISCOVERY](../FUNCTIONAL_SPEC/DISCOVERY.md), [데이터 관계](../DATA_MODEL.md#content), [API 윤곽](../API_OUTLINE/CONTENT_ASSETS.md), [공통 기준](../DB_API_FOUNDATION.md)이 원본이다. 아래 기술 선택은 Medium 내부 DB 의 관찰 결과가 아니다.

- 모든 회원이 자신의 글을 작성·발행한다. 회원 tier 를 작성 권한으로 사용하지 않는다.
- 공개 및 Unlisted 직접 본문 읽기를 유지한다. Unlisted 는 공개 탐색 제외·본인 관리 목록 허용이며 비밀문서 접근권과 다르다. memberOnly 는 현재 표시 의미를 보존하고 새 무료 횟수/paywall 을 만들지 않는다.
- 처음 빈 편집 화면은 서버 초안이 아니다. 최초 실제 저장 이후에는 빈 내용으로 저장해도 초안을 삭제하지 않는다. **현재 삭제는 발행 후 편집 가능한 초안 목록에서 제거하는 것**이다. 직접 Draft DELETE, 발행 후 편집/삭제 API 는 없다.
- Undo/Redo·커서·IME·서식 도구 상태·사진 경계 선택·미제출 발행 선택은 세션이다. Undo 도 편집 version 은 증가하며 발행 옵션을 되돌리지 않는다. 서버에 편집 이력 테이블을 추가하지 않는다.
- 사진 선택→준비 완료→본문/프로필 Save 는 다른 확정이다. Cancel/화면 Close/AbortSignal 이 접수된 서버 작업의 rollback 증거는 아니다.
- 보관 자료의 미수록 문단·카드 숫자는 실제 원문/반응으로 만들어내지 않는다. 정책 원칙 글의 개인 구절 기능 미지원도 유지한다. RSS/AI 생성·Publication 신청/승인·새 멤버 전용 읽기 차단은 추가하지 않는다.


<a id="storage-boundaries"></a>

### 1.1 저장 위치와 서버가 맡지 않는 동작

| 데이터·행동 | 원본 위치 | 파생값·경계 |
| --- | --- | --- |
| Draft·발행·토픽/Publication 자격·참조·명령 receipt | PostgreSQL app schema | 목록/본문 DTO·카운트는 원본의 query. HTTP endpoint마다 테이블을 만들지 않음 |
| 인증 신원·세션 | Supabase Auth | AppUser 매핑은 ACCOUNT. 파일/콘텐츠 소유권은 앱 ID로 검사 |
| 사용자가 올린 사진 bytes | private Storage의 staging/final | DB는 경로·hash·검증 상태만 보관. 서명 token/URL은 저장 원본이 아님 |
| Unsplash 사진 | 공급자 CDN | DB는 선택 metadata·출처·사용 event. 원본 복사/영구 보관은 이번에 승인하지 않음 |
| 캡처 기반 이미지·city/coins 삽화 | 현재 앱 bundle/코드 | 허용 manifest 키·variant로 조회. 사용자 업로드/GC와 별도 |
| Camera/Library 권한·선택/회전/축소 | OS·기기 adapter | 서버에는 변환 bytes를 업로드. picker Cancel/권한 거부는 API 성공/실패와 구분 |
| 커서·IME·typing mark·선택·Undo/Redo·미제출 시트 값 | 편집 화면 세션 | Undo100그룹·750ms 병합은 FE 동작. hold는 파일만 보호하며 편집 이력을 저장하지 않음 |
| 자동 저장600ms·검색180ms·늦은 결과 무시 | FE 세션 | 서버 SLA나 DB 보존 기간으로 사용하지 않음 |
| 제목/본문 링크 열기·클립보드·공유 시트 | OS·기기 | 새 링크 추적 DB나 서버 URL fetch 없음. 공유 주소 검증은 SHR의 별도 계약 |
| 듣기·오프라인 사본·구절 캡처 | media/sharing·기기, 후속 상세 | 본문/파일 버전과 접근 port만 이번에 제공. 혜택·파일 영속 정책 전체는 영역4 |

<a id="protocol"></a>

## 2. 공통 타입·오류·명령·페이지

ACCOUNT §2 의 UUID v4, camelCase DTO/snake_case DB, UTC `timestamptz(3)`, JSON 안전 정수 `0..9007199254740991`, JWT issuer/sub→AppUser, 서버 requestId, 알 수 없는 요청 필드/중복 key 거절을 따른다. 개인 API 는 initialized 회원만, guest 가능 조회에 토큰을 보냈다면 실패 토큰을 guest 로 낮추지 않는다. 다른 소유자의 초안/준비/hold 는 404 다.

version이 최대 안전 정수이면 추가 변경은409 VERSION_EXHAUSTED다. 발행 expectedStoredVersion도 +1을 저장할 수 있어야 한다. 본문 링크 입력의 scheme 보완은 기존 FE safeLink에서 수행하며 서버에 보내는 저장 URL은 이미 정규화된 http/https 형태다. 서버가 snapshot 내용을 몰래 바꾸지 않는다. 명령 지문용 canonical JSON은 정렬된 key·compact 구분자·정수 십진수·원문 Unicode·배열 순서를 고정한다. 입력 전송 크기 제한과 JSON 구조/문자열 DB CHECK는 별도로 검사하며 JSONB의 공백 포함 출력 크기를 전송 크기로 혼동하지 않는다.

문서 쓰기는 전체 snapshot PUT 이다. 요청에서 생략은 유지가 아니며 400, null 은 명시된 nullable 필드에만 허용한다. GET body 는 없다. 응답의 nullable 필드는 생략하지 않는다. 서로 다른 body union 은 discriminator 와 해당 필드만 반환한다. 본문에는 Unicode 정규화/trim 을 몰래 적용하지 않고 UTF-16 좌표와 함께 보존한다. 제목의 nonblank 검사와 저장 원문은 구분한다. URL 은 `http/https`, host 필수, credential·공백·제어문자 금지이며 링크 열기만 허용하고 서버가 임의 URL 을 fetch 하지 않는다.

기술 자원 보호 상한은 제품 글자 수 정책과 구분한다: 해제된 JSON UTF-8 2 MiB(문서/발행), 그 밖의 쓰기 64 KiB, 문서 body500,000 UTF-16·title10,000 UTF-16·blocks50,001·marks10,000·images200·mentions2,000, URL4096 codepoint·이미지 설명 4096/credit512 codepoint. 초과는 413 또는 400 의 필드 오류이고 조용히 자르지 않는다. 실제 긴 본문/기기 메모리 측정 후 조정할 초기 기술값이며 FE 에 이미 있는 제한으로 표현하지 않는다. 계정의 50/160 등 기존 제품 제한은 바꾸지 않는다.

### 2.1 결과 유실·CAS

1. 최초 전송에서 actor·command kind·정규 target·operationId UUID·정규화 입력·expectedVersion 을 고정한다. SHA-256 canonical JSON 지문을 사용한다. 객체 key 는 정렬, 배열 순서는 보존(본문 marks/images/멘션/선택 토픽 순서 포함), 생략/null 은 계약대로 구분한다. bearer/requestId 는 지문에서 제외한다.
2. 형식/타입/인증/소유권 검사 후 완료 기록을 먼저 찾는다. 같은 키·다른 지문 409 OPERATION_CONFLICT. 같은 명령의 성공은 현재 asset/Publication 권한이 바뀌어도 재실행하지 않고 기존 결과를 확인한다.
3. 새 명령은 아래 잠금 순서로 잠근 뒤 **receipt 를 다시 조회**하고 CAS·현재 도메인 검증·쓰기·receipt 를 한 transaction 에서 확정한다. 최초 draft/hold 의 expectedStoredVersion/expectedVersion 은 0 이다. 이후 1 이상. 편집 document.version 은 저장 version 과 별개다.
4. CNT-005 결과는 operationId/appliedStoredVersion/replayed/current 를 분리한다. current 는 지금의 editable 또는 published 상태다. 당시 제출 snapshot 전체를 receipt 에 중복 보관하지 않는다. 후속 변경된 최신값을 예전 성공 payload 로 덮지 않는다.
5. FE 첫 편집의 기준 version 을 보관한다. 저장 대기 입력은 직전 자기 명령의 적용 version 이 현재 version 과 같을 때만 이어 저장한다. 다른 기기 변경/409 이면 입력을 보존하고 최신 원본 대조/재적용 후 새 명령이다. **기존 mock 의 낮은 document.version 성공 반환을 서버 LWW 정책으로 복사하지 않는다.**
6. 동일 세션 token refresh 에만 기존 명령을 붙인다. A→B→새 A 로그인에는 새 bearer 로 옛 요청을 재전송하지 않는다. 응답은 계정/session_id/FE revision·대상·요청 세대·저장 version 을 함께 검사한다. malformed200 도 결과 불명이며 새 ID 자동 재발행 사유가 아니다.

CNT-005/AST-005/006 은 DB-SYS-01 최소 receipt 를 사용한다. 공통 기본 열은 ACCOUNT §2.1 에 있고, 이 영역 command_kind 는 `content.draft.save`, `assets.hold.put`, `assets.hold.release`, target_id 는 draft/hold ID 다. 이 종류에는 account 의 target=actor CHECK 를 적용하지 않는다. target FK 는 kind 별 application 소유권 검증이며 범용 receipt 에 무효한 단일 FK 를 만들지 않는다. result discriminator 와 applied version 만 추가 해석한다. 전문 발행/준비 행이 있는 CNT-006/AST-002/003 은 같은 원문을 공통 receipt 에 중복 저장하지 않는다.

**T08 후속 결정:** 현재 계정·초안 저장·발행·사진 명령의 최소 중복/종결 표식은 해당 AppUser 식별자 수명 동안 보존한다. 파일 bytes·외부 호출 자료의 정리와 분리하며, 시간만으로 명령 ID를 새 요청으로 되살리지 않는다. 보존 대상과 삭제 조건은 [§5.4](#retention)에 정의했다. 이는 결제·신고·개인 이력 등 아직 상세화하지 않은 모든 T08 과제의 완료가 아니다.

### 2.2 오류·재시도·조회 일관성

오류 형태는 ACCOUNT §2.2 와 같은 최상위 객체 `{code,message,requestId,fieldErrors,retry}`다. fieldErrors 항목은 `{path,code,message}`이며 path 는 JSON Pointer 다. retry 는 `none|sameOperation|reload|reauthenticate|later|checkOperation`을 사용한다. 별도 error wrapper 나 다른 retry enum 을 만들지 않는다. SQL·본문·사진·URL·토큰 원문을 message/log 에 넣지 않는다. 각 API 의 세부 code 는 [HTTP 문서](CONTENT_ASSETS/API.md#errors)에 있다.

GET 은 초기+최대 2 자동 재시도(1/2 초+jitter), 쓰기는 동일 명령 자동 1 회까지만, 그 뒤 명시 Retry/결과 조회다. DB deadlock/serialization 에만 전체 transaction 최대 2 회(재시도 1), lock_timeout2 초·statement5 초를 초기값으로 사용한다. HTTP→application→SDK 중첩 재시도를 곱하지 않는다. 외부 호출 connect3 초/전체 10 초는 최초 보호값이며 worker 한 회의 공급자 실행과 DB 재시도를 분리한다. 429 는 Retry-After 를 존중한다. 전체 계정 read120/min·write60/min 범위에 포함하고 이미지 검색 30/min·준비 10/min 을 추가 기술 제한으로 둔다. 실제 provider 계정 한도는 따로 확인한다.

단건/페이지의 부모·참조·version 은 한 SQL 또는 읽기 전용 REPEATABLE READ snapshot 으로 읽는다. 외부 HTTP 동안 DB snapshot 을 잡지 않는다. 공개 조회도 block/current 접근에 따라 달라지므로 기본 `Cache-Control: private,no-store`; CDN 공개 캐시를 새로 승인하지 않는다.

일반 페이지 limit 기본 20·최대 100, cursor 최대 2048 ASCII. 서명된 opaque cursor 는 actor/guest·검색어·필터·정렬·마지막키·버전에 결속한다. JSON null nextCursor=끝, items=[] 성공. 초안은 `updated_at DESC,id ASC` keyset 의 **변동 목록**으로 현재 조건을 다시 적용하며 snapshot 전체 보장을 하지 않는다. 편집 중 앞쪽으로 이동한 항목은 새로고침에서 확인하고 FE 는 ID 중복을 제거한다. 토픽/멘션/Publication 은 저장된 순서·정렬키를 사용하고 페이지 사이 사전 fingerprint 변경 시 409 CATALOG_CHANGED 로 처음부터 다시 읽는다. 현재 선택값은 보존한다.

사전 fingerprint는 동일 읽기 snapshot의 canonical 정렬 자료(행 ID·관련 version·활성 상태·순서·공개 표시 필드)를 SHA-256으로 계산한64hex다. 토픽은 사전 전체, Publication은 본인 자격과 대상, 멘션은 공개 profile/배치의 변경을 포함한다. cursor는 원본 q·selectedIds의 정렬 집합·limit·정렬 알고리즘 버전에도 결속한다. en 이름 정렬은 고정한 ICU collation/버전으로 sort key를 만들며 같은 key는 UUID로 나눈다. 배포 때 collation 버전이 바뀌면 기존 cursor는 CATALOG_CHANGED다. 작은 카탈로그는 메모리 snapshot 정렬이 가능하지만 오래된 권한 캐시를 원본으로 사용하지 않는다. 실제 사전 규모와 멘션 query 인덱스/실행 계획은 CA-E01에서 검사한다.

<a id="document"></a>

## 3. 편집 문서·발행 본문·선택 표현

EditorDocument v3 는 `{schemaVersion:3,version,title,body,blocks,marks,images,mentions}`의 검증된 JSONB aggregate 다. 모든 필드 필수/non-null. 상세 필드와 DB 제약은 [문서 DTO](CONTENT_ASSETS/API.md#dto-document)를 따른다. `body.split('\n')`와 blocks 길이는 같고, 사진은 U+FFFC 하나·독립 줄·뒤 LF 를 가진다. image occurrence ID 와 offset 은 문서 안에서 각각 unique 다. 멘션은 범위의 실제 문자열이 target.name 과 같아야 한다. 작성 당시 name/handle 은 본문 snapshot 이며 나중의 프로필 이름 변경으로 원문 offset 을 바꾸지 않는다. target UUID 의 실재/작가 유형을 확인한다. 기존 멘션을 매 저장마다 현재 이름과 같게 강제하지 않는다.

원본 문자열을 NFC 로 다시 바꾸거나 제목만 trim 하여 성공 payload 를 변형하지 않는다. 줄바꿈은 FE 입력 단계의 LF 정규화를 전제로 하되 CR 입력은 400 으로 명시 거절한다. U+0000/단독 surrogate 는 PostgreSQL·UTF-8 직렬화 불가능/모호하므로 400 이다. 범위와 사진 offset 은 UTF-16 정수이며 surrogate 중간을 끊지 않는다. 마크 겹침은 bold/italic/link 의 현재 표현을 보존하고 임의 제거하지 않는다. 서버 출력은 raw HTML 실행이 아니다.

발행 입력은 저장 완료된 exact document+options 와 expectedStoredVersion 이다. 같은 편집 version 의 다른 내용/옵션은 409 DOCUMENT_VERSION_CONFLICT. 새 저장은 기존보다 큰 document.version 을 요구하며 여러 편집의 version 증가분과 저장 version+1 은 다르다. 저장본과 같은 상태를 확인하는 재전송은 receipt 경로다.

본문 종류는 `written`, `reference`, `leveled`이다. written 은 v3 문서, reference 는 text/divider/missing/image 의 순서 있는 보관 표현, leveled 는 facts/interpretation 과 별도 LevelContent 다. `missing`은 미수록 표시이며 가짜 문단을 생성하지 않는다. 정적 파일/정책 원칙 글·카드 표시 label 은 검증된 seed/import 메타데이터로 구분하고 실제 작성자 활동·집계 원본으로 취급하지 않는다. 일반 작성 글에 네 수준 생성은 강제하지 않는다.

`contentVersion`은 `cv1:<revision UUID>:body` 또는 `cv1:<revision UUID>:<level>`의 opaque 문자열이다. revision·level 행은 불변이고 표현 알고리즘 버전 1 도 고정한다. 같은 revision/표현에서 선택 기준 텍스트를 바꾸지 않는다. 알고리즘 변경이 필요하면 새로운 revision/버전과 이전 인용의 해석 계약을 별도 검토한다.

선택 표현은 `SelectionDocument{text,blocks:[{text,selectable,start,end}],contentVersion}`다. 문단 사이는 두 LF, start/end 는 UTF-16 이다. written 은 `documentReaderBlocks`와 같이 bullet 번호를 출력 기준으로 재구성하며 사진 U+FFFC/구분선은 selectable=false 다. reference 는 text=true, image 의 caption·divider·missing 안내=false. leveled 공통 본문은 현재 FE 처럼 facts 를 선택 기준으로 사용하며 선택 수준 설명은 별도 표현을 식별한다. **표현 식별을 제공한다고 현재 UI 에 새로운 설명 선택 메뉴를 추가하지 않는다.** 서버의 구절 검증은 처음/끝 selectable 및 중간 비선택 block 교차 금지·정확 text·surrogate 경계를 모두 검사한다. title/author 변경은 본문 위치를 바꾸지 않는다.


### 3.1 보관 본문의 표지·요약만 있는 화면

현재 Digest가 별도 digestImage를 선택하는 경로도 presentation.digestImageBundleKey로 보존한다. 일반 hero를 덮어쓰지 않는다. balancedHeadline 등 줄바꿈 보정은 FE 표현 상태이며 DB 업무 필드가 아니다. 표지 캡션의 원본은 presentation.caption이고 Hero.caption은 그 파생값이다. 저장된 hero 객체에는 caption을 중복 넣지 않는다. 본문 내부 사진의 caption은 해당 ReferenceBlock 소유다.

`ArticleDetail.image`의 city/coins 삽화, `reference.image`의 표지, `referenceContent.caption`을 본문 blocks와 별도로 보존한다. revision.presentation의 hero는 asset/bundle/illustration 판별 객체다. written의 표지는 첫 문서 이미지에서 파생하므로 별도 원본으로 중복 저장하지 않는다. 배포 bundle/삽화는 Storage 업로드로 만들지 않는다. 보관 hero를 Storage asset으로 이관하면 `document_reference`의 occurrence_key=hero에 연결하여 정리 대상에서 보호한다.

보관 referenceContent가 없는 글은 `bodyCoverage=summaryOnly`, reference blocks=[]로 표현한다. 원본 미수록 안내와 캡처된 제목/표지를 유지하고 보이지 않았던 뒷본문은 생성하지 않는다. 현재 FE의 선택 표현은 이 경우 subtitle 또는 title 한 블록이다. 실제 캡처가 있는 reference는 coverage=captured와 text/divider/missing/image의 순서를, written·직접 작성 예시는 coverage=complete를 사용한다. 정책 원칙 글은 보관된 policyParagraphs를 실제 본문으로 매핑하고 개인 구절 기능은 계속 비활성이다.

현재 sourceName·publishedLabel과 보관 authorFollowers/authorFollowing/authorBio·avatar bundle은 허용된 presentation 필드에만 둔다. 실제 profile/팔로우 집계를 대체하지 않으며 referenceDisplay로 출처를 구분한다. 작성 글의 sourceName은 현재 작성자 공개 이름이고 계정/소유권 ID는 변하지 않는다. 보관 작가는 검증된 AppUser/Auth 이관 매핑이 있을 때만 실제 DB에 연결한다. fixture를 근거로 production Auth 계정을 가짜 생성하거나 이메일로 연결하지 않는다. 매핑 전 자료는 테스트 fixture로 남는다(CA-E02).

<a id="transactions"></a>

## 4. 트랜잭션·잠금·발행 원자성

행위자 AppUser의 직렬화는 PK를 바꾸지 않는 FOR NO KEY UPDATE 잠금으로 정한다. 멘션·작성권 FK가 다른 AppUser에 얻는 KEY SHARE와 충돌하는 불필요한 교착을 피하면서 동일 행위자의 명령은 직렬화한다. catalog의 비키 상태 변경도 같은 강도를 사용한다. asset의 attach/GC 경쟁에는 공통 배타 잠금을 적용한다. 실제 FK의 암묵적 잠금까지 포함한 PostgreSQL 경합 검증은 후속이다.

Kotlin/Spring MVC/JPA application 이 트랜잭션을 소유한다. 타 모듈 repository/entity 직접 접근 대신 account/catalog/assets/community public port 로 읽기 및 같은 transaction 의 검증/참조 변경을 조율한다. worker 와 HTTP 도 동일 순서를 쓴다.

전역 쓰기 잠금 순서: **AppUser(필요한 본인) → 소유 aggregate(profile/draft/hold/preparation) → catalog 대상 UUID 오름차순 → asset UUID 오름차순 → receipt**. 여러 aggregate 가 꼭 필요하면 종류순 `profile,draft,hold,preparation` 뒤 UUID 순. 멘션 대상/작성자 표시 profile 은 추가 row lock 없이 같은 snapshot query 를 사용한다. AppUser 잠금은 행위자 직렬화이지 타인 profile 전체 잠금이 아니다. assets 정리 worker 는 asset 만 잠그며 뒤에 profile/draft/hold 행 잠금을 얻지 않는다. 사용처는 MVCC 조회하고 모든 참조 쓰기가 먼저 해당 asset 을 잠그는 불변식으로 경쟁을 닫는다.

| 유스케이스 | 같은 짧은 DB 확정 | 실패/외부 경계 |
| --- | --- | --- |
| 최초/자동 저장 | 소유자→draft 또는 없는 ID unique 경쟁→catalog→assets; CAS·본문·옵션·draft_topic·document_reference 교체·receipt | 어느 검증 실패든 기존 저장 유지. 신규 경쟁 unique 실패는 rollback 후 새 transaction 에서 소유권/receipt 확인. 공개 ID 만 안다고 생성 소유권을 선점한 것으로 허용하지 않음 |
| 프로필 Save | ACCOUNT 의 version/receipt 와 profile.photo_asset_id, 새 사진 attach 검증, 이전 사진 참조 해제 | Storage HTTP 없음. 제출 후 Close 해도 제출 hold 를 확정/거절 해소 전 해제하지 않음 |
| 발행 | draft lock→완료 receipt 재검사→expectedStoredVersion/doc/options 동일성→Publication 현재 자격/파일 ready→story+revision+topic+reference+receipt 생성→draft terminal·payload null·draft 관계 제거 | 원자 rollback. 공개 index/알림 전송 성공을 발행 성공 조건으로 섞지 않음. 후속 이벤트 필요 시 같은 transaction outbox 기록, 내용/수신자는 알림 영역에서 정의 |
| hold 교체/해제 | owner→hold→보호를 이전할 preparation ID 순→현재/새 asset 합집합 ID 순 잠금→CAS/종결 검사→item 교체/제거·보호 이전·version·receipt | 파일 물리 삭제 아님. 다른 hold/최종 참조 유지 |
| 파일 확인 | 준비 claim 만 commit→Storage 검증/변환/업로드→새 transaction 에서 동일 lease·원본 hash·status 확인→asset ready+preparation ready | 외부 성공 뒤 DB 실패는 같은 key 재확인. 오래된 worker 는 결과 반영 금지 |
| 정리 | asset lock→확정 사용처/active hold/준비 보호 확인→state=deleting·delete token 확보 commit→외부삭제→token 일치 종결 | 실패/불명은 deleting 유지, 재조정. ready 복귀·키 재사용 금지 |

story.current_revision_id 는 NOT NULL, `(story.id,current_revision_id)`→published_revision(story_id,id) 복합 FK 를 **DEFERRABLE INITIALLY DEFERRED**로 제안한다. story/revision UUID 를 먼저 생성하고 story→revision 순으로 insert, commit 때 같은 story 의 revision 을 보장한다. 다른 story revision 연결·NULL commit 을 허용하지 않는다. JPA flush 순서는 통합 PostgreSQL 테스트에서 확인한다.

동일 draft 의 다른 발행 명령은 409 DRAFT_ALREADY_PUBLISHED 와 소유자용 existingStoryId 를 반환한다. 같은 명령은 기존 story/revision/receipt 를 반환한다. 처리 중 행을 따로 저장하지 않는 동기 DB 발행이므로 CNT-007 의 `unresolved`는 receipt 미관찰일 뿐 미실행 보장이 아니다. 같은 명령으로 재전송하여 확정한다. 재조회로 글을 만들지 않는다. 종결 draft 에는 ID/author/storedVersion/terminal 시각만 남겨 늦은 save 가 새 초안으로 부활하지 못한다.

<a id="assets"></a>

## 5. 파일 준비·사용·정리

### 5.1 위치와 준비

PostgreSQL 은 소유/출처/검증/hold/참조의 원본이다. 기기 file/blob/data URI 는 업로드 전 임시 자원이며 DB 에 저장하지 않는다. 바이트는 private Storage 또는 허용 Unsplash CDN 에 둔다. 서명 URL 은 자산 ID 나 영구 접근권이 아니다. 공개 글/프로필 독자도 현재 참조 문맥을 검증한 AST-004 를 사용한다.

Camera/Library 는 OS adapter 가 선택/권한/축소·회전을 담당한다. 서버에는 검증된 실제 bytes 가 필요하다. 초기 전송 지원 JPEG/PNG/WebP, 최대 6 MiB, 최대 16,000,000 pixels, 각 변 8192px, 정적 이미지로 제한하는 **기술 제안**이다. 현 native adapter 의 JPEG 변환/1600px(editor)·프로필 축소와 호환을 확인하고 웹 HEIC/애니메이션은 무조건 성공으로 표시하지 않는다. 다른 입력은 기기 변환 가능 여부를 확인하거나 명시적 unsupported 로 보존한다. 확장자/클라이언트 MIME 만 믿지 않고 decode·크기·SHA-256·위험 메타데이터를 검사하고 EXIF 위치정보를 제거한 최종 바이트를 만든다. crop UI 나 제품 첨부파일 종류를 신설하지 않는다.

AST-002 는 준비·asset UUID 와 서버 전용 staging key 를 먼저 DB 에 확정한다. 같은 operation 재전송은 같은 preparation 이다. `awaiting_upload`에서만 Storage signed upload URL 을 발급하며 그 외 상태의 replay 는 upload=null 이다. 발급 실패에도 준비는 남고 같은 AST-002 가 같은 경로의 capability 를 다시 발급한다. 발급 전에 `upload_not_after`를 현재+2 시간+외부 호출 예산으로 보수적으로 연장해 DB 에 남긴다. 공식 signed upload 의 유효 시간 2 시간은 앱 임의 TTL 이 아니다. upsert=false 는 **서명 생성 시점**에 설정한다. 다른 경로·목록/read 권한과 직접 UPDATE/DELETE 권한을 부여하지 않는다. 이미 존재하는 staging 업로드의 중복 응답은 성공으로 추정하지 않고 AST-003 에서 실제 hash 를 확인한다.

업로드 HTTP 성공만으로 asset ready 가 되지 않는다. AST-003 가 최초 confirmationOperationId/업로드 SHA-256 을 고정하고 worker claim 을 만든다. local 사진만 이 명령을 받으며 다른 확인 ID 는 409 CONFIRMATION_ALREADY_STARTED 다. worker 는 staging bytes 를 검증·변환하고 **클라이언트가 쓰지 못하는 final key**를 사용한다. `final/<preparationId>/<transformVersion>/<finalSha256>.<extension>`으로 결정하며 변환 버전을 준비 행에 고정한다. 외부 쓰기 전에 final bucket/key/hash 를 준비 행에 lease 검사와 함께 예약·commit 한다. 재시도는 같은 예약 key/hash 만 사용하고 기존 객체의 실제 hash 가 다르면 실패한다. 변환 결과가 달라지면 새 key 를 무한 생성하지 않고 TRANSFORM_RESULT_CONFLICT 로 중단한다. 외부 성공 후 DB 실패/worker 교체에도 예약 위치로 결과를 확인할 수 있다. 단순 Storage move 로 검증 파일과 지연 업로드를 혼동하지 않는다. 최종 MIME/크기/치수/hash 는 서버 검증값이며 FE 는 이 값으로 로컬 placeholder 를 교체한다.

준비 상태: `awaiting_upload → verifying → ready`, 일시 외부 장애는 verifying+retryAt/errorCode, 검증 실패는 failed. Unsplash 는외부조회 단계부터 verifying. terminal ready/failed 에서 새 worker 가 상태를 되돌리지 않는다. 사용자 취소는 화면 선택/hold 해제이며 이미 접수된 외부 처리를 취소 완료로 위조하지 않는다. AST-007 은 상태만 읽고 처리를 새로 만들지 않는다.

worker 는 actor→preparation 순서로 claim 후 leaseToken(UUID)/leaseUntil(30 초 초기값)을 기록한다. 한 외부 단계 10 초 예산, 실행 중 heartbeat 로 연장; 결과 확정은 동일 token·현재상태를 검사한다. lease 회수는 DB 결과 권한만 회수하므로 final key 불변/동일 hash 대조로 옛 작업의 외부 쓰기도 무해하게 한다. nextAttemptAt 은 1/5/30/300 초 최대간격의 초기 backoff, 자동 5 회 이후 stalled 오류를 반환하고 운영 재조정 대상으로 남긴다. 같은 확인 명령 재요청은 exhausted 작업을 자동 무한 실행하지 않고 동일 결과와 Retry 안내를 반환한다. 실패 검증 파일은 새 선택·새 준비가 필요하다.

일반 검증 실패는 preparation.failed·protection.released·asset.failed로 원자 종결하고, 준비 기한 초과는 failed·protection.expired·asset.failed로 종결한다. 두 실패 모두 final 참조를 만들지 않는다. 현재 ready의7일 보호만 만료한 경우에는 준비/자산을 실패로 바꾸지 않는다.

### 5.2 외부 사진

AST-001 빈 검색은 Unsplash 사진 목록, 값이 있으면 search/photos 다. NFC/trim 한 query 를 공급자에 전달한다. 현재 fixture 의 로컬 부분일치와 공급자 검색 관련도는 다르며 동일 검색결과를 보장하지 않는다. 후보에는 provider ID·image URL·작가명/프로필 URL·UnsplashURL·download_location 을 결속한 서버 서명 selectionToken 을 반환한다. 임의 host/path 입력은 받지 않는다. token 에는 actor·purpose/editor·providerID·만료 10 분을 결속한다(선택 capability 의 기술 수명). 만료는 다시 검색·선택, 이미 접수된 준비 replay 에는 token 만료를 소급 적용하지 않는다.

선택한 Unsplash 사진은 Storage 로 복사하지 않고 provider 이미지 URL 로 표시한다. 이름만 있는 FE credit 을 **사진가/Unsplash 링크까지 갖는 attribution**으로 확장하는 adapter 인계다. metadata 는 서버가 공급자에서 확인하고 본문 client credit 으로 바꿀 수 없다. 프로필 picker 는현재 camera/library 만이므로 Unsplash profile 준비는 400 이다.

선택 사용 기록은 준비 행이 소유하고 별도 worker가 처리한다. [§5.5](#provider-event)는 미전송이 입증된 실패와 결과 불명을 구분하고 claim·재시도·운영 종결을 정한다. metadata 준비/글 발행과 외부 집계의 성공은 별개다. 공급자 결과 조회나 멱등 키가 문서화되지 않은 상황에서 정확히 한 번 전달/집계를 보장하지 않는다.

Unsplash 영속 오프라인 저장은 공개 공식 자료만으로 허용을 확정하지 않았다. 반면 현재 공유 카드는 Unsplash 본문 사진을 넣지 않는 것으로 FE를 확인했다. [§5.6](#offline-sharing)의 자산별 인계와 CA-P03 완료 제한을 적용한다. 기능을 제거하거나 이미지 누락 상태를 전체 다운로드 성공으로 표시하지 않는다.

### 5.3 hold·참조·접근

hold 는 편집 세션 ID UUID·purpose·owner·version 과 자산 집합이다. 현재 문서뿐 아니라 Undo/Redo stack·제출 대기 snapshot 의 합집합을 보유한다. 부모 Save 의 결과 불명 동안 제출용 별도 hold 를 유지할 수 있다. 새로운 집합은 CAS PUT, 종료는 CAS DELETE로 terminal `released`를, 서버 임시 보유 만료는 `expired`를 남긴다. 동일 ID 를 새 세션에 재사용하지 않는다. 오래된 PUT이 해제 행을 활성화하지 못하며 늦은 DELETE가 새 hold를 해제하지 못한다.

**후속 선택:** hold의 갱신 가능한 30일 임대와 기기 복구 자료를 함께 도입한다([§5.4](#retention)). 화면 background/offline만으로 편집 이력을 지우지 않는다. 서버 임대 만료와 기기 파일/Undo 수명은 다르다. 준비의 보호를 처음 hold 나 profile/document 참조로 넘기는 transaction 은 부모 aggregate→preparation→asset 순서로 잠그고 protection=transferred 로 변경한다. 참조 확보와 보호 해제 사이 공백은 없다. 이후 실제 참조와 다른 active hold 가 보호 원본이다. 준비/hold version 은 보호 변화 시에도 증가한다. 아직 preparing 인 선택을 취소하면 준비 ID 를 세션에 남겨 terminal 확인 후 짧은 hold 를 생성·해제하여 명시 정리를 완료한다. PUT 결과 불명은 동일 PUT 을 확인한 뒤 확정 version 으로 DELETE 하며, 생성 전에 DELETE 부터 보내지 않는다. 네트워크 단절/앱 제거로 끝내 확인하지 못한 준비는 준비 기한과 보호 기한으로 회수한다. 실제 adapter의 기기 복구 보장 검증 전에는 자동 만료 worker를 활성화하지 않는다.

확정 참조는 profile.photo_asset_id 와 document_reference 다. 카탈로그의 bundled 이미지는 배포 manifest 의 정적 키로 개인 업로드 정리 대상이 아니다. 보관 이미지를 실제 Storage 로 옮길 때는 문서/소유자의 명시적 참조에 연결해야 하며 URL metadata 만 저장하고 GC 대상으로 남기지 않는다. 다운로드·구절 캡처는 기기 파일이며 별도 수명이다.

AST-004 는 context=`profile|story|draft|preparation`와 contextId 를 받아 해당 자산이 현재 참조에 포함되는지 확인한다. Story 는 현재 revision/정확 contentVersion, profile 은 현재 사진, 준비는 본인 자원이다. uploader 도 다른 사용자 context 의 접근권을 우회하지 않는다. private Storage read URL 은 초기 기술 수명 60 초와 expiresAt 을 반환하고 로그에서 제외한다. 권한 철회 이후 이미 발급된 URL 과 받은 bytes 의 즉시 회수는 보장하지 못한다. 새 발급은 현재 권한을 검사한다. Unsplash 의 공개 원본 URL 도 앱 차단으로 철회할 수 없다. 오프라인 권한은 media 가 별도 판정한다.

정리 worker는 local(camera/library) ready 자산에 최종 참조·active hold·active 준비 보호가 없을 때 asset lock 안에서 deleting 으로 전이한다. 새 attach 도 같은 asset lock 과 ready 검사를 사용하므로 먼저 정리가 확보되면 409 ASSET_NOT_ATTACHABLE 이다. 참조 조회는 lock 을 획득한 뒤 READ COMMITTED 의 새 statement snapshot 으로 수행하며 잠금 없는 refCount 캐시로 대체하지 않는다. deleteToken/deleteLeaseUntil(초기 30 초)로 claim 하고 외부 삭제 후 같은 token 만 결과를 확정한다. lease 만료 작업은 새 token 으로 회수하되 final key 를 재사용하지 않으므로 늦은 삭제가 새 파일을 지우지 못한다. 재시도는 준비와 같은 backoff/자동 5 회 예산이며 초과는 deleting+DELETE_STALLED 로 남겨 운영 재조정한다. 객체 없음은 삭제 성공, timeout 은 존재 재확인 후 재시도다. Storage API 로 삭제하고 managed schema 의 SQL DELETE 로 대신하지 않는다. staging 은 upload_not_after 뒤에 정리하되 이미 진행 중인 업로드가 뒤늦게 완료할 수 있으므로 예약 prefix inventory 로 고아를 반복 회수한다. 준비 실패의 예약 final 도 같은 방식으로 정리한다. 실제 객체 버전 보존 설정은 CA-E01 에서 확인한다.


<a id="retention"></a>

### 5.4 CA-T01 — 보존·자동 만료·오래된 요청

**이번 기술 선택이며 Medium의 보관 정책이 아니다.** 무제한 원문/응답 보관 대신 작은 중복 표식과 실제 파일을 구분한다. UUID v4에는 신뢰할 발급 시각이 없으므로 receipt를 며칠 뒤 삭제하는 것만으로 옛 요청을 안전하게 거절할 수 없다. 전체 명령용 발급 서버/서명 epoch 도입보다 현재 API를 유지하는 최소 표식 보존을 택한다. 비용은 표식 행의 증가이며 실제 크기/인덱스 측정은 CA-E01이다.

| 대상 | 보존·정리 기준 | 늦은 요청/조회 효과 |
| --- | --- | --- |
| SYS-01 계정4종·draft.save·hold.put/release | 기존 actor/kind/operation/target/hash/appliedVersion/completedAt만 AppUser ID 수명 동안 보존. 과거 본문·사진·프로필·토큰 응답 전문은 저장하지 않음 | 같은 키/hash는 과거 적용 version+현재값. 다른 hash는409. GC나 로그아웃으로 키 재사용 허용 안 함 |
| published draft·publish_receipt | Story/revision 및 소유 ID 수명에 맞춰 최소 terminal/결과 연결 보존. draft 본문/관계는 발행 transaction에서 해제 | 같은 발행 결과를 복구하고 늦은 save/다른 발행은 거절. 새 글 생성으로 대체 안 함 |
| hold | active는 마지막 승인 PUT 시각+30일. expiresAt 이전 새 operation/CAS PUT으로 갱신. GET/동일 operation replay는 연장 안 함 | 명시 release 또는 만료 후 item 제거, terminal ID/owner/session/purpose/version/시각 유지. 옛 PUT으로 부활 불가 |
| 준비 진행 | 생성+24시간까지 awaiting_upload/verifying. 시각은 DB 기준이고 재시도로 전체 기한을 재시작하지 않음 | 기한 경과는 failed/PREPARATION_EXPIRED. 같은 시작/확인 명령은 실패 결과만 조회. 새 선택은 새 준비 |
| ready지만 미인수 준비 | ready 시각+7일 임시 보호. 최초 hold/부모 참조 확정에서 transferred. GET/replay로 보호 연장 안 함 | active→expired 뒤 local 무참조 bytes만 GC 후보. 현재 참조/다른 hold는 보존 |
| local final·staging | final은 확정 참조·active hold·active 준비 보호가 모두 없을 때만 삭제. 만료 시각만으로 active 관계를 무시하지 않음. staging은 준비 종결 및 upload_not_after+15분 이후. 예약 final 실패 객체도 worker 종료/fence 확인 후 정리 | Storage 삭제와 DB 상태의 부분 실패는 기존 delete lease로 재확인. 키 재사용·삭제 후 ready 부활 없음 |
| 준비 명령·삭제 자산 표식 | ID/owner/purpose/hash/명령·상태/version 및 예약 키/검증 hash는 식별자 수명 동안 최소 증거로 유지. 외부 event 호출 자료는 sent의 completedAt+30일 또는 unknown/blocked의 firstFailedAt+30일 운영 종결 때 제거(§5.5) | 준비 상태 조회는 남고 정리된 파일은 unavailable. 같은 operation으로 새 파일/외부 event 생성 안 함 |
| Unsplash ready metadata | 바이트를 보관하지 않는다. 소유·원본ID·표시 URL/출처·치수는 같은 asset ID 수명 동안 유지하며 hold 만료만으로 삭제하지 않음 | 장기 중단한 편집 세션이 같은 자산에 새 hold를 만들 수 있다. 새로운 선택 event나 CDN 재호스팅을 만들지 않음 |

`AppUser ID 수명`은 로그아웃/토큰 만료/휴면이 아니라 해당 식별자와 업무 관계를 유효하게 복원할 수 있는 기간이다. 현재 계정 삭제 API는 범위 밖이므로 표식의 주기적 물리 purge를 도입하지 않는다. 이후 탈퇴/익명화에서 ID 영구 폐기·재사용 금지·백업 복구와 접근 차단을 함께 정해야 삭제할 수 있다. 결제 법정 보존 기간이나 사용자 활동 전체의 영구 보관을 이 표로 결정하지 않는다. Unsplash metadata도 임의 원문 검색 결과 전량 저장이 아니라 실제 선택한 자산만이다.

**기기 복구가 임대 도입의 필수 동반 계약이다.** local 사진은 삽입/프로필 선택 성공 전에 재업로드 가능한 검증 bytes와 hash·표시 metadata를 계정/편집 세션별로 확보한다. 새 선택은 원본 picker 자료를 검증하며, 서버 사진을 Undo 대상으로 쓰기 전에는 AST-004의 현재 접근으로 사본을 확보한다. 이미지만 보이는 decode cache나 만료 URL은 복구 자료가 아니다. 현재 문서·Undo/Redo·제출 중 snapshot 중 어느 하나라도 쓰는 동안 기기의 복구 자료를 자동 청소하지 않는다. 신규 사진의 원본 보유만으로 끝내지 않고 ready 후 서버의 검증된 final bytes/hash를 확보한 뒤 선택 성공을 확정한다. 이후 복구는 아래 동일 bytes 계약을 쓴다. 기기 저장 실패는 선택 준비 실패이며 기존 사진/문서를 보존한다. native는 OS가 임의 제거하는 cache만 믿지 않는 앱 전용 보관, Web은 살아 있는 편집 세션의 byte 소유가 검증된 adapter를 사용한다. 구체 SDK/경로와 OS 강제 종료·저장소 소실은 실제 구현 검증 대상이다.

기기 자료는 새 영구 초안/Undo 복원 기능이 아니다. 편집 세션 종료 시 마지막 로컬 참조를 해제하고, 앱 재시작에는 현재 FE처럼 서버 저장 초안에서 재개한다. 프로세스가 사라져 참조할 수 없는 기기 고아 자료는 다음 시작에서 정리한다. OS가 앱 데이터를 삭제하는 상황까지 복원 보장을 만들지 않는다. Unsplash는 오프라인 복구를 이유로 bytes 복사를 추가하지 않고 URL/출처/ID를 유지한다. CDN 자체의 가용성 실패는 기존 사진 재시도 처리다.

**갱신·복귀 순서:** foreground에서 마지막 확인 후24시간 또는 expiresAt까지24시간 이하이면 AST-005에 새 operation으로 현재 합집합을 보낸다. pending 쓰기와 같은 세션 큐에서 직렬화한다. 만료 시각 이상이면 갱신/새 attach 전에 terminal expired를 먼저 확정하며 동일 시각에는 만료가 우선이다. 만료 후 새 hold ID로 아직 ready인 자산을 보호한다. 이미 정리한 local 사진은 AST-002의 recoveryOfAssetId와 검증된 final bytes로 새 준비/새 asset을 만들고 세션 resolver의 alias를 교체한다. 재압축하지 않아 같은 사진의 품질/hash를 유지한다. Undo의 이미지 occurrence·텍스트·선택은 보존하며 다음 저장 문서는 새 asset metadata에 맞춰 새 document.version을 얻는다. 이전에 전송한 immutable operation payload는 바꾸지 않는다.

**복구 입력:** recoveryOfAssetId는 본인이 소유한 같은 purpose/origin의 local 자산을 가리킨다. 검증 이력/최종 hash가 있는 ready/deleting/deleted만 허용하고 타인/미검증/Unsplash는 거절한다. 기존 자산이 ready이면 새 hold로 재사용하는 것이 우선이지만 가용성 경합 때문에 복구 생성 자체는 ready에서도 허용한다. 실제 업로드 hash·MIME·크기·치수가 보존된 검증값과 일치해야 한다. 현재 보안 한도로 decode 재검증하되 손실 재압축·추가 회전은 하지 않는다. 새 final key에 같은 bytes를 쓰고 옛 asset/key를 부활시키지 않는다. origin·description·credit 등 자산 metadata는 원본의 검증값을 복사하고 문서의 description snapshot/occurrence/offset은 보존한다. asset ID/version만 새 결과로 매핑하여 저장의 metadata 검증을 통과시킨다. 신규 입력 검증/변환(version1)과 검증된 복구의 바이트 보존 분기를 구분한다. 불일치 또는 안전하게 재검증할 수 없는 파일은 RECOVERY_BYTES_MISMATCH/FILE_INVALID로 실패시키고 기존 화면/이력을 보존한다. 새 사용 event는 만들지 않는다. 이는 새 endpoint/테이블이 아닌 기존 준비의 선택 필드다. 원본을 매번 재압축하는 대안은 반복 복구 시 품질 저하 때문에 배제했다.

**제출 결과 불명:** 먼저 같은 operation의 결과를 확인한다. 성공이면 현재 서버 참조/버전을 채택하고 새 저장으로 중복 확정하지 않는다. 확정 실패/ASSET_NOT_ATTACHABLE이면 입력과 로컬 bytes를 보존해 새 준비 후 새 명령을 구성한다. 결과를 아직 모르면 복구한 사진이 있어도 기존 명령의 ID/payload를 바꾸거나 새 발행을 만들지 않는다. 아직 서버에 도착하지 않은 늦은 쓰기가 있더라도 새 명령의 CAS와 파일 attach 잠금이 충돌을 막으며 둘 다 성공해 서로 다른 버전으로 묵시 덮어쓰지 못한다.

**서버 worker:** 5분 간격·후보100개를 초기 운영값으로 삼되 처리 지연을 만료 연장으로 해석하지 않는다. 후보 조회 후 actor→hold/preparation→asset 순으로 한 aggregate씩 잠그고 DB 시각·version·참조를 재검사한다. 만료/갱신 시각은 잠금 획득 뒤 clock_timestamp()의 UTC 밀리초 값으로 평가하여 오래 기다린 transaction의 시작 시각을 사용하지 않는다. 만료와 Save가 경합하면 Save가 참조를 먼저 확정했을 때 그 파일은 남는다. worker가 보호를 먼저 끝냈어도 asset GC가 아직 확보되지 않았으면 새 정상 attach가 보호할 수 있다. GC는 §5.3처럼 asset만 잠그고 최신 statement로 참조를 읽는다. 카운트 캐시나 expiresAt만 보고 참조 파일을 삭제하지 않는다. version 상한으로 만료 전이가 불가능한 행은 보호를 유지하고 경보한다. 배치에서 해당 행을 건너뛰어 다른 만료 작업을 막지 않으며 운영 처리 전 강제 item 삭제를 하지 않는다.

준비24시간이 지나면 활성 lease를 fence하고 failed/보호 expired를 같은 transaction으로 확정한다. 늦은 worker는 성공을 반영하지 못한다. signed upload는 발급 전 `now+2시간+10초 <= 준비 기한`을 검사하고 불가하면409 UPLOAD_WINDOW_CLOSED로 새 선택을 안내한다. 만료된 준비에 capability를 재발급하지 않는다. 하루1회 staging/final의 제한된 prefix inventory를 페이지 처리해 늦게 생긴 객체도 현재 DB와 대조한다. Storage의 나이 기준 bucket 삭제 정책으로 final의 참조 검사를 우회하지 않는다. 준비/삭제 실패5회는 자동 반복을 멈추고 운영 경보/제한된 재처리를 남긴다.

이 24시간/7일/30일/15분은 업로드·사용 중 복구 여유와 무참조 bytes 비용을 분리하는 초기 기술값이다. heartbeat만 믿는 짧은 TTL, 모든 bytes의 무기한 보관, 서버 Undo 원문 저장을 대안으로 검토했으나 채택하지 않았다. 기간 단축은 이미 발급한 expiresAt을 소급 변경하지 않고 계약 버전/클라이언트 복구 검증 후 신규 임대부터 적용한다. 실제 복구 adapter 없이 자동 만료만 먼저 배포하는 것은 허용하지 않는다.

<a id="provider-event"></a>

### 5.5 CA-P02 — 외부 사용 기록의 전달·불명 결과

**공식 확인(2026-12-04):** [download endpoint](https://unsplash.com/documentation#track-a-photo-download)와 [선택 사용 기록 안내](https://help.unsplash.com/en/articles/2511258-guideline-triggering-a-download)는 사용 행동의 event 호출을 요구한다. 개별 event의 멱등 키/조회·취소 API는 확인한 문서에 제시되지 않았다. 사진 통계의 합계는 우리 event의 처리 증거가 아니다. 이를 공급자 내부에 기능이 절대 없다는 단정으로 확장하지 않는다.

앱은 AST-002의 검증된 실제 선택 하나당 준비와 event 근거 하나를 원자적으로 만든다. 검색/미리보기/동일 시작 replay/저장·발행 replay/Undo·hold 복구는 새 event가 아니다. 다른 실제 선택에는 새 preparation이 가능하다. 선택 이후 취소도 이미 전송한 사용 기록을 취소했다고 하지 않는다. 공급자 GET이 효과를 일으키므로 일반 GET 자동 재시도·HTTP proxy retry/cache를 이 endpoint에 적용하지 않는다. download_location의 허용 HTTPS host/path와 원래 query를 보존하고 서버 인증 헤더를 사용한다.

| 관찰 | DB 전이·후속 처리 |
| --- | --- |
| pending | nextAttemptAt 도달·attempts<5에서 event 전용 claim token/startedAt/attempt를 저장한 뒤 transaction 밖에서 호출(10초 예산). 준비가 ready/failed여도 이미 접수한 선택 event는 별도 처리 |
| DNS/TLS 등 요청 미전송이 입증됨 | pending으로 되돌려1/5/30/300초 backoff, 총5회까지. SDK/프록시가 전송 여부를 보장하지 못하면 이 분류를 쓰지 않음 |
| HTTP200 확인 | 같은 token으로 sent·completedAt. 응답 URL은 표시/추가 다운로드에 사용하지 않음. DB 기록만 실패하면 HTTP를 다시 보내지 않고 같은 token의 DB 확정을 재시도 |
| 요청 일부 전송·timeout·5xx·worker 소실 | unknown. 새 worker가 event를 다시 보내지 않음. 전송 전 crash도 입증할 자료가 없으면 unknown |
| 명확한4xx/429 또는 미전송5회 소진 | blocked·안전한 오류/허용 재시도 시각 기록. 미접수 근거와 원인 수정이 확인되고 attempts<5일 때만 운영 재큐잉. 단순4xx라는 이유로 미집계를 보장하지 않음. 429의 Retry-After 이전 금지, 한 event의 총5회 예산은 수동 처리에서도 초기화하지 않음 |
| sending 시작30초 경과 | 같은 token의 unknown으로 전환. 기존 실행자가 뒤늦은200을 확실히 가진 경우 closedAt/purgedAt이 null인 원래 token에 한해 sent 기록 가능. 재claim/추가 HTTP 호출 아님 |
| unknown/blocked 운영 종결 | 발생 즉시 경보, 다음 운영 점검(목표1영업일)에서 비밀 없는 식별자/시각/status 검토. event 확인 API가 없으면 unknown을 sent로 고치지 않음. 최초 실패 firstFailedAt+30일에 아직 unknown/blocked이면 unconfirmed 종결 표식·종결 시각을 남기고 재전송 자료를 같은 transaction에서 정리 |

보존: firstFailedAt은 최초 미전송 실패/unknown/blocked에서 한 번 정하고 후속 재시도에 변경하지 않는다. sent는 completedAt+30일에 호출 자료를 정리한다. unknown/blocked는 firstFailedAt+30일 종결과 동시에 정리하며 추가30일을 기다리지 않는다. provider_selection·claim token·nextAttemptAt만 제거하고 명령 ID/hash·state·attempts·최초 실패/완료/종결/정리 시각은 유지한다. 준비의 metadata 처리가 아직 진행 중이면 자료 purge를 지연하고 준비24시간 만료가 먼저 종결되도록 한다. 장기 worker 중단으로 pending이 생성+30일을 넘긴 경우에는 전송 없이 blocked/EVENT_DISPATCH_EXPIRED로 전환하고 즉시 경보하되 첫 실패부터30일의 같은 종결 규칙을 쓴다. pending 상태에서 호출 자료만 삭제하는 경로는 없다. event 상태 변경은 preparation.version과 사용자용 준비 오류/보호 기한을 바꾸지 않는다(내부 claim CAS로 통제).

unknown의 수동 재전송도 기본 금지다. 공급자가 해당 event의 미접수 또는 중복 안전성을 확인한 근거가 생겼을 때만 별도 계약 재검토 후 허용한다. 자동 최소1회 전달과 중복 집계 금지를 동시에 보장할 수 없으므로 **잠재적으로 전달된 호출의 재전송을 중단하고 불명을 보존**한다. 영구 실패를 성공으로 숨기지 않으며 글 발행/사진 준비를 외부 집계 복구와 묶어 재실행하지 않는다. CA-P02의 앱 복구 알고리즘은 이 한계까지 포함해 설계되었다. 실제 전달률·production 승인·timeout 분류 검증은 CA-P01/CA-E01에 남는다.

<a id="offline-sharing"></a>

### 5.6 CA-P03 — 오프라인·공유에 전달하는 조건

**재현 기준 보완(2026-12-05):** [최신 사용자 결정](../../PROJECT_SCOPE.md#medium-official-fallback-20261205)에 따라 FE·보관 medium에서 확인한 다운로드 동작을 유지하고 미수록 내용은 Medium 공식 문서로 보완한다. [Create and manage lists](https://help.medium.com/hc/en-us/articles/214993247-Create-and-manage-lists)(2026-12-05 확인)는 목록의 오프라인 다운로드와 같은 버튼을 통한 사본 제거를 설명한다. 따라서 이 기능의 채택 여부는 확정이다. 해당 안내에는 우리 앱의 Unsplash API 이미지 사본 허용·통지/삭제 조건이 없어 CA-P03은 그 적용 조건만 남는다. [영역4 근거 대조](MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205)와 같은 사안이며 사용자에게 다운로드 정책을 다시 고르게 하지 않는다.

**공식 확인(2026-12-04):** [API Terms §6/§8](https://unsplash.com/api-terms), [Hotlinking 안내](https://help.unsplash.com/en/articles/2511271-guideline-hotlinking-images), [일반 License](https://unsplash.com/license)를 함께 읽었다. 일반 라이선스의 다운로드/수정 허용만으로 API의 직접 URL 사용·event·출처 의무가 없어지는 것은 아니다. Hotlinking 안내에는 창작 합성 결과의 예외와 별도 인프라 협의 경로가 있지만, 우리 앱의 원본 사진 영속 오프라인 표시까지 자동 허용한다는 근거는 확인하지 못했다. 공개 문서 검토이며 개별 사용 승인/법률 판정이 아니다.

**현재 캡처의 범위를 바로잡았다.** [ShareCard](../../../FE/src/features/sharing/ShareCard.tsx)는 제목/구절·색상·작성자 avatar를 캡처하며 본문/표지 사진을 받지 않는다. [프로필 사진](../../../FE/src/features/profile/profilePhotoPicker.ts)은 camera/library이고 Unsplash profile은 AST-002에서 거절한다. 그러므로 현재 SHARE-004를 Unsplash 본문 이미지 허용 대기로 묶지 않는다. 실제 avatar와 bundle의 출처·저장 권한/OS 검증은 그대로 필요하다. 기사 전체 캡처·사진 단독 저장을 새로 추가하지 않는다.

| 자료/행동 | 소유 영역으로 넘길 조건 |
| --- | --- |
| local 사용자 사진의 오프라인 사본 | 현재 접근·Member/Friend·content/asset version·hash·완전성 검증 후 media가 기기 저장. 서버 GC와 이미 받은 개인 사본의 수명은 별개 |
| bundle | 배포 자산의 검증된 사용 근거와 manifest 키로 처리. 보관 캡처가 있다는 이유만으로 운영 사용권을 확정하지 않음 |
| Unsplash 온라인 표시 | 공식 CDN URL/출처 연결 유지. OS의 일반 HTTP cache는 영속 오프라인 완료의 증거가 아님 |
| Unsplash 원본의 영속 오프라인 표시 | 공급자 확인 전 rightsStatus=unverified. MED-004/005는 필요한 사진이 미확인인 글을 완전 완료로 표시하지 않고 ASSET_OFFLINE_RIGHTS_UNVERIFIED로 미완료 이유를 전달. 이미 받은 허용 사본/사용자 Retry·remove는 보존 |
| 현재 공유 카드 | 본문 사진은 포함하지 않음. 작성자 avatar와 접근을 확인한 뒤 기존 캡처/권한 거부/임시파일 해제 계약 적용. 공급자 예외를 추측해 새 사진 합성 기능을 만들지 않음 |

assets→media port는 `assetId/version/origin/attribution`과 `offlineDisposition: eligible|providerConfirmationRequired`, `evidenceRef:string|null`을 전달한다. local은 해당 접근 검증 후 eligible, unsplash는 확인 전 providerConfirmationRequired다. 이 값은 다운로드 완료나 멤버십 자격이 아니며 assetMetadata의 온라인 공개 응답에 불필요하게 권한 정책을 확장하지 않는다. media가 별도 manifest·현재 권한·완전성을 함께 판정한다. 최종 MED DTO는 영역4에서 작성한다.

CA-P03의 **남은 확인 질문은 공급자 대상**이다: (1) CDN URL로 얻은 원본을 앱 전용 기기에 보관하여 네트워크 없이 읽는 사용 허용, (2) offline view/download 통지의 빈도·재연결 전달·출처 표시, (3) 삭제·접근 종료 시 사본 처리, (4) 별도 beacon/계약 필요 여부. 확인된 공식 설명 또는 우리 사용 사례에 대한 공급자 답변과 적용일을 evidenceRef로 남겨야 해소한다. 공개 문서만으로 답을 만들어내거나 사용자 제품 결정으로 돌리지 않는다. 이번에 메일/문의는 발송하지 않았다. 다음 목록·소통·탐색·현재 공유 설계는 진행 가능하고 Unsplash 포함 영속 오프라인의 구현 완료/출시 판정만 제한된다.

<a id="catalog"></a>

## 6. 카탈로그·계정·다른 영역 인계

토픽은 온보딩·관심사·발행에서 같은 UUID 사전을 사용한다. 온보딩의 최소 3 개는 현재 Follow 관계를 검사하는 ACCOUNT 계약이며 발행의 0~5 개와 다르다. CNT-008 은 발행 검색 전용이다. Explore 의 NFC·단어별 AND 검색과 합치지 않는다. 사전 변경은 신뢰된 import application 이 수행한다. 사용자용 관리 화면은 추가하지 않으며 fixture 이름·순서를 실제 운영 권한이나 사용자 활동으로 복사하지 않는다.

Publication 자격 철회와 발행은 같은 Publication→access 잠금 규약을 사용한다. 목록 조회 성공이 발행 시점의 권한을 보장하지 않는다. 자격이 철회되면 기존 화면에서 다시 선택할 수 있도록 오류를 반환하며 서버가 자동으로 Publication 을 지우고 개인 글로 발행하지 않는다. 최초 권한을 부여할 실제 계정의 매핑은 CA-E02 운영 자료이며 새 제품 정책 질문이 아니다.

멘션은 writer 만 조회한다. 기존 directory 의 순서는 mention_directory 배치로 이식하고 새 회원은 가입 시각·UUID 순으로 뒤에 연결한다. 이름은 중복 가능하며 신원을 대체하지 않는다. handle 이 없으면 ID 문자열을 사용한다. 기존 멘션 이름 snapshot 은 프로필 변경 때문에 본문 offset 이 달라지지 않도록 보존한다. 프로필 이동은 현재 사용자 ID 로 하며 삽입·자동 저장만으로 알림을 만들지 않는다.

| 경계 | 이번에 제공하는 계약 | 다음 영역의 책임 |
| --- | --- | --- |
| account 사진 | attach(actor,assetId,purpose=profile), 정렬된 asset 잠금, 준비 보호 이전, 현재 profile 참조 조회 | 최종 Save 는 ACCOUNT 가 소유. Facebook P01 과 독립 |
| 온보딩 | 토픽 ID·활성 여부·사전 fingerprint | Follow 부분 성공·최소 3 개·단계 전이는 account/community. 사전 snapshot 으로 기존 관계 삭제 금지 |
| 목록·소통 | storyId/revisionId/contentVersion, SelectionDocument, 현재 접근 조회 | 구절 검증·차단·읽기 기록·목록 Undo·박수·응답의 전체 상세는 영역 3 |
| 탐색 | public/unlisted, 발행 시각·작성자·Publication·토픽·선정 원본 | 공개 탐색에서 초안/Unlisted 제외, 개인 필터·정렬·count·DIS DTO 는 영역 3 |
| 멤버십·미디어 | memberOnly 표시와 entitlement 의 분리, 불변 본문·asset version·출처 | 듣기·다운로드·복원 혜택 유지. §5.6의 offlineDisposition을 T06 manifest에 반영 |
| 알림·통계 | 발행 receipt 의 stable event ID 와 명시적 contentVersion | 수신자·outbox 최종 컬럼·View/Read 정의는 영역 5. 본문 GET 과 분리 |

<a id="choices"></a>

## 7. 이번 기술 선택과 대안

| ID | 선택·이유 | 주요 대안·영향 |
| --- | --- | --- |
| CA-D01 | 최신 Draft JSONB 와 정규 참조를 함께 저장한다. 자동 저장마다 revision 을 만들지 않는다. | 블록별 테이블보다 원자 snapshot 이 현재 전체 저장 계약에 맞다. 문서 검증과 참조 대조는 필수다. |
| CA-D02 | 서버 storedVersion CAS 와 편집 version 을 분리한다. | 편집 version 만 쓰면 여러 기기의 같은 숫자를 구별하지 못한다. FE source adapter 이행이 필요하다. |
| CA-D03 | 발행 후 draft payload 를 해제하고 terminal ID·receipt 를 보존한다. | 행 전체 삭제는 늦은 저장의 부활 위험이 있다. 원문을 중복 보관할 필요는 없다. |
| CA-D04 | 불변 revision·복합 deferred FK·표현 ID 를 사용한다. | nullable current revision 보다 commit 의 완결성을 강제한다. 실제 PostgreSQL/JPA flush 검증이 필요하다. |
| CA-D05 | private staging→검증→서버 전용 final 객체를 사용한다. | 직접 공개 업로드는 초안 노출, 검증 전 바이트 공개는 메타데이터 노출·변경 위험이 있다. |
| CA-D06 | Unsplash hotlink·출처·선택 사용 기록을 구분하고 불명 재전송을 막는다. | 정확히1회 집계는 보장하지 않는다. 공급자 등록/실제 전달 및 영속 오프라인 허용 확인은 별도. §5.5/5.6 참조. |
| CA-D07 | 준비 행이 worker/event 상태를, asset 행이 cleanup 상태를 소유한다. | API 마다 잡 테이블을 만들지 않는다. 별도 queue 를 쓰더라도 DB 상태를 원본으로 유지한다. |
| CA-D08 | 30일 갱신 임대와 세션 기기 복구를 함께 설계한다. | heartbeat만으로 offline Undo를 삭제하지 않는다. 실제 adapter 검증 전 자동 만료 활성화 금지. §5.4 참조. |
| CA-D09 | keyset·사전 fingerprint·명시적 선정 순서를 사용한다. | fixture 페이지 크기나 무제한 전체 조회를 서버 정책으로 강제하지 않는다. 선택 ID 와 현재 사전의 별도 대조가 필요하다. |
| CA-D10 | 보관 표현 JSON 과 typed FK 를 구분한다. | 업무값을 범용 EAV 에 넣지 않는다. 미수록 원문·고정 표시 숫자를 실제 활동 집계로 바꾸지 않는다. |
| CA-D11 | 미상 발행일은 null, publishedLabel 은 원문 표시로 둔다. | 날짜 label 로 가짜 timestamp 를 만들지 않는다. 작성 발행은 시각 필수이며 날짜 정렬의 NULLS LAST 를 명시한다. |
| CA-D12 | 명령 최소 표식을 식별자 수명 동안 유지하고 호출 자료/파일만 기한에 맞춰 정리한다. | 임의 receipt TTL보다 옛 UUID 요청 차단을 우선. 행 증가 비용과 미래 탈퇴·ID 폐기 검토가 필요하다. §5.4 참조. |
| CA-D13 | local 복구는 recoveryOfAssetId·검증 final bytes로 새 자산을 만든다. | 매번 재압축하는 대안은 품질 저하, 옛 key 부활은 늦은 삭제 충돌이 있어 배제. 원본 FK/hash와 기기 자료 확보 비용이 추가된다. |
| CA-D14 | event는 입증된 미전송만 제한 재시도하고 불명은 재전송하지 않는다. | 무조건 at-least-once 전송은 중복 집계 위험. 전달 여부를 모르는 event가 남을 수 있고 운영 경보/공급자 연동 검증이 필요하다. §5.5 참조. |

<a id="evidence"></a>

## 8. 근거와 공식 확인

확인일: 2026-12-04. 코드와 테스트의 기대 동작을 읽고 문서에 대조했다. 이번에 앱 테스트·에뮬레이터·외부 계정을 실행하지 않았고 과거 통과 기록을 이번 실행 결과로 세지 않는다. 보관 분석의 관찰과 미수록 분기를 읽었으며 원본 이미지를 새로 시각 검증한 것은 아니다.

| 근거 | 대조 내용 |
| --- | --- |
| [editorModel](../../../FE/src/features/editor/editorModel.ts), [draftSource](../../../FE/src/features/editor/draftSource.ts), [session](../../../FE/src/features/editor/createDraftSession.ts), [draft tests](../../../FE/src/features/editor/draftSession.test.ts) | v3·UTF-16·사진 placeholder·600ms 저장·최초 빈 값·실패 입력·버전·재개 |
| [publishing](../../../FE/src/features/editor/publishing.ts), [발행 검사](../../../FE/src/features/editor/publishing.test.ts), [토픽](../../../FE/src/features/editor/PublishTopics.tsx) | 0~5 개·선택 취소·모의 Publication·유실·Unlisted·초안 종결 |
| [image source](../../../FE/src/features/editor/imageSource.ts), [기기 사진](../../../FE/src/features/editor/createDeviceEditorImageSource.ts), [수명 검사](../../../FE/src/features/editor/createDeviceEditorImageSource.test.tsx), [프로필 사진](../../../FE/src/features/profile/profilePhoto.ts) | fixture 검색과 실제 picker, hold·문서·Undo, 제출 후 Close·늦은 선택 |
| [읽기 타입](../../../FE/src/features/article/types.ts), [설명](../../../FE/src/features/article/explanationTypes.ts), [선택](../../../FE/src/features/highlights/selectionDocument.ts), [발행 선택](../../../FE/src/features/editor/publishedSelection.ts), [선택 검사](../../../FE/src/features/editor/publishedSelection.test.ts) | 본문 종류·facts/interpretation·정확 범위·번호·emoji·사진 경계 |
| [발행 분석](../../../medium/flows/Home/Publishing%20a%20story/ANALYSIS.md), [서식](../../../medium/flows/Home/Publishing%20a%20story/Changing%20text%20format/ANALYSIS.md), [멘션](../../../medium/flows/Home/Publishing%20a%20story/Mentioning%20a%20user/ANALYSIS.md), [초안](../../../medium/flows/Home/Publishing%20a%20story/Drafts/ANALYSIS.md), [토픽](../../../medium/flows/Home/Publishing%20a%20story/Adding%20topics/ANALYSIS.md) | 단계별 입력·컨트롤·관찰·미수록 분기. 실제 서버 동작의 증거와 구분 |
| [토픽 상세](../../../medium/flows/Explore/Topic%20detail/ANALYSIS.md), [큐레이션](../../../medium/flows/Explore/Topic%20detail/Browse%20curated%20list/ANALYSIS.md), [프로필](../../../medium/flows/Profile/Editing%20profile%20information/ANALYSIS.md) | 관련 토픽은 계층과 다름, 미리보기/목록 순서, 사진 선택/최종 Save |
| [Supabase signed upload](https://supabase.com/docs/reference/javascript/storage-from-createsigneduploadurl), [uploadToSignedUrl](https://supabase.com/docs/reference/javascript/storage-from-uploadtosignedurl), [업로드](https://supabase.com/docs/guides/storage/uploads/standard-uploads) | 업로드 서명 2 시간·서명 생성 시 upsert 제어·6MB 초과 resumable 권장. 앱의 6MiB 는 초기 기술값이며 실제 프로젝트 한도 확인이 아님 |
| [Storage 접근](https://supabase.com/docs/guides/storage/security/access-control), [버킷](https://supabase.com/docs/guides/storage/buckets/fundamentals), [삭제](https://supabase.com/docs/guides/storage/management/delete-objects) | private/public·서명 권한 경계·API 삭제. 실제 bucket/RLS·버전 보존 설정은 미확인 |
| [Unsplash API](https://unsplash.com/documentation), [선택 사용 기록](https://help.unsplash.com/en/articles/2511258-guideline-triggering-a-download), [출처](https://help.unsplash.com/en/articles/2511315-guideline-attribution) | hotlink·선택 event·사진가/Unsplash 링크. 실제 키·production 승인·불명 event·오프라인 조건은 미확인 |
| [PostgreSQL 제약](https://www.postgresql.org/docs/current/ddl-constraints.html), [잠금](https://www.postgresql.org/docs/current/explicit-locking.html) | NOT NULL·unique·FK·행간 CHECK 한계, NO KEY UPDATE/KEY SHARE 호환. 실제 DB 버전·DDL 적용 검증이 아님 |

후속 공식 확인(2026-12-04): [download event endpoint](https://unsplash.com/documentation#track-a-photo-download), [선택 통지](https://help.unsplash.com/en/articles/2511258-guideline-triggering-a-download)는 event의 효과/호출 시점 근거다. 문서에서 event별 조회/멱등 키를 확인하지 못했다는 한계와 앱의 재시도 선택을 구분했다. [Hotlinking](https://help.unsplash.com/en/articles/2511271-guideline-hotlinking-images), [API Terms §6/8/9](https://unsplash.com/api-terms), [일반 License](https://unsplash.com/license)를 대조해 합성 예외와 원본 오프라인 허용을 동일하게 보지 않았다. [서명 업로드2시간](https://supabase.com/docs/reference/javascript/storage-from-createsigneduploadurl)과 [Storage API 삭제](https://supabase.com/docs/guides/storage/management/delete-objects)는 수명 경계의 공급자 근거이며 우리 프로젝트의 실제 설정을 확인한 것이 아니다.

후속 FE 근거: [사진 수명 검사](../../../FE/src/features/editor/createDeviceEditorImageSource.test.tsx), [프로필 사진 검사](../../../FE/src/features/profile/profilePhoto.test.ts), [공유 입력](../../../FE/src/features/sharing/articleShareTarget.ts), [공유 시 프로필 대체](../../../FE/src/features/sharing/ShareSheet.tsx), [현재 카드](../../../FE/src/features/sharing/ShareCard.tsx), [다운로드 사본/실패 검사](../../../FE/src/features/downloads/publishedDownload.test.ts). 본문을 읽은 대조이며 테스트 실행 결과가 아니다.

<a id="acceptance"></a>

## 9. 수용 기준·후속 검증 시나리오

개별 API 의 수용 기준과 함께 이후 실제 PostgreSQL·adapter 검사에 사용한다. 이번 검토는 문서·코드의 계약 대조다.

| ID | 정상 판정·실패 주입 조건 | 품질 연결 |
| --- | --- | --- |
| CA-AC01 | guest/public/unlisted/memberOnly·A/B 초안/사진·잘못된 JWT·차단 조회 실패에서 권한 우회 없음 | NFR-001/009 |
| CA-AC02 | 빈 신규 미저장→600ms 저장→기존 빈 저장→Close flush 세 선택→재개. Undo100 그룹·IME 와 서버 영속 구분 | NFR-002/004/006 |
| CA-AC03 | 두 기기의 같은 저장 version·다른 편집 version, 낮은 version·같은 version 의 다른 내용·늦은 응답·A→B→A | NFR-003/004 |
| CA-AC04 | 저장/발행 commit 직후 유실·동일/다른 명령 경합. story/revision/refs/receipt/terminal 의 원자성 | NFR-003/007 |
| CA-AC05 | emoji·한글·LF·번호 목록·동명이인/이름 변경. 사진/구분선 교차 구절 거절 | NFR-005/006 |
| CA-AC06 | 사전 실패·선택 ID 가 페이지 밖·5/6 토픽·Publication 철회 경합·검색 정규화 구분 | NFR-001/004/008 |
| CA-AC07 | 잘못된 MIME·decode·size/pixel·hash·위치 metadata·부분 업로드·서명 유실 | NFR-005/007 |
| CA-AC08 | 늦은 worker·외부 성공 후 DB 실패·고정 final key·지연 staging 고아·준비 성공 후 파일 정리 | NFR-003/005/008 |
| CA-AC09 | hold 교체/해제 역순·Undo 에만 남은 파일·제출 후 Close·프로필 rollback·참조/GC 경합 | NFR-003/005 |
| CA-AC10 | 잘못된 context·타인 준비·URL 만 아는 private 읽기·URL 만료/재발급·철회 지연 | NFR-001/005 |
| CA-AC11 | Unsplash0 건/429/키 없음·선택 token 변조/만료·hotlink/출처·event unknown 유지 | NFR-004/007/009 |
| CA-AC12 | 변동 초안 목록의 중복·새로고침, 사전 변경 cursor, 긴 문서·큰 사진·실제 EXPLAIN/잠금 예산 | NFR-008 |
| CA-AC13 | 사진 준비·권한·background 복귀, Android back/iOS swipe. source 변경 영향 범위만 재검증 | NFR-006/009 |
| CA-AC14 | 보관 missing·고정 강조와 개인 상태 분리, 일반 written 에 4 수준 AI 생성 없음 | NFR-002/009 |
| CA-AC15 | 30일 offline Undo/프로필 복귀→만료 hold→새 hold/동일 final bytes 복구. alias·hash·텍스트 유지, 타인 복구 거절 | NFR-003/005/006 |
| CA-AC16 | 준비24h/보호7d/hold30d 경계의 Save·갱신·GC, 오래된 worker/서명/요청 replay, version 상한과 staging 지연 객체 | NFR-003/005/008 |
| CA-AC17 | event 전송 전 crash/부분 전송/200 후 DB 실패/4xx/429/늦은200/5회 소진/30일 purge. 추가 전송·가짜 sent 없음 | NFR-003/007/009 |
| CA-AC18 | local·bundle·Unsplash별 offlineDisposition, 필요한 이미지 미확인 시 다운로드 전체 완료 금지. 현재 카드에 본문 사진 유입 없음 | NFR-005/009 |

<a id="open-items"></a>

## 10. 잔여·완료 제한·다음 작업

| ID·분류 | 남은 사항·영향 | 완료 조건·담당 |
| --- | --- | --- |
| CA-T01 / 공통 T08 기술 | 현재 계정/콘텐츠/사진의 최소 표식·준비/hold 만료·복구 계약은 §5.4로 해결 | 실제 adapter·경합·정리 worker 검증은 CA-E01. 다른 영역의 T08까지 완료한 것은 아님 |
| CA-P01 공급자 | 실제 Unsplash 등록/한도·Storage 서명/제약 | 선택 환경의 설정·호출 검증. 키는 문서에 기입하지 않음 |
| CA-P02 기술·공급자 경계 | 공식 지원 한계 안의 전송·불명·종결 알고리즘은 §5.5로 해결 | 정확히1회 집계 보장은 없음. 실제 통신 분류/운영 경보는 CA-P01/CA-E01 검증 |
| CA-P03 공급자·영역 인계 | 현재 SHARE-004는 본문 사진 미포함으로 해소. Unsplash 영속 오프라인은 공식 사용 허용 확인 잔여 | §5.6의 공급자 질문/evidenceRef 충족 전 해당 이미지의 오프라인 전체 완료 불가. 사용자 제품 결정 대기 아님 |
| CA-E01 실제 환경 | 미연결 Supabase의 bucket/RLS/server role·한도·변환·SDK·실제 PG 제약·worker 복구·DB 시각 경계, 기기 final bytes/alias 복구, event 전송 분류/경보 | 구현 후 CA-AC15~18 포함 격리 환경 검증. 복구 adapter 검증 전 자동 만료 활성화 금지. 문서 검사로 대체 불가 |
| CA-E02 운영 자료 | 초기 토픽/Publication 자격·보관 작성자와 날짜·source bundle 이관 | 실제 계정에 대한 검증된 seed/import. 새 제품 정책 질문이 아님 |
| 계정 P01 기존 기술 | Facebook handoff·마지막 로그인 수단·복구 | ACCOUNT 의 미완료 유지. 콘텐츠 상세는 독립 진행 |
| T-PORT 부분 해소 | 사진 attach/정리 잠금·토픽 공통 ID·발행 자격 | 계정의 영향 항목 재검토. Follow/block/DIS 전체 query·MEM/NOT 최종 연결은 다음 영역 |

현재 근거에서 새 제품 선택을 요구할 사용자 질문은 없다. 실제 운영 권한 대상·공급자 계정·출시값은 후속 구성 자료이며 모의 계정으로 대신 확정하지 않는다. 다음 독립 영역은 **목록·소통·탐색·공유**다. 이번 카탈로그·SelectionDocument·현재 접근 port 를 양방향으로 대조한다. 전체 DDL/OpenAPI 통합과 서비스 6 단계 검토는 전체 영역 작성 후에 진행한다.

**영역4 오프라인 대조(2026-12-04):** [MED-004/005](MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-004)의 전체 자산/본문 hash·서명 grant·기기 부분 복구에 CA-P03을 연결했다. Unsplash 공개 공식 자료 재확인 뒤에도 영속 허용은 미확인이고 해당 사진을 제외한 전체complete는 금지다. CA-T01 사진 임대와 거래/음원/기기 사본 수명은 별개, CA-P02의 unknown 제한 재처리와 현재 공유 카드의 본문사진 제외를 유지한다.
