# 현재 FE·Medium 재현 요구사항 작성 결과

작성일: 2026-12-02 · 기준 HEAD: `16ce5acec0837b55e71d69168d5af069cfb54596`

<a id="review-20261205"></a>

## 2026-12-05 1단계 재검토 — 로컬 우선·공식 자료 보완

시작 HEAD `664fa09`, 작업 트리는 깨끗했다. 추적 파일 1,344개의 SHA-256과 수정 대상 두 문서의 사본을 저장소 밖 임시 경로에 확보했다. 2026-12-03 검토 기준 HEAD `1cae5a1` 이후 FE·medium·Web 변경이 없음을 확인했지만, 이를 적합성 증거로 대신하지 않고 아래 원본·코드·테스트 내용을 다시 대조했다.

**판정:** 기능 71개·품질 9개, 총 80개 요구를 문서 기준으로 재검토했다. 78개는 기존 요구를 유지하고 통계 2개는 공식 정의로 보완했다. 재현 기능의 추가·삭제나 새 제품 정책 선택은 없다. 기존 ‘추가 누락 0건’은 당시 로컬 자료 대조의 결과로 보존하며, 이번 결과는 최신 공식 보완 지시까지 적용한 별도 기록이다. 실제 실행·연동 완료 판정은 하지 않았다.

### 대조 범위와 근거

