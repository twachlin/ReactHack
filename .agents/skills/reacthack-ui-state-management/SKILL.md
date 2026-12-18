---
name: reacthack-ui-state-management
description: Modela StateFlow, UiState, eventos y valores derivados en pantallas Compose de ReactHack para inicio, calibración, ajustes y diagnóstico.
---

# Estado de pantalla

Combiná en el ViewModel los flujos de sesión y configuración con la edición local. Exponé un UiState por pantalla, conservá la mutabilidad privada y observá con `collectAsStateWithLifecycle()` en la Route.

| Dato | Fuente |
| --- | --- |
| Fase de sesión | Estado sellado del controlador, por ejemplo Idle, Initializing, Monitoring, Running, Stopping y Error con motivo |
| Accesibilidad, captura y calibración | Estado real de cada requisito. Derivá acciones disponibles y motivo de bloqueo |
| Región y umbrales en edición | Borrador del ViewModel separado de la configuración confirmada en DataStore |
| Selector abierto o desplazamiento | Estado local Compose |
| FPS, confianza y latencias | Resumen periódico del tracker, sin publicar cada frame |

Al guardar, validá dimensiones y rangos juntos. Conservá el borrador ante error y evitá que una carga tardía pise la edición. Al iniciar, enviá la intención al controlador para verificar las condiciones actuales. Mantené Detener accesible durante la inicialización y ejecución.

Separá contenido y callbacks de los servicios. Creá previews con datos ficticios para componentes y estados relevantes. Probá que perder la captura actualice juntos el estado, la acción disponible y la explicación. Verificá que abrir diagnóstico no inicie procesamiento adicional.
