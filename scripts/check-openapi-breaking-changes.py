#!/usr/bin/env python3
"""Breaking-change gate for the published OpenAPI specs (API-04).

Compares the regenerated specs in docs/openapi/ against a baseline directory
(usually the committed specs from the previous commit) and fails when a change
is breaking for clients:

- a path or operation (method) was removed
- a request-body schema or response schema was removed
- a required request-body property was removed, or a property became required
- a response property was removed

Additive changes (new paths, operations, optional properties) pass. Usage:

    python3 scripts/check-openapi-breaking-changes.py <baseline-dir> <regenerated-dir>
"""

import json
import pathlib
import sys


def load_specs(directory):
    specs = {}
    for path in sorted(pathlib.Path(directory).glob("*.json")):
        specs[path.name] = json.loads(path.read_text())
    return specs


def operations(spec):
    for path, item in spec.get("paths", {}).items():
        for method in ("get", "post", "put", "patch", "delete"):
            if method in item:
                yield path, method, item[method]


def schema_refs(operation):
    """Collect $ref targets used by an operation's request/response bodies."""
    refs = set()
    for part in (operation.get("requestBody", {}), operation.get("responses", {})):
        stack = [part]
        while stack:
            node = stack.pop()
            if isinstance(node, dict):
                if "$ref" in node:
                    refs.add(node["$ref"])
                stack.extend(node.values())
            elif isinstance(node, list):
                stack.extend(node)
    return refs


def required_properties(spec, ref):
    name = ref.rsplit("/", 1)[-1]
    schema = spec.get("components", {}).get("schemas", {}).get(name, {})
    return set(schema.get("required", [])), set(schema.get("properties", {}))


def check_service(name, baseline, current):
    breaking = []
    baseline_ops = {(p, m): op for p, m, op in operations(baseline)}
    current_ops = {(p, m): op for p, m, op in operations(current)}

    for key in sorted(set(baseline_ops) - set(current_ops)):
        breaking.append(f"removed operation {key[1].upper()} {key[0]}")

    for key in sorted(set(baseline_ops) & set(current_ops)):
        old_refs, new_refs = schema_refs(baseline_ops[key]), schema_refs(current_ops[key])
        for ref in sorted(old_refs - new_refs):
            breaking.append(f"{key[1].upper()} {key[0]}: schema {ref} no longer used")
        for ref in sorted(old_refs & new_refs):
            old_req, old_props = required_properties(baseline, ref)
            new_req, new_props = required_properties(current, ref)
            for prop in sorted(old_props - new_props):
                breaking.append(f"{key[1].upper()} {key[0]}: property {prop} removed from {ref}")
            for prop in sorted(new_req - old_req):
                breaking.append(f"{key[1].upper()} {key[0]}: property {prop} became required in {ref}")
            for prop in sorted(old_req - new_req):
                pass  # relaxing a requirement is safe

    return breaking


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    baseline, current = load_specs(sys.argv[1]), load_specs(sys.argv[2])
    failures = []
    for name in sorted(set(baseline) | set(current)):
        if name not in baseline:
            print(f"new spec {name} (no baseline to diff against)")
            continue
        if name not in current:
            failures.append(f"{name}: spec missing from regenerated output")
            continue
        for problem in check_service(name, baseline[name], current[name]):
            failures.append(f"{name}: {problem}")
    if failures:
        print("BREAKING OpenAPI changes detected:")
        for failure in failures:
            print(f"  - {failure}")
        return 1
    print("No breaking OpenAPI changes.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
