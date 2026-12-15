-- 승인된 R01 확장: 기존 거래·자격 원본을 유지하고 재조회 진행만 추가한다.
BEGIN;

ALTER TABLE app.subscription
  ADD COLUMN refresh_next_at timestamptz(3),
  ADD COLUMN refresh_attempts integer NOT NULL DEFAULT 0,
  ADD COLUMN refresh_first_failed_at timestamptz(3),
  ADD COLUMN refresh_error_code varchar(64),
  ADD CONSTRAINT subscription_refresh_attempts_ck CHECK (refresh_attempts >= 0);

CREATE TABLE app.apple_history_scan (
  id uuid PRIMARY KEY,
  app_identifier varchar(255) NOT NULL,
  environment varchar(16) NOT NULL,
  kind varchar(16) NOT NULL,
  subscription_id uuid,
  user_id uuid,
  window_start timestamptz(3),
  window_end timestamptz(3),
  completed_through timestamptz(3),
  cursor_ciphertext bytea,
  version bigint NOT NULL DEFAULT 1,
  lease_token uuid,
  lease_until timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  first_failed_at timestamptz(3),
  next_attempt_at timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT apple_history_scan_scope_uq UNIQUE NULLS NOT DISTINCT (app_identifier,environment,kind,subscription_id),
  CONSTRAINT apple_history_scan_subscription_fk FOREIGN KEY (subscription_id,user_id)
    REFERENCES app.subscription(id,user_id) ON DELETE NO ACTION,
  CONSTRAINT apple_history_scan_environment_ck CHECK (environment IN ('sandbox','production')),
  CONSTRAINT apple_history_scan_owner_ck CHECK (
    (kind='notifications' AND subscription_id IS NULL AND user_id IS NULL) OR
    (kind='transactions' AND subscription_id IS NOT NULL AND user_id IS NOT NULL)),
  CONSTRAINT apple_history_scan_window_ck CHECK (num_nonnulls(window_start,window_end) IN (0,2) AND (window_end IS NULL OR window_end > window_start)),
  CONSTRAINT apple_history_scan_lease_ck CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT apple_history_scan_cursor_ck CHECK (cursor_ciphertext IS NULL OR octet_length(cursor_ciphertext) BETWEEN 1 AND 16384),
  CONSTRAINT apple_history_scan_version_ck CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT apple_history_scan_attempts_ck CHECK (attempts >= 0),
  CONSTRAINT apple_history_scan_time_ck CHECK (updated_at >= created_at)
);
CREATE INDEX apple_history_scan_due_idx ON app.apple_history_scan(next_attempt_at,id)
  WHERE next_attempt_at IS NOT NULL;
COMMENT ON TABLE app.apple_history_scan IS 'Apple 통지 구간과 본인 거래 이력의 재시작 가능한 페이지 진행 원본';
COMMENT ON COLUMN app.subscription.refresh_next_at IS '구독별 다음 현재 상태 재조회 시각이며 정지는 null';
COMMENT ON COLUMN app.subscription.refresh_attempts IS '성공 관측 이후 호출 전 확정한 연속 재조회 시도 횟수';
COMMENT ON COLUMN app.subscription.refresh_first_failed_at IS '현재 연속 미확정 구간의 최초 실패 시각';
COMMENT ON COLUMN app.subscription.refresh_error_code IS '공급자 원문 없는 안전한 재조회 오류 분류';
COMMENT ON COLUMN app.apple_history_scan.id IS '이력 복구 작업 식별자';
COMMENT ON COLUMN app.apple_history_scan.app_identifier IS '서버 배포에서 허용한 Apple 앱 식별자';
COMMENT ON COLUMN app.apple_history_scan.environment IS '검증하는 Apple 환경';
COMMENT ON COLUMN app.apple_history_scan.kind IS '통지 또는 거래 이력 구분';
COMMENT ON COLUMN app.apple_history_scan.subscription_id IS '거래 이력의 기존 소유 구독';
COMMENT ON COLUMN app.apple_history_scan.user_id IS '거래 이력 구독의 검증된 소유자';
COMMENT ON COLUMN app.apple_history_scan.window_start IS '통지 페이지 전체가 공유하는 조회 시작';
COMMENT ON COLUMN app.apple_history_scan.window_end IS '통지 페이지 전체가 공유하는 조회 종료';
COMMENT ON COLUMN app.apple_history_scan.completed_through IS '마지막 완결 구간 또는 거래 페이지 완료 시각';
COMMENT ON COLUMN app.apple_history_scan.cursor_ciphertext IS '암호화한 통지 페이지 토큰 또는 거래 revision';
COMMENT ON COLUMN app.apple_history_scan.version IS '페이지 진행 변경 버전';
COMMENT ON COLUMN app.apple_history_scan.lease_token IS '현재 페이지 작업 소유 토큰';
COMMENT ON COLUMN app.apple_history_scan.lease_until IS '현재 페이지 임대 종료 시각';
COMMENT ON COLUMN app.apple_history_scan.attempts IS '성공 페이지 이후 호출 전 확정한 연속 시도 횟수';
COMMENT ON COLUMN app.apple_history_scan.first_failed_at IS '연속 미확정 구간의 최초 실패 시각';
COMMENT ON COLUMN app.apple_history_scan.next_attempt_at IS '다음 페이지 또는 주기 조회 시각';
COMMENT ON COLUMN app.apple_history_scan.last_error_code IS '비밀과 공급자 원문 없는 오류 코드';
COMMENT ON COLUMN app.apple_history_scan.created_at IS '최초 작업 생성 시각';
COMMENT ON COLUMN app.apple_history_scan.updated_at IS '마지막 진행 변경 시각';

COMMIT;
