# 콘텐츠·카탈로그·사진/파일 DB·API 상세 설계

기준일: 2026-12-04 · 입력 HEAD: `5405fd5` · 상태: 작성·별도 대조 검토 수행. 기능17행 중14행 계약 대조 완료·3행 기술/공급자 조건부.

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

**T08 제한:** receipt·종결 draft·종결 hold·준비 명령의 증거 purge 와 키 재사용 거절 기간은 아직 전체 공통 기술 과제다. 이번에는 TTL 을 추측하여 지우지 않는다. 구현 전 보존/만료 거절을 확정해야 하며 자동 purge 비활성 상태를 무기한 개인정보 보관 정책 승인으로 표현하지 않는다. 독립된 성공·충돌·명시 해제 계약은 이 기간과 무관하게 설계한다.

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

### 5.2 외부 사진

AST-001 빈 검색은 Unsplash 사진 목록, 값이 있으면 search/photos 다. NFC/trim 한 query 를 공급자에 전달한다. 현재 fixture 의 로컬 부분일치와 공급자 검색 관련도는 다르며 동일 검색결과를 보장하지 않는다. 후보에는 provider ID·image URL·작가명/프로필 URL·UnsplashURL·download_location 을 결속한 서버 서명 selectionToken 을 반환한다. 임의 host/path 입력은 받지 않는다. token 에는 actor·purpose/editor·providerID·만료 10 분을 결속한다(선택 capability 의 기술 수명). 만료는 다시 검색·선택, 이미 접수된 준비 replay 에는 token 만료를 소급 적용하지 않는다.

선택한 Unsplash 사진은 Storage 로 복사하지 않고 provider 이미지 URL 로 표시한다. 이름만 있는 FE credit 을 **사진가/Unsplash 링크까지 갖는 attribution**으로 확장하는 adapter 인계다. metadata 는 서버가 공급자에서 확인하고 본문 client credit 으로 바꿀 수 없다. 프로필 picker 는현재 camera/library 만이므로 Unsplash profile 준비는 400 이다.

선택 사용 기록은 준비 행에 pending→sending→sent|unknown 으로 기록한다. 별도 event worker 가 pending 행을 token/started_at 과 함께 claim 한 뒤 download_location 을 호출한다. 준비가 ready 여도 이 worker 의 대상이며 사진 파일 요청과 다른 사건이다. 결과 DB 확정은 같은 event token 으로 제한한다. sending 이 호출 예산을 넘기면 unknown 으로 보수적으로 전환하고 자동 재전송하지 않는다. 공급자의 idempotency key/결과 조회 지원을 확인하지 못했기 때문이다. timeout 뿐 아니라 응답 성공 후 DB 기록 실패도 unknown 재조정 대상이다. metadata 가 확인되면 UI 준비는 완료할 수 있으나 event unknown 처리의 완결은 CA-P02 다. 즉시 자동 exactly-once 를 주장하지 않고 production adapter 승인 전 공급자와 재조정 방식을 확인한다.

Unsplash hotlink/출처 의무와 MEDIA-003 의 실제 영속 오프라인 이미지 보관·공유 캡처의 공급자 허용 범위는 **CA-P03**에서 별도 확인한다. 지금 임의 재호스팅 허가나 모든 사진 offlineReady=true 를 반환하지 않는다. 기능을 제거한 것이 아니며 media 상세의 완료 제한이다.

### 5.3 hold·참조·접근

hold 는 편집 세션 ID UUID·purpose·owner·version 과 자산 집합이다. 현재 문서뿐 아니라 Undo/Redo stack·제출 대기 snapshot 의 합집합을 보유한다. 부모 Save 의 결과 불명 동안 제출용 별도 hold 를 유지할 수 있다. 새로운 집합은 CAS PUT, 종료는 CAS DELETE 로행 terminal `released`를 남긴다. 동일 ID 를 새 세션에 재사용하지 않는다. 오래된 PUT 이해제 행을 활성화하지 못하며  늦은 DELETE 가새 hold 를 해제하지 못한다.

