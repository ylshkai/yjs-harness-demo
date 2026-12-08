"""End-to-end smoke: bind, idempotent replay, unbind. Requires both services."""
from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request
import uuid

VEHICLE = os.environ.get("VEHICLE_URL", "http://127.0.0.1:8080")
TERMINAL = os.environ.get("TERMINAL_URL", "http://127.0.0.1:8081")


def call(method: str, url: str, body=None, headers=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    request = urllib.request.Request(url, data=data, method=method, headers={
        "Content-Type": "application/json",
        "X-Request-Id": "smoke-" + uuid.uuid4().hex[:8],
        **(headers or {}),
    })
    try:
        response = urllib.request.urlopen(request, timeout=10)
        return response.status, json.loads(response.read())
    except urllib.error.HTTPError as exc:
        return exc.code, json.loads(exc.read())


def require(status, payload, expected=200):
    if status != expected or payload.get("code") != "0":
        raise AssertionError(f"expected {expected}/code=0, got {status} {payload}")
    return payload["data"]


def main() -> int:
    vin = "VIN-DEMO-0001"
    terminal_code = "T-1001"
    bind_key = "smoke-bind-" + uuid.uuid4().hex[:8]
    unbind_key = "smoke-unbind-" + uuid.uuid4().hex[:8]

    detail = require(*call("GET", f"{VEHICLE}/api/v1/vehicles/{vin}"))
    if detail["terminalBindStatus"] != "UNBOUND":
        require(*call("DELETE", f"{VEHICLE}/api/v1/vehicles/{vin}/terminal", None,
                      {"Idempotency-Key": "cleanup-" + uuid.uuid4().hex[:8]}))

    bound = require(*call("PUT", f"{VEHICLE}/api/v1/vehicles/{vin}/terminal",
                          {"terminalCode": terminal_code}, {"Idempotency-Key": bind_key}))
    if bound["terminalBindStatus"] != "BOUND" or bound["terminalCode"] != terminal_code:
        raise AssertionError(f"bad bind result: {bound}")

    replay = require(*call("PUT", f"{VEHICLE}/api/v1/vehicles/{vin}/terminal",
                           {"terminalCode": terminal_code}, {"Idempotency-Key": bind_key}))
    if replay["terminalBindStatus"] != "BOUND":
        raise AssertionError(f"bad replay result: {replay}")

    terminal = require(*call("GET", f"{TERMINAL}/api/v1/terminals/{terminal_code}"))
    if terminal["status"] != "BOUND" or terminal["vehicleVin"] != vin:
        raise AssertionError(f"terminal not bound: {terminal}")

    unbound = require(*call("DELETE", f"{VEHICLE}/api/v1/vehicles/{vin}/terminal", None,
                            {"Idempotency-Key": unbind_key}))
    if unbound["terminalBindStatus"] != "UNBOUND":
        raise AssertionError(f"bad unbind result: {unbound}")

    terminal = require(*call("GET", f"{TERMINAL}/api/v1/terminals/{terminal_code}"))
    if terminal["status"] != "AVAILABLE" or terminal["vehicleVin"] is not None:
        raise AssertionError(f"terminal not released: {terminal}")

    print("SMOKE OK: bind -> replay -> terminal BOUND -> unbind -> terminal AVAILABLE")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:  # noqa: BLE001
        print(f"SMOKE FAILED: {exc}", file=sys.stderr)
        raise SystemExit(1)
