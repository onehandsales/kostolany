# 공식 근거와 실제 연동의 경계

[영역 목차](../NOTIFICATIONS_STATS.md) · [발송 적용](DELIVERY.md). 확인일 **2026-12-04**. 공식 웹 문서를 읽은 결과이며 프로젝트 설정·접속·실제 전송·도착 검증이 아니다. 비밀값·로그인·공급자 문의 발송은 사용하지 않았다.

## 선택 수준과 대안

| 부분 | 이번 기술안 | 대안·판단 |
| --- | --- | --- |
| 모바일 push | Expo Push HTTP adapter | 기존 Expo FE와 호환되는 토큰/receipt 경로. 직접 APNs+FCM은 추가 전송·인증 운영 필요. Expo가 기기 도착/정확히1회 전달을 보장해서 고른 것은 아님 |
| 일반 email | Resend HTTP adapter | 제한된 멱등 창과 ID 조회로 응답 유실을 구분. SMTP 또는 다른 HTTP 공급자도 가능하지만 동등 복구 계약을 재검토해야 함. 가격·계약·실제 계정은 미확정 |
| 결과 수집 | Expo receipt·Resend ID polling | webhook은 초기 필수 아님. 현재 HTTP 후보에 운영 callback을 임의 추가하지 않음 |
| 인증/데이터 | 기존 Supabase Auth+PostgreSQL | 실제 Supabase 미연결. Auth 이메일 인증 메일은 계정 영역 책임이며 일반 활동 메일로 대체하지 않음 |

## 확인한 공식 계약

