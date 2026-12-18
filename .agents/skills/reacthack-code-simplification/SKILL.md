---
name: reacthack-code-simplification
description: Simplifica código de ReactHack y retira prototipos, pantallas, recursos o adaptadores obsoletos al consolidar implementaciones Android.
---

# Simplificación y limpieza

1. Delimitá el comportamiento a conservar y revisá git status. Separá cambios ajenos y prototipos fuera del pedido.
2. Buscá símbolos con rg, incluidos imports con alias, factories, rutas, previews y pruebas. Revisá AndroidManifest.xml, metadatos XML de accesibilidad, recursos, acciones de notificación, PendingIntent y claves de DataStore. Un servicio puede tener consumidores sin llamadas directas en Kotlin.
3. Seguí cada entrada activa. Al quitar una previsualización, comprobá si observación y rendimiento siguen usando el procesador. Al consolidar adaptadores preservá la propiedad y el cierre de imágenes, los límites del dominio y las verificaciones previas al gesto.
4. Eliminá intermediarios sin responsabilidad propia y estado duplicado. Conservá las rutas de parada y liberación ante errores. Si tocás el bucle de procesamiento, compará asignaciones y tiempos con la misma configuración.

Repetí la búsqueda, inspeccioná el diff y ejecutá las [verificaciones pertinentes](../../../AGENTS.md). Informá qué retiraste, qué usos siguen activos y cuáles quedan por comprobar.
