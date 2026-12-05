# 본문·초안·발행·이미지 API 윤곽

**후속 상세 — 2026-12-04:** [파일 수명](../DB_API_DETAIL/CONTENT_ASSETS.md#retention)에 맞춰 AST-002/003/007의 기한·만료, AST-005/006의 expired/CAS 갱신·replay를 구체화했다. 기존17개 method/path는 유지한다. [외부 event](../DB_API_DETAIL/CONTENT_ASSETS.md#provider-event)의 결과 불명을 재실행 성공으로 바꾸지 않는다.

**후속 상세 — 2026-12-04:** 기존17개 후보의 method/path를 유지한 [HTTP·JSON 상세](../DB_API_DETAIL/CONTENT_ASSETS/API.md)와 [DB 상세](../DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md)를 작성했다. 초안 최초 expectedStoredVersion=0, 준비/파일 가용성, local 확인 명령, 보호 이전을 구체화했다. 완료·조건부 판정은 [체크리스트](../../../TODO/DB_API_DETAIL_CHECKLIST.md#content-assets-progress)를 따른다.

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-cnt-001"></a>

## API-CNT-001 — 공개·Unlisted 본문 조회

`GET /v1/stories/{storyId}`

요구·기능: [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004) · [REQ-WRITE-007](../FUNCTIONAL_SPEC/WRITING.md#req-write-007) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SHARE-003](../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-MEM-012](../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012)

FE 사용 지점: [article/ArticleDetailScreen.tsx](../../../FE/src/features/article/ArticleDetailScreen.tsx) · [article/types.ts](../../../FE/src/features/article/types.ts) · [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [highlights/selectionDocument.ts](../../../FE/src/features/highlights/selectionDocument.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 게스트 포함 읽기 가능한 Story. Public/Unlisted 직접 접근, 로그인 차단 검사; Draft 조회와 분리. |
| 주요 입력·검증 | storyId·선택적 검증 Friend Link 문맥. written/article 별칭은 같은 서버 Story ID로 매핑. |
| 성공 결과 | 제목·작성자·발행시각·읽기시간·memberOnly·visibility·revision·본문 종류/문서·사진·토픽·선택 지원 경계·관련 조회 연결. 원칙/예시/발행 본문 지원 차이 명시. |
| 논리 데이터·상태·함께 확정할 효과 | Story/PublishedRevision/DocumentReference 읽기. 개인 방문 기록·통계는 이 GET의 쓰기 효과가 아님. 공통 facts/interpretation과 보관 block.highlight 유지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 접근 불가/없음/본문 조회 실패 구분. 없는 본문을 fixture 뒷내용으로 채우지 않음. 구절 contentVersion과 줄바꿈/선택 경계 일치. |
| 검색·정렬·페이지 | 단건; 관련 글/응답 미리보기는 DIS/COM 조회. |
| 외부 의존·관련 영향·상세 설계 | Storage 접근 권한은 AST-004, 공유 검증 SHR-003. 새 paywall·읽기 횟수 제한 없음. |

<a id="api-cnt-002"></a>

## API-CNT-002 — 수준별 설명 조회

`GET /v1/stories/{storyId}/explanations/{level}`

요구·기능: [REQ-READ-002](../FUNCTIONAL_SPEC/READING.md#req-read-002) · [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004)

FE 사용 지점: [article/explanationTypes.ts](../../../FE/src/features/article/explanationTypes.ts) · [article/data/mockExplanationSource.ts](../../../FE/src/features/article/data/mockExplanationSource.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | Story 읽기 허용, 수준별 설명을 제공하는 콘텐츠. |
| 주요 입력·검증 | storyId·level=elementary/middle/high/adult·기준 revision. |
| 성공 결과 | 같은 story/revision/level의 paragraphs·example·선택용 contentVersion. 공통 facts와 혼합하지 않음. |
| 논리 데이터·상태·함께 확정할 효과 | LevelContent 조회. 다른 수준으로 조용히 fallback하거나 조회마다 AI 생성하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 수준 미준비/미지원과 오류 구분, 같은 조합 Retry; 빠른 전환의 과거 응답 폐기. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 실제 AI 생성은 범위 밖. |

<a id="api-cnt-003"></a>

## API-CNT-003 — 본인 초안 목록

`GET /v1/me/drafts`

요구·기능: [REQ-WRITE-004](../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001)

FE 사용 지점: [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [editor/createDraftSession.ts](../../../FE/src/features/editor/createDraftSession.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 편집 가능한 초안만. |
| 주요 입력·검증 | cursor·limit. |
| 성공 결과 | draftId·제목/요약·updatedAt·문서/저장 버전·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Draft 목록, 종결 근거 보존과 목록 제외를 구분. 빈 편집 화면을 행으로 강제 생성하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 타 계정 격리; 종결 후 늦은 조회가 Drafts에 다시 보이지 않게 갱신. |
| 검색·정렬·페이지 | updatedAt 내림차순→ID 오름차순; 페이지 필요. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음. |

<a id="api-cnt-004"></a>

## API-CNT-004 — 초안 재개

`GET /v1/me/drafts/{draftId}`

요구·기능: [REQ-WRITE-001](../FUNCTIONAL_SPEC/WRITING.md#req-write-001) · [REQ-WRITE-002](../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-004](../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005)

FE 사용 지점: [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [editor/createDraftSession.ts](../../../FE/src/features/editor/createDraftSession.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 소유자만. |
| 주요 입력·검증 | draftId. |
| 성공 결과 | 문서 schemaVersion·편집 version·서버 저장 version·발행 옵션·참조 Asset·updatedAt. 종결 시 편집 불가와 기존 결과 조회 연결. |
| 논리 데이터·상태·함께 확정할 효과 | Draft 읽기. 저장 문서 복원, 세션 Undo/Redo는 재생성하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 없음/타인/종결/조회 실패 구분. 이미지 준비 상태와 payload 일치 확인. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 이미지 조회 AST-004, 발행 결과 CNT-007. |

<a id="api-cnt-005"></a>

## API-CNT-005 — 초안 최초 저장·자동 저장

`PUT /v1/me/drafts/{draftId}`

요구·기능: [REQ-WRITE-001](../FUNCTIONAL_SPEC/WRITING.md#req-write-001) · [REQ-WRITE-002](../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-WRITE-004](../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-007](../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

FE 사용 지점: [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [editor/editorModel.ts](../../../FE/src/features/editor/editorModel.ts) · [editor/createDraftSession.ts](../../../FE/src/features/editor/createDraftSession.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 편집 가능 Draft. 최초 저장은 충돌하지 않는 생성 ID와 create-if-absent 조건. |
| 주요 입력·검증 | schemaVersion 3 구조·단조 증가 문서 version·제목/본문/blocks/marks/images/mentions·publishing·operationId·expectedStoredVersion(최초 저장은 저장본 부재 조건, 기존 상세의 0 표현과 대응). 서식/링크/참조 검증. 링크 http/https·host 검증, scheme 생략 https 보완, 인증정보/공백/실행 scheme 거부. 지원 블록/mark/멘션 참조를 평문으로 손실시키지 않음. |
| 성공 결과 | 확정 Draft 문서/옵션·저장 version·updatedAt. 오래된 동일 재전송은 적용 여부와 최신 상태를 구분. |
| 논리 데이터·상태·함께 확정할 효과 | content가 snapshot·발행 옵션·DocumentReference를 같은 확정 단위로 저장. 미제출 Undo 이력 없음. 저장용 버전은 Undo 후에도 증가. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. FE의 stale save는 최신값 반환/재조회로 적응하되 새 입력 덮기 금지. 동일 문서 version의 다른 내용 충돌. 종결 후 어떤 ID 재시도도 초안 부활 금지. Close/Next flush 실패 세 선택 유지. |
| 검색·정렬·페이지 | 단건. 600ms는 FE debounce이며 서버 SLA 아님. |
| 외부 의존·관련 영향·상세 설계 | 파일 준비/참조 사용 권한 검사. 신규 ID 형식·기존 FE newId 매핑·충돌 HTTP/DTO 상세 T02/T08. |

<a id="api-cnt-006"></a>

## API-CNT-006 — 초안 발행 확정

`POST /v1/me/drafts/{draftId}/publications`

요구·기능: [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-006](../FUNCTIONAL_SPEC/WRITING.md#req-write-006) · [REQ-WRITE-007](../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

FE 사용 지점: [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [editor/publishing.ts](../../../FE/src/features/editor/publishing.ts) · [editor/PublishPreview.tsx](../../../FE/src/features/editor/PublishPreview.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 모든 로그인 회원의 본인 유효 초안; 선택 Publication 작성권 재검사. |
| 주요 입력·검증 | operationId·expectedStoredVersion·고정 documentVersion/내용 비교 근거·옵션. 제목 nonblank, 본문 텍스트 또는 이미지, 토픽0~5/중복 없음. authorId/name은 서버 확인. |
| 성공 결과 | receipt·storyId·draftId·작성자·확정 본문/옵션 비교 근거·publishedAt. |
| 논리 데이터·상태·함께 확정할 효과 | Story·불변 revision·토픽·확정 참조·PublishReceipt·Draft 종결을 하나로 확정. 알림/색인 등 필요 후속 전달은 내구성 있게 분리. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 동일 명령/내용은 기존 결과, 다른 내용 충돌. 응답 유실은 CNT-007. pending/uncertain에 편집·새 발행·닫기 제한. 외부 이미지 불완전이면 성공 아님. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 업로드는 선행 완료 확인, JDBC로 롤백하지 않음. 발행 글 수정/삭제·Publication 승인 단계 없음. |

<a id="api-cnt-007"></a>

## API-CNT-007 — 발행 결과 재확인

`GET /v1/me/drafts/{draftId}/publications/{operationId}`

요구·기능: [REQ-WRITE-006](../FUNCTIONAL_SPEC/WRITING.md#req-write-006) · [REQ-WRITE-007](../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

FE 사용 지점: [editor/createDraftSession.ts](../../../FE/src/features/editor/createDraftSession.ts) · [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 해당 Draft/명령 소유자. |
| 주요 입력·검증 | draftId·operationId. |
| 성공 결과 | 확정 receipt/글 또는 미확정·처리 중/불명 상태. 불일치 원초안/내용을 성공으로 응답하지 않음. |
| 논리 데이터·상태·함께 확정할 효과 | PublishReceipt 조회; 초안 목록에서 사라져도 종결 근거 조회 가능. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 미발견이 새 발행 허가/롤백 증거는 아님. 같은 고정 명령으로 재시도하거나 재조정; 두 번째 Story 생성 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 범용 모든 명령 작업 테이블/서버 큐를 강제하지 않음; 상태 조회 의미 상세 T02. |

<a id="api-cnt-008"></a>

## API-CNT-008 — 발행 토픽 검색·선택 사전

`GET /v1/publishing/topics`

요구·기능: [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005)

FE 사용 지점: [editor/PublishTopics.tsx](../../../FE/src/features/editor/PublishTopics.tsx) · [editor/publishing.ts](../../../FE/src/features/editor/publishing.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자, 사전 조회. |
| 주요 입력·검증 | q; NFD 후 결합 악센트·공백 제거·소문자 이름 부분 일치. 선택 ID를 함께 검증할 수 있어야 함. |
| 성공 결과 | 유효 토픽 후보·사전 버전/완전성. q 없음은 기본 토픽 우선→나머지 이름·ID순, q 있음은 카탈로그 일치 순. |
| 논리 데이터·상태·함께 확정할 효과 | catalog 읽기. 선택 Save는 CNT-005의 Draft 옵션만 저장. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. ready 아닌 사전으로 Save 허용하지 않음. 검색 취소는 요청/화면만 종료. |
| 검색·정렬·페이지 | 사전 전체 또는 제한 페이지 기술 선택. 선택 ID 누락과 페이지 미수신을 구분; 검색/페이지 한도 T02/T05. |
| 외부 의존·관련 영향·상세 설계 | Explore 단어별 AND와 같은 검색 API로 합치지 않음. |

<a id="api-cnt-009"></a>

## API-CNT-009 — 발행 가능 Publication 조회

`GET /v1/me/publishing/publications`

요구·기능: [REQ-WRITE-005](../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-006](../FUNCTIONAL_SPEC/WRITING.md#req-write-006)

FE 사용 지점: [editor/publishing.ts](../../../FE/src/features/editor/publishing.ts) · [editor/PublishPreview.tsx](../../../FE/src/features/editor/PublishPreview.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자. |
| 주요 입력·검증 | 현재 계정·cursor/limit 필요 여부. |
| 성공 결과 | 작성 가능한 Publication ID·이름과 명시적 No publication 선택. |
| 논리 데이터·상태·함께 확정할 효과 | catalog PublicationWriteAccess 조회. read 권한만 있는 Publication을 write 권한으로 사용하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 목록 성공이 발행 순간 권한 보장은 아님; CNT-006에서 재검사. |
| 검색·정렬·페이지 | 목록 조회; 후보 규모에 맞는 제한/페이지 T02. |
| 외부 의존·관련 영향·상세 설계 | 권한 공급·관리 방식은 T02. 기존 두 mock ID를 운영 허용 목록으로 복사하지 않음. |

<a id="api-cnt-010"></a>

## API-CNT-010 — 멘션 후보 조회

`GET /v1/mention-candidates`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003)

FE 사용 지점: [editor/StoryEditorScreen.tsx](../../../FE/src/features/editor/StoryEditorScreen.tsx) · [editor/editorModel.ts](../../../FE/src/features/editor/editorModel.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자. |
| 주요 입력·검증 | @ 다음의 q·cursor·limit, 유효 사용자 ID 반환; 표시 이름으로 동일인 판정 금지. 현재 FE는 커서 앞의 유효 @문맥에서 공백/@ 없는 입력을 추출하고, 빈 q에는 후보를 조회하지 않고 입력 안내를 표시한다. q와 후보의 name + handle(없으면 ID)을 toLocaleLowerCase 후 마침표·하이픈 제거하여 부분 일치로 비교한다. Explore의 단어별 AND나 발행 토픽의 악센트 제거 규칙을 대신 적용하지 않음. |
| 성공 결과 | writerId·name·handle·필요한 공개 사진 후보. |
| 논리 데이터·상태·함께 확정할 효과 | account 공개 query; 멘션 삽입은 CNT-005 문서 참조. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 빈 후보·실패/재검색 구분; 오래된 검색/닫힌 편집기에 삽입하지 않음. |
| 검색·정렬·페이지 | writer만 검색하고 기존 디렉터리 순서의 일치 항목을 유지. Publication을 후보로 반환하지 않음. 서버의 동일 대소문자/locale 대응·최대 검색 길이·페이지 크기는 T02/T05/T08; 현재 180ms는 FE 대기이며 서버 정책 아님. |
| 외부 의존·관련 영향·상세 설계 | 삽입만으로 대상 알림 발송 안 함; 이벤트 조건은 NOTIFICATIONS_STATS 내부 경계. |

<a id="api-ast-001"></a>

## API-AST-001 — 외부 사진 검색

`GET /v1/assets/image-candidates`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [editor/ImagePickerSheet.tsx](../../../FE/src/features/editor/ImagePickerSheet.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 작성자. |
| 주요 입력·검증 | provider=unsplash 후보·q·cursor·limit. 임의 외부 URL/호스트를 입력받아 가져오지 않음. |
| 성공 결과 | providerAssetId·미리보기·설명·크레딧·치수·선택 준비 참조. |
| 논리 데이터·상태·함께 확정할 효과 | assets 외부 검색 adapter 조회. 아직 개인 업로드나 문서 확정 참조 아님. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L/G-X. 0건/권한/공급자 실패 구분; 같은 query 재시도. |
| 검색·정렬·페이지 | 공급자 검색/페이지 필요. 현재 fixture NFC/trim/소문자 포함검색과 실제 검색 매핑 T02. |
| 외부 의존·관련 영향·상세 설계 | Unsplash 실제 API·키·출처/사용 계약 미확인(E05); 별도 준비 전 mock을 실제 결과로 표시하지 않음. |

<a id="api-ast-002"></a>

## API-AST-002 — 사진 업로드·선택 준비 시작

`POST /v1/me/asset-preparations`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, purpose=editor/profile. |
| 주요 입력·검증 | operationId·origin=camera/library/unsplash·파일 형식/치수/크기 또는 검증 후보 ID. 사용자 입력 bucket/path/임의 다운로드 URL 거부. |
| 성공 결과 | preparationId·assetId·제한 업로드 방법 또는 외부 사진 준비 상태·후속 확인 경로. |
| 논리 데이터·상태·함께 확정할 효과 | assets가 파일 준비 근거·임시 보유를 관리. 업로드와 Profile/Draft 저장은 분리. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 동일 선택 재시도 중복 파일 제어, 새 선택은 별도 준비. picker 취소는 호출 전 종료; 요청 후 불명은 기존 준비 확인. 접수/확인 응답 유실 뒤 준비 결과는 AST-007로 조회하거나 같은 operationId로 접수 결과 재확인. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | Storage/Unsplash 외부 호출·파일 제한/만료 수치 T02/T06. 직접 업로드/서버 경유 선택은 후속, E02. |

<a id="api-ast-003"></a>

## API-AST-003 — 파일 준비 완료 확인

`POST /v1/me/asset-preparations/{preparationId}/confirmation`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 준비 소유자. |
| 주요 입력·검증 | preparationId·operationId·업로드 완료 증거. 클라이언트 MIME·성공 boolean만 신뢰하지 않음. |
| 성공 결과 | 검증한 ready/pending/failed·Asset 메타데이터/버전·접근 참조. |
| 논리 데이터·상태·함께 확정할 효과 | 실제 파일 형식/크기/존재 확인 후 ready. 아직 문서/프로필 확정 아님. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 확인 재전송은 같은 Asset 상태, 실패는 원본 폼 보존. DB 실패 뒤 파일 고아 회수 근거 유지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 파일 검증과 짧은 DB 반영 분리. 확인 전 참조 발행 금지. pending 결과의 후속 읽기는 AST-007. |

<a id="api-ast-004"></a>

## API-AST-004 — 파일 메타데이터·읽기 접근

`GET /v1/assets/{assetId}/access`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-SHARE-004](../FUNCTIONAL_SPEC/SHARING.md#req-share-004) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts) · [downloads/types.ts](../../../FE/src/features/downloads/types.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 참조하는 프로필/Story의 독자 또는 소유 Draft/준비의 본인. 업로더만으로 공개 읽기를 막거나 URL 보유만으로 private 읽기 허용하지 않음. |
| 주요 입력·검증 | assetId·목적/참조 문맥·요구 파일 version. |
| 성공 결과 | 치수·형식·출처·ready 상태와 제한된 읽기 접근 정보. secret URL은 로그 제외. |
| 논리 데이터·상태·함께 확정할 효과 | assets가 account/content 공개 query로 참조 권한 확인. AssetReference는 파생 사용 투영. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 없음/미준비/권한/만료 구분. 재발급도 최신 권한 검사, 캐시 URL을 무기한 권한으로 쓰지 않음. |
| 검색·정렬·페이지 | 단건. 다중 자산 접근 최적화는 같은 권한으로 상세 설계. |
| 외부 의존·관련 영향·상세 설계 | E02/T02/T06: 공개/비공개 버킷·서명/프록시 방식 및 철회 지연 계약 필요. |

<a id="api-ast-005"></a>

## API-AST-005 — 편집 중 임시 파일 보유

`PUT /v1/me/asset-holds/{holdId}`

요구·기능: [REQ-WRITE-002](../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-WRITE-004](../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인 편집 세션·준비된 본인 사용 가능 자산. |
| 주요 입력·검증 | holdId·assetIds·세션/제출 문맥·expectedVersion·operationId. 서버는 대상별 사용 가능 여부 검증. |
| 성공 결과 | 확정 임시 보유 목록·version·수명 정보(구체 기간 미정). |
| 논리 데이터·상태·함께 확정할 효과 | assets 임시 보유만 변경. 현재 문서/Undo/제출 중 참조 보호; 확정 원본은 Profile/DocumentReference. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 이전 갱신이 최신 Undo 보유를 지우지 않음. 서버 정리와 새 참조 경쟁 검증. |
| 검색·정렬·페이지 | 제한된 ID 집합; 숫자 상한 T02/T08. |
| 외부 의존·관련 영향·상세 설계 | 서버 보유 API는 원격 파일 정리가 있는 경우의 후보. 기기 전용 자원은 N02로 처리. |

<a id="api-ast-006"></a>

## API-AST-006 — 편집 임시 보유 해제

`DELETE /v1/me/asset-holds/{holdId}`

요구·기능: [REQ-WRITE-002](../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 보유 소유자, 닫기/교체 후 해당 수명 종료. |
| 주요 입력·검증 | holdId·operationId·기대 보유 세대. |
| 성공 결과 | 해제 확인. 실제 파일 즉시 삭제 성공과 구분. |
| 논리 데이터·상태·함께 확정할 효과 | 임시 보유 제거, 확정/다른 세션/제출 중 참조 있는 파일은 유지. 정리는 내부 작업. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 반복 해제 안전; 이미 끝난 세대의 늦은 해제가 새 hold를 삭제하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 삭제 실패는 재처리 대상. 사용자 임의 Asset DELETE API는 제공하지 않음. |

<a id="api-ast-007"></a>

## API-AST-007 — 사진 준비 결과 조회

`GET /v1/me/asset-preparations/{preparationId}`

요구·기능: [REQ-WRITE-003](../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [editor/imageSource.ts](../../../FE/src/features/editor/imageSource.ts) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 준비 소유자 본인. |
| 주요 입력·검증 | preparationId. |
| 성공 결과 | pending/ready/failed·assetId·검증 결과·메타데이터·version. |
| 논리 데이터·상태·함께 확정할 효과 | Asset 준비 결과 읽기; 문서/프로필 최종 Save와 별개. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 외부 사진 준비/업로드 확인 응답 유실을 재조회. 조회로 새 파일을 만들지 않음. 취소된 선택의 늦은 ready를 새 편집에 삽입하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | AST-002/003이 비동기일 때 필요한 조건부 결과 조회. 준비 실패의 재시도/정리·보존 기간 T02/T06. |
