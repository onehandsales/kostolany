-- PostgreSQL 17 / UTF8. 검증 전 설계 산출물. README의 적용 경계와 미실행 제한을 먼저 읽는다.
-- Supabase 관리 객체는 생성/변경하지 않는다. 모든 UUID는 애플리케이션이 v4로 발급한다.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

-- DB-ANA-03 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:277
CREATE TABLE app.measurement_receipt (
  event_id uuid NOT NULL,
  reader_scope_hash bytea NOT NULL,
  visit_id uuid,
  visit_sequence bigint,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  payload_hash bytea NOT NULL,
  policy_version varchar(64) NOT NULL,
  observed_at timestamptz(3) NOT NULL,
  received_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  evidence jsonb,
  state varchar(11) NOT NULL DEFAULT 'pending',
  result_code varchar(64),
  author_id uuid NOT NULL,
  intake_sequence bigint NOT NULL,
  CONSTRAINT db_ana_03_1 CHECK (octet_length(reader_scope_hash) = 32),
  CONSTRAINT db_ana_03_2 CHECK (visit_sequence BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ana_03_3 CHECK (octet_length(payload_hash) = 32),
  CONSTRAINT db_ana_03_4 PRIMARY KEY (event_id),
  CONSTRAINT db_ana_03_5 CHECK (state IN ('pending','accepted','rejected','quarantined')),
  CONSTRAINT db_ana_03_6 CHECK (num_nonnulls(visit_id,visit_sequence,evidence) IN (0,3)),
  CONSTRAINT db_ana_03_7 CHECK (state NOT IN ('pending','quarantined') OR evidence IS NOT NULL),
  CONSTRAINT db_ana_03_8 CHECK (app.json_object_keys_valid(evidence, ARRAY['visibleMillis','foreground','bodyPresented']::text[], ARRAY['visibleMillis','foreground','bodyPresented']::text[], 2048)),
  CONSTRAINT db_ana_03_9 CHECK (evidence IS NULL OR (app.json_safe_integer(evidence->'visibleMillis') AND (evidence->>'visibleMillis')::numeric<=86400000 AND jsonb_typeof(evidence->'foreground')='boolean' AND jsonb_typeof(evidence->'bodyPresented')='boolean')),
  CONSTRAINT db_ana_03_10 CHECK (state<>'pending' OR result_code IS NULL),
  CONSTRAINT db_ana_03_11 UNIQUE (author_id,intake_sequence),
  CONSTRAINT db_ana_03_12 CHECK (intake_sequence BETWEEN 1 AND 9007199254740991)
);
COMMENT ON TABLE app.measurement_receipt IS 'DB-ANA-03 analytics 보조. STATS001/002·READ001, STA003. NS-U02/03 전에는 실측 수집을 활성화하지 않는다.';
COMMENT ON COLUMN app.measurement_receipt.event_id IS '클라이언트가 고정한 측정 입력 PK다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.reader_scope_hash IS '확인한 로그인/guest 측정 범위를 나타내는 HMAC32byte다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.visit_id IS '접수한 방문 식별자로 신규 접수 시 필수이며 승인된 측정 근거 정리 후 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.measurement_receipt.visit_sequence IS '방문 내 관찰 순번으로 신규 접수 시1 이상 안전정수이며 근거 정리 후 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.measurement_receipt.story_id IS '현재 접근을 검증한 Story FK다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.revision_id IS '관찰한 불변 본문 revision FK다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.payload_hash IS '같은 입력 재전송을 판정하는 SHA-256이다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.policy_version IS '판단 당시의 불변 인정 정책 버전이다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.observed_at IS '검증 범위 안의 관찰 시각이며 서버 접수 시각과 구별한다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.received_at IS '서버가 입력을 접수한 시각이다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.evidence IS '허용한 최소 관찰 근거이며 처리/보존 정책에 따라 제거한다. NULL 허용.';
COMMENT ON COLUMN app.measurement_receipt.state IS 'pending/accepted/rejected/quarantined 인정 처리 상태다. 필수 값.';
COMMENT ON COLUMN app.measurement_receipt.result_code IS '확정 판단 코드이며 pending이면 NULL이다. NULL 허용.';

-- DB-ANA-04 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:303
CREATE TABLE app.recognized_measurement (
  id uuid NOT NULL,
  author_id uuid NOT NULL,
  author_sequence bigint NOT NULL,
  source_event_id uuid NOT NULL,
  story_id uuid NOT NULL,
  utc_date date NOT NULL,
  metric varchar(4) NOT NULL,
  recognition_key bytea NOT NULL,
  policy_version varchar(64) NOT NULL,
  accepted_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_ana_04_1 CHECK (author_sequence BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ana_04_2 CHECK (octet_length(recognition_key) = 32),
  CONSTRAINT db_ana_04_3 PRIMARY KEY (id),
  CONSTRAINT db_ana_04_4 UNIQUE (author_id,author_sequence),
  CONSTRAINT db_ana_04_5 UNIQUE (policy_version,metric,recognition_key),
  CONSTRAINT db_ana_04_6 CHECK (metric IN ('view','read'))
);
COMMENT ON TABLE app.recognized_measurement IS 'DB-ANA-04 analytics 최소 인정 원본. STATS001/002, STA003·INT05. 모든 클릭/원시 시간 샘플의 영구 로그가 아니다.';
COMMENT ON COLUMN app.recognized_measurement.id IS '인정 사실 PK다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.author_id IS '인정 당시 글 소유 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.author_sequence IS '작성자 잠금 아래 발급한 확정 순번이며1 이상이다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.source_event_id IS '최초 인정 입력 ANA03 FK다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.story_id IS '인정된 Story FK다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.utc_date IS '인정 정책으로 결정한 UTC 집계 날짜다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.metric IS 'view/read 중 한 지표다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.recognition_key IS '정책이 정한 중복 인정 범위의 HMAC32byte다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.policy_version IS '인정 기준 버전이다. 필수 값.';
COMMENT ON COLUMN app.recognized_measurement.accepted_at IS '인정 사실이 확정된 서버 시각이다. 필수 값.';
ALTER TABLE app.measurement_receipt ADD CONSTRAINT db_ana_03_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.measurement_receipt ADD CONSTRAINT db_ana_03_fk_2 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ana_03_ix_1 ON app.measurement_receipt (state,received_at,event_id) WHERE state='pending';
CREATE INDEX db_ana_03_ix_2 ON app.measurement_receipt (story_id,observed_at);
ALTER TABLE app.recognized_measurement ADD CONSTRAINT db_ana_04_fk_1 FOREIGN KEY (author_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.recognized_measurement ADD CONSTRAINT db_ana_04_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.recognized_measurement ADD CONSTRAINT db_ana_04_fk_3 FOREIGN KEY (source_event_id) REFERENCES app.measurement_receipt (event_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ana_04_ix_1 ON app.recognized_measurement (author_id,policy_version,utc_date,story_id,metric);
REVOKE ALL ON ALL TABLES IN SCHEMA app FROM PUBLIC;
COMMENT ON COLUMN app.measurement_receipt.author_id IS '접수 당시 글 소유자이며 입력 순번 발급 범위다.';
COMMENT ON COLUMN app.measurement_receipt.intake_sequence IS '작성자 잠금 아래 영속 상태에서 발급한 접수 순번이다.';

COMMIT;
