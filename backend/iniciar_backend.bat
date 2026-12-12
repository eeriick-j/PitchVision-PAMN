@echo off
REM Arranca el backend de Pitch Vision. Doble clic para ejecutar.
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" (
    echo Creando entorno virtual...
    python -m venv .venv || (echo No se encontro Python 3.10+ en el PATH. & pause & exit /b 1)
)

echo Comprobando dependencias (la primera vez puede tardar)...
".venv\Scripts\python.exe" -m pip install -q -r requirements.txt || (echo Error instalando dependencias. & pause & exit /b 1)

echo Comprobando el modelo de deteccion (la primera vez descarga ~36 MB)...
".venv\Scripts\python.exe" -m app.tools.descargar_modelo || echo AVISO: sin el modelo no funcionara el modo Camara fija. Reconecta y vuelve a abrir este archivo.

echo.
echo Servidor en http://localhost:8000  (desde el emulador: http://10.0.2.2:8000)
echo Desde un movil fisico usa la IP de este PC (ipconfig) y permite el puerto 8000 en el firewall.
echo Pulsa Ctrl+C para parar.
echo.
".venv\Scripts\python.exe" -m uvicorn app.main:app --host 0.0.0.0 --port 8000
pause
