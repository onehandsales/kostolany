-- 명시적으로 준비한 로컬 격리 DB에서만 실행한다. 실행 범위/결과는 DATABASE_EXECUTION.md를 따른다.
-- 운영/공유 DB 금지. 관리 auth.users는 생성·수정하지 않는다.
-- 000/010/020/030 적용 뒤 실행. 검증 데이터/COMMENT 변경은 마지막 ROLLBACK으로 폐기한다.
\set ON_ERROR_STOP on
BEGIN;
DO $$ BEGIN
 IF current_database() NOT LIKE 'kostolany_integration_%' THEN RAISE EXCEPTION 'Dedicated integration database required'; END IF;
 IF inet_server_addr() IS NOT NULL AND inet_server_addr() NOT IN ('127.0.0.1'::inet,'::1'::inet) THEN RAISE EXCEPTION 'Local isolated server required'; END IF;
 IF current_setting('server_version_num')::int/10000<>17 THEN RAISE EXCEPTION 'Pinned PostgreSQL 17 execution required'; END IF;
END $$;

-- 빈 스키마를 주석 검사 성공으로 처리하지 않는다. 관리 스키마는 검사/수정 대상에서 제외한다.
DO $$
DECLARE table_count integer; column_count integer; missing_count integer;
BEGIN
 SELECT count(*) INTO table_count FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='app' AND c.relkind='r';
 IF table_count<>73 THEN RAISE EXCEPTION 'Expected 73 integration tables, got %',table_count; END IF;
 SELECT count(*) INTO column_count FROM pg_attribute a JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='app' AND c.relkind='r' AND a.attnum>0 AND NOT a.attisdropped;
 IF column_count<>831 THEN RAISE EXCEPTION 'Expected 831 columns, got %',column_count; END IF;
 SELECT count(*) INTO missing_count FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='app' AND c.relkind='r' AND (coalesce(obj_description(c.oid,'pg_class'),'') !~ '[가-힣]' OR position(chr(10) IN obj_description(c.oid,'pg_class'))>0 OR position(chr(13) IN obj_description(c.oid,'pg_class'))>0);
 IF missing_count<>0 THEN RAISE EXCEPTION 'Missing Korean table comments'; END IF;
 SELECT count(*) INTO missing_count FROM pg_attribute a JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='app' AND c.relkind='r' AND a.attnum>0 AND NOT a.attisdropped AND (coalesce(col_description(c.oid,a.attnum),'') !~ '[가-힣]' OR position(chr(10) IN col_description(c.oid,a.attnum))>0 OR position(chr(13) IN col_description(c.oid,a.attnum))>0);
 IF missing_count<>0 THEN RAISE EXCEPTION 'Missing Korean column comments'; END IF;
END $$;

-- Unicode/JSON 함수의 긍정·부정 벡터. 보조 평면·조합 문자·NULL 원소·숫자 타입을 구별한다.
DO $$ BEGIN
 IF app.utf16_length('') IS DISTINCT FROM 0 OR app.utf16_length('가A') IS DISTINCT FROM 2 OR app.utf16_length('😀') IS DISTINCT FROM 2 OR app.utf16_length(U&'e\0301') IS DISTINCT FROM 2 THEN RAISE EXCEPTION 'UTF16 vector mismatch'; END IF;
 IF app.text_array_valid(ARRAY[]::text[],4,8,true) IS DISTINCT FROM true OR app.text_array_valid(ARRAY['he','he'],4,8,true) IS DISTINCT FROM false OR app.text_array_valid(ARRAY['he',NULL],4,8,true) IS DISTINCT FROM false THEN RAISE EXCEPTION 'Array validation mismatch'; END IF;
 IF app.profile_metadata_valid('{}') IS DISTINCT FROM true OR app.profile_metadata_valid('{"verified":"true"}') IS DISTINCT FROM false OR app.profile_metadata_valid('{"reference":{"friend":true}}') IS DISTINCT FROM false OR app.profile_metadata_valid('{"unknown":1}') IS DISTINCT FROM false THEN RAISE EXCEPTION 'Profile metadata validation mismatch'; END IF;
 IF app.editor_document_valid('{"schemaVersion":3,"version":0,"title":"","body":"","blocks":["paragraph"],"marks":[],"images":[],"mentions":[]}') IS DISTINCT FROM true THEN RAISE EXCEPTION 'Empty editable document rejected'; END IF;
 IF app.editor_document_valid('{"schemaVersion":3,"version":0,"title":"","body":"본문","blocks":[],"marks":[],"images":[],"mentions":[]}') IS DISTINCT FROM false THEN RAISE EXCEPTION 'Invalid line count accepted'; END IF;
