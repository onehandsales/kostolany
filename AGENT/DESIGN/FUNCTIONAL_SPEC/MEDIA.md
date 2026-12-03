# 듣기·다운로드·앱 아이콘 기능 명세

기준일: 2026-12-03 · 코드 HEAD: `3c905ea`

[전체 색인](../FUNCTIONAL_SPEC.md) · [작성·검토 체크리스트](../../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md) · [공통 계약](COMMON.md)

듣기 상태 시뮬레이션과 실제 음성 출력, 메모리 다운로드와 영속 오프라인 파일, 선택한 아이콘과 OS 적용 결과를 구분한다. 실제 엔진·파일 수명은 T06의 기술 설계 대상이다.

근거 코드: [createListeningStore.ts](../../../FE/src/features/listening/createListeningStore.ts) · [ListeningPlayer.tsx](../../../FE/src/features/listening/ListeningPlayer.tsx) · [ListeningOptionSheet.tsx](../../../FE/src/features/listening/ListeningOptionSheet.tsx) · [listeningOptions.ts](../../../FE/src/features/listening/listeningOptions.ts) · [createDownloadStore.ts](../../../FE/src/features/downloads/createDownloadStore.ts) · [DownloadControl.tsx](../../../FE/src/features/downloads/DownloadControl.tsx) · [DownloadProvider.tsx](../../../FE/src/features/downloads/DownloadProvider.tsx) · [createAppIconStore.ts](../../../FE/src/features/app-icon/createAppIconStore.ts) · [AppIconScreen.tsx](../../../FE/src/features/app-icon/AppIconScreen.tsx) · [types.ts](../../../FE/src/features/app-icon/types.ts)

