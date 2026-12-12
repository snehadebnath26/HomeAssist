#!/usr/bin/env python3

import getpass
import json
import sys
import uuid
import warnings
from datetime import datetime, timezone
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener


GATEWAY_URL = "http://localhost:8080"


class RejectRedirects(HTTPRedirectHandler):
    def redirect_request(self, request, file_pointer, code, message, headers, new_url):
        return None


def _request_json(opener, method, path, expected_status, payload=None, token=None):
    headers = {"Accept": "application/json"}
    body = None
    if payload is not None:
        headers["Content-Type"] = "application/json"
        body = json.dumps(payload).encode("utf-8")
    if token is not None:
        headers["Authorization"] = f"Bearer {token}"

    request = Request(
        f"{GATEWAY_URL}{path}",
        data=body,
        headers=headers,
        method=method,
    )
    try:
        with opener.open(request, timeout=15) as response:
            status = response.getcode()
            response_body = response.read()
    except HTTPError as error:
        raise RuntimeError(f"{method} {path} returned HTTP {error.code}.") from None
    except URLError:
        raise RuntimeError(f"{method} {path} could not reach the local gateway.") from None

    if status != expected_status:
        raise RuntimeError(f"{method} {path} returned HTTP {status}, expected {expected_status}.")
    try:
        return json.loads(response_body)
    except (UnicodeDecodeError, json.JSONDecodeError):
        raise RuntimeError(f"{method} {path} returned an invalid JSON response.") from None


def run_smoke_test(password, email=None, opener=None):
    if not password or len(password.encode("utf-8")) > 72:
        raise ValueError("Choose a non-empty password no longer than 72 UTF-8 bytes.")

    if email is None:
        timestamp = datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S")
        email = f"homeassist-local-{timestamp}-{uuid.uuid4().hex[:8]}@example.com"
    if opener is None:
        opener = build_opener(ProxyHandler({}), RejectRedirects())

    registered = _request_json(
        opener,
        "POST",
        "/api/auth/register",
        201,
        {
            "name": "HomeAssist Local Test Resident",
            "email": email,
            "password": password,
            "phone": "555-0101",
            "addressLine1": "1 Local Test Lane",
            "city": "Test City",
            "state": "NA",
            "postalCode": "00000",
        },
    )
    principal_id = registered.get("principalId")
    if (
        registered.get("role") != "RESIDENT"
        or registered.get("principalType") != "RESIDENT"
        or not isinstance(principal_id, int)
        or principal_id <= 0
    ):
        raise RuntimeError("Auth Service returned an invalid resident account response.")

    login = _request_json(
        opener,
        "POST",
        "/api/auth/login",
        200,
        {"email": email, "password": password},
    )
    access_token = login.get("accessToken")
    account = login.get("account") or {}
    if (
        login.get("tokenType") != "Bearer"
        or not isinstance(access_token, str)
        or not access_token
        or account.get("principalId") != principal_id
        or account.get("role") != "RESIDENT"
    ):
        raise RuntimeError("Auth Service returned an invalid resident login response.")

    created = _request_json(
        opener,
        "POST",
        "/api/maintenance",
        201,
        {
            "userId": principal_id,
            "title": "Local test plumbing request",
            "description": "Check the kitchen sink faucet for a leak.",
            "category": "PLUMBING",
            "priority": "MEDIUM",
        },
        access_token,
    )
    request_id = created.get("id")
    status = created.get("status")
    technician_id = created.get("technicianId")
    if (
        created.get("userId") != principal_id
        or not isinstance(request_id, int)
        or status not in {"ASSIGNED", "PENDING"}
        or (status == "ASSIGNED" and technician_id is None)
    ):
        raise RuntimeError("Maintenance Service returned an invalid creation response.")

    requests = _request_json(
        opener,
        "GET",
        f"/api/maintenance/user/{principal_id}",
        200,
        token=access_token,
    )
    if not isinstance(requests, list) or not any(item.get("id") == request_id for item in requests):
        raise RuntimeError("The new maintenance request was not returned to its resident.")

    return {
        "email": email,
        "principal_id": principal_id,
        "request_id": request_id,
        "status": status,
        "technician_id": technician_id,
    }


def _read_password():
    try:
        with warnings.catch_warnings():
            warnings.simplefilter("error", getpass.GetPassWarning)
            password = getpass.getpass("Choose a local test password (12+ characters recommended): ")
            confirmation = getpass.getpass("Confirm password: ")
    except (EOFError, OSError, getpass.GetPassWarning):
        raise RuntimeError("Run this script from an interactive terminal so the password stays hidden.") from None
    if password != confirmation:
        raise RuntimeError("The passwords did not match.")
    if len(password) < 12:
        raise RuntimeError("Choose a password with at least 12 characters.")
    if len(password.encode("utf-8")) > 72:
        raise RuntimeError("The password must not exceed 72 UTF-8 bytes.")
    return password


def main():
    try:
        result = run_smoke_test(_read_password())
    except (RuntimeError, ValueError) as error:
        print(f"FAILED: {error}", file=sys.stderr)
        return 1

    print(f"Resident created: {result['email']} (principalId={result['principal_id']})")
    print("Login and JWT validation through the gateway: PASS (token not displayed)")
    print(
        f"Maintenance request created: id={result['request_id']}, "
        f"status={result['status']}, technicianId={result['technician_id']}"
    )
    print("Resident request retrieval: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
