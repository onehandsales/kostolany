-- PostgreSQL 17 / UTF8. 검증 전 설계 산출물. README의 적용 경계와 미실행 제한을 먼저 읽는다.
-- Supabase 관리 객체는 생성/변경하지 않는다. 모든 UUID는 애플리케이션이 v4로 발급한다.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

-- DB-ACC-01 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:214
CREATE TABLE app.app_user (
  id uuid NOT NULL,
  auth_subject uuid NOT NULL,
  account_kind varchar(8) NOT NULL DEFAULT 'new',
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_acc_01_1 PRIMARY KEY (id),
  CONSTRAINT db_acc_01_2 UNIQUE (auth_subject),
  CONSTRAINT db_acc_01_3 CHECK (account_kind IN ('new','existing'))
);
COMMENT ON TABLE app.app_user IS 'DB-ACC-01 소유: account. REQ-AUTH-001~006, REQ-SET-002 및 모든 개인 API의 행위자. 생성 ACC-002, 조회 ACC-001 및 본인 접근 매핑. Auth users와 다른 UUID를 PK로 쓴다.';
COMMENT ON COLUMN app.app_user.id IS '업무 데이터가 참조하는 앱 사용자 식별자다. 필수 값.';
COMMENT ON COLUMN app.app_user.auth_subject IS '검증된 단일 Supabase 프로젝트 Auth 사용자 ID다. 필수 값.';
COMMENT ON COLUMN app.app_user.account_kind IS 'new는 신규 온보딩 대상이고 existing은 검증된 기존 이관 계정이다. 필수 값.';
COMMENT ON COLUMN app.app_user.created_at IS '앱 사용자 초기화가 확정된 UTC 시각이다. 필수 값.';

-- DB-ACC-02 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:233
CREATE TABLE app.profile (
  user_id uuid NOT NULL,
  name varchar(50) NOT NULL,
  bio varchar(160) NOT NULL DEFAULT '',
  pronouns text[] NOT NULL DEFAULT '{}',
  photo_asset_id uuid,
  public_metadata jsonb NOT NULL DEFAULT '{}',
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_acc_02_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_acc_02_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_acc_02_3 PRIMARY KEY (user_id),
  CONSTRAINT db_acc_02_4 CHECK (char_length(name) BETWEEN 1 AND 50),
  CONSTRAINT db_acc_02_5 CHECK (name = normalize(name, NFC) AND name = btrim(name) AND name !~ '[[:cntrl:]]'),
  CONSTRAINT db_acc_02_6 CHECK (bio = normalize(bio, NFC) AND bio !~ E'[\x01-\x08\x0B\x0C\x0E-\x1F\x7F]'),
  CONSTRAINT db_acc_02_7 CHECK (app.text_array_valid(pronouns,4,8,true) AND pronouns <@ ARRAY['he','her','him','it','she','them','they','xe','xem','xer','ze','zem','zim']::text[]),
  CONSTRAINT db_acc_02_8 CHECK (app.profile_metadata_valid(public_metadata)),
  CONSTRAINT db_acc_02_9 CHECK (public_metadata='{}'::jsonb OR app.profile_metadata_valid(public_metadata))
);
COMMENT ON TABLE app.profile IS 'DB-ACC-02 소유: account. REQ-SOC-001/SET-002, ACC-002/003/004; 공개 DIS-009 등에는 허용 projection만 제공한다.';
COMMENT ON COLUMN app.profile.user_id IS '프로필 소유 AppUser 식별자이며 기본키다. 필수 값.';
COMMENT ON COLUMN app.profile.name IS 'NFC와 공백 정리 후 1~50 코드 포인트인 표시 이름이다. 필수 값.';
COMMENT ON COLUMN app.profile.bio IS 'NFC와 줄바꿈 정리 후 최대 160 코드 포인트인 짧은 소개다. 필수 값.';
COMMENT ON COLUMN app.profile.pronouns IS '허용 사전에서 선택한 중복 없는 최대 4개 대명사의 순서 있는 목록이다. 필수 값.';
COMMENT ON COLUMN app.profile.photo_asset_id IS '확정 사진의 Asset ID이며 null은 사진 없음을 뜻한다. NULL 허용.';
COMMENT ON COLUMN app.profile.public_metadata IS '편집 API가 수정하지 않는 기존 공개 작가 소개 메타데이터다. 필수 값.';
COMMENT ON COLUMN app.profile.version IS '프로필 최종 Save 및 허용 메타 변경의 단조 저장 버전이다. 필수 값.';
COMMENT ON COLUMN app.profile.created_at IS '프로필이 최초 확정된 UTC 시각이다. 필수 값.';
COMMENT ON COLUMN app.profile.updated_at IS '마지막 승인된 프로필 변경의 UTC 시각이다. 필수 값.';

-- DB-ACC-03 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:263
CREATE TABLE app.onboarding_progress (
  user_id uuid NOT NULL,
  step varchar(16) NOT NULL,
  show_welcome boolean NOT NULL,
  show_membership boolean NOT NULL,
  notification_choice varchar(8),
  version bigint NOT NULL DEFAULT 1,
  started_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at timestamptz(3),
  CONSTRAINT db_acc_03_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_acc_03_2 PRIMARY KEY (user_id),
  CONSTRAINT db_acc_03_3 CHECK (step IN ('welcome','interests','following','notifications','membership','complete')),
  CONSTRAINT db_acc_03_4 CHECK (notification_choice IN ('enabled','denied','skipped')),
  CONSTRAINT db_acc_03_5 CHECK ((step='complete') = (completed_at IS NOT NULL)),
  CONSTRAINT db_acc_03_6 CHECK ((show_welcome OR step <> 'welcome') AND (show_membership OR step <> 'membership')),
  CONSTRAINT db_acc_03_7 CHECK (step NOT IN ('membership','complete') OR notification_choice IS NOT NULL),
  CONSTRAINT db_acc_03_8 CHECK (updated_at >= started_at AND completed_at BETWEEN started_at AND updated_at)
);
COMMENT ON TABLE app.onboarding_progress IS 'DB-ACC-03 소유: account. REQ-AUTH-005/006, ACC-001/005/006. accountKind는 app_user에서 읽고 이 표에 중복 저장하지 않는다. bootstrap은 진행행을 생성하지 않는다. 미저장 new 계정은 version0·started=false·welcome(또는 표시 정책의 interests) 가상값, 첫 ACC-006에서 행을 생성한다. existing은 eligible=false 가상값으로 읽고 새 진행을 만들지 않는다.';
COMMENT ON COLUMN app.onboarding_progress.user_id IS '진행을 소유한 신규 AppUser 식별자다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.step IS '마지막으로 확정된 welcome/interests/following/notifications/membership/complete 단계다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.show_welcome IS '시작 시 적용한 환영 단계 표시 조건이다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.show_membership IS '시작 시 적용한 멤버십 안내 단계 표시 조건이다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.notification_choice IS 'enabled/denied/skipped 선택이며 null은 아직 선택하지 않음을 뜻한다. NULL 허용.';
COMMENT ON COLUMN app.onboarding_progress.version IS '진행 명령이 확정될 때 증가하는 저장 버전이다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.started_at IS '첫 명시적 진행 저장이 확정된 UTC 시각이다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.updated_at IS '최근 단계 명령이 확정된 UTC 시각이다. 필수 값.';
COMMENT ON COLUMN app.onboarding_progress.completed_at IS '완료 전이는 UTC 시각을 남기며 미완료이면 null이다. NULL 허용.';

-- DB-ACC-04 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:285
CREATE TABLE app.display_preference (
  user_id uuid NOT NULL,
  app_theme varchar(6) NOT NULL DEFAULT 'system',
  reader_theme varchar(6) NOT NULL DEFAULT 'system',
  font_scale smallint NOT NULL DEFAULT 100,
  font_family varchar(7) NOT NULL DEFAULT 'default',
  show_highlights boolean NOT NULL DEFAULT true,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_acc_04_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_acc_04_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_acc_04_3 PRIMARY KEY (user_id),
  CONSTRAINT db_acc_04_4 CHECK (app_theme IN ('system','light','dark')),
  CONSTRAINT db_acc_04_5 CHECK (reader_theme IN ('system','light','dark')),
  CONSTRAINT db_acc_04_6 CHECK (font_family IN ('default','serif','sans')),
  CONSTRAINT db_acc_04_7 CHECK (font_scale BETWEEN 80 AND 200 AND font_scale % 20 = 0)
);
COMMENT ON TABLE app.display_preference IS 'DB-ACC-04 소유: account. REQ-SET-001, ACC-009/010. 행이 없으면 아래 기본값과 version0을 반환하며 GET에서 INSERT하지 않는다.';
COMMENT ON COLUMN app.display_preference.user_id IS '표시 설정을 소유한 AppUser 식별자다. 필수 값.';
COMMENT ON COLUMN app.display_preference.app_theme IS '앱 테마를 system/light/dark 중 선택한 값이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.reader_theme IS '본문 테마를 system/light/dark 중 선택한 값이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.font_scale IS '본문 글자 크기의 백분율이며 80~200에서 20 간격이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.font_family IS '본문 서체를 default/serif/sans 중 선택한 값이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.show_highlights IS '보관 본문의 타인 강조 표시 여부이며 개인 Highlight 삭제 여부가 아니다. 필수 값.';
COMMENT ON COLUMN app.display_preference.version IS '다섯 표시 필드 전체 snapshot의 저장 버전이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.created_at IS '최초 표시 설정 저장의 UTC 시각이다. 필수 값.';
COMMENT ON COLUMN app.display_preference.updated_at IS '마지막 전체값 저장의 UTC 시각이다. 필수 값.';

-- DB-ACC-05 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:305
CREATE TABLE app.reading_preference (
  user_id uuid NOT NULL,
  default_level varchar(10) NOT NULL DEFAULT 'adult',
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_acc_05_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_acc_05_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_acc_05_3 PRIMARY KEY (user_id),
  CONSTRAINT db_acc_05_4 CHECK (default_level IN ('elementary','middle','high','adult'))
);
COMMENT ON TABLE app.reading_preference IS 'DB-ACC-05 소유: account. REQ-READ-002, ACC-007/008. 행 없음은 adult/version0 가상값이다.';
COMMENT ON COLUMN app.reading_preference.user_id IS '기본 설명 수준을 소유한 AppUser 식별자다. 필수 값.';
COMMENT ON COLUMN app.reading_preference.default_level IS 'elementary/middle/high/adult 중 다음 본문 진입의 기본 수준이다. 필수 값.';
COMMENT ON COLUMN app.reading_preference.version IS '기본 수준 저장에만 사용하는 단조 버전이다. 필수 값.';
COMMENT ON COLUMN app.reading_preference.created_at IS '최초 기본 수준 저장의 UTC 시각이다. 필수 값.';
COMMENT ON COLUMN app.reading_preference.updated_at IS '마지막 기본 수준 저장의 UTC 시각이다. 필수 값.';

