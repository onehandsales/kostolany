-- 030: 내부 복구 구조. 000 → 010 → 020 후 신규 격리 DB에서만 적용 검증한다.

-- 기존 DB 업그레이드용 migration이 아니며 기능·수집·공급자를 활성화하지 않는다.

BEGIN;

CREATE TABLE app.measurement_author_state (
  author_id uuid NOT NULL,
  last_intake_sequence bigint NOT NULL DEFAULT 0,
  last_fact_sequence bigint NOT NULL DEFAULT 0,
  last_report_generation bigint NOT NULL DEFAULT 0,
  admission_closed_before date,
  closure_policy_version varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_ana_06_pk PRIMARY KEY (author_id),
  CONSTRAINT db_ana_06_seq CHECK (last_intake_sequence BETWEEN 0 AND 9007199254740991 AND last_fact_sequence BETWEEN 0 AND 9007199254740991 AND last_report_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_06_closure CHECK (num_nonnulls(admission_closed_before,closure_policy_version) IN (0,2)),
  CONSTRAINT db_ana_06_time CHECK (updated_at >= created_at)
);

COMMENT ON TABLE app.measurement_author_state IS 'analytics 소유 영속 순번·접수 종료 경계. 개인 독자 식별자를 추가 저장하지 않는다.';

COMMENT ON COLUMN app.measurement_author_state.author_id IS '통계 작성자 PK이며 AppUser를 참조한다.';

COMMENT ON COLUMN app.measurement_author_state.last_intake_sequence IS '마지막 접수 순번으로 자료 정리 후에도 감소하거나 재사용하지 않는다.';

COMMENT ON COLUMN app.measurement_author_state.last_fact_sequence IS '마지막 인정 순번으로 원본 최대값을 다시 계산하지 않는다.';

COMMENT ON COLUMN app.measurement_author_state.last_report_generation IS '마지막 보고서 세대로 캐시 정리 후에도 감소하지 않는다.';

COMMENT ON COLUMN app.measurement_author_state.admission_closed_before IS '승인된 폐기 절차가 신규 접수를 영구 종료한 UTC 날짜 경계다.';

COMMENT ON COLUMN app.measurement_author_state.closure_policy_version IS '종료 경계의 목적별 보존 근거 버전이며 숫자 기본값은 없다.';

COMMENT ON COLUMN app.measurement_author_state.created_at IS '상태 생성 시각이다.';

COMMENT ON COLUMN app.measurement_author_state.updated_at IS '잠금 아래 마지막 변경 시각이다.';

ALTER TABLE app.measurement_author_state ADD CONSTRAINT db_ana_06_fk_1 FOREIGN KEY (author_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;

CREATE TABLE app.measurement_intake_cut (
  coverage_id uuid NOT NULL,
  author_id uuid NOT NULL,
  intake_watermark bigint NOT NULL,
  covered_from timestamptz(3),
  covered_until timestamptz(3),
  collector_version varchar(64),
  collector_evidence_hash bytea,
  pending_count bigint NOT NULL,
  quarantined_count bigint NOT NULL,
  gap_count bigint,
  sealed_at timestamptz(3),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_ana_07_pk PRIMARY KEY (coverage_id),
  CONSTRAINT db_ana_07_seq CHECK (intake_watermark BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_07_counts CHECK (pending_count BETWEEN 0 AND 9007199254740991 AND quarantined_count BETWEEN 0 AND 9007199254740991 AND gap_count BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_07_proof CHECK (num_nonnulls(covered_from,covered_until,collector_version,collector_evidence_hash) IN (0,4)),
  CONSTRAINT db_ana_07_hash CHECK (octet_length(collector_evidence_hash) = 32),
  CONSTRAINT db_ana_07_time CHECK (covered_from <= covered_until AND sealed_at >= created_at),
  CONSTRAINT db_ana_07_seal CHECK (sealed_at IS NULL OR (pending_count=0 AND quarantined_count=0 AND gap_count IS NOT NULL AND gap_count=0 AND covered_from IS NOT NULL AND covered_until IS NOT NULL AND collector_version IS NOT NULL AND collector_evidence_hash IS NOT NULL))
);

COMMENT ON TABLE app.measurement_intake_cut IS 'analytics 소유 보고서별 접수 범위·미판정·수집 단절 근거. 인정 사실 watermark와 별개다.';

COMMENT ON COLUMN app.measurement_intake_cut.coverage_id IS 'ANA02 보고서 세대 PK이며 하나의 고정 입력 범위를 가진다.';

COMMENT ON COLUMN app.measurement_intake_cut.author_id IS '해당 보고서 소유자이며 복합 FK로 소유를 결속한다.';

COMMENT ON COLUMN app.measurement_intake_cut.intake_watermark IS '보고서 생성 시 잠금 아래 고정한 접수 순번 상한이다.';

COMMENT ON COLUMN app.measurement_intake_cut.covered_from IS '검증한 수집 범위 시작이며 알 수 없으면 NULL이다.';

COMMENT ON COLUMN app.measurement_intake_cut.covered_until IS '검증한 수집 범위 끝이며 보고서 기준 시각 이하이다.';

COMMENT ON COLUMN app.measurement_intake_cut.collector_version IS '실제 수집 adapter와 운영 관측 계약의 불변 버전이다.';

COMMENT ON COLUMN app.measurement_intake_cut.collector_evidence_hash IS '내부 관측 근거 묶음의 SHA-256이며 그 자체로 완전성을 증명하지 않는다.';

COMMENT ON COLUMN app.measurement_intake_cut.pending_count IS '고정 범위의 아직 미판정 입력 수다.';

COMMENT ON COLUMN app.measurement_intake_cut.quarantined_count IS '고정 범위의 격리되어 미해결인 입력 수다.';

COMMENT ON COLUMN app.measurement_intake_cut.gap_count IS '확인된 수집 단절 구간 수이며 감시 미구성은 NULL이다.';

COMMENT ON COLUMN app.measurement_intake_cut.sealed_at IS '입력 판정과 수집 근거를 검증하여 고정한 시각이다.';

COMMENT ON COLUMN app.measurement_intake_cut.created_at IS '입력 범위 생성 시각이다.';

ALTER TABLE app.measurement_intake_cut ADD CONSTRAINT db_ana_07_fk_1 FOREIGN KEY (coverage_id,author_id) REFERENCES app.aggregation_coverage (id,user_id) ON UPDATE NO ACTION ON DELETE CASCADE;

ALTER TABLE app.measurement_intake_cut ADD CONSTRAINT db_ana_07_fk_2 FOREIGN KEY (author_id) REFERENCES app.measurement_author_state (author_id) ON UPDATE NO ACTION ON DELETE RESTRICT;

CREATE INDEX ix_ana_07_author_cut ON app.measurement_intake_cut (author_id,intake_watermark);

CREATE TABLE app.audio_segment (
  resource_id uuid NOT NULL,
  resource_generation bigint NOT NULL,
  ordinal integer NOT NULL,
  start_utf16 bigint NOT NULL,
  end_utf16 bigint NOT NULL,
  input_hash bytea NOT NULL,
  state varchar(8) NOT NULL DEFAULT 'pending',
  provider_task_id varchar(255),
  output_locator varchar(1024) NOT NULL,
  sha256 bytea,
  duration_ms bigint,
  byte_length bigint,
  attempts integer NOT NULL DEFAULT 0,
  lease_token uuid,
  lease_until timestamptz(3),
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_aud_03_pk PRIMARY KEY (resource_id,resource_generation,ordinal),
  CONSTRAINT db_aud_03_loc UNIQUE (output_locator),
  CONSTRAINT db_aud_03_range CHECK (resource_generation BETWEEN 1 AND 9007199254740991 AND ordinal>=0 AND start_utf16>=0 AND end_utf16>start_utf16 AND end_utf16<=9007199254740991),
  CONSTRAINT db_aud_03_hash CHECK (octet_length(input_hash)=32 AND octet_length(sha256)=32),
  CONSTRAINT db_aud_03_state CHECK (state IN ('pending','sending','ready','failed','unknown')),
  CONSTRAINT db_aud_03_ready CHECK (state<>'ready' OR (num_nonnulls(sha256,duration_ms,byte_length)=3 AND duration_ms>0 AND byte_length>0)),
  CONSTRAINT db_aud_03_size CHECK (duration_ms BETWEEN 1 AND 9007199254740991 AND byte_length BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_03_lease CHECK (attempts>=0 AND num_nonnulls(lease_token,lease_until) IN (0,2) AND (state<>'sending' OR lease_token IS NOT NULL))
);

COMMENT ON TABLE app.audio_segment IS 'media 소유 전체 본문 분할 계획과 조각별 불명 결과. 재생 속도·위치는 저장하지 않는다.';

COMMENT ON COLUMN app.audio_segment.resource_id IS '소속 음원 AUD02 FK다.';

COMMENT ON COLUMN app.audio_segment.resource_generation IS '음원 합성 객체의 고정 세대다.';

COMMENT ON COLUMN app.audio_segment.ordinal IS '분할 순번으로 0부터 연속한다.';

COMMENT ON COLUMN app.audio_segment.start_utf16 IS '추출한 합성 입력의 시작 UTF-16 위치다.';

COMMENT ON COLUMN app.audio_segment.end_utf16 IS '합성 입력의 끝 제외 UTF-16 위치다.';

COMMENT ON COLUMN app.audio_segment.input_hash IS '해당 조각과 binding 및 분할 버전을 결속한 SHA-256이다.';

COMMENT ON COLUMN app.audio_segment.state IS 'pending/sending/ready/failed/unknown 상태다.';

COMMENT ON COLUMN app.audio_segment.provider_task_id IS '공급자에게 확인한 이 조각의 작업 식별자다.';

COMMENT ON COLUMN app.audio_segment.output_locator IS '이 세대와 순번에 예약된 private 결과 경로다.';

COMMENT ON COLUMN app.audio_segment.sha256 IS '검사 완료한 조각 음원의 SHA-256이다.';

COMMENT ON COLUMN app.audio_segment.duration_ms IS '검사 완료한 조각의 실제 길이다.';

COMMENT ON COLUMN app.audio_segment.byte_length IS '검사 완료한 조각 바이트 수다.';

COMMENT ON COLUMN app.audio_segment.attempts IS '이 조각의 외부 호출 시도 횟수다.';

COMMENT ON COLUMN app.audio_segment.lease_token IS '외부 작업 결과 확정의 fencing 토큰이다.';

COMMENT ON COLUMN app.audio_segment.lease_until IS '조각 작업 lease 만료 시각이다.';

COMMENT ON COLUMN app.audio_segment.updated_at IS '같은 세대 결과의 마지막 변경 시각이다.';

ALTER TABLE app.audio_segment ADD CONSTRAINT db_aud_03_fk_1 FOREIGN KEY (resource_id) REFERENCES app.audio_resource (id) ON UPDATE NO ACTION ON DELETE RESTRICT;

CREATE INDEX ix_aud_03_pending ON app.audio_segment (state,lease_until) WHERE state IN ('pending','sending','unknown');

ALTER TABLE app.measurement_receipt ADD CONSTRAINT db_ana_03_intake_fk FOREIGN KEY (author_id) REFERENCES app.measurement_author_state (author_id) ON UPDATE NO ACTION ON DELETE RESTRICT;

CREATE INDEX ix_ana_03_unresolved ON app.measurement_receipt (author_id,intake_sequence) WHERE state IN ('pending','quarantined');

REVOKE ALL ON app.measurement_author_state, app.measurement_intake_cut, app.audio_segment FROM PUBLIC;

COMMIT;
