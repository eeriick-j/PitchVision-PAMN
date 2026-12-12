"""API REST de análisis. Flujo: POST vídeo → job en segundo plano → GET estado/resultado."""
from __future__ import annotations

import json
import os
import shutil
import threading
import uuid
from pathlib import Path

from fastapi import BackgroundTasks, FastAPI, File, Form, HTTPException, UploadFile

from .engines import ENGINE_NAMES, get_engine
from .engines.base import EngineError
from .stats import compute_result

DATA_DIR = Path(os.environ.get("DATA_DIR", "data"))
MAX_UPLOAD_MB = int(os.environ.get("MAX_UPLOAD_MB", "500"))
ALLOWED_EXT = {".mp4", ".mov", ".mkv", ".avi", ".webm"}

app = FastAPI(title="Pitch Vision API", version="1.0")
_jobs: dict[str, dict] = {}
_lock = threading.Lock()


def _job_dir(job_id: str) -> Path:
    return DATA_DIR / job_id


def _update(job_id: str, **fields) -> None:
    with _lock:
        _jobs[job_id].update(fields)


def _run_job(job_id: str, video: Path, engine_name: str) -> None:
    _update(job_id, status="processing")
    try:
        tracks = get_engine(engine_name).run(str(video), lambda p: _update(job_id, progress=round(p, 3)))
        result = compute_result(tracks)
        (_job_dir(job_id) / "result.json").write_text(json.dumps(result), encoding="utf-8")
        _update(job_id, status="done", progress=1.0)
    except EngineError as exc:
        _update(job_id, status="failed", error=str(exc))
    except Exception as exc:  # noqa: BLE001 - el job nunca debe morir en silencio
        _update(job_id, status="failed", error=f"Error interno: {exc}")
    finally:
        video.unlink(missing_ok=True)  # no conservamos el vídeo del usuario tras procesarlo


@app.get("/api/health")
def health() -> dict:
    return {"status": "ok", "engines": list(ENGINE_NAMES)}


@app.post("/api/analyses", status_code=202)
async def create_analysis(background: BackgroundTasks, video: UploadFile = File(...),
                          engine: str = Form("demo")) -> dict:
    if engine not in ENGINE_NAMES:
        raise HTTPException(422, f"Motor no válido. Opciones: {', '.join(ENGINE_NAMES)}")
    ext = Path(video.filename or "").suffix.lower()
    if ext not in ALLOWED_EXT:
        raise HTTPException(415, f"Formato no admitido ({ext or 'sin extensión'}).")

    job_id = uuid.uuid4().hex[:12]
    _job_dir(job_id).mkdir(parents=True, exist_ok=True)
    path = _job_dir(job_id) / f"input{ext}"
    size = 0
    with path.open("wb") as out:
        while chunk := await video.read(1 << 20):
            size += len(chunk)
            if size > MAX_UPLOAD_MB * (1 << 20):
                out.close()
                shutil.rmtree(_job_dir(job_id), ignore_errors=True)
                raise HTTPException(413, f"El vídeo supera {MAX_UPLOAD_MB} MB.")
            out.write(chunk)
    if size == 0:
        shutil.rmtree(_job_dir(job_id), ignore_errors=True)
        raise HTTPException(400, "El archivo está vacío.")

    _jobs[job_id] = {"id": job_id, "status": "queued", "progress": 0.0, "engine": engine, "error": None}
    background.add_task(_run_job, job_id, path, engine)
    return {"id": job_id, "status": "queued"}


@app.get("/api/analyses/{job_id}")
def get_analysis(job_id: str) -> dict:
    job = _jobs.get(job_id)
    result_file = _job_dir(job_id) / "result.json"
    if job is None:
        if result_file.exists():  # el servidor se reinició pero el resultado persiste
            job = {"id": job_id, "status": "done", "progress": 1.0, "error": None}
        else:
            raise HTTPException(404, "Análisis no encontrado.")
    body = dict(job)
    if body["status"] == "done" and result_file.exists():
        body["result"] = json.loads(result_file.read_text(encoding="utf-8"))
    return body
