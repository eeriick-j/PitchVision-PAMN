from app.engines.tracking import Tracker

C = (0.0, 0.0, 0.0)


def run(tracker, paths, dt=0.2, steps=30):
    for k in range(steps):
        t = k * dt
        dets = [(p(t)[0], p(t)[1], C) for p in paths if p(t) is not None]
        tracker.update(t, dets)


def test_keeps_identity_for_parallel_runners():
    tr = Tracker()
    run(tr, [lambda t: (10 + 5 * t, 20), lambda t: (10 + 5 * t, 30)])
    tracks = tr.tracks()
    assert len(tracks) == 2 and all(len(t.obs) == 30 for t in tracks)


def test_bridges_a_short_occlusion():
    tr = Tracker()
    # el jugador desaparece 0,6 s (3 muestras) mientras corre a 5 m/s y reaparece donde toca
    run(tr, [lambda t: None if 2.0 <= t < 2.6 else (10 + 5 * t, 20)])
    assert len(tr.tracks()) == 1


def test_new_id_after_long_gap():
    tr = Tracker(max_gap_s=1.0)
    run(tr, [lambda t: None if 2.0 <= t < 4.0 else (10 + 0.1 * t, 20)], steps=40)
    assert len(tr.tracks()) == 2


def test_spurious_detections_are_discarded():
    tr = Tracker(min_hits=3)
    tr.update(0.0, [(50.0, 30.0, C)])  # falso positivo de un solo fotograma
    run(tr, [lambda t: (10, 10)], steps=10)
    assert len(tr.tracks()) == 1


def test_min_duration_filter():
    tr = Tracker()
    run(tr, [lambda t: (10, 10)], steps=10)  # 1,8 s
    assert tr.tracks(min_duration_s=3.0) == []
