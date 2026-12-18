"""Local, resumable workflow runtime for the Surtiensambles microservice blueprint."""
from __future__ import annotations

import argparse
import datetime as dt
import fnmatch
import json
import os
import re
import shutil
import sys
import tempfile
from pathlib import Path
from typing import Any

RUNTIME = Path(__file__).resolve().parent
BLUEPRINT = RUNTIME.parent
REFERENCE_SERVICE = BLUEPRINT.parent
REPO_ROOT = REFERENCE_SERVICE.parent
RUNS = RUNTIME / "runs"
STATUSES = {"PENDING", "READY", "IN_PROGRESS", "BLOCKED", "COMPLETED", "FAILED"}
SERVICE_NAME = re.compile(r"^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$")
MARKDOWN_LINK = re.compile(r"(?<!!)\[[^\]]*\]\(([^)]+)\)")


class WorkflowError(Exception):
    pass


def now() -> str:
    return dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds")


def load_json(path: Path) -> Any:
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise WorkflowError(f"Cannot read JSON {path}: {exc}") from exc


def save_json(path: Path, value: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    payload = json.dumps(value, indent=2, ensure_ascii=False) + "\n"
    fd, temp_name = tempfile.mkstemp(prefix=".write-", dir=path.parent, text=True)
    try:
        with os.fdopen(fd, "w", encoding="utf-8", newline="\n") as stream:
            stream.write(payload)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(temp_name, path)
    finally:
        if os.path.exists(temp_name):
            os.unlink(temp_name)


def _matches_type(value: Any, expected: str) -> bool:
    return {
        "object": lambda v: isinstance(v, dict),
        "array": lambda v: isinstance(v, list),
        "string": lambda v: isinstance(v, str),
        "boolean": lambda v: isinstance(v, bool),
        "integer": lambda v: isinstance(v, int) and not isinstance(v, bool),
        "number": lambda v: isinstance(v, (int, float)) and not isinstance(v, bool),
        "null": lambda v: v is None,
    }.get(expected, lambda _: False)(value)


def validate_schema_value(value: Any, schema: dict[str, Any], root_schema: dict[str, Any], where: str = "$", errors: list[str] | None = None) -> list[str]:
    errors = errors if errors is not None else []
    if "$ref" in schema:
        ref = schema["$ref"]
        if not ref.startswith("#/$defs/"):
            errors.append(f"{where}: unsupported schema reference {ref}")
            return errors
        validate_schema_value(value, root_schema["$defs"][ref.rsplit("/", 1)[1]], root_schema, where, errors)
        return errors
    expected = schema.get("type")
    if expected and ((isinstance(expected, list) and not any(_matches_type(value, option) for option in expected)) or (isinstance(expected, str) and not _matches_type(value, expected))):
        errors.append(f"{where}: expected {expected}")
        return errors
    if "const" in schema and value != schema["const"]:
        errors.append(f"{where}: must equal {schema['const']!r}")
    if "enum" in schema and value not in schema["enum"]:
        errors.append(f"{where}: must be one of {schema['enum']}")
    if isinstance(value, str):
        if len(value) < schema.get("minLength", 0):
            errors.append(f"{where}: shorter than minLength {schema['minLength']}")
        if len(value) > schema.get("maxLength", sys.maxsize):
            errors.append(f"{where}: longer than maxLength {schema['maxLength']}")
        pattern = schema.get("pattern")
        if pattern and not re.search(pattern, value):
            errors.append(f"{where}: does not match pattern {pattern}")
    if isinstance(value, list):
        if len(value) < schema.get("minItems", 0):
            errors.append(f"{where}: fewer than minItems {schema['minItems']}")
        if len(value) > schema.get("maxItems", sys.maxsize):
            errors.append(f"{where}: more than maxItems {schema['maxItems']}")
        if schema.get("uniqueItems") and len(value) != len({json.dumps(item, sort_keys=True) for item in value}):
            errors.append(f"{where}: items must be unique")
        for index, item in enumerate(value):
            if "items" in schema:
                validate_schema_value(item, schema["items"], root_schema, f"{where}[{index}]", errors)
    if isinstance(value, dict):
        for key in schema.get("required", []):
            if key not in value:
                errors.append(f"{where}: missing required property {key!r}")
        props = schema.get("properties", {})
        if schema.get("additionalProperties") is False:
            for key in value.keys() - props.keys():
                errors.append(f"{where}: additional property {key!r} is not allowed")
        elif isinstance(schema.get("additionalProperties"), dict):
            for key in value.keys() - props.keys():
                validate_schema_value(value[key], schema["additionalProperties"], root_schema, f"{where}.{key}", errors)
        for key, child_schema in props.items():
            if key in value:
                validate_schema_value(value[key], child_schema, root_schema, f"{where}.{key}", errors)
    return errors


def validate_spec(spec_path: Path) -> tuple[dict[str, Any] | None, list[str]]:
    schema = load_json(RUNTIME / "spec" / "service-spec.schema.json")
    try:
        value = load_json(spec_path)
    except WorkflowError as exc:
        return None, [str(exc)]
    errors = validate_schema_value(value, schema, schema)
    if isinstance(value, dict):
        for field in ("features", "acceptanceCriteria"):
            ids = [item.get("id") for item in value.get(field, []) if isinstance(item, dict)]
            if len(ids) != len(set(ids)):
                errors.append(f"$.{field}: identifiers must be unique")
        entities = [item.get("name") for item in value.get("entities", []) if isinstance(item, dict)]
        if len(entities) != len(set(entities)):
            errors.append("$.entities: entity names must be unique")
        endpoints = [(item.get("method"), item.get("path")) for item in value.get("apiContracts", []) if isinstance(item, dict)]
        if len(endpoints) != len(set(endpoints)):
            errors.append("$.apiContracts: method/path pairs must be unique")
    return (value if not errors else None), errors


TASK_BLUEPRINT = [
    ("T00", "requirements", "ORCHESTRATOR", [], "Review the specification and record assumptions, scope, and acceptance mapping.", [".codex-workflow/requirements-review.md"], ["Specification is mapped to acceptance criteria; unknowns are explicit."]),
    ("T01", "architecture", "ARCHITECT", ["T00"], "Define domain boundaries, layers, ports, adapters, and technical decisions.", [".codex-workflow/architecture.md"], ["Architecture follows approved constraints and excludes unrequested domains."]),
    ("T02", "contracts", "ARCHITECT", ["T01"], "Freeze API, persistence, integration, and security contracts.", [".codex-workflow/contracts.md"], ["Contracts trace to specification; undefined behavior is marked."]),
    ("T03", "implementation", "BACKEND", ["T02"], "Implement approved domain and application behavior and input adapters.", [".codex-workflow/backend-report.md"], ["Approved feature behavior and relevant tests are implemented."]),
    ("T04", "persistence", "DATABASE", ["T02"], "Implement only the approved data model, migrations, and persistence adapters.", [".codex-workflow/database-report.md"], ["Schema, constraints, migration strategy, and persistence tests are reported."]),
    ("T05", "security", "SECURITY", ["T02", "T03"], "Review and validate security controls and sensitive-data handling.", [".codex-workflow/security-review.md"], ["Required controls and negative cases have evidence or explicit gaps."]),
    ("T06", "deployment", "DEVOPS", ["T02", "T04"], "Prepare environment configuration and deployment documentation.", [".codex-workflow/devops-report.md"], ["Runtime settings are documented without secret values."]),
    ("T07", "testing", "TESTING", ["T03", "T04", "T05"], "Run and report acceptance, unit, integration, and architecture validations.", [".codex-workflow/testing-report.md"], ["Every reported result names its executed command or is marked NOT_RUN."]),
    ("T08", "documentation", "DOCUMENTATION", ["T05", "T06", "T07"], "Bring project documentation in sync with implemented contracts and evidence.", [".codex-workflow/documentation-report.md"], ["Docs match implementation and explicitly identify outstanding work."]),
    ("T09", "final-review", "ORCHESTRATOR", ["T08"], "Review final diff, criteria, checks, blockers, and handoff.", [".codex-workflow/final-review.md"], ["No unapproved scope change; pending results are visible."]),
]


def check_task_graph(tasks: list[dict[str, Any]]) -> list[str]:
    errors: list[str] = []
    by_id = {task.get("id"): task for task in tasks}
    if len(by_id) != len(tasks):
        errors.append("Task identifiers must be unique")
    for task in tasks:
        for dep in task.get("dependencies", []):
            if dep not in by_id:
                errors.append(f"{task.get('id')}: dependency {dep!r} does not exist")
    visiting: set[str] = set()
    visited: set[str] = set()

    def visit(task_id: str) -> None:
        if task_id in visiting:
            errors.append(f"Dependency cycle includes {task_id}")
            return
        if task_id in visited or task_id not in by_id:
            return
        visiting.add(task_id)
        for dep in by_id[task_id].get("dependencies", []):
            visit(dep)
        visiting.remove(task_id)
        visited.add(task_id)

    for task_id in by_id:
        visit(task_id)
    return list(dict.fromkeys(errors))


def check_plan(plan: dict[str, Any]) -> list[str]:
    schema = load_json(RUNTIME / "plan.schema.json")
    errors = validate_schema_value(plan, schema, schema)
    if isinstance(plan, dict) and isinstance(plan.get("tasks"), list):
        errors.extend(check_task_graph(plan["tasks"]))
        for task in plan["tasks"]:
            for deliverable in task.get("deliverables", []):
                try:
                    safe_relative(deliverable)
                except WorkflowError as exc:
                    errors.append(f"{task.get('id')}: invalid deliverable: {exc}")
    return list(dict.fromkeys(errors))


def safe_relative(value: str) -> Path:
    path = Path(value)
    if path.is_absolute() or any(part in {"..", ""} for part in path.parts):
        raise WorkflowError(f"Path must be relative and cannot traverse parents: {value}")
    return path


def task_allowed_files(role: str, service_name: str) -> list[str]:
    package_path = java_package(service_name).replace(".", "/")
    report = ".codex-workflow/**"
    paths = {
        "ORCHESTRATOR": [report],
        "ARCHITECT": [report],
        "BACKEND": [f"src/main/java/{package_path}/domain/**", f"src/main/java/{package_path}/application/**", f"src/main/java/{package_path}/infrastructure/entrypoints/**", f"src/test/java/{package_path}/domain/**", f"src/test/java/{package_path}/application/**", report],
        "DATABASE": [f"src/main/java/{package_path}/infrastructure/drivenadapters/**", f"src/main/resources/db/migration/**", f"src/test/java/{package_path}/infrastructure/drivenadapters/**", report],
        "SECURITY": [f"src/main/java/{package_path}/infrastructure/security/**", f"src/main/java/{package_path}/infrastructure/configuration/**", f"src/test/java/{package_path}/infrastructure/security/**", report],
        "TESTING": ["src/test/**", report],
        "DEVOPS": ["Dockerfile", "docker-compose.yml", "src/main/resources/application*.yaml", "docs/deployment/**", report],
        "DOCUMENTATION": ["docs/**", report],
    }
    return paths[role]


def build_tasks(spec: dict[str, Any]) -> list[dict[str, Any]]:
    tasks = []
    for task_id, phase, role, dependencies, objective, deliverables, criteria in TASK_BLUEPRINT:
        tasks.append({
            "id": task_id, "phase": phase, "role": role, "objective": objective,
            "dependencies": dependencies, "inputs": ["specification.json", "ms-auth/blueprint/agents/ROLE_CONTRACT.md", f"ms-auth/blueprint/agents/{role}_AGENT.md" if role != "ORCHESTRATOR" else "ms-auth/blueprint/agents/ORCHESTRATOR.md"],
            "allowedFiles": task_allowed_files(role, spec["serviceName"]),
            "deliverables": deliverables, "acceptanceCriteria": criteria,
            "status": "PENDING", "validationResult": {"status": "NOT_RUN", "details": "Awaiting a real role handoff."}
        })
    errors = check_task_graph(tasks)
    if errors:
        raise WorkflowError("Invalid built-in task plan: " + "; ".join(errors))
    return tasks


def safe_run_dir(run_id: str) -> Path:
    if not re.fullmatch(r"[a-z][a-z0-9-]{2,79}", run_id):
        raise WorkflowError("Invalid run id; use lowercase kebab-case, 3-80 characters")
    path = (RUNS / run_id).resolve()
    if RUNS.resolve() not in path.parents:
        raise WorkflowError("Run path escapes runtime storage")
    return path


def read_run(run_id: str) -> tuple[Path, dict[str, Any], dict[str, Any]]:
    run_dir = safe_run_dir(run_id)
    plan = load_json(run_dir / "plan.json")
    state = load_json(run_dir / "state.json")
    plan_errors = check_plan(plan)
    if plan_errors:
        raise WorkflowError("Stored plan is invalid: " + "; ".join(plan_errors))
    state_schema = load_json(RUNTIME / "state.schema.json")
    state_errors = validate_schema_value(state, state_schema, state_schema)
    if state_errors:
        raise WorkflowError("Stored state is invalid: " + "; ".join(state_errors))
    if state["runId"] != run_id or plan["runId"] != run_id or set(state["tasks"]) != {task["id"] for task in plan["tasks"]}:
        raise WorkflowError("Stored run ID or task IDs do not match plan")
    return run_dir, plan, state


def workspace_for(state: dict[str, Any]) -> Path:
    path = Path(state["workspace"]).resolve()
    if not path.exists() or not path.is_dir():
        raise WorkflowError(f"Project workspace does not exist: {path}")
    return path


def dependencies_complete(task: dict[str, Any], states: dict[str, Any]) -> bool:
    return all(states.get(dep, {}).get("status") == "COMPLETED" for dep in task["dependencies"])


def refresh_blocked(plan: dict[str, Any], state: dict[str, Any]) -> None:
    states = state["tasks"]
    for task in plan["tasks"]:
        record = states[task["id"]]
        if record["status"] == "PENDING":
            if dependencies_complete(task, states):
                record.update(status="READY", blockedReason=None)
            else:
                record.update(status="BLOCKED", blockedReason="Waiting for required dependencies")
        elif record["status"] == "BLOCKED" and record.get("blockedReason") == "Waiting for required dependencies" and dependencies_complete(task, states):
            record.update(status="READY", blockedReason=None)


def write_instructions(run_dir: Path, plan: dict[str, Any]) -> None:
    instructions = run_dir / "instructions"
    instructions.mkdir(parents=True, exist_ok=True)
    for task in plan["tasks"]:
        role_file = "ORCHESTRATOR.md" if task["role"] == "ORCHESTRATOR" else f"{task['role']}_AGENT.md"
        content = f"""# Handoff: {task['id']} - {task['phase']}\n\nRead `../specification.json`, `../../../../blueprint/agents/ROLE_CONTRACT.md`, and `../../../../blueprint/agents/{role_file}`. These instructions are a handoff for a human/Codex session; generating them does not execute an agent.\n\n- **Role:** {task['role']}\n- **Objective:** {task['objective']}\n- **Dependencies:** {', '.join(task['dependencies']) or 'none'}\n- **Current state:** inspect `../state.json`; do not begin unless `READY`.\n- **Allowed files:** {', '.join(task['allowedFiles'])}\n- **Required deliverables:** {', '.join(task['deliverables'])}\n- **Acceptance:** {'; '.join(task['acceptanceCriteria'])}\n\nUse `python \"<blueprint-checkout>/ms-auth/blueprint/runtime/cli.py\" start --run-id {plan['runId']} --task-id {task['id']}` after substituting the actual blueprint checkout path. After work, ensure all deliverables exist and record only validations actually run with `complete`; if blocked, use `block` with a concrete reason.\n\nUse the report template from `blueprint/agents/ROLE_CONTRACT.md`. Do not overlap another role's file ownership.\n"""
        (instructions / f"{task['id']}-{task['role'].lower()}.md").write_text(content, encoding="utf-8")


def create_plan(spec_path: Path, workspace: Path, run_id: str | None) -> str:
    spec, errors = validate_spec(spec_path)
    if errors:
        raise WorkflowError("Specification invalid:\n- " + "\n- ".join(errors))
    workspace = workspace.resolve()
    if not workspace.exists() or not workspace.is_dir():
        raise WorkflowError(f"Workspace must be an existing generated service directory: {workspace}")
    generated_id = run_id or f"{spec['serviceName']}-{dt.datetime.now(dt.timezone.utc).strftime('%Y%m%dt%H%M%SZ').lower()}"
    run_dir = safe_run_dir(generated_id)
    if run_dir.exists():
        raise WorkflowError(f"Run already exists and will not be overwritten: {run_dir}")
    tasks = build_tasks(spec)
    plan = {"schemaVersion": 1, "runId": generated_id, "serviceName": spec["serviceName"], "specification": "specification.json", "tasks": tasks}
    plan_errors = check_plan(plan)
    if plan_errors:
        raise WorkflowError("Generated plan is invalid: " + "; ".join(plan_errors))
    state = {"runId": generated_id, "workspace": str(workspace), "createdAt": now(), "updatedAt": now(), "tasks": {task["id"]: {"status": "PENDING", "startedAt": None, "completedAt": None, "blockedReason": None, "validationResult": task["validationResult"]} for task in tasks}, "validations": [], "events": []}
    refresh_blocked(plan, state)
    for item in plan["tasks"]:
        item["status"] = state["tasks"][item["id"]]["status"]
    run_dir.mkdir(parents=True)
    shutil.copyfile(spec_path, run_dir / "specification.json")
    save_json(run_dir / "plan.json", plan)
    save_json(run_dir / "state.json", state)
    write_instructions(run_dir, plan)
    return generated_id


def task_record(plan: dict[str, Any], state: dict[str, Any], task_id: str) -> tuple[dict[str, Any], dict[str, Any]]:
    task = next((item for item in plan["tasks"] if item["id"] == task_id), None)
    if task is None:
        raise WorkflowError(f"Unknown task id: {task_id}")
    return task, state["tasks"][task_id]


def ensure_deliverables(task: dict[str, Any], workspace: Path) -> list[str]:
    missing = []
    for item in task["deliverables"]:
        rel = safe_relative(item)
        target = (workspace / rel).resolve()
        if workspace.resolve() not in target.parents and target != workspace.resolve():
            raise WorkflowError(f"Deliverable escapes project workspace: {item}")
        if not target.is_file():
            missing.append(item)
    return missing


def workspace_snapshot(workspace: Path) -> dict[str, dict[str, Any]]:
    """Capture metadata only; never read file contents (including any accidental secret)."""
    snapshot: dict[str, dict[str, Any]] = {}
    for path in workspace.rglob("*"):
        if path.is_dir() and not path.is_symlink():
            continue
        stat = path.stat(follow_symlinks=False)
        snapshot[path.relative_to(workspace).as_posix()] = {
            "size": stat.st_size,
            "mtimeNs": stat.st_mtime_ns,
            "kind": "symlink" if path.is_symlink() else "file",
        }
    return snapshot


def changed_workspace_files(workspace: Path, snapshot: dict[str, dict[str, Any]]) -> list[str]:
    current = workspace_snapshot(workspace)
    return sorted(path for path in snapshot.keys() | current.keys() if snapshot.get(path) != current.get(path))


def out_of_scope_files(task: dict[str, Any], paths: list[str]) -> list[str]:
    allowed = task["allowedFiles"]
    return [path for path in paths if not any(fnmatch.fnmatchcase(path, pattern) for pattern in allowed)]


def mutate_task(run_id: str, task_id: str, action: str, reason: str | None = None, validation: str | None = None) -> dict[str, Any]:
    run_dir, plan, state = read_run(run_id)
    task, record = task_record(plan, state, task_id)
    status = record["status"]
    previous_status = status
    workspace = workspace_for(state)
    if action == "start":
        if status != "READY":
            raise WorkflowError(f"Task {task_id} cannot start from {status}; dependencies must be COMPLETED")
        active = [key for key, value in state["tasks"].items() if value["status"] == "IN_PROGRESS" and key != task_id]
        if active:
            raise WorkflowError("Another task is IN_PROGRESS; finish or block it before starting a new task: " + ", ".join(active))
        if not dependencies_complete(task, state["tasks"]):
            raise WorkflowError(f"Task {task_id} dependencies are not completed")
        record.update(status="IN_PROGRESS", startedAt=now(), blockedReason=None, snapshot=workspace_snapshot(workspace), fileScopeValidation="NOT_RUN")
    elif action == "complete":
        if status != "IN_PROGRESS":
            raise WorkflowError(f"Task {task_id} cannot complete from {status}")
        if validation != "PASSED":
            raise WorkflowError("A task can complete only with validation PASSED; use block/fail or report NOT_RUN")
        missing = ensure_deliverables(task, workspace)
        if missing:
            raise WorkflowError("Required deliverables are missing: " + ", ".join(missing))
        changed = changed_workspace_files(workspace, record.get("snapshot", {}))
        forbidden = out_of_scope_files(task, changed)
        if forbidden:
            raise WorkflowError("Task changed files outside its allowed paths: " + ", ".join(forbidden))
        record.update(status="COMPLETED", completedAt=now(), blockedReason=None, changedFiles=changed, fileScopeValidation="PASSED", validationResult={"status": validation, "details": reason or "Completed after deliverable and acceptance review."})
        record.pop("snapshot", None)
    elif action == "block":
        if status not in {"READY", "IN_PROGRESS"}:
            raise WorkflowError(f"Task {task_id} cannot block from {status}")
        if not reason:
            raise WorkflowError("Blocking requires a concrete --reason")
        changed = changed_workspace_files(workspace, record.get("snapshot", {})) if status == "IN_PROGRESS" else []
        forbidden = out_of_scope_files(task, changed)
        record.update(status="BLOCKED", blockedReason=reason, changedFiles=changed, fileScopeValidation="FAILED" if forbidden else ("PASSED" if status == "IN_PROGRESS" else "NOT_RUN"), validationResult={"status": "NOT_RUN", "details": reason + (("; out-of-scope files: " + ", ".join(forbidden)) if forbidden else "")})
        record.pop("snapshot", None)
    elif action == "unblock":
        if status != "BLOCKED":
            raise WorkflowError(f"Task {task_id} cannot unblock from {status}")
        if not dependencies_complete(task, state["tasks"]):
            raise WorkflowError("Cannot unblock while required dependencies are incomplete")
        record.update(status="READY", blockedReason=None)
    elif action == "fail":
        if status != "IN_PROGRESS":
            raise WorkflowError(f"Task {task_id} cannot fail from {status}")
        if not reason:
            raise WorkflowError("Failure requires --reason")
        changed = changed_workspace_files(workspace, record.get("snapshot", {}))
        forbidden = out_of_scope_files(task, changed)
        record.update(status="FAILED", blockedReason=None, changedFiles=changed, fileScopeValidation="FAILED" if forbidden else "PASSED", validationResult={"status": "FAILED", "details": reason + (("; out-of-scope files: " + ", ".join(forbidden)) if forbidden else "")})
        record.pop("snapshot", None)
    elif action == "retry":
        if status != "FAILED":
            raise WorkflowError(f"Task {task_id} cannot retry from {status}")
        if not dependencies_complete(task, state["tasks"]):
            raise WorkflowError("Cannot retry while dependencies are incomplete")
        record.update(status="READY", blockedReason=None, startedAt=None, completedAt=None, validationResult={"status": "NOT_RUN", "details": "Retry requested; prior result retained in event history."}, fileScopeValidation="NOT_RUN")
    refresh_blocked(plan, state)
    state["updatedAt"] = now()
    state.setdefault("events", []).append({"taskId": task_id, "action": action, "from": previous_status, "to": record["status"], "at": state["updatedAt"], "details": reason or ""})
    for item in plan["tasks"]:
        item["status"] = state["tasks"][item["id"]]["status"]
        item["validationResult"] = state["tasks"][item["id"]]["validationResult"]
    save_json(run_dir / "plan.json", plan)
    save_json(run_dir / "state.json", state)
    return state


def validate_markdown_links(root: Path) -> list[dict[str, str]]:
    results = []
    for markdown in sorted(root.rglob("*.md")):
        if "runs" in markdown.parts or "__pycache__" in markdown.parts:
            continue
        for raw in MARKDOWN_LINK.findall(markdown.read_text(encoding="utf-8")):
            link = raw.strip().split("#", 1)[0].split("?", 1)[0]
            if not link or re.match(r"^(https?://|mailto:|#)", raw.strip(), re.I):
                continue
            target = (markdown.parent / link).resolve()
            if not target.exists():
                results.append({"file": markdown.relative_to(root).as_posix(), "link": raw, "status": "FAILED"})
    return results


def validate_project_structure(workspace: Path, spec: dict[str, Any]) -> list[dict[str, str]]:
    pkg = java_package(spec["serviceName"]).replace(".", "/")
    class_name = "".join(part.capitalize() for part in spec["serviceName"].split("-")) + "Application"
    expected = ["pom.xml", "README.md", ".gitignore", "src/main/resources/application.yaml", f"src/main/java/{pkg}", f"src/main/java/{pkg}/{class_name}.java", f"src/main/java/{pkg}/domain/package-info.java", f"src/main/java/{pkg}/application/package-info.java", f"src/main/java/{pkg}/infrastructure/package-info.java", "src/test/java"]
    results = []
    for item in expected:
        exists = (workspace / item).exists()
        results.append({"check": f"structure:{item}", "status": "PASSED" if exists else "FAILED", "details": "present" if exists else "missing"})
    forbidden = []
    for path in workspace.rglob("*"):
        if path.is_symlink():
            forbidden.append(path.relative_to(workspace).as_posix() + " (symlink)")
            continue
        if not path.is_file():
            continue
        rel = path.relative_to(workspace).as_posix()
        if (path.name == ".env" or (path.name.startswith(".env.") and path.name != ".env.example")
                or path.suffix.lower() in {".pem", ".key", ".p12", ".jks"}):
            forbidden.append(rel)
    results.append({"check": "structure:sensitive-files-and-symlinks", "status": "FAILED" if forbidden else "PASSED", "details": ", ".join(sorted(set(forbidden))) or "none"})
    return results


def run_validations(run_id: str) -> list[dict[str, Any]]:
    run_dir, plan, state = read_run(run_id)
    spec, errors = validate_spec(run_dir / "specification.json")
    graph_errors = check_task_graph(plan["tasks"])
    workspace = workspace_for(state)
    link_errors = [{"scope": "blueprint", **item} for item in validate_markdown_links(BLUEPRINT)]
    link_errors.extend({"scope": "workspace", **item} for item in validate_markdown_links(workspace))
    validations: list[dict[str, Any]] = [
        {"check": "specification-schema", "status": "FAILED" if errors else "PASSED", "details": "; ".join(errors) if errors else "Specification conforms to published schema and semantic checks."},
        {"check": "service-name", "status": "FAILED" if not spec or not SERVICE_NAME.fullmatch(spec["serviceName"]) else "PASSED", "details": spec["serviceName"] if spec else "invalid specification"},
        {"check": "task-graph", "status": "FAILED" if graph_errors else "PASSED", "details": "; ".join(graph_errors) if graph_errors else "No missing dependencies or cycles."},
        {"check": "blueprint-markdown-links", "status": "FAILED" if link_errors else "PASSED", "details": json.dumps(link_errors, ensure_ascii=False) if link_errors else "All local Markdown links resolve."},
    ]
    if spec:
        validations.extend(validate_project_structure(workspace, spec))
    plugins = load_json(RUNTIME / "validation-plugins.json")["plugins"]
    validations.extend({"check": plugin["id"], "status": "NOT_RUN", "details": plugin["reason"]} for plugin in plugins)
    for task in plan["tasks"]:
        missing = ensure_deliverables(task, workspace)
        task_status = state["tasks"][task["id"]]["status"]
        result_status = "FAILED" if missing and task_status == "COMPLETED" else "PASSED" if task_status == "COMPLETED" else "NOT_RUN"
        validations.append({"check": f"deliverables:{task['id']}", "status": result_status, "details": ("missing: " + ", ".join(missing)) if missing and task_status == "COMPLETED" else ("present" if not missing and task_status == "COMPLETED" else f"task not completed ({task_status}); pending deliverables: " + ", ".join(missing))})
        scope = state["tasks"][task["id"]].get("fileScopeValidation", "NOT_RUN")
        validations.append({"check": f"file-scope:{task['id']}", "status": scope, "details": ", ".join(state["tasks"][task["id"]].get("changedFiles", [])) or "No task file changes recorded."})
    state["validations"] = validations
    state["updatedAt"] = now()
    save_json(run_dir / "state.json", state)
    write_report(run_dir, plan, state)
    return validations


def write_report(run_dir: Path, plan: dict[str, Any], state: dict[str, Any]) -> None:
    passed = [v for v in state.get("validations", []) if v["status"] == "PASSED"]
    failed = [v for v in state.get("validations", []) if v["status"] == "FAILED"]
    not_run = [v for v in state.get("validations", []) if v["status"] == "NOT_RUN"]
    counts = {status: sum(1 for task in state["tasks"].values() if task["status"] == status) for status in STATUSES}
    lines = [f"# Workflow report: {plan['serviceName']}", "", f"- Run: `{plan['runId']}`", f"- Updated: `{state['updatedAt']}`", "- Agent execution: not inferred from generated handoffs.", "", "## Task states", "", "| Task | Role | State | Validation |", "|---|---|---|---|"]
    for task in plan["tasks"]:
        rec = state["tasks"][task["id"]]
        lines.append(f"| {task['id']} {task['phase']} | {task['role']} | {rec['status']} | {rec['validationResult']['status']} |")
    lines.extend(["", "## Counts", "", "```json", json.dumps(counts, indent=2), "```", "", "## Automated validations", ""])
    for title, group in (("Passed", passed), ("Failed", failed), ("Not run", not_run)):
        lines.append(f"### {title} ({len(group)})")
        lines.append("")
        lines.extend([f"- `{item['check']}` - {item['details']}" for item in group] or ["- None."])
        lines.append("")
    lines.extend(["## Pending / blocked work", ""])
    pending = [task for task in plan["tasks"] if state["tasks"][task["id"]]["status"] != "COMPLETED"]
    lines.extend([f"- `{task['id']}` {task['phase']}: {state['tasks'][task['id']].get('blockedReason') or state['tasks'][task['id']]['status']}" for task in pending] or ["- None."])
    lines.extend(["", "## Transition history", ""])
    events = state.get("events", [])
    lines.extend([f"- `{event['taskId']}` {event['action']}: {event['from']} -> {event['to']}{(': ' + event['details']) if event.get('details') else ''}" for event in events] or ["- No task transitions recorded."])
    lines.append("")
    (run_dir / "report.md").write_text("\n".join(lines), encoding="utf-8")
    save_json(run_dir / "report.json", {"runId": plan["runId"], "counts": counts, "validations": state.get("validations", []), "tasks": state["tasks"], "events": state.get("events", []), "generatedAt": now()})


def java_package(service_name: str) -> str:
    words = service_name.split("-")
    return "com.surtiensambles." + ".".join(words)


def generate_service(spec_path: Path, destination: Path) -> Path:
    spec, errors = validate_spec(spec_path)
    if errors:
        raise WorkflowError("Specification invalid:\n- " + "\n- ".join(errors))
    destination = destination.expanduser().resolve()
    if destination.exists():
        raise WorkflowError(f"Destination already exists; refusing to overwrite: {destination}")
    if destination == REFERENCE_SERVICE or REFERENCE_SERVICE in destination.parents or destination == BLUEPRINT or BLUEPRINT in destination.parents:
        raise WorkflowError("Destination must be separate from ms-auth and its blueprint")
    if destination == REPO_ROOT:
        raise WorkflowError("Destination cannot be the repository root")
    if REPO_ROOT in destination.parents:
        # Keep future projects in a clearly separate top-level location if inside the repository.
        if destination.relative_to(REPO_ROOT).parts[0] != "generated-services":
            raise WorkflowError("Repository-local destinations must be under generated-services/")
    pkg = java_package(spec["serviceName"])
    tokens = {"SERVICE_NAME": spec["serviceName"], "JAVA_GROUP": pkg}
    java_class = "".join(part.capitalize() for part in spec["serviceName"].split("-")) + "Application"
    tokens["JAVA_CLASS"] = java_class
    files = {
        "README.md.tmpl": "README.md", "application.yaml.tmpl": "src/main/resources/application.yaml", "pom.xml.tmpl": "pom.xml", ".gitignore": ".gitignore", "Application.java.tmpl": f"src/main/java/{Path(*pkg.split('.'))}/{java_class}.java"
    }
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.mkdir()
    try:
        for template_name, relative in files.items():
            source = RUNTIME / "templates" / "generic" / template_name
            text = source.read_text(encoding="utf-8")
            for key, value in tokens.items():
                text = text.replace("${" + key + "}", value)
            target = destination / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(text, encoding="utf-8")
        package_path = Path(*pkg.split("."))
        for package in (package_path, package_path / "domain", package_path / "application", package_path / "infrastructure"):
            package_dir = destination / "src/main/java" / package
            package_dir.mkdir(parents=True, exist_ok=True)
            package_name = pkg if package == package_path else pkg + "." + package.name
            (package_dir / "package-info.java").write_text(f"/** {package.name} layer; add only approved service behavior. */\npackage {package_name};\n", encoding="utf-8")
        test_package = destination / "src/test/java" / package_path
        test_package.mkdir(parents=True, exist_ok=True)
        (test_package / "package-info.java").write_text(f"/** Automated tests for {spec['serviceName']}. */\npackage {pkg};\n", encoding="utf-8")
        (destination / "docs").mkdir()
        (destination / ".codex-workflow").mkdir()
        spec_copy = destination / ".codex-workflow/specification.json"
        spec_copy.write_text(json.dumps(spec, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        (destination / "docs/README.md").write_text("# Project documentation\n\nDocument only approved and implemented behavior.\n", encoding="utf-8")
        (destination / ".codex-workflow/GENERATION_MANIFEST.md").write_text(f"# Generation manifest\n\n- Generic starter generated from the blueprint.\n- Source service: `{spec['serviceName']}`.\n- Authentication features were not added by the generator.\n- No source files, secrets, database contents, build output, or history were copied from `ms-auth`.\n", encoding="utf-8")
    except Exception as exc:
        raise WorkflowError(f"Generation failed; partial destination was preserved for inspection: {destination}: {exc}") from exc
    return destination


def print_json(value: Any) -> None:
    print(json.dumps(value, indent=2, ensure_ascii=False))


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    p = sub.add_parser("validate-spec"); p.add_argument("--spec", type=Path, required=True)
    p = sub.add_parser("plan"); p.add_argument("--spec", type=Path, required=True); p.add_argument("--workspace", type=Path, required=True); p.add_argument("--run-id")
    p = sub.add_parser("status"); p.add_argument("--run-id", required=True)
    p = sub.add_parser("start"); p.add_argument("--run-id", required=True); p.add_argument("--task-id", required=True)
    p = sub.add_parser("complete"); p.add_argument("--run-id", required=True); p.add_argument("--task-id", required=True); p.add_argument("--validation", choices=["PASSED"], required=True); p.add_argument("--details")
    for command in ("block", "fail"):
        p = sub.add_parser(command); p.add_argument("--run-id", required=True); p.add_argument("--task-id", required=True); p.add_argument("--reason", required=True)
    for command in ("unblock", "retry"):
        p = sub.add_parser(command); p.add_argument("--run-id", required=True); p.add_argument("--task-id", required=True)
    p = sub.add_parser("validate-run"); p.add_argument("--run-id", required=True)
    p = sub.add_parser("report"); p.add_argument("--run-id", required=True)
    p = sub.add_parser("generate"); p.add_argument("--spec", type=Path, required=True); p.add_argument("--destination", type=Path, required=True)
    p = sub.add_parser("check-plan"); p.add_argument("--plan", type=Path, required=True)
    p = sub.add_parser("check-links"); p.add_argument("--root", type=Path, default=BLUEPRINT)
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        if args.command == "validate-spec":
            spec, errors = validate_spec(args.spec)
            print_json({"status": "FAILED" if errors else "PASSED", "errors": errors, "serviceName": spec.get("serviceName") if spec else None})
            return 1 if errors else 0
        if args.command == "plan":
            run_id = create_plan(args.spec, args.workspace, args.run_id)
            print(f"Created run {run_id} at {safe_run_dir(run_id)}")
            print("Role instructions were prepared; no agent was invoked.")
            return 0
        if args.command == "generate":
            print(generate_service(args.spec, args.destination))
            return 0
        if args.command == "check-plan":
            plan = load_json(args.plan); errors = check_plan(plan)
            print_json({"status": "FAILED" if errors else "PASSED", "errors": errors})
            return 1 if errors else 0
        if args.command == "check-links":
            errors = validate_markdown_links(args.root.resolve())
            print_json({"status": "FAILED" if errors else "PASSED", "errors": errors})
            return 1 if errors else 0
        if args.command == "status":
            _, plan, state = read_run(args.run_id)
            print_json({"runId": args.run_id, "workspace": state["workspace"], "tasks": [{"id": task["id"], "phase": task["phase"], **state["tasks"][task["id"]]} for task in plan["tasks"]]})
            return 0
        if args.command == "report":
            run_dir, plan, state = read_run(args.run_id); write_report(run_dir, plan, state)
            print((run_dir / "report.md").read_text(encoding="utf-8"))
            return 0
        if args.command == "validate-run":
            result = run_validations(args.run_id); print_json(result)
            return 1 if any(item["status"] == "FAILED" for item in result) else 0
        if args.command in {"start", "complete", "block", "unblock", "fail", "retry"}:
            details = getattr(args, "details", None) if args.command == "complete" else getattr(args, "reason", None)
            mutate_task(args.run_id, args.task_id, args.command, details, getattr(args, "validation", None))
            print(f"Task {args.task_id}: {args.command} recorded")
            return 0
    except WorkflowError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 2
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
