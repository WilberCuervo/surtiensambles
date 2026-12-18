import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import cli


class RuntimeTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.workspace = self.root / "service"
        self.workspace.mkdir()
        self.spec_path = self.root / "spec.json"
        example = cli.RUNTIME / "spec/examples/location-catalog.json"
        self.spec_path.write_text(example.read_text(encoding="utf-8"), encoding="utf-8")
        self.run_root = self.root / "runs"
        self.run_patch = patch.object(cli, "RUNS", self.run_root)
        self.run_patch.start()

    def tearDown(self):
        self.run_patch.stop()
        self.temp.cleanup()

    def create_run(self):
        return cli.create_plan(self.spec_path, self.workspace, "location-test-run")

    def test_valid_specification(self):
        spec, errors = cli.validate_spec(self.spec_path)
        self.assertEqual([], errors)
        self.assertEqual("location-catalog", spec["serviceName"])

    def test_invalid_specification(self):
        invalid = json.loads(self.spec_path.read_text(encoding="utf-8"))
        invalid["serviceName"] = "Location Catalog"
        invalid["unexpected"] = True
        self.spec_path.write_text(json.dumps(invalid), encoding="utf-8")
        spec, errors = cli.validate_spec(self.spec_path)
        self.assertIsNone(spec)
        self.assertTrue(any("serviceName" in error for error in errors))
        self.assertTrue(any("unexpected" in error for error in errors))

    def test_missing_dependency(self):
        tasks = [{"id": "T1", "dependencies": ["MISSING"]}]
        self.assertIn("does not exist", " ".join(cli.check_task_graph(tasks)))

    def test_dependency_cycle(self):
        tasks = [{"id": "T1", "dependencies": ["T2"]}, {"id": "T2", "dependencies": ["T1"]}]
        self.assertIn("cycle", " ".join(cli.check_task_graph(tasks)))

    def test_parallel_backend_and_database_have_disjoint_source_ownership(self):
        tasks = cli.build_tasks(json.loads(self.spec_path.read_text(encoding="utf-8")))
        backend = next(task for task in tasks if task["id"] == "T03")["allowedFiles"]
        database = next(task for task in tasks if task["id"] == "T04")["allowedFiles"]
        self.assertFalse(any("drivenadapters" in item or "migration" in item for item in backend))
        self.assertFalse(any("domain/**" in item or "application/**" in item or "entrypoints/**" in item for item in database))

    def test_dependent_task_is_blocked_until_dependency_completes(self):
        run_id = self.create_run()
        _, plan, state = cli.read_run(run_id)
        with self.assertRaisesRegex(cli.WorkflowError, "cannot start from BLOCKED"):
            cli.mutate_task(run_id, "T01", "start")
        cli.mutate_task(run_id, "T00", "start")
        report = self.workspace / ".codex-workflow/requirements-review.md"
        report.parent.mkdir(parents=True)
        report.write_text("requirements reviewed", encoding="utf-8")
        state = cli.mutate_task(run_id, "T00", "complete", reason="Test evidence", validation="PASSED")
        self.assertEqual("READY", state["tasks"]["T01"]["status"])
        _, plan_after, _ = cli.read_run(run_id)
        self.assertEqual("READY", next(task for task in plan_after["tasks"] if task["id"] == "T01")["status"])

    def test_invalid_transition_is_rejected(self):
        run_id = self.create_run()
        with self.assertRaisesRegex(cli.WorkflowError, "cannot complete from READY"):
            cli.mutate_task(run_id, "T00", "complete", reason="No", validation="PASSED")

    def test_run_state_can_be_resumed_from_disk(self):
        run_id = self.create_run()
        cli.mutate_task(run_id, "T00", "start")
        _, _, resumed = cli.read_run(run_id)
        self.assertEqual("IN_PROGRESS", resumed["tasks"]["T00"]["status"])
        self.assertIsNotNone(resumed["tasks"]["T00"]["startedAt"])

    def test_missing_deliverable_prevents_completion(self):
        run_id = self.create_run()
        cli.mutate_task(run_id, "T00", "start")
        with self.assertRaisesRegex(cli.WorkflowError, "deliverables are missing"):
            cli.mutate_task(run_id, "T00", "complete", reason="claimed", validation="PASSED")

    def test_out_of_scope_file_prevents_completion(self):
        run_id = self.create_run()
        cli.mutate_task(run_id, "T00", "start")
        report = self.workspace / ".codex-workflow/requirements-review.md"
        report.parent.mkdir(parents=True)
        report.write_text("reviewed", encoding="utf-8")
        (self.workspace / ".env.local").write_text("not read by runtime", encoding="utf-8")
        with self.assertRaisesRegex(cli.WorkflowError, "outside its allowed paths"):
            cli.mutate_task(run_id, "T00", "complete", reason="reviewed", validation="PASSED")

    def test_deliverable_path_traversal_is_rejected(self):
        with self.assertRaisesRegex(cli.WorkflowError, "cannot traverse parents"):
            cli.ensure_deliverables({"deliverables": ["../escape.md"]}, self.workspace)

    def test_deliverable_symlink_escape_is_rejected(self):
        outside = self.root / "outside"
        outside.mkdir()
        (outside / "artifact.md").write_text("outside", encoding="utf-8")
        link = self.workspace / "external"
        try:
            link.symlink_to(outside, target_is_directory=True)
        except OSError as exc:
            self.skipTest(f"Directory symlinks unavailable in this Windows environment: {exc}")
        with self.assertRaisesRegex(cli.WorkflowError, "escapes project workspace"):
            cli.ensure_deliverables({"deliverables": ["external/artifact.md"]}, self.workspace)

    def test_report_separates_passed_failed_and_not_run(self):
        run_id = self.create_run()
        run_dir, plan, state = cli.read_run(run_id)
        state["validations"] = [
            {"check": "real-passed", "status": "PASSED", "details": "executed"},
            {"check": "real-failed", "status": "FAILED", "details": "executed and failed"},
            {"check": "not-executed", "status": "NOT_RUN", "details": "not executed"},
        ]
        state["events"] = [{"taskId": "T00", "action": "block", "from": "IN_PROGRESS", "to": "BLOCKED", "at": "now", "details": "missing deliverable"}]
        cli.write_report(run_dir, plan, state)
        report = (run_dir / "report.md").read_text(encoding="utf-8")
        self.assertIn("### Passed (1)", report)
        self.assertIn("### Failed (1)", report)
        self.assertIn("### Not run (1)", report)
        self.assertIn("missing deliverable", report)

    def test_existing_generation_destination_is_rejected(self):
        target = self.root / "existing"
        target.mkdir()
        marker = target / "keep.txt"
        marker.write_text("preserve", encoding="utf-8")
        with self.assertRaisesRegex(cli.WorkflowError, "already exists"):
            cli.generate_service(self.spec_path, target)
        self.assertEqual("preserve", marker.read_text(encoding="utf-8"))

    def test_generated_scaffold_excludes_secrets_and_artifacts(self):
        target = self.root / "new-service"
        cli.generate_service(self.spec_path, target)
        files = {path.relative_to(target).as_posix() for path in target.rglob("*") if path.is_file()}
        self.assertIn("pom.xml", files)
        self.assertIn("src/main/resources/application.yaml", files)
        self.assertIn("src/main/java/com/surtiensambles/location/catalog/LocationCatalogApplication.java", files)
        self.assertIn(".codex-workflow/specification.json", files)
        self.assertFalse(any(Path(name).name == ".env" or Path(name).suffix in {".key", ".pem", ".p12", ".jks"} for name in files))
        self.assertFalse(any(part in {"target", "__pycache__", "node_modules"} for name in files for part in Path(name).parts))
        self.assertFalse(any("auth" in Path(name).name.lower() for name in files))
        results = cli.validate_project_structure(target, json.loads(self.spec_path.read_text(encoding="utf-8")))
        self.assertTrue(all(item["status"] == "PASSED" for item in results))

    def test_structure_validation_detects_sensitive_files(self):
        target = self.root / "scaffold"
        cli.generate_service(self.spec_path, target)
        (target / ".env.local").write_text("secret=value", encoding="utf-8")
        results = cli.validate_project_structure(target, json.loads(self.spec_path.read_text(encoding="utf-8")))
        forbidden = next(item for item in results if item["check"] == "structure:sensitive-files-and-symlinks")
        self.assertEqual("FAILED", forbidden["status"])
        self.assertIn(".env.local", forbidden["details"])

    def test_cannot_complete_without_passed_validation(self):
        run_id = self.create_run()
        cli.mutate_task(run_id, "T00", "start")
        with self.assertRaisesRegex(cli.WorkflowError, "only with validation PASSED"):
            cli.mutate_task(run_id, "T00", "complete", validation="NOT_RUN")

    def test_complete_cli_persists_details(self):
        run_id = self.create_run()
        cli.mutate_task(run_id, "T00", "start")
        report = self.workspace / ".codex-workflow/requirements-review.md"
        report.parent.mkdir(parents=True)
        report.write_text("evidence", encoding="utf-8")
        result = cli.main(["complete", "--run-id", run_id, "--task-id", "T00", "--validation", "PASSED", "--details", "Recorded evidence"])
        self.assertEqual(0, result)
        _, _, state = cli.read_run(run_id)
        self.assertEqual("Recorded evidence", state["tasks"]["T00"]["validationResult"]["details"])


if __name__ == "__main__":
    unittest.main()
