"""Descarga (una vez) los modelos preentrenados de detección y verifica su huella SHA-256.

    python -m app.tools.descargar_modelo            # el de la vista activa (VIEW; por defecto, dron cenital)
    python -m app.tools.descargar_modelo --todos    # ambos
"""
from __future__ import annotations

import sys

from app.engines.aerial import AERIAL_NAME, ensure_aerial_model
from app.engines.base import EngineError
from app.engines.detectors import MODEL_NAME, ensure_model
from app.engines.topview import view


def main(argv: list[str]) -> int:
    try:
        wanted = []
        if "--todos" in argv or view() == "top":
            wanted.append((AERIAL_NAME, ensure_aerial_model))
        if "--todos" in argv or view() == "side":
            wanted.append((MODEL_NAME, ensure_model))
        for name, ensure in wanted:
            print(f"Modelo {name} listo en {ensure()}")
    except EngineError as exc:
        print(f"ERROR: {exc}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
