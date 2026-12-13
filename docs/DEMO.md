# Guía de demostración y pruebas

## Preparación (una vez)

1. Arranca el backend (ver `README.md`; en Windows, `backend/iniciar_backend.bat`): `uvicorn app.main:app --host 0.0.0.0 --port 8000`.
2. Abre la app en un emulador (Android 7.0+). Con el emulador encendido, ejecuta `adb reverse tcp:8000 tcp:8000`
   (hay que repetirlo si se reinicia el emulador); la dirección por defecto `http://localhost:8000` funciona entonces sin
   tocar nada. En un móvil físico, usa la IP del PC en **Ajustes → Probar conexión**. Si la prueba falla, el mensaje
   incluye el motivo (`HTTP 404`, error de conexión…).
3. Para analizar un vídeo real, copia un `.mp4` de cámara fija al dispositivo (arrastrándolo al emulador).
   Para ver la app sin vídeo ni servidor, usa **Ver un ejemplo** (resultado incluido en la app; lleva la insignia «Datos simulados»).

## Recorrido representativo (≈ 4 min)

1. **Registro** con un correo y contraseña (≥ 8 caracteres con letras y números). Cierra y reabre: la sesión persiste.
2. **Historial vacío** → «Nuevo análisis».
3. En **Nuevo análisis** pulsa **¿No tienes un vídeo? Ver un ejemplo**. Se abre al instante un resultado completo (sin servidor).
4. **Minimapa**: reproduce, pausa y arrastra el deslizador.
5. **Equipos**: barras de distancia y posesión. **Calor**: mapa de calor de cada equipo (alterna entre equipos; no hay vista por jugador).
6. Vuelve al historial y **activa el modo avión**: el análisis sigue abriéndose (datos locales).

## Recorrido con vídeo real

0. La primera vez, `backend/iniciar_backend.bat` descarga el modelo preentrenado de detección (36 MB, necesita internet).
1. Elige un clip de **dron cenital quieto con el campo entero visible** y todas sus líneas blancas (10–60 s bastan).
   En 4K cada jugador mide ~25 px de lado; por debajo de ~9 px el motor se niega a analizar. Clip de pruebas usado:
   TeamTrack `soccer_top` (Universidad de Tsukuba), guardado en `backend/pruebas/` (fuera de git).
2. Comprueba la calibración antes de subirlo: `cd backend && python -m app.tools.calibrar mi_partido.mp4`
   y abre `calibracion.jpg`. A la izquierda el rectángulo debe caer sobre las líneas del campo y a la derecha verse con las líneas rectas.
   Si no, define `PITCH_CORNERS` con las esquinas (véase `backend/README.md`) y reinicia el servidor.
3. En la app: **Nuevo análisis** → elige el vídeo → **Analizar**. El progreso real
   avanza mientras el servidor procesa (en CPU ~6 s por muestra en 4K: con `SAMPLE_FPS=2`, un clip de 20 s tarda unos 4 minutos; prueba con 10–20 s); el resultado **no** lleva la insignia «Datos simulados».
4. Revisa el minimapa contra el vídeo original: los puntos deben seguir a los jugadores y los dos colores
   corresponderse con las dos camisetas. La posesión aparece como «—»: en vista cenital no se detecta el balón.

## Casos de error para la defensa

| Situación | Cómo provocarla | Resultado esperado |
| --- | --- | --- |
| Servidor caído | Parar `uvicorn` y pulsar «Analizar» | Mensaje «No se pudo conectar…»; la app no se cierra |
| Formato no válido | Elegir un fichero que no sea vídeo admitido | Mensaje de formato no admitido |
| Dirección mal escrita | Ajustes: `10.0.2.2` sin `http://` | Aviso de dirección inválida |
| Probar conexión con el servidor parado | Ajustes → «Probar conexión» con `uvicorn` apagado | «El servidor no responde.» seguido del motivo (error de conexión, `HTTP 404`…); la app no se cierra |
| Probar conexión con el servidor en marcha | Ajustes → «Probar conexión» con `http://localhost:8000` y `adb reverse` activo | «Conexión correcta.» |
| App cerrada durante el análisis | Cerrar la app del todo mientras procesa | Al reabrir, el análisis se reanuda |
| Cámara en movimiento / sin campo | Subir un vídeo de retransmisión con zoom y giros de cámara | Análisis «Fallido»: «la cámara parece moverse…» o «no se pudo detectar el campo» |

## Pruebas automatizadas

```bash
./gradlew :app:testDebugUnitTest
cd backend && python -m pytest
```

Anota los resultados y los dispositivos usados en el apartado 7 de la memoria.
