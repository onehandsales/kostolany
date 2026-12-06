# 듣기·오프라인·기기 혜택 상세

[영역 기준](../MEMBERSHIP_MEDIA.md) · [DTO/실패 공통](CONTRACTS.md) · [음원 DB](DATABASE.md#db-aud-01) · [공급자 확인](PROVIDERS.md)

API-MED-001~005를 구체화한다. 앱 사용자 JWT·현재 계정/본문 접근·Member/Friend를 검사한다. guest 안내·시트·실제 재생·다운로드 작업·아이콘은 기기 책임이며 서버에서 성공을 대신 만들지 않는다. 모든 JSON 예시는 설명용이다. 필수/null은 CONTRACTS 원본, 오류는 같은 공통 오류 JSON을 사용하며 code별 처리만 아래 추가한다.

[2026-12-05 재현 근거 대조](PROVIDERS.md#medium-baseline-20261205)에 따라 듣기·15개 음성 메뉴·속도·다운로드/제거 동작은 FE·보관 medium을 유지하고 빈 부분은 Medium 공식 문서로 보완한다. MM-P01은 실제 음성 매핑/긴 본문 합성 상세, CA-P03은 Unsplash 자산 적용 조건의 확인 잔여다. 미확인 상태의 오류 응답은 구현 완료 전 제한을 정직하게 전달하기 위한 계약이며 Medium에서 관찰한 정상 동작이나 최종 재현 완료로 취급하지 않는다.

<a id="api-med-001"></a>

## API-MED-001 음성 후보

`GET /v1/audio/voices`

REQ-MEDIA-001 · [기능](../../FUNCTIONAL_SPEC/MEDIA.md#req-media-001) · [음성 사전](../../../../FE/src/features/listening/listeningOptions.ts). DB 쓰기 없음, 버전된 공급자 설정 사전+QRY-03. 선택 query.q string<=100 UTF-16, 생략/빈값 전체, null 금지. NFC→trim→locale 독립 lowercase 후 name/section/country 부분 일치. 순서는 FE 고정 사전: emma,matthew,salli,simon,lupe,miguel,diego,stephanie,vicki,hans,carla,giorgio,seoyeon,camila,ricardo. 15개라 페이지 없음, 결과0이면 items=[]다.

응답200 `{catalogVersion:string1..64,defaultVoiceId:'emma',items:Voice[]}`. 논리 사전의 표시명·섹션·국가를 임의로 공급자 이름에 맞춰 바꾸지 않는다. 미매핑 항목도 availability=unconfigured로 구분하며 선택 적용은503이다. 모든15개가 ready가 되기 전 전체 음성 재현 완료로 표시하지 않는다(MM-P01).

```json
{"catalogVersion":"voices-1","defaultVoiceId":"emma","items":[{"id":"emma","name":"Emma","gender":"Female","section":"FEATURED","country":"United States","countryCode":"US","availability":"unconfigured","supportedLanguages":[],"bindingVersion":null}]}
```

실패400 VALIDATION_FAILED(none),403 MEMBERSHIP_REQUIRED(none),503 VOICE_CATALOG_UNAVAILABLE(later). 검색 중 최신 query 세대만 반영하고 옵션 제출 중 검색 중지. 취소는 이전 확정 설정을 유지한다. 수용: q 공백/대소문자/보조평면 문자 길이/0건·실패 구분, 미확인 음성을 다른 음성으로 대체하지 않는다.

<a id="api-med-002"></a>

## API-MED-002 재생 자료 준비

`POST /v1/me/audio-preparations`

REQ-MEDIA-001/REQ-MEM-009 · [createListeningStore](../../../../FE/src/features/listening/createListeningStore.ts) · [테스트](../../../../FE/src/features/listening/createListeningStore.test.ts). AUD-01/02와 불변 CNT-04/05, QRY-03/현재 접근을 사용한다.

| 요청 | 필수·검증 |
| --- | --- |
| operationId,storyId | UUID·필수. id는 재시도 전에 기기에 보존 |
| contentVersion | 필수 ContentVersion, 현재 선택 표현·story의 revision과 일치 |
| voiceId | 필수 ASCII1..64, MED-001의15개 논리 ID |
| voiceCatalogVersion | 필수 ASCII1..64, 조회한 매핑 버전. unknown/변경은409 |

```json
{"operationId":"41000000-0000-4000-8000-000000000001","storyId":"41000000-0000-4000-8000-000000000002","contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","voiceId":"emma","voiceCatalogVersion":"voices-1"}
```

AppUser→MEM-07→본문 접근에 필요한 기존 순서→AUD resource→preparation 순 잠금, 동일 입력 resource unique로 합류한다. 다른 사용자도 동일 파일을 쓸 수 있으나 각 사용자에게 현재 권한을 따로 검사한다. 새 접수202 AudioPreparation(preparing), 즉시 재사용/동일 명령200. 보호기한24시간은 새 명시 준비로만 확보하며 최소 음원 receipt는 파일 삭제와 독립이다. 외부 합성은 commit 뒤 worker. ready 전에 duration/hash/파일 검증 필수다.

```json
{"preparationId":"41000000-0000-4000-8000-000000000001","userId":"40000000-0000-4000-8000-000000000010","storyId":"41000000-0000-4000-8000-000000000002","contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","voiceId":"emma","version":1,"status":"preparing","resource":null,"errorCode":null,"nextPollAfterSeconds":2}
```

실패404 RESOURCE_NOT_FOUND(none),403 MEMBERSHIP_REQUIRED/STORY_ACCESS_DENIED(none),409 OPERATION_CONFLICT(none)/CONTENT_CHANGED/VOICE_CATALOG_CHANGED(reload),503 VOICE_NOT_CONFIGURED(later). 자료 크기/언어 미지원은422 AUDIO_INPUT_UNSUPPORTED(none)이며 입력을 잘라 성공시키지 않는다. 후속 공급자 매핑에서 모든 지원 본문의 합성 범위를 충족해야 전체 재현 완료다.

수용: 같은 글 loading 중 중복 호출 없음, 음성 변경 실패/취소에는 이전 확정 옵션과 음원을 유지, 다른 글/계정·A→B→A 늦은 결과 폐기. 배속만 변경할 때 서버 재합성을 요청하지 않는다. 동일 명령 재전송으로 과금 합성 횟수가 증가하지 않는다.

<a id="api-med-003"></a>

## API-MED-003 준비 결과

`GET /v1/me/audio-preparations/{preparationId}`

REQ-MEDIA-001 · 같은 listening store. UUID path, body/query 없음. 본인 AUD-01과 해당 세대 AUD-02 읽기. 현재 자격/본문 접근과 준비 보호기한을 확인한다. 응답200 AudioPreparation; 파일 ready이며 현재 전달 가능할 때만 resource nonnull이다.

```json
{"preparationId":"41000000-0000-4000-8000-000000000001","userId":"40000000-0000-4000-8000-000000000010","storyId":"41000000-0000-4000-8000-000000000002","contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","voiceId":"emma","version":2,"status":"ready","resource":{"id":"41000000-0000-4000-8000-000000000004","generation":1,"durationMs":60000,"byteLength":128000,"sha256":"1111111111111111111111111111111111111111111111111111111111111111","mimeType":"audio/mpeg","streamUrl":"https://example.invalid/private-audio","expiresAt":"2026-12-04T00:01:00.000Z"},"errorCode":null,"nextPollAfterSeconds":null}
```

파일 세대가 다르거나 삭제/보호 만료이면200 status=unavailable,resource=null,errorCode=AUDIO_RESOURCE_UNAVAILABLE. 현재 권한 상실은403, private 소유 불일치404. URL 만료만이면 같은003으로 재조회하며 GET에서 보호를 연장하지 않는다. 기술 보호 만료 후 명시 재생은002 새명령이며 자동 재구매가 아니다. 같은 version이라도 현재 가용성과 URL 만료를 별도 검사한다. 준비 실패는 status=failed,errorCode 안전값, 미확정 외부 합성은 unknown이다.

수용: expired URL을 무한 반복하지 않고 현재 권한을 다시 확인한다. close/뒤로는 화면·player만 종료; 이미 받은 외부 task의 취소/과금 취소를 보장하지 않는다. background→pause, foreground→사용자 수동 재개다.

<a id="audio-lifecycle"></a>

## 실제 재생·합성 경계

서버 합성 입력은 선택 ContentVersion의 제목+읽을 텍스트다. written의 U+FFFC/마크 제어 표현을 읽지 않고 문단 순서·실제 텍스트를 보존한다. reference text와 leveled facts→interpretation의 순서를 유지한다. 사진 bytes·private 메모·댓글·고정 highlight annotation을 음원에 섞지 않는다. 변환 규칙 버전+정확한 UTF-8 입력 hash를 AUD-02.input_digest에 포함한다. 실제 제공 언어를 binding에서 검사하고 자동 번역/다른 음성 대체를 추가하지 않는다.

공급자 중립 포트는 start(input,binding,outputLocator),inspect(taskId),inspectOutput(locator),deleteOutput(locator)다. 요청 전에 자원 UUID/generation의 불변 output prefix와 lease를 저장한다. taskId를 받으면 즉시 영속화하고 그 ID로 결과를 조회한다. **시작 응답 유실과 taskId 없는 unknown은 자동 start 재시도 금지**다. 공급자가 고유 output으로 완전 결과를 확인할 수 있을 때만 복구하고 그렇지 않으면 unknown·경보로 남긴다. failed가 공급자에서 확정됐거나 시도가 전송되지 않았음이 증명된 경우에만 동일 자원 잠금 아래 재시도한다.

Polly는 가능한 공급자 후보이며 S3 output과 작업 보존 기한을 실제 설정에서 확인해야 한다. Polly의 한 작업 입력 한도보다 큰 콘텐츠를 앞부분만 합성하지 않는다. **대형 입력 분할·연결 또는 다른 엔진의 확정 매핑은 MM-P01에 포함**한다. 분할 계획·조각별 receipt·누락 없는 순서·세대 보호는 [6사안 보완의 MM-P01](../CONDITIONAL_CONTRACTS.md#2-mm-p01--15개-음성-매핑과-긴-본문)과 AUD03에 이미 상세화했다. 최종 디코딩·duration/seek, 실제 15개 매핑과 공급자별 긴 본문 합성·응답 유실 복구는 실행 검증이 남아 있다. 기술 설계 작성과 실제 공급자 구현 완료를 구분한다.

완성 후보는 허용 공급자/저장소에서만 내려받고 MIME/실제 디코딩·전체 byteLength/hash/duration을 확인한다. private Storage의 새 immutable key에 올린 다음 동일 lease/generation에서 ready를 commit한다. DB 실패 뒤 재처리는 같은 key 검사로 복구하고 새 합성을 시작하지 않는다. orphan output은 확정 미참조·현재 generation 검증 뒤 정리한다. worker 재시도/secret 로그 금지는 영역 기준과 같다.

기기 player는 durationMs/실제 decoded position을 기준으로 pause/play·clamp seek·뒤10초·앞30초·끝에서재생0을 처리한다. 속도0.5..4 step0.5는 기기 재생 rate이며 서버 파일 시간축은 원속도다. 새 음성 적용 후 위치는 min(이전 초,새 duration), 성공 전 이전 설정 보존. 표시 WPM/생산성의 보관 화면 수치를 실제 음원 길이 공식으로 쓰지 않는다. collapse는 재생 유지, close는 글·옵션·위치를 초기화, 계정/현재 접근/혜택 상실은 중단한다. silent-mock 타이머는 실제 재생 증거가 아니다.

<a id="api-med-004"></a>

## API-MED-004 다운로드 manifest

`GET /v1/me/lists/{listId}/download-manifest`

REQ-MEDIA-002/003,REQ-MEM-009 · [기능](../../FUNCTIONAL_SPEC/MEDIA.md) · [다운로드 store](../../../../FE/src/features/downloads/createDownloadStore.ts)·[테스트](../../../../FE/src/features/downloads/createDownloadStore.test.ts). 본인 활성 reading/custom 목록만, nonempty·현재 Member/Friend. SavedList/Publication/타인 목록은404. FE의 미확정 목록 변경 중 시작하지 않는다.

| query | 필수·검증 |
| --- | --- |
| knownListVersion | 선택 V>=1. 현재와 다르면409 COLLECTION_CHANGED. 미제공이면 현재 확정값 |
| limit | 선택1..100,기본20. 큰 응답은 byte 한도 안에서 더 적게 반환 가능 |
| cursor | 선택 ASCII<=2048. actor/listId/list.version/전체 snapshotId/limit/마지막position+ID의 서명 cursor. null 불가 |

응답200 DownloadManifest. LIB-01/02·현재 CNT revision/선택 표현·자산 메타·접근·QRY-03을 같은 일관된 읽기 snapshot에서 계산한다. 서버 작업행/다운로드 완료 표시는 없다. 순서는 position→storyId. 목록 meta/note/소속 incarnation/현재 contentVersion/자산 version·hash/권리 근거/현재 접근 상태·공개 author snapshot을 포함한 ordered descriptor 집합의 JCS hash가 snapshotId다. 발급시각·만료하는 URL·서명은 hash에서 제외한다. 한 페이지 읽을 때도 전체 집합의 작은 식별/버전 descriptor를 확인해 변경을 검출하며 네트워크 호출 중 DB transaction을 유지하지 않는다.

```json
{"schemaVersion":1,"userId":"40000000-0000-4000-8000-000000000010","list":{"id":"42000000-0000-4000-8000-000000000001","version":2,"compositionVersion":2,"publicEpoch":1,"name":"읽기 목록","description":"","isPrivate":true},"snapshotId":"2222222222222222222222222222222222222222222222222222222222222222","issuedAt":"2026-12-04T00:00:00.000Z","items":[{"storyId":"41000000-0000-4000-8000-000000000002","incarnationId":"42000000-0000-4000-8000-000000000002","position":0,"note":null,"contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","status":"eligible","bodyHash":"3333333333333333333333333333333333333333333333333333333333333333","assets":[]}],"totalItems":1,"nextCursor":null,"offlineGrant":"illustrative-jws-not-a-valid-grant"}
```

현재 다운로드는 ArticleDetail/발행 문서의 **body 표현**을 저장한다. 별도 다운로드 수준 선택 query/UI나 네 수준 일괄 사본을 추가하지 않는다. leveled 종류의 body에는 현재 기본 사실/해석을 담고, 네 수준 추가 조회는 CNT-002의 별도 계약이다. unavailable이면 본문/사진/메모를 반환하지 않고 해당 소속ID만 남긴다. 권리 미확인 사진이 있으면 rightsUnverified이며 누락 사진 없이 metadata를 표시하되 실제 package 전체 성공은 막는다.

실패400 INVALID_CURSOR,404 RESOURCE_NOT_FOUND,403 MEMBERSHIP_REQUIRED,409 EMPTY_COLLECTION/COLLECTION_CHANGED/CURSOR_STALE(reload),503 ASSET_METADATA_UNAVAILABLE(later). 전체 fingerprint가 페이지 중 바뀌면409이며 부분 페이지를 섞지 않는다. mutation 폭주 때409 반복을 성공으로 숨기지 않고 사용자 재시도로 돌린다. 아직 허용되는 이전 사본은 기기 규칙에 따라 보존한다.

수용: 이름·설명·메모·순서·목록 항목 제거 후 재추가/Undo·다른 계정까지 snapshot 변경을 감지한다. 여러 페이지 모두 받기 전 전체 파일 수·성공을 확정하지 않는다. 현재 snapshot에 불가 항목이 남으면 전체 complete가 될 수 없다. 이 문장은 발행 글 삭제/복원 API를 추가하는 뜻이 아니다.

<a id="api-med-005"></a>

## API-MED-005 글 package 획득

`GET /v1/me/lists/{listId}/download-stories/{storyId}`

REQ-MEDIA-002/003,REQ-READ-001,NFR-005 · [다운로드 소스 테스트](../../../../FE/src/features/downloads/publishedDownload.test.ts). path UUID 두 개, 필수 query snapshotId:H,incarnationId:UUID,contentVersion:ContentVersion. 필수 header `X-Offline-Grant`=MED-004의 서명 token<=16384. grant는 일반 Authorization을 대신하지 않는다. 민감 token은 query URL/log에 넣지 않는다.

현재 actor/list owner/membership/item incarnation/story접근·현재 contentVersion(body만)/자산준비/오프라인 허용과 전체 snapshotId를 다시 대조한다. 유효 grant라도 현재 권한을 우회할 수 없다. bodyHash와 전체 필수 이미지의 길이/hash/MIME가 확보되어야200 DownloadPackage다. local 자산은 현재 AST 메타, bundle은 앱과 서버에 동일한 검증 catalog hash, Unsplash는CA-P03 근거가 없으면409이다. 사진을 삭제한 본문으로 성공하지 않는다.

```json
{"schemaVersion":1,"userId":"40000000-0000-4000-8000-000000000010","listId":"42000000-0000-4000-8000-000000000001","snapshotId":"2222222222222222222222222222222222222222222222222222222222222222","incarnationId":"42000000-0000-4000-8000-000000000002","storyId":"41000000-0000-4000-8000-000000000002","contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","body":{"story":{"id":"41000000-0000-4000-8000-000000000002","revisionId":"41000000-0000-4000-8000-000000000003","kind":"reference","title":"Example","subtitle":"","sourceName":"Example","contentVersion":"cv1:41000000-0000-4000-8000-000000000003:body","hero":null,"bodyCoverage":"captured","referenceDisplay":null,"author":{"id":"40000000-0000-4000-8000-000000000010","name":"Example author","handle":null,"photoAssetId":null},"publication":null,"visibility":"public","memberOnly":false,"publishedAt":null,"publishedLabel":null,"readingMinutes":1,"topics":[],"body":{"kind":"reference","blocks":[{"kind":"text","text":"Example content.","bold":false,"highlight":null}]},"selection":null,"availableLevels":[],"capabilities":{"personalPassage":false}}},"bodyHash":"3333333333333333333333333333333333333333333333333333333333333333","files":[],"offlineGrant":"illustrative-jws-not-a-valid-grant"}
```

예시 hash/JWS는 구조 설명값이며 실제 hash 일치 증거가 아니다. bundle 항목은 files의 asset metadata만 제공하며 url/expiresAt=null, 동일 app bundle hash를 검사한다. remote eligible 자산만 HTTPS URL과 만료를 함께 제공한다. URL 수명은 현재 승인 자격 종료/서명 정책 내 최대 60초다. 만료되면 같은005를 재호출하며 현재 권한을 검사한다. Storage 서명 발급 실패·현재 원본 변경은 전체 오류이고 일부 files 누락 성공은 없다.

실패 예시409:

```json
{"code":"ASSET_OFFLINE_RIGHTS_UNVERIFIED","message":"일부 사진의 오프라인 보관 조건을 확인해야 해요.","requestId":"42000000-0000-4000-8000-000000000099","fieldErrors":[],"retry":"none"}
```

추가403 MEMBERSHIP_REQUIRED/STORY_ACCESS_DENIED,404 RESOURCE_NOT_FOUND,409 OFFLINE_GRANT_INVALID/CONTENT_CHANGED/COLLECTION_CHANGED,503 ASSET_METADATA_UNAVAILABLE. 오래된 token은 온라인 새004로 갱신, 권리 미확인 자동 재시도 금지다. 공급자 CA-P02의 사용기록을 오프라인 열람 때마다 재전송하지 않는다.

수용: 본문+모든 파일 로컬 쓰기/hash검증/atomic rename 뒤에만 항목complete.200은 서버 전달 준비 성공이고 기기 저장 완료가 아니다. 권한/목록 변경 직전에 발급된 URL의 유효 수명 동안 접근 가능성이 남는 한계를 숨기지 않는다. 삭제후Undo에는 새incarnation과 새자료를 받는다.

<a id="package-body"></a>

## 본문·사진 완전성·서명

ContentPackage는 정확히 `{story:Story}`이며 Story/EditorDocument/StoryBody/ReferenceBlock/Hero/AuthorSummary/PublicationSummary/SelectionDocument의 모든 필드·NULL·한도는 [콘텐츠 DTO](../CONTENT_ASSETS/API.md#dto)를 그대로 재사용한다. `leveled`도 포함하며 형식을 written/reference로만 제한하지 않는다. 개인 clap/bookmark/댓글·현재 네트워크 URL은 추가하지 않는다. 선택된 표현의 body와 selection.contentVersion이 같아야 한다. 재현 자료의 captured/summaryOnly는 그 보관 범위 자체를 표시하며 알 수 없는 Medium 원문 전체를 받았다고 하지 않는다.

`bodyHash = SHA256(UTF8(JCS(ContentPackage)))`다. JCS는 [RFC8785](https://www.rfc-editor.org/rfc/rfc8785)의 기술 선택(확인2026-12-04)이며 surrogate/NaN/중복key 거부·UTF-16 key정렬·Unicode 문자열 보존을 따른다. 숫자는 모두 JSON 안전 범위다. 현재 author metadata가 바뀌면 같은 revision이어도 bodyHash/snapshotId가 바뀔 수 있다. hash는 내보낸 사본의 무결성이고 새 본문 revision을 만들지 않는다.

파일 집합은 hero asset/bundle, 모든 body image/editor images, author.photoAssetId, publication/avatarBundleKey, referenceDisplay.avatarBundleKey의 실제 렌더 참조 전체를 unique(assetId 또는 bundleKey,version/hash)로 수집한다. CSS illustration은 파일이 아니며 variant가 본문에 있다. `DownloadAsset`의 assetId와 bundleKey는 XOR; 외부/업로드는 assetId, bundle은bundleKey를 쓴다. bundle version은 배포 catalog version(안전정수)이다. 누락된 bundle도complete 아님. 사진 source/credit/attribution은 원본 DTO와 함께 보존하며 URL을 바꿔 Unsplash hotlink 제약을 우회하지 않는다.

grant는 서버만 발급하는 ES256 JWS이며 허용 alg/kid/audience/issuer를 검증한다. 키는 비밀 관리, 공개키는 앱의 검증 가능한 배포/갱신 목록이다. header `typ=kostolany-offline+jwt`; claims 필수 `iss,aud:'kostolany-offline',sub:appUserId,scope:'manifest'|'story',snapshotId,listId,listVersion,entitlementVersion,iat,exp`. iat/exp는 UTC epoch초이며 시간 소수는 아래로 내린다.

exp의 상한은 **이미 검증된 Member/Friend 유효 구간 합집합에서 현재 시각을 포함하는 연속 구간의 끝**이다. 알려진 grace만 포함하고 단절 구간·미확정 예약·미래 갱신을 연결하지 않는다. 예를 들어 Friend가 먼저 만료돼도 다른 검증된 Member가 계속 유효하면 그 기간의 오프라인 자격을 유지한다. 이 값은 전체 tier/period 투영의 다음 변경 시각인 Membership.validUntil과 다를 수 있다. 시작 미상 구독은 검증된 현재 관측 시각부터 확인된 종료까지만 계산한다. 공급자 미확인 기간을 grant에 더하지 않는다.

story scope에는 storyId/incarnationId/contentVersion/bodyHash/assetSetHash가 추가 필수이며 manifest scope에서는 생략한다. assetSetHash는 ordered DownloadAsset 전체의 JCS hash다. 전체 목록 ID 배열/본문을 token에 넣지 않아 16KiB 한도를 지킨다. 004는 manifest grant,005는 story grant다. 두 grant의 user/snapshot/list/version 일치와 각각의 유효 기간을 검사해야 기기 complete가 가능하다.

서명은 수신 자료의 진위/한도 증거이며 현재 서버 철회를 실시간 알게 하는 기술이 아니다. 앱은 가능한 온라인에서004/005로 현재 상태를 확인하고, 단절 중은 마지막 확인 grant까지 사용한다. 신규/갱신 결제를 기기가 추측해exp를 연장하지 않는다. 서버가 알게 된 차단·삭제·멤버십 상실은 온라인 재조정 후 즉시 신규 열람을 제한한다. 이미 외부로 복사된 이미지 회수/변조 기기의 DRM 방어를 보장하지 않는다.

<a id="device-storage"></a>

## 기기 저장 원본·부분 실패·중단·재진입

서버 테이블이 아닌 앱 전용 저장 모델이다. payload를 AsyncStorage 한 문자열로 무제한 저장하지 않고 transactional local DB + 앱 전용 파일 영역을 쓰는 기술안이다. 실제 라이브러리/OS 키 백업·이관은 MM-E03에서 검증한다.

| 로컬 자료 | 키·필수 저장값·수명 |
| --- | --- |
| DownloadJob | (appUserId,listId), jobId UUID·generation>=1·snapshotId·현재모드 running/paused/partial/complete/outdated/error·nextCursor?·예상total·manifestgrant·마지막 서버asOf·lastSafeTime·bootId. 새 시도/취소/제거/계정전환마다 generation 증가 |
| DownloadEntry | (userId,listId,incarnationId,contentVersion), storyId·position·note·bodyHash·storygrant·assetSetHash·received/verified 상태·local path·learnedInvalidationGeneration. 제거 후 같은ID를 재사용해 옛 권한을 살리지 않음 |
| LocalBlob | (userId,sha256), byteLength·MIME·privatePath·검증상태·referencing entry 집합. 다른 계정 blob/key 공유 없음. 마지막참조 제거 후 bytes 삭제 |
| PendingFile | (jobId,generation,assetKey), 임시path·기대길이/hash·받은길이. 저장 후 전체검증 전complete 금지. range 지원 미검증이면 부분 파일에서 재개하지 않고 해당파일 새로 받음 |
| AccessFence | userId/목록/글의 마지막 확인 접근불가·incarnation·학습한 revision 세대. 서버에서 배운 삭제/변경을 파일만 복원하여 취소하지 않도록 저장 |
| SourceObservation | 설치 내 관찰한 storyId의 마지막 공개/허용 원본 fingerprint·존재 여부·단조 generation. 본문/계정 자격은 저장하지 않는다. 관찰자가 로그아웃 중에도 실제로 받은 변경은 기록하고 영향을 받는 사용자 사본의 learnedInvalidationGeneration과 비교한다. |

동작:

1. 확정 목록·현재 혜택을 검사해004 전페이지를 받고005/파일을 순서 제한으로 전송한다. 초기 동시 파일3개는 기기 자원 기본값이며 목록 제한이 아니다. 매 DB/파일 commit 직전 user/session/job generation을 재검사한다.
2. 임시파일 쓰기→fsync 가능한 플랫폼 확인→전체 hash/MIME/길이 검사→atomic rename→local transaction으로 entry 참조를 확정한다. 앱 kill로 rename만 끝나면 orphan 검사 후 재사용/정리한다. DB만 complete인데 파일이 없으면 즉시 partial이다. 실제 OS atomic 보장은 구현 검증 대상이다.
3. 취소/Stop은 job 세대 증가·network abort·partial 유지다. 늦은 완료는 폐기하고 임시파일을 정리한다. Retry는 현재004와 snapshot/incarnation/content/hash가 같은 완료 자료만 재사용한다. 다른 snapshot이면 outdated이며 사용자의 Download again에서 새 작업을 시작한다.
4. 전체 complete는 모든 페이지 수신·expected total과 고유 항목 수 일치·모든 eligible 항목의 본문/필수 사진 검증·현재 grant 유효·누락/rightsUnverified/unavailable 0개일 때다. 허용되지 않은 항목을 분모에서 빼서100%로 표시하지 않는다.
5. 다운로드 제거는 Free 상태에서도 본인 사본에 허용하며 job 중단→참조 제거→마지막 blob 정리 순서다. 다른 목록의 같은 사진은 유지한다. 목록 항목 remove/목록 delete는 해당 사본 참조와 열람 효력을 해제하고 Undo는 파일/옛 grant를 복원하지 않는다.
6. 목록 메타/순서/본문 변경을 알면 진행 중 job을 중단하고 outdated로 표시한다. 보관 reference는 현재 접근이 허용될 때 기존 사본을 볼 수 있으나, 현재 FE의 published written revision은 변경을 알면 옛 사본 열람을 금지한다. 목록 항목 제거 후 재추가/Undo는 새 incarnation이므로 옛 사본을 부활시키지 않는다. 현재 콘텐츠 영역에 발행 글 삭제/복원 명령을 새로 추가하지 않는다. 공급자 원본 소실이나 접근 철회를 알게 되면 AccessFence로 옛 사본 사용을 막고, 이후 접근 재승인 시에도 온라인의 새 manifest/package 검증을 요구한다. public→Unlisted는 새 접근 검증 후 직접 읽기를 허용하지만 옛 snapshot을 current로 표시하지 않는다.
7. 로그아웃/계정 전환은 현재 작업과 player를 중단하고 이전 계정의 키/파일을 새 세션에 노출하지 않는다. A→B→A는 새 session generation으로 온라인 재조정 후 재개한다. 앱 종료 후 같은 인증 계정의 유효 저장 세션은 오프라인 재진입이 가능하나 서버에서 사용 불가를 알았다면 기존 grant로 우회하지 않는다. 인증 JWT의 단순 만료를 계정 삭제로 오인하지 않으며 새 서버 요청은 정상 refresh 경계를 따른다.
8. 동일 부팅에서는 서버 asOf+monotonic 경과와 최대 검증 UTC를 조합해 시계 역행으로 exp를 늘리지 않는다. 재부팅에는 보호된 lastSafeTime보다 뒤인 현재 UTC를 검사한다. 시계가 역행하거나 불명하면 온라인 확인 전 열람을 보류한다. 플랫폼이 영속 신뢰 시계를 제공하지 않는 상황의 조작 방어를 완전 보장하지 않는다. 이 기술 경계가 일반 비행기 모드 재시작을 막지 않는지 MM-E03에서 검증한다.

본문 캐시 자체의 임의 보존 일수를 만들지 않는다. 사용자 제거·계정 격리·접근 철회에 따른 효력과 OS 공간 정리는 구분한다. 디스크 부족/파일 손상은 partial/error이며 이미 유효한 파일을 전부 삭제하지 않는다. 파일 정리 실패는 참조 해제 상태를 먼저 확정하고 다음 기기 정리 때 재시도한다.

[기존 publishedDownload 테스트](../../../../FE/src/features/downloads/publishedDownload.test.ts)의 로그아웃 중 삭제→동일 문서 재등록은 **source observer가 두 변경을 실제 관찰한 경우**다. SourceObservation은 이 경우 generation을 유지하므로 같은 contentVersion/hash가 돌아와도 옛 완료 사본을 자동 복구하지 않는다. 이 관찰 세대는 서버의 불변 본문 revision을 임의 변경하는 값이 아니다. 관찰하지 못한 단절 구간의 중간 변화까지 안다고 주장하지 않는다. 현재 서버에는 발행 글 삭제/복원 명령이 없으며, 그런 명령을 후속 추가할 경우 서버의 영속 접근 세대/삭제 표식 계약과 이 검토를 함께 다시 열어야 한다.

<a id="icons-sharing"></a>

## 아이콘·공유·다른 영역 인계

REQ-MEDIA-004: [createAppIconStore](../../../../FE/src/features/app-icon/createAppIconStore.ts)의 OS read/apply 결과가 원본이다. wordmark-black/white,founder-black/white,friend,throwback-2012/2015/2017의8개 ID, 현재 적용 항목 비활성·지원하지 않는 기기 선택금지·현재Friend만새적용을유지한다. 변경 시작 전 MEM-002의현재권한을검사, OS실패/결과불일치는적용성공표시없이재조회. OS가이미확정한설치상태는화면닫기/로그아웃으로되돌리지않고기존아이콘을강제로초기화하지않는다. 실제 native adapter연결/플랫폼지원은후속이며서버아이콘설정API/테이블없음.

SHR-001~003/Friend Link/공유카드는[영역3](../LIBRARY_COMMUNITY.md#sharing)의원본계약을유지한다. 이영역은Member/Friend자격·공개멤버십투영만제공한다. 현재이미지카드는본문사진을받지않으며CA-P03이해결돼야현재카드전체가동작한다는의존성을만들지않는다. 프로필사진의원본/정리는ACCOUNT·AST,새download상태를profile에저장하지않는다.

영역5로넘기는상태는검증된혜택변경과내부미디어작업진단뿐이다. 음원준비/다운로드complete가Views/Reads/알림을자동생성하지않으며기존통계인정명령의명시적조건을따른다.

<a id="acceptance"></a>

## 구현 시 필수 대조 시나리오

| 시나리오 | 판정 |
| --- | --- |
| 구독만료/차단이003·005 직전에 발생 | 새URL/패키지불허, 이미발급URL한계명시 |
| 합성start응답유실→taskID없음 | unknown 유지, 자동중복과금합성없음 |
| audio GC와새준비경합·옛결과반환 | lease/resourceGeneration로한객체만확정 |
| voice실패·취소·속도0.5/4·seek끝 | 이전확정옵션보존·실제duration기준 |
| page2전목록/note/revision변경 |409·snapshot혼합없음 |
| 파일1개손상/Unsplash1개미확인 | 전체complete금지·완료부분보존 |
| 앱kill→오프라인재시작 | 유효계정/grant/hash만열람·미완료자료표시 |
| remove→readd/Undo·다른목록동일파일 | 옛incarnation차단·다른참조보존 |
| 유효grant뒤원격삭제·네트워크단절 | 즉시철회불가능한한계, 온라인재조정때차단 |
| Free로변경·캐시제거·아이콘재진입 | 캐시열람제한/제거허용·OS확정아이콘유지 |

위 시나리오는 설계 수용 기준이며 실제 실행 결과가 아니다. CA-P03·MM-P01의 제한과 MM-E03 실기기 검증을 닫기 전 전체 미디어 연동 완료로 표시하지 않는다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
