"""서비스6의 오류 위치·실행 근거·변경 경계를 검사하며 DB나 공급자에 연결하지 않는다."""
from copy import deepcopy
from datetime import datetime, timezone
from pathlib import Path
from contextlib import redirect_stdout
from unittest.mock import patch
import hashlib
import io
import json
import re
import runpy
import subprocess

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
BASELINE = "36993799e5cc538b60467667595f6cea8a99dfa0"
OAS_PATH = "AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json"
TRACE_PATH = "AGENT/DESIGN/DB_API_INTEGRATION/validation/traceability.json"
RESPONSE_ADDITIONS = {
    "API-AST-001": ("502", "외부 응답 형식 불량은 PROVIDER_RESPONSE_INVALID, retry=later. 원문 E-PROVIDER 계약을 따른다."),
    "API-MED-002": ("422", "지원하지 않는 합성 입력 크기/언어는 AUDIO_INPUT_UNSUPPORTED, retry=none. 입력을 잘라 성공시키지 않는다."),
}
PROVIDER_APIS = {"API-MEM-008", "API-MEM-009"}
UUID_INPUT_PATTERN = r"^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"
ERROR_HEADERS = {
    "AppErrorRequestId": {"description": "서버 UUID. 오류 JSON requestId와 같은 값이다.", "required": True,
                          "schema": {"$ref": "#/components/schemas/UUID"}},
    "AppErrorCacheControl": {"description": "오류 응답에도 private, no-store를 적용한다.", "required": True,
                             "schema": {"type": "string"}},
    "TemporaryRetryAfter": {"description": "일시 장애에서 재시도 대기를 지정할 때의 정수 초. 이 시간 전 재요청하지 않는다. 미설정/영구 오류의 해결 시각이나 쓰기 rollback을 뜻하지 않는다.",
                            "required": False, "schema": {"type": "integer", "minimum": 1}},
}
count = 0


# 검사 실패를 즉시 드러내며 실행하지 않은 검사를 성공으로 기록하지 않는다.
def check(value, message):
    global count
    count += 1
    if not value:
        raise AssertionError(message)


def uuid_input_contract(document):
    """서비스7에서 ACCOUNT의 기존 UUID 대소문자 정규화 계약을 보완한 범위만 확인한다."""
    pattern = document["components"]["schemas"]["UUID"]["pattern"]
    check(pattern == UUID_INPUT_PATTERN, "UUID input normalization contract changed")
    for value in ["FFFFFFFF-FFFF-4FFF-8FFF-FFFFFFFFFFFF", "ffffffff-ffff-4fff-8fff-ffffffffffff"]:
        check(re.fullmatch(pattern, value) is not None, "UUID canonical input case rejected")
    for value in ["1-1-1-1-1", "ffffffff-ffff-1fff-8fff-ffffffffffff"]:
        check(re.fullmatch(pattern, value) is None, "Invalid UUID accepted")


# 기준 커밋의 파일을 작업 트리 변경 없이 읽는다.
def baseline_bytes(name):
    return subprocess.check_output(["git", "show", BASELINE + ":" + name], cwd=ROOT)


# API 식별자별 연산을 만들고 중복 식별자를 거절한다.
def operations(document):
    values = [op for methods in document["paths"].values() for op in methods.values()]
    result = {op["x-api-id"]: op for op in values}
    check(len(result) == len(values), "duplicate operation identity")
    return result