**현재 선택: 명시적 release 까지만 확정하고 비활동 만료/자동 purge 는 T08 로 인계한다.** 화면이 background/offline 인 시간만으로 Undo 파일을 삭제하지 않는다. 준비의 보호를 처음 hold 나 profile/document 참조로 넘기는 transaction 은 부모 aggregate→preparation→asset 순서로 잠그고 protection=transferred 로 변경한다. 참조 확보와 보호 해제 사이 공백은 없다. 이후 실제 참조와 다른 active hold 가 보호 원본이다. 준비/hold version 은 보호 변화 시에도 증가한다. 아직 preparing 인 선택을 취소하면 준비 ID 를 세션에 남겨 terminal 확인 후 짧은 hold 를 생성·해제하여 명시 정리를 완료한다. PUT 결과 불명은 동일 PUT 을 확인한 뒤 확정 version 으로 DELETE 하며, 생성 전에 DELETE 부터 보내지 않는다. 네트워크 단절/앱 제거로 끝내 확인하지 못한 방치 준비는 CA-T01 의 자동 회수 미완료로 남긴다.

확정 참조는 profile.photo_asset_id 와 document_reference 다. 카탈로그의 bundled 이미지는 배포 manifest 의 정적 키로 개인 업로드 정리 대상이 아니다. 보관 이미지를 실제 Storage 로 옮길 때는 문서/소유자의 명시적 참조에 연결해야 하며 URL metadata 만 저장하고 GC 대상으로 남기지 않는다. 다운로드·구절 캡처는 기기 파일이며 별도 수명이다.

AST-004 는 context=`profile|story|draft|preparation`와 contextId 를 받아 해당 자산이 현재 참조에 포함되는지 확인한다. Story 는 현재 revision/정확 contentVersion, profile 은 현재 사진, 준비는 본인 자원이다. uploader 도 다른 사용자 context 의 접근권을 우회하지 않는다. private Storage read URL 은 초기 기술 수명 60 초와 expiresAt 을 반환하고 로그에서 제외한다. 권한 철회 이후 이미 발급된 URL 과 받은 bytes 의 즉시 회수는 보장하지 못한다. 새 발급은 현재 권한을 검사한다. Unsplash 의 공개 원본 URL 도 앱 차단으로 철회할 수 없다. 오프라인 권한은 media 가 별도 판정한다.

정리 worker 는 ready 자산에 최종 참조·active hold·준비 보호가 없을 때 asset lock 안에서 deleting 으로 전이한다. 새 attach 도 같은 asset lock 과 ready 검사를 사용하므로 먼저 정리가 확보되면 409 ASSET_NOT_ATTACHABLE 이다. 참조 조회는 lock 을 획득한 뒤 READ COMMITTED 의 새 statement snapshot 으로 수행하며 잠금 없는 refCount 캐시로 대체하지 않는다. deleteToken/deleteLeaseUntil(초기 30 초)로 claim 하고 외부 삭제 후 같은 token 만 결과를 확정한다. lease 만료 작업은 새 token 으로 회수하되 final key 를 재사용하지 않으므로 늦은 삭제가 새 파일을 지우지 못한다. 재시도는 준비와 같은 backoff/자동 5 회 예산이며 초과는 deleting+DELETE_STALLED 로 남겨 운영 재조정한다. 객체 없음은 삭제 성공, timeout 은 존재 재확인 후 재시도다. Storage API 로 삭제하고 managed schema 의 SQL DELETE 로 대신하지 않는다. staging 은 upload_not_after 뒤에 정리하되 이미 진행 중인 업로드가 뒤늦게 완료할 수 있으므로 예약 prefix inventory 로 고아를 반복 회수한다. 준비 실패의 예약 final 도 같은 방식으로 정리한다. 실제 객체 버전 보존 설정은 CA-E01 에서 확인한다.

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
| 멤버십·미디어 | memberOnly 표시와 entitlement 의 분리, 불변 본문·asset version·출처 | 듣기·다운로드·복원 혜택 유지. CA-P03/T06 의 오프라인 권리·manifest |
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
| CA-D06 | Unsplash hotlink·출처·선택 사용 기록을 구분한다. | 임의 재호스팅이나 fixture 성공을 실제 연동으로 대체하지 않는다. 공급자 등록·불명 결과·오프라인 조건이 남는다. |
| CA-D07 | 준비 행이 worker/event 상태를, asset 행이 cleanup 상태를 소유한다. | API 마다 잡 테이블을 만들지 않는다. 별도 queue 를 쓰더라도 DB 상태를 원본으로 유지한다. |
| CA-D08 | 명시적 hold 해제는 정의하고 자동 만료는 T08 에 남긴다. | 근거 없는 짧은 TTL 로 Undo·제출 사진을 삭제하지 않는다. 방치 준비/hold 의 회수는 구현 전 잔여다. |
| CA-D09 | keyset·사전 fingerprint·명시적 선정 순서를 사용한다. | fixture 페이지 크기나 무제한 전체 조회를 서버 정책으로 강제하지 않는다. 선택 ID 와 현재 사전의 별도 대조가 필요하다. |
| CA-D10 | 보관 표현 JSON 과 typed FK 를 구분한다. | 업무값을 범용 EAV 에 넣지 않는다. 미수록 원문·고정 표시 숫자를 실제 활동 집계로 바꾸지 않는다. |
| CA-D11 | 미상 발행일은 null, publishedLabel 은 원문 표시로 둔다. | 날짜 label 로 가짜 timestamp 를 만들지 않는다. 작성 발행은 시각 필수이며 날짜 정렬의 NULLS LAST 를 명시한다. |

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

