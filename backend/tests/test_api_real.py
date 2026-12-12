"""Flujo extremo a extremo con el motor real: subir un .mp4 por la API y leer el resultado."""
import json

import pytest

from app import main
from app.engines import topview

from .conftest import wait_done
from .synth_video import GroundTruthDetector, make_match_video


@pytest.fixture()
def video(tmp_path_factory):
    path = tmp_path_factory.mktemp("up") / "partido.mp4"
    return path, make_match_video(path, seconds=10)


def test_real_video_through_the_api(client, video, monkeypatch):
    video, truth = video
    monkeypatch.delenv("PITCH_CORNERS", raising=False)
    monkeypatch.setattr(topview, "_make_detector", lambda bg, geo, roi=None: GroundTruthDetector(truth, geo))  # sin descargar el modelo
    with video.open("rb") as fh:
        r = client.post("/api/analyses", files={"video": ("partido.mp4", fh, "video/mp4")}, data={"engine": "topview"})
    assert r.status_code == 202
    body = wait_done(client, r.json()["id"])
    assert body["status"] == "done", body.get("error")
    res = body["result"]
    assert res["engine"] == "topview" and res["simulated"] is False
    assert 15 <= len(res["players"]) <= 18
    assert {t["id"] for t in res["teams"]} == {0, 1} and all(t["distance_m"] > 50 for t in res["teams"])
    assert res["frames"] and all(0 <= p[2] <= 105 and 0 <= p[3] <= 68 for f in res["frames"] for p in f["p"])
    assert res["teams"][0]["possession_pct"] is None  # sin detección de balón no se inventa la posesión
    assert all(0.0 <= v <= 1.0 for row in res["teams"][0]["heatmap"] for v in row)
    json.dumps(res)  # serializable tal cual se envía a la app
    assert not (main._job_dir(body["id"]) / "input.mp4").exists()  # el vídeo no se conserva


def test_unusable_video_reports_a_readable_error(client, tmp_path):
    bad = tmp_path / "x.mp4"
    bad.write_bytes(b"\x00" * 2048)
    with bad.open("rb") as fh:
        r = client.post("/api/analyses", files={"video": ("x.mp4", fh, "video/mp4")}, data={"engine": "topview"})
    body = wait_done(client, r.json()["id"])
    assert body["status"] == "failed" and "vídeo" in body["error"]
