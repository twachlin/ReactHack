# Guía de trabajo en ReactHack

ReactHack es una app Android nativa para experimentar con detección visual y gestos en entornos de prueba autorizados. El primer objetivo es detectar un único círculo turquesa en una cuadrícula propia de 3 × 3. La plantilla actual usa `:app`, `com.example.reacthack`, minSdk 26 y targetSdk 37. Los componentes que siguen son decisiones para el desarrollo incremental.

## Convenciones

- Comunicate en el idioma del usuario. Usá nombres en inglés e imports explícitos. Conservá cambios ajenos.
- Mantené un módulo y agrupá por funcionalidad dentro de cada capa. Usá Kotlin, MVVM, Compose y Material 3. Agregá dependencias estables y compatibles en `gradle/libs.versions.toml` al necesitarlas. Priorizá inyección por constructor y composición manual. Evaluá Hilt si el grafo lo justifica.
- Procesá todo localmente. Persistí solo configuración con DataStore. Nunca guardes, transmitas ni registres capturas, buffers o tokens de proyección. El MVP excluye backend, autenticación, root, visión por computadora de terceros y ML.
- Cada pantalla debe poder abrirse directamente. Incluí previews de cada componente Compose que lo permita, con datos ficticios y el tema del proyecto.

## Límites de ejecución

Observación y rendimiento funcionan sin gestos. Automatización exige activación explícita, captura vigente, accesibilidad habilitada manualmente, calibración válida y objetivo autorizado visible. Revalidá justo antes de despachar. Bloqueá ante dudas de visibilidad, diálogos del sistema, coordenadas fuera de región o resultados obsoletos. Un paquete en primer plano por sí solo no garantiza una ventana libre de obstrucciones.

Para el MVP priorizá pantalla completa vertical y parada inmediata desde la notificación del servicio. Ante revocación, pérdida de captura u orientación incompatible, invalidá la sesión y detené la automatización. Nunca la reactives por una restauración de estado.

## Skills del proyecto

| Tarea | Guía |
| --- | --- |
| Separar responsabilidades, modos y contratos | [reacthack-feature-architecture](.agents/skills/reacthack-feature-architecture/SKILL.md) |
| Modelar UiState, controles y previews | [reacthack-ui-state-management](.agents/skills/reacthack-ui-state-management/SKILL.md) |
| Gestionar reanudación, restauración y carreras | [reacthack-screen-lifecycle](.agents/skills/reacthack-screen-lifecycle/SKILL.md) |
| Integrar captura, servicios y gestos | [reacthack-android-integration](.agents/skills/reacthack-android-integration/SKILL.md) |
| Calibrar, detectar color y medir latencia | [reacthack-visual-detection](.agents/skills/reacthack-visual-detection/SKILL.md) |
| Simplificar o retirar código | [reacthack-code-simplification](.agents/skills/reacthack-code-simplification/SKILL.md) |
| Revisar cambios y regresiones | [reacthack-code-review](.agents/skills/reacthack-code-review/SKILL.md) |

## Entregas incrementales

Cada fase debe compilar y tener una comprobación observable. Empezá por la captura sobre la plantilla existente.

1. Confirmá la base Compose y agregá Coroutines y Lifecycle según el flujo activo.
2. Capturá con consentimiento y mostrá FPS. Verificá parada y revocación sin gestos.
3. Probá el detector con frames sintéticos y conectalo en observación.
4. Calibrá y persistí la cuadrícula. Verificá centros a distintas escalas.
5. Validá gestos explícitos en una pantalla propia de prueba con activaciones aleatorias y registro de toques.
6. Integrá el controlador y comprobá un toque por activación, con parada disponible.
7. Medí percentiles, CPU y memoria en dispositivos físicos antes de optimizar.
8. Refiná controles y documentación. Evaluá un overlay solo si aporta valor y queda fuera de las regiones.

## Verificación

Según el cambio, usá `./gradlew :app:testDebugUnitTest :app:assembleDebug` y `./gradlew :app:connectedDebugAndroidTest` con dispositivo de prueba. Distinguí simulaciones de mediciones reales. Revisá `git diff --check`, archivos nuevos y estado final. Para documentación y skills comprobá estructura y enlaces. Informá pruebas realizadas y límites pendientes.
