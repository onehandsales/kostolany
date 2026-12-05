#!/usr/bin/env python3
"""신규 전용 PostgreSQL 17 클러스터에서 통합 DDL과 SQL 절차를 검증한다.

표준 라이브러리와 이미 준비한 PostgreSQL 실행 파일만 사용한다.
Auth fixture는 FK 대상만 제공한다. Supabase 플랫폼/서버 구현 시험이 아니다.
"""
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
import platform
from pathlib import Path
import queue
import re
import shutil
import subprocess
import tempfile
import threading
import time

HERE = Path(__file__).resolve().parent
INTEGRATION = HERE.parent
DDL_FILES = sorted((INTEGRATION / "ddl").glob("*.sql"))


# 외부 연결 환경 변수를 제거하고 지정된 로컬 소켓만 사용한다.
def local_environment():
    return {k: v for k, v in os.environ.items()
            if not k.startswith("PG") and k not in ("DATABASE_URL", "SUPABASE_DB_URL")}


# 시험용 UUID는 실제 사용자/공급자 식별자와 무관한 고정 v4 값이다.
def uid(number):
    return "'00000000-0000-4000-8000-%012x'" % number


# 길이 제약만 검증하는 합성 hash이며 실제 파일/수집 근거를 뜻하지 않는다.
def hash_sql(byte="00"):
    return "decode(repeat('%s',32),'hex')" % byte


# 본문 v3 fixture는 기존 편집 문서 구조를 따르며 제품 데이터로 저장하지 않는다.
def document():
    return json.dumps({"schemaVersion": 3, "version": 0, "title": "검증 본문", "body": "시험",
                       "blocks": ["paragraph"], "marks": [], "images": [], "mentions": []}, ensure_ascii=False)


# 지연 순환 FK를 같은 트랜잭션 안에서 충족하는 발행 글/본문 쌍을 만든다.
def story_sql(number, author):
    return """INSERT INTO app.story(id,author_id,current_revision_id,kind,published_at)
      VALUES (%s,%s,%s,'written','2026-12-01T00:00:00Z');
      INSERT INTO app.published_revision(id,story_id,kind,title,payload,content_hash,reading_minutes)
      VALUES (%s,%s,'written','검증 본문','%s',%s,1);""" % (
          uid(number),uid(author),uid(number+1),uid(number+1),uid(number),document(),hash_sql())


# 발행 영수증의 소유자/본문/중복 명령 결속을 검증할 입력을 만든다.
def publish_receipt_sql(draft, actor, story, revision, receipt=60, operation=61):
    return """INSERT INTO app.publish_receipt(id,draft_id,actor_id,operation_id,request_fingerprint,
      expected_stored_version,terminal_stored_version,document_version,story_id,revision_id,published_at)
      VALUES (%s,%s,%s,%s,%s,1,2,0,%s,%s,CURRENT_TIMESTAMP);""" % (
          uid(receipt),uid(draft),uid(actor),uid(operation),hash_sql(),uid(story),uid(revision))


# 다른 event ID라도 같은 슬롯을 대표하는 예약 키를 의도적으로 재사용한다.
def schedule_sql(task, event, has_key=True):
    return """INSERT INTO app.outbox_event(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload,payload_hash,schedule_key)
      VALUES (%s,'notification',%s,'digest.schedule',%s,%s,1,CURRENT_TIMESTAMP,
      '{"policyVersion":"synthetic-only","channel":"app","frequency":"daily","slotStartUTC":"2026-12-01T00:00:00.000Z","slotEndUTC":"2026-12-02T00:00:00.000Z"}',%s,%s);""" % (
          uid(task),uid(event),uid(1),uid(1),hash_sql(),hash_sql('02') if has_key else 'NULL')


# 순번 상태와 입력 영수증을 한 트랜잭션에서 묶는 시험용 SQL이다.
def receipt_copy_sql(event):
    return """INSERT INTO app.measurement_receipt(event_id,reader_scope_hash,story_id,revision_id,payload_hash,
      policy_version,observed_at,state,author_id,intake_sequence)
      SELECT %s,reader_scope_hash,story_id,revision_id,payload_hash,policy_version,observed_at,'rejected',
      r.author_id,s.last_intake_sequence FROM app.measurement_receipt r JOIN app.measurement_author_state s
      ON s.author_id=r.author_id WHERE r.event_id=%s;"""%(uid(event),uid(101))


# 위치 UNIQUE와 충돌하지 않게 하여 음원 조각의 복합 PK만 시험한다.
def duplicate_segment_sql():
    return """INSERT INTO app.audio_segment(resource_id,resource_generation,ordinal,start_utf16,end_utf16,input_hash,output_locator)
      SELECT resource_id,resource_generation,ordinal,start_utf16,end_utf16,input_hash,'synthetic/duplicate-distinct-locator'
      FROM app.audio_segment WHERE resource_id=%s AND ordinal=0""" % uid(400)


# 독립 psql 연결의 출력과 오류를 수집하며 명시적 완료 표식으로 동기화한다.
class Session:
    # 각 연결은 별도 backend PID를 가지며 입력을 닫기 전까지 유지된다.
    def __init__(self, runner, label):
        self.runner = runner
        self.label = label
        self.lines = queue.Queue()
        self.transcript = []
        self.process = subprocess.Popen(runner.psql_args(), stdin=subprocess.PIPE,
                                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        text=True, bufsize=1, env=local_environment())
        self.closed = False
        runner.sessions.append(self)
        self.thread = threading.Thread(target=self.read_output, daemon=True)
        self.thread.start()
        self.send("SET application_name='ddl-test-%s'; SELECT pg_backend_pid();" % label)
        self.pid = int(self.until()[-1])

    # 출력 소비 스레드가 모든 결과를 보관하므로 실패한 작업도 누락되지 않는다.
    def read_output(self):
        for line in self.process.stdout:
            self.lines.put(line.rstrip("\n"))
        self.lines.put(None)

    # 명령 뒤의 고유 표식까지 수신해야 해당 연결의 작업 완료로 취급한다.
    def send(self, sql):
        self.process.stdin.write(sql + "\n\\echo __DDL_TEST_DONE__\n")
        self.process.stdin.flush()

    # 시간 제한 내의 표식/연결 종료를 구분하고 미완료를 성공으로 처리하지 않는다.
    def until(self, seconds=15):
        received = []
        deadline = time.monotonic() + seconds
        while True:
            remaining = deadline-time.monotonic()
            if remaining <= 0:
                raise TimeoutError("session deadline exceeded: " + self.label)
            try:
                line = self.lines.get(timeout=remaining)
            except queue.Empty as error:
                raise TimeoutError("session deadline exceeded: " + self.label) from error
            if line is None:
                raise AssertionError("session ended: " + "\n".join(self.transcript + received))
            self.transcript.append(line)
            if line == "__DDL_TEST_DONE__":
                return received
            received.append(line)

    # 미완료 트랜잭션을 롤백하고 프로세스 종료까지 회수한다.
    def close(self):
        if self.closed:
            return
        if self.process.poll() is None:
            self.process.stdin.write("ROLLBACK;\n\\q\n")
            self.process.stdin.flush()
        returncode = self.process.wait(timeout=15)
        self.thread.join(timeout=5)
        while not self.lines.empty():
            line = self.lines.get_nowait()
            if line is not None:
                self.transcript.append(line)
        (self.runner.work / (self.label + ".log")).write_text("\n".join(self.transcript))
        self.closed = True
        if returncode != 0:
            raise AssertionError("psql session failed: " + self.label)


