# Planificación propuesta (hitos e issues)

El enunciado pide issues, hitos o tablero, ramas y *pull requests*. Esta es una propuesta alineada con el trabajo
ya realizado; adáptala al reparto real del equipo y enlázala en la memoria (apartado 8).

## Hitos

1. **Análisis y diseño** — requisitos, arquitectura, contrato JSON.
2. **Implementación** — backend, datos, pantallas.
3. **Pruebas** — tests unitarios y casos manuales A1–A10.
4. **Entrega** — memoria, README, APK de demostración y etiqueta `v1.0.0`.

## Issues sugeridas

| Hito | Issue |
| --- | --- |
| Análisis y diseño | Definir requisitos funcionales y no funcionales |
| Análisis y diseño | Diseñar arquitectura y contrato JSON del resultado |
| Implementación | Backend: API de análisis y motor demo |
| Implementación | Backend: estadísticas (distancia, velocidad, sprints, posesión, calor) |
| Implementación | Backend: adaptadores SoccerNet (gamestate) y cenital (topview) |
| Implementación | App: Room v2, repositorio y sondeo en segundo plano |
| Implementación | App: pantallas de historial y nuevo análisis |
| Implementación | App: pantalla de resultado (minimapa, equipos, jugadores, calor) |
| Implementación | App: ajustes del servidor |
| Pruebas | Validar motores reales con GPU en un clip de SoccerNet-GSR |
| Pruebas | Ejecutar los casos manuales A1–A10 y registrar evidencias |
| Entrega | Memoria en PDF, capturas y release `v1.0.0` |

## Crear hitos e issues con `gh`

```bash
gh auth login
R=eeriick-j/PitchVision-PAMN
for m in "Análisis y diseño" "Implementación" "Pruebas" "Entrega"; do
  gh api repos/$R/milestones -f title="$m" >/dev/null
done
gh issue create -R $R -t "Backend: API de análisis y motor demo" -m "Implementación"
gh issue create -R $R -t "App: pantalla de resultado" -m "Implementación"
# ...una línea por cada issue de la tabla
```

## Ramas y pull requests

Para las tareas que queden, trabajad con ramas `feature/<tarea>` y `fix/<tarea>`, abrid un PR que cierre la
issue (`Closes #N`), pedid revisión a un compañero y fusionad a `main`. Al terminar:

```bash
git tag -a v1.0.0 -m "Entrega PAMN"
git push origin main --tags
```
