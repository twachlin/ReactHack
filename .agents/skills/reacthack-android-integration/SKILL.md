---
name: reacthack-android-integration
description: Integra MediaProjection, VirtualDisplay, ImageReader, servicios en primer plano y AccessibilityService en ReactHack. Usar al cambiar permisos, captura, envío de gestos o liberación de recursos.
---

# Contratos con Android

Contrastá el SDK del módulo, el manifiesto y la versión del dispositivo con la [guía de MediaProjection](https://developer.android.com/media/grow/media-projection). Mapeá errores de plataforma a resultados del dominio y probá los consumidores con adaptadores falsos.

## Captura

1. Declarar FOREGROUND_SERVICE, FOREGROUND_SERVICE_MEDIA_PROJECTION y el servicio de tipo mediaProjection. Solicitá consentimiento por sesión desde la Activity. Ante rechazo volvé al estado inactivo.
2. Con autorización, iniciá el servicio y promovelo a primer plano con notificación y acción de parada antes de obtener la proyección. Registrá MediaProjection.Callback antes de crear el display. Para Android 14+ con el target actual usá una sola vez el resultado y una sola creación de VirtualDisplay por proyección.
3. Validá que la superficie corresponda al alcance calibrado. Si cambia la geometría, suspendé gestos. Para cambios soportados redimensioná el display y reemplazá la superficie. Si no podés verificar la correspondencia con la pantalla, bloqueá la automatización.
4. Procesá [ImageReader](https://developer.android.com/reference/android/media/ImageReader) fuera del hilo principal con consumo serial y acquireLatestImage(). Dejá margen de dos imágenes libres para descartar antiguas. Admití null y cerrá cada Image en finally o use. La vista de píxeles vence al cerrar la imagen.
5. En parada, fallo parcial u onStop invalidá la sesión, desconectá listeners, terminá lecturas en curso y liberá display, superficies propias y lector. Desregistrá callbacks, detené la proyección si sigue activa y finalizá el servicio.

## Gestos

Verificá [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService), el permiso de enlace BIND_ACCESSIBILITY_SERVICE y canPerformGestures en los metadatos XML. Respetá la habilitación manual. Aplicá [los límites de ejecución](../../../AGENTS.md) en el punto de envío.

Construí GestureDescription con duración válida configurable. Un false de dispatchGesture indica rechazo inmediato. Con true esperá onCompleted u onCancelled y resolvé una sola vez. Diferenciá desconexión o pérdida de confirmación de un toque recibido por el objetivo. Evitá solapar gestos. Probá rechazo, cancelación, desconexión y parada durante un envío en el entorno propio.