| 출처 | 확인 내용·적용 조건 | 보장하지 않는 부분·실제 확인 |
| --- | --- | --- |
| [Expo Push FAQ](https://docs.expo.dev/push-notifications/faq/) | 기반 전송은 best effort이며 중복/유실 가능. token은 설치·플랫폼 변경에 따라 수명이 달라짐 | 토큰을 사용자 ID·재설치 보안 증거로 신뢰하지 않음. 실제 교체/재설치 NS-E02 |
| [Expo sending notifications](https://docs.expo.dev/push-notifications/sending-notifications/) | ticket 접수와 receipt의 APNs/FCM 인계를 구분. receipt15분 후 확인 권고·24시간 후 정리. request100개/receipt조회1000개, project초당600개 한도와4KiB payload 적용 | ticket 유실의 동일 요청 재생 보장 없음. TTL 공급자 기본값을 제품 정책으로 채택하지 않음. adapter는 문서 한도와 실제 quota 중 낮은 값 적용 |
| [Expo SDK57 notifications](https://docs.expo.dev/versions/v57.0.0/sdk/notifications/) | 현 FE Expo57 계열에 맞는 문서 사용. native token/Expo token·권한·수신 handler 구분, Android remote는 development build 필요 | 최신 SDK58 문서를 근거로 업그레이드하지 않음. background challenge 전달 보장 없음; 실제 iOS/Android binary NS-E02 |
| [Expo의 다른 push 서비스 사용](https://docs.expo.dev/guides/using-push-notifications-services/) | Expo 클라이언트에서도 직접 FCM/APNs 경로를 구성할 수 있음 | 공급자를 바꾸면 token 형식·인증·결과·한도를 함께 바꿔야 함 |
| [Resend idempotency keys](https://resend.com/docs/dashboard/emails/idempotency-keys) | 같은 key/payload 재요청은24시간 창 안 기존 결과 재사용, key최대256자. 다른 payload 및 동시 처리 오류 분리 | 영구 멱등성 아님. 내부23시간 복구 창·불명 보류는 자체 기술 선택. 오래된 요청 새 key 발송 금지 |
| [Resend Retrieve Email](https://resend.com/docs/api-reference/emails/retrieve-email) | email ID로 조회하며 last_event를 제공 | ID를 잃은 요청의 무제한 역조회/복구 보장 없음. delivered는 사람이 읽었음을 뜻하지 않음 |
| [Resend email events](https://resend.com/docs/dashboard/emails/manage-emails) | delivered는 수신 메일 서버 수락, opened/clicked 등과 구분 | Views/Reads 원본으로 쓰지 않음. open 추적 활성화도 이번 범위 아님 |
| [Supabase sessions](https://supabase.com/docs/guides/auth/sessions) | JWT session_id와 Auth session 연결. sign-out은 대상 session 행 제거. 최대 수명/비활동 만료는 행 존재만으로 판단 불가 | account port가 실제 설정과 만료 의미를 검증해야 함. DB row 유무만으로 모든 활성 조건 충족이라고 선언하지 않음 |
| [Apple APNs 응답](https://developer.apple.com/documentation/usernotifications/handling-notification-responses-from-apns) | 전송 요청 결과/토큰 오류를 제공 | HTTP 성공이 기기 UI 표시 증거 아님. 지연 무효 응답을 최신 token에 적용하지 않음 |
| [FCM message lifespan](https://firebase.google.com/docs/cloud-messaging/customize-messages/setting-message-lifespan), [token 관리](https://firebase.google.com/docs/cloud-messaging/manage-tokens) | TTL·대기 메시지 동작과 무효 토큰 정리 | 문서 예시의 기간을 앱 보존 정책으로 채택하지 않음. collapse는 업무 idempotency 대체 아님 |

출처에서 확인한 범위를 넘어 정확히1회 전달·회수·영구 멱등성·무제한 원격 보관을 약속하지 않는다. 전송 내용/템플릿·발행 스케줄은 NS-U01, 측정 인정은 NS-U02, 개인 자료 수명은 NS-U03이다. 공급자 설정 부족은 NS-P01이며 Facebook P01과 무관하다.

<a id="verification-20261205"></a>

## 재확인과 보관 기준의 차이 — 2026-12-05

아래 네 공식 자료를 다시 열어 기술/비교 범위만 확인했다. 나머지 위 출처의 확인일은2026-12-04 기록을 유지한다. 공식 문서의 예제 실행·공급자 로그인·문의·설정 변경은 하지 않았다.

| 출처 | 이번 확인·적용 조건 |
| --- | --- |
| [Expo sending](https://docs.expo.dev/push-notifications/sending-notifications/) | ticket 접수와 APNs/FCM receipt를 구분하며 receipt 확인15분 권고/24시간 정리. 기기 도착/정확히1회/철회 회수 증거로 사용하지 않음. 기존 보수적 unknown 처리 유지 |
| [Resend idempotency](https://resend.com/docs/dashboard/emails/idempotency-keys) | 24시간·최대256자 및 같은 key/payload 확인. SMTP에도 공급자 전용 Resend-Idempotency-Key 헤더가 있으므로 SMTP 전체가 멱등성을 지원하지 않는다고 일반화하지 않음. 기존 HTTP adapter 선택 유지 |
| [Resend Retrieve](https://resend.com/docs/api-reference/emails/retrieve-email) | email ID로 조회 가능. 재POST 원문과 ID 기반 결과 조회의 수명을 분리하는 근거이며, ID 유실 복구나 무제한 조회 보존을 보장하지 않음 |
| [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats) | 현재 도움말의 View5초/Read30초·사용자/일 중복 제거·Monthly 시간별, Lifetime 첫 달 시간별/이후 일별 갱신 확인. **2026-12-05 최신 요구 재검토에 따라 5초/30초·공개 사용자/일 의미는 채택. 보관 F63의 Updated daily·UTC는 유지하며 공식 최신 갱신 주기로 자동 변경하지 않음. 실제 측정·중복 키·완료 계약은 미확인** |

현재 FE의17개 설정·최근10호·통계 표시 계약은 FE/보관 medium이 기준이다. 최신 Medium의 지표·기능·개인화 설명을 새 제품 요구로 넣지 않는다. 보관 분석이 인용한 이메일 문서 역시 앱의 실제 발송 알고리즘·보존 기간을 입증하지 않는다. 이 차이를 해소한다는 이유로 사용자에게 새로운 추천 정책 선택을 요구하지 않는다.

## 서비스5 전체 재검토의 공식 근거

**서비스5 전체 재검토 — 2026-12-05:** FE/보관 medium의 공백에 한해 아래 공식 공개 범위를 재확인했다. 공개 문서로 Medium의 내부 발송·통계·보존 테이블을 확인했다고 해석하지 않는다.

| 출처·플랫폼 | 확인된 범위 | 기존 기준과의 차이·미확인 범위 |
| --- | --- | --- |
| [Adjust email preferences](https://help.medium.com/hc/en-us/articles/115004745947-Adjust-email-preferences), Web/App, 문서 갱신2026-11-13 | Digest 개인화·선호/빈도 조정, 구독 작가의 이메일 발행글·저장 목록 새 글·사회적 반응/멘션 등의 알림 종류 | 현재 FE의17필드를 유지한다. 새로운 이메일 주소 수정·뉴스레터/Publication 기능을 추가하지 않는다. 사건별 최종 수신자·자기 알림·tailored 선택 알고리즘·정확한 편성/발송 시각은 확인되지 않아 NS-U01 유지 |
| [Medium Privacy Policy](https://help.medium.com/hc/en-us/articles/213481328-Medium-Privacy-Policy), Web/App, 유럽지역 추가 공개의 Data Retention; 표시 효력일2022-03-24·도움말 갱신2026-11-13 | 해당 절은 활성 계정 자료 보관과 계정 종료 후14일 내 삭제, 다른 개인정보의 목적/의무에 따른 보관을 안내 | 14일을 모든 지역·모든 NOT/ANA/SYS 원본의 TTL로 확대하지 않는다. 별도의 주소록 식별자30일도 이 서비스의 알림/측정 수명이 아니다. 받은 알림·발행 호·발송 receipt·인정 중복 근거·집계 checkpoint별 기간과 예외는 공개되지 않아 NS-U03 유지. 새 계정 삭제 API나 자동 purge를 추가하지 않음 |

5초/30초·사용자/일 의미는 [Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)를 같은 날 다시 확인했다. 기존 UTC·Updated daily와 공식 최신 시간별 갱신 차이는 위 표의 종전 판정을 유지한다. 실제 식별·시간 누적·일 경계·수집 완료 증거는 여전히 NS-U02다.

## 실제 환경에서 확인할 사항

- NS-P01: Expo project/발송 credential·APNs/FCM 설정·Resend 발신 도메인/권한/실제 quota·허용 발신자, 암호화 key 운용.
- NS-E01: 격리 PG의 unique·FK·RLS/role·lock 순서·outbox 원자성·EXPLAIN·통계 세대 publication. 이번 DDL 실행 없음.
- NS-E02: foreground/background·재설치·보안 저장 손실·계정 전환·토큰 교체·challenge 유실/중복·OS 권한 상태. FE 모의 성공으로 대체하지 않음.
- NS-E03: ticket/receipt·멱등24시간 경계·accepted와 도착 차이·provider 응답 유실·조회 중단·철회 경합. 실제 발송은 별도 작업.

기존 MM-P01·CA-P03·MM-U01은 이 출처 확인으로 해결되지 않는다. 결제/오프라인 잔여를 닫거나 외부 사진의 영속 보관을 허용하지 않는다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
