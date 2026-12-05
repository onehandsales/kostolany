#!/usr/bin/env python3
"""검증 도구의 실패/미변경 감지 시험. PostgreSQL 실행 성공과 별도로 기록한다."""
import hashlib
import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.dont_write_bytecode = True
import run_postgres_validation as subject


# 도구 실패를 주입하여 과거 성공 기록이나 무변경 결과가 통과하지 않도록 확인한다.
class ValidationToolTests(unittest.TestCase):
    # 결과 파일도 전용 임시 경로에 두고 기존 실행 결과를 수정하지 않는다.
    def setUp(self):
        self.directory = Path(tempfile.mkdtemp(prefix="kostolany-tool-test-"))
        self.result_path = self.directory / "result.json"
        self.runner = None

    # 이 시험이 만든 디렉터리만 정리하며 실제 서버 프로세스는 생성하지 않는다.
    def tearDown(self):
        if self.runner:
            shutil.rmtree(self.runner.work, ignore_errors=True)
        shutil.rmtree(self.directory)

    # 실행 파일을 호출하지 않는 도구 단위 시험용 인스턴스를 준비한다.
    def runner_without_server(self):
        self.runner = subject.Runner("/unused-pg-binary", self.result_path)
        return self.runner

    # 실행 시작과 동시에 이전 성공 결과를 running으로 교체해야 한다.
    def test_start_invalidates_old_success(self):
        self.result_path.write_text('{"status":"passed","run":"older"}')
        self.runner_without_server()
        self.assertEqual(json.loads(self.result_path.read_text())["status"], "running")
        self.assertNotIn("run", json.loads(self.result_path.read_text()))

    # 종료 명령 실패는 실패 결과로 남기고 확인되지 않은 데이터 디렉터리를 삭제하지 않는다.
    def test_stop_failure_is_persisted(self):
        runner = self.runner_without_server()
        runner.started = True
        runner.data.mkdir()
        runner.result["status"] = "passed"
        with patch.object(runner, "command", side_effect=RuntimeError("injected stop failure")):
            with self.assertRaisesRegex(RuntimeError, "injected stop failure"):
                runner.close()
        result = json.loads(self.result_path.read_text())
        self.assertEqual(result["status"], "failed")
        self.assertFalse(result["cleanup"]["clusterStopped"])
        self.assertTrue(runner.data.exists())

    # pg_ctl 시작 오류 직후에도 postmaster 표식이 있으면 종료를 시도해야 한다.
    def test_partial_start_is_cleaned(self):
        runner = self.runner_without_server()
        runner.data.mkdir()
        (runner.data / "postmaster.pid").write_text("synthetic-pid-marker")
        runner.result["status"] = "failed"
        with patch.object(runner, "command", return_value="") as command:
            runner.close()
        self.assertEqual(command.call_count, 1)
        self.assertTrue(runner.result["cleanup"]["stopAttempted"])
        self.assertFalse(runner.data.exists())

    # 실행 시작 hash와 종료 hash가 다르면 성공 판정을 철회한다.
    def test_input_change_invalidates_success(self):
        runner = self.runner_without_server()
        runner.result["status"] = "passed"
        runner.result["validationSha256"]["traceability.json"] = "different-at-start"
        with self.assertRaisesRegex(RuntimeError, "inputs changed"):
            runner.close()
        self.assertEqual(json.loads(self.result_path.read_text())["status"], "failed")

    # 다른 unique 제약의 동일 SQLSTATE는 목표 PK 검증 성공이 아니다.
    def test_wrong_constraint_is_rejected(self):
        runner = self.runner_without_server()
        result = subject.subprocess.CompletedProcess([], 3, "", "ERROR: 23505: duplicate\nCONSTRAINT NAME: wrong_key\n")
        with patch.object(subject.subprocess, "run", return_value=result):
            with self.assertRaisesRegex(AssertionError, "target key"):
                runner.reject("synthetic SQL", "23505", "target key", constraint="expected_key")

    # psql verbose 출력의 실제 공백 수와 관계없이 목표 제약 이름을 읽는다.
    def test_actual_psql_constraint_spacing(self):
        runner = self.runner_without_server()
        result = subject.subprocess.CompletedProcess([], 3, "", "ERROR:  23505: duplicate\nCONSTRAINT NAME:  expected_key\n")
        with patch.object(subject.subprocess, "run", return_value=result):
            runner.reject("synthetic SQL", "23505", "target key", constraint="expected_key")
        self.assertTrue(runner.result["checks"][-1]["passed"])

    # 수집 완료 UPDATE가 0행이면 SQL 실행 자체의 성공과 구별하여 실패시킨다.
    def test_zero_row_cut_update_is_rejected(self):
        runner = self.runner_without_server()
        with patch.object(runner, "sql", side_effect=["1", "2", "1", ""]):
            with self.assertRaisesRegex(AssertionError, "complete synthetic collection proof"):
                runner.protocol_cases()

    # 영수증/종료 경계 확인값이 비어 있으면 최소 표식 유지 성공으로 처리하지 않는다.
    def test_missing_retained_marker_is_rejected(self):
        runner = self.runner_without_server()
        sealed = subject.uid(102).strip("'") + "\n" + subject.uid(300).strip("'")
        with patch.object(runner, "sql", side_effect=["1", "2", "1", sealed, ""]):
            with self.assertRaisesRegex(AssertionError, "terminal evidence purge"):
                runner.protocol_cases()

    # 출력이 계속 들어와도 고정 deadline 뒤에는 대기를 끝낸다.
    def test_busy_output_does_not_extend_deadline(self):
        session = object.__new__(subject.Session)
        session.label = "synthetic-timeout"
        session.lines = subject.queue.Queue()
        session.lines.put("continual output")
        session.lines.put("__DDL_TEST_DONE__")
        session.transcript = []
        with patch.object(subject.time, "monotonic", side_effect=[0, 0.5, 2]):
            with self.assertRaises(TimeoutError):
                session.until(seconds=1)


# 모의 실패 경로 시험 결과를 실제 DB 실행 결과와 다른 파일에 기록한다.
def main():
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(ValidationToolTests)
    result = unittest.TextTestRunner(verbosity=1).run(suite)
    output = {"reviewDate": "2026-12-06", "result": "passed" if result.wasSuccessful() else "failed",
              "tests": result.testsRun, "failures": len(result.failures), "errors": len(result.errors),
              "scope": "injected validation-tool failure paths only; no PostgreSQL or provider execution",
              "toolSha256": hashlib.sha256(Path(subject.__file__).read_bytes()).hexdigest(),
              "testSha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest()}
    (subject.HERE / "database-tool-result.json").write_text(json.dumps(output, ensure_ascii=False, indent=2)+"\n")
    raise SystemExit(0 if result.wasSuccessful() else 1)


if __name__ == "__main__":
    main()
