# Software 구성

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](../DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](../DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**현재 설계 진척 — 2026-12-04:** [목록·소통·탐색·공유](../DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 20개 테이블·61개 API와 기기 공유 경계를 작성·검토했다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)이며 실제 실행 검증과 구분한다. [작성·검토 기록](../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)이 최신 판정 원본이다. 계정 P01은 Facebook 제외로 종결했고 남은 계정 메뉴 계약은 재대조했다. 콘텐츠16/17·Unsplash 영속 오프라인 CA-P03 및 실제 연동 검증은 별도 잔여다. 현재 서비스10단계의5 내부 영역3이며 모바일 재현7단계와 구분한다. 다음은 결제·구독·혜택·미디어 상세 설계다. 전체 DB/API·통합 DDL/OpenAPI·실제 연동은 미완료이며 아래 이전 시점의 기록은 당시 이력이다.

기준일: 2026-11-17. 이 문서는 목표 구성이다. 실제 구현 상태는 [현황](COMMON/IMPLEMENTATION_STATUS.md)을 따른다.

**제품 범위 적용:** [현재 FE·Medium 전체 재현](../PROJECT_SCOPE.md#reproduction-baseline-20261202)이 7단계 기준이다. [요구사항 정의서](../DESIGN/REQUIREMENTS.md)를 작성했으며 멤버십·구독·결제·혜택까지 현재 흐름을 유지해 기능 명세·DB/API·실제 연동으로 연결한다. 아래 기술 구성은 출발점이며 뉴스 읽기만의 범위 제한이 아니다.

**후속 서비스 방향:** 무료 `contents`·AI 추가·멤버십 안내 주석 처리는 현재 재현 이후 별도 작업이다. 이를 이유로 현재의 실제 구독/결제 연동을 제외하지 않는다. 기존 `Web/`은 유지하며 [실행·연동 경계](../../Web/README.md)를 따른다.

현재 상세 동작은 [전체 기능 명세](../DESIGN/FUNCTIONAL_SPEC.md), 작성·검토 근거는 [TODO 체크리스트](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md)를 따른다. 이 명세를 입력으로 DB·API를 설계하며 화면 타입만으로 서버 계약을 확정하지 않는다.

**데이터 관계 설계 — 2026-12-03:** [전체 재현 범위의 논리 초안](../DESIGN/DATA_MODEL.md)과 [요구 ID별 작성·검토](../../TODO/DATA_MODEL_CHECKLIST.md)를 추가했다. 아래 초기 구성의 예시 모델보다 현재 기능 명세에 연결한 관계를 우선한다. [전체 API 윤곽](../DESIGN/API_OUTLINE.md)과 [작성·검토 근거](../../TODO/API_OUTLINE_CHECKLIST.md)를 추가했고 API 대조에 따라 이력 삭제 경계를 보완했다. 후속 [공통 기준·전체 테이블 구성](../DESIGN/DB_API_FOUNDATION.md)과 [검토 기록](../../TODO/DB_API_FOUNDATION_CHECKLIST.md)을 작성했다. 다음은 영역별 DB·API 상세 설계이며 전체 상세 설계·실제 테이블·서버 구현은 미완료다.

## 확정 방향과 구현 기본안

| 구분 | 확정 방향 | 구현 기본안 또는 미정 |
| --- | --- | --- |
| 서버 | Kotlin + Spring Boot | Spring MVC, Spring Security, Spring Data JPA |
| DB | Supabase PostgreSQL, 서버에서 접근 | PostgreSQL JDBC, HikariCP, Flyway |
| 인증 | 현재 FE의 가입·로그인 수단과 흐름 유지 | 기존 Supabase Auth·Google 방향을 출발점으로 제공자별 연동과 Spring JWT 검증 계약 명세 |
| 트랜잭션 | Spring의 `@Transactional` | 명령을 수행하는 application service가 경계 소유 |
| 모바일 | React Native, iOS + Android | 현재 TypeScript·Expo 기반 구현. 서버 상태 도구는 실제 연동 설계에서 구체화 |
| 공개 안내 Web | 별도 `Web/` React + TypeScript | 홈·콘텐츠·출시 안내·개인정보·약관·지원 여섯 페이지 로컬 구현, 실제 운영 정책·호스팅 미확정 |
| 파일 | Supabase Storage | 버킷 공개 여부·파일 접근 계약은 용도별 결정 |
| 서버 구조 | 단순한 구성으로 시작 | 하나의 배포 단위인 modular monolith |
| 빌드·검증 | 테스트 코드를 작성하고 검증 | Gradle Kotlin DSL, JUnit Jupiter, MockK, Testcontainers |
| 호스팅·버전 | 아직 선택하지 않음 | 초기화 시 공식 호환성을 확인하고 버전 고정 |

세부 도구는 이번 문서에서 제안한 출발점이다. 회사별 기술을 전부 도입하거나, 문서만으로 도구가 설치됐다고 표현하지 않는다.

## 요청의 경로

```text
React Native ── 로그인·세션 갱신 ──> Supabase Auth
     │
     └── Supabase access token + 업무 요청 ──> Spring Boot
                                                │
                                                ├── JPA/JDBC ──> Supabase PostgreSQL
                                                ├── 파일 처리 ──> Supabase Storage
                                                └── RSS·AI 공급자
```

- 기사·좋아요·북마크 등 업무 데이터는 Spring API로 처리한다.
- Google에서 받은 ID 토큰과 Supabase가 발급한 앱용 access token을 구분한다. 업무 API에는 Supabase access token을 사용한다.
- Supabase Auth를 쓴다고 Spring에서 별도의 access/refresh token 체계를 다시 만들지 않는다.
- Auth는 신원·세션을, Spring은 서비스 권한·업무 규칙을 담당한다.
- 모바일의 Storage 직접 업로드가 필요해지면 서명 URL 등 별도 계약을 만든다. 현재 직접 업로드 기능은 확정하지 않았다.

## 단순하게 유지할 경계

- 서버는 기능별 패키지로 나누되 배포 단위는 하나로 시작한다.
- 다른 기능의 DB 테이블을 임의로 쓰지 않고 소유 기능의 공개 application 기능을 호출한다.
- 외부 RSS·AI·Storage는 adapter 경계를 둔다. 단순 서비스마다 interface와 구현체를 기계적으로 만들지 않는다.
- Kafka·Redis·Kubernetes·MSA·CQRS·이벤트 소싱은 초기 필수 요소가 아니다. 문제와 도입 효과가 생기면 결정한다.
- API 계약, 중요한 테스트, 실패 복구, 실행 로그는 처음부터 갖춘다.

## 배포 구분

React Native 앱은 iOS·Android 빌드와 기기 설치·스토어 배포가 필요하다. Vercel의 웹 배포를 네이티브 앱 배포 완료로 취급하지 않는다. 도메인은 필요하면 백엔드 API나 공개 안내 페이지에 사용하며, 구매처와 서버 호스팅은 별개로 결정한다.

백엔드 지역은 사용자와 DB 지연을 고려한다. 실제 Supabase 리전은 아직 확인하지 않았다. Docker·CI 구성과 호스팅 선택은 실행 코드 초기화 이후 진행한다.

## 영역별 문서

- [Backend](BACKEND_AGENT/README.md)
- [DB와 스키마](DB_AGENT/README.md), [Supabase 설정](DB_AGENT/SUPABASE_SETUP.md)
- [모바일](FRONT_AGENT/README.md), [UX](../UXUI_AGENT/README.md)
- [API 계약](COMMON/API_CONTRACT.md), [검증·작업 규칙](COMMON/QUALITY_AND_WORKFLOW.md)