# 상세 문서의 오류 예시와 본문에서 확인한 응답 내 위치를 검사한다.
def error_metadata(document):
    ops = operations(document)
    document_names = {p.stem for p in (ROOT / "AGENT/DESIGN").rglob("*.md")}
    for aid, op in ops.items():
        codes = op.get("x-error-codes", [])
        check(not (set(codes) & (document_names | {"EXAMPLE_SIGNATURE"})), aid + " non-error token")
        check(len(codes) == len(set(codes)), aid + " repeated error code")
    # ACCOUNT의 fieldErrors 예시와 CNT-005의 본문 오류 위치를 독립 기대값으로 사용한다.
    field_only = {
        "API-ACC-002": {"INVALID_FORMAT", "REQUIRED"},
        "API-ACC-006": {"MIN_ITEMS"},
        "API-ACC-008": {"INVALID_ENUM"},
        "API-ACC-010": {"INVALID_STEP", "INVALID_TYPE"},
        "API-CNT-005": {"LINE_COUNT"},
        "API-MEM-004": {"INVALID_PROOF"},
        "API-STA-001": {"INVALID_MONTH"},
    }
    for aid, codes in field_only.items():
        check(not codes.intersection(ops[aid]["x-error-codes"]), aid + " field code used as HTTP error")
        check(codes.issubset(ops[aid].get("x-field-error-codes", [])), aid + " field location missing")
    # 자산 선택 token 오류는 실제 최상위 오류이며 이름이 비슷하다고 필드 오류로 옮기지 않는다.
    check("INVALID_SELECTION" in ops["API-AST-002"]["x-error-codes"], "valid top-level selection error lost")
    check("AUDIO_RESOURCE_UNAVAILABLE" not in ops["API-MED-003"]["x-error-codes"], "resource result mistaken for HTTP error")
    check("AUDIO_RESOURCE_UNAVAILABLE" in ops["API-MED-003"].get("x-result-error-codes", []), "resource result location missing")
    for e in json.loads((HERE / "examples.json").read_text()):
        if e["role"] != "error":
            continue
        op = ops["API-" + e["api"]]
        check(e["value"]["code"] in op["x-error-codes"], e["api"] + " top-level example")
        for field in e["value"].get("fieldErrors", []):
            check(field["code"] in op.get("x-field-error-codes", []), e["api"] + " field example")


# 실행 결과의 제한된 DML 대상과 추적표를 대조하며 전수 업무 실행으로 확대하지 않는다.
def execution_coverage(trace, execution):
    covered = {t["name"] for t in trace["tables"] if t["databaseExecution"]["dataScenario"] == "covered"}
    check(covered == set(execution["dataScenarioTables"]), "execution/trace table coverage differs")
    for table in trace["tables"]:
        if table["name"] in {"topic", "related_topic", "story_day_aggregate"}:
            check("validate_database.sql" in table["databaseExecution"]["scope"], "limited SQL source missing")


# 원문에 이미 있는 두 HTTP 오류에 사용할 공통 Error 응답 형식을 만든다.
def documented_error_response(api):
    return {"description": RESPONSE_ADDITIONS[api][1],
            "content": {"application/json": {"schema": {"$ref": "#/components/schemas/Error"}}}}


# 원본 연산의 명시 오류 상태와 공통 표에서 보완한 응답 위치를 대조한다.
def response_status_contract(document):
    ops = operations(document)
    for api, op in ops.items():
        source = op["x-contract-source"]
        text = (ROOT / source["path"]).read_text()
        section = text.split('<a id="' + source["anchor"] + '"></a>', 1)[1].split('<a id=', 1)[0]
        for status, code in re.findall(r"(?<!\d)([45]\d{2})\s+([A-Z][A-Z0-9_]+)", section):
            check(status in op["responses"], api + " documented HTTP status missing: " + status + " " + code)
    for api, (status, _) in RESPONSE_ADDITIONS.items():
        response = ops[api]["responses"].get(status, {})
        check({k: v for k, v in response.items() if k != "headers"} == documented_error_response(api), api + " incorrect error response mapping")
    asset_source = (ROOT / ops["API-AST-001"]["x-contract-source"]["path"]).read_text()
    check("502 PROVIDER_RESPONSE_INVALID" in asset_source, "provider response source contract missing")
    check("PROVIDER_RESPONSE_INVALID" in ops["API-AST-001"]["x-error-codes"], "provider HTTP error code missing")


