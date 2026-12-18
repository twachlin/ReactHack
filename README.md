# ReactHack

Aplicación Android nativa para ensayar detección de color y gestos en una cuadrícula de prueba autorizada. Funciona en vertical y con captura de pantalla completa. Requiere Android 8.0 o posterior y un dispositivo que permita proyección de pantalla.

## Primera prueba

1. Abrí **Calibrar** y guardá la cuadrícula predeterminada de 3 × 3. El centro seleccionado se puede desplazar con X e Y. Cada cuadrado blanco representa el área que se analiza.
2. En **Inicio**, seleccioná **Observar** e iniciá la captura. Autorizá la sesión de pantalla completa en Android. Evitá abrir información privada durante la captura.
3. Abrí el **Laboratorio**. Un círculo turquesa se activa en un momento aleatorio y permanece activo hasta recibir un toque o agotar tres segundos. Compará el número detectado con la posición, contando desde 1 por filas. Tocá el círculo para medir la respuesta manual.
4. Detené la sesión antes de cambiar ajustes. **Rendimiento** permite comparar distintas escalas, límites de FPS y métodos RGB o HSV sin emitir gestos.
5. Para probar los toques automáticos, entrá al **Laboratorio** y pulsá **Activar automatización**. Si el servicio está desconectado, pulsá **Abrir Accesibilidad**, buscá ReactHack entre las aplicaciones instaladas o los servicios descargados y habilitalo manualmente. Al volver pulsá **Activar automatización** de nuevo. El botón del laboratorio siempre apunta a la cuadrícula local, incluso si guardaste otro destino para Inicio. Permití las notificaciones y autorizá una nueva captura. El laboratorio valida sus propios centros para esa sesión. Para iniciar la automatización local desde Inicio, dejá el paquete de destino vacío y elegí **Automatizar**. Al activar la sesión se abre el laboratorio directamente.
6. Para interrumpir la captura, usá **Detener** en la aplicación o en la notificación. Pausar el laboratorio solo pausa sus rondas. Al terminar las pruebas podés deshabilitar el servicio de accesibilidad en Ajustes del sistema.

### Si no aparecen toques

- **Manual** permite tocar la cuadrícula sin captura. **Solo análisis** detecta colores sin enviar gestos. Pulsá **Detener** para terminar la sesión pasiva y ver **Activar automatización**.
- **Sin toque** indica que una ronda venció. En Métricas, **Frames omitidos por límite** cuenta imágenes descartadas por frecuencia. Ambos contadores son independientes de los intentos de gesto.
- En **Automático**, observá los envíos, los bloqueos y el último motivo de bloqueo. En Métricas podés consultar las coordenadas del último intento en píxeles de pantalla. Un gesto completado por Android y un acierto registrado por la cuadrícula son eventos distintos.

## Otra aplicación de prueba

1. En **Inicio → Probar otra app → Elegir app instalada**, buscá por nombre o paquete. Elegí una app de prueba autorizada. También podés escribir el paquete en Ajustes. Dejá encendido **Contador flotante** y guardá los ajustes.
2. En **Calibrar**, ajustá la cuadrícula y el color al contenido de la app y guardá. El cambio de destino invalida la calibración anterior. Para volver al laboratorio usá **Volver al laboratorio local** en Ajustes y guardá.
3. En **Inicio**, elegí **Observar**, iniciá la captura y pulsá **Abrir app de prueba**. Verificá la región y las detecciones. Con Accesibilidad conectada, el análisis espera a la app elegida. Sin ese servicio, observación analiza la pantalla completa al salir de ReactHack, incluso si cambiás a una tercera app.
4. Detené desde la notificación. Para probar gestos, elegí **Automatizar**, activá la sesión, autorizá la captura y pulsá **Abrir app de prueba**. Los gestos requieren Accesibilidad y la ventana autorizada visible.

El contador muestra la última región, detecciones, solicitudes de toque y clics completados por Android. Una región sostenida cuenta una vez. Una lectura incierta no reinicia el conteo. Otra región o una reactivación tras ver la cuadrícula gris suma una detección. La automatización sigue exigiendo inactividad confirmada entre intentos. Las cifras vuelven a cero con cada sesión.

El contador no recibe toques. Busca espacio arriba o abajo de la región calibrada. Si no cabe o Android lo oculta, consultá la notificación de captura. Si aparece **Permitir contador flotante**, habilitá Mostrar sobre otras aplicaciones para ReactHack y reiniciá la sesión.

