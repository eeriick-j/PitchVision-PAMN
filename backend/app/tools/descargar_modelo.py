"""Descarga (una vez) el modelo preentrenado de detección y verifica su huella SHA-256.

    python -m app.tools.descargar_modelo
"""
from __future__ import annotations

from app.engines.base import EngineError
from app.engines.detectors import MODEL_NAME, ensure_model


def main() -> int:
    try:
        path = ensure_model()
    except EngineError as exc:
        print(f"ERROR: {exc}")
        return 1
    print(f"Modelo {MODEL_NAME} listo en {path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