# 새 클러스터의 생성·검증·종료를 소유하며 기존 DB 접속 인자를 받지 않는다.
class Runner:
    # 짧은 전용 경로는 Unix 소켓 길이 제한과 다른 세션의 데이터 충돌을 피한다.
    def __init__(self, pg_bin, result):
        self.bin = Path(pg_bin).resolve()
        self.result_path = Path(result).resolve()
        self.work = Path(tempfile.mkdtemp(prefix="kostolany-pg-", dir="/tmp"))
        self.work.chmod(0o700)
        self.data = self.work / "data"
        self.db = "kostolany_integration_review"
        self.started = False
        self.sessions = []
        self.data_tables = set()
        self.result = {"baseline": "fd77045", "status": "running", "scope": "isolated-general-postgresql",
                       "executedAtUTC": datetime.now(timezone.utc).isoformat(), "assertions": 0,
                       "supabasePlatform": "not_run", "springIntegration": "not_run",
                       "providerIntegration": "not_run", "checks": [], "concurrency": [],
                       "ddlSha256": {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in DDL_FILES}}
        self.result["validationSha256"] = {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in
            [Path(__file__), HERE/"validate_database.sql", HERE/"traceability.json"]}
        self.write_result()

    # 시작 직후의 running과 실패도 원자적으로 기록하여 과거 성공 파일이 남지 않게 한다.
    def write_result(self):
        temporary = self.result_path.with_name(self.result_path.name + ".tmp")
        try:
            temporary.write_text(json.dumps(self.result, ensure_ascii=False, indent=2) + "\n")
            temporary.replace(self.result_path)
        finally:
            if temporary.exists():
                temporary.unlink()

    # 명령의 실패와 출력을 로그에 보존하고 암묵적인 성공/skip을 허용하지 않는다.
    def command(self, args, label, input_text=None, expected=0):
        completed = subprocess.run([str(a) for a in args], input=input_text, text=True,
                                   capture_output=True, timeout=60, env=local_environment())
        (self.work / (label + ".log")).write_text(completed.stdout + completed.stderr)
        if completed.returncode != expected:
            raise AssertionError(label + ": " + completed.stdout[-2000:] + completed.stderr[-3500:])
        return completed.stdout.strip()

    # 지정된 private socket/DB/역할만 연결하며 사용자 psqlrc를 읽지 않는다.
    def psql_args(self, role="ddl_owner", database=None):
        return [self.bin / "psql", "-X", "-qAt", "-v", "ON_ERROR_STOP=1", "-v", "VERBOSITY=verbose",
                "-h", self.work, "-p", "55432", "-U", role, "-d", database or self.db]

    # 단일 SQL 결과를 반환하고 오류 로그를 별도 보존한다.
    def sql(self, sql, label="query", role="ddl_owner", database=None):
        self.data_tables.update(re.findall(r"(?:INSERT INTO|UPDATE|DELETE FROM) app\.(\w+)",sql))
        return self.command(self.psql_args(role, database), label, sql)

    # 기대 SQLSTATE가 실제 PostgreSQL에서 발생했는지 확인한다.
    def reject(self, sql, state, label, role="ddl_owner", constraint=None):
        self.data_tables.update(re.findall(r"(?:INSERT INTO|UPDATE|DELETE FROM) app\.(\w+)",sql))
        completed = subprocess.run(self.psql_args(role), input=sql, text=True, capture_output=True,
                                   timeout=30, env=local_environment())
        (self.work / (label + ".log")).write_text(completed.stdout + completed.stderr)
        actual_constraint = re.search(r"^CONSTRAINT NAME:[ \t]+(\S+)$", completed.stderr, re.M)
        actual_constraint = actual_constraint[1] if actual_constraint else None
        self.check(label, completed.returncode != 0 and (state + ":") in completed.stderr
                   and (constraint is None or constraint == actual_constraint),
                   {"expectedSQLState": state, "actualExit": completed.returncode,
                    "expectedConstraint": constraint, "actualConstraint": actual_constraint})

    # 실행 근거가 있는 판정만 결과 파일에 기록한다.
    def check(self, name, condition, detail=None):
        self.result["assertions"] += 1
        if name.startswith("catalog ") and condition:
            return
        self.result["checks"].append({"name": name, "passed": bool(condition), "detail": detail})
        if not condition:
            raise AssertionError(name + ": " + str(detail))

    # 빈 cluster와 FK 전용 Auth fixture를 준비하며 실제 관리 스키마를 복제하지 않는다.
    def start(self):
        version = self.command([self.bin / "postgres", "--version"], "binary-version")
        self.check("PostgreSQL major 17", bool(re.search(r"\b17\.", version)), version)
        self.command([self.bin / "initdb", "-D", self.data, "-U", "fixture_admin", "-A", "trust",
                      "--encoding=UTF8", "--locale=C"], "initdb")
        with (self.data / "postgresql.conf").open("a") as config:
            config.write("\nlisten_addresses=''\nunix_socket_directories='%s'\nport=55432\n"
                         "timezone='UTC'\nlog_min_messages=warning\n" % self.work)
        self.command([self.bin / "pg_ctl", "-D", self.data, "-l", self.work / "postgres.log",
                      "-w", "-t", "30", "start"], "start")
        self.started = True
        self.sql("CREATE ROLE ddl_owner LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE; "
                 "CREATE ROLE app_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE; "
                 "CREATE ROLE unrelated LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE; "
                 "CREATE DATABASE %s OWNER ddl_owner;" % self.db,
                 "roles", role="fixture_admin", database="postgres")
        self.auth_fixture()
        environment = self.sql("SELECT json_build_object('serverVersion',version(),'encoding',current_setting('server_encoding'),"
                               "'timezone',current_setting('TimeZone'),'address',inet_server_addr(),'database',current_database(),"
                               "'role',current_user,'superuser',(SELECT rolsuper FROM pg_roles WHERE rolname=current_user),"
                               "'listenAddresses',current_setting('listen_addresses'))", "environment")
        self.result["environment"] = json.loads(environment)
        self.result["environment"].update({"platform":platform.platform(),"machine":platform.machine(),
          "buildConfiguration":self.command([self.bin/"pg_config","--configure"],"build-config"),
          "databaseLocale":self.sql("SELECT datcollate||'/'||datctype FROM pg_database WHERE datname=current_database()","database-locale"),
          "extensions":json.loads(self.sql("SELECT json_agg(json_build_object('name',extname,'version',extversion)) FROM pg_extension","extensions")),
          "authFixture":"auth.users(id uuid primary key) only; owned by fixture_admin",
          "migrationRole":"ddl_owner (non-superuser); auth USAGE/REFERENCES only",
          "socketPortNumber":55432,"tcpListening":False})

    # FK 형태만 제공하는 합성 관리 객체는 앱 DDL과 다른 역할/절차로 생성한다.
    def auth_fixture(self):
        self.sql("CREATE SCHEMA auth; CREATE TABLE auth.users(id uuid PRIMARY KEY); "
                 "COMMENT ON TABLE auth.users IS '격리 FK 대상 전용 fixture. Supabase Auth 구현이 아니다.'; "
                 "COMMENT ON COLUMN auth.users.id IS '합성 인증 식별자다.'; "
                 "GRANT USAGE ON SCHEMA auth TO ddl_owner; GRANT REFERENCES ON auth.users TO ddl_owner; "
                 "INSERT INTO auth.users VALUES (%s),(%s),(%s);" % (uid(1), uid(2), uid(3)),
                 "auth-fixture", role="fixture_admin")

    # 네 파일은 각각 독립 트랜잭션이며 파일 단위 적용 결과를 구분한다.
    def apply(self):
        applied = []
        for path in DDL_FILES:
            self.command(self.psql_args() + ["-f", path], path.stem)
            applied.append(path.name)
        self.check("000 -> 010 -> 020 -> 030", len(applied) == 4, applied)

    # PostgreSQL이 해석한 실제 타입·NULL·default·FK와 추적표를 전체 대조한다.
    def catalog(self):
        manifest = json.loads((HERE / "traceability.json").read_text())["tables"]
        sql = """SELECT json_agg(x ORDER BY tab,col) FROM (
          SELECT c.relname tab,a.attname col,format_type(a.atttypid,a.atttypmod) typ,
          NOT a.attnotnull nullable,pg_get_expr(d.adbin,d.adrelid) def,
          (SELECT collname FROM pg_collation WHERE oid=a.attcollation) collation
          FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
          JOIN pg_attribute a ON a.attrelid=c.oid AND a.attnum>0 AND NOT a.attisdropped
          LEFT JOIN pg_attrdef d ON d.adrelid=c.oid AND d.adnum=a.attnum
          WHERE n.nspname='app' AND c.relkind='r') x"""
        actual = {(r["tab"], r["col"]): r for r in json.loads(self.sql(sql, "catalog-columns"))}
        expected = {(t["name"], c["name"]): c for t in manifest for c in t["columns"]}
        self.check("all catalog column identities", set(actual) == set(expected), len(actual))
        for key, column in expected.items():
            got = actual[key]
            typ = got["typ"].replace("character varying", "varchar").replace("character(", "char(").replace("timestamp(3) with time zone", "timestamptz(3)")
            declared = column["type"].replace(' COLLATE "C"', '')
            collation_ok = ' COLLATE "C"' not in column["type"] or got["collation"] == 'C'
            self.check("catalog " + ".".join(key), typ == declared and collation_ok and got["nullable"] == column["nullable"]
                       and normalize_default(got["def"]) == normalize_default(column["default"]),
                       {"type": typ, "nullable": got["nullable"], "default": got["def"]})
        foreign = json.loads(self.sql("""SELECT json_agg(x ORDER BY tab,name) FROM (
          SELECT r.relname tab,c.conname name,
          (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(c.conkey) WITH ORDINALITY k(num,ord) JOIN pg_attribute a ON a.attrelid=c.conrelid AND a.attnum=k.num) cols,
          nr.nspname||'.'||rr.relname target,
          (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(c.confkey) WITH ORDINALITY k(num,ord) JOIN pg_attribute a ON a.attrelid=c.confrelid AND a.attnum=k.num) target_cols,
          c.confdeltype deletion,c.condeferrable deferred,c.condeferred initially_deferred,c.convalidated validated
          FROM pg_constraint c JOIN pg_class r ON r.oid=c.conrelid JOIN pg_namespace n ON n.oid=r.relnamespace
          JOIN pg_class rr ON rr.oid=c.confrelid JOIN pg_namespace nr ON nr.oid=rr.relnamespace
          WHERE n.nspname='app' AND c.contype='f') x""", "catalog-fks"))
        actions = {"RESTRICT": "r", "CASCADE": "c", "NO ACTION": "a", "SET NULL": "n"}
        f_expected = sorted((t["name"], f["columns"].replace(" ", ""), f["target"] if "." in f["target"] else "app."+f["target"],
                             f["target_columns"].replace(" ", ""), actions[f["delete"]], f["deferred"])
                            for t in manifest for f in t["foreignKeys"])
        f_actual = sorted((f["tab"], f["cols"], f["target"], f["target_cols"], f["deletion"], f["deferred"]) for f in foreign)
        self.check("all foreign keys and delete actions", f_actual == f_expected and all(f["validated"] for f in foreign), len(foreign))
        counts=json.loads(self.sql("""SELECT json_agg(x ORDER BY name) FROM (
          SELECT r.relname name,(SELECT count(*) FROM pg_constraint c WHERE c.conrelid=r.oid AND c.contype<>'f') constraints,
          (SELECT count(*) FROM pg_index i WHERE i.indrelid=r.oid AND NOT EXISTS
          (SELECT 1 FROM pg_constraint c WHERE c.conrelid=r.oid AND c.conindid=i.indexrelid AND c.contype IN ('p','u','x'))) indexes
          FROM pg_class r JOIN pg_namespace n ON n.oid=r.relnamespace WHERE n.nspname='app' AND r.relkind='r') x""","catalog-counts"))
        by_name={row['name']:row for row in counts}
        self.check("all PK UNIQUE CHECK and explicit index counts",all(by_name[t['name']]['constraints']==t['constraintCount'] and by_name[t['name']]['indexes']==t['indexCount'] for t in manifest),len(counts))
        self.check("all deferred foreign keys initially deferred",all(f['deferred']==f['initially_deferred'] for f in foreign))
        self.result["catalog"] = {"tables": len(manifest), "columns": len(actual), "foreignKeys": len(foreign),
                                  "tableConstraints":sum(t['constraintCount'] for t in manifest),
                                  "explicitIndexes":sum(t['indexCount'] for t in manifest),"tableDetails":counts}
        fingerprint = self.sql("SELECT md5(string_agg(pg_get_constraintdef(c.oid), E'\\n' ORDER BY c.conname)) "
                               "FROM pg_constraint c JOIN pg_namespace n ON n.oid=c.connamespace WHERE n.nspname='app'", "catalog-fingerprint")
        return fingerprint

    # 실제 blocking PID를 관측해야 동시 실행 사례를 통과시킨다.
    def blocked(self, waiter, blocker):
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            value = self.sql("SELECT %d=ANY(pg_blocking_pids(%d))" % (blocker.pid, waiter.pid), "blocking-observation")
            if value == "t":
                return {"waiterPid": waiter.pid, "blockerPid": blocker.pid, "observedBlocking": True}
            time.sleep(0.02)
        raise AssertionError("independent connection blocking not observed")

    # 합성 객체의 관계만 준비하며 fixture 시간/숫자를 운영 정책으로 사용하지 않는다.
    def seed(self):
        sql = "BEGIN; INSERT INTO app.app_user(id,auth_subject) VALUES (%s,%s),(%s,%s),(%s,%s);" % tuple(uid(n) for n in [1,1,2,2,3,3])
        sql += "INSERT INTO app.profile(user_id,name) VALUES (%s,'격리 사용자');" % uid(1)
        sql += story_sql(10, 1) + story_sql(20, 1) + story_sql(30, 2)
        sql += """INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description)
          VALUES (%s,%s,'custom','검증 목록','검증 목록','');
          INSERT INTO app.list_item(list_id,story_id,incarnation,position) VALUES (%s,%s,%s,0),(%s,%s,%s,1);
          INSERT INTO app.draft(id,author_id,document,document_version) VALUES (%s,%s,'%s',0),(%s,%s,'%s',0);
          INSERT INTO app.measurement_author_state(author_id,last_intake_sequence,last_fact_sequence)
          VALUES (%s,3,2),(%s,0,0);
        """ % (uid(40),uid(1), uid(40),uid(10),uid(41),uid(40),uid(20),uid(42),
               uid(50),uid(1),document(),uid(51),uid(2),document(),uid(1),uid(2))
        for event, intake, state in [(101,1,'accepted'),(102,2,'pending'),(103,3,'accepted')]:
            sql += """INSERT INTO app.measurement_receipt(event_id,reader_scope_hash,visit_id,visit_sequence,story_id,revision_id,
              payload_hash,policy_version,observed_at,evidence,state,author_id,intake_sequence)
              VALUES (%s,%s,%s,1,%s,%s,%s,'synthetic-only','2026-12-01T12:00:00Z',
              '{"visibleMillis":30000,"foreground":true,"bodyPresented":true}','%s',%s,%d);""" % (
                  uid(event),hash_sql(),uid(event+1000),uid(10),uid(11),hash_sql(),state,uid(1),intake)
        for fact, sequence, event, metric in [(201,2,101,'view'),(202,1,103,'read')]:
            sql += """INSERT INTO app.recognized_measurement(id,author_id,author_sequence,source_event_id,story_id,utc_date,metric,recognition_key,policy_version)
              VALUES (%s,%s,%d,%s,%s,'2026-12-01','%s',%s,'synthetic-only');""" % (
                  uid(fact),uid(1),sequence,uid(event),uid(10),metric,hash_sql('01'))
        sql += """INSERT INTO app.aggregation_coverage(id,user_id,generation,policy_version,as_of,start_date,end_date_exclusive,
          source_watermark,story_set_hash,story_count,expected_cell_count)
          VALUES (%s,%s,1,'synthetic-only','2026-12-02T00:00:00Z','2026-12-01','2026-12-02',2,%s,2,2);
          INSERT INTO app.aggregation_story(coverage_id,story_id,revision_id,title,published_at,unlisted)
          VALUES (%s,%s,%s,'검증 본문','2026-12-01T00:00:00Z',false);
          INSERT INTO app.measurement_intake_cut(coverage_id,author_id,intake_watermark,pending_count,quarantined_count)
          VALUES (%s,%s,2,1,0);
          INSERT INTO app.audio_resource(id,story_id,revision_id,representation,input_digest,voice_binding_id,
          segmentation_version,segment_count,input_utf16_length) VALUES (%s,%s,%s,'body',%s,'synthetic-binding','synthetic-v1',2,20);
          INSERT INTO app.audio_segment(resource_id,resource_generation,ordinal,start_utf16,end_utf16,input_hash,output_locator)
          VALUES (%s,1,0,0,10,%s,'synthetic/1'),(%s,1,1,10,20,%s,'synthetic/2');
          INSERT INTO app.notification_preference(user_id,preference_key,choice_value) VALUES (%s,'writers','tailored');
          INSERT INTO app.device_registration(installation_id,proof_digest,proof_key_version,generation,user_id,auth_session_id,
          platform,environment,token_digest,token_ciphertext,token_key_version,permission,state)
          VALUES (%s,%s,1,1,%s,%s,'ios','development',%s,decode('01','hex'),1,'granted','active');
          INSERT INTO app.discussion(id,target_kind,story_id) VALUES (%s,'story',%s),(%s,'story',%s);
          INSERT INTO app.response(id,discussion_id,author_id,body) VALUES (%s,%s,%s,'부모 응답');
          INSERT INTO app.response(id,discussion_id,author_id,parent_id,body) VALUES (%s,%s,%s,%s,'자식 응답');
          INSERT INTO app.asset(id,uploader_id,purpose,origin) VALUES (%s,%s,'editor','library');
          INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,asset_id,start_offset)
          VALUES (%s,%s,'synthetic-image','image',%s,0);
          COMMIT;""" % (uid(300),uid(1),hash_sql(),uid(300),uid(10),uid(11),uid(300),uid(1),
            uid(400),uid(10),uid(11),hash_sql(),uid(400),hash_sql(),uid(400),hash_sql(),uid(1),
            uid(600),hash_sql(),uid(1),uid(610),hash_sql(),uid(700),uid(10),uid(701),uid(20),
            uid(710),uid(700),uid(1),uid(711),uid(700),uid(2),uid(710),uid(800),uid(1),uid(810),uid(50),uid(800))
        self.sql(sql, "seed-real-app-tables")
        self.check("valid relational fixture committed", True)

    # 실제 원본 테이블에서 FK·CHECK·NULL·삭제·지연 제약의 긍정/부정 입력을 대조한다.
    def relational_cases(self):
        cases = [
            ("profile not null", "UPDATE app.profile SET name=NULL", "23502"),
            ("profile NFC", "UPDATE app.profile SET name=U&'e\\0301'", "23514"),
            ("profile pronoun NULL element", "UPDATE app.profile SET pronouns=ARRAY[NULL::text]", "23514"),
            ("profile unknown metadata", "UPDATE app.profile SET public_metadata='{\"unknown\":1}'", "23514"),
            ("story wrong current revision", "BEGIN; UPDATE app.story SET current_revision_id=%s WHERE id=%s; COMMIT;" % (uid(21),uid(10)), "23503"),
            ("publish wrong owner", publish_receipt_sql(50,2,10,11), "23503"),
            ("publish wrong body revision", publish_receipt_sql(50,1,10,21), "23503"),
            ("response cross discussion parent", "UPDATE app.response SET discussion_id=%s WHERE id=%s" % (uid(701),uid(711)), "23503"),
            ("response deleted body retained", "UPDATE app.response SET deleted=true WHERE id=%s" % uid(710), "23514"),
            ("response parent physical deletion", "DELETE FROM app.response WHERE id=%s" % uid(710), "23503"),
            ("asset referenced physical deletion", "DELETE FROM app.asset WHERE id=%s" % uid(800), "23503"),
            ("list duplicate final position", "BEGIN; UPDATE app.list_item SET position=0; COMMIT;", "23505"),
            ("cut owner mismatch", "UPDATE app.measurement_intake_cut SET author_id=%s" % uid(2), "23503"),
            ("cut unknown gaps cannot seal", "UPDATE app.measurement_intake_cut SET pending_count=0,sealed_at=CURRENT_TIMESTAMP", "23514"),
            ("cut unresolved inputs cannot seal", "UPDATE app.measurement_intake_cut SET gap_count=0,sealed_at=CURRENT_TIMESTAMP", "23514"),
            ("fact prevents receipt purge", "DELETE FROM app.measurement_receipt WHERE event_id=%s" % uid(101), "23503"),
            ("measurement wrong body revision", "UPDATE app.measurement_receipt SET revision_id=%s WHERE event_id=%s" % (uid(21),uid(101)), "23503"),
            ("measurement pending cannot drop evidence", "UPDATE app.measurement_receipt SET visit_id=NULL,visit_sequence=NULL,evidence=NULL WHERE state='pending'", "23514"),
            ("audio partial ready", "UPDATE app.audio_segment SET state='ready'", "23514"),
            ("audio sending without lease", "UPDATE app.audio_segment SET state='sending'", "23514"),
            ("audio duplicate segment", duplicate_segment_sql(), "23505"),
            ("audio child prevents parent purge", "DELETE FROM app.audio_resource WHERE id=%s" % uid(400), "23503"),
            ("device active without permission", "UPDATE app.device_registration SET permission='denied'", "23514"),
            ("device active without user", "UPDATE app.device_registration SET user_id=NULL,auth_session_id=NULL", "23514"),
            ("digest schedule missing key", schedule_sql(500,501,False), "23514"),
            ("mention missing end offset", "INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,mentioned_user_id,start_offset) VALUES (%s,%s,'mention','mention',%s,0)" % (uid(811),uid(50),uid(2)), "23514"),
            ("ready Unsplash missing dimensions", "INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,ready_at) VALUES (%s,%s,'editor','unsplash','ready','synthetic','{}',CURRENT_TIMESTAMP)" % (uid(801),uid(1)), "23514"),
            ("ready Unsplash missing width only", "INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,width,height,ready_at) VALUES (%s,%s,'editor','unsplash','ready','synthetic','{}',NULL,1,CURRENT_TIMESTAMP)" % (uid(801),uid(1)), "23514"),
            ("ready Unsplash missing height only", "INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,width,height,ready_at) VALUES (%s,%s,'editor','unsplash','ready','synthetic','{}',1,NULL,CURRENT_TIMESTAMP)" % (uid(801),uid(1)), "23514"),
        ]
        constraints={"audio duplicate segment":"db_aud_03_pk","mention missing end offset":"db_cnt_08_4"}
        constraints.update({name:"db_ast_01_17" for name,_,_ in cases if name.startswith("ready Unsplash missing")})
        for name, sql, code in cases:
            self.reject(sql, code, name,constraint=constraints.get(name))
        self.sql("BEGIN; UPDATE app.list_item SET position=1-position; SET CONSTRAINTS ALL IMMEDIATE; ROLLBACK;", "deferred-list-swap")
        self.check("deferred list swap accepted", True)
        self.sql("BEGIN; UPDATE app.response SET deleted=true,body=NULL WHERE id=%s; COMMIT;" % uid(710), "response-tombstone")
        self.check("response tombstone preserves child", self.sql("SELECT count(*) FROM app.response WHERE parent_id=%s" % uid(710)) == "1")
        cascade=self.sql("BEGIN; DELETE FROM app.draft WHERE id=%s; SELECT count(*) FROM app.document_reference WHERE draft_id=%s; ROLLBACK;" % (uid(50),uid(50)), "draft-reference-cascade")
        self.check("draft purge cascades only draft references",cascade=="0")
        self.check("draft rollback restores reference", self.sql("SELECT count(*) FROM app.document_reference WHERE draft_id=%s" % uid(50)) == "1")
        self.sql("BEGIN; INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,mentioned_user_id,start_offset,end_offset) VALUES (%s,%s,'mention','mention',%s,0,1); ROLLBACK;"%(uid(811),uid(50),uid(2)),"valid-mention-range")
        self.sql("BEGIN; INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,width,height,ready_at) VALUES (%s,%s,'editor','unsplash','ready','synthetic','{}',1,1,CURRENT_TIMESTAMP); ROLLBACK;"%(uid(801),uid(1)),"valid-external-dimensions")
        self.check("NULL fixes preserve positive reference/dimension shapes",True)

    # 서로 다른 backend를 실제로 겹치고 blocker 관측과 최종 상태를 함께 확인한다.
    def concurrency_cases(self):
        a, b = Session(self,"schedule-a"), Session(self,"schedule-b")
        try:
            a.send("BEGIN;" + schedule_sql(500,501)); a.until()
            statement = schedule_sql(502,503).rstrip(";") + " ON CONFLICT (producer,consumer,scope_id,schedule_key) DO NOTHING RETURNING id"
            b.send("BEGIN; WITH inserted AS (" + statement + ") SELECT count(*) FROM inserted;")
            evidence = self.blocked(b,a)
            a.send("COMMIT;"); a.until()
            self.check("concurrent same-slot dedup", b.until() == ["0"])
            b.send("COMMIT;"); b.until()
            self.check("one committed schedule after collision",self.sql("SELECT count(*) FROM app.outbox_event WHERE consumer='digest.schedule'")=="1")
            self.result["concurrency"].append({"name":"same digest slot different event IDs",**evidence})
        finally:
            a.close(); b.close()
        a, b = Session(self,"sequence-a"), Session(self,"sequence-b")
        try:
            allocate = "DO $$ BEGIN PERFORM 1 FROM app.app_user WHERE id=%s FOR UPDATE; END $$; UPDATE app.measurement_author_state SET last_intake_sequence=last_intake_sequence+1 WHERE author_id=%s RETURNING last_intake_sequence;" % (uid(1),uid(1))
            a.send("BEGIN;"+allocate+receipt_copy_sql(104)); self.check("first allocation 4",a.until()==["4"])
            b.send("BEGIN;"+allocate+receipt_copy_sql(105))
            evidence = self.blocked(b,a)
            a.send("ROLLBACK;"); a.until()
            self.check("rollback releases uncommitted sequence", b.until()==["4"])
            b.send("COMMIT;"); b.until()
            self.check("rolled back receipt absent",self.sql("SELECT count(*) FROM app.measurement_receipt WHERE event_id=%s"%uid(104))=="0")
            self.check("committed sequence has matching receipt",self.sql("SELECT intake_sequence FROM app.measurement_receipt WHERE event_id=%s"%uid(105))=="4")
            self.sql("DELETE FROM app.measurement_receipt WHERE event_id=%s;"%uid(105),"terminal-fixture-purge")
            self.check("purge cannot reuse committed sequence with state protocol",self.sql("BEGIN;"+allocate+"COMMIT;","post-purge-sequence")=="5")
            self.result["concurrency"].append({"name":"sequence allocation and rollback",**evidence})
        finally:
            a.close(); b.close()
        a, b = Session(self,"optimistic-a"), Session(self,"optimistic-b")
        try:
            update = "WITH changed AS (UPDATE app.notification_preference SET choice_value='all',version=version+1 WHERE user_id=%s AND preference_key='writers' AND version=1 RETURNING version) SELECT count(*) FROM changed;"%uid(1)
            a.send("BEGIN;"+update); self.check("first version writer",a.until()==["1"])
            b.send("BEGIN;"+update); evidence=self.blocked(b,a)
            a.send("COMMIT;");a.until()
            self.check("stale expectedVersion changes zero rows",b.until()==["0"])
            b.send("COMMIT;");b.until()
            self.result["concurrency"].append({"name":"optimistic version collision",**evidence})
        finally:
            a.close();b.close()
        a,b=Session(self,"publish-a"),Session(self,"publish-b")
        try:
            lock="SELECT state FROM app.draft WHERE id=%s FOR UPDATE;"%uid(50)
            a.send("BEGIN;"+lock);self.check("first publish editable",a.until()==["editable"])
            b.send("BEGIN;"+lock);evidence=self.blocked(b,a)
            a.send(story_sql(70,1)+publish_receipt_sql(50,1,70,71)+
                   "INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) SELECT %s,%s,occurrence_key,kind,asset_id,start_offset FROM app.document_reference WHERE draft_id=%s; DELETE FROM app.document_reference WHERE draft_id=%s;"%(uid(812),uid(71),uid(50),uid(50))+
                   "UPDATE app.draft SET state='published',document=NULL,stored_version=2,terminal_at=CURRENT_TIMESTAMP WHERE id=%s; COMMIT;"%uid(50));a.until()
            self.check("second publish sees terminal draft",b.until()==["published"])
            b.send("SELECT story_id FROM app.publish_receipt WHERE draft_id=%s; COMMIT;"%uid(50))
            self.check("lost response recovers same story",b.until()==[uid(70).strip("'")])
            self.check("one committed publish receipt",self.sql("SELECT count(*) FROM app.publish_receipt WHERE draft_id=%s"%uid(50))=="1")
            self.check("reference transferred with publish",self.sql("SELECT (SELECT count(*) FROM app.document_reference WHERE draft_id=%s)||'/'||(SELECT count(*) FROM app.document_reference WHERE revision_id=%s)"%(uid(50),uid(71)))=="0/1")
            self.result["concurrency"].append({"name":"publish lock and response recovery",**evidence})
        finally:
            a.close();b.close()
        a,b=Session(self,"purge-a"),Session(self,"purge-b")
        try:
            a.send("BEGIN; SELECT id FROM app.audio_resource WHERE id=%s FOR UPDATE;"%uid(400));a.until()
            # 삭제 경쟁의 SQLSTATE를 서버에서 포착하되 FK를 제거하거나 바꾸지 않는다.
            b.send("BEGIN; DO $$ BEGIN BEGIN DELETE FROM app.audio_resource WHERE id=%s; RAISE EXCEPTION 'purge accepted'; EXCEPTION WHEN foreign_key_violation THEN RAISE NOTICE 'EXPECTED_23503'; END; END $$;"%uid(400))
            evidence=self.blocked(b,a)
            a.send("COMMIT;");a.until()
            self.check("in-progress audio purge waits and rejects",any("EXPECTED_23503" in x for x in b.until()))
            b.send("ROLLBACK;");b.until()
            self.result["concurrency"].append({"name":"worker parent lock versus purge",**evidence})
        finally:
            a.close();b.close()

    # 집계 cut/음원 완성/세대 fence는 명시한 SQL 절차의 검증이며 DB CHECK 단독 보장이 아니다.
    def protocol_cases(self):
        count = self.sql("""SELECT count(*) FROM app.recognized_measurement f
          JOIN app.measurement_receipt r ON r.event_id=f.source_event_id AND r.author_id=f.author_id
          JOIN app.aggregation_coverage c ON c.user_id=f.author_id
          JOIN app.measurement_intake_cut cut ON cut.coverage_id=c.id AND cut.author_id=f.author_id
          WHERE f.author_sequence<=c.source_watermark AND r.intake_sequence<=cut.intake_watermark""","two-watermark-query")
        self.check("fact watermark plus intake cut excludes late receipt",count=="1")
        self.check("fact watermark alone leaks late receipt",self.sql("SELECT count(*) FROM app.recognized_measurement WHERE author_sequence<=2")=="2")
        self.check("unresolved receipt counted inside cut",self.sql("SELECT count(*) FROM app.measurement_receipt WHERE author_id=%s AND intake_sequence<=2 AND state IN ('pending','quarantined')"%uid(1))=="1")
        sealed=self.sql("""BEGIN; UPDATE app.measurement_receipt SET state='rejected',result_code='SYNTHETIC' WHERE event_id=%s RETURNING event_id;
          UPDATE app.measurement_intake_cut SET pending_count=0,gap_count=0,covered_from='2026-12-01T00:00:00Z',
          covered_until='2026-12-02T00:00:00Z',collector_version='synthetic-only',collector_evidence_hash=%s,sealed_at=CURRENT_TIMESTAMP RETURNING coverage_id;
          ROLLBACK;"""%(uid(102),hash_sql()),"synthetic-cut-seal")
        self.check("complete synthetic collection proof accepted",sealed.splitlines()==[uid(102).strip("'"),uid(300).strip("'")])
        retained=self.sql("""BEGIN; UPDATE app.measurement_receipt SET visit_id=NULL,visit_sequence=NULL,evidence=NULL WHERE event_id=%s RETURNING event_id;
          UPDATE app.measurement_author_state SET admission_closed_before='2026-12-02',closure_policy_version='synthetic-only' WHERE author_id=%s;
          SELECT visit_id IS NULL AND visit_sequence IS NULL AND evidence IS NULL AND payload_hash IS NOT NULL
          AND reader_scope_hash IS NOT NULL AND state='accepted' FROM app.measurement_receipt WHERE event_id=%s;
          SELECT admission_closed_before=DATE '2026-12-02' AND closure_policy_version='synthetic-only'
          FROM app.measurement_author_state WHERE author_id=%s; ROLLBACK;"""%(uid(101),uid(1),uid(101),uid(1)),"minimal-receipt-retention")
        self.check("terminal evidence purge preserves idempotency marker",retained.splitlines()==[uid(101).strip("'"),"t","t"])
        self.sql("BEGIN; UPDATE app.device_registration SET user_id=%s,auth_session_id=%s,generation=2,version=2; UPDATE app.device_registration SET user_id=%s,auth_session_id=%s,generation=3,version=3; COMMIT;"%(uid(2),uid(611),uid(1),uid(612)),"account-aba")
        changed=self.sql("WITH changed AS (UPDATE app.device_registration SET state='unbound',user_id=NULL,auth_session_id=NULL,token_digest=NULL,token_ciphertext=NULL,token_key_version=NULL WHERE installation_id=%s AND user_id=%s AND generation=1 RETURNING 1) SELECT count(*) FROM changed"%(uid(600),uid(1)),"stale-device-detach")
        self.check("A-B-A late detach fence changes zero rows",changed=="0")
        stale=self.sql("BEGIN; UPDATE app.audio_resource SET generation=2 WHERE id=%s;"%uid(400)+
                 "WITH changed AS (UPDATE app.audio_resource SET state='failed' WHERE id=%s AND generation=1 RETURNING 1) SELECT count(*) FROM changed; ROLLBACK;"%uid(400),"old-audio-generation")
        self.check("old audio generation cannot finalize current resource",stale=="0")
        # 전체 조각의 수·순번·시작/끝·이웃 경계를 서버가 조회하여 판정하는 절차다.
        plan="""SELECT count(*)=max(segment_count) AND min(ordinal)=0 AND max(ordinal)=max(segment_count)-1
          AND min(start_utf16)=0 AND max(end_utf16)=max(input_utf16_length)
          AND bool_and(previous_end IS NULL OR previous_end=start_utf16) AND bool_and(state='ready')
          FROM (SELECT s.*,r.segment_count,r.input_utf16_length,
          lag(s.end_utf16) OVER (ORDER BY s.ordinal) previous_end FROM app.audio_segment s
          JOIN app.audio_resource r ON r.id=s.resource_id AND r.generation=s.resource_generation WHERE r.id=%s) pieces"""%uid(400)
        self.check("pending pieces cannot complete audio",self.sql(plan)=="f")
        self.sql("UPDATE app.audio_segment SET state='ready',sha256=%s,duration_ms=100,byte_length=100;"%hash_sql(),"synthetic-segment-ready")
        self.check("contiguous complete synthetic audio plan",self.sql(plan)=="t")
        self.sql("UPDATE app.audio_segment SET start_utf16=11 WHERE ordinal=1;","audio-gap")
        self.check("audio gap rejected by complete-plan query",self.sql(plan)=="f")
        self.sql("UPDATE app.audio_segment SET start_utf16=10 WHERE ordinal=1;","audio-gap-restore")
        self.result["applicationResponsibilities"]=["SQL lock/CAS/cut queries must be implemented in Spring application transactions",
          "reader identity/day keys/real collection proof", "audio decoding, synthesis and final bytes",
          "Auth/JWT/device verification/current entitlement", "retention approval and before-boundary admission rejection"]
        self.result["applicationResponsibilities"].append("document JSON/reference correspondence and real file bytes are not established by relational fixtures")

    # fixture 역할 분리는 실제 Supabase role/RLS/Data API 설정의 증거가 아니다.
    def permission_cases(self):
        self.reject("SELECT * FROM app.app_user;","42501","unrelated app access denied",role="unrelated")
        self.sql("GRANT USAGE ON SCHEMA app TO unrelated;","fixture-schema-usage-only")
        self.reject("SELECT app.utf16_length('가');","42501","PUBLIC function access denied",role="unrelated")
        self.check("function EXECUTE revoked independently of schema USAGE",self.sql("SELECT has_schema_privilege('unrelated','app','USAGE') AND NOT has_function_privilege('unrelated','app.utf16_length(text)','EXECUTE')")=="t")
        self.sql("REVOKE USAGE ON SCHEMA app FROM unrelated;","fixture-schema-usage-revoke")
        self.reject("INSERT INTO auth.users VALUES (%s);"%uid(999),"42501","migration cannot write managed fixture")
        self.sql("GRANT USAGE ON SCHEMA app TO app_runtime; GRANT SELECT,INSERT,UPDATE,DELETE ON ALL TABLES IN SCHEMA app TO app_runtime; GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA app TO app_runtime;","fixture-runtime-grants")
        self.check("runtime application read",self.sql("SELECT count(*) FROM app.app_user",role="app_runtime")=="3")
        self.sql("BEGIN; UPDATE app.profile SET bio='시험' WHERE user_id=%s; ROLLBACK;"%uid(1),"runtime-valid-update",role="app_runtime")
        self.reject("CREATE TABLE app.forbidden(id integer);","42501","runtime DDL denied",role="app_runtime")
        self.reject("SELECT * FROM auth.users;","42501","runtime managed fixture access denied",role="app_runtime")

    # 보호 장치를 제거한 전용 트랜잭션으로 반례가 실제로 수용되는지 확인하고 항상 되돌린다.
    def mutation_controls(self):
        self.reject("BEGIN; ALTER TABLE app.audio_segment DROP CONSTRAINT db_aud_03_pk; "
                    "INSERT INTO app.audio_segment SELECT * FROM app.audio_segment; ROLLBACK;",
                    "23505","old audio test masked missing PK",constraint="db_aud_03_loc")
        accepted=self.sql("BEGIN; ALTER TABLE app.audio_segment DROP CONSTRAINT db_aud_03_pk; "
                          "WITH inserted AS ("+duplicate_segment_sql()+" RETURNING 1) SELECT count(*) FROM inserted; ROLLBACK;",
                          "missing-audio-PK-control")
        self.check("new duplicate test exposes missing audio PK",accepted=="1")
        mention=self.sql("""BEGIN; ALTER TABLE app.document_reference DROP CONSTRAINT db_cnt_08_4;
          ALTER TABLE app.document_reference ADD CONSTRAINT db_cnt_08_4 CHECK
          (start_offset>=0 AND ((kind='image' AND end_offset IS NULL) OR (kind='mention' AND end_offset>start_offset)));
          INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,mentioned_user_id,start_offset)
          VALUES (%s,%s,'mention','mention',%s,0) RETURNING end_offset IS NULL; ROLLBACK;"""%(uid(811),uid(51),uid(2)),"old-mention-CHECK-control")
        self.check("missing mention NULL guard exposes original defect",mention=="t")
        asset=self.sql("""BEGIN; ALTER TABLE app.asset DROP CONSTRAINT db_ast_01_17;
          ALTER TABLE app.asset ADD CONSTRAINT db_ast_01_17 CHECK
          (state NOT IN ('ready','deleting','deleted') OR ((origin='unsplash' AND provider_metadata IS NOT NULL AND width>0 AND height>0)
          OR (origin<>'unsplash' AND num_nonnulls(storage_bucket,storage_key,mime_type,byte_size,width,height,sha256)=7)));
          INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,provider_metadata,ready_at)
          VALUES (%s,%s,'editor','unsplash','ready','synthetic','{}',CURRENT_TIMESTAMP)
          RETURNING width IS NULL AND height IS NULL; ROLLBACK;"""%(uid(801),uid(1)),"old-asset-CHECK-control")
        self.check("missing dimension NULL guards expose original defect",asset=="t")
        null_function="""CREATE OR REPLACE FUNCTION app.utf16_length(value text) RETURNS integer
          LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE SET search_path=pg_catalog AS 'SELECT NULL::integer';"""
        old_guard=self.sql("BEGIN;"+null_function+"DO $$ BEGIN IF app.utf16_length('')<>0 THEN RAISE EXCEPTION 'old guard'; END IF; END $$; SELECT app.utf16_length('') IS NULL; ROLLBACK;","old-SQL-NULL-assertion-control")
        self.check("old SQL assertion misses unexpected NULL",old_guard=="t")
        mutated=(HERE/'validate_database.sql').read_text().replace("BEGIN;","BEGIN;"+null_function,1)
        self.reject(mutated,"P0001","SQL vectors reject unexpected NULL")
        self.check("mutation rollback restores UTF16 function",self.sql("SELECT app.utf16_length('')")=="0")
        self.result["databaseMutationControls"]={"count":6,"scope":"isolated transactions rolled back; app DDL files unchanged",
          "cases":["old audio test rejected by unrelated locator unique", "new duplicate accepted only after PK removal",
                   "missing mention NULL guard", "missing external dimension NULL guards",
                   "old SQL assertion ignores unexpected NULL", "revised SQL assertion rejects unexpected NULL"]}

    # 작은 합성 데이터의 SELECT 실행 계획만 확인하며 운영 성능/부하 통과로 해석하지 않는다.
    def explain_cases(self):
        queries={"list ordering":"SELECT story_id FROM app.list_item WHERE list_id=%s ORDER BY position LIMIT 20"%uid(40),
          "unresolved intake":"SELECT event_id FROM app.measurement_receipt WHERE author_id=%s AND state IN ('pending','quarantined') AND intake_sequence<=2 ORDER BY intake_sequence"%uid(1),
          "pending outbox":"SELECT id FROM app.outbox_event WHERE state='pending' AND next_attempt_at<=CURRENT_TIMESTAMP ORDER BY next_attempt_at,id LIMIT 20"}
        self.result["syntheticQueryPlans"]={}
        for name,query in queries.items():
            plan=json.loads(self.sql("EXPLAIN (ANALYZE,BUFFERS,FORMAT JSON) "+query,"explain-"+name))
            self.check("SELECT plan executed "+name,"Actual Rows" in plan[0]["Plan"])
            self.result["syntheticQueryPlans"][name]=plan

    # 파일별 rollback과 신규 DB 재적용을 구분하고 원래 DB의 상태를 보존한다.
    def recovery_cases(self, first_fingerprint):
        self.reject("BEGIN;"+story_sql(90,2)+publish_receipt_sql(51,1,90,91,62,63)+"COMMIT;","23503","atomic-publish-failure")
        self.check("failed publish rolled back story and revision",self.sql("SELECT (SELECT count(*) FROM app.story WHERE id=%s)+(SELECT count(*) FROM app.published_revision WHERE id=%s)"%(uid(90),uid(91)))=="0")
        self.reject(DDL_FILES[0].read_text(),"P0001","existing-app-guard")
        self.check("existing app guard preserves data",self.sql("SELECT count(*) FROM app.app_user")=="3")
        original_db=self.db
        self.db="kostolany_integration_recovery"
        try:
            self.sql("CREATE DATABASE %s OWNER ddl_owner;"%self.db,"create-recovery-db",role="fixture_admin",database="postgres")
            # 관리 객체가 없으면 앱 스키마 생성보다 먼저 실패해야 한다.
            self.reject(DDL_FILES[0].read_text(),"P0001","missing-auth-prerequisite")
            self.check("missing auth leaves no app schema",self.sql("SELECT count(*) FROM pg_namespace WHERE nspname='app'")=="0")
            self.auth_fixture()
            self.command(self.psql_args()+["-f",DDL_FILES[0]],"recovery-000")
            for path,expected_tables in [(DDL_FILES[1],0),(DDL_FILES[2],68),(DDL_FILES[3],70)]:
                content=path.read_text()
                self.reject(content.rsplit("COMMIT;",1)[0]+"SELECT 1/0; COMMIT;","22012","injected-failure-"+path.stem)
                tables=self.sql("SELECT count(*) FROM pg_tables WHERE schemaname='app'")
                self.check("file rollback preserves prior files "+path.name,tables==str(expected_tables),tables)
                self.command(self.psql_args()+["-f",path],"recovery-"+path.stem)
            self.check("clean database rebuild matches constraints",self.catalog()==first_fingerprint)
            self.command(self.psql_args()+["-f",HERE/"validate_database.sql"],"recovery-existing-validation")
            self.check("clean database SQL validation repeated",True)
        finally:
            self.db=original_db

    # 항상 이번에 생성한 cluster만 중지하고 데이터만 정리하며 로그는 별도로 남긴다.
    def close(self):
        errors = []
        for session in self.sessions:
            try:
                session.close()
            except Exception as error:
                errors.append(str(error))
        stop_needed = self.started or (self.data / "postmaster.pid").exists()
        stopped = not stop_needed
        try:
            if stop_needed:
                self.command([self.bin / "pg_ctl", "-D", self.data, "-m", "fast", "-w", "stop"], "stop")
                stopped = True
            if self.data.exists():
                shutil.rmtree(self.data)
        except Exception as error:
            errors.append(str(error))
        self.result["cleanup"] = {"stopAttempted": stop_needed, "clusterStopped": stopped,
                                  "dataRemoved": not self.data.exists(), "errors": errors,
                                  "logsDirectory": str(self.work), "externalTCPPort": None}
        self.result["dataScenarioTables"] = sorted(self.data_tables)
        for paths, recorded in [(DDL_FILES,self.result['ddlSha256']),
                                ([Path(__file__),HERE/'validate_database.sql',HERE/'traceability.json'],self.result['validationSha256'])]:
            try:
                if any(hashlib.sha256(p.read_bytes()).hexdigest()!=recorded[p.name] for p in paths):
                    errors.append("validation inputs changed during execution")
            except OSError as error:
                errors.append("validation input unavailable: " + str(error))
        if errors:
            self.result["status"] = "failed"
            self.result["cleanupFailure"] = "; ".join(errors)
        self.write_result()
        if errors:
            raise RuntimeError(self.result["cleanupFailure"])


