import numpy as np
import pytest

from app.engines import detectors
from app.engines.base import EngineError


def test_output_grid_matches_yolox_640():
    grid, stride = detectors._grid(640)
    assert grid.shape == (8400, 2) and stride.shape == (8400, 1)
    assert set(np.unique(stride)) == {8, 16, 32}


def test_missing_custom_model_is_a_clear_error(monkeypatch, tmp_path):
    monkeypatch.setenv("YOLOX_MODEL", str(tmp_path / "no_existe.onnx"))
    with pytest.raises(EngineError, match="YOLOX_MODEL"):
        detectors.ensure_model()


def test_download_failure_explains_how_to_fix_it(monkeypatch, tmp_path):
    monkeypatch.delenv("YOLOX_MODEL", raising=False)
    monkeypatch.setenv("PV_MODELS_DIR", str(tmp_path))

    def boom(url, dest):
        raise OSError("sin red")
    monkeypatch.setattr(detectors.urllib.request, "urlretrieve", boom)
    with pytest.raises(EngineError, match="descargar_modelo"):
        detectors.ensure_model()
    assert not list(tmp_path.iterdir())  # no deja restos a medias


def test_corrupt_download_is_rejected(monkeypatch, tmp_path):
    monkeypatch.delenv("YOLOX_MODEL", raising=False)
    monkeypatch.setenv("PV_MODELS_DIR", str(tmp_path))
    monkeypatch.setattr(detectors.urllib.request, "urlretrieve", lambda url, dest: open(dest, "wb").write(b"basura"))
    with pytest.raises(EngineError, match="SHA-256"):
        detectors.ensure_model()
    assert not list(tmp_path.iterdir())


@pytest.mark.skipif(not detectors.model_path().exists(), reason="modelo no descargado (python -m app.tools.descargar_modelo)")
def test_real_model_runs_and_finds_nobody_on_an_empty_pitch():
    det = detectors.YoloxDetector()
    frame = np.full((1080, 1920, 3), (60, 140, 70), np.uint8)
    out = det.detect(frame)
    assert out.people == []


def test_auto_zoom_enlarges_small_players_and_shrinks_big_ones():
    from app.engines.calibration import PitchGeometry
    from app.engines.topview import auto_zoom
    from .synth_video import CORNERS_PX
    assert auto_zoom(PitchGeometry(CORNERS_PX)) > 2          # plano ancho: jugadores de ~13 px
    assert auto_zoom(PitchGeometry(CORNERS_PX * 8)) < 1      # plano muy cercano: jugadores de >100 px


def test_players_too_small_are_rejected_with_advice(tmp_path, monkeypatch):
    from app.engines.topview import TopViewEngine
    from .synth_video import make_match_video
    video = tmp_path / "lejos.mp4"
    make_match_video(video, seconds=4)
    monkeypatch.setenv("PITCH_CORNERS", "100,100,205,100,205,168,100,168")  # campo de 105x68 px: 1 px por metro
    with pytest.raises(EngineError, match="demasiado pequeños"):
        TopViewEngine().run(str(video), lambda p: None)
