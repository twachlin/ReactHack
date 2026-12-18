---
name: reacthack-visual-detection
description: Implementa y evalúa calibración, muestreo de píxeles, detección RGB o HSV y métricas de latencia de ReactHack con frames sintéticos y una cuadrícula de prueba.
---

# Detección visual y rendimiento

## Separá los espacios de coordenadas

Persistí centros y tamaños normalizados respecto de un rectángulo identificado. Para cada eje usá origen + fracción × extensión del contenido útil. Calculá por separado el área de muestreo en el frame y el centro táctil en pantalla. Contemplá escala, barras, recorte y desplazamientos sin aplicar dos veces los insets.

Precalculá regiones al cambiar filas, columnas, separación, centros, tamaño o geometría. Rechazá dimensiones vacías y centros fuera del área. Usá límites superiores exclusivos. Ejemplo sin desplazamiento para un centro (0.5, 0.5) en captura de 540 × 1200 y pantalla de 1080 × 2400, muestreá (270, 600) y esperá un toque en (540, 1200).

## Evaluá ColorDetectionStrategy

- Leé solo las regiones de interés. Verificá formato, orden de canales y límites. Para un plano intercalado calculá base + y × rowStride + x × pixelStride en bytes. Evitá bitmaps completos, objetos por píxel y colas de frames.
- Calculá confianza como coincidencias sobre muestras válidas. Marcá lecturas incompletas como inciertas. Compará RGB y HSV sobre los mismos casos, con tolerancia, saturación y brillo configurables. En HSV considerá la distancia circular de tono.
- Exigí un único candidato que alcance el umbral. Dos candidatos, incluso con puntajes distintos, son ambiguos. Confirmá inactividad con evidencia de fondo inactivo. Una lectura perdida no rearma la automatización.
- Probá los nueve centros sobre gris, turquesa al límite del umbral, ruido, dos activos, padding por fila, recortes y cambios de escala. Compará falsos positivos, omisiones y tiempo antes de elegir estrategia.

## Medí cada tramo

Usá un reloj monotónico inyectable respaldado por SystemClock.elapsedRealtimeNanos(). Marcá recepción, inicio, detección, fin del procesamiento, solicitud y callback. Separá procesamiento, recepción a solicitud y solicitud a confirmación. Medí activación a recepción táctil en la cuadrícula propia con el mismo reloj e ID de ronda. Documentá si la marca de activación corresponde al cambio de estado o a presentación visible.

Informá dispositivo, resolución, frecuencia, tamaño de muestra, FPS recibidos y procesados, descartes observables, región, confianza, solicitudes y desenlaces. Calculá media, extremos y P50/P95/P99 por tramo. Separá estimaciones de pérdidas de conteos medidos. Limitá la actualización visual y compará sin preview continua. Menos de 5 ms por frame es una meta experimental.