# PostgreSQL이 추가하는 동등한 cast만 제거하고 값 자체는 보존한다.
def normalize_default(value):
    if value is None:
        return None
    return re.sub(r"::(?:character varying|text\[\]|text|jsonb|bigint|integer|smallint)", "", value).strip()


# 실패 시에도 전용 cluster를 정리하고 결과를 남긴다.
def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pg-bin", required=True)
    parser.add_argument("--result", default=str(HERE / "database-execution-result.json"))
    args = parser.parse_args()
    runner = Runner(args.pg_bin, args.result)
    try:
        runner.start()
        runner.apply()
        fingerprint=runner.catalog()
        runner.command(runner.psql_args() + ["-f", HERE / "validate_database.sql"], "existing-sql-validation")
        runner.check("existing validate_database.sql", True)
        runner.seed()
        runner.relational_cases()
        runner.concurrency_cases()
        runner.protocol_cases()
        runner.permission_cases()
        runner.mutation_controls()
        runner.explain_cases()
        runner.recovery_cases(fingerprint)
        runner.result["status"] = "passed"
    except BaseException as error:
        runner.result["status"] = "failed"
        runner.result["failure"] = str(error)
        raise
    finally:
        runner.close()
        print(json.dumps({"status": runner.result["status"], "result": str(runner.result_path),
                          "logs": str(runner.work)}, ensure_ascii=False))


if __name__ == "__main__":
    main()
