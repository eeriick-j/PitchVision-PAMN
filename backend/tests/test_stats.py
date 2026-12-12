from app.engines.base import Frame, Tracks
from app.stats import GRID_COLS, GRID_ROWS, compute_result, player_metrics


def line(speed_ms, seconds=10, fps=5):
    return [(i / fps, 10 + speed_ms * i / fps, 30.0) for i in range(seconds * fps + 1)]


def test_constant_speed_distance_and_speed():
    m = player_metrics(line(4.0))  # 4 m/s durante 10 s
    assert abs(m["distance_m"] - 40) < 0.5
    assert abs(m["avg_speed_kmh"] - 14.4) < 0.3
    assert m["sprints"] == 0


def test_sprint_is_counted_once():
    m = player_metrics(line(8.0))  # 28.8 km/h sostenidos = 1 sprint
    assert m["sprints"] == 1
    assert m["max_speed_kmh"] >= 28


def test_identity_jump_is_ignored():
    pts = line(2.0, seconds=4)
    pts.insert(10, (pts[9][0] + 0.1, 100.0, 60.0))  # teletransporte de 90 m
    assert player_metrics(pts)["distance_m"] < 20


def test_possession_needs_ball():
    frames = [Frame(t=i * 0.2, players=[(1, 0, 10, 10), (2, 1, 80, 10)], ball=None) for i in range(5)]
    r = compute_result(Tracks(fps=5, frames=frames, engine="x"))
    assert r["teams"][0]["possession_pct"] is None


def test_possession_and_heatmap_shape():
    frames = [Frame(t=i * 0.2, players=[(1, 0, 10, 10), (2, 1, 80, 10)], ball=(11, 10)) for i in range(5)]
    r = compute_result(Tracks(fps=5, frames=frames, engine="x"))
    assert r["teams"][0]["possession_pct"] == 100.0
    hm = r["teams"][0]["heatmap"]
    assert len(hm) == GRID_ROWS and len(hm[0]) == GRID_COLS
    assert max(max(row) for row in hm) == 1.0


def test_empty_tracks_do_not_crash():
    r = compute_result(Tracks(fps=5, frames=[], engine="x"))
    assert r["players"] == [] and r["duration_s"] == 0.0
