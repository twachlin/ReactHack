# ReactHack

Aplicación Android nativa para ensayar detección de color y gestos en una cuadrícula de prueba autorizada. Funciona en vertical y con captura de pantalla completa. Requiere Android 8.0 o posterior y un dispositivo que permita proyección de pantalla.

## Primera prueba

1. Abrí **Calibrar** y guardá la cuadrícula predeterminada de 3 × 3. El centro seleccionado se puede desplazar con X e Y. Cada cuadrado blanco representa el área que se analiza.
2. En **Inicio**, seleccioná **Observar** e iniciá la captura. Autorizá la sesión de pantalla completa en Android. Evitá abrir información privada durante la captura.
3. Abrí el **Laboratorio**. Un círculo turquesa se activa en un momento aleatorio y permanece activo hasta recibir un toque o agotar tres segundos. Compará el número detectado con la posición, contando desde 1 por filas. Tocá el círculo para medir la respuesta manual.
4. Detené la sesión antes de cambiar ajustes. **Rendimiento** permite comparar distintas escalas, límites de FPS y métodos RGB o HSV sin emitir gestos.
5. Para probar los toques automáticos, entrá al **Laboratorio** y pulsá **Activar automatización**. Si el servicio está desconectado, pulsá **Abrir Accesibilidad**, buscá ReactHack entre las aplicaciones instaladas o los servicios descargados y habilitalo manualmente. Al volver pulsá **Activar automatización** de nuevo. El botón del laboratorio siempre apunta a la cuadrícula local, incluso si guardaste otro destino para Inicio. Permití las notificaciones y autorizá una nueva captura. El laboratorio valida sus propios centros para esa sesión. Para iniciar la automatización local desde Inicio, dejá el paquete de destino vacío y elegí **Automatizar**. Al activar la sesión se abre el laboratorio directamente.
6. Para interrumpir la captura, usá **Detener** en la aplicación o en la notificación. Pausar el laboratorio solo pausa sus rondas. Al terminar las pruebas podés deshabilitar el servicio de accesibilidad en Ajustes del sistema.

### Calibrar con una captura del dispositivo

1. Tomá una captura vertical de pantalla completa en el mismo dispositivo, con las barras del sistema y el modo de pantalla que vayas a usar durante la sesión. Evitá recortes incluso si conservan las proporciones.
2. Detené la sesión. En **Calibrar** elegí las filas y columnas y pulsá **Calibrar con una captura**. Elegí la imagen en el selector de Android.
3. Revisá la grilla actual superpuesta. La cruz señala dónde se solicitará el gesto y el cuadrado delimita la muestra de color a la escala de captura configurada. Podés pulsar **Cancelar** si solo querías comprobar la alineación.
4. Para reconstruir la grilla, pulsá **Marcar extremos** y tocá los centros superior izquierdo e inferior derecho. Los demás puntos se distribuyen entre ambos. Si hay un solo botón, marcá su centro.
5. Tocá o arrastrá una cruz para seleccionarla. Las flechas ajustan el centro seleccionado de a un píxel de pantalla. **Restablecer** recupera el borrador con el que abriste la imagen.
6. Pulsá **Usar grilla** y después **Guardar calibración**. Verificá el resultado en **Observar** antes de emitir gestos.

La app acepta capturas reescaladas si la proporción difiere como máximo un 1 % de la pantalla. La imagen se decodifica en memoria y la app no conserva el archivo ni su URI. Se ajustan los centros y los límites de la grilla. El color objetivo, la tolerancia, los umbrales y el destino quedan intactos.

### Grilla inferior del modo práctica

En **Calibrar**, pulsá **Aplicar grilla inferior 3 × 3** y después **Guardar calibración**. Los centros de referencia son X = 177, 360 y 543 e Y = 802, 984 y 1167 en una captura vertical de 720 × 1560. Se escalan por separado al frame y a la pantalla. En 1440 × 3120 el centro del quinto círculo es (720, 1968). Los controles de posición individual permiten afinar cada centro.

Este ajuste mantiene el paquete elegido y el color configurado. La captura de referencia solo muestra círculos apagados. Verificá en **Observar** que las nueve regiones se activen con el color real. Cambiar la geometría general o pulsar **Distribuir uniformemente** vuelve a calcular los centros.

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

En **Ajustes → 230,5 ms cada 5 envíos** podés elegir entre el objetivo por bloque y el envío inmediato. Guardá los ajustes antes de iniciar la sesión.

Cada bloque incluye cinco solicitudes consecutivas. Se mide desde la recepción del primer frame positivo hasta la solicitud del gesto. Un intento descartado antes de solicitar el gesto no cuenta. El rechazo o cancelación posterior de Android sí cuenta como solicitud. El tiempo de **Activación → toque** y la duración del gesto se miden por separado.

La suma objetivo es 1152,5 ms. Para cada solicitud se divide el tiempo restante entre las solicitudes pendientes y se descuenta la mediana del coste observado de programación y verificación. El controlador limita la espera programada desde el primer frame a entre 150 y 270,5 ms. Si la señal desaparece, se vuelve ambigua o cambia de región, se cancela la solicitud pendiente. Un estímulo muy breve puede quedar sin toque.

El contador muestra el avance hasta el primer bloque completo. Luego muestra la última media cerrada, por ejemplo **B1 230,52 ms**, hasta que se completan otros cinco envíos. En **Métricas → Recepción → solicitud · bloques de 5** figuran la media y el avance. La distribución general sigue disponible debajo. La carga del dispositivo y las demoras en la quinta solicitud pueden apartar la media de 230,5 ms. Cada bloque se calcula de forma independiente.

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
