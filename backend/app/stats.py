"""Estadísticas a partir de posiciones (funciones puras, sin I/O → fáciles de testear)."""
from __future__ import annotations

import math
from collections import defaultdict

from .engines.base import PITCH_LENGTH, PITCH_WIDTH, Tracks

CELL_M = 5.0
GRID_COLS = int(math.ceil(PITCH_LENGTH / CELL_M))  # 21
GRID_ROWS = int(math.ceil(PITCH_WIDTH / CELL_M))  # 14
MAX_HUMAN_SPEED = 12.0  # m/s; por encima es ruido de detección, no una carrera
SPRINT_KMH = 25.0
POSSESSION_RADIUS_M = 3.0
MINIMAP_FPS = 5.0
TEAM_NAMES = {0: "Equipo A", 1: "Equipo B"}


def empty_grid() -> list[list[float]]:
    return [[0.0] * GRID_COLS for _ in range(GRID_ROWS)]


def add_to_grid(grid: list[list[float]], x: float, y: float) -> None:
    c = min(GRID_COLS - 1, max(0, int(x // CELL_M)))
    r = min(GRID_ROWS - 1, max(0, int(y // CELL_M)))
    grid[r][c] += 1.0


def normalize(grid: list[list[float]]) -> list[list[float]]:
    peak = max((v for row in grid for v in row), default=0.0)
    if peak == 0:
        return grid
    return [[round(v / peak, 3) for v in row] for row in grid]


def _smooth(points: list[tuple[float, float, float]]) -> list[tuple[float, float, float]]:
    """Media móvil de 3 muestras para reducir el temblor de las detecciones."""
    if len(points) < 3:
        return points
    out = [points[0]]
    for i in range(1, len(points) - 1):
        out.append((points[i][0],
                    sum(p[1] for p in points[i - 1:i + 2]) / 3,
                    sum(p[2] for p in points[i - 1:i + 2]) / 3))
    out.append(points[-1])
    return out


def player_metrics(points: list[tuple[float, float, float]]) -> dict:
    """points = [(t, x, y)] ordenados. Devuelve distancia, velocidades y sprints."""
    pts = _smooth(points)
    dist = 0.0
    top = 0.0
    sprints = 0
    in_sprint = False
    moving_time = 0.0
    for (t0, x0, y0), (t1, x1, y1) in zip(pts, pts[1:]):
        dt = t1 - t0
        if dt <= 0:
            continue
        step = math.hypot(x1 - x0, y1 - y0)
        speed = step / dt
        if speed > MAX_HUMAN_SPEED:  # salto de identidad o detección errónea
            in_sprint = False
            continue
        dist += step
        moving_time += dt
        top = max(top, speed)
        fast = speed * 3.6 >= SPRINT_KMH
        if fast and not in_sprint:
            sprints += 1
        in_sprint = fast
    avg = dist / moving_time if moving_time > 0 else 0.0
    return {
        "distance_m": round(dist, 1),
        "avg_speed_kmh": round(avg * 3.6, 1),
        "max_speed_kmh": round(top * 3.6, 1),
        "sprints": sprints,
        "seconds": round(pts[-1][0] - pts[0][0], 1) if pts else 0.0,
    }


def _possession(tracks: Tracks) -> dict[int, float] | None:
    """% de muestras con balón en las que el jugador más cercano (≤3 m) es de cada equipo."""
    counts = {0: 0, 1: 0}
    for f in tracks.frames:
        if f.ball is None or not f.players:
            continue
        pid, team, x, y = min(f.players, key=lambda p: math.hypot(p[2] - f.ball[0], p[3] - f.ball[1]))
        if math.hypot(x - f.ball[0], y - f.ball[1]) <= POSSESSION_RADIUS_M:
            counts[team] += 1
    total = counts[0] + counts[1]
    if total == 0:
        return None
    return {k: round(100 * v / total, 1) for k, v in counts.items()}


def compute_result(tracks: Tracks) -> dict:
    """Construye el JSON que consume la app (ver backend/README.md)."""
    series: dict[int, list[tuple[float, float, float]]] = defaultdict(list)
    team_of: dict[int, int] = {}
    player_grids: dict[int, list[list[float]]] = defaultdict(empty_grid)
    team_grids = {0: empty_grid(), 1: empty_grid()}
    spread: dict[int, list[tuple[float, float]]] = {0: [], 1: []}

    for f in tracks.frames:
        by_team: dict[int, list[tuple[float, float]]] = {0: [], 1: []}
        for pid, team, x, y in f.players:
            series[pid].append((f.t, x, y))
            team_of[pid] = team
            add_to_grid(player_grids[pid], x, y)
            add_to_grid(team_grids[team], x, y)
            by_team[team].append((x, y))
        for team, pos in by_team.items():
            if len(pos) >= 2:  # anchura/longitud del bloque como medida de compacidad
                xs, ys = [p[0] for p in pos], [p[1] for p in pos]
                spread[team].append((max(ys) - min(ys), max(xs) - min(xs)))

    players = []
    for pid, pts in sorted(series.items()):
        m = player_metrics(pts)
        m.update(id=pid, team=team_of[pid], heatmap=normalize(player_grids[pid]))
        players.append(m)

    possession = _possession(tracks)
    teams = []
    for tid in (0, 1):
        own = [p for p in players if p["team"] == tid]
        sp = spread[tid]
        teams.append({
            "id": tid,
            "name": TEAM_NAMES[tid],
            "players": len(own),
            "distance_m": round(sum(p["distance_m"] for p in own), 1),
            "possession_pct": possession[tid] if possession else None,
            "avg_width_m": round(sum(s[0] for s in sp) / len(sp), 1) if sp else None,
            "avg_length_m": round(sum(s[1] for s in sp) / len(sp), 1) if sp else None,
            "heatmap": normalize(team_grids[tid]),
        })

    # Para el minimapa se remuestrea a MINIMAP_FPS para acotar el tamaño del JSON.
    stride = max(1, round(tracks.fps / MINIMAP_FPS))
    frames = [
        {"t": round(f.t, 2),
         "p": [[pid, team, round(x, 1), round(y, 1)] for pid, team, x, y in f.players],
         "b": [round(f.ball[0], 1), round(f.ball[1], 1)] if f.ball else None}
        for f in tracks.frames[::stride]
    ]
    duration = tracks.frames[-1].t if tracks.frames else 0.0
    return {
        "version": 1,
        "engine": tracks.engine,
        "simulated": tracks.simulated,
        "pitch": {"length": PITCH_LENGTH, "width": PITCH_WIDTH},
        "duration_s": round(duration, 1),
        "minimap_fps": min(tracks.fps, MINIMAP_FPS),
        "teams": teams,
        "players": players,
        "frames": frames,
    }
