"""Lightweight deterministic contract lint (no external Node toolchain required)."""
from __future__ import annotations

import json
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[1]
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")
SPECS = [ROOT / "contracts" / "openapi" / "vehicle.v1.yaml",
         ROOT / "contracts" / "openapi" / "terminal.v1.yaml"]
ERRORS = ROOT / "contracts" / "errors.yaml"


def resolve_param(spec: dict, param: dict) -> dict:
    ref = param.get("$ref")
    if not ref:
        return param
    name = ref.rsplit("/", 1)[-1]
    return spec.get("components", {}).get("parameters", {}).get(name, {})


def walk_examples(node):
    if isinstance(node, dict):
        for key, value in node.items():
            if key == "externalValue" and isinstance(value, str):
                yield value
            else:
                yield from walk_examples(value)
    elif isinstance(node, list):
        for item in node:
            yield from walk_examples(item)


def lint_spec(path: Path) -> tuple[int, int]:
    spec = yaml.safe_load(path.read_text(encoding="utf-8"))
    errors = []
    paths = spec.get("paths") or {}
    operations = 0
    for route, item in paths.items():
        if not route.startswith(("/api/", "/internal/")):
            errors.append(f"{path.name}: route must start with /api/ or /internal/: {route}")
        for method, operation in item.items():
            if method not in {"get", "post", "put", "delete", "patch"}:
                continue
            operations += 1
            where = f"{method.upper()} {route}"
            if not operation.get("operationId"):
                errors.append(f"{where}: missing operationId")
            if not operation.get("tags"):
                errors.append(f"{where}: missing tags")
            responses = operation.get("responses") or {}
            if "200" not in responses:
                errors.append(f"{where}: missing 200 response")

            if path.name.startswith("vehicle"):
                params = [resolve_param(spec, p) for p in operation.get("parameters", [])]
                has_idem = any(p.get("in") == "header" and p.get("name") == "Idempotency-Key"
                               and p.get("required") is True for p in params)
                if method in {"put", "delete"} and not has_idem:
                    errors.append(f"{where}: write operation missing required Idempotency-Key")

    for external in walk_examples(spec):
        target = (path.parent / external).resolve()
        if not target.exists():
            errors.append(f"{path.name}: missing example {external}")
            continue
        try:
            json.loads(target.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            errors.append(f"{target.relative_to(ROOT)}: invalid JSON: {exc}")
    return operations, len(errors), errors


def main() -> int:
    all_errors = []
    total_ops = 0
    for spec in SPECS:
        ops, _, errors = lint_spec(spec)
        total_ops += ops
        all_errors.extend(errors)

    catalog = yaml.safe_load(ERRORS.read_text(encoding="utf-8")) or {}
    codes = [item.get("code") for item in catalog.get("errors", [])]
    dupes = {code for code in codes if codes.count(code) > 1}
    if dupes:
        all_errors.append(f"errors.yaml duplicate codes: {sorted(dupes)}")

    if all_errors:
        print("[contract-lint] FAILED", file=sys.stderr)
        for error in all_errors:
            print("  - " + error, file=sys.stderr)
        return 1
    print(f"[contract-lint] OK specs={len(SPECS)} operations={total_ops} errorCodes={len(codes)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