Ajustá la posición y tamaño de la cuadrícula en porcentajes de la pantalla física, incluidas las barras del sistema. El tamaño de muestra se expresa como porcentaje del lado menor de la celda. Dejá las muestras dentro de los círculos. Los cambios se aplican al iniciar una nueva sesión.

Con gestos activos se comprueba la ventana enfocada, el paquete y la superposición de ventanas visibles para Accesibilidad antes del envío. Si falta información, se bloquea el intento. Android puede cambiar de ventana entre esa comprobación y el gesto. Evitá usar el dispositivo para otras tareas durante el ensayo. Detener evita nuevos envíos, aunque un gesto ya aceptado podría finalizar.

La estrategia inicial exige un único candidato. Tras un intento requiere ver de nuevo las muestras en gris oscuro. Si no existe un intervalo inactivo observable entre rondas puede omitir la siguiente. La tolerancia RGB se mide por canal y la HSV en grados de tono. Para ambos algoritmos se aplican mínimos de saturación y brillo.

## Latencia del clic

En **Ajustes → Promedio de 230,5 ms** podés alternar entre una media objetivo de 230 a 231 ms y el envío inmediato. El objetivo está activo de forma predeterminada desde la versión 1.2.0. Guardá los ajustes antes de iniciar la sesión.

El intervalo empieza al recibir el primer frame que identifica la región y termina al solicitar el gesto. Se descuenta el trabajo de detección y se compensa el error acumulado de solicitudes anteriores de la misma sesión, con un límite de 20 ms de corrección por intento. El promedio inicial puede variar. Android puede retrasar la ejecución y el objetivo no garantiza el tiempo de cada clic.

Si el estímulo desaparece, cambia de región o se vuelve ambiguo antes del envío, se cancela la solicitud pendiente. Un estímulo más breve que la espera puede quedar sin toque. La duración del gesto se configura aparte y no forma parte de este promedio.

Consultá **Métricas → Recepción → solicitud** después de varias rondas. El contador flotante y el laboratorio también muestran la media. El tiempo de **Activación → toque** incluye etapas adicionales.

## Interpretación de métricas

- Los FPS se calculan a partir de las imágenes adquiridas y procesadas. Una pantalla estática puede producir pocas imágenes. Los descartes contabilizados corresponden al límite de frecuencia. ImageReader puede descartar imágenes anteriores sin informar cuántas.
- Las distribuciones usan las últimas 1024 muestras por etapa. La latencia de recepción a solicitud excluye el tiempo de composición y captura previo a recibir el frame. La respuesta del servicio indica finalización o cancelación del gesto.
- El laboratorio mide del cambio de estado de la ronda a la recepción de la pulsación. Incluye el renderizado pendiente. Los tiempos se obtienen con un reloj monotónico. El objetivo de 5 ms para procesar un frame debe verificarse en cada dispositivo.
- DataStore conserva la configuración local. La aplicación no requiere Internet ni almacena imágenes. El servicio de proyección y la habilitación de accesibilidad son independientes.

## Compilación y pruebas

Con JDK 17 y el SDK Android del proyecto instalado, ejecutá lo siguiente desde la raíz.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Las pruebas instrumentadas necesitan un dispositivo de prueba. Usan superficies sintéticas para validar los píxeles sin conceder permisos. Para comprobar el flujo real, denegá primero la captura, volvé a solicitarla y autorizala. Probá detener desde la notificación, revocar desde Android, girar el dispositivo y cambiar de ventana. Verificá que al finalizar desaparezca la captura y que volver a la aplicación no reactive gestos. Compará CPU y memoria con Android Studio Profiler en un dispositivo físico.

### Medición de referencia

En el emulador Android 16, la prueba `compareDetectorsWithIdenticalPixels` alternó RGB y HSV sobre un buffer sintético RGBA de 1080 × 2400 y nueve regiones con la configuración inicial. Se descartaron 100 iteraciones de calentamiento y se midieron 500 por método en la variante debug.

| Método | Media (ms) | P50 | P95 | P99 |
| --- | ---: | ---: | ---: | ---: |
| RGB | 0,316 | 0,291 | 0,454 | 0,636 |
| HSV | 0,335 | 0,313 | 0,454 | 0,619 |

Estas cifras solo cubren el detector sobre los mismos píxeles. RGB queda como valor inicial. Conviene comparar la precisión con variaciones de brillo y color en el entorno de destino antes de elegir el método definitivo.
