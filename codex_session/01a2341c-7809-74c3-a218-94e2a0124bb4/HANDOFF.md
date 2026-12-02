# 맥북에서 이어갈 작업

프로젝트: Kostolany (`kostolany_project`)

## 최신 기준

현재 `FE/`와 보관된 `medium/`의 기능을 먼저 재현한다. **멤버십·구독·결제 흐름·혜택·이용 조건까지 포함한다.** 무료 서비스 전환·멤버십 안내 주석 처리·AI 콘텐츠 파이프라인·새 문의/탈퇴 정책은 재현 이후 별도 작업이다.

사용자가 직전 변경을 원복한 뒤 이 기준을 다시 확정했다. 원복 전 자체 서비스 정책을 현재 요구사항으로 되살리지 않는다. 현재 FE의 동작을 기준으로 기능 명세와 서버 계약을 만든다.

## 완료한 작업

- `AGENT/DESIGN/REQUIREMENTS.md`: 기능 요구 67개·공통 품질 9개, Medium 63개 흐름·FE 27개 기능 영역 연결.
- `TODO/REQUIREMENTS_01_RESULT.md`: 근거·검증·다음 작업 기록.
- AGENT·TODO 문서 15개 작성/갱신. FE·medium·Web 제품 파일은 유지했다.
- 링크 8,517개·앵커 6,092개 검사 통과, 기존 명시적 앵커 1,111개 보존. FE·medium·Web 추적 파일 1,151개 보존 확인.
- `main`의 `e04684423cdc43569957cc3a1c74340b74ac5730`으로 커밋 완료. 메시지: `docs: define FE and Medium reproduction requirements`.
- 사용자가 `codex_session` 폴더를 만들고 이 대화를 맥북으로 옮길 백업을 요청했다. 백업 산출물은 이 폴더에만 추가하고 원본 세션·프로젝트 파일은 수정하지 않는다.

## 다음 작업

7단계 중 요구사항 정의서를 작성했다. 다음 산출물은 **기능 명세서**, 그다음 기능별 데이터 관계·DB/API 계약이다. 멤버십/결제나 현재 작성·읽기·소통 기능을 먼저 제거하지 않는다. FE mock 성공과 실제 서버·인증·결제·발송·음성·오프라인 저장 완료는 구분한다.

맥북에서는 우선 `AGENT/README.md`, `AGENT/PROJECT_SCOPE.md`, `AGENT/DESIGN/REQUIREMENTS.md`, `TODO/MEDIUM_PARITY/EXECUTION_PLAN.md`의 현재 상태를 읽는다. 원본 데이터는 `medium/`, 동작 근거는 `FE/`, 인계 입력은 `TODO/FE_MEDIUM_BACKEND_HANDOFF.md`와 Parity22의 H01~H11이다.

기존 Android/iOS 사용자 검사는 종료한 범위와 별도 잔여를 보존하고 같은 검사를 다시 요청하지 않는다. 과거 자동 검사 수치를 새 실행 결과로 보고하지 않는다. 실제 Mac resume·코드 실행 검증은 백업의 로컬 파일/DB 검사와 별개다.