원본 연결: F26, F27, F28, F48, F60 — [흐름별 대조](TRACEABILITY.md#medium-flows). 원본의 관찰·미수록 경계와 현재 FE 보완을 구분한다.

<a id="req-media-001"></a>

## REQ-MEDIA-001 — 글 듣기·재생 제어·옵션

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | 접근 가능한 글의 Listen에서 시작하며 Member/Friend 자격 확인. 자격 부족은 기존 멤버십 안내, 계정/글/자격 변경 때 현재 작업을 재검사한다. |
| 입력·검증 | 유효 글/재생 길이·위치. 기본 1x/Emma. 현재 FE 속도 후보 0.5~4의 0.5 간격은 FE 보완이며 원본 전체 범위로 주장하지 않는다. 음성은 제공 ID 목록 중 선택한다. 음성 검색 입력은 최대 100 UTF-16 단위, NFC·trim·소문자로 정규화한 문자열이 이름·섹션·국가에 포함되는지 검사한다. 빈 검색은 전체 후보, 결과 없음은 No voices found이며 옵션 저장 중 검색 입력을 막는다. |
| 처리·성공 상태 | idle→loading→playing/paused/error, 끝에 도달하면 ended. 같은 글의 Listen은 loading 중 중복 준비 없이 대기하고 error이면 재준비하며 준비 완료 상태에서는 재생/일시정지를 전환한다. 다른 글은 이전 요청을 중단하고 위치0에서 준비한다. seek/10초 뒤로/30초 앞으로는 0~전체 길이로 제한하며 ended에서 재생하면 위치0부터 시작한다. 미니/확장은 같은 상태이고 접기는 종료가 아니다. 속도/음성은 Done 적용, 글 열기·공유·종료는 기존 연결을 사용한다. |
| 실패·취소·복귀·재진입 | 준비 실패는 같은 글 Retry, 옵션 Done 전 취소/뒤로는 확정값 유지, 적용 실패는 선택 유지·Retry, 음성 검색 실패는 재검색. 현재 FE는 background에서 진행을 멈추고 foreground 복귀 후 사용자가 직접 재개한다. 닫기는 대상·위치·옵션을 초기 상태로 돌리며 단순 접기/본문 왕복과 다르다. 늦은 이전 글/계정 응답은 무시한다. |
| 소유·저장·삭제·연계 | 재생 위치/확장 상태와 옵션, 실제 음원 캐시의 수명을 구분한다. mock 진행 타이머는 실제 음성 출력이 아니다. Queue/AirPlay 등 현재 미지원 행동을 완료 기능으로 추가하지 않는다. |
| 수용 기준 | loading 중 재선택, 미니↔확장, pause/resume·seek 양끝·ended 재생, 다른 글 전환, background 중 정지·복귀 후 수동 재개, close 후 초기값, 옵션 Done/Cancel/실패·계정/자격 변경을 확인한다. 실제 음원 출력·재생 위치·엔진 오류는 연결 후 별도 검증한다. |

<a id="req-media-002"></a>

## REQ-MEDIA-002 — 목록 다운로드 관리

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | 확정된 비어 있지 않은 목록에서 시작, 시작 및 캐시 읽기 때 Member/Friend 권한 확인. pending 목록 변경이나 미준비 상태는 새 시작 금지. |
| 입력·검증 | 계정·목록·글·job ID와 글 버전, 현재 온라인 상태를 검증한다. 기존 완전하고 최신인 사본에는 같은 다운로드를 중복 생성하지 않는다. |
| 처리·성공 상태 | 시작→downloading→complete. 진행 버튼은 cancel, 완료 버튼은 사본 remove. 실패/중단은 받은 수와 전체 수를 구분하고 Retry한다. 같은 목록 내용으로 재시도할 때 현재 버전과 일치하는 기존 사본만 재사용하고 누락분을 받는다. 목록 내용이 바뀌었으면 새 스냅샷으로 다시 받는다. 목록/글 버전 변경은 outdated 표시와 Download again을 제공하며 자동 재다운로드하지 않는다. |
| 실패·취소·복귀·재진입 | 오류·취소 때 이미 받은 허용 사본과 미완료 상태를 구분해 유지한다. 사본 제거는 job 중단과 사본 제거. 화면 뒤로가기 자체를 목록 삭제로 보지 않는다. 재진입은 현재 작업/사본 상태를 읽고 늦은 취소 job 결과를 버린다. |
| 소유·저장·삭제·연계 | 사본은 계정·목록·글 버전으로 관리하며 원본 글/목록 삭제와 구분한다. 목록에서 빠진 글·권한 없는 글은 사본에서 재조정한다. 멤버십 자격 상실 시 새 다운로드·사본 읽기는 막지만 현재 계정의 사본 제거는 허용한다. 현재 메모리 자료를 앱 재실행 후 영속 보관으로 오인하지 않는다. |
| 수용 기준 | 중복 시작·부분 실패 후 유효 사본 재사용·누락분만 재시도·진행 취소·완료 삭제·outdated 수동 재다운로드를 확인한다. 다운로드 중 목록 변경·권한 상실·계정 변경, 자격 상실 후 사본 제거 허용도 확인한다. 받은 수만으로 전체 완료를 표시하지 않는다. |

<a id="req-media-003"></a>

## REQ-MEDIA-003 — 영속 오프라인 읽기

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | MEDIA-002로 확보한 자료를 앱 재실행·네트워크 단절 후 열 때 적용. 현재 계정과 최신 허용 자격 범위를 검사한다. |
| 입력·검증 | 저장된 본문/이미지의 소유 계정·원문 ID·버전·완전성·목록 접근을 검증한다. 저장 경로가 있다는 이유만으로 읽기 가능하다고 판정하지 않는다. |
| 처리·성공 상태 | 연동 후 허용된 본문과 사진을 오프라인에서 읽는다. 목록 삭제·접근권 소멸·계정/구독 변경 시 사본과 읽기 권한을 재조정한다. 현재 memory source에는 없는 영속 파일 동작을 충족해야 하는 요구다. |
| 실패·취소·복귀·재진입 | 파일 누락/손상/불완전은 읽기 실패와 재다운로드 안내. 오프라인 Retry가 새 네트워크 파일을 받은 것처럼 성공하면 안 된다. 닫기/뒤로가기는 원본 삭제가 아니며 재진입은 유효 사본을 다시 검사한다. |
| 소유·저장·삭제·연계 | 개인 캐시의 계정 격리, 파일 저장/삭제/정리 시점과 오프라인 자격 검증 방식은 T06에서 계약화한다. 원본 삭제 권한과 로컬 사본 제거를 분리한다. 자료에 없는 임의 보관 일수나 오프라인 유예 기간은 확정하지 않는다. |
| 수용 기준 | 실기기에서 다운로드→앱 종료→네트워크 차단→재실행→본문/사진 읽기, 타 계정 접근 거부, 권한 소멸 후 재조정, 손상/부분 저장 복구를 검증해야 완료다. 이번 단계는 해당 수용 조건의 명세만 완료한다. |

<a id="req-media-004"></a>

## REQ-MEDIA-004 — Friend 커스텀 앱 아이콘

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Settings/More app controls 또는 Friend 혜택에서 진입. Apply 직전 Friend 자격과 플랫폼 지원을 검사한다. |
| 입력·검증 | 제공 8개 ID(wordmark-black/white, founder-black/white, friend, throwback-2012/2015/2017) 중 선택. 실제 적용값과 같은 선택 또는 적용 중 중복 실행은 막는다. |
| 처리·성공 상태 | OS 적용 상태 조회→카드 임시 선택→Apply→어댑터 실제 결과 확인. 적용 결과가 요청 아이콘과 일치할 때만 성공. 기기 미지원과 자격 부족은 각각 안내한다. |
| 실패·취소·복귀·재진입 | Apply 전 닫기/뒤로가기는 선택만 취소. 실패는 선택 유지·재시도/상태 재조회. 실행 중 자격 변경이나 화면 이탈로 이미 OS에서 바뀐 결과를 되돌렸다고 가정하지 않는다. 재진입 시 실제 설치 아이콘을 다시 확인한다. |
| 소유·저장·삭제·연계 | 아이콘은 설치 단위, Friend 자격은 계정 단위. 로그아웃 시 자동 기본 아이콘 복원을 임의로 추가하지 않는다. 아이콘 적용이 구독 구매나 다른 기기 아이콘 변경을 뜻하지 않는다. |
| 수용 기준 | Friend/Member/free, 지원/미지원, 동일 아이콘·중복 Apply, 어댑터 실패/잘못된 응답, 성공 후 재진입의 실제 아이콘 일치를 확인한다. |
