---
name: reacthack-code-review
description: Revisa ramas, diffs o implementaciones de ReactHack para detectar regresiones de arquitectura, captura, automatización, privacidad y rendimiento.
---

# Revisión de cambios

Inspeccioná git status -sb, rama e historial. Usá la base indicada o destino del PR y compará con `git diff <base>...HEAD`. Si falta la base, justificá la elegida con evidencia. En una plantilla sin commits revisá los archivos nuevos directamente. Incluí cambios locales y preparados según el pedido. Mantené la rama actual y limitate a hallazgos cuando se pida análisis.

Seguí el flujo modificado desde la entrada hasta el efecto observable. Contrastá con [las reglas del proyecto](../../../AGENTS.md) y elegí escenarios relevantes.

- ¿Puede un callback anterior reabrir una sesión detenida o disparar un gesto con geometría inválida?
- ¿Se cierran imágenes ante excepciones y descartes? ¿Se acumulan tareas, copias o recomposiciones por frame?
- ¿Se bloquean gestos con objetivo oculto, diálogo, modo pasivo, lectura ambigua o estímulo persistente?
- ¿Puede quedar una captura en disco, logs o telemetría? ¿Se confunde envío aceptado con toque recibido?
- ¿Qué prueba reproduce el defecto y qué parte exige un dispositivo?

Ordená por impacto. Para cada hallazgo indicá archivo y línea, condición, efecto y corrección concreta. Separá regresiones, problemas previos y riesgos condicionados. Si no hay defectos, decilo. Cerrá con comprobaciones ejecutadas y cobertura pendiente.
