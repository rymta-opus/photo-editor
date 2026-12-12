"""Автоматичні тести REST API сервера PhotoApp (pytest + TestClient)."""
import os
import tempfile

TMP = tempfile.mkdtemp()
os.environ["PHOTOAPP_DB_URL"] = f"sqlite:///{TMP}/test.db"
os.environ["PHOTOAPP_STORAGE_DIR"] = f"{TMP}/photos"
os.environ["PHOTOAPP_API_KEY"] = "test-key"
os.environ["PHOTOAPP_MAX_UPLOAD_MB"] = "1"

import pytest
from fastapi.testclient import TestClient

from app.main import app

JPEG = b"\xff\xd8\xff\xe0" + b"0" * 2048 + b"\xff\xd9"
H = {"X-Api-Key": "test-key", "X-Device-Id": "pixel-7-test"}
OTHER = {"X-Api-Key": "test-key", "X-Device-Id": "other-device"}


@pytest.fixture(scope="module")
def client():
    with TestClient(app) as c:
        yield c


def upload(client, media_id, headers=H, data=JPEG, mime="image/jpeg"):
    return client.post(
        "/api/photos", headers=headers,
        files={"file": (f"IMG_{media_id}.jpg", data, mime)},
        data={"media_id": media_id, "name": f"IMG_{media_id}.jpg", "date_added": 1765500000 + media_id},
    )


def test_health(client):
    r = client.get("/api/health")
    assert r.status_code == 200 and r.json()["status"] == "ok"


def test_requires_api_key(client):
    r = client.get("/api/photos", headers={"X-Api-Key": "wrong", "X-Device-Id": "pixel-7-test"})
    assert r.status_code == 401


def test_upload_and_get(client):
    r = upload(client, 101)
    assert r.status_code == 201
    body = r.json()
    assert body["media_id"] == 101 and body["size_bytes"] == len(JPEG)
    r2 = client.get(f"/api/photos/{body['id']}", headers=H)
    assert r2.status_code == 200 and r2.json()["name"] == "IMG_101.jpg"


def test_upload_is_idempotent(client):
    first = upload(client, 102)
    again = upload(client, 102)
    assert first.status_code == 201 and again.status_code == 200
    assert first.json()["id"] == again.json()["id"]


def test_rejects_wrong_type_and_size(client):
    assert upload(client, 103, data=b"hello", mime="text/plain").status_code == 415
    assert upload(client, 104, data=b"\xff" * (1024 * 1024 + 1)).status_code == 413


def test_list_sorted_and_filtered(client):
    upload(client, 105)
    r = client.get("/api/photos", headers=H)
    dates = [p["date_added"] for p in r.json()["items"]]
    assert dates == sorted(dates, reverse=True)
    pid = r.json()["items"][0]["id"]
    client.patch(f"/api/photos/{pid}", headers=H, json={"is_favorite": True})
    fav = client.get("/api/photos?favorite=true", headers=H).json()
    assert fav["total"] == 1 and fav["items"][0]["id"] == pid


def test_update_description(client):
    pid = upload(client, 106).json()["id"]
    r = client.patch(f"/api/photos/{pid}", headers=H, json={"description": "Море, 2026"})
    assert r.status_code == 200 and r.json()["description"] == "Море, 2026"


def test_download_returns_same_bytes(client):
    pid = upload(client, 107).json()["id"]
    r = client.get(f"/api/photos/{pid}/file", headers=H)
    assert r.status_code == 200 and r.content == JPEG
    assert r.headers["content-type"] == "image/jpeg"


def test_device_isolation(client):
    pid = upload(client, 108).json()["id"]
    assert client.get(f"/api/photos/{pid}", headers=OTHER).status_code == 404
    assert client.delete(f"/api/photos/{pid}", headers=OTHER).status_code == 404


def test_delete(client):
    pid = upload(client, 109).json()["id"]
    assert client.delete(f"/api/photos/{pid}", headers=H).status_code == 204
    assert client.get(f"/api/photos/{pid}", headers=H).status_code == 404
