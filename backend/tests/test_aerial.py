import numpy as np
import pytest

from app.engines import aerial, topview
from app.engines.base import EngineError
from app.engines.calibration import auto_corners, detect_line_rectangle

from .synth_top import make_top_frame


# -- calibración por líneas blancas ---------------------------------------------------------------
def test_line_rectangle_finds_the_pitch_lines_not_the_whole_green():
    frame, truth = make_top_frame()
    corners = detect_line_rectangle(frame)
    assert corners is not None
    assert np.abs(corners - truth).max() < 6  # a pocos píxeles de las esquinas reales


def test_line_rectangle_ignores_half_pitch_and_outer_objects():
    frame, truth = make_top_frame(width=1500, left=200)
    corners = detect_line_rectangle(frame)
    assert corners is not None
    ratio = (corners[1, 0] - corners[0, 0]) / (corners[2, 1] - corners[1, 1])
    assert 1.45 < ratio < 1.65  # el campo entero (105:68), no la mitad ni una zona con grada


def test_line_rectangle_returns_none_on_plain_grass():
    frame = np.full((720, 1280, 3), (60, 140, 70), np.uint8)
    assert detect_line_rectangle(frame) is None


def test_auto_corners_falls_back_to_green_polygon_when_no_lines():
    frame = np.zeros((720, 1280, 3), np.uint8)
    frame[100:620, 150:1130] = (50, 150, 60)  # solo césped, sin líneas
    corners = auto_corners(frame, "top")
    assert abs(corners[0, 0] - 150) < 8 and abs(corners[2, 1] - 620) < 8


# -- detector aéreo --------------------------------------------------------------------------------
def test_tiles_cover_the_roi_with_overlap():
    tiles = aerial.AerialDetector._tiles(1881, 2931)
    covered = np.zeros((1881, 2931), bool)
    for x, y, w, h in tiles:
        covered[y:y + h, x:x + w] = True
    assert covered.all()
    assert all(w <= aerial.INPUT and h <= aerial.INPUT for _, _, w, h in tiles)


def test_missing_custom_aerial_model_is_a_clear_error(monkeypatch, tmp_path):
    monkeypatch.setenv("AERIAL_MODEL", str(tmp_path / "no_existe.onnx"))
    with pytest.raises(EngineError, match="AERIAL_MODEL"):
        aerial.ensure_aerial_model()


def test_aerial_download_failure_and_corrupt_file(monkeypatch, tmp_path):
    from app.engines import detectors
    monkeypatch.delenv("AERIAL_MODEL", raising=False)
    monkeypatch.setenv("PV_MODELS_DIR", str(tmp_path))
    monkeypatch.setattr(detectors.urllib.request, "urlretrieve", lambda u, d: (_ for _ in ()).throw(OSError("sin red")))
    with pytest.raises(EngineError, match="descargar_modelo"):
        aerial.ensure_aerial_model()
    monkeypatch.setattr(detectors.urllib.request, "urlretrieve", lambda u, d: open(d, "wb").write(b"basura"))
    with pytest.raises(EngineError, match="SHA-256"):
        aerial.ensure_aerial_model()
    assert not list(tmp_path.iterdir())


def test_top_view_anchors_players_at_the_box_center():
    from app.engines.detectors import Person
    p = Person((10, 20, 30, 60), (0, 0, 0), top=True)
    assert p.foot == (20, 40)
    assert Person((10, 20, 30, 60), (0, 0, 0)).foot == (20, 60)  # lateral: los pies


def test_view_must_be_top_or_side(monkeypatch):
    monkeypatch.setenv("VIEW", "diagonal")
    with pytest.raises(EngineError, match="VIEW"):
        topview.view()


@pytest.mark.skipif(not aerial.aerial_model_path().exists(), reason="modelo aéreo no descargado")
def test_real_aerial_model_loads_and_finds_nobody_on_empty_grass(monkeypatch):
    monkeypatch.setenv("VIEW", "top")
    det = aerial.AerialDetector()
    out = det.detect(np.full((900, 1400, 3), (60, 140, 70), np.uint8))
    assert out.people == [] and out.ball is None


CLIP = __import__("pathlib").Path(__file__).resolve().parents[1] / "pruebas" / "clip_top.mp4"


@pytest.mark.skipif(not CLIP.exists(), reason="clip real de dron no disponible (backend/pruebas/clip_top.mp4)")
def test_real_drone_clip_is_calibrated_on_the_white_lines(monkeypatch):
    monkeypatch.setenv("VIEW", "top")
    monkeypatch.delenv("PITCH_CORNERS", raising=False)
    bg, scale, _, _ = topview.load_background(str(CLIP))
    corners = topview.make_geometry(bg, scale).corners / scale
    assert np.abs(corners - np.array([[473, 121], [3404, 121], [3404, 2002], [473, 2002]])).max() < 25