<a id="open-items"></a>

## 10. 잔여·완료 제한·다음 작업

| ID·분류 | 남은 사항·영향 | 완료 조건·담당 |
| --- | --- | --- |
| CA-T01 / 공통 T08 기술 | receipt·종결 hold·준비 보호의 보존/자동 만료·옛 명령 거절. 명시 해제와 무참조 삭제는 정의했지만 방치 세션 회수는 미완료 | 명시 해제로 무참조가 된 파일 정리는 허용한다. 방치 보호의 자동 만료와 증거 purge만 T08 확정 전 비활성이다. 파일 수명 전체 구현 준비 완료로 표시하지 않음 |
| CA-P01 공급자 | 실제 Unsplash 등록/한도·Storage 서명/제약 | 선택 환경의 설정·호출 검증. 키는 문서에 기입하지 않음 |
| CA-P02 공급자 | Unsplash 사용 event 의 유실·중복·재확인 지원 | unknown 재조정 방식 확인 전 정확히 1 회 전달을 보장하지 않음. 사진/발행 DB 원자성과 구분 |
| CA-P03 공급자·영역 인계 | Unsplash 오프라인 보관·캡처 파일의 허용 범위 | MEDIA-003/SHARE-004 실제 연동 전 공식 조건 추가 확인. 기능을 삭제하지 않음 |
| CA-E01 실제 환경 | 미연결 Supabase 의 bucket/RLS/server role·한도·변환·SDK·실제 PG 제약·worker 복구 | 구현 후 격리 환경 검증. 문서 검사로 대체 불가 |
| CA-E02 운영 자료 | 초기 토픽/Publication 자격·보관 작성자와 날짜·source bundle 이관 | 실제 계정에 대한 검증된 seed/import. 새 제품 정책 질문이 아님 |
| 계정 P01 기존 기술 | Facebook handoff·마지막 로그인 수단·복구 | ACCOUNT 의 미완료 유지. 콘텐츠 상세는 독립 진행 |
| T-PORT 부분 해소 | 사진 attach/정리 잠금·토픽 공통 ID·발행 자격 | 계정의 영향 항목 재검토. Follow/block/DIS 전체 query·MEM/NOT 최종 연결은 다음 영역 |

현재 근거에서 새 제품 선택을 요구할 사용자 질문은 없다. 실제 운영 권한 대상·공급자 계정·출시값은 후속 구성 자료이며 모의 계정으로 대신 확정하지 않는다. 다음 독립 영역은 **목록·소통·탐색·공유**다. 이번 카탈로그·SelectionDocument·현재 접근 port 를 양방향으로 대조한다. 전체 DDL/OpenAPI 통합과 서비스 6 단계 검토는 전체 영역 작성 후에 진행한다.
