# Guía de demostración y pruebas

## Preparación (una vez)

1. Arranca el backend (ver `README.md`; en Windows, `backend/iniciar_backend.bat`): `uvicorn app.main:app --host 0.0.0.0 --port 8000`.
2. Abre la app en un emulador (Android 7.0+). La dirección por defecto `http://10.0.2.2:8000` funciona sin tocar nada;
   en un móvil físico, usa la IP del PC en **Ajustes → Probar conexión**.
3. Copia cualquier vídeo `.mp4` al dispositivo (arrastrándolo al emulador). En modo demo el contenido no importa:
   los datos son simulados y la app lo indica con la insignia «Datos simulados».

## Recorrido representativo (≈ 4 min)

1. **Registro** con un correo y contraseña (≥ 8 caracteres con letras y números). Cierra y reabre: la sesión persiste.
2. **Historial vacío** → «Nuevo análisis».
3. Elige el vídeo, deja el modo **Demo**, pulsa **Analizar**. Aparece la pantalla de resultado con el progreso.
4. **Minimapa**: reproduce, pausa y arrastra el deslizador.
5. **Equipos**: barras de distancia y posesión. **Jugadores**: ordena por velocidad y pulsa uno para ver su mapa de calor.
   **Calor**: alterna entre equipos.
6. Vuelve al historial y **activa el modo avión**: el análisis sigue abriéndose (datos locales).

## Recorrido con vídeo real (modo «Cámara fija»)

0. La primera vez, `backend/iniciar_backend.bat` descarga el modelo preentrenado de detección (36 MB, necesita internet).
1. Elige un clip de **cámara fija con el campo entero visible** (dron estático, cenital o grada; 10–60 s bastan).
   Los jugadores deben medir al menos ~25–30 px de alto en el vídeo (4K o plano más cercano mejor que 1080p con el campo entero).
2. Comprueba la calibración antes de subirlo: `cd backend && python -m app.tools.calibrar mi_partido.mp4`
   y abre `calibracion.jpg`. A la derecha el campo debe verse como un rectángulo con las líneas rectas.
   Si no, define `PITCH_CORNERS` con las esquinas (véase `backend/README.md`) y reinicia el servidor.
3. En la app: **Nuevo análisis** → el modo **Cámara fija** ya viene seleccionado → **Analizar**. El progreso real
   avanza mientras el servidor procesa (en CPU puede tardar varios minutos; prueba con un clip de 10–20 s); el resultado **no** lleva la insignia «Datos simulados».
4. Revisa el minimapa contra el vídeo original: los puntos deben seguir a los jugadores y los dos colores
   corresponderse con las dos camisetas. La posesión aparece como «—» porque este modo no detecta el balón.

## Casos de error para la defensa

| Situación | Cómo provocarla | Resultado esperado |
| --- | --- | --- |
| Servidor caído | Parar `uvicorn` y pulsar «Analizar» | Mensaje «No se pudo conectar…»; la app no se cierra |
| Formato no válido | Elegir un fichero que no sea vídeo admitido | Mensaje de formato no admitido |
| Dirección mal escrita | Ajustes: `10.0.2.2` sin `http://` | Aviso de dirección inválida |
| App cerrada durante el análisis | Cerrar la app del todo mientras procesa | Al reabrir, el análisis se reanuda |
| Motor sin instalar | Modo «Retransmisión» sin `sn-gamestate` | Análisis «Fallido» con motivo explicado |
| Cámara en movimiento / sin campo | Subir en «Cámara fija» un vídeo de retransmisión con zoom y giros | Análisis «Fallido»: «la cámara parece moverse…» o «no se pudo detectar el campo» |

## Pruebas automatizadas

```bash
./gradlew :app:testDebugUnitTest
cd backend && python -m pytest
```

Anota los resultados y los dispositivos usados en el apartado 7 de la memoria.