END $$;

-- 실제 CHECK가 SQL NULL을 통과시키는 회귀를 잡는다. FK 실패가 발생하면 테스트 실패다.
DO $$ BEGIN
 BEGIN
  INSERT INTO app.notification_preference(user_id,preference_key,boolean_value,choice_value) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff1','writers',NULL,NULL);
  RAISE EXCEPTION 'Missing preference value accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  INSERT INTO app.notification_preference(user_id,preference_key,boolean_value,choice_value) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff1','digestPush',true,'all');
  RAISE EXCEPTION 'Mixed preference types accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  INSERT INTO app.story_day_aggregate(coverage_id,story_id,utc_date,views,reads,complete) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff1','ffffffff-ffff-4fff-8fff-fffffffffff2',DATE '2026-12-01',0,NULL,true);
  RAISE EXCEPTION 'Half-null completed aggregate accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
END $$;

-- 독립 카탈로그 자연키의 실제 충돌. 예시 순번은 운영 배치가 아니다.
INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff1','격리 검증','격리검증',2147483646);
DO $$ BEGIN
 BEGIN
  INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff2','중복 검증','중복검증',2147483646);
  RAISE EXCEPTION 'Duplicate catalog position accepted';
 EXCEPTION WHEN unique_violation THEN NULL; END;
 BEGIN
  INSERT INTO app.related_topic(source_topic_id,target_topic_id,position) VALUES('ffffffff-ffff-4fff-8fff-fffffffffff1','ffffffff-ffff-4fff-8fff-fffffffffff3',0);
  RAISE EXCEPTION 'Missing target FK accepted';
 EXCEPTION WHEN foreign_key_violation THEN NULL; END;
END $$;

-- 검사 자체가 누락/빈/영문/여러 줄 주석을 감지하는지 부정 대조. ROLLBACK으로 원래 주석이 복원된다.
DO $$
DECLARE sample text; stored text;
BEGIN
 FOREACH sample IN ARRAY ARRAY[NULL::text,'','English only',E'한글\n여러 줄'] LOOP
  EXECUTE format('COMMENT ON COLUMN app.topic.name IS %L',sample);
  SELECT col_description(attrelid,attnum) INTO stored FROM pg_attribute WHERE attrelid='app.topic'::regclass AND attname='name';
  IF NOT (coalesce(stored,'') !~ '[가-힣]' OR position(chr(10) IN stored)>0 OR position(chr(13) IN stored)>0) THEN RAISE EXCEPTION 'Comment-negative control failed'; END IF;
 END LOOP;
 COMMENT ON COLUMN app.topic.name IS '격리 검증용 정상 한글 주석이다.';
 SELECT col_description(attrelid,attnum) INTO stored FROM pg_attribute WHERE attrelid='app.topic'::regclass AND attname='name';
 IF stored IS NULL OR stored !~ '[가-힣]' OR position(chr(10) IN stored)>0 OR position(chr(13) IN stored)>0 THEN RAISE EXCEPTION 'Comment-positive control failed'; END IF;
END $$;

-- 순환 FK와 순서 unique는 카탈로그 속성도 확인한다. 실제 두 세션 경합·원자 발행은 후속 시나리오다.
DO $$ BEGIN
 IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='app.story'::regclass AND confrelid='app.published_revision'::regclass AND condeferrable AND condeferred) THEN RAISE EXCEPTION 'Deferred story/revision FK missing'; END IF;
 IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='app.list_item'::regclass AND contype='u' AND condeferrable AND condeferred) THEN RAISE EXCEPTION 'Deferred ordering unique missing'; END IF;
END $$;
-- 6사안 추가: 실제 CHECK/unique의 긍정·부정 대조. TEMP LIKE는 FK를 복사하지 않는다.
-- 아래 성공은 합성 메타의 제약 수용이며 실제 수집·합성·발송 성공을 뜻하지 않는다.
CREATE TEMP TABLE six_cut (LIKE app.measurement_intake_cut INCLUDING ALL) ON COMMIT DROP;
INSERT INTO six_cut(coverage_id,author_id,intake_watermark,covered_from,covered_until,collector_version,collector_evidence_hash,pending_count,quarantined_count,gap_count,sealed_at)
VALUES('ffffffff-ffff-4fff-8fff-ffffffffff10','ffffffff-ffff-4fff-8fff-ffffffffff11',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'synthetic-test-only',decode(repeat('00',32),'hex'),0,0,0,CURRENT_TIMESTAMP);
DO $$ BEGIN
 BEGIN
  UPDATE six_cut SET gap_count=NULL;
  RAISE EXCEPTION 'Unknown collection gaps accepted as sealed';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  UPDATE six_cut SET quarantined_count=1;
  RAISE EXCEPTION 'Unresolved input accepted as sealed';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  INSERT INTO app.measurement_intake_cut SELECT * FROM six_cut;
  RAISE EXCEPTION 'Missing coverage/author FK accepted';
 EXCEPTION WHEN foreign_key_violation THEN NULL; END;
