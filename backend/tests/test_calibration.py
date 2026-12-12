import cv2
import numpy as np
import pytest

from app.engines.base import EngineError
from app.engines.calibration import (PitchGeometry, detect_pitch_corners, order_corners,
                                     orient_long_side, parse_corners)
from .synth_video import CORNERS_PX, _background, _h


def test_order_corners_is_independent_of_input_order():
    shuffled = CORNERS_PX[[2, 0, 3, 1]]
    assert np.allclose(order_corners(shuffled), CORNERS_PX)


def test_parse_corners_validates_input():
    assert parse_corners("1,1, 9,1, 9,9, 1,9").shape == (4, 2)
    with pytest.raises(EngineError):
        parse_corners("1,2,3")
    with pytest.raises(EngineError):
        parse_corners("a,b,c,d,e,f,g,h")


def test_long_side_becomes_the_x_axis():
    tall = np.array([[0, 0], [100, 0], [100, 300], [0, 300]], dtype=np.float32)  # campo girado 90°
    geo = PitchGeometry(tall)
    # el lado vertical (300 px) es el largo: de arriba abajo, x recorre 0 → 105 m
    xs = [geo.to_pitch(*c)[0] for c in tall]
    assert max(xs) == pytest.approx(105, abs=0.1) and min(xs) == pytest.approx(0, abs=0.1)
    x, y = geo.to_pitch(0, 300)
    assert (x, y) == pytest.approx((105, 68), abs=0.1)
    assert np.allclose(orient_long_side(CORNERS_PX), CORNERS_PX)


def test_homography_round_trip_and_scale():
    geo = PitchGeometry(CORNERS_PX)
    assert geo.to_pitch(*geo.to_pixel(52.5, 34.0)) == pytest.approx((52.5, 34.0), abs=1e-3)
    far, near = geo.pixels_per_meter(*geo.to_pixel(52.5, 1)), geo.pixels_per_meter(*geo.to_pixel(52.5, 67))
    assert near > far  # en perspectiva, lo cercano mide más píxeles por metro


def test_detects_pitch_corners_on_a_clean_background():
    corners = detect_pitch_corners(_background(_h()))
    assert np.abs(corners - CORNERS_PX).max() < 12  # px


def test_no_pitch_is_a_clear_error():
    with pytest.raises(EngineError, match="PITCH_CORNERS"):
        detect_pitch_corners(np.full((540, 960, 3), 90, np.uint8))


def test_calibration_tool_writes_a_check_image(tmp_path, capsys):
    from app.tools.calibrar import main
    from .synth_video import make_match_video
    video, out = tmp_path / "v.mp4", tmp_path / "c.jpg"
    make_match_video(video, seconds=4)
    assert main(["calibrar", str(video), str(out)]) == 0
    assert out.stat().st_size > 1000 and "PITCH_CORNERS=" in capsys.readouterr().out
    assert main(["calibrar", str(tmp_path / "no_existe.mp4"), str(out)]) == 1
