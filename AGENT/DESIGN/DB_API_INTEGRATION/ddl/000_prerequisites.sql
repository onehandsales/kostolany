-- 새 전용 PostgreSQL 17 UTF8 데이터베이스용. 기존 app 스키마에 덮어쓰지 않는다.
-- Supabase Auth는 선행 설치 대상이며 여기서 auth/storage/관리 역할을 만들지 않는다.
BEGIN;
DO $$ BEGIN
  IF current_setting('server_encoding') <> 'UTF8' THEN RAISE EXCEPTION 'UTF8 required'; END IF;
  IF current_setting('server_version_num')::int / 10000 <> 17 THEN RAISE EXCEPTION 'PostgreSQL 17 required; other major versions require separate compatibility review'; END IF;
  IF to_regclass('auth.users') IS NULL THEN RAISE EXCEPTION 'Managed auth.users prerequisite missing'; END IF;
  IF EXISTS (SELECT 1 FROM pg_namespace WHERE nspname='app') THEN RAISE EXCEPTION 'Existing app schema requires a separate upgrade migration'; END IF;
END $$;
CREATE SCHEMA app;
COMMENT ON SCHEMA app IS '앱 소유 업무 데이터. 관리 인증 스키마와 분리하며 서버만 접근한다.';
REVOKE ALL ON SCHEMA app FROM PUBLIC;
ALTER DEFAULT PRIVILEGES IN SCHEMA app REVOKE ALL ON TABLES FROM PUBLIC;
-- PUBLIC의 전역 기본 EXECUTE는 스키마별 기본 REVOKE로 제거되지 않으므로 생성 후 실제 함수에서 회수한다.

-- 코드 포인트 길이와 FE UTF-16 오프셋의 차이를 보존한다. ASCII(text)는 UTF8에서 코드 포인트를 반환한다.
CREATE FUNCTION app.utf16_length(value text) RETURNS integer
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
 SELECT coalesce(sum(CASE WHEN ascii(substr(value,i,1))>65535 THEN 2 ELSE 1 END),0)::integer
 FROM generate_series(1,char_length(value)) AS g(i)
$$;
COMMENT ON FUNCTION app.utf16_length(text) IS '보조 평면 문자를 두 단위로 세는 UTF-16 길이. DB 실행과 Unicode 대조는 별도 검증한다.';

CREATE FUNCTION app.text_array_valid(value text[], max_items integer, max_length integer, distinct_items boolean, utf16 boolean DEFAULT false) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
DECLARE item text;
BEGIN
 IF cardinality(value)>max_items OR coalesce(array_ndims(value),1)<>1 THEN RETURN false; END IF;
 FOREACH item IN ARRAY value LOOP
  IF item IS NULL OR (CASE WHEN utf16 THEN app.utf16_length(item) ELSE char_length(item) END)>max_length THEN RETURN false; END IF;
 END LOOP;
 IF distinct_items AND (SELECT count(DISTINCT x) FROM unnest(value) x)<>cardinality(value) THEN RETURN false; END IF;
 RETURN true;
END $$;
COMMENT ON FUNCTION app.text_array_valid(text[],integer,integer,boolean,boolean) IS '일차원 문자열 배열의 개수·NULL 원소·길이·선택적 중복을 검증한다.';

CREATE FUNCTION app.json_object_keys_valid(value jsonb, allowed text[], mandatory text[], max_bytes integer) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
BEGIN
 IF jsonb_typeof(value)<>'object' OR octet_length(value::text)>max_bytes THEN RETURN false; END IF;
 IF NOT value ?& mandatory THEN RETURN false; END IF;
 RETURN NOT EXISTS (SELECT 1 FROM jsonb_each(value) e WHERE NOT e.key=ANY(allowed) OR e.value='null'::jsonb);
END $$;
COMMENT ON FUNCTION app.json_object_keys_valid(jsonb,text[],text[],integer) IS 'JSON 객체의 허용·필수 키, 명시 null 금지, UTF8 직렬화 크기를 검사한다.';

CREATE FUNCTION app.json_safe_integer(value jsonb, minimum_value numeric DEFAULT 0) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
DECLARE number_value numeric;
BEGIN
 IF jsonb_typeof(value)<>'number' THEN RETURN false; END IF;
 number_value:=value::text::numeric;
 RETURN number_value=trunc(number_value) AND number_value BETWEEN minimum_value AND 9007199254740991;
END $$;
COMMENT ON FUNCTION app.json_safe_integer(jsonb,numeric) IS 'JSON 숫자의 정수성·최솟값·JavaScript 안전 정수 상한을 검사한다.';