# 앱 오류에만 공통 헤더를 연결하며 공급자의 수신/재전달 규약은 유지한다.
def expected_error_headers(api, status):
    if api in PROVIDER_APIS or int(status) < 400:
        return {}
    headers = {"X-Request-Id": {"$ref": "#/components/headers/AppErrorRequestId"},
               "Cache-Control": {"$ref": "#/components/headers/AppErrorCacheControl"}}
    if status in {"502", "503"}:
        headers["Retry-After"] = {"$ref": "#/components/headers/TemporaryRetryAfter"}
    return headers


# 본문 오류와 헤더의 상관관계·캐시 제한·조건부 대기를 별도 검사한다.
def response_header_contract(document):
    definitions = document["components"].get("headers", {})
    for name, expected in ERROR_HEADERS.items():
        check(definitions.get(name) == expected, name + " header definition differs")
    for api, op in operations(document).items():
        for status, response in op["responses"].items():
            for name, expected in expected_error_headers(api, status).items():
                check(response.get("headers", {}).get(name) == expected, api + " " + status + " missing error header " + name)
    source = (ROOT / "AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md").read_text()
    check("오류 JSON의 requestId와 일치" in source and "429/503의 Retry-After" in source, "common header source contract missing")


# 오류 설명 확장만 제외한다. 상태·헤더 추가는 기준선에 검토한 범위만 명시한다.
def wire_contract(value):
    ignored = {"x-error-codes", "x-field-error-codes", "x-result-error-codes", "x-error-code-contract"}
    if isinstance(value, dict):
        return {k: wire_contract(v) for k, v in value.items() if k not in ignored}
    if isinstance(value, list):
        return [wire_contract(v) for v in value]
    return value


# 반례가 실제로 실패하는지 확인하여 검사기의 무조건 성공을 방지한다.
def must_fail(label, action):
    try:
        action()
    except AssertionError:
        return label
    raise AssertionError("negative control accepted: " + label)


# 실제 추적 검사기에 메모리 반례를 주입하되 저장소 입력과 결과 파일은 바꾸지 않는다.
def check_trace_fixture(trace):
    original_read = Path.read_text

    # 추적 JSON만 대체하고 원문·공식 명세·체크리스트는 실제 파일을 읽는다.
    def read_fixture(path, *args, **kwargs):
        if path.resolve() == HERE / "traceability.json":
            return json.dumps(trace, ensure_ascii=False)
        return original_read(path, *args, **kwargs)

    # 시험 중 생성되는 결과는 메모리에서만 처리하고 예상 밖 쓰기는 거절한다.
    def discard_result(path, value, *args, **kwargs):
        check(path.resolve() == HERE / "trace-result.json", "unexpected trace fixture write")
        return len(value)

    output = io.StringIO()
    with patch.object(Path, "read_text", read_fixture), patch.object(Path, "write_text", discard_result), redirect_stdout(output):
        try:
            runpy.run_path(str(HERE / "validate_traceability.py"), run_name="__main__")
        except SystemExit as error:
            check(error.code in (None, 0), "trace fixture exited with failure")
    check(json.loads(output.getvalue())["result"] == "passed", "trace fixture result failed")


# 기존 검사들을 순서대로 실행하고 이번 실행 시각·종료 코드와 결과를 보관한다.
def static_checks():
    runs = []
    for executable, name in [
        ("python3", "validate_ddl.py"), ("node", "validate_openapi.cjs"),
        ("python3", "validate_traceability.py"), ("node", "validate_stage5_review.cjs"),
        ("python3", "validate_conditional_contracts.py"),
    ]:
        command = [executable, str((HERE / name).relative_to(ROOT))]
        started = datetime.now(timezone.utc).isoformat()
        run = subprocess.run(command, cwd=ROOT, text=True, capture_output=True, timeout=120)
        if run.returncode:
            raise AssertionError(name + " failed: " + run.stdout[-3000:] + run.stderr[-3000:])
        runs.append({"command": command, "executedAtUTC": started, "exitCode": run.returncode,
                     "output": json.loads(run.stdout)})
    return runs