[프로젝트 범위](../AGENT/PROJECT_SCOPE.md#medium-official-fallback-20261205)의 로컬 우선·공식 보완, 멤버십/구독/결제/혜택 유지, Facebook/P01 제외를 적용했다. [공통 API 기준](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md)과 [지속 검증·작업 규칙](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification)에 따라 사용자 행동·서버 기술 계약·실제 외부 효과를 구분했다.

보관 자료는 [비교 기준](MEDIUM_PARITY/comparisonBaseline.json)의 F01~F63 분석에 있는 흐름 목적·관찰 동작·미수록 분기와 C01~C72를 대조했다. 200장 전체를 새로 시각 검사한 것은 아니다. 이번 차이 판정에 필요한 [F63 Monthly 원본 화면](<../medium/flows/Profile/Story stats/screens/02_sc_eece99396c944a4fac5e50820715f00a.png>)의 UTC/Updated daily와 [F54 플랜 원본 화면](<../medium/flows/Onboarding/Subscribing to Medium/screens/02_sc_4beaf37694cb429baac5c27b93a71ccf.png>)의 SGD 가격·혜택을 직접 확인했다. 화면의 수치·시각은 정책이나 실제 결제/집계 성공의 증거로 사용하지 않았다.

아래 E 식별자는 이번 기록 안의 근거 묶음이다. 각 요구의 상세 파일 연결은 [기존 요구사항](../AGENT/DESIGN/REQUIREMENTS.md#traceability)을 보존한다. 테스트 파일은 의도·기대 결과를 읽은 근거이며 이번 테스트 실행 결과가 아니다.

| 근거 | 직접 대조한 코드·테스트의 주요 내용 | 보관 흐름 |
| --- | --- | --- |
| E01 인증·온보딩 | [인증 상태](../FE/src/features/auth/createAuthStore.ts), [이메일 검사](../FE/src/features/auth/emailAuth.test.ts), [온보딩 source](../FE/src/features/onboarding/onboardingSource.ts): 제공자·취소·코드 세대·계정 분리·관심사/알림 확정 | F52/53/61 |
| E02 멤버십 | [타입](../FE/src/features/membership/types.ts), [선택 화면](../FE/src/features/membership/MembershipSheet.tsx), [거래 source](../FE/src/features/membership/createMockMembershipSource.ts): 가격 표시와 실제 상품, 처리 상태·플랜 제한·혜택·늦은 결과 | F54, F26/48/60 |
| E03 발견·추천 | [검색](../FE/src/features/search/catalogSearch.ts), [추천 조회](../FE/src/features/recommendations/useRecommendedArticles.ts), [추천 검사](../FE/src/features/recommendations/createRecommendationStore.test.ts): 검색 종류·정규화·탭·숨김/Undo·관계 필터 | F01~05/12/13/24 |
| E04 읽기 | [읽기 기록](../FE/src/features/reading-history/ReadingHistoryProvider.tsx), [삭제 검사](../FE/src/features/reading-history/ReadingHistoryDeletion.test.ts), [구절 타입](../FE/src/features/highlights/types.ts): 활성 본문 진입·버전/범위·삭제와 늦은 저장·재방문 | F14~16/25/29 |
| E05 작성 | [발행](../FE/src/features/editor/publishing.ts), [초안 source](../FE/src/features/editor/draftSource.ts), [발행 검사](../FE/src/features/editor/publishing.test.ts): 서식·사진·자동 저장·토픽/공개·중복 발행·불명 결과·발행 후 초안 봉인 | F07~11 |
| E06 목록 | [이름 검사](../FE/src/features/bookmarks/validateListName.ts), [공개 목록 source](../FE/src/features/public-lists/data/createMockPublicListSource.ts): 임시 선택/생성 확정·소유권·공개 철회·타인 저장·메모/순서/Undo | F37/41/42/45~47/49~51 |
| E07 프로필·소통 | [프로필 검증](../FE/src/features/profile/profileValidation.ts), [관계 source](../FE/src/features/community/data/createMockRelationshipSource.ts), [박수 source](../FE/src/features/reactions/data/createMockClapSource.ts), [댓글 source](../FE/src/features/responses/data/createMockResponseSource.ts), [행/정렬](../FE/src/features/responses/responseRows.ts), [신고 타입](../FE/src/features/moderation/types.ts): 권한·정규화·반응 차이·삭제 부모/답글·숨김·신고 | F17~23/30~36/38/55~57 |
| E08 공유 | [공유 타입](../FE/src/features/sharing/types.ts), [공유 시트 검사](../FE/src/features/sharing/ShareSheet.test.tsx): 대상별 권한·작성자/Friend 예외·카드 저장과 링크 공유·권한 철회 | F39/40 |
| E09 알림·Digest | [선호/항목 타입](../FE/src/features/notifications/types.ts), [알림 검사](../FE/src/features/notifications/notifications.test.ts), [Digest source](../FE/src/features/digest/createMockDigestSource.ts): 17개 설정·필드별 확정·중복·읽음·계정 전환·최근 10개 발행분 | F06/43/44/59 |
| E10 미디어·기기 | [듣기 source](../FE/src/features/listening/createMockListeningSource.ts), [듣기 검사](../FE/src/features/listening/createListeningStore.test.ts), [발행 글 다운로드](../FE/src/features/downloads/publishedDownload.ts), [아이콘 검사](../FE/src/features/app-icon/createAppIconStore.test.ts): 선택/취소·silent-mock·부분 사본·기기 적용 결과 | F26~28/48/60 |
| E11 설정·통계 | [표시 타입](../FE/src/features/settings/displayTypes.ts), [설정 화면](../FE/src/features/settings/SettingsExtrasScreen.tsx), [통계 source](../FE/src/features/story-stats/createMockStoryStatsSource.ts), [통계 검사](../FE/src/features/story-stats/storyStats.test.ts): 테마/계정 경계·UTC·주입 수치·0/null·정렬·Refresh | F24/58/62/63 |
| E12 Web | [경로/푸터](../Web/src/app/App.tsx), [언어](../Web/src/shared/LanguageProvider.tsx), [테마](../Web/src/shared/ThemeSwitcher.tsx), [문의 동작](../Web/src/features/support/ContactForm.tsx), [문의 검증](../Web/src/features/support/contact.ts): 6개 경로·저장·mailto/복사 | 기존 별도 Web, 모바일 범위 확대 없음 |
| E13 공통 | [탐색 연결](../FE/src/app/navigation/AppNavigator.tsx), E01~E12의 소유권·세션·재시도·자원 수명 및 위 공통 규칙 | C70~72, 전체 흐름의 연결 |

### 발견 사항과 수정 전후

| 항목·분류 | 수정 전 | 수정 후·이유·영향 |
| --- | --- | --- |
| R1 최신 근거 적용 기준의 누락 | 요구사항 §1은 FE·보관 자료만 명시. 범위 문서의 12월 5일 공식 보완 결정이 본문에 명시되지 않음 | 로컬 우선→없는 내용만 공식 보완, 차이/한계 기록, 최신 사용자 결정 우선을 명시. 최신 공식 전체를 새 재현 범위로 삼는 대안은 로컬 기준을 바꾸므로 적용하지 않음 |
| R2 통계 정의의 근거 보완 — REQ-STATS-001/002 | 인정·중복 정의 전부를 후속 계약에 유보. [기존 출처 색인](../medium/SOURCES.md)에도 공식 통계 설명이 있으나 요구사항에는 연결되지 않음 | 공식 문서를 직접 재확인해 공개 인정 정의와 일 단위 중복 제거 의미를 보충. 로컬에는 계산식이 없어 충돌 없음. UTC/Updated daily·조회 UI는 유지. 내부 식별/수집/완료는 미확인·기술 설계로 분리하며 2~5단계 영향 기록 |
| R3 현재 진행 안내의 혼동 | §7이 12월 3일 당시 ‘현재 다음은 DB/API’와 과거 9단계를 현재 안내로 사용 | 당시 기록을 이력으로 구분하고 현재 10단계 분류·요구사항→기능 명세→관계→API 윤곽 재검토 순서를 명시. 진행 문서나 다른 단계 체크리스트의 완료 표시는 변경하지 않음 |

기존 요구에서 재현 기준과 충돌하는 **새 기능·임의 제품 정책은 이번 대조 범위에서 추가로 발견하지 못했다.** 인증의 Facebook 흔적은 최신 제외 결정에 따른 후속 코드 제거 대상이며 요구사항 누락으로 다시 열지 않는다. 복원·외부 거래 확인·서버 권한·영속성·멱등성은 현재 기능을 실제 연결하기 위한 기술/연동 요구다. 캡처에 서버 내부 처리가 안 보인다는 이유로 이를 임의 기능으로 제거하지 않았다.

<a id="official-evidence-20261205"></a>

### 공식 자료 직접 확인과 적용 경계

모두 **2026-12-05 직접 열람**했다. 페이지 갱신일과 보관 화면 시점은 구분하며 이 자료로 과거 앱의 내부 동작을 입증하지 않는다.

| 출처·페이지 갱신일 | 적용 플랫폼·확인한 범위 | 로컬과의 차이·적용 한계 |
| --- | --- | --- |
| [Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats), 2026-11-13 | Web/App. View 5초 이상·Read 30초 이상, 사용자/일 중복 제거. Monthly 시간별, Lifetime 첫 달 시간별/이후 일별 갱신 | 인정 정의만 로컬 공백 보완. F63/FE의 Updated daily를 현재 갱신 간격으로 교체하지 않음. 추가 지표/탭 제외. guest·체류 누적·글별/월간 중복 키·일 경계·수집 완료의 내부 계약은 미공개 |
| [Adjust email preferences](https://help.medium.com/hc/en-us/articles/115004745947-Adjust-email-preferences), 2026-11-13 | Web/App 이메일 설정. Digest는 관심사 기반 및 편집 선정 글, 작가 구독 메일·사회 활동·멘션 등의 종류 확인 | 기존 Digest/이메일의 의미를 뒷받침. 정확한 tailored 기준·편성 수·발송 시각·보존 기간이나 Push/인앱 동등성은 확인 불가. 새 뉴스레터/항목·이메일 변경 UI를 추가하지 않음 |
| [Medium plans](https://help.medium.com/hc/en-us/articles/115004545567-Medium-plans), 2026-11-26 | 웹 USD 가격과 앱 스토어 가격의 차이, 월/연 및 현재 상품/혜택 안내 | F54 SGD 재현 표시값·현재 Member/Friend 구성 유지. 웹 연간 가격을 앱 연간 SKU로 대체하지 않음. 현재 공식의 Pro Writer Tools/TK Pro 및 일반 Member의 Friend Link 혜택으로 기존 자격을 확대하지 않음 |
| [Change your plan in the Medium app](https://help.medium.com/hc/en-us/articles/45307877984919-Change-your-plan-in-the-Medium-app), 2026-11-26 | Android Google Play, iPhone/iPad App Store. 청구 경로별 변경·확인과 공급자 적용 규칙 구분 | 최신 Friend 하향 변경 경로로 FE의 직접 Friend→Member 제한을 교체하지 않음. 우리 SKU·상품 그룹·변경 효력·실제 거래 검증의 근거는 별도 필요 |
| [About audio](https://help.medium.com/hc/en-us/articles/4635049283351-About-audio), 2026-11-11 | Web/App의 활성 멤버십·재생/속도/음성 선택. 현재 도움말은 영어 본문 지원과 초안 링크 듣기를 안내 | 로컬의 선택 목록·기존 Listen 진입을 유지. 선택 언어가 번역/합성 성공의 증거는 아님. 현재 없는 초안 공유/듣기를 추가하지 않고, 음성 ID·비영어 음원은 공급자 연동의 미확인 범위로 유지 |
| [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats), 2026-11-13 | Medium 통계 공통. 실시간 임시 수치와 중복/오류를 보정한 장기 수치를 구분하고 시간별 처리 설명 | 중복 제거·재집계 필요성을 뒷받침하지만 우리 수집 완료 증거나 원본 보존 기간은 제공하지 않음. 새 실시간 UI·배치 주기를 추가하지 않음 |
| [Story’s detailed stats page](https://help.medium.com/hc/en-us/articles/34831991136151-Story-s-detailed-stats-page), 2026-11-13 | 글별 상세 통계. Lifetime Reads의 30초 정의도 확인. 이 화면의 Lifetime/Monthly 갱신 간격은 Stats 총괄 화면과 별도로 안내 | 같은 이름의 지표/화면이라도 적용 범위 구분. 로컬에 없는 글별 상세 분석 화면을 추가하지 않으며 Monthly 합계와 글별 중복 키의 정확한 대응은 여전히 미확인 |
| [What happens to your story when you publish](https://help.medium.com/hc/en-us/articles/360018677974-What-happens-to-your-story-when-you-publish-on-Medium), 2026-11-13 | Web/App 및 이메일 유통. Digest는 일간/주간, 관심사·팔로우·읽기 이력 기반 추천이며 모든 팔로워에게 모든 글이 포함되는 보장은 아님 | 기존 개인화 Digest의 의미 확인. 실제 편성 수·발송 시각·tailored 판정식은 없음. 외부 메일 주소 가져오기·Publication 운영·Boost 운영 UI로 확대하지 않음 |
| [Partner Program earnings calculation](https://help.medium.com/hc/en-us/articles/360036691193-Medium-Partner-Program-earnings-calculation), 2026-11-11 | Partner Program의 유료 글/유료 회원 수익 산정. 활동 시간·idle 제외, 듣기 합산 및 별도 UTC 정산 기준 설명 | 일반 Views/Reads의 수집 프로토콜과 같은 계약이라고 단정할 수 없음. 세부 비활성 판별/재진입 누적 규칙은 미확인. 수익 산정·듣기 횟수 한도·정산 지연을 현재 통계 정책으로 전용하지 않음 |
| [Medium Privacy Policy](https://help.medium.com/hc/en-us/articles/213481328-Medium-Privacy-Policy), 페이지 갱신 2026-11-13·본문 효력일 2022-03-24 | Web/App 등 Medium 서비스. 유럽 추가 고지의 Data Retention은 활성 계정·계정 종료 후 14일 내 삭제와 목적/의무상 다른 자료 보관을 구분 | 계정 데이터와 개별 발송/측정 로그의 수명이 같다는 근거가 아님. 이 숫자를 NS-U03 전체 TTL로 복사하거나 이번 범위 밖 계정 삭제 정책·새 화면을 추가하지 않음. 우리 서비스의 법적 적합성을 판정한 자료도 아님 |

<a id="requirement-verdicts-20261205"></a>

### 요구사항별 검토 판정

‘유지’는 이번 근거 대조에서 요구를 바꿀 오류가 없다는 뜻이다. ‘기술/연동’은 기존 행동 보존에 필요한 내부 계약 또는 실제 연결 후 검증을 뜻하며, 실측 성공이나 공급자 확인 완료가 아니다. ‘공식 보완’은 R2 적용이다. 두 통계 요구 외 78개 행의 내용은 변경하지 않았다.

| 요구 ID | 근거 | 판정 | 확인한 행동·경계 |
| --- | --- | --- | --- |
| REQ-AUTH-001 | E01 | 유지·연동 | 가입/로그인 제공자 차이, Facebook 제외 |
| REQ-AUTH-002 | E01 | 유지·연동 | 6자리·재전송 세대·오류·약관 복귀, 모의 만료값 제외 |
| REQ-AUTH-003 | E01/E13 | 유지 | 로그인 맥락 복귀, 변경 자동 재실행 없음 |
| REQ-AUTH-004 | E01/E13 | 유지·기술 | 로그아웃 확인/실패, A→B→A·늦은 결과 |
| REQ-AUTH-005 | E01 | 유지 | 관심사 Next·개별 Follow·진행 재개 |
| REQ-AUTH-006 | E01/E09 | 유지·연동 | Enable/Skip·OS 거부·앱 선택 저장 분리 |
| REQ-MEM-001 | E02 | 유지 | 온보딩/설정/혜택 제한의 공통 진입 |
| REQ-MEM-002 | E02 | 유지 | Member/Friend·월/연·보관 SGD, 연간 가격 미확인 |
| REQ-MEM-003 | E02 | 유지·기술/연동 | 실제 상품/계정/통화 검증, 지역 가격 미설정 |
| REQ-MEM-004 | E02 | 유지·연동 | 선택→대기→성공→환영·복귀 |
| REQ-MEM-005 | E02 | 유지 | 오류·닫기·계정 전환·선택 보존 |
| REQ-MEM-006 | E02 | 유지·기술/연동 | 확정 거래와 응답 일치, 닫기가 외부 취소는 아님 |
| REQ-MEM-007 | E02/E13 | 유지·기술 | 같은 거래 재처리·충돌·늦은 응답 |
| REQ-MEM-008 | E02 | 유지·연동 | 같은 플랜 비활성·Friend 하향 제한·효력 확인 |
| REQ-MEM-009 | E02/E08/E10 | 유지·기술 | 세션/등급·실행 시점 자격 재검사 |
| REQ-MEM-010 | E02 | 유지·기술/연동 | 복원·재실행의 거래 소유권, 중복 청구 방지 |
| REQ-MEM-011 | E02 | 유지·기술/연동 | 갱신/해지/환불 결과 동기화, 화면 미수록 구분 |
| REQ-MEM-012 | E02/E08 | 유지 | 혜택 설명과 실행 범위, 새 paywall/무료 횟수 없음 |
| REQ-DISC-001 | E03 | 유지 | Home 3탭·관계별 Following·조회 상태 |
| REQ-DISC-002 | E03 | 유지 | 검색 5종류·입력/닫기/종류 초기화·늦은 조회 |
| REQ-DISC-003 | E03 | 유지 | Explore·큐레이션·토픽/관련 토픽 |
| REQ-DISC-004 | E03 | 유지·기술 | 추천 조정 4탭·필터·관심사, 내부 순위 미공개 |
| REQ-DISC-005 | E03 | 유지 | Show less 확인·숨김/Undo, 저장/반응 삭제와 별개 |
| REQ-READ-001 | E04 | 유지 | 본문/메타데이터·접근·오류 |
| REQ-READ-002 | E04 | 유지 | 읽기 수준·임시 선택/기본값, 실제 AI 추가 없음 |
| REQ-READ-003 | E04 | 유지·기술 | 구절 버전/범위·목록·원문 이동/제거 |
| REQ-READ-004 | E04/E08 | 유지 | guest Copy·구절 응답/공유·선택 지원 경계 |
| REQ-READ-005 | E04 | 유지·기술 | 활성 진입·Viewed·삭제/새 방문, Reads와 분리 |
| REQ-WRITE-001 | E05 | 유지 | 제목/본문·블록/인라인 서식·문서 구조/버전 |
| REQ-WRITE-002 | E05 | 유지 | Undo/Redo·작성기의 사진 경계 선택·Copy/Cut/Paste |
| REQ-WRITE-003 | E05 | 유지·연동 | 카메라/보관함/Unsplash·멘션·권한/취소·사진 출처 |
| REQ-WRITE-004 | E05 | 유지·기술 | 초안 자동 저장/재개·실패·미저장 변경 버리기 |
| REQ-WRITE-005 | E05 | 유지·기술 | 제목/본문·0~5 토픽·Publication·Public/Unlisted 검증 |
| REQ-WRITE-006 | E05 | 유지·기술 | 발행 결과의 내 글/프로필/읽기/통계 연결·중복/유실 |
| REQ-WRITE-007 | E05 | 유지·기술 | 발행 후 초안 봉인·늦은 저장·Unlisted 공개 탐색 제외 |
| REQ-LIST-001 | E06 | 유지 | 다중 Save to·Done/취소·별도 목록 생성 |
| REQ-LIST-002 | E06 | 유지 | 이름 정규화/중복·길이·기본 공개·기본 목록 제한 |
| REQ-LIST-003 | E06 | 유지·기술 | 메모/순서 확정·Close·충돌 |
| REQ-LIST-004 | E06 | 유지·기술 | 글 제거/Undo·메모/이웃 순서·캐시 분리 |
| REQ-LIST-005 | E06 | 유지·기술 | 공개 철회·타인 저장 제거·재공개 자동 복구 금지 |
| REQ-LIST-006 | E06/E07 | 유지 | 소유자/방문자 관리 권한·기본 목록 비공개 |
| REQ-SOC-001 | E07 | 유지 | 프로필 입력·사진/대명사 임시 확정·공개 조회 |
| REQ-SOC-002 | E07 | 유지 | 작가/Publication/토픽 팔로우·작가 이메일 조건 |
| REQ-SOC-003 | E07 | 유지 | 음소거/차단 효과, 기존 저장/관계 임의 삭제 없음 |
| REQ-SOC-004 | E07 | 유지·기술 | 글/목록 최대 50·내 기여/합계·Undo |
| REQ-SOC-005 | E07 | 유지·기술 | 댓글/답글·인용·본인 편집/삭제·부모 삭제 흔적 |
| REQ-SOC-006 | E07 | 유지·기술 | 소유자 숨김/해제·토론 종료 시 작성/편집 제한 |
| REQ-SOC-007 | E07 | 유지·기술 | 신고 4사유·본문 한도·Also block·자동 제재 없음 |
| REQ-SOC-008 | E07 | 유지 | 댓글 박수 토글·본인 반응 금지 |
| REQ-SOC-009 | E07 | 유지 | 본문/답글 펼치기·미수록 답글 생성 금지 |
| REQ-SHARE-001 | E08 | 유지·연동 | 대상별 공개 링크·URL 준비/외부 이동 |
| REQ-SHARE-002 | E02/E08 | 유지·기술 | 회원 전용 글의 작성자 본인 또는 Friend 자격 |
| REQ-SHARE-003 | E06/E08 | 유지·기술 | 비공개/삭제/철회·링크 접근 재검사 |
| REQ-SHARE-004 | E08 | 유지·연동 | 카드 저장과 텍스트/URL 공유·기기 권한/취소 |
| REQ-NOTI-001 | E09 | 유지·기술 | 이벤트 중복·접근 후 읽음·읽음 실패 별도 재시도 |
| REQ-NOTI-002 | E09 | 유지 | 17개 항목·즉시 제출/Done·필드별 실패 |
| REQ-NOTI-003 | E09 | 유지·기술/연동 | OS 권한·현재 계정/기기·수신 선호 분리 |
| REQ-NOTI-004 | E09 | 유지·기술 | 최근 10개 발행분·날짜 확정·빈도와 보존 분리 |
| REQ-MEDIA-001 | E10 | 유지·연동 | 재생 상태·속도/음성 Done·실제 음원 미연결 |
| REQ-MEDIA-002 | E10 | 유지·기술/연동 | 다운로드 부분 결과·취소·오래됨·자격 |
| REQ-MEDIA-003 | E10 | 유지·기술/연동 | 실제 영속 오프라인·권한/계정별 사본 |
| REQ-MEDIA-004 | E02/E10 | 유지·연동 | Friend 아이콘·임시 선택과 OS 적용 |
| REQ-SET-001 | E11 | 유지 | OS/앱/본문 테마·guest/계정·타인 하이라이트 |
| REQ-SET-002 | E11 | 유지 | 계정 표시/수신/차단/로그아웃·Facebook 제외 |
| REQ-SET-003 | E11 | 유지·연동 | 외부 주소·오류/복귀·출시 주소 전환은 후속 |
| REQ-SET-004 | E11 | 유지·연동 | OS 앱/알림 설정·기존 아이콘 화면, 탈퇴 아님 |
| REQ-STATS-001 | E11·공식 Stats | 공식 보완·기술 | 기존 조회 행동 유지, 공개 인정 정의 보완 |
| REQ-STATS-002 | E11·공식 Stats | 공식 보완·기술 | 일 단위 중복 의미·갱신 표시/수집 완료 구분 |
| REQ-WEB-001 | E12 | 유지 | 현재 6개 경로·더미 콘텐츠 |
| REQ-WEB-002 | E12 | 유지 | Kor/Eng·테마·브라우저 저장 |
| REQ-WEB-003 | E12 | 유지 | 문의 검증·mailto/복사, 서버 접수/삭제 성공 아님 |
| NFR-001 | E13 | 유지·기술 | 서버 권한·소유권·공개/멤버십 검사 |
| NFR-002 | E13 | 유지·기술/연동 | 영속성·계정 분리, 메모리 mock과 구분 |
| NFR-003 | E13 | 유지·기술 | 중복·응답 유실·역순·충돌·삭제 부활 방지 |
| NFR-004 | E13 | 유지 | 로딩/빈 상태/실패·취소/Close·재진입 |
| NFR-005 | E05/E08/E10 | 유지·기술 | 파일/구절 버전·임시 자원/확정 자원 수명 |
| NFR-006 | E13 | 유지·연동 | iOS/Android·접근성·기존 지원 경계 |
| NFR-007 | E13·공통 규칙 | 유지·기술 | 명령/거래 추적·비밀정보 비노출 |
| NFR-008 | E13·공통 규칙 | 유지·연동 | 실제 성능/복구 조건, 모의 지연은 SLA 아님 |
| NFR-009 | E13·공통 규칙 | 유지 | 문서·mock·기기·공급자 실행 증거 분리 |

<a id="handoff-20261205"></a>

### 미확인 범위와 2~5단계 인계

아래 ‘공개 자료로 확인 불가’는 이번에 확인한 로컬·공식 자료의 한계다. 모든 공개 문서에 해당 설명이 없음을 증명한 판정이 아니며, 후속 기술 검토에서 새 근거를 찾으면 같은 요구 ID에 연결한다.

| 구분 | 확인된 요구와 남은 범위 | 영향·다음 처리 |
| --- | --- | --- |
| 공개 자료로 확인 불가 — 측정 | 공개 인정 기준과 실제 수집 프로토콜은 다름. guest/자기 글/봇·비활성/재진입 시간·일 경계·Monthly/Lifetime 중복 키 대응·늦은/offline 입력의 내부 처리 미공개 | 2단계 REQ-STATS-001/002·READ-001·NFR-003와 T05에서 확정 의미/미확인/기술 구현을 분리. 공식 정의만으로 NS-U02 전체 해결이나 실측 수집 활성화 금지 |
| 서버 내부 기술 설계 — 집계 | 0/null·UTC 조회·독자 이력과 통계 분리는 확정. 중복 접수/인정, 원본과 집계, 재집계·완료 증거의 계약은 필요 | 수집 단절/미판정 입력을 포함한 완료 근거, 일 경계와 늦은 입력 검증을 후속 설계에서 구체화. `Updated daily`를 완료 증거/SLA로 쓰지 않음 |
| 공개 자료로 확인 불가 — 알림·추천 | 항목·수신 설정·Digest 최근 10개 조회와 공식 이메일 종류는 확인. 정확한 수신자 선정·tailored·추천 순위·편성 수/시각·채널 대응은 이번 확인 자료에 없음 | T05·NS-U01/NS-F12/17 유지. 알려진 기능을 다시 사용자 선택으로 돌리거나 이메일 설명을 인앱/Push 전체 계약으로 확장하지 않음 |
| 공개 자료로 확인 불가 — 보존 | 최근 10개 조회나 fixture 날짜는 발송/측정 원본 보존 기간이 아님. 공식 개인정보 안내의 계정 수명도 개별 로그 TTL과 다름. 삭제/접근 철회와 감사·재처리·재집계 근거 보관은 별도 | NFR-005/007·NS-U03/NS-F22 유지. 임의 TTL·무기한 보관·새 탈퇴 기능을 추가하지 않음. 기술 만료와 제품 자료 수명을 후속 설계에서 구분 |
| 공급자 확인·실제 연동 | 인증 콜백/메일, 상품 ID·앱 연간 가격·구독 변경 효력, 실제 음성 ID·비영어 지원, 파일 영속 오프라인 권한/처리, Push·공개 링크의 실제 결과 | 기존 T01/02/03/06/07·CA-P03·MM-U01/MM-P01 등의 잔여 유지. 이번 공식 도움말 확인은 우리 공급자 설정·거래·다운로드 성공을 입증하지 않음 |
| 실제 구현 후 검증 | 재시도·응답 유실·계정 전환·삭제/철회·오프라인 재실행·실제 0과 미수집·접근성·성능/복구 | 기존 수용 기준과 시나리오를 인계. 모의 테스트 기대값만으로 실행 완료 처리하지 않음 |

**다음은 2단계 전체 기능 명세 재검토**다. 아래 연결은 이번 변경의 영향 표시이며 2~5단계 본문/검토 상태는 수정하지 않았다.

| 단계·자료 | 재검토할 내용 |
| --- | --- |
| 2 — [기능 명세 SETTINGS_STATS](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002), [COMMON/T05](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#design-handoff), [체크리스트](FUNCTIONAL_SPEC_CHECKLIST.md) | REQ-STATS-001/002의 ‘전부 미정’ 해석을 R2와 대조. 전체 80개 명세의 입력·권한·성공/실패·취소·재진입을 다시 검토하며 통계 관련 기존 검토는 변경 영향을 반영해 다시 판정할 대상 |
| 3 — [데이터 관계](../AGENT/DESIGN/DATA_MODEL.md) | 측정 주장/인정 사실/집계·소유권·중복 범위·기간·수명 영향만 연결. 실제 컬럼/키 재설계는 이번 범위 아님 |
| 4 — [API 윤곽 통계](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md) | STA001~003의 조회/입력·중복·지연/미집계 의미와 R2 대조. 조회 자체를 측정으로 바꾸지 않음 |
| 5 — [영역5 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md), [ANALYTICS](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md), [DATABASE](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md), [검토 기록](DB_API_DETAIL_CHECKLIST.md#ns-review) | 기존 ‘공식 인정 정의는 비교만 하고 미채택’ 표현은 이번 최신 요구와 차이가 있으므로 후속 재검토 대상. NS-U02/F20/F21·ANA03/04·STA003 관련 인정/중복/완료·재집계·보존 연결을 다시 확인할 것. 다른 영역의 독립 잔여와 NS-F12/17/22를 완료 처리하지 않음 |

이 영향 기록으로 하위 설계가 자동 정합화된 것은 아니다. 기존 하위 문서의 ‘미채택’ 설명을 현재 요구사항보다 우선하는 근거로 사용하지 않으며, 그렇다고 전체 상세 설계 완료·DDL/OpenAPI 통합 승인으로 읽지도 않는다. 이번 대조에서는 추가 사용자 답변이 있어야만 진행할 수 있는 기준 충돌을 발견하지 못했다.

### 보완 후 별도 재검토와 검사

초기 대조·수정 뒤 같은 작업자가 별도 순회로 다시 확인했다. 다른 검토자나 실행 테스트를 수행한 것으로 기록하지 않는다.

| 재검토 방향·시나리오 | 판정 |
| --- | --- |
| FE/보관 흐름·C 행동 → 요구사항 | 전체 기능 묶음과 지원/미지원 경계를 다시 연결. 멤버십·작성자 Friend Link·Facebook 제외·기존 Web 유지. 새 기능 누락은 추가 발견 없음 |
| 요구사항 80개 → 근거 | 관찰 동작, FE 보완, 내부 기술/실제 연동 요구, 공식 공백 보완을 구분. 새 판정표의 WRITE-001~007 축약 설명을 원래 ID와 다시 맞춰 정정. 미공개 알고리즘·보존 기간을 요구로 만들지 않음 |
| 중복·응답 유실·취소·재진입 | 발행/구매의 동일 결과 확인, 저장 전 Cancel과 제출 후 Close, 알림 필드별 실패/읽음 재시도 유지. ‘중복 방지’ 요구를 외부 공급자의 정확히 1회 전달 보증으로 해석하지 않음 |
| 계정 전환·접근 철회·삭제 | A→B→A의 오래된 결과, 비공개 목록의 타인 저장/공유/알림/사본, 삭제 부모와 답글, 새 방문 이력과 삭제된 이력 구분. 기존 요구를 바꿀 모순 추가 발견 없음 |
| 늦은 측정·재집계·보존 | 공개 기준 보완이 측정 수집/완료/보존 해결을 뜻하지 않는지 역대조. UTC 조회 경계로 공식 중복 키 시간대까지 단정하지 않도록 한계 명시. 기존 0/null·Updated daily 유지 |
| 공식 자료 → 로컬 범위 | 현재 공식의 시간별 갱신·새 플랜/혜택·이메일 변경·초안 듣기를 로컬 요구에 자동 추가하지 않았는지 확인 |

최종 문서 검사 결과는 다음과 같다. 검사 스크립트·시작 해시·사본·원본 화면 확인용 축소본은 저장소 밖 임시 경로에만 두었다.

| 검사 | 결과 |
| --- | --- |
| 요구 ID·개별 판정 | 기능 71개·품질 9개, 판정 80행. 기존 ID 전부 보존·중복 정의/미정의 참조 없음 |
| 요구 본문 변경 | STATS-001/002 두 행 보완, 다른 78개 행 동일 |
| 범위 추적 | F01~F63·C01~C72 각각 한 번 연결, 연결 분석 63개 존재, FE 기능 디렉터리 27개 연결 |
| 로컬 링크·앵커 | 두 문서 링크 225개·앵커 참조 38개 검사, 오류 없음. 기존 명시적 앵커 19개 보존 |
| 형식 | Markdown 표 43개 열 수 일치, 깨진 문자 없음, `git diff --check` 통과 |
| 보존·변경 범위 | 시작 추적 파일 1,344개 중 두 대상 문서만 변경. 나머지 1,342개, 그중 FE·medium·Web 1,151개 SHA-256 동일. 2~5단계·비교 기준 JSON·기존 검토 기록 보존 |
| Git·실행 경계 | HEAD/인덱스 유지, 새 추적 제외 파일 없음. 제품/환경/DB/공급자 수정·앱/FE 테스트 실행·실제 연동·외부 문의/발송·DDL/OpenAPI 작성·커밋/push 없음 |

최종 순회에서 이번 확인 범위의 추가 요구 오류·누락은 발견하지 못했다. 위 미확인/기술/실제 연동 잔여는 그대로이며, 링크·해시 검사를 기능 실행 검증이나 전체 상세 설계 완료로 사용하지 않는다.

<a id="review-20261203"></a>

## 2026-12-03 재검토 — 현재 FE·보관 Medium 기준 보완

대조 HEAD: `1cae5a1`. 깨끗한 작업 트리에서 검토를 시작했다. 최초 문서 커밋 `e046844` 이후 FE·medium·AGENT·TODO에 추가 변경이 없음을 확인한 다음, 현재 코드의 실제 명령·상태·권한과 보관된 Medium 63개 흐름의 행동 기록을 다시 대조했다. 현재 제품 기능의 누락을 발견했다는 뜻이 아니라 **요구사항 문서에서 빠지거나 모호했던 정의**를 보완한 작업이다.

현재 [요구사항 정의서](../AGENT/DESIGN/REQUIREMENTS.md)는 **기능 71개·공통 품질 9개**다. 처음 작성한 67개 ID를 유지하고 기능 4개를 추가했다. 이후 같은 날 수행한 [추가 반복 검토](#iterative-review-20261203)에서도 ID 수는 유지하며 기존 요구의 세부 동작을 보완했다. 아래 각 회차의 검사 수치는 당시 기록으로 보존한다.

| 보완 항목 | 현재 코드·원본에 맞춘 내용 | 요구 |
| --- | --- | --- |
| 추천 숨김/Undo | Show less like this 확인·숨김·실패 재시도·복구. 저장·반응·읽기 기록 삭제와 구분 | REQ-DISC-005 추가 |
| 댓글 박수 | 계정별 켜기/끄기·본인 댓글 반응 금지. 글/목록의 최대 50회 박수와 구분 | REQ-SOC-008 추가 |
| 댓글/답글 펼치기 | 본문 Read more/Read less, Show/Hide replies, See more replies를 각각 정의 | REQ-SOC-009 추가 |
| More app controls | 기기 앱 설정·앱 알림 설정·앱 아이콘 설정의 실제 목적지 명시 | REQ-SET-004 추가 |
| 댓글 삭제·관리 | 삭제 부모의 기존 작성자 표시와 남은 답글 유지, 삭제된 부모에 새 답글 금지. 토론 종료는 작성과 편집을 모두 제한. 숨김/해제와 삭제를 구분 | REQ-SOC-005/006 보완 |
| 입력·관계 조건 | 가입/로그인 제공자 차이, 6자리 이메일 코드, 댓글 길이/공백, 팔로우 중인 작가만 이메일 구독 가능, 발행 0~5개 토픽과 기본 공개값 명시 | REQ-AUTH-001/002, REQ-SOC-002/005, REQ-WRITE-005 보완 |
| 목록 저장/취소 | Save to의 Done 전 선택과 목록 생성의 별도 확정, 제출 후 닫아도 계속되는 저장, 새 목록 기본 공개, 이름 정규화/중복 검사 명시 | REQ-LIST-001/002/003 보완 |
| 사진·초안 | 사진의 실제 선택 경로·메타데이터 보존과 별도 설명 편집 UI를 구분. 미저장 변경 버리기와 초안 전체 삭제를 구분 | REQ-WRITE-003/004 보완 |
| 공유 이미지 | 대상/구절 카드의 이미지 저장과 Share via의 링크·텍스트 공유를 구분. 현재 없는 이미지 파일 첨부 공유로 해석할 여지 제거 | REQ-SHARE-004 보완 |
| 읽기·알림·듣기·통계 | 활성 본문 진입의 기록 시점, 접근 확인 후 읽음 처리, 설정 항목/초기값/제출 시점, 듣기 옵션 취소, 통계 월/일 선택과 Refresh 명시 | REQ-READ-005, REQ-NOTI-001/002, REQ-MEDIA-001, REQ-STATS-001/002 보완 |
| 구현 범위 | 현재 없는 발행 글 수정/삭제·계정 이메일 변경·혜택 설명만 있는 실행 기능을 추가하지 않음. 회원 전용 표시만으로 새 paywall 화면·무료 열람 횟수를 만들지 않음 | REQ-MEM-012, REQ-SET-002 및 범위 경계 보완 |

각 보완의 소스 파일은 요구사항의 해당 절에 연결했다. 기존 멤버십·구독·결제·혜택 요구와 작성자 Friend Link 예외는 유지했다. 과거 원복된 무료화·운영자 전용 발행·댓글 작성자 익명화·새 문의 저장/탈퇴 정책을 되살리지 않았다. 실제 상품 ID·가격·인증 공급자 계약 등은 후속 연동 명세의 입력이며, 현재 사용자 행동을 다시 고르는 제품 정책 질문으로 두지 않는다.

### 재검토 검증

작업 전 AGENT·TODO·FE·medium·Web 추적 파일 1,285개의 SHA-256을 별도 임시 경로에 기록하고, 보완 후 두 문서에 대해 다음 검사를 실행했다.

| 검사 | 이번 재검토 결과 |
| --- | --- |
| 요구 ID | 기능 71개·품질 9개. 중복 정의·미정의 참조 0개. 기존 기능 ID 67개 유지 |
| 추적 범위 | Medium F01~F63 각각 한 번 연결, 실제 FE 기능 디렉터리 27개 연결 |
| 로컬 링크·앵커 | 링크 101개·앵커 참조 20개 검사, 오류 0개. 기존 명시적 앵커 16개 보존 |
| 형식 | 두 문서의 표 열 수 일치, 깨진 유니코드 문자 없음, `git diff --check` 통과 |
| 제품·원본 보존 | FE·medium·Web 추적 파일 1,151개 SHA-256 동일. 비교 기준 JSON 동일 |
| 변경 범위 | `AGENT/DESIGN/REQUIREMENTS.md`, `TODO/REQUIREMENTS_01_RESULT.md` 두 개만 변경 |

검사 스크립트·파일 목록·결과는 저장소 밖 임시 경로에 두었다. FE·medium·Web 코드 변경, 앱/에뮬레이터 실행, 실제 서버·결제·발송 검증, 커밋·push는 하지 않았다. 이번 결과는 문서의 누락·모호함 보완과 추적/보존 검사이며 실제 연동 완료 증거가 아니다. 다음 산출물은 그대로 기능 명세서다.

<a id="iterative-review-20261203"></a>

## 2026-12-03 추가 반복 검토 — 행동에서 요구사항으로 역대조

사용자가 추가 누락이 발견되지 않을 때까지 반복 검토하도록 요청했다. 시작 HEAD는 그대로 `1cae5a1`이며 앞선 요구사항/결과 문서 두 개의 미커밋 변경을 보존했다. 작업 시작 시 두 문서의 사본과 AGENT·TODO·FE·medium·Web 추적 파일 1,285개의 해시를 별도 임시 경로에 확보했다.

검토 기준은 **진입/행동, 입력 제한, 주체·권한, 임시 선택/확정 시점, 실패·취소·복귀, 원본 관찰과 FE 보완의 구분**이다. 보관 Medium 63개 ANALYSIS의 메뉴·행동 기록과 비교 기준의 C01~C72를 현재 FE의 화면·명령·source에 대조했다. 픽셀/폰트/배치 조정은 이번 검토 대상이 아니다.

| 검토 순회 | 결과 |
| --- | --- |
| FE 진입·메뉴·입력에서 요구사항으로 역대조 | 공통 탐색/Library/Profile, 온보딩 단계·확정 시점, 탐색/추천 필터, 구절 복사, 프로필 하위 편집, 목록 공개·삭제, 신고·표시·미디어의 세부 정의를 보완 |
| 보완본에서 소유권·취소·조회 분기로 재대조 | 박수 집계 시트, 본인 목록 저장 제한, 북마크 버튼의 즉시 토글/Save to 분기, 인용 제거와 기존 인용 편집의 차이, 통계의 날짜별 수치 경로를 추가 명시. Digest 빈도를 Push 발송 빈도로 단정하던 표현 수정 |
| 보완 후 전체 요구·원본 행동 연결 최종 대조 | 기능 71개·품질 9개와 63개 흐름·27개 FE 영역·72개 공통 행동의 연결을 확인. 이번 검토 기준에서 **추가 누락·해소되지 않은 동작 모호함 0건** |

### 최종 대조 범위와 보완 내용

| FE 영역 | 확인·보완한 사용자 행동 |
| --- | --- |
| `auth`, `onboarding` | 가입/로그인 제공자, 이메일 코드·약관 복귀, 세션 분리, 관심사 Next와 개별 Follow의 확정 시점, Enable/Skip·구매 없이 온보딩 완료 |
| `membership` | Member/Friend·월/연·거래 상태·작성자 Friend Link 예외·실행 혜택. 설명만 있는 혜택·실제 외부 거래 미연결 경계 유지 |
| `feed`, `search`, `topics`, `recommendations` | 하단/홈 탐색, 검색 지우기·닫기·종류 초기화, 발견/관련 토픽/큐레이션, 추천 4개 탭·대상 필터·더 보기, Your interests 즉시 반영 |
| `article`, `highlights`, `reading-history` | 본문 행동·기록/Viewed·삭제, 비로그인 구절 Copy, 하이라이트 목록 제거·원문 위치 이동, 본문 설명 수준과 저장 기본값 구분 |
| `editor` | 서식·링크 검증·기존 클립보드·사진 선택/삭제/경계 선택, 초안, 토픽 Save·Publication Select·미리보기, 발행 결과 불명 시 같은 요청 확인 |
| `bookmarks`, `public-lists` | Library 5개 탭, 즉시 북마크와 Save to 분기, 기본 목록 편집 제한, 공개 메모 노출, 본인 목록 중복 저장 방지, 순서/공개/삭제의 확정·취소·Undo 경계 |
| `profile`, `community` | 내/공개 프로필의 탭·Public/Unlisted·Drafts·소개·관계 목록, 대명사 Done→상위 Save, 사진 임시 선택, 작가 이메일 구독 조건 |
| `reactions`, `responses`, `moderation`, `likes` | 글/목록 박수 총수·내 기여와 댓글 토글 반응 구분, 미리보기·본문/답글 펼치기, 새 인용 제거·기존 인용 보존, 삭제 확인·토론 관리, 음소거/차단 효과·신고 4개 사유/2,000자. `likes`는 독립 활성 기능으로 추가하지 않음 |
| `sharing` | 공개 대상/구절·Friend Link 자격, 카드 미리보기/저장과 링크·텍스트 OS 공유, 외부 실행 결과·권한/취소의 구분 |
| `notifications`, `digest` | 홈 미읽음 표시·목적지 검사 후 읽음, 선호 항목/초기값/저장 방식, Digest/Email 빈도와 Push 스위치 구분, 날짜·복귀·앱 내부 설정 연결 |
| `listening`, `downloads`, `app-icon` | 미니/확장·탐색/속도/음성 확정, 큐/AirPlay 미지원, 다운로드 부분 결과·재시도/제거, 아이콘 임시 선택과 기기 적용/취소 |
| `settings`, `story-stats` | 본문 system의 앱 테마 상속·타인 하이라이트 표시와 개인 표시 구분, guest/계정 소유권, 계정/외부 메뉴, 통계 월/일자/정렬·Refresh·선택 즉시 적용 |

소스 파일 근거는 요구사항의 각 절에 추가했다. 새 [공통 행동 연결표](../AGENT/DESIGN/REQUIREMENTS.md#behavior-coverage)는 C01~C72를 기존 요구와 지원/미지원 경계로 연결한다. 현재 구현 동작을 구체화한 것이므로 기능 ID 71개·공통 품질 ID 9개는 그대로 유지했다. 과거 원복된 정책을 복원하거나 FE에 없는 새 관리 기능을 추가하지 않았다.

### 이번 반복 검토의 문서 검사

최종 보완본의 ID·원본 흐름·공통 행동·FE 영역·링크/앵커·표 형식·파일 보존 검사를 별도로 실행했다. 앞선 101개 링크 검사 수치와 구분한 이번 결과는 다음과 같다.

| 검사 | 이번 반복 검토 결과 |
| --- | --- |
| 요구 ID | 기능 71개·품질 9개, 직전 검토의 80개 ID 모두 보존. 중복 정의·미정의 참조 없음 |
| 원본 흐름 | F01~F63 각각 한 번 연결, 연결된 ANALYSIS 63개 존재 |
| 공통 행동 | C01~C72 각각 한 번 연결, 누락·알 수 없는 ID·중복 0개 |
| FE 영역 | 실제 기능 디렉터리 27개 모두 연결 |
| 로컬 링크·앵커 | 링크 153개·앵커 참조 23개 검사, 오류 0개. HEAD의 기존 명시적 앵커 16개 보존 |
| 형식·범위 | 표 열 수·문자 검사와 `git diff --check` 통과, 요구사항/결과 문서 두 개만 변경 |
| 제품·원본 보존 | FE·medium·Web 추적 파일 1,151개 SHA-256 동일, 비교 기준 JSON 동일 |

검사 스크립트·사본·목록·결과는 저장소 밖 임시 경로에만 두었다. 제품 코드 수정·앱/에뮬레이터 실행·실제 외부 연동 검증·커밋·push는 수행하지 않았다.

**판정 범위:** 이 결과의 0건은 이번에 대조한 현재 FE와 저장된 Medium 자료에서 요구사항 누락·모호함을 추가로 발견하지 못했다는 뜻이다. 미래 변경이나 모든 잠재 결함이 없다는 보장은 아니며 실제 앱·서버·결제 동작 검증과 구분한다. 실제 상품/공급자 설정·DB/API 계약은 기능/기술 명세의 후속 입력이다. 추가 사용자 정책 결정 없이 현재 기준으로 기능 명세서를 작성할 수 있다.

## 결과와 범위

이하 내용은 **2026-12-02 최초 작성 당시 결과**다. 현재 요구 수와 재검토 내용은 위 절을 따른다.

[요구사항 정의서](../AGENT/DESIGN/REQUIREMENTS.md)를 작성했다. 사용자 원복 후 깨끗한 작업 트리와 현재 FE·보관 Medium을 기준으로 시작했다. **멤버십·구독·결제 흐름·혜택·등급별 제한을 포함한 현재 기능 전체의 재현**이 기준이다. 무료화·AI 추가·새 문의/탈퇴 정책은 이번 요구에 적용하지 않았다.

| 산출물 | 내용 |
| --- | --- |
| 기능 요구 | 67개. 인증·멤버십·탐색·읽기·작성·목록·소통·공유·알림·미디어·설정·통계와 기존 Web 유지 |
| 공통 품질 요구 | 9개. 권한·영속성·중복/충돌·실패/복구·파일·플랫폼·추적·성능 검증·증거 구분 |
| 추적 | Medium F01~F63과 FE 27개 기능 디렉터리 연결. 기존 `likes`는 현재 박수 모델과 구분 |
| 멤버십 | 12개 요구와 Free/Member/Friend 혜택 표. 월/연 선택·실패 재시도·구매 완료·권한 반영·실제 거래 연동 |
| 진행 문서 | AGENT·TODO의 현재 기준·산출물 링크·7단계 상태와 다음 작업 정리 |

63개 흐름의 연결은 요구사항의 문서 추적 검사다. 모든 기능의 실제 서버 연동이나 전 화면 실행 검증을 완료했다는 뜻이 아니다. 기능 명세·DB/API 설계·실제 구현은 후속 작업이다.

## 근거와 구분

- 현재 코드·원본 분석·기존 인계 H01~H11을 사용했다. 특히 멤버십 타입·구매 상태 전이·모의 source·선택 화면·혜택 소비 지점·Friend Link 조건을 대조했다.
- 회원 전용 글의 Friend Link는 **작성자 본인 또는 Friend** 조건을 보존했다. 작성자 예외를 빠뜨리고 모든 사용자를 Friend만 가능으로 제한하지 않았다.
- 보관본의 월간 Member 6.98 SGD·Friend 19.98 SGD는 재현 표시값이다. 연간 가격·실제 지역 판매가·상품 ID를 만들어 내지 않았으며 공급자 연동 명세에서 확인하도록 연결했다.
- 복원·갱신·해지·만료·환불은 실제 구독 연동 요구로 기록했다. 해당 화면이 보관 원본에서 이미 검증되었다고 표시하지 않았다.
- 작가 수익화·Mastodon·커스텀 도메인·Publication 생성 등 혜택 설명과 현재 실행 가능한 기능을 구분했다. 본문의 회원 전용 표시와 미연결 paywall도 구분했다.
- 기존 Web의 여섯 페이지·Kor/Eng·푸터 테마·메일 전달/복사는 유지한다. 새 서버 문의 저장·계정 삭제 정책은 추가하지 않았다.
- 새 공식 사이트/Gummble 조사, 제품 테스트·에뮬레이터 실행은 하지 않았다. 기존 Android/iOS 검사·원본 차이·지원 경계를 보존했다.

## 검증

검증 대상은 새 요구사항·결과 문서와 이번에 변경한 AGENT·TODO Markdown이다. 작성 시작 시 AGENT·TODO·FE·medium·Web의 추적 파일 1,283개를 별도 임시 경로에서 기록하고 SHA-256 기준을 확보했다.

| 검사 | 결과 |
| --- | --- |
| 요구 식별자 | 기능 67개·품질 9개, 중복 정의·미정의 참조 0개 |
| 원본 흐름 연결 | 비교 기준 데이터의 F01~F63을 각각 한 번씩 연결, 누락·알 수 없는 ID 0개 |
| FE 기능 영역 | 실제 27개 기능 디렉터리 모두 연결 |
| 변경 문서의 로컬 링크 | 8,517개 검사, 파일/경로 오류 0개 |
| 링크의 Markdown 앵커 | 6,092개 검사, 누락 0개 |
| 기존 명시적 앵커 | 1,111개 보존, 변경 문서 내 중복 0개 |
| 새 문서 형식 | 요구사항·결과 문서 표의 열 수 일치, 깨진 유니코드 문자 없음 |
| 원본·제품 보존 | FE·medium·Web 추적 파일 1,151개의 SHA-256이 작업 전과 동일. 비교 기준 JSON도 동일 |
| 변경 범위·공백 | AGENT·TODO Markdown 15개만 변경, `git diff --check` 통과 |

검사는 임시 경로의 Node 스크립트로 실행했고 검사 스크립트·목록·결과 파일은 저장소에 추가하지 않았다. 앱 실행·외부 연동 검증은 이번 문서 검사에 포함되지 않는다.

## 다음 작업

현재는 **7단계 진행 중 — 요구사항 정의서 작성** 상태다. [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md#stage7-deliverables-20261127)에 따라 다음 산출물은 기능 명세서다. 요구 ID별 진입 조건·입력/검증·상태 전이·성공/오류/취소/재진입과 데이터 소유권을 명세하고, 이어서 DB/API 계약으로 연결한다.

기능을 다시 고르거나 무료 서비스용으로 FE를 먼저 고치는 단계가 아니다. 이번 변경은 AGENT·TODO 문서에 한정하며 커밋·push·배포·실제 결제는 실행하지 않았다.
