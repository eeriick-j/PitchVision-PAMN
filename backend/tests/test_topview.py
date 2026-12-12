import math

import cv2
import numpy as np
import pytest

from app.engines import topview
from app.engines.base import EngineError
from app.engines.topview import TopViewEngine
from .synth_video import CORNERS_PX, GroundTruthDetector, make_match_video


@pytest.fixture(scope="module")
def match(tmp_path_factory):
    path = tmp_path_factory.mktemp("vid") / "match.mp4"
    return path, make_match_video(path, seconds=12)


@pytest.fixture(autouse=True)
def fake_model(monkeypatch, match):
    """Sustituye el modelo por un detector con la verdad de terreno (sin red ni descarga)."""
    monkeypatch.delenv("PITCH_CORNERS", raising=False)
    monkeypatch.setattr(topview, "_make_detector", lambda bg, geo, roi=None: GroundTruthDetector(match[1], geo))


def _score(tracks, truth):
    errs, matched, total, agree = [], 0, 0, 0
    for f in tracks.frames:
        for team, x, y in truth["frames"][round(f.t * truth["fps"])]:
            total += 1
            best = min(f.players, key=lambda p: math.hypot(p[2] - x, p[3] - y))
            d = math.hypot(best[2] - x, best[3] - y)
            if d < 2.5:
                matched += 1
                errs.append(d)
                agree += best[1] == team
    return matched / total, float(np.mean(errs)), agree / max(1, matched)


def test_tracks_every_player_with_metre_accuracy_and_correct_teams(match):
    path, truth = match
    progress = []
    tracks = TopViewEngine().run(str(path), progress.append)
    ids = {p[0] for f in tracks.frames for p in f.players}
    assert 15 <= len(ids) <= 18  # 16 jugadores reales; margen por algún corte de identidad
    recall, mean_err, team_agreement = _score(tracks, truth)
    assert recall >= 0.95 and mean_err < 1.0
    assert team_agreement >= 0.95  # equipo 0 = el de la izquierda
    assert tracks.engine == "topview" and not tracks.simulated
    assert progress[-1] == 1.0 and progress == sorted(progress)


def test_manual_corners_override_autodetection(match, monkeypatch):
    path, truth = match
    monkeypatch.setenv("PITCH_CORNERS", ",".join(str(v) for v in CORNERS_PX.flatten()))
    recall, mean_err, _ = _score(TopViewEngine().run(str(path), lambda p: None), truth)
    assert recall >= 0.95 and mean_err < 0.8


def test_moving_camera_is_rejected(tmp_path):
    path = tmp_path / "pan.mp4"
    make_match_video(path, seconds=8, shake_px=40)
    with pytest.raises(EngineError):
        TopViewEngine().run(str(path), lambda p: None)


def test_video_without_pitch_is_rejected(tmp_path):
    path = tmp_path / "gray.mp4"
    w = cv2.VideoWriter(str(path), cv2.VideoWriter_fourcc(*"mp4v"), 25, (640, 360))
    for _ in range(100):
        w.write(np.full((360, 640, 3), 100, np.uint8))
    w.release()
    with pytest.raises(EngineError, match="campo"):
        TopViewEngine().run(str(path), lambda p: None)


def test_unreadable_file_is_a_clean_error(tmp_path):
    path = tmp_path / "bad.mp4"
    path.write_bytes("esto no es un vídeo".encode() * 50)
    with pytest.raises(EngineError):
        TopViewEngine().run(str(path), lambda p: None)
