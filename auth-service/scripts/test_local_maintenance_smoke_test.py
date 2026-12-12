import json
import unittest
from urllib.parse import urlparse

import local_maintenance_smoke_test as smoke_test


class FakeResponse:
    def __init__(self, value, status):
        self.body = json.dumps(value).encode("utf-8")
        self.status = status

    def __enter__(self):
        return self

    def __exit__(self, exception_type, exception, traceback):
        return False

    def getcode(self):
        return self.status

    def read(self):
        return self.body


class FakeOpener:
    def __init__(self, assignment_status):
        self.assignment_status = assignment_status
        self.requests = []

    def open(self, request, timeout):
        self.requests.append(request)
        path = urlparse(request.full_url).path
        if path == "/api/auth/register":
            status = 201
            response = {
                "accountId": 81,
                "email": "local-test@example.com",
                "role": "RESIDENT",
                "principalType": "RESIDENT",
                "principalId": 41,
            }
        elif path == "/api/auth/login":
            status = 200
            response = {
                "accessToken": "test-token",
                "tokenType": "Bearer",
                "expiresIn": 900,
                "account": {"role": "RESIDENT", "principalId": 41},
            }
        elif path == "/api/maintenance":
            status = 201
            response = {
                "id": 93,
                "userId": 41,
                "technicianId": 12 if self.assignment_status == "ASSIGNED" else None,
                "status": self.assignment_status,
            }
        elif path == "/api/maintenance/user/41":
            status = 200
            response = [{"id": 93, "userId": 41}]
        else:
            raise AssertionError(f"Unexpected endpoint path: {path}")
        return FakeResponse(response, status)


class LocalMaintenanceSmokeTest(unittest.TestCase):
    def test_runs_registration_login_assignment_and_resident_retrieval(self):
        opener = FakeOpener("ASSIGNED")

        result = smoke_test.run_smoke_test(
            "local-test-password",
            email="local-test@example.com",
            opener=opener,
        )

        self.assertEqual(41, result["principal_id"])
        self.assertEqual(93, result["request_id"])
        self.assertEqual("ASSIGNED", result["status"])
        self.assertEqual(12, result["technician_id"])
        self.assertEqual("Bearer test-token", opener.requests[2].get_header("Authorization"))
        body = json.loads(opener.requests[2].data)
        self.assertEqual(41, body["userId"])
        self.assertEqual("PLUMBING", body["category"])

    def test_reports_pending_when_no_technician_was_assigned(self):
        result = smoke_test.run_smoke_test(
            "local-test-password",
            email="local-test@example.com",
            opener=FakeOpener("PENDING"),
        )

        self.assertEqual("PENDING", result["status"])
        self.assertIsNone(result["technician_id"])

    def test_rejects_empty_or_overlong_password_before_requests(self):
        opener = FakeOpener("PENDING")

        with self.assertRaises(ValueError):
            smoke_test.run_smoke_test("", opener=opener)
        with self.assertRaises(ValueError):
            smoke_test.run_smoke_test("é" * 37, opener=opener)

        self.assertEqual([], opener.requests)


if __name__ == "__main__":
    unittest.main()
