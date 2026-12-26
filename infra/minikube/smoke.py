"""Vérifier une réservation via le même frontend Nginx que le navigateur."""
import json
import os
import sys
import time
from datetime import datetime, timedelta, timezone
from urllib.request import Request, urlopen


def call(path, body=None, token=None, method=None):
    headers = {"Origin": os.environ.get("SMARTCAMPUS_ORIGIN", "http://localhost:3001")}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if body is not None:
        headers["Content-Type"] = "application/json"
    data = None if body is None else json.dumps(body).encode()
    with urlopen(Request(base + path, data=data, headers=headers, method=method), timeout=10) as response:
        payload = response.read()
        if response.headers.get_content_type() == "application/json":
            return json.loads(payload)
        return payload


def login(account):
    return call("/api/auth/login", {
        "email": f"{account}@smartcompus.com",
        "password": os.environ["SMARTCAMPUS_SMOKE_PASSWORD"],
    })["token"]


def verify(release_tag):
    for attempt in range(90):
        try:
            assert b"SmartCampus" in call("/")
            assert call("/health").strip() == b"ok"
            assert call("/api/health")["release"] == release_tag
            student = login("etudiant")
            admin = login("admin")
            break
        except (OSError, AssertionError):
            if attempt == 89:
                raise
            time.sleep(2)

    start = datetime.now(timezone.utc) + timedelta(days=1)
    end = start + timedelta(minutes=10)
    period = {"startAt": start.isoformat(), "endAt": end.isoformat()}
    query = "&".join(f"{key}={value.replace('+', '%2B')}" for key, value in period.items())
    room = call(f"/api/rooms/available?{query}", token=student)[0]
    booking = call("/api/reservations", {"roomId": room["id"], **period}, student)
    resource = f"/api/reservations/{booking['id']}"
    try:
        assert booking["status"] == "PENDING"
        pending = call("/api/admin/reservations/pending", token=admin)
        assert any(item["id"] == booking["id"] for item in pending)
        approved = call(f"/api/admin/reservations/{booking['id']}/approve", token=admin, method="POST")
        assert approved["status"] == "ACTIVE"
        history = call("/api/reservations/mine", token=student)
        assert any(item["id"] == booking["id"] and item["status"] == "ACTIVE" for item in history)
    finally:
        cancelled = call(resource + "/cancel", token=student, method="POST")
        assert cancelled["status"] == "CANCELLED"

    print(json.dumps({
        "release": release_tag,
        "frontend": "ok",
        "reservation": ["PENDING", "ACTIVE", "CANCELLED"],
    }, indent=2))


if __name__ == "__main__":
    base = sys.argv[1].rstrip("/")
    verify(sys.argv[2])
