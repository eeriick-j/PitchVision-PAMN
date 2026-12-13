import time

import pytest
from fastapi.testclient import TestClient

from app import main


@pytest.fixture(autouse=True)
def side_view_by_default(monkeypatch):
    """Los vídeos sintéticos son de cámara lateral; los tests de vista cenital fijan VIEW=top ellos mismos."""
    monkeypatch.setenv("VIEW", "side")


@pytest.fixture()
def client(tmp_path, monkeypatch):
    monkeypatch.setattr(main, "DATA_DIR", tmp_path)
    main._jobs.clear()
    return TestClient(main.app)


def wait_done(client, job_id, timeout_s: float = 30.0):
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        body = client.get(f"/api/analyses/{job_id}").json()
        if body["status"] in ("done", "failed"):
            return body
        time.sleep(0.1)
    raise AssertionError("timeout")