# 시작·실패·성공을 원자 저장하여 이전 성공 결과가 이번 실패를 가리지 않게 한다.
def write_result(value):
    destination = HERE / "stage6-review-result.json"
    temporary = destination.with_suffix(".json.tmp")
    try:
        temporary.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n")
        temporary.replace(destination)
    finally:
        if temporary.exists():
            temporary.unlink()


# 기준선·현재 계약·반례와 기존 실행 범위를 함께 검사한다.
def run_review():
    runs = static_checks()
    current = json.loads((ROOT / OAS_PATH).read_text())
    before = json.loads(baseline_bytes(OAS_PATH))
    trace = json.loads((ROOT / TRACE_PATH).read_text())
    old_trace = json.loads(baseline_bytes(TRACE_PATH))
    execution = json.loads((HERE / "database-execution-result.json").read_text())
    error_metadata(current)
    response_status_contract(current)
    response_header_contract(current)
    uuid_input_contract(current)
    execution_coverage(trace, execution)
    reviewed_before = deepcopy(before)
    reviewed_ops = operations(reviewed_before)
    for api, (status, _) in RESPONSE_ADDITIONS.items():
        reviewed_ops[api]["responses"][status] = documented_error_response(api)
    reviewed_before["components"]["headers"] = deepcopy(ERROR_HEADERS)
    # 서비스7의 단일 pattern 보완만 허용하며 그 외 전체 wire 비교는 그대로 유지한다.
    reviewed_before["components"]["schemas"]["UUID"]["pattern"] = UUID_INPUT_PATTERN
    # 서비스7에서 직접 대조한 정규화 후 길이 두 필드만 허용하며 나머지 계약은 그대로 비교한다.
    for field, maximum in [("name", 50), ("bio", 160)]:
        item = reviewed_before["components"]["schemas"]["ACC004Request"]["properties"][field]
        item.pop("maxLength")
        item["x-normalized-maxLength"] = maximum
        item["x-normalization"] = "profile-" + field
        item["description"] = f"NFC 및 ACCOUNT의 공백/줄바꿈 정규화 후 최대 {maximum} Unicode 코드 포인트다. 요청 원문은 공통 UTF-8 JSON 64KiB 본문 상한으로 제한하며 정규화 전 코드 포인트 수를 표시 길이로 사용하지 않는다."
    # 서비스7 메모는 NFC 이후 UTF-8 한도이며 원문 길이를 저장 길이로 대체하지 않는다.
    note = reviewed_before["components"]["schemas"]["LIB011Request"]["properties"]["text"]
    note.pop("maxLength")
    note.pop("x-length-unit")
    note["x-normalized-maxLength"] = 32768
    note["x-normalization"] = "note-utf8"
    note["description"] = "NFC 정규화 후 최대 32768 UTF-8 bytes다. 공백뿐인 입력도 정규 바이트 한도 검사 후 null로 저장한다. 요청 JSON 원문은 2MiB 상한으로 별도 제한한다."
    for api, op in reviewed_ops.items():
        for status, response in op["responses"].items():
            additions = expected_error_headers(api, status)
            if additions:
                response.setdefault("headers", {}).update(additions)
    check(wire_contract(current) == wire_contract(reviewed_before), "wire contract changed beyond reviewed metadata, two errors, app error headers, UUID input case and profile/note normalized length")
    controls = [
        must_fail("baseline document/field tokens", lambda: error_metadata(before)),
        must_fail("baseline missing three data-scenario tables", lambda: execution_coverage(old_trace, execution)),
        must_fail("baseline rejects normalized uppercase UUID", lambda: uuid_input_contract(before)),
    ]
    # 새 허용 범위의 길이 상한을 넓힌 반례도 전체 계약 비교에서 실패해야 한다.
    mutated = deepcopy(current)
    mutated["components"]["schemas"]["ACC004Request"]["properties"]["name"]["x-normalized-maxLength"] = 51
    controls.append(must_fail("profile normalized limit expanded", lambda: check(wire_contract(mutated) == wire_contract(reviewed_before), "normalized contract differs")))
    mutated = deepcopy(current)
    mutated["components"]["schemas"]["LIB011Request"]["properties"]["text"]["x-normalized-maxLength"] = 32769
    controls.append(must_fail("note normalized byte limit expanded", lambda: check(wire_contract(mutated) == wire_contract(reviewed_before), "note contract differs")))
    for code in ["FUNCTIONAL_SPEC", "INVALID_FORMAT"]:
        mutated = deepcopy(current)
        operations(mutated)["API-ACC-002"]["x-error-codes"].append(code)
        controls.append(must_fail("restored invalid token " + code, lambda: error_metadata(mutated)))
    mutated = deepcopy(current)
    operations(mutated)["API-AST-002"]["x-error-codes"].remove("INVALID_SELECTION")
    controls.append(must_fail("lost legitimate HTTP error", lambda: error_metadata(mutated)))
    mutated = deepcopy(trace)
    next(t for t in mutated["tables"] if t["name"] == "related_topic")["databaseExecution"]["dataScenario"] = "not-covered"
    controls.append(must_fail("lost limited FK evidence", lambda: execution_coverage(mutated, execution)))
    for api, (status, _) in RESPONSE_ADDITIONS.items():
        mutated = deepcopy(current)
        del operations(mutated)[api]["responses"][status]
        controls.append(must_fail("missing HTTP error response " + api + " " + status, lambda: response_status_contract(mutated)))
    mutated = deepcopy(current)
    operations(mutated)["API-MED-002"]["responses"]["422"]["content"]["application/json"]["schema"]["$ref"] = "#/components/schemas/AudioPreparation"
    controls.append(must_fail("error response mapped to successful audio resource", lambda: response_status_contract(mutated)))
    for api, status, name in [("API-ACC-001", "400", "X-Request-Id"),
                              ("API-LIB-001", "403", "Cache-Control"),
                              ("API-ACC-001", "503", "Retry-After")]:
        mutated = deepcopy(current)
        del operations(mutated)[api]["responses"][status]["headers"][name]
        controls.append(must_fail("lost error header " + api + " " + name, lambda: response_header_contract(mutated)))
    mutated = deepcopy(current)
    mutated["components"]["headers"]["TemporaryRetryAfter"]["required"] = True
    controls.append(must_fail("temporary retry deadline forced on permanent failures", lambda: response_header_contract(mutated)))

    # 정상 대조 뒤 한쪽 연결과 없는 API를 넣어 실제 역방향 검사의 거절을 확인한다.
    check_trace_fixture(trace)
    for api in ["API-AST-001", "API-REVIEW-NOT-FOUND"]:
        mutated = deepcopy(trace)
        next(t for t in mutated["tables"] if t["id"] == "DB-ACC-01")["apis"].append(api)
        controls.append(must_fail("invalid reverse table/API edge " + api, lambda: check_trace_fixture(mutated)))

    # 기존 DB 실행 결과는 그대로 보존하고 당시 입력과 이번 물리 계약의 동등성만 확인한다.
    check(hashlib.sha256(baseline_bytes(TRACE_PATH)).hexdigest() == execution["validationSha256"]["traceability.json"], "historical trace input differs")
    for old, new in zip(old_trace["tables"], trace["tables"]):
        reviewed = deepcopy(old)
        # 기존 ACCOUNT 계약의 bootstrap 의존만 추가하며 물리 열·키·그 외 관계는 그대로 비교한다.
        if old["id"] == "DB-LIB-01":
            reviewed["apis"] = sorted(set(reviewed["apis"] + ["API-ACC-002"]))
            reviewed["requirements"] = sorted(set(reviewed["requirements"] + ["REQ-AUTH-001", "REQ-AUTH-002", "REQ-AUTH-004", "REQ-AUTH-005"]))
        check({k: v for k, v in reviewed.items() if k != "databaseExecution"} ==
              {k: v for k, v in new.items() if k != "databaseExecution"}, old["id"] + " physical trace changed")
    unchanged_inputs = {}
    for name, expected in execution["ddlSha256"].items():
        actual = hashlib.sha256((HERE.parent / "ddl" / name).read_bytes()).hexdigest()
        check(actual == expected, "DDL no longer matches old execution: " + name)
        unchanged_inputs[name] = actual
    for name in ["run_postgres_validation.py", "validate_database.sql"]:
        actual = hashlib.sha256((HERE / name).read_bytes()).hexdigest()
        check(actual == execution["validationSha256"][name], "DB test input changed: " + name)
        unchanged_inputs[name] = actual
    check((HERE / "database-execution-result.json").read_bytes() == baseline_bytes("AGENT/DESIGN/DB_API_INTEGRATION/validation/database-execution-result.json"), "historical DB result rewritten")

    review_text = (ROOT / "TODO/DB_API_STAGE6_REVIEW.md").read_text()
    for prefix, ids in [("requirements", set(trace["requirements"])), ("tables", {t["id"] for t in trace["tables"]}), ("apis", {a["id"] for a in trace["apis"]})]:
        present = set(re.findall(r"\| \[((?:REQ|NFR|DB|API)-[A-Z0-9-]+)\]", review_text))
        check(ids.issubset(present), prefix + " review record coverage")
    check(execution["status"] == "passed", "historical DB result not passed")
    result = {
        "executedAtUTC": datetime.now(timezone.utc).isoformat(), "baseline": BASELINE,
        "result": "passed", "scope": "stage6 document regression only; no new database/HTTP/provider execution",
        "assertions": count, "negativeControls": controls, "validationRuns": runs,
        "operations": sum(len(m) for m in current["paths"].values()), "tables": len(trace["tables"]),
        "columns": sum(len(t["columns"]) for t in trace["tables"]), "requirements": len(trace["requirements"]),
        "existingDataScenarioTables": len(execution["dataScenarioTables"]),
        "reviewedHttpResponseAdditions": {api: status for api, (status, _) in RESPONSE_ADDITIONS.items()},
        "reviewedErrorHeaderOperations": sum(len(m) for m in current["paths"].values()) - len(PROVIDER_APIS),
        "historicalExecutionInputSha256": unchanged_inputs,
        "historicalTraceSha256": execution["validationSha256"]["traceability.json"],
        "currentOpenapiSha256": hashlib.sha256((ROOT / OAS_PATH).read_bytes()).hexdigest(),
        "currentTraceSha256": hashlib.sha256((ROOT / TRACE_PATH).read_bytes()).hexdigest(),
        "reviewRecordSha256": hashlib.sha256((ROOT / "TODO/DB_API_STAGE6_REVIEW.md").read_bytes()).hexdigest(),
        "reviewValidatorSha256": {name: hashlib.sha256((HERE / name).read_bytes()).hexdigest()
                                  for name in ["validate_stage6_review.py", "validate_traceability.py"]},
        "databaseExecutionThisReview": "not-run", "supabaseCompatibility": "not-run",
        "springIntegration": "not-run", "providerIntegration": "not-run",
    }
    return result


write_result({"executedAtUTC": datetime.now(timezone.utc).isoformat(), "baseline": BASELINE,
              "result": "running", "scope": "stage6 document checks; no DB execution"})
try:
    result = run_review()
    write_result(result)
    print(json.dumps(result, ensure_ascii=False, indent=2))
except Exception as error:
    write_result({"executedAtUTC": datetime.now(timezone.utc).isoformat(), "baseline": BASELINE,
                  "result": "failed", "error": str(error), "scope": "stage6 document checks; no DB execution"})
    raise
