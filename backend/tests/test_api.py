import time

import pytest
from fastapi.testclient import TestClient

from app import main


@pytest.fixture()
def client(tmp_path, monkeypatch):
    monkeypatch.setattr(main, "DATA_DIR", tmp_path)
    main._jobs.clear()
    return TestClient(main.app)


def wait_done(client, job_id):
    for _ in range(50):
        body = client.get(f"/api/analyses/{job_id}").json()
        if body["status"] in ("done", "failed"):
            return body
        time.sleep(0.1)
    raise AssertionError("timeout")


def test_demo_flow(client):
    r = client.post("/api/analyses", files={"video": ("m.mp4", b"x" * 100)}, data={"engine": "demo"})
    assert r.status_code == 202
    body = wait_done(client, r.json()["id"])
    assert body["status"] == "done"
    res = body["result"]
    assert res["simulated"] is True and len(res["players"]) == 22 and res["frames"]
    assert not (main._job_dir(body["id"]) / "input.mp4").exists()  # el vídeo se borra


def test_rejects_bad_extension(client):
    r = client.post("/api/analyses", files={"video": ("m.txt", b"x")}, data={"engine": "demo"})
    assert r.status_code == 415


def test_rejects_empty_file(client):
    r = client.post("/api/analyses", files={"video": ("m.mp4", b"")}, data={"engine": "demo"})
    assert r.status_code == 400


def test_rejects_unknown_engine(client):
    r = client.post("/api/analyses", files={"video": ("m.mp4", b"x")}, data={"engine": "nope"})
    assert r.status_code == 422


def test_unknown_job_is_404(client):
    assert client.get("/api/analyses/doesnotexist").status_code == 404


def test_engine_failure_is_reported(client):
    r = client.post("/api/analyses", files={"video": ("m.mp4", b"x")}, data={"engine": "gamestate"})
    body = wait_done(client, r.json()["id"])
    assert body["status"] == "failed" and "sn-gamestate" in body["error"]
