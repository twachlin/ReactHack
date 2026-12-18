---
name: reacthack-feature-architecture
description: Diseña funcionalidades Android de ReactHack y separa contratos entre captura, detección, automatización y pantallas al agregar o refactorizar un flujo.
---

# Arquitectura por funcionalidad

Seguí la entrada real desde la Activity, la notificación o el servicio. Identificá el modo y quién debe seguir activo al salir de la UI. Consultá [las fases](../../../AGENTS.md) antes de incorporar dependencias.

| Paquete | Responsabilidad |
| --- | --- |
| `data/capture` | ScreenCaptureManager adapta imágenes Android y presta una vista de píxeles durante el procesamiento |
| `data/interaction`, `data/configuration` | Implementaciones de gestos y persistencia local |
| `domain/model`, `domain/repository` | Geometría, configuración y contratos independientes de Android |
| `domain/detection` | FrameProcessor aplica DetectionStrategy sobre regiones precalculadas |
| `domain/automation`, `domain/metrics` | AutomationController decide acciones mediante GestureDispatcher y PerformanceTracker agrega mediciones |
| `presentation/home`, `presentation/calibration`, `presentation/settings`, `presentation/diagnostics` | Route observa y navega, Screen renderiza, ViewModel transforma acciones y estado |
| `di` | Composición de dependencias con alcance de aplicación o sesión |

Creá paquetes cuando haya consumidores. Extraé a `presentation/components` piezas compartidas sin reglas de autorización. Mantené Image, servicios y Context fuera del dominio.

## Contratos de decisión

- Distinguí detección única, inactividad confirmada y lectura incierta. Un nullable que mezcla ambigüedad con inactividad puede rearmar un toque duplicado. El positivo identifica región, centro con espacio de coordenadas explícito, confianza y tiempo monotónico.
- Serializá espera → detección → gesto pendiente → espera de desactivación. Reservá el intento antes del envío. Rearmá solo con inactividad confirmada y sin gesto pendiente. Ante rechazo o cancelación informá el resultado y evitá reintentos automáticos sobre el mismo estímulo.
- Probá con dispatcher falso y reloj controlado. La secuencia A, A, ambiguo, A, inactivo, A debe generar dos solicitudes si el primer gesto ya terminó antes de la inactividad. En los modos pasivos debe generar cero.