CREATE FUNCTION app.reference_metadata_valid(value jsonb, kind text) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
DECLARE allowed text[]; e record; lim integer;
BEGIN
 allowed:=CASE kind
  WHEN 'identity' THEN ARRAY['avatarBundleKey','followers','memberSince','friendSince','followingCount','friend','evidenceRef']
  WHEN 'publication' THEN ARRAY['followers','memberSince','friendSince','followingCount','friend','evidenceRef']
  WHEN 'topic' THEN ARRAY['followers','storyCount','evidenceRef']
  WHEN 'list' THEN ARRAY['publishedLabel','capturedStoryCount','baselineSaves','baselineClaps','evidenceRef']
  WHEN 'response' THEN ARRAY['dateLabel','excerptOnly','baselineClaps','evidenceRef']
  WHEN 'interaction' THEN ARRAY['claps','roots','evidenceRef'] ELSE NULL END;
 IF allowed IS NULL OR NOT app.json_object_keys_valid(value,allowed,ARRAY[]::text[],4096) THEN RETURN false; END IF;
 IF value='{}'::jsonb THEN RETURN true; END IF;
 IF NOT value ? 'evidenceRef' OR (kind='list' AND NOT value ?& allowed) THEN RETURN false; END IF;
 FOR e IN SELECT * FROM jsonb_each(value) LOOP
  IF e.key IN ('followingCount','capturedStoryCount','baselineSaves','baselineClaps','claps','roots') THEN
   IF NOT app.json_safe_integer(e.value) THEN RETURN false; END IF;
  ELSIF e.key IN ('friend','excerptOnly') THEN
   IF jsonb_typeof(e.value)<>'boolean' THEN RETURN false; END IF;
  ELSE
   lim:=CASE WHEN e.key='evidenceRef' THEN 512 ELSE 256 END;
   IF jsonb_typeof(e.value)<>'string' OR char_length(e.value #>> '{}')>lim THEN RETURN false; END IF;
   IF e.key IN ('evidenceRef','avatarBundleKey') AND (char_length(e.value #>> '{}')<1 OR (e.value #>> '{}') !~ '^[\x01-\x7F]+$') THEN RETURN false; END IF;
  END IF;
 END LOOP;
 RETURN true;
END $$;
COMMENT ON FUNCTION app.reference_metadata_valid(jsonb,text) IS '보관 화면 표시 메타의 종류별 키·타입·길이·근거 식별자를 검사한다. 실제 집계나 혜택의 원본이 아니다.';

CREATE FUNCTION app.profile_metadata_valid(value jsonb) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
DECLARE e record; a jsonb;
BEGIN
 IF NOT app.json_object_keys_valid(value,ARRAY['handle','website','about','verified','reference'],ARRAY[]::text[],65536) THEN RETURN false; END IF;
 FOR e IN SELECT * FROM jsonb_each(value) LOOP
  CASE e.key
   WHEN 'handle' THEN IF jsonb_typeof(e.value)<>'string' OR char_length(e.value #>> '{}')>256 THEN RETURN false; END IF;
   WHEN 'website' THEN IF jsonb_typeof(e.value)<>'string' OR char_length(e.value #>> '{}')>4096 OR (e.value #>> '{}') !~ '^https?://' THEN RETURN false; END IF;
   WHEN 'verified' THEN IF jsonb_typeof(e.value)<>'boolean' THEN RETURN false; END IF;
   WHEN 'reference' THEN IF NOT app.reference_metadata_valid(e.value,'identity') THEN RETURN false; END IF;
   WHEN 'about' THEN
    IF jsonb_typeof(e.value)<>'array' THEN RETURN false; END IF;
    IF jsonb_array_length(e.value)>64 THEN RETURN false; END IF;
    FOR a IN SELECT * FROM jsonb_array_elements(e.value) LOOP
     IF jsonb_typeof(a)<>'string' OR char_length(a #>> '{}')>4096 THEN RETURN false; END IF;
    END LOOP;
  END CASE;
 END LOOP;
 RETURN true;
END $$;
COMMENT ON FUNCTION app.profile_metadata_valid(jsonb) IS '프로필 읽기 전용 공개 메타데이터의 제한된 객체 형식을 검사한다.';

CREATE FUNCTION app.editor_document_valid(value jsonb) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS $$
DECLARE a jsonb; block_text text;
BEGIN
 IF NOT app.json_object_keys_valid(value,ARRAY['schemaVersion','version','title','body','blocks','marks','images','mentions'],ARRAY['schemaVersion','version','title','body','blocks','marks','images','mentions'],2097152) THEN RETURN false; END IF;
 IF value->'schemaVersion'<>'3'::jsonb OR NOT app.json_safe_integer(value->'version') OR jsonb_typeof(value->'title')<>'string' OR jsonb_typeof(value->'body')<>'string' THEN RETURN false; END IF;
 IF app.utf16_length(value->>'title')>10000 OR app.utf16_length(value->>'body')>500000 THEN RETURN false; END IF;
 FOREACH block_text IN ARRAY ARRAY['blocks','marks','images','mentions'] LOOP
  IF jsonb_typeof(value->block_text)<>'array' THEN RETURN false; END IF;
 END LOOP;
 IF jsonb_array_length(value->'blocks')<>cardinality(string_to_array(value->>'body',E'\n')) AND NOT (value->>'body'='' AND jsonb_array_length(value->'blocks')=1) THEN RETURN false; END IF;
 FOR a IN SELECT * FROM jsonb_array_elements(value->'blocks') LOOP
  IF jsonb_typeof(a)<>'string' OR (a #>> '{}') NOT IN ('paragraph','heading','subheading','quote','pullquote','bullet','numbered','divider','code') THEN RETURN false; END IF;
 END LOOP;
 -- 중첩 객체의 상세 필드 및 본문 대응·자산 소유는 OpenAPI와 동일 트랜잭션의 애플리케이션 검증을 함께 적용한다.
 FOR a IN SELECT * FROM jsonb_array_elements(value->'marks') UNION ALL SELECT * FROM jsonb_array_elements(value->'images') UNION ALL SELECT * FROM jsonb_array_elements(value->'mentions') LOOP
  IF jsonb_typeof(a)<>'object' THEN RETURN false; END IF;
 END LOOP;
 RETURN true;
END $$;
COMMENT ON FUNCTION app.editor_document_valid(jsonb) IS '편집 문서 v3의 최상위 형식·길이·블록 수를 검사한다. 중첩 필드·선택 경계·파일 참조 검증을 대체하지 않는다.';
REVOKE ALL ON ALL FUNCTIONS IN SCHEMA app FROM PUBLIC;
COMMIT;