END $$;
CREATE TEMP TABLE six_segment (LIKE app.audio_segment INCLUDING ALL) ON COMMIT DROP;
INSERT INTO six_segment(resource_id,resource_generation,ordinal,start_utf16,end_utf16,input_hash,state,output_locator,sha256,duration_ms,byte_length)
VALUES('ffffffff-ffff-4fff-8fff-ffffffffff12',1,0,0,10,decode(repeat('00',32),'hex'),'ready','synthetic/segment/1',decode(repeat('00',32),'hex'),10,10);
DO $$ BEGIN
 BEGIN
  UPDATE six_segment SET sha256=NULL;
  RAISE EXCEPTION 'Partial audio segment accepted as ready';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  UPDATE six_segment SET state='sending',lease_token=NULL,lease_until=NULL;
  RAISE EXCEPTION 'Sending without lease accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  INSERT INTO six_segment SELECT * FROM six_segment;
  RAISE EXCEPTION 'Duplicate audio segment accepted';
 EXCEPTION WHEN unique_violation THEN NULL; END;
END $$;
CREATE TEMP TABLE six_schedule (LIKE app.outbox_event INCLUDING ALL) ON COMMIT DROP;
INSERT INTO six_schedule(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload,payload_hash,schedule_key)
VALUES('ffffffff-ffff-4fff-8fff-ffffffffff13','notification','ffffffff-ffff-4fff-8fff-ffffffffff14','digest.schedule','ffffffff-ffff-4fff-8fff-ffffffffff11','ffffffff-ffff-4fff-8fff-ffffffffff11',1,CURRENT_TIMESTAMP,'{"policyVersion":"synthetic-only","channel":"app","frequency":"daily","slotStartUTC":"2026-12-01T00:00:00.000Z","slotEndUTC":"2026-12-02T00:00:00.000Z"}',decode(repeat('00',32),'hex'),decode(repeat('01',32),'hex'));
DO $$ BEGIN
 BEGIN
  INSERT INTO six_schedule(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload,payload_hash,schedule_key)
  SELECT 'ffffffff-ffff-4fff-8fff-ffffffffff15',producer,'ffffffff-ffff-4fff-8fff-ffffffffff16',consumer,scope_id,source_id,source_version,occurred_at,payload,payload_hash,schedule_key FROM six_schedule;
  RAISE EXCEPTION 'Different event IDs duplicated the same schedule slot';
 EXCEPTION WHEN unique_violation THEN NULL; END;
 BEGIN
  UPDATE six_schedule SET schedule_key=NULL;
  RAISE EXCEPTION 'Digest schedule accepted without stable key';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  UPDATE six_schedule SET payload=NULL;
  RAISE EXCEPTION 'Schedule interval evidence removed';
 EXCEPTION WHEN check_violation THEN NULL; END;
END $$;

-- 멘션 끝 위치/외부 이미지 치수의 SQL NULL 우회 회귀. LIKE는 FK 검증을 대신하지 않는다.
CREATE TEMP TABLE execution_reference (LIKE app.document_reference INCLUDING ALL) ON COMMIT DROP;
CREATE TEMP TABLE execution_asset (LIKE app.asset INCLUDING ALL) ON COMMIT DROP;
DO $$ BEGIN
 BEGIN
  INSERT INTO execution_reference(id,draft_id,occurrence_key,kind,mentioned_user_id,start_offset)
  VALUES('ffffffff-ffff-4fff-8fff-ffffffffffe1','ffffffff-ffff-4fff-8fff-ffffffffffe2','mention','mention','ffffffff-ffff-4fff-8fff-ffffffffffe3',0);
  RAISE EXCEPTION 'Mention without exclusive end accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
 BEGIN
  INSERT INTO execution_asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,ready_at)
  VALUES('ffffffff-ffff-4fff-8fff-ffffffffffe1','ffffffff-ffff-4fff-8fff-ffffffffffe2','editor','unsplash','ready','synthetic-only','{}',CURRENT_TIMESTAMP);
  RAISE EXCEPTION 'Ready external image without dimensions accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
END $$;

ROLLBACK;