-- DB-ANA-01 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:232
CREATE TABLE app.story_day_aggregate (
  coverage_id uuid NOT NULL,
  story_id uuid NOT NULL,
  utc_date date NOT NULL,
  views bigint,
  reads bigint,
  complete boolean NOT NULL DEFAULT false,
  CONSTRAINT db_ana_01_1 CHECK (views BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_01_2 CHECK (reads BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_01_3 PRIMARY KEY (coverage_id,story_id,utc_date),
  CONSTRAINT db_ana_01_4 CHECK ((complete AND views IS NOT NULL AND reads IS NOT NULL) OR (NOT complete AND views IS NULL AND reads IS NULL))
);
COMMENT ON TABLE app.story_day_aggregate IS 'DB-ANA-01 analytics 집계. STATS001/002, STA001/002·INT05. 세대별 불변 값을 만들어 페이지 도중 수치가 바뀌지 않게 한다.';
COMMENT ON COLUMN app.story_day_aggregate.coverage_id IS '집계 세대 ANA02 FK이며 복합 PK 첫 열이다. 필수 값.';
COMMENT ON COLUMN app.story_day_aggregate.story_id IS '소유 글 Story FK이며 복합 PK 둘째 열이다. 필수 값.';
COMMENT ON COLUMN app.story_day_aggregate.utc_date IS '집계 대상 UTC 날짜이며 복합 PK 셋째 열이다. 필수 값.';
COMMENT ON COLUMN app.story_day_aggregate.views IS '인정 조회 수이며 미집계면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.story_day_aggregate.reads IS '인정 읽기 수이며 미집계면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.story_day_aggregate.complete IS '해당 글/날짜가 세대 watermark까지 전부 계산됐는지 표시한다. 필수 값.';

-- DB-ANA-02 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:249
CREATE TABLE app.aggregation_coverage (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  generation bigint NOT NULL,
  state varchar(8) NOT NULL DEFAULT 'building',
  policy_version varchar(64) NOT NULL,
  as_of timestamptz(3) NOT NULL,
  start_date date NOT NULL,
  end_date_exclusive date NOT NULL,
  source_watermark bigint NOT NULL,
  story_set_hash bytea NOT NULL,
  story_count integer NOT NULL,
  expected_cell_count bigint NOT NULL,
  complete_cell_count bigint NOT NULL DEFAULT 0,
  published_at timestamptz(3),
  expires_at timestamptz(3),
  CONSTRAINT db_ana_02_1 CHECK (generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ana_02_2 CHECK (source_watermark BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_02_3 CHECK (octet_length(story_set_hash) = 32),
  CONSTRAINT db_ana_02_4 CHECK (story_count >= 0),
  CONSTRAINT db_ana_02_5 CHECK (expected_cell_count BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_02_6 CHECK (complete_cell_count BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_ana_02_7 PRIMARY KEY (id),
  CONSTRAINT db_ana_02_8 UNIQUE (user_id,generation),
  CONSTRAINT db_ana_02_9 CHECK (state IN ('building','ready','failed')),
  CONSTRAINT db_ana_02_10 CHECK (start_date<end_date_exclusive AND complete_cell_count<=expected_cell_count),
  CONSTRAINT db_ana_02_11 CHECK ((state='ready')=(published_at IS NOT NULL)),
  CONSTRAINT db_ana_02_12 UNIQUE (id,user_id)
);
COMMENT ON TABLE app.aggregation_coverage IS 'DB-ANA-02 analytics 집계 완료 근거. STATS001/002, STA001/002·INT05. 이전의 scope/date 후보를 **작성자 전체 보고서 세대**로 구체화한다.';
COMMENT ON COLUMN app.aggregation_coverage.id IS '집계 snapshot PK다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.user_id IS '통계 소유 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.generation IS '작성자별 증가 집계 세대다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.state IS 'building/ready/failed 세대 상태다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.policy_version IS '인정/집계 규칙의 불변 버전이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.as_of IS '이 보고서의 계산 기준 시각이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.start_date IS '대상 전체 기간의 UTC 시작 날짜다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.end_date_exclusive IS '대상 기간의 UTC 끝 제외 날짜다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.source_watermark IS '포함한 인정 사실의 작성자별 확정 순번 상한이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.story_set_hash IS '대상 글 ID/author ID/불변 revision ID/발행 시각/공개 범위 집합의 SHA-256이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.story_count IS '대상 글 수로0 이상이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.expected_cell_count IS '발행일부터 보고서 끝까지 계산해야 할 글/날짜 셀 수다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.complete_cell_count IS '실제 완료를 검증한 셀 수다. 필수 값.';
COMMENT ON COLUMN app.aggregation_coverage.published_at IS 'ready로 원자 공개한 시각이며 미공개이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.aggregation_coverage.expires_at IS '대체된 세대의 페이지 유예 종료 시각이며 최신 세대는 NULL이다. NULL 허용.';

-- DB-ANA-05 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:326
CREATE TABLE app.aggregation_story (
  coverage_id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  title text NOT NULL,
  published_at timestamptz(3) NOT NULL,
  unlisted boolean NOT NULL,
  CONSTRAINT db_ana_05_1 PRIMARY KEY (coverage_id,story_id),
  CONSTRAINT db_ana_05_2 CHECK (app.utf16_length(title) BETWEEN 1 AND 10000),
  CONSTRAINT db_ana_05_3 CHECK (length(btrim(title))>0)
);
COMMENT ON TABLE app.aggregation_story IS 'DB-ANA-05 analytics 파생 조회 구조. STATS001/002, STA001/002. 원본 Story와 다른 업무 원본을 만들지 않고 보고서 세대가 포함한 글·정렬 정보를 고정한다. ANA02의 hash만으로는 다음 transaction에서 같은 글 집합을 복원할 수 없어 별도 행이 필요하다.';
COMMENT ON COLUMN app.aggregation_story.coverage_id IS '보고서 ANA02 FK이며 복합 PK 첫 열이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_story.story_id IS 'Story FK이며 복합 PK 둘째 열이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_story.revision_id IS '당시 title을 읽은 불변 StoryRevision FK다. 필수 값.';
COMMENT ON COLUMN app.aggregation_story.title IS '해당 세대의 글 제목이며 nonblank·10,000 UTF-16 이하의 콘텐츠 원문 한도를 따른다. 필수 값.';
COMMENT ON COLUMN app.aggregation_story.published_at IS '해당 세대의 최초 발행 시각이다. 필수 값.';
COMMENT ON COLUMN app.aggregation_story.unlisted IS '해당 세대의 공개 범위 표시다. 필수 값.';

-- DB-AST-01 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:301
CREATE TABLE app.asset (
  id uuid NOT NULL,
  uploader_id uuid NOT NULL,
  purpose varchar(16) NOT NULL,
  origin varchar(16) NOT NULL,
  state varchar(16) NOT NULL DEFAULT 'preparing',
  version bigint NOT NULL DEFAULT 1,
  storage_bucket text,
  storage_key text,
  provider_asset_id text,
  provider_metadata jsonb,
  mime_type varchar(64),
  byte_size bigint,
  width integer,
  height integer,
  sha256 bytea,
  description text NOT NULL DEFAULT '',
  credit text NOT NULL DEFAULT '',
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ready_at timestamptz(3),
  delete_token uuid,
  delete_lease_until timestamptz(3),
  delete_next_attempt_at timestamptz(3),
  delete_attempts integer NOT NULL DEFAULT 0,
  delete_error_code varchar(64),
  deleted_at timestamptz(3),
  CONSTRAINT db_ast_01_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ast_01_2 CHECK (byte_size BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ast_01_3 CHECK (octet_length(sha256) = 32),
  CONSTRAINT db_ast_01_4 CHECK (delete_attempts >= 0),
  CONSTRAINT db_ast_01_5 CHECK (updated_at >= created_at),
  CONSTRAINT db_ast_01_6 PRIMARY KEY (id),
  CONSTRAINT db_ast_01_7 UNIQUE (id,uploader_id,purpose),
  CONSTRAINT db_ast_01_8 CHECK (purpose IN ('editor','profile')),
  CONSTRAINT db_ast_01_9 CHECK (origin IN ('camera','library','unsplash')),
  CONSTRAINT db_ast_01_10 CHECK (state IN ('preparing','ready','failed','deleting','deleted')),
  CONSTRAINT db_ast_01_11 CHECK (num_nonnulls(storage_bucket,storage_key) IN (0,2)),
  CONSTRAINT db_ast_01_12 CHECK ((origin='unsplash' AND purpose='editor' AND provider_asset_id IS NOT NULL AND storage_key IS NULL) OR (origin IN ('camera','library') AND provider_asset_id IS NULL AND provider_metadata IS NULL)),
  CONSTRAINT db_ast_01_13 CHECK ((state='deleted')=(deleted_at IS NOT NULL)),
  CONSTRAINT db_ast_01_14 CHECK (state NOT IN ('ready','deleting','deleted') OR ready_at IS NOT NULL),
  CONSTRAINT db_ast_01_15 CHECK (state<>'deleting' OR (delete_token IS NOT NULL AND delete_lease_until IS NOT NULL)),
  CONSTRAINT db_ast_01_16 CHECK (origin='unsplash' OR (byte_size BETWEEN 1 AND 6291456 AND width BETWEEN 1 AND 8192 AND height BETWEEN 1 AND 8192 AND width::bigint*height<=16000000)),
  CONSTRAINT db_ast_01_17 CHECK (state NOT IN ('ready','deleting','deleted') OR ((origin='unsplash' AND provider_metadata IS NOT NULL AND width IS NOT NULL AND height IS NOT NULL AND width>0 AND height>0) OR (origin<>'unsplash' AND num_nonnulls(storage_bucket,storage_key,mime_type,byte_size,width,height,sha256)=7))),
  CONSTRAINT db_ast_01_18 CHECK (char_length(description) BETWEEN 0 AND 4096),
  CONSTRAINT db_ast_01_19 CHECK (char_length(credit) BETWEEN 0 AND 512),
  CONSTRAINT db_ast_01_20 CHECK (app.json_object_keys_valid(provider_metadata, ARRAY['imageUrl','photographerName','photographerUrl','providerName','providerUrl']::text[], ARRAY[]::text[], 16384))
);
COMMENT ON TABLE app.asset IS 'DB-AST-01 사진의 소유자·불변 파일 신원·검증 상태·정리 진행이다. REQ-WRITE-002~004/006·READ-001·SOC-001·MEDIA-003·NFR-005; AST-002~007·ACC-004·CNT-005/006.';
COMMENT ON COLUMN app.asset.id IS '파일과 업로드/선택한 AppUser 의 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset.uploader_id IS '파일과 업로드/선택한 AppUser 의 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset.purpose IS 'editor/profile 이다. 필수 값.';
COMMENT ON COLUMN app.asset.origin IS 'camera/library/unsplash 이다. 필수 값.';
COMMENT ON COLUMN app.asset.state IS 'preparing/ready/failed/deleting/deleted 다. 필수 값.';
COMMENT ON COLUMN app.asset.version IS '상태/metadata 확정버전이다. ready 본문은 불변이다. 필수 값.';
COMMENT ON COLUMN app.asset.storage_bucket IS '검증 완료 final 객체 위치이며 각 128/1024ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset.storage_key IS '검증 완료 final 객체 위치이며 각 128/1024ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset.provider_asset_id IS 'Unsplash 원본 ID 이며 128ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset.provider_metadata IS 'imageURL/사진가명/프로필 URL/UnsplashURL/출처 설명 검증값이다. NULL 허용.';
COMMENT ON COLUMN app.asset.mime_type IS 'localready 이면검증된 image/jpeg/png/webp 다. 외부 표현 포맷이 미정이면 null 이다. NULL 허용.';
COMMENT ON COLUMN app.asset.byte_size IS 'finalbytes 크기이며 localready 에서 1..6291456 이다. 외부 미측정은 null 이다. NULL 허용.';
COMMENT ON COLUMN app.asset.width IS '검증 치수이며 ready 에서 양수다. local 은 8192/16MP 한도다. NULL 허용.';
COMMENT ON COLUMN app.asset.height IS '검증 치수이며 ready 에서 양수다. local 은 8192/16MP 한도다. NULL 허용.';
COMMENT ON COLUMN app.asset.sha256 IS 'localfinalbytes 의 32bytehash 다. 외부 미측정은 null 이다. NULL 허용.';
COMMENT ON COLUMN app.asset.description IS '대체 설명이며 4096codepoint 이하다. 필수 값.';
COMMENT ON COLUMN app.asset.credit IS '표시 출처이며 512codepoint 이하다. 외부링크는 provider_metadata 다. 필수 값.';
COMMENT ON COLUMN app.asset.created_at IS '생성·상태 변경 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset.updated_at IS '생성·상태 변경 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset.ready_at IS '검증 완료 시각이며 ready/deleting/deleted 에서 기존 값을 보존한다. NULL 허용.';
COMMENT ON COLUMN app.asset.delete_token IS '현재 정리 실행자의 결과 반영 토큰이다. NULL 허용.';
COMMENT ON COLUMN app.asset.delete_lease_until IS '삭제 확보 만료·재시도 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset.delete_next_attempt_at IS '삭제 확보 만료·재시도 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset.delete_attempts IS '외부 삭제 시도 수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.asset.delete_error_code IS '민감 원문 없는 마지막 정리 오류다. NULL 허용.';
COMMENT ON COLUMN app.asset.deleted_at IS '외부 삭제 확인 시각이다. NULL 허용.';

-- DB-AST-02 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:335
CREATE TABLE app.asset_preparation (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  asset_id uuid NOT NULL,
  operation_id uuid NOT NULL,
  recovery_asset_id uuid,
  request_fingerprint bytea NOT NULL,
  purpose varchar(16) NOT NULL,
  state varchar(24) NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  staging_bucket text,
  staging_key text,
  upload_not_after timestamptz(3),
  declared_mime varchar(64),
  declared_size bigint,
  declared_width integer,
  declared_height integer,
  declared_sha256 bytea,
  transform_version smallint,
  reserved_final_bucket text,
  reserved_final_key text,
  reserved_final_sha256 bytea,
  confirmation_operation_id uuid,
  confirmation_fingerprint bytea,
  provider_selection jsonb,
  provider_event_state varchar(16) NOT NULL DEFAULT 'not_required',
  provider_event_token uuid,
  provider_event_started_at timestamptz(3),
  provider_event_completed_at timestamptz(3),
  provider_event_attempts integer NOT NULL DEFAULT 0,
  provider_event_first_failed_at timestamptz(3),
  provider_event_next_attempt_at timestamptz(3),
  provider_event_error_code varchar(64),
  provider_event_closed_at timestamptz(3),
  provider_selection_purged_at timestamptz(3),
  protection_state varchar(16) NOT NULL DEFAULT 'active',
  deadline_at timestamptz(3) NOT NULL,
  protection_expires_at timestamptz(3) NOT NULL,
  lease_token uuid,
  lease_until timestamptz(3),
  next_attempt_at timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at timestamptz(3),
  CONSTRAINT db_ast_02_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_ast_02_2 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ast_02_3 CHECK (declared_size BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ast_02_4 CHECK (octet_length(declared_sha256) = 32),
  CONSTRAINT db_ast_02_5 CHECK (octet_length(reserved_final_sha256) = 32),
  CONSTRAINT db_ast_02_6 CHECK (octet_length(confirmation_fingerprint) = 32),
  CONSTRAINT db_ast_02_7 CHECK (attempts >= 0),
  CONSTRAINT db_ast_02_8 CHECK (updated_at >= created_at),
  CONSTRAINT db_ast_02_9 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_ast_02_10 PRIMARY KEY (id),
  CONSTRAINT db_ast_02_11 UNIQUE (actor_id,operation_id),
  CONSTRAINT db_ast_02_12 UNIQUE (asset_id),
  CONSTRAINT db_ast_02_13 CHECK (recovery_asset_id<>asset_id),
  CONSTRAINT db_ast_02_14 CHECK (purpose IN ('editor','profile')),
  CONSTRAINT db_ast_02_15 CHECK (state IN ('awaiting_upload','verifying','ready','failed')),
  CONSTRAINT db_ast_02_16 CHECK (protection_state IN ('active','transferred','released','expired')),
  CONSTRAINT db_ast_02_17 CHECK (provider_event_state IN ('not_required','pending','sending','sent','unknown','blocked')),
  CONSTRAINT db_ast_02_18 CHECK (num_nonnulls(staging_bucket,staging_key) IN (0,2)),
  CONSTRAINT db_ast_02_19 CHECK (num_nonnulls(reserved_final_bucket,reserved_final_key,reserved_final_sha256) IN (0,3)),
  CONSTRAINT db_ast_02_20 CHECK (num_nonnulls(confirmation_operation_id,confirmation_fingerprint,declared_sha256) IN (0,3)),
  CONSTRAINT db_ast_02_21 CHECK (provider_event_attempts BETWEEN 0 AND 5),
  CONSTRAINT db_ast_02_22 CHECK (transform_version=1),
  CONSTRAINT db_ast_02_23 CHECK (declared_size BETWEEN 1 AND 6291456 AND declared_width BETWEEN 1 AND 8192 AND declared_height BETWEEN 1 AND 8192 AND declared_width::bigint*declared_height<=16000000),
  CONSTRAINT db_ast_02_24 CHECK ((state IN ('ready','failed'))=(completed_at IS NOT NULL)),
  CONSTRAINT db_ast_02_25 CHECK (deadline_at=created_at+interval '24 hours' AND protection_expires_at>=created_at),
  CONSTRAINT db_ast_02_26 CHECK (provider_event_state <> 'pending' OR (provider_event_next_attempt_at IS NOT NULL AND provider_event_attempts<5 AND provider_event_closed_at IS NULL AND provider_selection_purged_at IS NULL)),
  CONSTRAINT db_ast_02_27 CHECK (provider_event_state <> 'sending' OR (provider_event_token IS NOT NULL AND provider_event_started_at IS NOT NULL AND provider_event_attempts BETWEEN 1 AND 5 AND provider_event_next_attempt_at IS NULL)),
  CONSTRAINT db_ast_02_28 CHECK (provider_event_state <> 'sent' OR provider_event_completed_at IS NOT NULL),
  CONSTRAINT db_ast_02_29 CHECK (provider_event_state NOT IN ('unknown','blocked') OR (provider_event_completed_at IS NULL AND provider_event_first_failed_at IS NOT NULL)),
  CONSTRAINT db_ast_02_30 CHECK (provider_event_closed_at IS NULL OR (provider_event_state IN ('unknown','blocked') AND provider_event_closed_at>=provider_event_first_failed_at+interval '30 days')),
  CONSTRAINT db_ast_02_31 CHECK (provider_selection_purged_at IS NULL OR (provider_selection IS NULL AND provider_event_token IS NULL AND provider_event_next_attempt_at IS NULL)),
  CONSTRAINT db_ast_02_32 CHECK (provider_selection IS NULL OR (jsonb_typeof(provider_selection)='object' AND octet_length(provider_selection::text)<=16384)),
  CONSTRAINT db_ast_02_33 CHECK (provider_event_started_at>=created_at),
  CONSTRAINT db_ast_02_34 CHECK (provider_event_completed_at>=created_at),
  CONSTRAINT db_ast_02_35 CHECK (provider_event_first_failed_at>=created_at),
  CONSTRAINT db_ast_02_36 CHECK (provider_event_closed_at>=created_at),
  CONSTRAINT db_ast_02_37 CHECK (provider_selection_purged_at>=created_at),
  CONSTRAINT db_ast_02_38 CHECK (provider_event_completed_at>=provider_event_first_failed_at),
  CONSTRAINT db_ast_02_39 CHECK (provider_event_state<>'not_required' OR (num_nonnulls(provider_event_token,provider_event_started_at,provider_event_completed_at,provider_event_first_failed_at,provider_event_next_attempt_at,provider_event_closed_at,provider_selection,provider_selection_purged_at)=0 AND provider_event_attempts=0)),
  CONSTRAINT db_ast_02_40 CHECK (provider_event_state<>'not_required' OR (num_nonnulls(declared_mime,declared_size,declared_width,declared_height,staging_bucket,staging_key,transform_version)=7 AND transform_version=1)),
  CONSTRAINT db_ast_02_41 CHECK (provider_event_state='not_required' OR (num_nonnulls(declared_mime,declared_size,declared_width,declared_height,declared_sha256,confirmation_operation_id,confirmation_fingerprint,reserved_final_bucket,reserved_final_key,reserved_final_sha256,transform_version,recovery_asset_id)=0 AND (provider_selection_purged_at IS NOT NULL OR provider_selection IS NOT NULL)))
);
COMMENT ON TABLE app.asset_preparation IS 'DB-AST-02 선택·업로드·확인의 명령, 외부 준비·부분 실패 복구 근거다. REQ-WRITE-003·SOC-001·NFR-003/005; AST-002/003/007.';
COMMENT ON COLUMN app.asset_preparation.id IS '준비/소유자/미리 예약한 asset 이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.actor_id IS '준비/소유자/미리 예약한 asset 이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.asset_id IS '준비/소유자/미리 예약한 asset 이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.operation_id IS '준비 시작 명령 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.recovery_asset_id IS '동일 bytes 복구의 이전 local asset. 같은 actor/purpose/origin의 검증 이력이 있는 자산만 허용한다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.request_fingerprint IS '준비 시작 고정 입력 32bytehash 다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.purpose IS 'asset 과 같은 editor/profile 이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.state IS 'awaiting_upload/verifying/ready/failed 다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.version IS '준비 상태 관찰 버전이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.staging_bucket IS 'local 전송 전용 위치이며 128/1024ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.staging_key IS 'local 전송 전용 위치이며 128/1024ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.upload_not_after IS '발급된 업로드 권한이 유효할 수 있는 최종 보호 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.declared_mime IS 'local 입력 MIME 이며 ready 의 신뢰 근거가 아니다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.declared_size IS 'local 입력 bytes 상한 검사용 크기다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.declared_width IS 'local 입력 치수이며 서버 decode 로 재검증한다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.declared_height IS 'local 입력 치수이며 서버 decode 로 재검증한다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.declared_sha256 IS 'confirmation 에서 고정한 업로드 bytes hash 다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.transform_version IS 'local 검증/변환 규칙 버전이며 현재1이다. recovery_asset_id가 있으면 검증된 최종 bytes 보존 분기이며 재압축하지 않는다. 외부 사진은 null이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.reserved_final_bucket IS '외부 final 쓰기 전에 예약하는 위치이며 128/1024 ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.reserved_final_key IS '외부 final 쓰기 전에 예약하는 위치이며 128/1024 ASCII 이하다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.reserved_final_sha256 IS '예약된 최종 바이트의 32byte hash 다. 세 예약 필드는 함께 null/nonnull 이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.confirmation_operation_id IS '최초 완료 확인 명령 ID 다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.confirmation_fingerprint IS '확인 입력/대상 결속 32bytehash 다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_selection IS '검증한 UnsplashID/download_location/attribution 의 16KiB 이하 준비 자료다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_state IS 'not_required/pending/sending/sent/unknown/blocked 이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.provider_event_token IS '사용 기록 호출의 claim 식별자다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_started_at IS 'event 시작·HTTP200 확인 시각이다. unknown 운영 종결은 completed_at을 채우지 않는다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_completed_at IS 'event 시작·HTTP200 확인 시각이다. unknown 운영 종결은 completed_at을 채우지 않는다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_attempts IS 'event worker의 총 호출 시도 횟수이며 0..5다. 수동 재큐잉도 초기화하지 않는다. 준비 attempts와 별개다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.provider_event_first_failed_at IS '최초 미전송 실패/unknown/blocked 시각. 재시도에도 바뀌지 않는 운영 종결 기준이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_next_attempt_at IS '미전송 재시도 또는429 후 허용 최초 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_error_code IS '전송 오류의 안전한 분류다. URL/응답 원문을 저장하지 않는다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_event_closed_at IS 'unknown/blocked를 확인 불가로 운영 종결한 시각이다. 성공 시각이 아니다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.provider_selection_purged_at IS 'event 자료를 정리한 시각이며 상태/명령 표식은 보존한다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.protection_state IS 'active/transferred/released/expired 다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.deadline_at IS '생성+24시간의 준비 마감이며 처음 확정한 값을 유지한다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.protection_expires_at IS '진행 중 deadline_at, ready 전이 시 ready 시각+7일이다. 보호 이전/종결 후에도 마지막 기한을 보존한다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.lease_token IS '현재준비 worker 의 결과 반영 권한이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.lease_until IS 'worker 확보 만료와 재시도 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.next_attempt_at IS 'worker 확보 만료와 재시도 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.attempts IS '준비 외부 단계 시도 수다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.error_code IS '검증실패/일시장애/stalled 의 안전한 코드다. NULL 허용.';
COMMENT ON COLUMN app.asset_preparation.created_at IS '시작·마지막 상태 변경 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.updated_at IS '시작·마지막 상태 변경 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset_preparation.completed_at IS 'ready/failed 종결 시각이다. NULL 허용.';

-- DB-AST-03 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:383
CREATE TABLE app.asset_hold (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  editing_session_id uuid NOT NULL,
  purpose varchar(16) NOT NULL,
  state varchar(16) NOT NULL DEFAULT 'active',
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  released_at timestamptz(3),
  expires_at timestamptz(3) NOT NULL,
  expired_at timestamptz(3),
  CONSTRAINT db_ast_03_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_ast_03_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_ast_03_3 PRIMARY KEY (id),
  CONSTRAINT db_ast_03_4 UNIQUE (id,actor_id,purpose),
  CONSTRAINT db_ast_03_5 CHECK (purpose IN ('editor','profile')),
  CONSTRAINT db_ast_03_6 CHECK (state IN ('active','released','expired')),
  CONSTRAINT db_ast_03_7 CHECK ((state='released')=(released_at IS NOT NULL) AND (state='expired')=(expired_at IS NOT NULL)),
  CONSTRAINT db_ast_03_8 CHECK (expires_at>created_at AND expired_at>=expires_at)
);
COMMENT ON TABLE app.asset_hold IS 'DB-AST-03 편집·Undo·제출 중 사진을 임시 보호하는 소유 세션이다. REQ-WRITE-002~004·SOC-001·NFR-005; AST-005/006.';
COMMENT ON COLUMN app.asset_hold.id IS 'hold/소유자/화면 또는 제출 세션 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.actor_id IS 'hold/소유자/화면 또는 제출 세션 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.editing_session_id IS 'hold/소유자/화면 또는 제출 세션 ID 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.purpose IS 'editor/profile 이다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.state IS 'active/released/expired 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.version IS 'CAS 세대이며 해제도 증가한다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.created_at IS '시작·마지막 명령 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.updated_at IS '시작·마지막 명령 시각이다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.released_at IS '명시 종료 시각이다. NULL 허용.';
COMMENT ON COLUMN app.asset_hold.expires_at IS '마지막 승인 PUT+30일의 서버 보유 기한이며 terminal에서도 마지막 값을 유지한다. 필수 값.';
COMMENT ON COLUMN app.asset_hold.expired_at IS '서버가 만료 종결을 확정한 시각이며 expires_at 이상이다. NULL 허용.';

-- DB-AST-04 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:402
CREATE TABLE app.asset_hold_item (
  hold_id uuid NOT NULL,
  asset_id uuid NOT NULL,
  actor_id uuid NOT NULL,
  purpose varchar(16) NOT NULL,
  CONSTRAINT db_ast_04_1 PRIMARY KEY (hold_id,asset_id)
);
COMMENT ON TABLE app.asset_hold_item IS 'DB-AST-04 hold 가 보호하는 중복 없는 사진 집합이다. REQ-WRITE-002~004·SOC-001·NFR-005; AST-005/006.';
COMMENT ON COLUMN app.asset_hold_item.hold_id IS 'hold/asset FK 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold_item.asset_id IS 'hold/asset FK 다. 필수 값.';
COMMENT ON COLUMN app.asset_hold_item.actor_id IS '양쪽 소유자 일치를 제약하기 위한 검증 투영이다. 필수 값.';
COMMENT ON COLUMN app.asset_hold_item.purpose IS '양쪽 용도 일치를 제약하기 위한 검증 투영이다. 필수 값.';

-- DB-AUD-01 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:263
CREATE TABLE app.audio_preparation (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  representation varchar(12) NOT NULL,
  voice_id varchar(64) NOT NULL,
  voice_catalog_version varchar(64) NOT NULL,
  request_fingerprint bytea NOT NULL,
  resource_id uuid,
  resource_generation bigint,
  state varchar(16) NOT NULL DEFAULT 'preparing',
  version bigint NOT NULL DEFAULT 1,
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_aud_01_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_aud_01_2 CHECK (resource_generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_01_3 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_01_4 CHECK (attempts >= 0),
  CONSTRAINT db_aud_01_5 CHECK (updated_at >= created_at),
  CONSTRAINT db_aud_01_6 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_aud_01_7 PRIMARY KEY (id),
  CONSTRAINT db_aud_01_8 UNIQUE (id,user_id),
  CONSTRAINT db_aud_01_9 CHECK (representation IN ('body','elementary','middle','high','adult')),
  CONSTRAINT db_aud_01_10 CHECK (num_nonnulls(resource_id,resource_generation) IN (0,2)),
  CONSTRAINT db_aud_01_11 CHECK (state IN ('preparing','ready','failed','unknown','unavailable')),
  CONSTRAINT db_aud_01_12 CHECK (state<>'ready' OR resource_id IS NOT NULL),
  CONSTRAINT db_aud_01_13 CHECK (representation ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_01_14 CHECK (voice_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_01_15 CHECK (voice_catalog_version ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.audio_preparation IS 'DB-AUD-01 역할: 현재 사용자·불변 본문·논리 음성에 결속된 비동기 준비 결과. media 소유, REQ-MEDIA-001/MEM-009, MED-002/003.';
COMMENT ON COLUMN app.audio_preparation.id IS 'preparation operationId다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.user_id IS '준비 요청자다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.story_id IS '대상 글이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.revision_id IS '불변 본문 revision이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.representation IS 'body/elementary/middle/high/adult다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.voice_id IS 'FE 논리 음성 식별자다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.voice_catalog_version IS '확인한 매핑 버전이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.request_fingerprint IS '사용자·글·본문·음성·catalog 버전을 결속한다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.resource_id IS '합성/재사용하는 동일 음원이다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.resource_generation IS '요청이 확보한 음원 객체 세대다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.state IS 'preparing/ready/failed/unknown/unavailable다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.version IS '준비 결과 버전이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_preparation.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.audio_preparation.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-AUD-02 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:288
CREATE TABLE app.audio_resource (
  id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  representation varchar(12) NOT NULL,
  input_digest bytea NOT NULL,
  voice_binding_id varchar(128) NOT NULL,
  state varchar(16) NOT NULL DEFAULT 'preparing',
  provider_task_id varchar(255),
  output_locator varchar(1024),
  storage_key varchar(512),
  generation bigint NOT NULL DEFAULT 1,
  duration_ms bigint,
  byte_length bigint,
  sha256 bytea,
  mime_type varchar(64),
  last_access_granted_at timestamptz(3),
  protected_until timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  segmentation_version varchar(64) NOT NULL,
  segment_count integer NOT NULL,
  input_utf16_length bigint NOT NULL,
  CONSTRAINT db_aud_02_1 CHECK (octet_length(input_digest) = 32),
  CONSTRAINT db_aud_02_2 CHECK (generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_02_3 CHECK (duration_ms BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_02_4 CHECK (byte_length BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_02_5 CHECK (octet_length(sha256) = 32),
  CONSTRAINT db_aud_02_6 CHECK (attempts >= 0),
  CONSTRAINT db_aud_02_7 CHECK (updated_at >= created_at),
  CONSTRAINT db_aud_02_8 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_aud_02_9 PRIMARY KEY (id),
  CONSTRAINT db_aud_02_10 CHECK (representation IN ('body','elementary','middle','high','adult')),
  CONSTRAINT db_aud_02_11 UNIQUE (revision_id,representation,input_digest,voice_binding_id),
  CONSTRAINT db_aud_02_12 UNIQUE (storage_key),
  CONSTRAINT db_aud_02_13 CHECK (state IN ('preparing','ready','failed','unknown','deleting','deleted')),
  CONSTRAINT db_aud_02_14 CHECK (state<>'ready' OR (num_nonnulls(storage_key,duration_ms,byte_length,sha256,mime_type)=5 AND duration_ms>0 AND byte_length>0 AND mime_type='audio/mpeg')),
  CONSTRAINT db_aud_02_15 CHECK (representation ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_16 CHECK (voice_binding_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_17 CHECK (provider_task_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_18 CHECK (output_locator ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_19 CHECK (storage_key ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_20 CHECK (mime_type ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_aud_02_21 CHECK (segment_count > 0 AND input_utf16_length BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_aud_02_22 CHECK (length(segmentation_version) BETWEEN 1 AND 64)
);
COMMENT ON TABLE app.audio_resource IS 'DB-AUD-02 역할: 확정 본문에서 합성한 재사용 가능한 음원 메타·외부 결과 복구. 공개 음원 원본이 아니라 권한 검증 후 전달하는 파생 산출물이다. MED-002/003, REQ-MEDIA-001/NFR-005.';
COMMENT ON COLUMN app.audio_resource.id IS '음원 자원 ID다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.story_id IS '대상 글이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.revision_id IS '합성한 불변 revision이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.representation IS '정확한 본문 표현이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.input_digest IS '제목/읽을 본문과 변환 버전의 지문이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.voice_binding_id IS '공급자·실제 음성·엔진/설정 버전을 가리키는 불변 구성 키다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.state IS 'preparing/ready/failed/unknown/deleting/deleted다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.provider_task_id IS '공급자가 확인한 합성 작업 ID다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.output_locator IS '허용 저장소의 사전 예약 객체 경로이며 공개 URL이 아니다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.storage_key IS '최종 private Storage 불변 객체 키다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.generation IS '삭제/재합성 객체의 세대다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.duration_ms IS '완성 파일을 검사한 실제 재생 길이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.byte_length IS '최종 음원 바이트 수다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.sha256 IS '완성 파일의 무결성 hash다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.mime_type IS '확인된 audio/mpeg다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.last_access_granted_at IS '권한 검사를 통과한 전달 승인 시각이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.protected_until IS '명시적 준비가 확보한 전달/정리 보호 기한이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.audio_resource.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.audio_resource.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-CAT-01 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:17
CREATE TABLE app.publication (
  id uuid NOT NULL,
  name text NOT NULL,
  handle text,
  bio text NOT NULL DEFAULT '',
  website text,
  about text[] NOT NULL DEFAULT '{}',
  verified boolean NOT NULL DEFAULT false,
  avatar_bundle_key text,
  reference_labels jsonb NOT NULL DEFAULT '{}',
  active boolean NOT NULL DEFAULT true,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cat_01_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cat_01_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_cat_01_3 PRIMARY KEY (id),
  CONSTRAINT db_cat_01_4 CHECK (char_length(name) BETWEEN 1 AND 256),
  CONSTRAINT db_cat_01_5 CHECK (char_length(handle) BETWEEN 1 AND 256),
  CONSTRAINT db_cat_01_6 CHECK (char_length(bio) BETWEEN 0 AND 4096),
  CONSTRAINT db_cat_01_7 CHECK (char_length(website) BETWEEN 1 AND 4096),
  CONSTRAINT db_cat_01_8 CHECK (website ~ '^https?://'),
  CONSTRAINT db_cat_01_9 CHECK (app.text_array_valid(about,64,4096,false)),
  CONSTRAINT db_cat_01_10 CHECK (char_length(avatar_bundle_key) BETWEEN 1 AND 256),
  CONSTRAINT db_cat_01_11 CHECK (app.json_object_keys_valid(reference_labels, ARRAY['followers','memberSince','friendSince','followingCount','friend','evidenceRef']::text[], ARRAY[]::text[], 4096)),
  CONSTRAINT db_cat_01_12 CHECK (reference_labels='{}'::jsonb OR reference_labels ? 'evidenceRef'),
  CONSTRAINT db_cat_01_13 CHECK (app.reference_metadata_valid(reference_labels,'publication')),
  CONSTRAINT db_cat_01_14 CHECK (length(btrim(name))>0)
);
COMMENT ON TABLE app.publication IS 'DB-CAT-01 독립된 공개 Publication 의 식별·소개를 보관한다. REQ-WRITE-005/006·DISC-001~003·SOC-001~003·SHARE-003; CNT-001/009·DIS/COM/SHR 읽기 port.';
COMMENT ON COLUMN app.publication.id IS 'Publication 식별자다. 필수 값.';
COMMENT ON COLUMN app.publication.name IS '공개 이름이며 trim nonblank·최대 256 codepoint 다. 필수 값.';
COMMENT ON COLUMN app.publication.handle IS '제공된 공개 handle 이며 최대 256 codepoint 다. 이름과 ID 를 대체하지 않는다. NULL 허용.';
COMMENT ON COLUMN app.publication.bio IS '짧은 소개이며 최대 4096 codepoint 다. 필수 값.';
COMMENT ON COLUMN app.publication.website IS 'HTTP/HTTPS 공개 주소이며 최대 4096 codepoint 다. NULL 허용.';
COMMENT ON COLUMN app.publication.about IS '순서 있는 소개 문단이며 64 개·각 4096 codepoint 이하, null 원소 금지다. 필수 값.';
COMMENT ON COLUMN app.publication.verified IS '검증된 카탈로그 표시값이다. 멤버십 권한이 아니다. 필수 값.';
COMMENT ON COLUMN app.publication.avatar_bundle_key IS '배포 manifest 의 허용 정적 이미지 키이며 최대 256 ASCII 다. URI·임의 경로가 아니다. NULL 허용.';
COMMENT ON COLUMN app.publication.reference_labels IS '보관 자료의 followers/followingCount/memberSince/friendSince/friend/evidenceRef 표시값만 담는 제한된 객체다. 필수 값.';
COMMENT ON COLUMN app.publication.active IS '새 선택/탐색에 노출할 수 있는 카탈로그 상태다. 기존 글 본문을 삭제하지 않는다. 필수 값.';
COMMENT ON COLUMN app.publication.version IS '카탈로그 변경 버전이다. 필수 값.';
COMMENT ON COLUMN app.publication.created_at IS '카탈로그 생성·수정 시각이다. 필수 값.';
COMMENT ON COLUMN app.publication.updated_at IS '카탈로그 생성·수정 시각이다. 필수 값.';

-- DB-CAT-02 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:40
CREATE TABLE app.publication_write_access (
  user_id uuid NOT NULL,
  publication_id uuid NOT NULL,
  active boolean NOT NULL DEFAULT true,
  version bigint NOT NULL DEFAULT 1,
  granted_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cat_02_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cat_02_2 PRIMARY KEY (user_id,publication_id)
);
COMMENT ON TABLE app.publication_write_access IS 'DB-CAT-02 계정의 현재 Publication 발행 자격이다. REQ-WRITE-005/006; CNT-005/006/009.';
COMMENT ON COLUMN app.publication_write_access.user_id IS '자격을 가진 AppUser 다. 필수 값.';
COMMENT ON COLUMN app.publication_write_access.publication_id IS '발행 가능한 Publication 이다. 필수 값.';
COMMENT ON COLUMN app.publication_write_access.active IS '현재 발행 허용 여부다. 필수 값.';
COMMENT ON COLUMN app.publication_write_access.version IS '자격 변경 세대다. 필수 값.';
COMMENT ON COLUMN app.publication_write_access.granted_at IS '자격 부여 시각이다. 필수 값.';
COMMENT ON COLUMN app.publication_write_access.updated_at IS '마지막 자격 변경 시각이다. 필수 값.';

-- DB-CAT-03 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:57
CREATE TABLE app.topic (
  id uuid NOT NULL,
  name text NOT NULL,
  publishing_search_key text NOT NULL,
  catalog_position integer NOT NULL,
  publishing_default_rank integer,
  reference_labels jsonb NOT NULL DEFAULT '{}',
  active boolean NOT NULL DEFAULT true,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cat_03_1 CHECK (catalog_position >= 0),
  CONSTRAINT db_cat_03_2 CHECK (publishing_default_rank >= 0),
  CONSTRAINT db_cat_03_3 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cat_03_4 CHECK (updated_at >= created_at),
  CONSTRAINT db_cat_03_5 PRIMARY KEY (id),
  CONSTRAINT db_cat_03_6 CHECK (char_length(name) BETWEEN 1 AND 256),
  CONSTRAINT db_cat_03_7 UNIQUE (catalog_position),
  CONSTRAINT db_cat_03_8 CHECK (app.json_object_keys_valid(reference_labels, ARRAY['followers','storyCount','evidenceRef']::text[], ARRAY[]::text[], 4096)),
  CONSTRAINT db_cat_03_9 CHECK (reference_labels='{}'::jsonb OR reference_labels ? 'evidenceRef'),
  CONSTRAINT db_cat_03_10 CHECK (app.reference_metadata_valid(reference_labels,'topic')),
  CONSTRAINT db_cat_03_11 CHECK (length(btrim(name))>0)
);
COMMENT ON TABLE app.topic IS 'DB-CAT-03 온보딩·관심사·발행·공개 탐색의 공통 토픽 사전이다. REQ-AUTH-005·DISC-001~004·WRITE-005; CNT-005/006/008·ACC-006·DIS-004~006·COM-002.';
COMMENT ON COLUMN app.topic.id IS '모든 사용처가 공유하는 토픽 ID 다. 필수 값.';
COMMENT ON COLUMN app.topic.name IS '표시 이름이며 nonblank·256 codepoint 이하, 같은 이름도 다른 ID 일 수 있다. 필수 값.';
COMMENT ON COLUMN app.topic.publishing_search_key IS '이름의 NFD→U+0300..036F 및 ECMAScript 공백 제거→locale 소문자 변환 파생값이다. 필수 값.';
COMMENT ON COLUMN app.topic.catalog_position IS '원본 사전 순서이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.topic.publishing_default_rank IS '기본 발행 목록에서 먼저 보여줄 순위이며 0 이상이다. NULL 허용.';
COMMENT ON COLUMN app.topic.reference_labels IS '보관 followers/storyCount(각256 codepoint 문자열)와 evidenceRef(1..512 ASCII, 비어 있지 않은 객체에 필수)만 담는 4KiB 이하 표시 객체다. 필수 값.';
COMMENT ON COLUMN app.topic.active IS '새 선택 가능한지 나타낸다. 필수 값.';
COMMENT ON COLUMN app.topic.version IS '사전 행 버전이다. 필수 값.';
COMMENT ON COLUMN app.topic.created_at IS '생성·수정 시각이다. 필수 값.';
COMMENT ON COLUMN app.topic.updated_at IS '생성·수정 시각이다. 필수 값.';

-- DB-CAT-04 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:77
CREATE TABLE app.related_topic (
  source_topic_id uuid NOT NULL,
  target_topic_id uuid NOT NULL,
  position integer NOT NULL,
  CONSTRAINT db_cat_04_1 CHECK (position >= 0),
  CONSTRAINT db_cat_04_2 PRIMARY KEY (source_topic_id,target_topic_id),
  CONSTRAINT db_cat_04_3 UNIQUE (source_topic_id,position),
  CONSTRAINT db_cat_04_4 CHECK (source_topic_id <> target_topic_id)
);
COMMENT ON TABLE app.related_topic IS 'DB-CAT-04 방향 있는 관련 토픽 순서다. REQ-DISC-003; DIS-005.';
COMMENT ON COLUMN app.related_topic.source_topic_id IS '출발·도착 토픽이며 각각 topic FK 다. 필수 값.';
COMMENT ON COLUMN app.related_topic.target_topic_id IS '출발·도착 토픽이며 각각 topic FK 다. 필수 값.';
COMMENT ON COLUMN app.related_topic.position IS '출발 토픽 안의 표시 순서이며 0 이상이다. 필수 값.';

-- DB-CAT-05 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:92
CREATE TABLE app.discovery_placement (
  id uuid NOT NULL,
  context_kind varchar(16) NOT NULL,
  context_topic_id uuid,
  context_user_id uuid,
  context_publication_id uuid,
  context_curation_id uuid,
  context_story_id uuid,
  slot varchar(32) NOT NULL,
  target_kind varchar(16) NOT NULL,
  story_id uuid,
  writer_id uuid,
  publication_id uuid,
  topic_id uuid,
  list_id uuid,
  position integer NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cat_05_1 CHECK (position >= 0),
  CONSTRAINT db_cat_05_2 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cat_05_3 CHECK (updated_at >= created_at),
  CONSTRAINT db_cat_05_4 PRIMARY KEY (id),
  CONSTRAINT db_cat_05_5 CHECK ((context_kind='global' AND context_curation_id IS NULL AND context_publication_id IS NULL AND context_story_id IS NULL AND context_topic_id IS NULL AND context_user_id IS NULL) OR (context_kind='topic' AND context_curation_id IS NULL AND context_publication_id IS NULL AND context_story_id IS NULL AND context_topic_id IS NOT NULL AND context_user_id IS NULL) OR (context_kind='writer' AND context_curation_id IS NULL AND context_publication_id IS NULL AND context_story_id IS NULL AND context_topic_id IS NULL AND context_user_id IS NOT NULL) OR (context_kind='publication' AND context_curation_id IS NULL AND context_publication_id IS NOT NULL AND context_story_id IS NULL AND context_topic_id IS NULL AND context_user_id IS NULL) OR (context_kind='curation' AND context_curation_id IS NOT NULL AND context_publication_id IS NULL AND context_story_id IS NULL AND context_topic_id IS NULL AND context_user_id IS NULL) OR (context_kind='story' AND context_curation_id IS NULL AND context_publication_id IS NULL AND context_story_id IS NOT NULL AND context_topic_id IS NULL AND context_user_id IS NULL)),
  CONSTRAINT db_cat_05_6 CHECK ((target_kind='story' AND list_id IS NULL AND publication_id IS NULL AND story_id IS NOT NULL AND topic_id IS NULL AND writer_id IS NULL) OR (target_kind='writer' AND list_id IS NULL AND publication_id IS NULL AND story_id IS NULL AND topic_id IS NULL AND writer_id IS NOT NULL) OR (target_kind='publication' AND list_id IS NULL AND publication_id IS NOT NULL AND story_id IS NULL AND topic_id IS NULL AND writer_id IS NULL) OR (target_kind='topic' AND list_id IS NULL AND publication_id IS NULL AND story_id IS NULL AND topic_id IS NOT NULL AND writer_id IS NULL) OR (target_kind='list' AND list_id IS NOT NULL AND publication_id IS NULL AND story_id IS NULL AND topic_id IS NULL AND writer_id IS NULL)),
  CONSTRAINT db_cat_05_7 CHECK ((context_kind='global' AND slot IN ('featured','staff_picks','trending','for_you','following_seed','explore_recommended') AND target_kind IN ('story')) OR (context_kind='global' AND slot IN ('suggested_writers','mention_directory') AND target_kind IN ('writer')) OR (context_kind='global' AND slot IN ('recommended_publications') AND target_kind IN ('publication')) OR (context_kind='global' AND slot IN ('explore_topics') AND target_kind IN ('topic')) OR (context_kind='global' AND slot IN ('catalog') AND target_kind IN ('story','writer','publication','list')) OR (context_kind='global' AND slot IN ('onboarding','refine','explore_suggestions') AND target_kind IN ('writer','publication','topic')) OR (context_kind='topic' AND slot IN ('stories') AND target_kind IN ('story')) OR (context_kind='writer' AND slot IN ('pinned') AND target_kind IN ('story')) OR (context_kind='publication' AND slot IN ('pinned') AND target_kind IN ('story')) OR (context_kind='curation' AND slot IN ('preview') AND target_kind IN ('story')) OR (context_kind='story' AND slot IN ('more_from_author','related') AND target_kind IN ('story')))
);
COMMENT ON TABLE app.discovery_placement IS 'DB-CAT-05 명시적으로 선정된 추천·고정·미리보기와 사전 순서를 보관한다. REQ-DISC-001~004·SOC-001/003·WRITE-003; DIS-001/002/005~010/013·CNT-010. 사용자 행동/클릭로그가 아니다.';
COMMENT ON COLUMN app.discovery_placement.id IS '배치 식별자다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.context_kind IS 'global/topic/writer/publication/curation/story 중 하나다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.context_topic_id IS '문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.context_user_id IS '문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.context_publication_id IS '문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.context_curation_id IS '문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.context_story_id IS '문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.slot IS '아래 허용 배치 종류다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.target_kind IS 'story/writer/publication/topic/list 중 하나다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.story_id IS 'target_kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.writer_id IS 'target_kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.publication_id IS 'target_kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.topic_id IS 'target_kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.list_id IS 'target_kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.discovery_placement.position IS '문맥/slot 안의 0 이상 순서다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.version IS '배치 행의 변경 버전이다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.created_at IS '배치 생성·수정 시각이다. 필수 값.';
COMMENT ON COLUMN app.discovery_placement.updated_at IS '배치 생성·수정 시각이다. 필수 값.';

-- DB-CAT-06 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:116
CREATE TABLE app.curation (
  id uuid NOT NULL,
  title text NOT NULL,
  story_list_id uuid NOT NULL,
  curator_user_id uuid,
  curator_publication_id uuid,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cat_06_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cat_06_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_cat_06_3 PRIMARY KEY (id),
  CONSTRAINT db_cat_06_4 CHECK (num_nonnulls(curator_user_id,curator_publication_id)=1),
  CONSTRAINT db_cat_06_5 CHECK (char_length(title) BETWEEN 1 AND 4096),
  CONSTRAINT db_cat_06_6 CHECK (length(btrim(title))>0)
);
COMMENT ON TABLE app.curation IS 'DB-CAT-06 기존 공개 목록에 연결된 큐레이션 소개다. REQ-DISC-003·LIST-006; DIS-002/005/007.';
COMMENT ON COLUMN app.curation.id IS '큐레이션 ID 다. 필수 값.';
COMMENT ON COLUMN app.curation.title IS '제목이며 nonblank·4096 codepoint 이하이다. 필수 값.';
COMMENT ON COLUMN app.curation.story_list_id IS '기존 story_list FK 다. 이 목록을 복제하지 않는다. 필수 값.';
COMMENT ON COLUMN app.curation.curator_user_id IS '큐레이터 신원이며 정확히 하나가 채워진다. NULL 허용.';
COMMENT ON COLUMN app.curation.curator_publication_id IS '큐레이터 신원이며 정확히 하나가 채워진다. NULL 허용.';
COMMENT ON COLUMN app.curation.version IS '소개/연결 변경 버전이다. 필수 값.';
COMMENT ON COLUMN app.curation.created_at IS '생성·수정 시각이다. 필수 값.';
COMMENT ON COLUMN app.curation.updated_at IS '생성·수정 시각이다. 필수 값.';

-- DB-CAT-07 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:133
CREATE TABLE app.topic_curation (
  topic_id uuid NOT NULL,
  curation_id uuid NOT NULL,
  position integer NOT NULL,
  CONSTRAINT db_cat_07_1 CHECK (position >= 0),
  CONSTRAINT db_cat_07_2 PRIMARY KEY (topic_id,curation_id),
  CONSTRAINT db_cat_07_3 UNIQUE (topic_id,position)
);
COMMENT ON TABLE app.topic_curation IS 'DB-CAT-07 토픽에 큐레이션을 순서대로 연결한다. REQ-DISC-003; DIS-005/007.';
COMMENT ON COLUMN app.topic_curation.topic_id IS '각각 topic/curation FK 다. 필수 값.';
COMMENT ON COLUMN app.topic_curation.curation_id IS '각각 topic/curation FK 다. 필수 값.';
COMMENT ON COLUMN app.topic_curation.position IS '토픽 내 0 이상 순서다. 필수 값.';

-- DB-CNT-01 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:150
CREATE TABLE app.draft (
  id uuid NOT NULL,
  author_id uuid NOT NULL,
  state varchar(16) NOT NULL DEFAULT 'editable',
  document jsonb,
  document_version bigint NOT NULL,
  stored_version bigint NOT NULL DEFAULT 1,
  publication_id uuid,
  unlisted boolean NOT NULL DEFAULT false,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  terminal_at timestamptz(3),
  CONSTRAINT db_cnt_01_1 CHECK (document_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_cnt_01_2 CHECK (stored_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cnt_01_3 CHECK (updated_at >= created_at),
  CONSTRAINT db_cnt_01_4 PRIMARY KEY (id),
  CONSTRAINT db_cnt_01_5 UNIQUE (id,author_id),
  CONSTRAINT db_cnt_01_6 CHECK (state IN ('editable','published')),
  CONSTRAINT db_cnt_01_7 CHECK ((state='editable' AND document IS NOT NULL AND terminal_at IS NULL) OR (state='published' AND document IS NULL AND terminal_at IS NOT NULL)),
  CONSTRAINT db_cnt_01_8 CHECK (document IS NULL OR (app.editor_document_valid(document) AND (document->>'version')::numeric=document_version))
);
COMMENT ON TABLE app.draft IS 'DB-CNT-01 작성자 최신 편집 snapshot 또는 발행 종결 경계다. REQ-WRITE-001~007; CNT-003~007.';
COMMENT ON COLUMN app.draft.id IS '최초 save 에서 고정하는 초안 ID 다. 필수 값.';
COMMENT ON COLUMN app.draft.author_id IS '소유 AppUser FK 다. 요청 userId 를 신뢰하지 않는다. 필수 값.';
COMMENT ON COLUMN app.draft.state IS 'editable/published 상태다. 필수 값.';
COMMENT ON COLUMN app.draft.document IS 'editable 일 때 필수인 v3 문서이며 published 이면 null 이다. NULL 허용.';
COMMENT ON COLUMN app.draft.document_version IS '마지막 편집 version 이며 document.version 의 검증 투영이다. 필수 값.';
COMMENT ON COLUMN app.draft.stored_version IS '서버 저장 CAS version 이다. 필수 값.';
COMMENT ON COLUMN app.draft.publication_id IS '선택 Publication FK 이며미지정 null 이다. NULL 허용.';
COMMENT ON COLUMN app.draft.unlisted IS '발행 옵션이다. 필수 값.';
COMMENT ON COLUMN app.draft.created_at IS '최초 저장/마지막 확정 시각이다. 필수 값.';
COMMENT ON COLUMN app.draft.updated_at IS '최초 저장/마지막 확정 시각이다. 필수 값.';
COMMENT ON COLUMN app.draft.terminal_at IS '발행 종결 시각이다. NULL 허용.';

-- DB-CNT-02 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:171
CREATE TABLE app.draft_topic (
  draft_id uuid NOT NULL,
  topic_id uuid NOT NULL,
  position smallint NOT NULL,
  CONSTRAINT db_cnt_02_1 CHECK (position >= 0),
  CONSTRAINT db_cnt_02_2 PRIMARY KEY (draft_id,topic_id),
  CONSTRAINT db_cnt_02_3 UNIQUE (draft_id,position),
  CONSTRAINT db_cnt_02_4 CHECK (position BETWEEN 0 AND 4)
);
COMMENT ON TABLE app.draft_topic IS 'DB-CNT-02 초안의 선택 토픽과 표시 순서다. REQ-WRITE-005; CNT-004~006.';
COMMENT ON COLUMN app.draft_topic.draft_id IS '각각 draft/topic FK 다. 필수 값.';
COMMENT ON COLUMN app.draft_topic.topic_id IS '각각 draft/topic FK 다. 필수 값.';
COMMENT ON COLUMN app.draft_topic.position IS '선택 순서 0..4 다. 필수 값.';

-- DB-CNT-03 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:184
CREATE TABLE app.story (
  id uuid NOT NULL,
  author_id uuid NOT NULL,
  publication_id uuid,
  current_revision_id uuid NOT NULL,
  kind varchar(16) NOT NULL,
  visibility varchar(16) NOT NULL DEFAULT 'public',
  member_only boolean NOT NULL DEFAULT false,
  published_at timestamptz(3),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cnt_03_1 PRIMARY KEY (id),
  CONSTRAINT db_cnt_03_2 UNIQUE (id,author_id),
  CONSTRAINT db_cnt_03_3 CHECK (kind IN ('written','reference','leveled')),
  CONSTRAINT db_cnt_03_4 CHECK (visibility IN ('public','unlisted')),
  CONSTRAINT db_cnt_03_5 CHECK (kind <> 'written' OR (published_at IS NOT NULL AND NOT member_only))
);
COMMENT ON TABLE app.story IS 'DB-CNT-03 공개 읽기 대상의 안정된 신원이다. REQ-READ-001/002·WRITE-006/007·MEM-012,관련 DISC/LIST/SOC/SHARE/MEDIA/STATS; CNT-001/002/006/007.';
COMMENT ON COLUMN app.story.id IS 'canonical 글 ID 다. written: 등 FE 별 alias 를 PK 로 사용하지 않는다. 필수 값.';
COMMENT ON COLUMN app.story.author_id IS '실제 매핑된 AppUser FK 다. 필수 값.';
COMMENT ON COLUMN app.story.publication_id IS '발행 시 선택한 Publication FK 다. NULL 허용.';
COMMENT ON COLUMN app.story.current_revision_id IS '같은 story 의 불변 revision 이다. 필수 값.';
COMMENT ON COLUMN app.story.kind IS 'written/reference/leveled 중 하나다. 필수 값.';
COMMENT ON COLUMN app.story.visibility IS 'public/unlisted 중 하나다. 필수 값.';
COMMENT ON COLUMN app.story.member_only IS '읽기 화면의 기존 표시값이며 새 paywall 권한이 아니다. 필수 값.';
COMMENT ON COLUMN app.story.published_at IS '확인된 발행 시각이다. written 은 필수이고 정확한 시각이 없는 보관 자료만 null 이다. NULL 허용.';
COMMENT ON COLUMN app.story.created_at IS '업무 행 생성 시각이다. 필수 값.';

-- DB-CNT-04 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:204
CREATE TABLE app.published_revision (
  id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_number integer NOT NULL DEFAULT 1,
  kind varchar(16) NOT NULL,
  title text NOT NULL,
  payload jsonb NOT NULL,
  presentation jsonb NOT NULL DEFAULT '{}',
  content_hash bytea NOT NULL,
  selection_schema_version smallint NOT NULL DEFAULT 1,
  personal_passage_enabled boolean NOT NULL DEFAULT true,
  reading_minutes integer NOT NULL,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cnt_04_1 CHECK (octet_length(content_hash) = 32),
  CONSTRAINT db_cnt_04_2 PRIMARY KEY (id),
  CONSTRAINT db_cnt_04_3 UNIQUE (story_id,id),
  CONSTRAINT db_cnt_04_4 UNIQUE (story_id,revision_number),
  CONSTRAINT db_cnt_04_5 CHECK (kind IN ('written','reference','leveled')),
  CONSTRAINT db_cnt_04_6 CHECK (revision_number>=1 AND reading_minutes>=1 AND selection_schema_version=1),
  CONSTRAINT db_cnt_04_7 CHECK (app.utf16_length(title) BETWEEN 0 AND 10000),
  CONSTRAINT db_cnt_04_8 CHECK (kind <> 'written' OR (app.editor_document_valid(payload) AND payload->>'title'=title AND length(btrim(title))>0 AND personal_passage_enabled)),
  CONSTRAINT db_cnt_04_9 CHECK (jsonb_typeof(payload)='object' AND octet_length(payload::text)<=2097152),
  CONSTRAINT db_cnt_04_10 CHECK (app.json_object_keys_valid(presentation, ARRAY['subtitle','sourceName','publishedLabel','caption','hero','digestImageBundleKey','bodyCoverage','referenceDisplay','interactionLabels']::text[], ARRAY[]::text[], 65536)),
  CONSTRAINT db_cnt_04_11 CHECK (NOT (presentation ? 'interactionLabels') OR (kind<>'written' AND app.reference_metadata_valid(presentation->'interactionLabels','interaction')))
);
COMMENT ON TABLE app.published_revision IS 'DB-CNT-04 발행 본문과 렌더/선택 표현의 불변 묶음이다. REQ-READ-001~004·WRITE-006/007·MEDIA-001/003; CNT-001/002/006/007,구절/미디어 port.';
COMMENT ON COLUMN app.published_revision.id IS 'revision ID 다. 필수 값.';
COMMENT ON COLUMN app.published_revision.story_id IS 'story FK 다. 필수 값.';
COMMENT ON COLUMN app.published_revision.revision_number IS '글 안의 1 이상 발행 순서다. 현재 신규 발행은 1 이다. 필수 값.';
COMMENT ON COLUMN app.published_revision.kind IS '부모 story 와 같은 본문 유형이다. 필수 값.';
COMMENT ON COLUMN app.published_revision.title IS '발행 제목 원문이며 10,000 UTF-16 이하·written 은 nonblank 다. 필수 값.';
COMMENT ON COLUMN app.published_revision.payload IS 'written v3 문서 또는 reference/leveled 의 검증된 본문 객체다. 필수 값.';
COMMENT ON COLUMN app.published_revision.presentation IS 'subtitle/sourceName/publishedLabel/caption·hero·digestImageBundleKey·bodyCoverage·referenceDisplay·interactionLabels의 제한된 표시 자료다. 필수 값.';
COMMENT ON COLUMN app.published_revision.content_hash IS 'kind/title/payload/presentation/선택 규칙·지원 여부의 canonical SHA-256 32byte다. 필수 값.';
COMMENT ON COLUMN app.published_revision.selection_schema_version IS '선택 표현 알고리즘 버전이며 현재 1 만허용한다. 필수 값.';
COMMENT ON COLUMN app.published_revision.personal_passage_enabled IS '개인 구절 기능 지원 여부다. 현재 정책 원칙 글은 false, written 은 true 다. 필수 값.';
COMMENT ON COLUMN app.published_revision.reading_minutes IS '1 이상 읽기 시간 표시다. written 은현재 FE 의 200 단어/min 계산 투영이다. 필수 값.';
COMMENT ON COLUMN app.published_revision.created_at IS '불변 snapshot 확정 시각이다. 필수 값.';

-- DB-CNT-05 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:227
CREATE TABLE app.level_content (
  revision_id uuid NOT NULL,
  level varchar(16) NOT NULL,
  paragraphs text[] NOT NULL,
  example text NOT NULL,
  content_hash bytea NOT NULL,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_cnt_05_1 CHECK (octet_length(content_hash) = 32),
  CONSTRAINT db_cnt_05_2 PRIMARY KEY (revision_id,level),
  CONSTRAINT db_cnt_05_3 CHECK (level IN ('elementary','middle','high','adult')),
  CONSTRAINT db_cnt_05_4 CHECK (app.text_array_valid(paragraphs,100,50000,false,true)),
  CONSTRAINT db_cnt_05_5 CHECK (app.utf16_length(example) BETWEEN 0 AND 100000),
  CONSTRAINT db_cnt_05_6 CHECK (octet_length(to_jsonb(paragraphs)::text)+octet_length(to_jsonb(example)::text)<=2097152)
);
COMMENT ON TABLE app.level_content IS 'DB-CNT-05 선택한 설명 수준의 불변 문단/예시다. REQ-READ-002·MEDIA-001/003; CNT-002 및구절/음원 port.';
COMMENT ON COLUMN app.level_content.revision_id IS 'published_revision FK 다. 필수 값.';
COMMENT ON COLUMN app.level_content.level IS 'elementary/middle/high/adult 중 하나다. 필수 값.';
COMMENT ON COLUMN app.level_content.paragraphs IS '순서 있는 설명 문단이며 null 원소없음·각 50,000 UTF-16·최대 100 개다. 필수 값.';
COMMENT ON COLUMN app.level_content.example IS '예시본문이며최대 100,000 UTF-16,없는 예시는 빈 문자열이다. 필수 값.';
COMMENT ON COLUMN app.level_content.content_hash IS '문단/예시/선택규칙의 SHA-25632byte 다. 필수 값.';
COMMENT ON COLUMN app.level_content.created_at IS '표현확정시각이다. 필수 값.';

-- DB-CNT-06 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:244
CREATE TABLE app.story_topic (
  story_id uuid NOT NULL,
  topic_id uuid NOT NULL,
  position integer NOT NULL,
  CONSTRAINT db_cnt_06_1 CHECK (position >= 0),
  CONSTRAINT db_cnt_06_2 PRIMARY KEY (story_id,topic_id),
  CONSTRAINT db_cnt_06_3 UNIQUE (story_id,position)
);
COMMENT ON TABLE app.story_topic IS 'DB-CNT-06 발행 당시 토픽 순서다. REQ-WRITE-005~007·DISC-001~003; CNT-001/006·DIS.';
COMMENT ON COLUMN app.story_topic.story_id IS 'story/topic FK 다. 필수 값.';
COMMENT ON COLUMN app.story_topic.topic_id IS 'story/topic FK 다. 필수 값.';
COMMENT ON COLUMN app.story_topic.position IS '발행 토픽의 0 이상 순서다. written 의 최대 5 개는 부모 잠금 아래 application 에서 검사한다. 필수 값.';

-- DB-CNT-07 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:257
CREATE TABLE app.publish_receipt (
  id uuid NOT NULL,
  draft_id uuid NOT NULL,
  actor_id uuid NOT NULL,
  operation_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  expected_stored_version bigint NOT NULL,
  terminal_stored_version bigint NOT NULL,
  document_version bigint NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  published_at timestamptz(3) NOT NULL,
  CONSTRAINT db_cnt_07_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_cnt_07_2 CHECK (expected_stored_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cnt_07_3 CHECK (terminal_stored_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_cnt_07_4 CHECK (document_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_cnt_07_5 PRIMARY KEY (id),
  CONSTRAINT db_cnt_07_6 UNIQUE (draft_id),
  CONSTRAINT db_cnt_07_7 UNIQUE (actor_id,operation_id),
  CONSTRAINT db_cnt_07_8 UNIQUE (story_id),
  CONSTRAINT db_cnt_07_9 CHECK (terminal_stored_version=expected_stored_version+1)
);
COMMENT ON TABLE app.publish_receipt IS 'DB-CNT-07 초안 발행의 단일 성공 증거다. REQ-WRITE-006/007·NFR-003/007; CNT-003~007.';
COMMENT ON COLUMN app.publish_receipt.id IS 'receipt 와후속사건의 stableID 다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.draft_id IS '초안/작성자이며 복합 소유 FK 다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.actor_id IS '초안/작성자이며 복합 소유 FK 다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.operation_id IS '최초 발행 명령 ID 다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.request_fingerprint IS '고정명령 SHA-25632byte 다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.expected_stored_version IS '발행한 편집 가능 저장 version 이다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.terminal_stored_version IS '발행 종결 후 version 이며 expected+1 이다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.document_version IS '확정한 편집 version 이다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.story_id IS '확정 발행 결과다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.revision_id IS '확정 발행 결과다. 필수 값.';
COMMENT ON COLUMN app.publish_receipt.published_at IS 'story 와 같은 발행 처리 시각이다. 필수 값.';

-- DB-CNT-08 | AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md:277
CREATE TABLE app.document_reference (
  id uuid NOT NULL,
  draft_id uuid,
  revision_id uuid,
  occurrence_key text NOT NULL,
  kind varchar(16) NOT NULL,
  asset_id uuid,
  mentioned_user_id uuid,
  start_offset integer NOT NULL,
  end_offset integer,
  CONSTRAINT db_cnt_08_1 PRIMARY KEY (id),
  CONSTRAINT db_cnt_08_2 CHECK (num_nonnulls(draft_id,revision_id)=1),
  CONSTRAINT db_cnt_08_3 CHECK ((kind='image' AND asset_id IS NOT NULL AND mentioned_user_id IS NULL) OR (kind='mention' AND asset_id IS NULL AND mentioned_user_id IS NOT NULL)),
  CONSTRAINT db_cnt_08_4 CHECK (start_offset>=0 AND ((kind='image' AND end_offset IS NULL) OR (kind='mention' AND end_offset IS NOT NULL AND end_offset>start_offset))),
  CONSTRAINT db_cnt_08_5 CHECK (char_length(occurrence_key) BETWEEN 1 AND 128)
);
COMMENT ON TABLE app.document_reference IS 'DB-CNT-08 문서 안 사진/멘션의 검증된 occurrence 와 FK 를 보관한다. REQ-WRITE-001~004/006·READ-001/003·NFR-005; CNT-001/004~006·AST-004~006.';
COMMENT ON COLUMN app.document_reference.id IS '관계행 ID 다. 필수 값.';
COMMENT ON COLUMN app.document_reference.draft_id IS '정확히 한 문서 소유 FK 다. NULL 허용.';
COMMENT ON COLUMN app.document_reference.revision_id IS '정확히 한 문서 소유 FK 다. NULL 허용.';
COMMENT ON COLUMN app.document_reference.occurrence_key IS '문서 내 고유 위치 키이며 128ASCII 이하다. 필수 값.';
COMMENT ON COLUMN app.document_reference.kind IS 'image/mention 중 하나다. 필수 값.';
COMMENT ON COLUMN app.document_reference.asset_id IS 'kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.document_reference.mentioned_user_id IS 'kind 와 일치하는 FK 정확히 하나다. NULL 허용.';
COMMENT ON COLUMN app.document_reference.start_offset IS 'written은 UTF-16 위치, reference 이미지는 block index다. 별도 hero 참조는 occurrence_key=hero와 start_offset=0을 사용한다. 필수 값.';
COMMENT ON COLUMN app.document_reference.end_offset IS '멘션의 exclusive 끝이며 image 는 null 이다. NULL 허용.';

-- DB-COM-01 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:248
CREATE TABLE app.follow (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  target_kind varchar(16) NOT NULL,
  writer_id uuid,
  publication_id uuid,
  topic_id uuid,
  active boolean NOT NULL DEFAULT false,
  writer_email_enabled boolean NOT NULL DEFAULT false,
  followed_at timestamptz(3),
  CONSTRAINT db_com_01_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_01_2 PRIMARY KEY (id),
  CONSTRAINT db_com_01_3 CHECK ((target_kind='writer' AND publication_id IS NULL AND topic_id IS NULL AND writer_id IS NOT NULL) OR (target_kind='publication' AND publication_id IS NOT NULL AND topic_id IS NULL AND writer_id IS NULL) OR (target_kind='topic' AND publication_id IS NULL AND topic_id IS NOT NULL AND writer_id IS NULL)),
  CONSTRAINT db_com_01_4 CHECK (writer_id<>actor_id),
  CONSTRAINT db_com_01_5 CHECK (NOT writer_email_enabled OR (active AND target_kind='writer')),
  CONSTRAINT db_com_01_6 CHECK (active=(followed_at IS NOT NULL))
);
COMMENT ON TABLE app.follow IS 'DB-COM-01 세 종류 Follow와 작가 이메일 선택.';
COMMENT ON COLUMN app.follow.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.follow.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.follow.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.follow.updated_at IS '관계 명령 확정 시각. 필수 값.';
COMMENT ON COLUMN app.follow.target_kind IS 'writer/publication/topic. 필수 값.';
COMMENT ON COLUMN app.follow.writer_id IS 'AppUser FK. kind=writer에서만 필수. NULL 허용.';
COMMENT ON COLUMN app.follow.publication_id IS 'Publication FK. 해당 kind에서만 필수. NULL 허용.';
COMMENT ON COLUMN app.follow.topic_id IS 'Topic FK. 해당 kind에서만 필수. NULL 허용.';
COMMENT ON COLUMN app.follow.active IS '팔로우 여부. 필수 값.';
COMMENT ON COLUMN app.follow.writer_email_enabled IS '활성 writer 관계만 true 가능. 필수 값.';
COMMENT ON COLUMN app.follow.followed_at IS '새 팔로우 시각, 비활성 null. NULL 허용.';

-- DB-COM-02 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:276
CREATE TABLE app.mute (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  target_kind varchar(16) NOT NULL,
  writer_id uuid,
  publication_id uuid,
  active boolean NOT NULL DEFAULT false,
  CONSTRAINT db_com_02_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_02_2 PRIMARY KEY (id),
  CONSTRAINT db_com_02_3 CHECK ((target_kind='writer' AND publication_id IS NULL AND writer_id IS NOT NULL) OR (target_kind='publication' AND publication_id IS NOT NULL AND writer_id IS NULL))
);
COMMENT ON TABLE app.mute IS 'DB-COM-02 작가/Publication 개인 추천 제외.';
COMMENT ON COLUMN app.mute.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.mute.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.mute.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.mute.updated_at IS '관계 명령 확정 시각. 필수 값.';
COMMENT ON COLUMN app.mute.target_kind IS 'writer/publication. 필수 값.';
COMMENT ON COLUMN app.mute.writer_id IS 'AppUser FK. NULL 허용.';
COMMENT ON COLUMN app.mute.publication_id IS 'Publication FK. NULL 허용.';
COMMENT ON COLUMN app.mute.active IS '음소거 여부. 필수 값.';

-- DB-COM-03 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:301
CREATE TABLE app.block (
  actor_id uuid NOT NULL,
  writer_id uuid NOT NULL,
  active boolean NOT NULL DEFAULT false,
  version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_com_03_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_03_2 PRIMARY KEY (actor_id,writer_id),
  CONSTRAINT db_com_03_3 CHECK (actor_id<>writer_id)
);
COMMENT ON TABLE app.block IS 'DB-COM-03 개인 작가 차단.';
COMMENT ON COLUMN app.block.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.block.writer_id IS '차단 대상 AppUser FK. 필수 값.';
COMMENT ON COLUMN app.block.active IS '차단 여부. 필수 값.';
COMMENT ON COLUMN app.block.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.block.updated_at IS '마지막 명령 확정 시각. 필수 값.';

-- DB-COM-04 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:323
CREATE TABLE app.hidden_story (
  actor_id uuid NOT NULL,
  story_id uuid NOT NULL,
  active boolean NOT NULL DEFAULT false,
  version bigint NOT NULL DEFAULT 1,
  hide_operation_id uuid,
  scope_id uuid,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_com_04_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_04_2 PRIMARY KEY (actor_id,story_id),
  CONSTRAINT db_com_04_3 CHECK ((active AND hide_operation_id IS NOT NULL AND scope_id IS NOT NULL) OR (NOT active AND hide_operation_id IS NULL AND scope_id IS NULL))
);
COMMENT ON TABLE app.hidden_story IS 'DB-COM-04 Show less/Undo 상태.';
COMMENT ON COLUMN app.hidden_story.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.hidden_story.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.hidden_story.active IS '개인 숨김 여부. 필수 값.';
COMMENT ON COLUMN app.hidden_story.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.hidden_story.hide_operation_id IS '현재 hide의 명령 UUID. false면 null. NULL 허용.';
COMMENT ON COLUMN app.hidden_story.scope_id IS '현재 hide의 LIB-09 수명. false면 null. NULL 허용.';
COMMENT ON COLUMN app.hidden_story.updated_at IS '확정 시각. 필수 값.';

-- DB-COM-05 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:347
CREATE TABLE app.clap_contribution (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  target_kind varchar(8) NOT NULL,
  story_id uuid,
  list_id uuid,
  count smallint NOT NULL DEFAULT 0,
  version bigint NOT NULL DEFAULT 1,
  CONSTRAINT db_com_05_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_05_2 PRIMARY KEY (id),
  CONSTRAINT db_com_05_3 CHECK ((target_kind='story' AND list_id IS NULL AND story_id IS NOT NULL) OR (target_kind='list' AND list_id IS NOT NULL AND story_id IS NULL)),
  CONSTRAINT db_com_05_4 CHECK (count BETWEEN 0 AND 50)
);
COMMENT ON TABLE app.clap_contribution IS 'DB-COM-05 actor별 글/목록 박수 기여.';
COMMENT ON COLUMN app.clap_contribution.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.clap_contribution.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.clap_contribution.target_kind IS 'story/list. 필수 값.';
COMMENT ON COLUMN app.clap_contribution.story_id IS 'Story FK. NULL 허용.';
COMMENT ON COLUMN app.clap_contribution.list_id IS 'StoryList FK. NULL 허용.';
COMMENT ON COLUMN app.clap_contribution.count IS '본인 기여0..50. 필수 값.';
COMMENT ON COLUMN app.clap_contribution.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';

-- DB-COM-06 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:371
CREATE TABLE app.discussion (
  id uuid NOT NULL,
  target_kind varchar(8) NOT NULL,
  story_id uuid,
  list_id uuid,
  state varchar(8) NOT NULL DEFAULT 'open',
  version bigint NOT NULL DEFAULT 1,
  responses_version bigint NOT NULL DEFAULT 0,
  reference_missing_roots integer NOT NULL DEFAULT 0,
  reference_evidence text,
  CONSTRAINT db_com_06_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_06_2 CHECK (responses_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_com_06_3 CHECK (reference_missing_roots >= 0),
  CONSTRAINT db_com_06_4 PRIMARY KEY (id),
  CONSTRAINT db_com_06_5 CHECK ((target_kind='story' AND list_id IS NULL AND story_id IS NOT NULL) OR (target_kind='list' AND list_id IS NOT NULL AND story_id IS NULL)),
  CONSTRAINT db_com_06_6 CHECK (state IN ('open','closed','hidden')),
  CONSTRAINT db_com_06_7 CHECK (reference_missing_roots=0 OR reference_evidence IS NOT NULL)
);
COMMENT ON TABLE app.discussion IS 'DB-COM-06 글/목록의 토론 상태와 조회 변화 버전.';
COMMENT ON COLUMN app.discussion.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.discussion.target_kind IS 'story/list. 필수 값.';
COMMENT ON COLUMN app.discussion.story_id IS 'Story FK. NULL 허용.';
COMMENT ON COLUMN app.discussion.list_id IS 'StoryList FK. NULL 허용.';
COMMENT ON COLUMN app.discussion.state IS 'open/closed/hidden. 필수 값.';
COMMENT ON COLUMN app.discussion.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.discussion.responses_version IS '응답/반응/숨김 변경마다 증가하는 조회 버전. 필수 값.';
COMMENT ON COLUMN app.discussion.reference_missing_roots IS '검증 보관자료의 미수록 root 표시 수. 실제 count와 별도. 필수 값.';
COMMENT ON COLUMN app.discussion.reference_evidence IS '보관 seed 근거ID. 실제 신규는null. NULL 허용.';

-- DB-COM-07 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:397
CREATE TABLE app.response (
  id uuid NOT NULL,
  discussion_id uuid NOT NULL,
  author_id uuid NOT NULL,
  parent_id uuid,
  body text,
  deleted boolean NOT NULL DEFAULT false,
  hidden boolean NOT NULL DEFAULT false,
  relevance integer NOT NULL DEFAULT 0,
  reference_display jsonb NOT NULL DEFAULT '{}',
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  edited_at timestamptz(3),
  CONSTRAINT db_com_07_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_07_2 PRIMARY KEY (id),
  CONSTRAINT db_com_07_3 UNIQUE (discussion_id,id),
  CONSTRAINT db_com_07_4 CHECK (parent_id<>id),
  CONSTRAINT db_com_07_5 CHECK ((deleted AND body IS NULL AND NOT hidden AND NOT (reference_display ? 'baselineClaps')) OR (NOT deleted AND body IS NOT NULL AND length(btrim(body))>0 AND app.utf16_length(body)<=5000)),
  CONSTRAINT db_com_07_6 CHECK (app.json_object_keys_valid(reference_display, ARRAY['dateLabel','excerptOnly','baselineClaps','evidenceRef']::text[], ARRAY[]::text[], 4096)),
  CONSTRAINT db_com_07_7 CHECK (reference_display='{}'::jsonb OR reference_display ? 'evidenceRef'),
  CONSTRAINT db_com_07_8 CHECK (app.reference_metadata_valid(reference_display,'response'))
);
COMMENT ON TABLE app.response IS 'DB-COM-07 댓글·답글·삭제 자리와 보관 표시.';
COMMENT ON COLUMN app.response.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.response.discussion_id IS 'Discussion FK. 필수 값.';
COMMENT ON COLUMN app.response.author_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.response.parent_id IS '같은 discussion Response FK, root는null. NULL 허용.';
COMMENT ON COLUMN app.response.body IS 'trim한 본문. 원시 요청5000UTF-16 검사 후 저장. deleted면null. NULL 허용.';
COMMENT ON COLUMN app.response.deleted IS '삭제 자리. 필수 값.';
COMMENT ON COLUMN app.response.hidden IS '개별 숨김. 전체 discussion 상태와 별개. 필수 값.';
COMMENT ON COLUMN app.response.relevance IS '현재 FE의 정수 정렬값. 신규0, import 값은 int32 범위·근거 필요. 새 추천 점수 계산 아님. 필수 값.';
COMMENT ON COLUMN app.response.reference_display IS 'dateLabel/excerptOnly/baselineClaps/evidence만 허용,4KiB이하. 필수 값.';
COMMENT ON COLUMN app.response.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.response.created_at IS '원래 작성 시각. 수정으로 정렬시각 변경 없음. 필수 값.';
COMMENT ON COLUMN app.response.edited_at IS '본문 편집 시각, 처음null. NULL 허용.';

-- DB-COM-08 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:426
CREATE TABLE app.response_quote (
  response_id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  representation varchar(16) NOT NULL,
  start_utf16 integer NOT NULL,
  end_utf16 integer NOT NULL,
  text text NOT NULL,
  CONSTRAINT db_com_08_1 PRIMARY KEY (response_id),
  CONSTRAINT db_com_08_2 CHECK (representation IN ('body','elementary','middle','high','adult')),
  CONSTRAINT db_com_08_3 CHECK (start_utf16>=0 AND end_utf16>start_utf16)
);
COMMENT ON TABLE app.response_quote IS 'DB-COM-08 응답 생성 당시 구절. 개인 highlight와 별개.';
COMMENT ON COLUMN app.response_quote.response_id IS 'Response PK/FK. 필수 값.';
COMMENT ON COLUMN app.response_quote.story_id IS '토론 대상 Story FK. 필수 값.';
COMMENT ON COLUMN app.response_quote.revision_id IS 'Story의 PublishedRevision FK. 필수 값.';
COMMENT ON COLUMN app.response_quote.representation IS 'body 또는 기존4수준. 필수 값.';
COMMENT ON COLUMN app.response_quote.start_utf16 IS '0 이상 시작. 필수 값.';
COMMENT ON COLUMN app.response_quote.end_utf16 IS '배타 끝, start보다 큼. 필수 값.';
COMMENT ON COLUMN app.response_quote.text IS '정확한 본문 substring. 필수 값.';

-- DB-COM-09 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:450
CREATE TABLE app.response_reaction (
  actor_id uuid NOT NULL,
  response_id uuid NOT NULL,
  active boolean NOT NULL DEFAULT false,
  version bigint NOT NULL DEFAULT 1,
  CONSTRAINT db_com_09_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_com_09_2 PRIMARY KEY (actor_id,response_id)
);
COMMENT ON TABLE app.response_reaction IS 'DB-COM-09 타인 응답에 대한 단일 반응.';
COMMENT ON COLUMN app.response_reaction.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.response_reaction.response_id IS 'Response FK. 필수 값.';
COMMENT ON COLUMN app.response_reaction.active IS '본인 반응 여부. 필수 값.';
COMMENT ON COLUMN app.response_reaction.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';

-- DB-COM-10 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:471
CREATE TABLE app.report (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  operation_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  target_kind varchar(8) NOT NULL,
  story_id uuid,
  writer_id uuid,
  list_id uuid,
  response_id uuid,
  discussion_id uuid,
  reason varchar(16) NOT NULL,
  details text NOT NULL DEFAULT '',
  also_block boolean NOT NULL DEFAULT false,
  blocked_writer_id uuid,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_com_10_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_com_10_2 PRIMARY KEY (id),
  CONSTRAINT db_com_10_3 UNIQUE (actor_id,operation_id),
  CONSTRAINT db_com_10_4 CHECK ((target_kind='story' AND list_id IS NULL AND response_id IS NULL AND story_id IS NOT NULL AND writer_id IS NULL) OR (target_kind='writer' AND list_id IS NULL AND response_id IS NULL AND story_id IS NULL AND writer_id IS NOT NULL) OR (target_kind='list' AND list_id IS NOT NULL AND response_id IS NULL AND story_id IS NULL AND writer_id IS NULL) OR (target_kind='response' AND list_id IS NULL AND response_id IS NOT NULL AND story_id IS NULL AND writer_id IS NULL)),
  CONSTRAINT db_com_10_5 CHECK ((target_kind='response')=(discussion_id IS NOT NULL)),
  CONSTRAINT db_com_10_6 CHECK (reason IN ('spam','harassment','rulesViolation','aiGenerated')),
  CONSTRAINT db_com_10_7 CHECK (app.utf16_length(details) BETWEEN 0 AND 2000),
  CONSTRAINT db_com_10_8 CHECK (also_block=(blocked_writer_id IS NOT NULL)),
  CONSTRAINT db_com_10_9 CHECK (blocked_writer_id<>actor_id)
);
COMMENT ON TABLE app.report IS 'DB-COM-10 신고 원본·확정 결과·선택 차단의 당시 근거.';
COMMENT ON COLUMN app.report.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.report.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.report.operation_id IS 'actor안의신고명령ID. 필수 값.';
COMMENT ON COLUMN app.report.request_fingerprint IS '32byteSHA-256. 필수 값.';
COMMENT ON COLUMN app.report.target_kind IS 'story/writer/list/response. 필수 값.';
COMMENT ON COLUMN app.report.story_id IS '종류와 일치하는 실제 대상 FK. NULL 허용.';
COMMENT ON COLUMN app.report.writer_id IS '종류와 일치하는 실제 대상 FK. NULL 허용.';
COMMENT ON COLUMN app.report.list_id IS '종류와 일치하는 실제 대상 FK. NULL 허용.';
COMMENT ON COLUMN app.report.response_id IS '종류와 일치하는 실제 대상 FK. NULL 허용.';
COMMENT ON COLUMN app.report.discussion_id IS 'response신고만필수,해당Response와같은Discussion. NULL 허용.';
COMMENT ON COLUMN app.report.reason IS 'spam/harassment/rulesViolation/aiGenerated. 필수 값.';
COMMENT ON COLUMN app.report.details IS '원시<=2000UTF-16.선택입력기본빈문자열;임의trim안함. 필수 값.';
COMMENT ON COLUMN app.report.also_block IS '사용자가제출한차단선택. 필수 값.';
COMMENT ON COLUMN app.report.blocked_writer_id IS '그신고에서확정한작가ID.AppUserFK. NULL 허용.';
COMMENT ON COLUMN app.report.created_at IS '접수확정시각. 필수 값.';

-- DB-LIB-01 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:15
CREATE TABLE app.story_list (
  id uuid NOT NULL,
  owner_user_id uuid,
  owner_publication_id uuid,
  kind varchar(8) NOT NULL,
  name text,
  name_key text COLLATE "C",
  description text,
  visibility varchar(8) NOT NULL DEFAULT 'public',
  version bigint NOT NULL DEFAULT 1,
  metadata_version bigint NOT NULL DEFAULT 1,
  composition_version bigint NOT NULL DEFAULT 1,
  public_epoch bigint NOT NULL DEFAULT 1,
  reference_display jsonb NOT NULL DEFAULT '{}',
  deleted_at timestamptz(3),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_lib_01_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_01_2 CHECK (metadata_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_01_3 CHECK (composition_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_01_4 CHECK (public_epoch BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_01_5 CHECK (updated_at >= created_at),
  CONSTRAINT db_lib_01_6 PRIMARY KEY (id),
  CONSTRAINT db_lib_01_7 CHECK (num_nonnulls(owner_user_id,owner_publication_id)=1),
  CONSTRAINT db_lib_01_8 CHECK (kind IN ('reading','custom')),
  CONSTRAINT db_lib_01_9 CHECK (visibility IN ('public','private')),
  CONSTRAINT db_lib_01_10 CHECK ((deleted_at IS NULL AND num_nonnulls(name,name_key,description)=3) OR (deleted_at IS NOT NULL AND num_nonnulls(name,name_key,description)=0 AND reference_display='{}'::jsonb)),
  CONSTRAINT db_lib_01_11 CHECK (kind<>'reading' OR (owner_user_id IS NOT NULL AND visibility='private' AND deleted_at IS NULL AND name='읽기 목록' AND description='')),
  CONSTRAINT db_lib_01_12 CHECK (char_length(name) BETWEEN 1 AND 60),
  CONSTRAINT db_lib_01_13 CHECK (char_length(description) BETWEEN 0 AND 280),
  CONSTRAINT db_lib_01_14 CHECK (kind<>'custom' OR name_key NOT IN ('읽기 목록','reading list')),
  CONSTRAINT db_lib_01_15 CHECK (app.json_object_keys_valid(reference_display, ARRAY['publishedLabel','capturedStoryCount','baselineSaves','baselineClaps','evidenceRef']::text[], ARRAY[]::text[], 4096)),
  CONSTRAINT db_lib_01_16 CHECK (reference_display='{}'::jsonb OR reference_display ?& ARRAY['publishedLabel','capturedStoryCount','baselineSaves','baselineClaps','evidenceRef']),
  CONSTRAINT db_lib_01_17 CHECK (app.reference_metadata_valid(reference_display,'list')),
  CONSTRAINT db_lib_01_18 CHECK (name=normalize(name,NFC) AND description=normalize(description,NFC))
);
COMMENT ON TABLE app.story_list IS 'DB-LIB-01 개인/Publication 목록 원본. reading은 고정 private다.';
COMMENT ON COLUMN app.story_list.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.story_list.owner_user_id IS '개인 소유 AppUser FK. Publication 소유와 XOR다. NULL 허용.';
COMMENT ON COLUMN app.story_list.owner_publication_id IS 'Publication FK. 관리 권한을 뜻하지 않는다. NULL 허용.';
COMMENT ON COLUMN app.story_list.kind IS 'reading/custom 허용. 필수 값.';
COMMENT ON COLUMN app.story_list.name IS '활성 이름: NFC·trim·ECMAScript 공백 통합, 1..60 codepoint. 삭제 시 null. NULL 허용.';
COMMENT ON COLUMN app.story_list.name_key IS 'name의 locale 독립 Unicode 소문자 파생값. DB C 비교, 삭제 시 null. NULL 허용.';
COMMENT ON COLUMN app.story_list.description IS 'NFC, 0..280 codepoint. 공백/줄바꿈 보존. 활성 미설정은 빈 문자열, 삭제 시 null. NULL 허용.';
COMMENT ON COLUMN app.story_list.visibility IS 'public/private 허용. 필수 값.';
COMMENT ON COLUMN app.story_list.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.story_list.metadata_version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.story_list.composition_version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.story_list.public_epoch IS 'private 전환/삭제마다 증가하는 공개 수명. 1 이상. 필수 값.';
COMMENT ON COLUMN app.story_list.reference_display IS '보관 publishedLabel/capturedStoryCount/baselineSaves/baselineClaps/evidenceRef만 허용. 신규 목록은 빈 객체. 아래 검증 적용. 필수 값.';
COMMENT ON COLUMN app.story_list.deleted_at IS '전체 삭제 확정 시각. 복원 없음. NULL 허용.';
COMMENT ON COLUMN app.story_list.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.story_list.updated_at IS '마지막 실제 내용 변경 시각이다. 필수 값.';

-- DB-LIB-02 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:48
CREATE TABLE app.list_item (
  list_id uuid NOT NULL,
  story_id uuid NOT NULL,
  incarnation uuid NOT NULL,
  position integer NOT NULL,
  note text,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_lib_02_1 CHECK (position >= 0),
  CONSTRAINT db_lib_02_2 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_02_3 CHECK (updated_at >= created_at),
  CONSTRAINT db_lib_02_4 PRIMARY KEY (list_id,story_id),
  CONSTRAINT db_lib_02_5 UNIQUE (incarnation),
  CONSTRAINT db_lib_02_6 UNIQUE (list_id,position) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT db_lib_02_7 CHECK (octet_length(note)<=32768 AND note=normalize(note,NFC))
);
COMMENT ON TABLE app.list_item IS 'DB-LIB-02 목록 소속·순서·메모의 단일 원본.';
COMMENT ON COLUMN app.list_item.list_id IS 'StoryList FK. 필수 값.';
COMMENT ON COLUMN app.list_item.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.list_item.incarnation IS '해당 추가/복구가 만든 새 UUID. 재사용 금지. 필수 값.';
COMMENT ON COLUMN app.list_item.position IS '목록 내 0부터 시작하는 연속 위치. 필수 값.';
COMMENT ON COLUMN app.list_item.note IS 'NFC 메모. whitespace-only 제출은 null. UTF-8 32768bytes 이하. NULL 허용.';
COMMENT ON COLUMN app.list_item.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.list_item.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.list_item.updated_at IS '마지막 실제 내용 변경 시각이다. 필수 값.';

-- DB-LIB-03 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:73
CREATE TABLE app.saved_list (
  saver_id uuid NOT NULL,
  list_id uuid NOT NULL,
  active boolean NOT NULL DEFAULT false,
  saved_public_epoch bigint,
  saved_at timestamptz(3),
  version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_lib_03_1 CHECK (saved_public_epoch BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_03_2 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_03_3 PRIMARY KEY (saver_id,list_id),
  CONSTRAINT db_lib_03_4 CHECK ((active AND saved_public_epoch IS NOT NULL AND saved_at IS NOT NULL) OR (NOT active AND saved_public_epoch IS NULL AND saved_at IS NULL))
);
COMMENT ON TABLE app.saved_list IS 'DB-LIB-03 타인 목록을 저장한 개인 참조와 최소 세대.';
COMMENT ON COLUMN app.saved_list.saver_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.saved_list.list_id IS 'StoryList FK. 필수 값.';
COMMENT ON COLUMN app.saved_list.active IS '사용자가 저장한 의도. 필수 값.';
COMMENT ON COLUMN app.saved_list.saved_public_epoch IS '그 저장이 확인한 list.public_epoch. 미저장은 null. NULL 허용.';
COMMENT ON COLUMN app.saved_list.saved_at IS 'false→true 실제 저장 시각. 해제 시 null. NULL 허용.';
COMMENT ON COLUMN app.saved_list.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.saved_list.updated_at IS '변경 시각. 필수 값.';

-- DB-LIB-04 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:97
CREATE TABLE app.list_item_removal (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  operation_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  scope_id uuid NOT NULL,
  list_id uuid NOT NULL,
  story_id uuid NOT NULL,
  removed_incarnation uuid NOT NULL,
  state varchar(16) NOT NULL,
  note_snapshot text,
  previous_story_id uuid,
  next_story_id uuid,
  original_index integer,
  applied_version bigint NOT NULL,
  restored_incarnation uuid,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_lib_04_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_lib_04_2 CHECK (applied_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_04_3 PRIMARY KEY (id),
  CONSTRAINT db_lib_04_4 UNIQUE (actor_id,operation_id),
  CONSTRAINT db_lib_04_5 CHECK (state IN ('active','restored','invalidated','ended')),
  CONSTRAINT db_lib_04_6 CHECK ((state='active' AND original_index IS NOT NULL AND original_index>=0) OR (state<>'active' AND num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index)=0)),
  CONSTRAINT db_lib_04_7 CHECK ((state='restored')=(restored_incarnation IS NOT NULL)),
  CONSTRAINT db_lib_04_8 CHECK (octet_length(note_snapshot)<=32768)
);
COMMENT ON TABLE app.list_item_removal IS 'DB-LIB-04 특정 제거의 원복 자료와 최소 명령 근거.';
COMMENT ON COLUMN app.list_item_removal.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.operation_id IS '최초 remove 명령. actor와 unique. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.request_fingerprint IS '정규화 명령 SHA-25632byte. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.scope_id IS 'LIB-09 FK. Undo 없는 remove는 SYS receipt만 사용. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.list_id IS 'StoryList FK. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.removed_incarnation IS '제거된 항목 UUID. 행 삭제 후 증거이므로 item FK 아님. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.state IS 'active/restored/invalidated/ended. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.note_snapshot IS '원래 note. 무메모도 null. active 외에는 null. NULL 허용.';
COMMENT ON COLUMN app.list_item_removal.previous_story_id IS '제거 당시 앞 항목 Story FK. 없으면 null. NULL 허용.';
COMMENT ON COLUMN app.list_item_removal.next_story_id IS '제거 당시 뒤 항목 Story FK. 없으면 null. NULL 허용.';
COMMENT ON COLUMN app.list_item_removal.original_index IS '제거 당시 위치. active만 0 이상. NULL 허용.';
COMMENT ON COLUMN app.list_item_removal.applied_version IS 'remove 당시 목록 전체 version. 필수 값.';
COMMENT ON COLUMN app.list_item_removal.restored_incarnation IS '복구 결과 항목 UUID. restored일 때만 필수. NULL 허용.';
COMMENT ON COLUMN app.list_item_removal.created_at IS '제거 확정 시각. 필수 값.';

-- DB-LIB-05 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:130
CREATE TABLE app.highlight (
  id uuid NOT NULL,
  owner_id uuid NOT NULL,
  story_id uuid NOT NULL,
  revision_id uuid NOT NULL,
  representation varchar(16) NOT NULL,
  start_utf16 integer NOT NULL,
  end_utf16 integer NOT NULL,
  quote text NOT NULL,
  title_snapshot text NOT NULL,
  author_name_snapshot text NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_lib_05_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_05_2 PRIMARY KEY (id),
  CONSTRAINT db_lib_05_3 CHECK (representation IN ('body','elementary','middle','high','adult')),
  CONSTRAINT db_lib_05_4 CHECK (start_utf16>=0 AND end_utf16>start_utf16),
  CONSTRAINT db_lib_05_5 UNIQUE (owner_id,story_id,revision_id,representation,start_utf16,end_utf16)
);
COMMENT ON TABLE app.highlight IS 'DB-LIB-05 본인 구절·저장 당시 표시 원본.';
COMMENT ON COLUMN app.highlight.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.highlight.owner_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.highlight.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.highlight.revision_id IS '같은 Story PublishedRevision FK. 필수 값.';
COMMENT ON COLUMN app.highlight.representation IS 'body/elementary/middle/high/adult. 필수 값.';
COMMENT ON COLUMN app.highlight.start_utf16 IS 'UTF-16 시작, 0 이상. 필수 값.';
COMMENT ON COLUMN app.highlight.end_utf16 IS '배타 끝, start보다 큼. 필수 값.';
COMMENT ON COLUMN app.highlight.quote IS '해당 표현 substring과 정확히 같은 원문. 상한은 content 표현 길이. 필수 값.';
COMMENT ON COLUMN app.highlight.title_snapshot IS '서버에서 확인한 저장 당시 제목. 필수 값.';
COMMENT ON COLUMN app.highlight.author_name_snapshot IS '서버에서 확인한 저장 당시 작가명. 필수 값.';
COMMENT ON COLUMN app.highlight.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.highlight.created_at IS '최초 저장 시각. 같은 범위 반복 저장은 유지. 필수 값.';

-- DB-LIB-06 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:159
CREATE TABLE app.reading_history (
  user_id uuid NOT NULL,
  story_id uuid NOT NULL,
  visit_id uuid NOT NULL,
  visited_at timestamptz(3) NOT NULL,
  clear_generation bigint NOT NULL,
  story_boundary_version bigint NOT NULL,
  CONSTRAINT db_lib_06_1 CHECK (clear_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_lib_06_2 CHECK (story_boundary_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_06_3 PRIMARY KEY (user_id,story_id)
);
COMMENT ON TABLE app.reading_history IS 'DB-LIB-06 계정·글별 최신 활성 방문.';
COMMENT ON COLUMN app.reading_history.user_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.reading_history.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.reading_history.visit_id IS '현재 최종 방문의 operation UUID. 필수 값.';
COMMENT ON COLUMN app.reading_history.visited_at IS '서명된 방문 문맥의 서버 관측 시각. 필수 값.';
COMMENT ON COLUMN app.reading_history.clear_generation IS '해당 방문의 사용자 clear 세대, 0 이상. 필수 값.';
COMMENT ON COLUMN app.reading_history.story_boundary_version IS '해당 확정 후 글별 경계 version, 1 이상. 필수 값.';

-- DB-LIB-07 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:182
CREATE TABLE app.library_user_state (
  user_id uuid NOT NULL,
  highlight_collection_version bigint NOT NULL DEFAULT 0,
  history_collection_version bigint NOT NULL DEFAULT 0,
  history_clear_generation bigint NOT NULL DEFAULT 0,
  CONSTRAINT db_lib_07_1 CHECK (highlight_collection_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_lib_07_2 CHECK (history_collection_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_lib_07_3 CHECK (history_clear_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_lib_07_4 PRIMARY KEY (user_id)
);
COMMENT ON TABLE app.library_user_state IS 'DB-LIB-07 빈 집합에도 남는 개인 집합/clear 경계.';
COMMENT ON COLUMN app.library_user_state.user_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.library_user_state.highlight_collection_version IS '강조 집합 버전. 무행 가상값0. 필수 값.';
COMMENT ON COLUMN app.library_user_state.history_collection_version IS '이력 집합 버전. 쓰기/clear에 증가. 필수 값.';
COMMENT ON COLUMN app.library_user_state.history_clear_generation IS '전체 삭제 전후 판정. clear에서만 증가. 필수 값.';

-- DB-LIB-08 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:203
CREATE TABLE app.history_story_boundary (
  user_id uuid NOT NULL,
  story_id uuid NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  last_operation_id uuid NOT NULL,
  CONSTRAINT db_lib_08_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_08_2 PRIMARY KEY (user_id,story_id)
);
COMMENT ON TABLE app.history_story_boundary IS 'DB-LIB-08 삭제 후에도 남는 글별 방문 CAS.';
COMMENT ON COLUMN app.history_story_boundary.user_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.history_story_boundary.story_id IS 'Story FK. 제목/본문을 복사하지 않는다. 필수 값.';
COMMENT ON COLUMN app.history_story_boundary.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.history_story_boundary.last_operation_id IS '마지막 visit/delete 명령 ID. 필수 값.';

-- DB-LIB-09 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:224
CREATE TABLE app.library_undo_scope (
  id uuid NOT NULL,
  actor_id uuid NOT NULL,
  auth_session_id uuid NOT NULL,
  state varchar(8) NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ended_at timestamptz(3),
  CONSTRAINT db_lib_09_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_lib_09_2 PRIMARY KEY (id),
  CONSTRAINT db_lib_09_3 UNIQUE (id,actor_id),
  CONSTRAINT db_lib_09_4 CHECK (state IN ('active','ended')),
  CONSTRAINT db_lib_09_5 CHECK ((state='ended')=(ended_at IS NOT NULL))
);
COMMENT ON TABLE app.library_undo_scope IS 'DB-LIB-09 기존 FE scope의 서버 종결 경계. 새 제품 세션 아님.';
COMMENT ON COLUMN app.library_undo_scope.id IS '클라이언트가 작업 수명 시작 시 생성한 UUID v4다. 소유권은 JWT와 서버 최초 결속으로 검증한다. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.actor_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.auth_session_id IS '검증 JWT session_id. Auth 관리표 FK로 세션 삭제와 cascade하지 않는다. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.state IS 'active/ended. ended 종결. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.version IS '단조 증가 저장 버전이며 1..9007199254740991이다. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.created_at IS 'scope 최초 수신 시각. 필수 값.';
COMMENT ON COLUMN app.library_undo_scope.ended_at IS '종결 시각. active는 null. NULL 허용.';

-- DB-MEM-01 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:27
CREATE TABLE app.product_offer (
  id uuid NOT NULL,
  provider varchar(8) NOT NULL,
  environment varchar(16) NOT NULL,
  app_identifier varchar(255) NOT NULL,
  product_id varchar(255) NOT NULL,
  base_plan_id varchar(255),
  store_offer_id varchar(255),
  tier varchar(8) NOT NULL,
  period varchar(8) NOT NULL,
  subscription_group_id varchar(255),
  mapping_version bigint NOT NULL DEFAULT 1,
  sale_enabled boolean NOT NULL DEFAULT false,
  configuration_ref varchar(512) NOT NULL,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_01_1 CHECK (mapping_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_mem_01_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_01_3 PRIMARY KEY (id),
  CONSTRAINT db_mem_01_4 CHECK (provider IN ('apple','google')),
  CONSTRAINT db_mem_01_5 CHECK (environment IN ('sandbox','production')),
  CONSTRAINT db_mem_01_6 CHECK (tier IN ('member','friend')),
  CONSTRAINT db_mem_01_7 CHECK (period IN ('monthly','annually')),
  CONSTRAINT db_mem_01_8 UNIQUE (id,provider,environment),
  CONSTRAINT db_mem_01_9 CHECK ((provider='apple' AND subscription_group_id IS NOT NULL AND base_plan_id IS NULL AND store_offer_id IS NULL) OR (provider='google' AND base_plan_id IS NOT NULL AND subscription_group_id IS NULL)),
  CONSTRAINT db_mem_01_10 CHECK (provider ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_11 CHECK (environment ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_12 CHECK (app_identifier ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_13 CHECK (product_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_14 CHECK (base_plan_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_15 CHECK (store_offer_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_16 CHECK (tier ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_17 CHECK (period ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_18 CHECK (subscription_group_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_01_19 CHECK (configuration_ref ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.product_offer IS 'DB-MEM-01 역할: 검증 가능한 앱 상품·기간 매핑의 버전 원본. membership 소유, REQ-MEM-001~003/008/012, API-MEM-001/003/004. 지역별 표시 가격의 원본은 OS 상품 조회이며 이 행에 fixture 가격을 넣지 않는다.';
COMMENT ON COLUMN app.product_offer.id IS '불변 매핑 버전 식별자다. 필수 값.';
COMMENT ON COLUMN app.product_offer.provider IS 'apple 또는 google이다. 필수 값.';
COMMENT ON COLUMN app.product_offer.environment IS 'sandbox 또는 production이다. 필수 값.';
COMMENT ON COLUMN app.product_offer.app_identifier IS '검증 대상 bundle ID 또는 package name이다. 필수 값.';
COMMENT ON COLUMN app.product_offer.product_id IS '공급자가 등록한 상품 ID다. 필수 값.';
COMMENT ON COLUMN app.product_offer.base_plan_id IS 'Google 월/연 base plan ID이며 Apple은 null이다. NULL 허용.';
COMMENT ON COLUMN app.product_offer.store_offer_id IS 'Google 선택 offer ID이며 기본 판매는 null이다. NULL 허용.';
COMMENT ON COLUMN app.product_offer.tier IS 'member 또는 friend다. 필수 값.';
COMMENT ON COLUMN app.product_offer.period IS 'monthly 또는 annually다. 필수 값.';
COMMENT ON COLUMN app.product_offer.subscription_group_id IS 'Apple 구독 group이며 Google은 null이다. NULL 허용.';
COMMENT ON COLUMN app.product_offer.mapping_version IS '공급자 매핑의 공개 버전이다. 필수 값.';
COMMENT ON COLUMN app.product_offer.sale_enabled IS '설정 검증 후 신규 판매 노출 여부다. 필수 값.';
COMMENT ON COLUMN app.product_offer.configuration_ref IS '비밀이 없는 설정 검증 근거다. 필수 값.';
COMMENT ON COLUMN app.product_offer.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.product_offer.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-02 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:73
CREATE TABLE app.purchase_operation (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  offer_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  expected_entitlement_version bigint NOT NULL,
  state varchar(24) NOT NULL DEFAULT 'prepared',
  displayed_currency char(3) NOT NULL,
  displayed_amount numeric(24,9) NOT NULL,
  display_locale varchar(64) NOT NULL,
  storefront varchar(64) NOT NULL,
  proof_digest bytea,
  proof_ciphertext bytea,
  subscription_id uuid,
  result_transaction_id uuid,
  confirmed_at timestamptz(3),
  rejection_code varchar(64),
  version bigint NOT NULL DEFAULT 1,
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_02_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_mem_02_2 CHECK (expected_entitlement_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_mem_02_3 CHECK (octet_length(proof_digest) = 32),
  CONSTRAINT db_mem_02_4 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_mem_02_5 CHECK (attempts >= 0),
  CONSTRAINT db_mem_02_6 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_02_7 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_mem_02_8 PRIMARY KEY (id),
  CONSTRAINT db_mem_02_9 UNIQUE (id,user_id),
  CONSTRAINT db_mem_02_10 CHECK (state IN ('prepared','verifying','pending','unknown','scheduled','confirmed','rejected')),
  CONSTRAINT db_mem_02_11 CHECK (num_nonnulls(result_transaction_id,confirmed_at) IN (0,2)),
  CONSTRAINT db_mem_02_12 CHECK ((state='confirmed')=(result_transaction_id IS NOT NULL) AND (state<>'confirmed' OR subscription_id IS NOT NULL)),
  CONSTRAINT db_mem_02_13 CHECK (state<>'scheduled' OR (subscription_id IS NOT NULL AND result_transaction_id IS NULL)),
  CONSTRAINT db_mem_02_14 CHECK ((state='rejected')=(rejection_code IS NOT NULL)),
  CONSTRAINT db_mem_02_15 CHECK (displayed_amount>=0 AND displayed_currency ~ '^[A-Z]{3}$'),
  CONSTRAINT db_mem_02_16 CHECK (octet_length(proof_ciphertext)<=327680),
  CONSTRAINT db_mem_02_17 CHECK (char_length(display_locale) BETWEEN 1 AND 64),
  CONSTRAINT db_mem_02_18 CHECK (char_length(storefront) BETWEEN 1 AND 64),
  CONSTRAINT db_mem_02_19 CHECK (displayed_currency ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_02_20 CHECK (display_locale ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_02_21 CHECK (storefront ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.purchase_operation IS 'DB-MEM-02 역할: 구매 의도·불명 결과·그 의도에 대한 확정 결과. REQ-MEM-003~008/010, API-MEM-003~005. client `operationId`는 이 표의 id이며 user+id 확인을 항상 한다.';
COMMENT ON COLUMN app.purchase_operation.id IS '최초 전송에 고정한 구매 명령 ID다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.user_id IS '준비를 승인한 AppUser다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.offer_id IS '선택한 불변 매핑 버전이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.request_fingerprint IS 'user·명령·offer·기대 자격 version·표시 조건을 결속한다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.expected_entitlement_version IS '준비 승인 전 조회한 version이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.state IS 'prepared/verifying/pending/unknown/scheduled/confirmed/rejected다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.displayed_currency IS 'OS에서 조회해 표시한 통화의 대조 snapshot이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.displayed_amount IS 'OS 표시 decimal 금액이며 검증된 실제 청구액이 아니다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.display_locale IS '해당 OS 표시 locale이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.storefront IS 'OS가 보고한 storefront/region의 불투명 코드다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.proof_digest IS '처음 제출한 증거의 identity digest다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.proof_ciphertext IS '검증 전 증거의 암호화 전문이며 원문256KiB/암호문320KiB 이하다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.subscription_id IS '검증으로 연결된 동일 계정 구독이다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.result_transaction_id IS '실제 선택 효력이 확인된 경제적 거래다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.confirmed_at IS '연결 거래의 first_verified_at과 같은 canonical 확정 시각이다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.rejection_code IS '확정 거절의 안전한 사유다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.version IS '시도 상태 변경의 버전이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.purchase_operation.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.purchase_operation.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-03 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:161
CREATE TABLE app.verified_transaction (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  subscription_id uuid NOT NULL,
  provider varchar(8) NOT NULL,
  environment varchar(16) NOT NULL,
  provider_transaction_id varchar(255) NOT NULL,
  offer_id uuid NOT NULL,
  origin_operation_id uuid,
  purchased_at timestamptz(3),
  period_start timestamptz(3),
  period_end timestamptz(3),
  amount numeric(24,9),
  currency char(3),
  amount_source varchar(24),
  evidence_digest bytea NOT NULL,
  first_verified_at timestamptz(3) NOT NULL,
  last_verified_at timestamptz(3) NOT NULL,
  revoked_at timestamptz(3),
  revocation_kind varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_03_1 CHECK (octet_length(evidence_digest) = 32),
  CONSTRAINT db_mem_03_2 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_03_3 PRIMARY KEY (id),
  CONSTRAINT db_mem_03_4 CHECK (provider IN ('apple','google')),
  CONSTRAINT db_mem_03_5 CHECK (environment IN ('sandbox','production')),
  CONSTRAINT db_mem_03_6 UNIQUE (id,user_id),
  CONSTRAINT db_mem_03_7 UNIQUE (provider,environment,provider_transaction_id),
  CONSTRAINT db_mem_03_8 CHECK (num_nonnulls(amount,currency,amount_source) IN (0,3)),
  CONSTRAINT db_mem_03_9 CHECK (amount>=0 AND currency ~ '^[A-Z]{3}$' AND period_start<period_end AND last_verified_at>=first_verified_at),
  CONSTRAINT db_mem_03_10 CHECK (provider ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_03_11 CHECK (environment ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_03_12 CHECK (provider_transaction_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_03_13 CHECK (currency ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_03_14 CHECK (amount_source ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.verified_transaction IS 'DB-MEM-03 역할: 서명/공급자 API로 검증된 경제적 거래와 이후 철회 관측. REQ-MEM-003/006/007/010/011, MEM-002/004~009. Google token 하나가 갱신 거래 ID 하나라는 가정은 하지 않는다.';
COMMENT ON COLUMN app.verified_transaction.id IS '내부 검증 거래/confirmation ID다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.user_id IS '검증한 유일 소유자다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.subscription_id IS '속한 공급자 구독이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.provider IS 'apple/google다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.environment IS 'sandbox/production이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.provider_transaction_id IS 'Apple transactionId 또는 Google 검증된 successful order ID다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.offer_id IS '검증된 상품/기간 매핑이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.origin_operation_id IS '최초 검증 때 입증된 구매 의도이며 갱신/복원/통지 선도착은 null 가능하다. 삽입 후 null도 불변이다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.purchased_at IS '공급자가 확인한 해당 경제적 거래의 발생 시각이며 미제공이면 null이다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.period_start IS '해당 거래의 확인된 유효 시작이다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.period_end IS '해당 거래의 확인된 유효 종료다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.amount IS '검증된 실제 거래 금액이며 표시/차기 갱신 가격과 다르다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.currency IS '실제 거래 금액의 통화다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.amount_source IS 'appleTransaction/googleOrder 등 실제 금액 근거다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.evidence_digest IS '검증한 증거의 digest다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.first_verified_at IS '최초 검증 확정 시각이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.last_verified_at IS '마지막 검증 관측 시각이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.revoked_at IS '공급자에서 확인한 권리 철회 시각이다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.revocation_kind IS '공급자 정규화 철회 종류다. NULL 허용.';
COMMENT ON COLUMN app.verified_transaction.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.verified_transaction.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-04 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:105
CREATE TABLE app.subscription (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  provider varchar(8) NOT NULL,
  environment varchar(16) NOT NULL,
  app_identifier varchar(255) NOT NULL,
  provider_key_digest bytea NOT NULL,
  provider_key_ciphertext bytea NOT NULL,
  predecessor_id uuid,
  provider_state varchar(64) NOT NULL,
  normalized_state varchar(16) NOT NULL,
  snapshot_digest bytea NOT NULL,
  provider_signed_at timestamptz(3),
  verified_at timestamptz(3) NOT NULL,
  history_from timestamptz(3),
  query_unavailable_at timestamptz(3),
  ack_state varchar(16) NOT NULL DEFAULT 'notApplicable',
  ack_due_at timestamptz(3),
  ack_next_at timestamptz(3),
  ack_attempts integer NOT NULL DEFAULT 0,
  version bigint NOT NULL DEFAULT 1,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_04_1 CHECK (octet_length(provider_key_digest) = 32),
  CONSTRAINT db_mem_04_2 CHECK (octet_length(snapshot_digest) = 32),
  CONSTRAINT db_mem_04_3 CHECK (ack_attempts >= 0),
  CONSTRAINT db_mem_04_4 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_mem_04_5 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_04_6 PRIMARY KEY (id),
  CONSTRAINT db_mem_04_7 CHECK (provider IN ('apple','google')),
  CONSTRAINT db_mem_04_8 CHECK (environment IN ('sandbox','production')),
  CONSTRAINT db_mem_04_9 UNIQUE (id,user_id),
  CONSTRAINT db_mem_04_10 UNIQUE (id,user_id,provider,environment),
  CONSTRAINT db_mem_04_11 UNIQUE (provider,environment,app_identifier,provider_key_digest),
  CONSTRAINT db_mem_04_12 CHECK (predecessor_id<>id),
  CONSTRAINT db_mem_04_13 CHECK (normalized_state IN ('active','grace','inactive','expired','revoked','pending','unknown')),
  CONSTRAINT db_mem_04_14 CHECK (ack_state IN ('notApplicable','pending','acknowledged','unknown')),
  CONSTRAINT db_mem_04_15 CHECK (provider<>'apple' OR (ack_state='notApplicable' AND ack_due_at IS NULL)),
  CONSTRAINT db_mem_04_16 CHECK (octet_length(provider_key_ciphertext)<=16384),
  CONSTRAINT db_mem_04_17 CHECK (provider ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_04_18 CHECK (environment ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_04_19 CHECK (app_identifier ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_04_20 CHECK (ack_state ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.subscription IS 'DB-MEM-04 역할: 공급자 한 구독 식별의 소유·현재 검증 snapshot. REQ-MEM-007/009~011, MEM-002/004/006~009·INT-02. Apple originalTransactionId는 한 계열, Google purchaseToken은 교체마다 달라질 수 있어 predecessor를 따로 연결한다.';
COMMENT ON COLUMN app.subscription.id IS '내부 구독 ID다. 필수 값.';
COMMENT ON COLUMN app.subscription.user_id IS '변경 불가능한 앱 소유자다. 필수 값.';
COMMENT ON COLUMN app.subscription.provider IS 'apple/google다. 필수 값.';
COMMENT ON COLUMN app.subscription.environment IS 'sandbox/production이다. 필수 값.';
COMMENT ON COLUMN app.subscription.app_identifier IS '검증한 bundle/package다. 필수 값.';
COMMENT ON COLUMN app.subscription.provider_key_digest IS '공급자 계열 ID/token의 전용 HMAC이다. 필수 값.';
COMMENT ON COLUMN app.subscription.provider_key_ciphertext IS '재조회에 필요한 계열 ID/token의 암호문이다. 필수 값.';
COMMENT ON COLUMN app.subscription.predecessor_id IS 'Google linkedPurchaseToken 등으로 검증한 이전 구독이다. NULL 허용.';
COMMENT ON COLUMN app.subscription.provider_state IS '공급자가 실제 반환한 상태다. 필수 값.';
COMMENT ON COLUMN app.subscription.normalized_state IS 'active/grace/inactive/expired/revoked/pending/unknown이다. 필수 값.';
COMMENT ON COLUMN app.subscription.snapshot_digest IS '현재 검증된 정규화 상태/항목의 지문이다. 필수 값.';
COMMENT ON COLUMN app.subscription.provider_signed_at IS 'Apple 서명 시각이며 Google에는 임의 생성하지 않는다. NULL 허용.';
COMMENT ON COLUMN app.subscription.verified_at IS '외부 조회 결과 확인 시각이다. 필수 값.';
COMMENT ON COLUMN app.subscription.history_from IS '이후 연속 구간의 검증 이력이 완전한 시작이다. NULL 허용.';
COMMENT ON COLUMN app.subscription.query_unavailable_at IS '종료 token의 조회 불가가 확정된 시각이다. NULL 허용.';
COMMENT ON COLUMN app.subscription.ack_state IS 'notApplicable/pending/acknowledged/unknown이다. 필수 값.';
COMMENT ON COLUMN app.subscription.ack_due_at IS '신규 Google 구매의 acknowledge 기한이다. NULL 허용.';
COMMENT ON COLUMN app.subscription.ack_next_at IS '현재 상태 확인 후 acknowledge 재시도 시각이다. NULL 허용.';
COMMENT ON COLUMN app.subscription.ack_attempts IS 'acknowledge 외부 호출 수다. 필수 값.';
COMMENT ON COLUMN app.subscription.version IS '검증 snapshot 변경 버전이다. 필수 값.';
COMMENT ON COLUMN app.subscription.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.subscription.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-05 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:194
CREATE TABLE app.provider_event (
  id uuid NOT NULL,
  provider varchar(8) NOT NULL,
  environment varchar(16),
  app_identifier varchar(255) NOT NULL,
  provider_event_id varchar(255) NOT NULL,
  payload_digest bytea NOT NULL,
  payload_ciphertext bytea,
  event_type varchar(128) NOT NULL,
  occurred_at timestamptz(3),
  received_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  user_id uuid,
  subscription_id uuid,
  requested_generation bigint,
  state varchar(16) NOT NULL DEFAULT 'received',
  completed_at timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_05_1 CHECK (octet_length(payload_digest) = 32),
  CONSTRAINT db_mem_05_2 CHECK (requested_generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_mem_05_3 CHECK (attempts >= 0),
  CONSTRAINT db_mem_05_4 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_05_5 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_mem_05_6 PRIMARY KEY (id),
  CONSTRAINT db_mem_05_7 CHECK (provider IN ('apple','google')),
  CONSTRAINT db_mem_05_8 CHECK (environment IN ('sandbox','production')),
  CONSTRAINT db_mem_05_9 UNIQUE (provider,app_identifier,provider_event_id),
  CONSTRAINT db_mem_05_10 CHECK (subscription_id IS NULL OR user_id IS NOT NULL),
  CONSTRAINT db_mem_05_11 CHECK (num_nonnulls(user_id,requested_generation) IN (0,2)),
  CONSTRAINT db_mem_05_12 CHECK (state IN ('received','applied','quarantined','ignored')),
  CONSTRAINT db_mem_05_13 CHECK ((state NOT IN ('applied','ignored') OR completed_at IS NOT NULL) AND (state<>'received' OR completed_at IS NULL) AND (state<>'applied' OR environment IS NOT NULL)),
  CONSTRAINT db_mem_05_14 CHECK (octet_length(payload_ciphertext)<=2162688),
  CONSTRAINT db_mem_05_15 CHECK (provider ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_05_16 CHECK (environment ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_05_17 CHECK (app_identifier ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_05_18 CHECK (provider_event_id ~ '^[\x01-\x7F]+$'),
  CONSTRAINT db_mem_05_19 CHECK (event_type ~ '^[\x01-\x7F]+$')
);
COMMENT ON TABLE app.provider_event IS 'DB-MEM-05 역할: 공급자 수신 근거·중복 배제·재처리 inbox. REQ-MEM-007/011, MEM-008/009, INT-02. 앱 command receipt와 별개다.';
COMMENT ON COLUMN app.provider_event.id IS '내부 수신 ID다. 필수 값.';
COMMENT ON COLUMN app.provider_event.provider IS 'apple/google다. 필수 값.';
COMMENT ON COLUMN app.provider_event.environment IS '검증된 sandbox/production이며 Google 수신 직후에는 미상이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.app_identifier IS '허용된 bundle/package다. 필수 값.';
COMMENT ON COLUMN app.provider_event.provider_event_id IS 'Apple notificationUUID 또는 검증된 Pub/Sub messageId다. 필수 값.';
COMMENT ON COLUMN app.provider_event.payload_digest IS '동일 ID 재전송의 일치 근거다. 필수 값.';
COMMENT ON COLUMN app.provider_event.payload_ciphertext IS '처리 전 검증된 전문이며 해제 후2MiB 이하다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.event_type IS '원본 event 종류이며 모르는 종류를 성공 구매로 매핑하지 않는다. 필수 값.';
COMMENT ON COLUMN app.provider_event.occurred_at IS '공급자 발생 시각이며 수신 순서 판정 근거가 아니다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.received_at IS '서버 영속 접수 시각이다. 필수 값.';
COMMENT ON COLUMN app.provider_event.user_id IS 'binding 검증 후 확인한 소유자다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.subscription_id IS '확인된 관련 구독이며 아직 없으면 null이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.requested_generation IS '이 신호가 올린 계정 동기화 세대다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.state IS 'received/applied/quarantined/ignored다. 필수 값.';
COMMENT ON COLUMN app.provider_event.completed_at IS 'applied/ignored 처리 시각이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.provider_event.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.provider_event.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.provider_event.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-06 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:222
CREATE TABLE app.membership_reconciliation (
  id uuid NOT NULL,
  user_id uuid NOT NULL,
  platform varchar(8) NOT NULL,
  request_fingerprint bytea NOT NULL,
  state varchar(16) NOT NULL DEFAULT 'processing',
  version bigint NOT NULL DEFAULT 1,
  completed_at timestamptz(3),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_06_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_mem_06_2 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_mem_06_3 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_06_4 PRIMARY KEY (id),
  CONSTRAINT db_mem_06_5 UNIQUE (id,user_id),
  CONSTRAINT db_mem_06_6 CHECK (platform IN ('ios','android')),
  CONSTRAINT db_mem_06_7 CHECK (state IN ('processing','complete','partial','failed')),
  CONSTRAINT db_mem_06_8 CHECK ((state<>'processing' OR completed_at IS NULL) AND (state NOT IN ('complete','failed') OR completed_at IS NOT NULL))
);
COMMENT ON TABLE app.membership_reconciliation IS 'DB-MEM-06 역할: 계정 복원/재동기화 한 명령의 처리 범위와 부분 결과. REQ-MEM-010/011, MEM-006/007.';
COMMENT ON COLUMN app.membership_reconciliation.id IS '복원 operationId다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.user_id IS '요청한 앱 계정이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.platform IS 'ios/android다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.request_fingerprint IS '계정·platform·정렬된 증거 identity 집합을 결속한다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.state IS 'processing/complete/partial/failed다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.version IS '항목/완료 변경 버전이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.completed_at IS '모든 항목의 해당 회차 판정이 끝난 시각이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-07 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:52
CREATE TABLE app.membership_account (
  user_id uuid NOT NULL,
  apple_account_token uuid NOT NULL,
  google_account_id varchar(64) NOT NULL,
  entitlement_version bigint NOT NULL DEFAULT 1,
  requested_generation bigint NOT NULL DEFAULT 0,
  completed_generation bigint NOT NULL DEFAULT 0,
  claimed_generation bigint,
  last_verified_at timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_07_1 CHECK (entitlement_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_mem_07_2 CHECK (requested_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_mem_07_3 CHECK (completed_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_mem_07_4 CHECK (claimed_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_mem_07_5 CHECK (attempts >= 0),
  CONSTRAINT db_mem_07_6 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_07_7 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_mem_07_8 PRIMARY KEY (user_id),
  CONSTRAINT db_mem_07_9 UNIQUE (apple_account_token),
  CONSTRAINT db_mem_07_10 UNIQUE (google_account_id),
  CONSTRAINT db_mem_07_11 CHECK (google_account_id ~ '^[A-Za-z0-9_-]{43}$'),
  CONSTRAINT db_mem_07_12 CHECK (completed_generation<=requested_generation AND claimed_generation BETWEEN completed_generation AND requested_generation),
  CONSTRAINT db_mem_07_13 CHECK (num_nonnulls(claimed_generation,lease_token) IN (0,2)),
  CONSTRAINT db_mem_07_14 CHECK (entitlement_version>=1)
);
COMMENT ON TABLE app.membership_account IS 'DB-MEM-07 역할: 구매자 binding·사용자별 동기화 순서·자격 변경 version. account의 app_user를 복제하지 않으며 membership 소유다. MEM 전체, MED 혜택, SHR-002/DIS-009가 소비한다. 최초 명시 구매 준비/복원 명령에서 생성하고 GET은 무행 free/version0으로 읽는다. 신규 binding 생성은 타 계정 거래의 소유 이전 근거가 아니다.';
COMMENT ON COLUMN app.membership_account.user_id IS 'AppUser PK/FK다. 필수 값.';
COMMENT ON COLUMN app.membership_account.apple_account_token IS '사용자당 고정 무작위 Apple 구매 결속 값이다. 필수 값.';
COMMENT ON COLUMN app.membership_account.google_account_id IS '사용자당 고정 43자 base64url 난수 값이다. 필수 값.';
COMMENT ON COLUMN app.membership_account.entitlement_version IS '검증된 구독 사실이 바뀔 때 증가한다. 필수 값.';
COMMENT ON COLUMN app.membership_account.requested_generation IS '접수된 동기화 신호의 단조 세대다. 필수 값.';
COMMENT ON COLUMN app.membership_account.completed_generation IS '마지막으로 반영한 동기화 세대다. 필수 값.';
COMMENT ON COLUMN app.membership_account.claimed_generation IS '현재 외부 조회가 확보한 세대다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.last_verified_at IS '해당 계정의 완료된 공급자 조정 시각이다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.membership_account.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_account.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.membership_account.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-08 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:137
CREATE TABLE app.subscription_item (
  subscription_id uuid NOT NULL,
  offer_id uuid NOT NULL,
  item_role varchar(12) NOT NULL,
  access_from timestamptz(3),
  access_until timestamptz(3),
  grace_until timestamptz(3),
  effective_at timestamptz(3),
  auto_renew boolean,
  revoked_at timestamptz(3),
  proof_transaction_id uuid,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_08_1 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_08_2 PRIMARY KEY (subscription_id,offer_id,item_role),
  CONSTRAINT db_mem_08_3 CHECK (item_role IN ('current','scheduled')),
  CONSTRAINT db_mem_08_4 CHECK ((item_role='current' AND access_until IS NOT NULL AND proof_transaction_id IS NOT NULL) OR (item_role='scheduled' AND proof_transaction_id IS NULL)),
  CONSTRAINT db_mem_08_5 CHECK (access_from<access_until AND grace_until>=access_until)
);
COMMENT ON TABLE app.subscription_item IS 'DB-MEM-08 역할: 한 구독의 현재·예약 상품과 유효 구간. Google 복수 lineItems/Apple renewal preference를 한 현재 tier로 뭉개지 않는다. MEM-002/004/006~009, MED/SHR 자격. membership 소유의 검증 snapshot이며 검증 거래 이력과 다르다.';
COMMENT ON COLUMN app.subscription_item.subscription_id IS '현재 구독 snapshot의 부모다. 필수 값.';
COMMENT ON COLUMN app.subscription_item.offer_id IS '항목의 불변 상품 매핑이다. 필수 값.';
COMMENT ON COLUMN app.subscription_item.item_role IS 'current 또는 scheduled다. 필수 값.';
COMMENT ON COLUMN app.subscription_item.access_from IS '검증한 현재 효력 시작이며 예약 미확인은 null이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.access_until IS '검증한 현재 효력 종료이며 예약 미확인은 null이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.grace_until IS '공급자 grace의 실제 종료 시각이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.effective_at IS '예약 변경의 확인된 적용 시각이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.auto_renew IS '검증된 갱신 선택이며 미제공은 null이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.revoked_at IS '현재 항목의 효력 철회 시각이다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.proof_transaction_id IS '현재 효력의 검증 경제적 거래다. NULL 허용.';
COMMENT ON COLUMN app.subscription_item.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.subscription_item.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-MEM-09 | AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md:241
CREATE TABLE app.membership_reconciliation_item (
  id uuid NOT NULL,
  reconciliation_id uuid NOT NULL,
  user_id uuid NOT NULL,
  identity_digest bytea NOT NULL,
  proof_ciphertext bytea,
  subscription_id uuid,
  state varchar(24) NOT NULL DEFAULT 'pending',
  result_transaction_id uuid,
  completed_at timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3),
  lease_token uuid,
  lease_until timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_mem_09_1 CHECK (octet_length(identity_digest) = 32),
  CONSTRAINT db_mem_09_2 CHECK (attempts >= 0),
  CONSTRAINT db_mem_09_3 CHECK (updated_at >= created_at),
  CONSTRAINT db_mem_09_4 CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CONSTRAINT db_mem_09_5 PRIMARY KEY (id),
  CONSTRAINT db_mem_09_6 UNIQUE (reconciliation_id,identity_digest),
  CONSTRAINT db_mem_09_7 CHECK (state IN ('pending','applied','noEntitlement','accountMismatch','rejected','unknown')),
  CONSTRAINT db_mem_09_8 CHECK ((state IN ('pending','unknown'))=(completed_at IS NULL)),
  CONSTRAINT db_mem_09_9 CHECK (state<>'applied' OR subscription_id IS NOT NULL),
  CONSTRAINT db_mem_09_10 CHECK (state<>'accountMismatch' OR (subscription_id IS NULL AND result_transaction_id IS NULL)),
  CONSTRAINT db_mem_09_11 CHECK (octet_length(proof_ciphertext)<=327680)
);
COMMENT ON TABLE app.membership_reconciliation_item IS 'DB-MEM-09 역할: 복원 입력 증거 또는 서버가 알고 있는 구독 하나의 처리 결과·재시도. 여러 스토어 거래를 한 boolean으로 잃지 않는다. MEM-006/007, REQ-MEM-007/010/011.';
COMMENT ON COLUMN app.membership_reconciliation_item.id IS '복원 항목 ID다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.reconciliation_id IS '부모 조정 명령이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.user_id IS '부모와 같은 소유자다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.identity_digest IS '공급자·환경·token/거래 identity의 digest다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.proof_ciphertext IS '검증 전 제출 전문이며 원문256KiB/암호문320KiB 이하다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.subscription_id IS '검증 완료한 동일 소유 구독이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.state IS 'pending/applied/noEntitlement/accountMismatch/rejected/unknown이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.result_transaction_id IS '확인한 거래가 있으면 연결한다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.completed_at IS '해당 항목의 최종 판정 시각이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.attempts IS '외부 시도 횟수이며 0 이상이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.next_attempt_at IS '다음 안전한 재시도 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.lease_token IS '현재 작업자의 결과 반영 권한이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.lease_until IS '작업 임대 만료 시각이며 token과 함께 NULL 또는 함께 존재한다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.last_error_code IS '원문 비밀을 포함하지 않는 오류 코드이며 오류가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.membership_reconciliation_item.created_at IS '생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.membership_reconciliation_item.updated_at IS '마지막 승인 변경 시각이다. 필수 값.';

-- DB-NOT-01 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:13
CREATE TABLE app.notification_preference (
  user_id uuid NOT NULL,
  preference_key varchar(24) NOT NULL,
  boolean_value boolean,
  choice_value varchar(8),
  version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_not_01_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_01_2 PRIMARY KEY (user_id,preference_key),
  CONSTRAINT db_not_01_3 CHECK ((preference_key IN ('digestPush','topStory','editors','featured','applause','saves','emailEnabled','emailDigest','emailWriters','emailSocial') AND boolean_value IS NOT NULL AND choice_value IS NULL) OR (preference_key IN ('writers','claps','highlights','responses','mentions') AND boolean_value IS NULL AND choice_value IS NOT NULL AND choice_value IN ('tailored','all','off')) OR (preference_key IN ('digestFrequency','emailFrequency') AND boolean_value IS NULL AND choice_value IS NOT NULL AND choice_value IN ('daily','weekly','off')))
);
COMMENT ON TABLE app.notification_preference IS 'DB-NOT-01 notification 소유. REQ-NOTI-002/003·AUTH-006, API-NOT-004/005, INT-03. 정해진17개 필드만 허용하는 원본이며 범용 EAV가 아니다.';
COMMENT ON COLUMN app.notification_preference.user_id IS '선호 소유 AppUser FK이며 복합 PK의 첫 열이다. 필수 값.';
COMMENT ON COLUMN app.notification_preference.preference_key IS 'API 필드명을 그대로 저장하는17개 허용 키이며 복합 PK의 둘째 열이다. 필수 값.';
COMMENT ON COLUMN app.notification_preference.boolean_value IS 'boolean 키의 값이며 선택형 키에서는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification_preference.choice_value IS '선택형 키의 값이며 boolean 키에서는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification_preference.version IS '해당 필드에만 적용되는 저장 버전이다. 필수 값.';
COMMENT ON COLUMN app.notification_preference.updated_at IS '해당 필드의 마지막 승인 변경 시각이다. 필수 값.';

-- DB-NOT-02 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:32
CREATE TABLE app.device_registration (
  installation_id uuid NOT NULL,
  proof_digest bytea NOT NULL,
  proof_key_version integer NOT NULL,
  generation bigint NOT NULL,
  user_id uuid,
  auth_session_id uuid,
  platform varchar(7) NOT NULL,
  environment varchar(11) NOT NULL,
  provider varchar(8) NOT NULL DEFAULT 'expo',
  token_digest bytea,
  token_ciphertext bytea,
  token_key_version integer,
  permission varchar(13) NOT NULL,
  state varchar(10) NOT NULL DEFAULT 'unbound',
  version bigint NOT NULL DEFAULT 1,
  last_observed_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_not_02_1 CHECK (octet_length(proof_digest) = 32),
  CONSTRAINT db_not_02_2 CHECK (generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_02_3 CHECK (octet_length(token_digest) = 32),
  CONSTRAINT db_not_02_4 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_02_5 PRIMARY KEY (installation_id),
  CONSTRAINT db_not_02_6 CHECK (platform IN ('ios','android')),
  CONSTRAINT db_not_02_7 CHECK (environment IN ('development','production')),
  CONSTRAINT db_not_02_8 CHECK (provider IN ('expo')),
  CONSTRAINT db_not_02_9 CHECK (permission IN ('granted','denied','undetermined','unsupported')),
  CONSTRAINT db_not_02_10 CHECK (state IN ('unbound','pending','active','invalid')),
  CONSTRAINT db_not_02_11 CHECK (num_nonnulls(user_id,auth_session_id) IN (0,2)),
  CONSTRAINT db_not_02_12 CHECK (num_nonnulls(token_digest,token_ciphertext,token_key_version) IN (0,3)),
  CONSTRAINT db_not_02_13 CHECK (state<>'active' OR (user_id IS NOT NULL AND token_digest IS NOT NULL AND permission='granted')),
  CONSTRAINT db_not_02_14 CHECK (state NOT IN ('unbound','invalid') OR (user_id IS NULL AND token_digest IS NULL)),
  CONSTRAINT db_not_02_15 CHECK (state<>'pending' OR token_digest IS NULL),
  CONSTRAINT db_not_02_16 CHECK (proof_key_version>0 AND token_key_version>0 AND octet_length(token_ciphertext)<=8192)
);
COMMENT ON TABLE app.device_registration IS 'DB-NOT-02 notification 소유. REQ-NOTI-003·AUTH-004/006, NOT006/007/010. 설치 ID가 기기 하드웨어 ID나 계정 ID는 아니다.';
COMMENT ON COLUMN app.device_registration.installation_id IS '안전 난수로 생성한 앱 설치 식별자 PK다. 필수 값.';
COMMENT ON COLUMN app.device_registration.proof_digest IS '설치 비밀32byte의 서버 HMAC32byte 검증값이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.proof_key_version IS '설치 비밀 검증용 서버 키 버전이며 양수다. 필수 값.';
COMMENT ON COLUMN app.device_registration.generation IS '설치가 영속 증가시키고 서버가 승인한 마지막 명령 세대이며1 이상이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.user_id IS '현재 수신 AppUser FK이며 해제/토큰 무효이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_registration.auth_session_id IS '현재 수신 연결의 검증 JWT session_id이며 해제 상태에서는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_registration.platform IS 'ios/android 설치 플랫폼이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.environment IS 'development/production 전송 구성의 구분이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.provider IS '이번 기술안의 토큰 공급자이며 expo만 허용한다. 필수 값.';
COMMENT ON COLUMN app.device_registration.token_digest IS '활성 목적지 토큰의 HMAC32byte 검색값이며 미등록이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_registration.token_ciphertext IS '활성 토큰의 암호문으로 최대8192byte이며 미등록이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_registration.token_key_version IS '토큰 검색/암호화 envelope 버전이며 활성 토큰에서 양수다. NULL 허용.';
COMMENT ON COLUMN app.device_registration.permission IS 'granted/denied/undetermined/unsupported라는 마지막 OS 관찰값이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.state IS 'unbound/pending/active/invalid 등록 상태다. 필수 값.';
COMMENT ON COLUMN app.device_registration.version IS '서버 등록 상태 버전이며 client generation과 구별한다. 필수 값.';
COMMENT ON COLUMN app.device_registration.last_observed_at IS '서버가 현재 설치 관찰을 접수한 시각이다. 필수 값.';
COMMENT ON COLUMN app.device_registration.updated_at IS '마지막 등록 전이의 서버 시각이다. 필수 값.';

-- DB-NOT-03 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:62
CREATE TABLE app.notification (
  id uuid NOT NULL,
  recipient_id uuid NOT NULL,
  actor_id uuid NOT NULL,
  event_id uuid NOT NULL,
  source_task_id uuid NOT NULL,
  kind varchar(10) NOT NULL,
  target_kind varchar(8) NOT NULL,
  writer_id uuid,
  story_id uuid,
  list_id uuid,
  list_owner_id uuid,
  list_owner_kind varchar(11),
  response_id uuid,
  occurred_at timestamptz(3) NOT NULL,
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at timestamptz(3),
  version bigint NOT NULL DEFAULT 1,
  CONSTRAINT db_not_03_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_03_2 PRIMARY KEY (id),
  CONSTRAINT db_not_03_3 UNIQUE (recipient_id,event_id),
  CONSTRAINT db_not_03_4 CHECK ((target_kind='writer' AND list_id IS NULL AND list_owner_id IS NULL AND list_owner_kind IS NULL AND response_id IS NULL AND story_id IS NULL AND writer_id IS NOT NULL) OR (target_kind='story' AND list_id IS NULL AND list_owner_id IS NULL AND list_owner_kind IS NULL AND response_id IS NULL AND story_id IS NOT NULL AND writer_id IS NULL) OR (target_kind='list' AND list_id IS NOT NULL AND list_owner_id IS NOT NULL AND list_owner_kind IS NOT NULL AND response_id IS NULL AND story_id IS NULL AND writer_id IS NULL) OR (target_kind='response' AND list_id IS NULL AND list_owner_id IS NULL AND list_owner_kind IS NULL AND response_id IS NOT NULL AND story_id IS NOT NULL AND writer_id IS NULL)),
  CONSTRAINT db_not_03_5 CHECK (list_owner_kind IN ('writer','publication')),
  CONSTRAINT db_not_03_6 CHECK ((kind='follow' AND target_kind='writer') OR (kind='list-story' AND target_kind='list') OR (kind='clap' AND target_kind IN ('story','list')) OR (kind='response' AND target_kind='response') OR (kind='mention' AND target_kind IN ('story','response')))
);
COMMENT ON TABLE app.notification IS 'DB-NOT-03 notification 소유. REQ-NOTI-001·AUTH-004, NOT001~003·INT-01. 알림 생성과 전달 성공의 원본을 분리한다.';
COMMENT ON COLUMN app.notification.id IS '수신자 알림 PK다. 필수 값.';
COMMENT ON COLUMN app.notification.recipient_id IS '수신 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.notification.actor_id IS '검증된 사건의 행위 AppUser FK이며 수신자와 다를 수 있다. 필수 값.';
COMMENT ON COLUMN app.notification.event_id IS 'producer의 불변 업무 사건 식별자다. 필수 값.';
COMMENT ON COLUMN app.notification.source_task_id IS '이 알림을 생성한 SYS02 작업 FK다. 필수 값.';
COMMENT ON COLUMN app.notification.kind IS 'follow/list-story/clap/response/mention 중 표시 종류다. 필수 값.';
COMMENT ON COLUMN app.notification.target_kind IS 'writer/story/list/response 목적지 종류다. 필수 값.';
COMMENT ON COLUMN app.notification.writer_id IS 'writer 목적지의 AppUser FK이며 다른 종류는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification.story_id IS 'story 또는 response 목적지의 Story FK다. NULL 허용.';
COMMENT ON COLUMN app.notification.list_id IS 'list 목적지의 StoryList FK이며 다른 종류는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification.list_owner_id IS 'list 목적지 소유자 식별이며 owner_kind와 함께 의미를 가진다. NULL 허용.';
COMMENT ON COLUMN app.notification.list_owner_kind IS 'list 목적지의 writer/publication 소유 종류이며 다른 종류는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification.response_id IS 'response 목적지의 Response FK이며 다른 종류는 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification.occurred_at IS 'producer가 확인한 사건 발생 시각이다. 필수 값.';
COMMENT ON COLUMN app.notification.created_at IS '알림 행이 생성된 서버 처리 시각이다. 필수 값.';
COMMENT ON COLUMN app.notification.read_at IS '최초 읽음 확정 시각이며 미읽음이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.notification.version IS '알림 읽음 원본의 저장 버전이다. 필수 값.';

-- DB-NOT-04 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:94
CREATE TABLE app.delivery_attempt (
  id uuid NOT NULL,
  source_task_id uuid NOT NULL,
  recipient_id uuid NOT NULL,
  channel varchar(5) NOT NULL,
  destination_key bytea NOT NULL,
  installation_id uuid,
  registration_generation bigint,
  registration_version bigint,
  auth_session_id uuid,
  destination_ciphertext bytea,
  payload_ciphertext bytea,
  payload_hash bytea NOT NULL,
  policy_version varchar(64) NOT NULL,
  provider varchar(8) NOT NULL,
  provider_id varchar(256),
  state varchar(20) NOT NULL DEFAULT 'queued',
  attempt_count integer NOT NULL DEFAULT 0,
  lease_generation bigint NOT NULL DEFAULT 0,
  lease_until timestamptz(3),
  next_attempt_at timestamptz(3),
  first_attempt_at timestamptz(3),
  last_result_at timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_not_04_1 CHECK (octet_length(destination_key) = 32),
  CONSTRAINT db_not_04_2 CHECK (registration_generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_04_3 CHECK (registration_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_04_4 CHECK (octet_length(payload_hash) = 32),
  CONSTRAINT db_not_04_5 CHECK (attempt_count >= 0),
  CONSTRAINT db_not_04_6 CHECK (lease_generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_not_04_7 CHECK (updated_at >= created_at),
  CONSTRAINT db_not_04_8 PRIMARY KEY (id),
  CONSTRAINT db_not_04_9 UNIQUE (source_task_id,channel,destination_key),
  CONSTRAINT db_not_04_10 CHECK (state IN ('queued','sending','accepted','handedOff','delivered','rejected','suppressed','unknown')),
  CONSTRAINT db_not_04_11 CHECK ((channel='push' AND provider='expo' AND num_nonnulls(installation_id,registration_generation,registration_version,auth_session_id)=4) OR (channel='email' AND provider='resend' AND num_nonnulls(installation_id,registration_generation,registration_version,auth_session_id)=0)),
  CONSTRAINT db_not_04_12 CHECK (octet_length(destination_ciphertext)<=8192 AND octet_length(payload_ciphertext)<=65536)
);
COMMENT ON TABLE app.delivery_attempt IS 'DB-NOT-04 notification 소유. NOTI001~004·NFR003/007, INT-03. 이름은 유지하되 **한 논리 발송 한 행**이며 안전한 전송 재시도는 attempt_count로 추적한다. 시도마다 새 발송 ID를 만들어 중복 방지를 깨지 않는다.';
COMMENT ON COLUMN app.delivery_attempt.id IS '논리 발송과 공급자 멱등 키의 기준 PK다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.source_task_id IS 'SYS02의 검증된 발송 후보 작업 FK다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.recipient_id IS '수신 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.channel IS 'push/email 채널이다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.destination_key IS '목적지와 결속 세대의 HMAC32byte이며 중복 발송의 업무 키 일부다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.installation_id IS 'push의 NOT02 FK이며 email이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.registration_generation IS 'push 준비 당시 설치 세대이며 email이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.registration_version IS 'push 준비 당시 서버 등록 버전이며 email이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.auth_session_id IS 'push 준비 당시 Auth session_id이며 email이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.destination_ciphertext IS '발송 주소/토큰 보호 사본이며 허용 재전송 종료 뒤 제거하는 최대8192byte 암호문이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.payload_ciphertext IS '정확한 재전송 payload의 최대65536byte 보호 사본이며 허용 재전송 종료 뒤 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.payload_hash IS '공급자에 보내는 정규 payload의 SHA-256 32byte다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.policy_version IS '발송 대상/문구/선호 적용을 결정한 배포 정책 버전이다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.provider IS 'push=expo 또는 email=resend 공급자다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.provider_id IS '확인된 ticket/email 식별자이며 응답 유실이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.state IS 'queued/sending/accepted/handedOff/delivered/rejected/suppressed/unknown의 상태다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.attempt_count IS '실제 공급자 호출 시도 수로0 이상이다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.lease_generation IS 'worker 확보 세대로 늦은 worker 결과를 차단한다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.lease_until IS '실행 소유 만료 시각이며 미확보이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.next_attempt_at IS '안전한 재시도/결과 조회 예정 시각이며 자동 작업이 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.first_attempt_at IS '최초 외부 호출 전 기록한 시각이며 호출 전이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.last_result_at IS '마지막 검증 응답 관찰 시각이며 아직 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.last_error_code IS '안전한 내부 오류 코드이며 원문 주소/토큰을 담지 않는다. NULL 허용.';
COMMENT ON COLUMN app.delivery_attempt.created_at IS '논리 발송 생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.delivery_attempt.updated_at IS '마지막 처리 전이 시각이다. 필수 값.';

-- DB-NOT-05 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:132
CREATE TABLE app.digest_issue (
  id uuid NOT NULL,
  recipient_id uuid NOT NULL,
  source_task_id uuid NOT NULL,
  issue_date date NOT NULL,
  published_at timestamptz(3) NOT NULL,
  policy_version varchar(64) NOT NULL,
  version bigint NOT NULL DEFAULT 1,
  CONSTRAINT db_not_05_1 CHECK (version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_05_2 PRIMARY KEY (id),
  CONSTRAINT db_not_05_3 UNIQUE (recipient_id,source_task_id),
  CONSTRAINT db_not_05_4 CHECK (version=1)
);
COMMENT ON TABLE app.digest_issue IS 'DB-NOT-05 notification 소유. NOTI004/002, NOT008/009·INT-03. 한 수신자에게 완성해 발행한 묶음이다.';
COMMENT ON COLUMN app.digest_issue.id IS '개인 Digest 발행분 PK다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.recipient_id IS '수신 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.source_task_id IS '확정 편성 작업 SYS02 FK다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.issue_date IS '편성 정책이 정한 표시 날짜이며 서버 수신일로 대체하지 않는다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.published_at IS '완성된 발행분의 발행 시각이다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.policy_version IS '편성·표시 날짜·선정의 적용 정책 버전이다. 필수 값.';
COMMENT ON COLUMN app.digest_issue.version IS '불변 발행 구성 버전이며 현재는1이다. 필수 값.';

-- DB-NOT-06 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:150
CREATE TABLE app.digest_entry (
  issue_id uuid NOT NULL,
  story_id uuid NOT NULL,
  position integer NOT NULL,
  CONSTRAINT db_not_06_1 CHECK (position >= 0),
  CONSTRAINT db_not_06_2 PRIMARY KEY (issue_id,story_id),
  CONSTRAINT db_not_06_3 UNIQUE (issue_id,position)
);
COMMENT ON TABLE app.digest_entry IS 'DB-NOT-06 notification 관계. NOTI004, NOT009. 카드 내용의 원본은 현재 Story다.';
COMMENT ON COLUMN app.digest_entry.issue_id IS 'DigestIssue FK이며 복합 PK 첫 열이다. 필수 값.';
COMMENT ON COLUMN app.digest_entry.story_id IS '편성된 Story FK이며 복합 PK 둘째 열이다. 필수 값.';
COMMENT ON COLUMN app.digest_entry.position IS '발행분 안의0부터 시작하는 고정 순서다. 필수 값.';

-- DB-NOT-07 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:164
CREATE TABLE app.notification_account_state (
  user_id uuid NOT NULL,
  inbox_version bigint NOT NULL DEFAULT 1,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_not_07_1 CHECK (inbox_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_07_2 PRIMARY KEY (user_id)
);
COMMENT ON TABLE app.notification_account_state IS 'DB-NOT-07 notification 보조. NOTI001, NOT001/003·INT-01. 목록을 안정적으로 읽기 위한 최소 원본 버전이다.';
COMMENT ON COLUMN app.notification_account_state.user_id IS '수신 AppUser FK이자 PK다. 필수 값.';
COMMENT ON COLUMN app.notification_account_state.inbox_version IS '알림 삽입/읽음 변경마다 증가하는 목록 세대다. 필수 값.';
COMMENT ON COLUMN app.notification_account_state.updated_at IS '마지막 알림 원본 변경 시각이다. 필수 값.';

-- DB-NOT-08 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:178
CREATE TABLE app.device_binding_challenge (
  id uuid NOT NULL,
  installation_id uuid NOT NULL,
  user_id uuid NOT NULL,
  auth_session_id uuid NOT NULL,
  generation bigint NOT NULL,
  token_digest bytea NOT NULL,
  token_ciphertext bytea,
  nonce_digest bytea NOT NULL,
  nonce_ciphertext bytea,
  expires_at timestamptz(3) NOT NULL,
  state varchar(10) NOT NULL DEFAULT 'pending',
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_not_08_1 CHECK (generation BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_not_08_2 CHECK (octet_length(token_digest) = 32),
  CONSTRAINT db_not_08_3 CHECK (octet_length(nonce_digest) = 32),
  CONSTRAINT db_not_08_4 PRIMARY KEY (id),
  CONSTRAINT db_not_08_5 UNIQUE (installation_id,generation),
  CONSTRAINT db_not_08_6 CHECK (state IN ('pending','confirmed','expired','superseded')),
  CONSTRAINT db_not_08_7 CHECK (expires_at=created_at+interval '10 minutes'),
  CONSTRAINT db_not_08_8 CHECK ((state='pending' AND token_ciphertext IS NOT NULL AND nonce_ciphertext IS NOT NULL) OR (state<>'pending' AND token_ciphertext IS NULL AND nonce_ciphertext IS NULL)),
  CONSTRAINT db_not_08_9 CHECK (octet_length(token_ciphertext)<=8192 AND octet_length(nonce_ciphertext)<=1024)
);
COMMENT ON TABLE app.device_binding_challenge IS 'DB-NOT-08 notification 보조. NOTI003·AUTH004, NOT006/010. 설치 비밀만으로 다른 설치의 토큰을 빼앗지 못하도록 새 토큰의 수신 능력을 확인한다.';
COMMENT ON COLUMN app.device_binding_challenge.id IS '일회성 소유 확인 challenge PK다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.installation_id IS '연결하려는 NOT02 FK다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.user_id IS '요청한 현재 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.auth_session_id IS '요청한 인증 세션이며 확인 시 동일성을 검사한다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.generation IS '요청한 설치 세대이며1 이상이다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.token_digest IS '대상 토큰의 HMAC32byte다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.token_ciphertext IS '확인 전 대상 토큰 암호문 최대8192byte이며 종결 후 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_binding_challenge.nonce_digest IS 'challenge 응답 비밀32byte의 SHA-256 검증값이다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.nonce_ciphertext IS '동일 challenge 재전송용 비밀의 암호문 최대1024byte이며 종결 후 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.device_binding_challenge.expires_at IS '생성 후10분의 소유 확인 기술 기한이다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.state IS 'pending/confirmed/expired/superseded 종결 상태다. 필수 값.';
COMMENT ON COLUMN app.device_binding_challenge.created_at IS 'challenge 생성 시각이다. 필수 값.';

-- DB-SHR-01 | AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md:503
CREATE TABLE app.friend_link_grant (
  id uuid NOT NULL,
  issuer_id uuid NOT NULL,
  story_id uuid NOT NULL,
  operation_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  key_id varchar(64) NOT NULL,
  token_digest bytea NOT NULL,
  issued_origin text NOT NULL,
  qualification varchar(8) NOT NULL,
  entitlement_version bigint,
  issued_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT db_shr_01_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_shr_01_2 CHECK (octet_length(token_digest) = 32),
  CONSTRAINT db_shr_01_3 CHECK (entitlement_version BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_shr_01_4 PRIMARY KEY (id),
  CONSTRAINT db_shr_01_5 UNIQUE (issuer_id,operation_id),
  CONSTRAINT db_shr_01_6 UNIQUE (token_digest),
  CONSTRAINT db_shr_01_7 CHECK (qualification IN ('author','friend')),
  CONSTRAINT db_shr_01_8 CHECK ((qualification='friend')=(entitlement_version IS NOT NULL)),
  CONSTRAINT db_shr_01_9 CHECK (key_id ~ '^[A-Za-z0-9_-]{1,64}$'),
  CONSTRAINT db_shr_01_10 CHECK (char_length(issued_origin) BETWEEN 1 AND 4096),
  CONSTRAINT db_shr_01_11 CHECK (issued_origin ~ '^https://')
);
COMMENT ON TABLE app.friend_link_grant IS 'DB-SHR-01 동일발급명령의URL복구와Story별검증근거.';
COMMENT ON COLUMN app.friend_link_grant.id IS '서버가 발급한 UUID v4 식별자다. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.issuer_id IS '명령 행위자 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.story_id IS 'Story FK. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.operation_id IS '발급명령UUID. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.request_fingerprint IS '명령SHA-25632byte. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.key_id IS '보호된 HMAC 키의 비밀 아닌 식별자. ASCII [A-Za-z0-9_-] 1..64자. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.token_digest IS '완성token의SHA-25632byteunique.복구는키와payload. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.issued_origin IS '발급당시허용HTTPSorigin<=4096codepoint. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.qualification IS 'author/friend. 필수 값.';
COMMENT ON COLUMN app.friend_link_grant.entitlement_version IS 'friend일때검증자격version;author면null. NULL 허용.';
COMMENT ON COLUMN app.friend_link_grant.issued_at IS '발급확정시각. 필수 값.';

-- DB-SYS-01 | AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md:75
CREATE TABLE app.command_receipt (
  actor_id uuid NOT NULL,
  command_kind varchar(32) NOT NULL,
  operation_id uuid NOT NULL,
  target_id uuid NOT NULL,
  request_fingerprint bytea NOT NULL,
  applied_version bigint NOT NULL,
  completed_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  result_id uuid,
  result_kind varchar(24),
  CONSTRAINT db_sys_01_1 CHECK (octet_length(request_fingerprint) = 32),
  CONSTRAINT db_sys_01_2 CHECK (applied_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_sys_01_3 PRIMARY KEY (actor_id,command_kind,operation_id),
  CONSTRAINT db_sys_01_4 CHECK (num_nonnulls(result_id,result_kind) IN (0,2)),
  CONSTRAINT db_sys_01_5 CHECK (command_kind NOT LIKE 'account.%' OR target_id=actor_id),
  CONSTRAINT db_sys_01_6 CHECK (command_kind IN ('account.profile.save','account.onboarding.transition','account.reading.save','account.display.save','content.draft.save','assets.hold.put','assets.hold.release','library.list.create','library.list.edit','library.list.delete','library.list.visibility','library.item.add','library.item.remove','library.item.restore','library.item.note','library.item.order','library.saved.set','library.highlight.add','library.highlight.delete','library.history.visit','library.history.delete','library.history.clear','library.scope.set','community.follow.set','community.email.set','community.mute.set','community.block.set','community.hidden.set','community.clap.command','community.response.create','community.response.edit','community.response.delete','community.response.react','community.response.visibility','community.discussion.state','notification.read','notification.preference.set','notification.device.set','notification.device.confirm','notification.device.remove')),
  CONSTRAINT db_sys_01_7 CHECK (result_kind IN ('list','item','removal','highlight','history','scope','relationship','clap','discussion','response','notification','preference','device','challenge')),
  CONSTRAINT db_sys_01_8 CHECK (command_kind NOT LIKE 'notification.%' OR result_id IS NOT NULL)
);
COMMENT ON TABLE app.command_receipt IS 'DB-SYS-01 공통 최소 명령 결과 표식. 영역별 확정 원본과 같은 트랜잭션에서 기록한다. 원문 payload/과거 응답/토큰은 저장하지 않는다.';
COMMENT ON COLUMN app.command_receipt.actor_id IS '명령을 승인한 AppUser FK다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.command_kind IS '등록된 모듈별 명령 종류다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.operation_id IS '최초 전송에 고정한 명령 식별자다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.target_id IS '종류별 대상 식별자이며 대상 포트에서 참조와 권한을 검사한다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.request_fingerprint IS '정규 명령의 32바이트 지문이다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.applied_version IS '승인된 변경 단위의 버전이다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.completed_at IS '원본과 함께 확정한 처리 시각이다. 필수 값.';
COMMENT ON COLUMN app.command_receipt.result_id IS '복구할 결과 식별자이며 결과 참조가 없으면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.command_receipt.result_kind IS '결과 식별자 종류이며 결과 참조가 없으면 NULL이다. NULL 허용.';

-- DB-SYS-02 | AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md:201
CREATE TABLE app.outbox_event (
  id uuid NOT NULL,
  producer varchar(32) NOT NULL,
  event_id uuid NOT NULL,
  consumer varchar(32) NOT NULL,
  scope_id uuid NOT NULL,
  source_id uuid NOT NULL,
  source_version bigint NOT NULL,
  occurred_at timestamptz(3) NOT NULL,
  payload jsonb,
  payload_hash bytea NOT NULL,
  state varchar(12) NOT NULL DEFAULT 'pending',
  generation bigint NOT NULL DEFAULT 0,
  lease_until timestamptz(3),
  attempts integer NOT NULL DEFAULT 0,
  next_attempt_at timestamptz(3) DEFAULT CURRENT_TIMESTAMP,
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at timestamptz(3),
  schedule_key bytea,
  CONSTRAINT db_sys_02_1 CHECK (source_version BETWEEN 1 AND 9007199254740991),
  CONSTRAINT db_sys_02_2 CHECK (octet_length(payload_hash) = 32),
  CONSTRAINT db_sys_02_3 CHECK (generation BETWEEN 0 AND 9007199254740991),
  CONSTRAINT db_sys_02_4 CHECK (attempts >= 0),
  CONSTRAINT db_sys_02_5 PRIMARY KEY (id),
  CONSTRAINT db_sys_02_6 UNIQUE (producer,event_id,consumer,scope_id),
  CONSTRAINT db_sys_02_7 CHECK (producer IN ('account','content','library','community','membership','notification','analytics')),
  CONSTRAINT db_sys_02_8 CHECK (consumer IN ('notification.create','delivery.prepare','digest.publish','analytics.build','device.challenge','notification.fanout','digest.schedule')),
  CONSTRAINT db_sys_02_9 CHECK (state IN ('pending','processing','done','suppressed','quarantined')),
  CONSTRAINT db_sys_02_10 CHECK (payload IS NULL OR (jsonb_typeof(payload)='object' AND octet_length(payload::text)<=4096)),
  CONSTRAINT db_sys_02_11 CHECK (state NOT IN ('done','suppressed') OR (completed_at IS NOT NULL AND next_attempt_at IS NULL AND lease_until IS NULL)),
  CONSTRAINT db_sys_02_12 CHECK (consumer<>'device.challenge' OR payload IS NULL OR app.json_object_keys_valid(payload,ARRAY['challengeId'],ARRAY['challengeId'],4096)),
  CONSTRAINT db_sys_02_13 CHECK (octet_length(schedule_key)=32 AND ((consumer='digest.schedule')=(schedule_key IS NOT NULL))),
  CONSTRAINT db_sys_02_14 UNIQUE (producer,consumer,scope_id,schedule_key),
  CONSTRAINT db_sys_02_15 CHECK (consumer<>'digest.schedule' OR (payload IS NOT NULL AND app.json_object_keys_valid(payload,ARRAY['policyVersion','channel','frequency','slotStartUTC','slotEndUTC'],ARRAY['policyVersion','channel','frequency','slotStartUTC','slotEndUTC'],4096)))
);
COMMENT ON TABLE app.outbox_event IS 'DB-SYS-02 공통 persistence, producer/consumer가 업무를 소유한다. NOTI001~004·STATS001/002·NFR003/007, INT01/03/05. 사건 원본을 두 번 소유하지 않고 확정 후 처리할 작업을 내구 저장한다.';
COMMENT ON COLUMN app.outbox_event.id IS '소비 작업 PK이며 업무 event_id와 구별한다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.producer IS 'account/content/library/community/membership/notification/analytics 중 등록된 내부 producer 모듈이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.event_id IS 'producer가 원본 commit에 부여한 사건 ID다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.consumer IS '알림 분배·생성·발송 준비·Digest 예약과 발행·집계·기기 검증 중 소비 종류다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.scope_id IS '수신자/작성자/설치 등 소비 단위의 ID이며 consumer가 종류를 판정한다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.source_id IS '검증된 업무 원본 식별자다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.source_version IS '확정 업무 원본 버전이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.occurred_at IS '원본 사건의 발생 시각이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.payload IS '허용 schema의 최소 내부 전달값이며 종결 후 제거할 수 있다. NULL 허용.';
COMMENT ON COLUMN app.outbox_event.payload_hash IS '변하지 않는 전달값 SHA-256 32byte다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.state IS 'pending/processing/done/suppressed/quarantined 상태다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.generation IS 'worker claim 세대로0 이상이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.lease_until IS 'worker 소유 기한이며 미확보/종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.outbox_event.attempts IS '처리 시도 횟수로0 이상이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.next_attempt_at IS '다음 claim 가능 시각이며 종결이면 NULL이다. NULL 허용.';
COMMENT ON COLUMN app.outbox_event.last_error_code IS '비밀 없는 마지막 오류 분류다. NULL 허용.';
COMMENT ON COLUMN app.outbox_event.created_at IS '작업 생성 시각이다. 필수 값.';
COMMENT ON COLUMN app.outbox_event.completed_at IS 'done/suppressed 확정 시각이며 미종결이면 NULL이다. NULL 허용.';
ALTER TABLE app.app_user ADD CONSTRAINT db_acc_01_fk_1 FOREIGN KEY (auth_subject) REFERENCES auth.users (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.profile ADD CONSTRAINT db_acc_02_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.profile ADD CONSTRAINT db_acc_02_fk_2 FOREIGN KEY (photo_asset_id) REFERENCES app.asset (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_acc_02_ix_1 ON app.profile (photo_asset_id) WHERE photo_asset_id IS NOT NULL;
ALTER TABLE app.onboarding_progress ADD CONSTRAINT db_acc_03_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.display_preference ADD CONSTRAINT db_acc_04_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.reading_preference ADD CONSTRAINT db_acc_05_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_day_aggregate ADD CONSTRAINT db_ana_01_fk_1 FOREIGN KEY (coverage_id) REFERENCES app.aggregation_coverage (id) ON UPDATE NO ACTION ON DELETE CASCADE;
ALTER TABLE app.story_day_aggregate ADD CONSTRAINT db_ana_01_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_day_aggregate ADD CONSTRAINT db_ana_01_fk_3 FOREIGN KEY (coverage_id,story_id) REFERENCES app.aggregation_story (coverage_id,story_id) ON UPDATE NO ACTION ON DELETE CASCADE;
CREATE INDEX db_ana_01_ix_1 ON app.story_day_aggregate (coverage_id,utc_date,story_id);
ALTER TABLE app.aggregation_coverage ADD CONSTRAINT db_ana_02_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ana_02_ix_1 ON app.aggregation_coverage (user_id,generation DESC) WHERE state='ready';
CREATE INDEX db_ana_02_ix_2 ON app.aggregation_coverage (expires_at) WHERE expires_at IS NOT NULL;
ALTER TABLE app.aggregation_story ADD CONSTRAINT db_ana_05_fk_1 FOREIGN KEY (coverage_id) REFERENCES app.aggregation_coverage (id) ON UPDATE NO ACTION ON DELETE CASCADE;
ALTER TABLE app.aggregation_story ADD CONSTRAINT db_ana_05_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.aggregation_story ADD CONSTRAINT db_ana_05_fk_3 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ana_05_ix_1 ON app.aggregation_story (coverage_id,published_at DESC,story_id);
ALTER TABLE app.asset ADD CONSTRAINT db_ast_01_fk_1 FOREIGN KEY (uploader_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_ast_01_ix_1 ON app.asset (storage_bucket,storage_key) WHERE storage_key IS NOT NULL;
CREATE INDEX db_ast_01_ix_2 ON app.asset (uploader_id,created_at,id);
CREATE INDEX db_ast_01_ix_3 ON app.asset (delete_next_attempt_at,id) WHERE state='deleting';
ALTER TABLE app.asset_preparation ADD CONSTRAINT db_ast_02_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.asset_preparation ADD CONSTRAINT db_ast_02_fk_2 FOREIGN KEY (asset_id,actor_id,purpose) REFERENCES app.asset (id,uploader_id,purpose) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.asset_preparation ADD CONSTRAINT db_ast_02_fk_3 FOREIGN KEY (recovery_asset_id,actor_id,purpose) REFERENCES app.asset (id,uploader_id,purpose) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_ast_02_ix_1 ON app.asset_preparation (staging_bucket,staging_key) WHERE staging_key IS NOT NULL;
CREATE UNIQUE INDEX db_ast_02_ix_2 ON app.asset_preparation (reserved_final_bucket,reserved_final_key) WHERE reserved_final_key IS NOT NULL;
CREATE UNIQUE INDEX db_ast_02_ix_3 ON app.asset_preparation (actor_id,confirmation_operation_id) WHERE confirmation_operation_id IS NOT NULL;
CREATE INDEX db_ast_02_ix_4 ON app.asset_preparation (next_attempt_at,id) WHERE state='verifying';
CREATE INDEX db_ast_02_ix_5 ON app.asset_preparation (provider_event_next_attempt_at,id) WHERE provider_event_state='pending';
CREATE INDEX db_ast_02_ix_6 ON app.asset_preparation (provider_event_started_at,id) WHERE provider_event_state='sending';
CREATE INDEX db_ast_02_ix_7 ON app.asset_preparation (deadline_at,id) WHERE state IN ('awaiting_upload','verifying');
CREATE INDEX db_ast_02_ix_8 ON app.asset_preparation (protection_expires_at,id) WHERE state='ready' AND protection_state='active';
CREATE INDEX db_ast_02_ix_9 ON app.asset_preparation (provider_event_first_failed_at,id) WHERE provider_event_state IN ('unknown','blocked') AND provider_event_closed_at IS NULL;
CREATE INDEX db_ast_02_ix_10 ON app.asset_preparation (upload_not_after,id) WHERE staging_key IS NOT NULL;
CREATE INDEX db_ast_02_ix_11 ON app.asset_preparation (provider_event_completed_at,id) WHERE provider_event_state='sent' AND provider_selection_purged_at IS NULL;
CREATE INDEX db_ast_02_ix_12 ON app.asset_preparation (recovery_asset_id) WHERE recovery_asset_id IS NOT NULL;
ALTER TABLE app.asset_hold ADD CONSTRAINT db_ast_03_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ast_03_ix_1 ON app.asset_hold (expires_at,id) WHERE state='active';
ALTER TABLE app.asset_hold_item ADD CONSTRAINT db_ast_04_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.asset_hold_item ADD CONSTRAINT db_ast_04_fk_2 FOREIGN KEY (hold_id,actor_id,purpose) REFERENCES app.asset_hold (id,actor_id,purpose) ON UPDATE NO ACTION ON DELETE CASCADE;
ALTER TABLE app.asset_hold_item ADD CONSTRAINT db_ast_04_fk_3 FOREIGN KEY (asset_id,actor_id,purpose) REFERENCES app.asset (id,uploader_id,purpose) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_ast_04_ix_1 ON app.asset_hold_item (asset_id,hold_id);
ALTER TABLE app.audio_preparation ADD CONSTRAINT db_aud_01_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.audio_preparation ADD CONSTRAINT db_aud_01_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.audio_preparation ADD CONSTRAINT db_aud_01_fk_3 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.audio_preparation ADD CONSTRAINT db_aud_01_fk_4 FOREIGN KEY (resource_id) REFERENCES app.audio_resource (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_aud_01_ix_1 ON app.audio_preparation (user_id,created_at DESC,id);
CREATE INDEX db_aud_01_ix_2 ON app.audio_preparation (next_attempt_at,id) WHERE next_attempt_at IS NOT NULL;
ALTER TABLE app.audio_resource ADD CONSTRAINT db_aud_02_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.audio_resource ADD CONSTRAINT db_aud_02_fk_2 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_aud_02_ix_1 ON app.audio_resource (next_attempt_at,id) WHERE next_attempt_at IS NOT NULL;
ALTER TABLE app.publication_write_access ADD CONSTRAINT db_cat_02_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.publication_write_access ADD CONSTRAINT db_cat_02_fk_2 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cat_02_ix_1 ON app.publication_write_access (publication_id,user_id);
CREATE INDEX db_cat_03_ix_1 ON app.topic (active,catalog_position,id);
ALTER TABLE app.related_topic ADD CONSTRAINT db_cat_04_fk_1 FOREIGN KEY (source_topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.related_topic ADD CONSTRAINT db_cat_04_fk_2 FOREIGN KEY (target_topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cat_04_ix_1 ON app.related_topic (target_topic_id,source_topic_id);
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_1 FOREIGN KEY (context_topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_2 FOREIGN KEY (context_user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_3 FOREIGN KEY (context_publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_4 FOREIGN KEY (context_curation_id) REFERENCES app.curation (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_5 FOREIGN KEY (context_story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_6 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_7 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_8 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_9 FOREIGN KEY (topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discovery_placement ADD CONSTRAINT db_cat_05_fk_10 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_cat_05_ix_1 ON app.discovery_placement (context_topic_id,slot,position) WHERE context_kind='topic';
CREATE UNIQUE INDEX db_cat_05_ix_2 ON app.discovery_placement (context_topic_id,slot,story_id) WHERE context_kind='topic' AND story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_3 ON app.discovery_placement (context_topic_id,slot,writer_id) WHERE context_kind='topic' AND writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_4 ON app.discovery_placement (context_topic_id,slot,publication_id) WHERE context_kind='topic' AND publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_5 ON app.discovery_placement (context_topic_id,slot,topic_id) WHERE context_kind='topic' AND topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_6 ON app.discovery_placement (context_topic_id,slot,list_id) WHERE context_kind='topic' AND list_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_7 ON app.discovery_placement (context_user_id,slot,position) WHERE context_kind='writer';
CREATE UNIQUE INDEX db_cat_05_ix_8 ON app.discovery_placement (context_user_id,slot,story_id) WHERE context_kind='writer' AND story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_9 ON app.discovery_placement (context_user_id,slot,writer_id) WHERE context_kind='writer' AND writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_10 ON app.discovery_placement (context_user_id,slot,publication_id) WHERE context_kind='writer' AND publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_11 ON app.discovery_placement (context_user_id,slot,topic_id) WHERE context_kind='writer' AND topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_12 ON app.discovery_placement (context_user_id,slot,list_id) WHERE context_kind='writer' AND list_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_13 ON app.discovery_placement (context_publication_id,slot,position) WHERE context_kind='publication';
CREATE UNIQUE INDEX db_cat_05_ix_14 ON app.discovery_placement (context_publication_id,slot,story_id) WHERE context_kind='publication' AND story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_15 ON app.discovery_placement (context_publication_id,slot,writer_id) WHERE context_kind='publication' AND writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_16 ON app.discovery_placement (context_publication_id,slot,publication_id) WHERE context_kind='publication' AND publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_17 ON app.discovery_placement (context_publication_id,slot,topic_id) WHERE context_kind='publication' AND topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_18 ON app.discovery_placement (context_publication_id,slot,list_id) WHERE context_kind='publication' AND list_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_19 ON app.discovery_placement (context_curation_id,slot,position) WHERE context_kind='curation';
CREATE UNIQUE INDEX db_cat_05_ix_20 ON app.discovery_placement (context_curation_id,slot,story_id) WHERE context_kind='curation' AND story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_21 ON app.discovery_placement (context_curation_id,slot,writer_id) WHERE context_kind='curation' AND writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_22 ON app.discovery_placement (context_curation_id,slot,publication_id) WHERE context_kind='curation' AND publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_23 ON app.discovery_placement (context_curation_id,slot,topic_id) WHERE context_kind='curation' AND topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_24 ON app.discovery_placement (context_curation_id,slot,list_id) WHERE context_kind='curation' AND list_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_25 ON app.discovery_placement (context_story_id,slot,position) WHERE context_kind='story';
CREATE UNIQUE INDEX db_cat_05_ix_26 ON app.discovery_placement (context_story_id,slot,story_id) WHERE context_kind='story' AND story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_27 ON app.discovery_placement (context_story_id,slot,writer_id) WHERE context_kind='story' AND writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_28 ON app.discovery_placement (context_story_id,slot,publication_id) WHERE context_kind='story' AND publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_29 ON app.discovery_placement (context_story_id,slot,topic_id) WHERE context_kind='story' AND topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_30 ON app.discovery_placement (context_story_id,slot,list_id) WHERE context_kind='story' AND list_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_31 ON app.discovery_placement (slot,position) WHERE context_kind='global' AND slot <> 'catalog';
CREATE UNIQUE INDEX db_cat_05_ix_32 ON app.discovery_placement (slot,target_kind,position) WHERE context_kind='global' AND slot='catalog';
CREATE UNIQUE INDEX db_cat_05_ix_33 ON app.discovery_placement (slot,story_id) WHERE context_kind='global' AND story_id IS NOT NULL;
CREATE INDEX db_cat_05_ix_34 ON app.discovery_placement (story_id) WHERE story_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_35 ON app.discovery_placement (slot,writer_id) WHERE context_kind='global' AND writer_id IS NOT NULL;
CREATE INDEX db_cat_05_ix_36 ON app.discovery_placement (writer_id) WHERE writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_37 ON app.discovery_placement (slot,publication_id) WHERE context_kind='global' AND publication_id IS NOT NULL;
CREATE INDEX db_cat_05_ix_38 ON app.discovery_placement (publication_id) WHERE publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_39 ON app.discovery_placement (slot,topic_id) WHERE context_kind='global' AND topic_id IS NOT NULL;
CREATE INDEX db_cat_05_ix_40 ON app.discovery_placement (topic_id) WHERE topic_id IS NOT NULL;
CREATE UNIQUE INDEX db_cat_05_ix_41 ON app.discovery_placement (slot,list_id) WHERE context_kind='global' AND list_id IS NOT NULL;
CREATE INDEX db_cat_05_ix_42 ON app.discovery_placement (list_id) WHERE list_id IS NOT NULL;
ALTER TABLE app.curation ADD CONSTRAINT db_cat_06_fk_1 FOREIGN KEY (story_list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.curation ADD CONSTRAINT db_cat_06_fk_2 FOREIGN KEY (curator_user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.curation ADD CONSTRAINT db_cat_06_fk_3 FOREIGN KEY (curator_publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.topic_curation ADD CONSTRAINT db_cat_07_fk_1 FOREIGN KEY (topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.topic_curation ADD CONSTRAINT db_cat_07_fk_2 FOREIGN KEY (curation_id) REFERENCES app.curation (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cat_07_ix_1 ON app.topic_curation (curation_id,topic_id);
ALTER TABLE app.draft ADD CONSTRAINT db_cnt_01_fk_1 FOREIGN KEY (author_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.draft ADD CONSTRAINT db_cnt_01_fk_2 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cnt_01_ix_1 ON app.draft (author_id,updated_at DESC,id) WHERE state='editable';
ALTER TABLE app.draft_topic ADD CONSTRAINT db_cnt_02_fk_1 FOREIGN KEY (topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.draft_topic ADD CONSTRAINT db_cnt_02_fk_2 FOREIGN KEY (draft_id) REFERENCES app.draft (id) ON UPDATE NO ACTION ON DELETE CASCADE;
ALTER TABLE app.story ADD CONSTRAINT db_cnt_03_fk_1 FOREIGN KEY (author_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story ADD CONSTRAINT db_cnt_03_fk_2 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story ADD CONSTRAINT db_cnt_03_fk_3 FOREIGN KEY (id,current_revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED;
CREATE INDEX db_cnt_03_ix_1 ON app.story (author_id,published_at DESC,id);
CREATE INDEX db_cnt_03_ix_2 ON app.story (publication_id,published_at DESC,id) WHERE publication_id IS NOT NULL;
ALTER TABLE app.published_revision ADD CONSTRAINT db_cnt_04_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cnt_04_ix_1 ON app.published_revision (story_id,id);
ALTER TABLE app.level_content ADD CONSTRAINT db_cnt_05_fk_1 FOREIGN KEY (revision_id) REFERENCES app.published_revision (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_topic ADD CONSTRAINT db_cnt_06_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_topic ADD CONSTRAINT db_cnt_06_fk_2 FOREIGN KEY (topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_cnt_06_ix_1 ON app.story_topic (topic_id,story_id);
ALTER TABLE app.publish_receipt ADD CONSTRAINT db_cnt_07_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.publish_receipt ADD CONSTRAINT db_cnt_07_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.publish_receipt ADD CONSTRAINT db_cnt_07_fk_3 FOREIGN KEY (draft_id,actor_id) REFERENCES app.draft (id,author_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.publish_receipt ADD CONSTRAINT db_cnt_07_fk_4 FOREIGN KEY (story_id,actor_id) REFERENCES app.story (id,author_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.publish_receipt ADD CONSTRAINT db_cnt_07_fk_5 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.document_reference ADD CONSTRAINT db_cnt_08_fk_1 FOREIGN KEY (mentioned_user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.document_reference ADD CONSTRAINT db_cnt_08_fk_2 FOREIGN KEY (draft_id) REFERENCES app.draft (id) ON UPDATE NO ACTION ON DELETE CASCADE;
ALTER TABLE app.document_reference ADD CONSTRAINT db_cnt_08_fk_3 FOREIGN KEY (revision_id) REFERENCES app.published_revision (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.document_reference ADD CONSTRAINT db_cnt_08_fk_4 FOREIGN KEY (asset_id) REFERENCES app.asset (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_cnt_08_ix_1 ON app.document_reference (draft_id,occurrence_key) WHERE draft_id IS NOT NULL;
CREATE UNIQUE INDEX db_cnt_08_ix_2 ON app.document_reference (revision_id,occurrence_key) WHERE revision_id IS NOT NULL;
CREATE INDEX db_cnt_08_ix_3 ON app.document_reference (asset_id) WHERE asset_id IS NOT NULL;
CREATE INDEX db_cnt_08_ix_4 ON app.document_reference (mentioned_user_id) WHERE mentioned_user_id IS NOT NULL;
ALTER TABLE app.follow ADD CONSTRAINT db_com_01_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.follow ADD CONSTRAINT db_com_01_fk_2 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.follow ADD CONSTRAINT db_com_01_fk_3 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.follow ADD CONSTRAINT db_com_01_fk_4 FOREIGN KEY (topic_id) REFERENCES app.topic (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_com_01_ix_1 ON app.follow (actor_id,writer_id) WHERE writer_id IS NOT NULL;
CREATE INDEX db_com_01_ix_2 ON app.follow (writer_id) WHERE writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_com_01_ix_3 ON app.follow (actor_id,publication_id) WHERE publication_id IS NOT NULL;
CREATE INDEX db_com_01_ix_4 ON app.follow (publication_id) WHERE publication_id IS NOT NULL;
CREATE UNIQUE INDEX db_com_01_ix_5 ON app.follow (actor_id,topic_id) WHERE topic_id IS NOT NULL;
CREATE INDEX db_com_01_ix_6 ON app.follow (topic_id) WHERE topic_id IS NOT NULL;
ALTER TABLE app.mute ADD CONSTRAINT db_com_02_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.mute ADD CONSTRAINT db_com_02_fk_2 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.mute ADD CONSTRAINT db_com_02_fk_3 FOREIGN KEY (publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_com_02_ix_1 ON app.mute (actor_id,writer_id) WHERE writer_id IS NOT NULL;
CREATE INDEX db_com_02_ix_2 ON app.mute (writer_id) WHERE writer_id IS NOT NULL;
CREATE UNIQUE INDEX db_com_02_ix_3 ON app.mute (actor_id,publication_id) WHERE publication_id IS NOT NULL;
CREATE INDEX db_com_02_ix_4 ON app.mute (publication_id) WHERE publication_id IS NOT NULL;
ALTER TABLE app.block ADD CONSTRAINT db_com_03_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.block ADD CONSTRAINT db_com_03_fk_2 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_com_03_ix_1 ON app.block (writer_id,actor_id);
ALTER TABLE app.hidden_story ADD CONSTRAINT db_com_04_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.hidden_story ADD CONSTRAINT db_com_04_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.hidden_story ADD CONSTRAINT db_com_04_fk_3 FOREIGN KEY (scope_id,actor_id) REFERENCES app.library_undo_scope (id,actor_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_com_04_ix_1 ON app.hidden_story (story_id,actor_id);
ALTER TABLE app.clap_contribution ADD CONSTRAINT db_com_05_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.clap_contribution ADD CONSTRAINT db_com_05_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.clap_contribution ADD CONSTRAINT db_com_05_fk_3 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_com_05_ix_1 ON app.clap_contribution (actor_id,story_id) WHERE story_id IS NOT NULL;
CREATE INDEX db_com_05_ix_2 ON app.clap_contribution (story_id) WHERE story_id IS NOT NULL;
CREATE UNIQUE INDEX db_com_05_ix_3 ON app.clap_contribution (actor_id,list_id) WHERE list_id IS NOT NULL;
CREATE INDEX db_com_05_ix_4 ON app.clap_contribution (list_id) WHERE list_id IS NOT NULL;
ALTER TABLE app.discussion ADD CONSTRAINT db_com_06_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.discussion ADD CONSTRAINT db_com_06_fk_2 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_com_06_ix_1 ON app.discussion (story_id) WHERE story_id IS NOT NULL;
CREATE UNIQUE INDEX db_com_06_ix_3 ON app.discussion (list_id) WHERE list_id IS NOT NULL;
ALTER TABLE app.response ADD CONSTRAINT db_com_07_fk_1 FOREIGN KEY (author_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.response ADD CONSTRAINT db_com_07_fk_2 FOREIGN KEY (discussion_id) REFERENCES app.discussion (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.response ADD CONSTRAINT db_com_07_fk_3 FOREIGN KEY (discussion_id,parent_id) REFERENCES app.response (discussion_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_com_07_ix_1 ON app.response (discussion_id,parent_id,created_at DESC,id);
CREATE INDEX db_com_07_ix_2 ON app.response (discussion_id,relevance DESC,created_at DESC,id) WHERE parent_id IS NULL;
ALTER TABLE app.response_quote ADD CONSTRAINT db_com_08_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.response_quote ADD CONSTRAINT db_com_08_fk_2 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.response_quote ADD CONSTRAINT db_com_08_fk_3 FOREIGN KEY (response_id) REFERENCES app.response (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_com_08_ix_1 ON app.response_quote (revision_id);
ALTER TABLE app.response_reaction ADD CONSTRAINT db_com_09_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.response_reaction ADD CONSTRAINT db_com_09_fk_2 FOREIGN KEY (response_id) REFERENCES app.response (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_com_09_ix_1 ON app.response_reaction (response_id,actor_id);
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_3 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_4 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_5 FOREIGN KEY (blocked_writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.report ADD CONSTRAINT db_com_10_fk_6 FOREIGN KEY (discussion_id,response_id) REFERENCES app.response (discussion_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_list ADD CONSTRAINT db_lib_01_fk_1 FOREIGN KEY (owner_user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.story_list ADD CONSTRAINT db_lib_01_fk_2 FOREIGN KEY (owner_publication_id) REFERENCES app.publication (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_lib_01_ix_1 ON app.story_list (owner_user_id) WHERE kind='reading';
CREATE UNIQUE INDEX db_lib_01_ix_2 ON app.story_list (owner_user_id,name_key) WHERE kind='custom' AND deleted_at IS NULL AND owner_user_id IS NOT NULL;
CREATE INDEX db_lib_01_ix_3 ON app.story_list (owner_user_id,created_at,id) WHERE deleted_at IS NULL AND owner_user_id IS NOT NULL;
CREATE UNIQUE INDEX db_lib_01_ix_4 ON app.story_list (owner_publication_id,name_key) WHERE kind='custom' AND deleted_at IS NULL AND owner_publication_id IS NOT NULL;
CREATE INDEX db_lib_01_ix_5 ON app.story_list (owner_publication_id,created_at,id) WHERE deleted_at IS NULL AND owner_publication_id IS NOT NULL;
ALTER TABLE app.list_item ADD CONSTRAINT db_lib_02_fk_1 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item ADD CONSTRAINT db_lib_02_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_02_ix_1 ON app.list_item (story_id,list_id);
ALTER TABLE app.saved_list ADD CONSTRAINT db_lib_03_fk_1 FOREIGN KEY (saver_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.saved_list ADD CONSTRAINT db_lib_03_fk_2 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_03_ix_1 ON app.saved_list (saver_id,saved_at,list_id) WHERE active;
CREATE INDEX db_lib_03_ix_2 ON app.saved_list (list_id,saved_public_epoch) WHERE active;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_2 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_3 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_4 FOREIGN KEY (previous_story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_5 FOREIGN KEY (next_story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.list_item_removal ADD CONSTRAINT db_lib_04_fk_6 FOREIGN KEY (scope_id,actor_id) REFERENCES app.library_undo_scope (id,actor_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_lib_04_ix_1 ON app.list_item_removal (list_id,story_id) WHERE state='active';
CREATE INDEX db_lib_04_ix_2 ON app.list_item_removal (scope_id,state);
ALTER TABLE app.highlight ADD CONSTRAINT db_lib_05_fk_1 FOREIGN KEY (owner_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.highlight ADD CONSTRAINT db_lib_05_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.highlight ADD CONSTRAINT db_lib_05_fk_3 FOREIGN KEY (story_id,revision_id) REFERENCES app.published_revision (story_id,id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_05_ix_1 ON app.highlight (revision_id);
CREATE INDEX db_lib_05_ix_2 ON app.highlight (owner_id,created_at DESC,id);
ALTER TABLE app.reading_history ADD CONSTRAINT db_lib_06_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.reading_history ADD CONSTRAINT db_lib_06_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.reading_history ADD CONSTRAINT db_lib_06_fk_3 FOREIGN KEY (user_id,story_id) REFERENCES app.history_story_boundary (user_id,story_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_06_ix_1 ON app.reading_history (user_id,visited_at DESC,story_id);
ALTER TABLE app.library_user_state ADD CONSTRAINT db_lib_07_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.history_story_boundary ADD CONSTRAINT db_lib_08_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.history_story_boundary ADD CONSTRAINT db_lib_08_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_08_ix_1 ON app.history_story_boundary (story_id,user_id);
ALTER TABLE app.library_undo_scope ADD CONSTRAINT db_lib_09_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_lib_09_ix_1 ON app.library_undo_scope (actor_id,auth_session_id,state);
CREATE UNIQUE INDEX db_mem_01_ix_1 ON app.product_offer (provider,environment,app_identifier,product_id,coalesce(base_plan_id,''),coalesce(store_offer_id,'')) WHERE sale_enabled;
CREATE UNIQUE INDEX db_mem_01_ix_2 ON app.product_offer (provider,environment,app_identifier,product_id,coalesce(base_plan_id,''),coalesce(store_offer_id,''),mapping_version) WHERE true;
CREATE UNIQUE INDEX db_mem_01_ix_3 ON app.product_offer (provider,environment,tier,period) WHERE sale_enabled AND store_offer_id IS NULL;
CREATE INDEX db_mem_01_ix_4 ON app.product_offer (provider,environment,sale_enabled,tier,period);
ALTER TABLE app.purchase_operation ADD CONSTRAINT db_mem_02_fk_1 FOREIGN KEY (user_id) REFERENCES app.membership_account (user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.purchase_operation ADD CONSTRAINT db_mem_02_fk_2 FOREIGN KEY (offer_id) REFERENCES app.product_offer (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.purchase_operation ADD CONSTRAINT db_mem_02_fk_3 FOREIGN KEY (subscription_id,user_id) REFERENCES app.subscription (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.purchase_operation ADD CONSTRAINT db_mem_02_fk_4 FOREIGN KEY (result_transaction_id,user_id) REFERENCES app.verified_transaction (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_02_ix_1 ON app.purchase_operation (user_id,created_at DESC,id);
CREATE INDEX db_mem_02_ix_2 ON app.purchase_operation (next_attempt_at,id) WHERE next_attempt_at IS NOT NULL;
ALTER TABLE app.verified_transaction ADD CONSTRAINT db_mem_03_fk_1 FOREIGN KEY (user_id) REFERENCES app.membership_account (user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.verified_transaction ADD CONSTRAINT db_mem_03_fk_2 FOREIGN KEY (offer_id) REFERENCES app.product_offer (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.verified_transaction ADD CONSTRAINT db_mem_03_fk_3 FOREIGN KEY (subscription_id,user_id,provider,environment) REFERENCES app.subscription (id,user_id,provider,environment) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.verified_transaction ADD CONSTRAINT db_mem_03_fk_4 FOREIGN KEY (offer_id,provider,environment) REFERENCES app.product_offer (id,provider,environment) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.verified_transaction ADD CONSTRAINT db_mem_03_fk_5 FOREIGN KEY (origin_operation_id,user_id) REFERENCES app.purchase_operation (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_03_ix_1 ON app.verified_transaction (user_id,purchased_at,id);
CREATE INDEX db_mem_03_ix_2 ON app.verified_transaction (subscription_id,purchased_at,id);
ALTER TABLE app.subscription ADD CONSTRAINT db_mem_04_fk_1 FOREIGN KEY (user_id) REFERENCES app.membership_account (user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.subscription ADD CONSTRAINT db_mem_04_fk_2 FOREIGN KEY (predecessor_id,user_id,provider,environment) REFERENCES app.subscription (id,user_id,provider,environment) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_04_ix_1 ON app.subscription (user_id,environment,id);
CREATE INDEX db_mem_04_ix_2 ON app.subscription (ack_next_at,id) WHERE ack_state IN ('pending','unknown');
ALTER TABLE app.provider_event ADD CONSTRAINT db_mem_05_fk_1 FOREIGN KEY (user_id) REFERENCES app.membership_account (user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.provider_event ADD CONSTRAINT db_mem_05_fk_2 FOREIGN KEY (subscription_id,user_id) REFERENCES app.subscription (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_05_ix_1 ON app.provider_event (state,next_attempt_at,id);
ALTER TABLE app.membership_reconciliation ADD CONSTRAINT db_mem_06_fk_1 FOREIGN KEY (user_id) REFERENCES app.membership_account (user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_06_ix_1 ON app.membership_reconciliation (user_id,created_at DESC,id);
ALTER TABLE app.membership_account ADD CONSTRAINT db_mem_07_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_07_ix_1 ON app.membership_account (next_attempt_at,user_id) WHERE next_attempt_at IS NOT NULL;
ALTER TABLE app.subscription_item ADD CONSTRAINT db_mem_08_fk_1 FOREIGN KEY (offer_id) REFERENCES app.product_offer (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.subscription_item ADD CONSTRAINT db_mem_08_fk_2 FOREIGN KEY (subscription_id) REFERENCES app.subscription (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.subscription_item ADD CONSTRAINT db_mem_08_fk_3 FOREIGN KEY (proof_transaction_id) REFERENCES app.verified_transaction (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_08_ix_1 ON app.subscription_item (subscription_id,item_role,access_until);
ALTER TABLE app.membership_reconciliation_item ADD CONSTRAINT db_mem_09_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.membership_reconciliation_item ADD CONSTRAINT db_mem_09_fk_2 FOREIGN KEY (reconciliation_id,user_id) REFERENCES app.membership_reconciliation (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.membership_reconciliation_item ADD CONSTRAINT db_mem_09_fk_3 FOREIGN KEY (subscription_id,user_id) REFERENCES app.subscription (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.membership_reconciliation_item ADD CONSTRAINT db_mem_09_fk_4 FOREIGN KEY (result_transaction_id,user_id) REFERENCES app.verified_transaction (id,user_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_mem_09_ix_1 ON app.membership_reconciliation_item (next_attempt_at,id) WHERE next_attempt_at IS NOT NULL;
ALTER TABLE app.notification_preference ADD CONSTRAINT db_not_01_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.device_registration ADD CONSTRAINT db_not_02_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_not_02_ix_1 ON app.device_registration (provider,environment,token_digest) WHERE token_digest IS NOT NULL;
CREATE INDEX db_not_02_ix_2 ON app.device_registration (user_id,state) WHERE state='active';
CREATE INDEX db_not_02_ix_3 ON app.device_registration (auth_session_id) WHERE user_id IS NOT NULL;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_1 FOREIGN KEY (recipient_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_2 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_3 FOREIGN KEY (source_task_id) REFERENCES app.outbox_event (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_4 FOREIGN KEY (writer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_5 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_6 FOREIGN KEY (list_id) REFERENCES app.story_list (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.notification ADD CONSTRAINT db_not_03_fk_7 FOREIGN KEY (response_id) REFERENCES app.response (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_not_03_ix_1 ON app.notification (recipient_id,occurred_at DESC,id);
CREATE INDEX db_not_03_ix_2 ON app.notification (recipient_id) WHERE read_at IS NULL;
ALTER TABLE app.delivery_attempt ADD CONSTRAINT db_not_04_fk_1 FOREIGN KEY (source_task_id) REFERENCES app.outbox_event (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.delivery_attempt ADD CONSTRAINT db_not_04_fk_2 FOREIGN KEY (recipient_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.delivery_attempt ADD CONSTRAINT db_not_04_fk_3 FOREIGN KEY (installation_id) REFERENCES app.device_registration (installation_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_not_04_ix_1 ON app.delivery_attempt (provider,provider_id) WHERE provider_id IS NOT NULL;
CREATE INDEX db_not_04_ix_2 ON app.delivery_attempt (next_attempt_at,id) WHERE state IN ('queued','sending','accepted','unknown');
CREATE INDEX db_not_04_ix_3 ON app.delivery_attempt (recipient_id,created_at);
ALTER TABLE app.digest_issue ADD CONSTRAINT db_not_05_fk_1 FOREIGN KEY (recipient_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.digest_issue ADD CONSTRAINT db_not_05_fk_2 FOREIGN KEY (source_task_id) REFERENCES app.outbox_event (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_not_05_ix_1 ON app.digest_issue (recipient_id,published_at DESC,id);
ALTER TABLE app.digest_entry ADD CONSTRAINT db_not_06_fk_1 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.digest_entry ADD CONSTRAINT db_not_06_fk_2 FOREIGN KEY (issue_id) REFERENCES app.digest_issue (id) ON UPDATE NO ACTION ON DELETE CASCADE;
CREATE INDEX db_not_06_ix_1 ON app.digest_entry (story_id);
ALTER TABLE app.notification_account_state ADD CONSTRAINT db_not_07_fk_1 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.device_binding_challenge ADD CONSTRAINT db_not_08_fk_1 FOREIGN KEY (installation_id) REFERENCES app.device_registration (installation_id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.device_binding_challenge ADD CONSTRAINT db_not_08_fk_2 FOREIGN KEY (user_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE UNIQUE INDEX db_not_08_ix_1 ON app.device_binding_challenge (installation_id) WHERE state='pending';
CREATE INDEX db_not_08_ix_2 ON app.device_binding_challenge (expires_at) WHERE state='pending';
ALTER TABLE app.friend_link_grant ADD CONSTRAINT db_shr_01_fk_1 FOREIGN KEY (issuer_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
ALTER TABLE app.friend_link_grant ADD CONSTRAINT db_shr_01_fk_2 FOREIGN KEY (story_id) REFERENCES app.story (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_shr_01_ix_1 ON app.friend_link_grant (story_id);
CREATE INDEX db_shr_01_ix_2 ON app.friend_link_grant (issuer_id,issued_at,id);
ALTER TABLE app.command_receipt ADD CONSTRAINT db_sys_01_fk_1 FOREIGN KEY (actor_id) REFERENCES app.app_user (id) ON UPDATE NO ACTION ON DELETE RESTRICT;
CREATE INDEX db_sys_02_ix_1 ON app.outbox_event (next_attempt_at,id) WHERE state IN ('pending','processing');
CREATE INDEX db_sys_02_ix_2 ON app.outbox_event (producer,source_id,source_version);
REVOKE ALL ON ALL TABLES IN SCHEMA app FROM PUBLIC;
COMMENT ON COLUMN app.audio_resource.segmentation_version IS '본문 추출과 유니코드 분할 규칙의 불변 버전이다.';
COMMENT ON COLUMN app.audio_resource.segment_count IS '전체 본문 분할 계획에 포함된 조각 수다.';
COMMENT ON COLUMN app.audio_resource.input_utf16_length IS '전체 합성 입력의 UTF-16 길이이며 부분 생략을 검사한다.';


COMMENT ON COLUMN app.outbox_event.schedule_key IS 'Digest의 수신자·채널·빈도·확정 슬롯을 결속한 중복 예약 방지 hash다.';

COMMIT;
