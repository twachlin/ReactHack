package com.example.reacthack.data.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import com.example.reacthack.MainActivity
import com.example.reacthack.data.interaction.TouchService
import com.example.reacthack.domain.automation.AutomationController
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.detection.FrameProcessor
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.metrics.Stats
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Phase {
    data object Idle : Phase

    data object Consent : Phase

    data object Starting : Phase

    data object Active : Phase

    data class Failed(val reason: String) : Phase
}

object Session {
    @Volatile var dashboardVisible = false
    internal var activeController: AutomationController? = null
    @Volatile
    var targetVisible = false
        set(value) {
            if (field && !value) activeController?.cancelQueued()
            field = value
        }

    fun waitingForTarget(): Boolean =
        config.target.isNotEmpty() &&
            (dashboardVisible ||
                ((mode == Mode.Auto || TouchService.connected.value) && !targetVisible))

    val phase = MutableStateFlow<Phase>(Phase.Idle)
    val stats = MutableStateFlow(Stats())
    internal val counterStatus = MutableStateFlow(CounterStatus.Off)
    @Volatile
    var config = Config()
        private set

    @Volatile
    var mode = Mode.Observe
        private set

    var generation = 0L
        private set

    fun begin(settings: Config = Config(), selection: Mode = Mode.Observe) {
        targetVisible = false
        config = settings
        mode = selection
        generation++
        counterStatus.value = CounterStatus.Off
        stats.value = Stats()
        phase.value = Phase.Consent
    }

    fun stop(context: Context, error: String? = null) {
        generation++
        phase.value = error?.let { Phase.Failed(it) } ?: Phase.Idle
        counterStatus.value = CounterStatus.Off
        stats.value = stats.value.copy(live = null)
        context.stopService(Intent(context, CaptureService::class.java))
    }
}

@Suppress("DEPRECATION")
fun Context.screenSize(): Point =
    Point().also {
        getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
            .getRealSize(it)
    }

class CaptureService : Service() {
    private var id = -1L
    private var performance: PerformanceTracker? = null
    private var counter: FloatingCounter? = null
    private val timer = RequestTimer()
    private var controller: AutomationController? = null
    private var capture: ScreenCaptureManager? = null
    private val main = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?) = null

    private fun finish(reason: String? = null) {
        if (id == Session.generation) Session.stop(this, reason)
    }

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val token = intent?.getLongExtra("id", -1L)
        if (token != Session.generation) {
            if (capture == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent.action == "stop") {
            finish()
            return START_NOT_STICKY
        }
        if (Session.phase.value != Phase.Starting) return START_NOT_STICKY
        id = token
        try {
            val channel = "capture"
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(channel, "Captura", NotificationManager.IMPORTANCE_LOW)
                )
            val options = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val stop =
                PendingIntent.getService(
                    this,
                    id.toInt(),
                    Intent(this, CaptureService::class.java).setAction("stop").putExtra("id", id),
                    options,
                )
            val open =
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    options,
                )
            val notification =
                Notification.Builder(this, channel)
                    .setOnlyAlertOnce(true)
                    .setSmallIcon(android.R.drawable.ic_menu_camera)
                    .setContentTitle("ReactHack · Captura activa")
                    .setContentText("Procesamiento local en curso")
                    .setContentIntent(open)
                    .setOngoing(true)
                    .addAction(Notification.Action.Builder(null, "Detener", stop).build())
            startForeground(1, notification.build())
            val size = screenSize()
            require(size.y > size.x)
            val grant = requireNotNull(intent.getParcelableExtra<Intent>("grant"))
            val config = Session.config
            if (
                Session.mode == Mode.Auto &&
                    (!config.calibrated ||
                        !TouchService.connected.value ||
                        !getSystemService(NotificationManager::class.java)
                            .areNotificationsEnabled() ||
                        getSystemService(NotificationManager::class.java)
                            .getNotificationChannel(channel)
                            .importance == NotificationManager.IMPORTANCE_NONE)
            ) {
                finish("Para automatizar habilitá Accesibilidad y las notificaciones de captura.")
                return START_NOT_STICKY
            }
            val projection =
                requireNotNull(
                    getSystemService(MediaProjectionManager::class.java)
                        .getMediaProjection(Activity.RESULT_OK, grant)
                )
            val w = size.x * config.scale / 100
            val h = size.y * config.scale / 100
            val manager = ScreenCaptureManager(projection, main, { message -> finish(message) })
            capture = manager
            val processor = FrameProcessor(config, w, h)
            val tracker = PerformanceTracker(SystemClock.elapsedRealtimeNanos())
            performance = tracker
            val automation =
                AutomationController(
                    Session.mode,
                    tracker,
                    SystemClock::elapsedRealtimeNanos,
                    timer::schedule,
                    config.pacedClicks,
                ) { hit, valid, done ->
                    val center = hit.region.center
                    if (
                        id != Session.generation ||
                            Session.waitingForTarget() ||
                            screenSize() != size
                    )
                        Dispatch.Blocked
                    else
                        TouchService.instance?.dispatch(
                            id,
                            center.x * size.x,
                            center.y * size.y,
                            {
                                valid().also { allowed ->
                                    if (allowed)
                                        tracker.tapPosition(
                                            (center.x * size.x).toInt(),
                                            (center.y * size.y).toInt(),
                                        )
                                }
                            },
                            done,
                        ) ?: Dispatch.Blocked
                }
            controller = automation
            Session.activeController = automation
            manager.start(size, w, h, resources.displayMetrics.densityDpi) { image ->
                if (Session.waitingForTarget()) {
                    automation.cancelQueued()
                    return@start
                }
                val received = SystemClock.elapsedRealtimeNanos()
                require(
                    image.width == w &&
                        image.height == h &&
                        image.cropRect.width() == w &&
                        image.cropRect.height() == h
                )
                val plane = image.planes[0]
                val begin = SystemClock.elapsedRealtimeNanos()
                val result =
                    processor.process(plane.buffer, plane.rowStride, plane.pixelStride, received)
                val detected = SystemClock.elapsedRealtimeNanos()
                if (result != null) automation.accept(result)
                tracker.frame(result, begin, detected, SystemClock.elapsedRealtimeNanos())
            }
            val external = config.target.isNotEmpty()
            if (external && config.floatingCounter) {
                counter =
                    runCatching { FloatingCounter(this, config, Session.mode).apply { show() } }
                        .getOrNull()
                Session.counterStatus.value = counter?.status ?: CounterStatus.Unavailable
            }
            val interval = if (external || config.diagnostics) 500L else 1500L
            var previousText = ""
            var nextNotify = 0L
            main.postDelayed(
                object : Runnable {
                    override fun run() {
                        if (id != Session.generation) return
                        val now = SystemClock.elapsedRealtimeNanos()
                        val stats = tracker.snapshot(now)
                        Session.stats.value = stats
                        if (external) {
                            TouchService.instance?.refreshTarget()
                            val text = stats.counterText(Session.mode, Session.waitingForTarget())
                            counter?.let {
                                it.update(text)
                                Session.counterStatus.value = it.status
                            }
                            if (now >= nextNotify && previousText != text) {
                                previousText = text
                                nextNotify = now + 1_000_000_000L
                                notification
                                    .setContentText(text.substringAfter('\n'))
                                    .setStyle(Notification.BigTextStyle().bigText(text))
                                getSystemService(NotificationManager::class.java)
                                    .notify(1, notification.build())
                            }
                        }
                        main.postDelayed(this, interval)
                    }
                },
                interval,
            )
            Session.phase.value = Phase.Active
        } catch (_: Exception) {
            finish("No se pudo iniciar. Usá pantalla completa en vertical.")
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (
            newConfig.orientation != Configuration.ORIENTATION_PORTRAIT ||
                capture?.size != screenSize()
        )
            finish("Cambió la pantalla. Volvé a calibrar.")
    }

    override fun onDestroy() {
        controller?.stop()
        timer.close()
        if (Session.activeController === controller) Session.activeController = null
        main.removeCallbacksAndMessages(null)
        counter?.close()
        counter = null
        if (id + 1 == Session.generation && Session.phase.value != Phase.Consent) {
            performance?.let {
                Session.stats.value =
                    it.snapshot(SystemClock.elapsedRealtimeNanos()).copy(live = null)
            }
        }
        capture?.close()
        capture = null
        if (id == Session.generation) Session.stop(this)
        super.onDestroy()
    }
}

private class ScreenCaptureManager(
    private val projection: MediaProjection,
    private val main: Handler,
    private val stop: (String) -> Unit,
) : MediaProjection.Callback() {
    private val thread = HandlerThread("FrameProcessor").apply { start() }
    private val worker = Handler(thread.looper)
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    @Volatile private var closed = false
    lateinit var size: Point
        private set

    fun start(screen: Point, w: Int, h: Int, dpi: Int, process: (Image) -> Unit) {
        size = screen
        projection.registerCallback(this, main)
        val source = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        reader = source
        source.setOnImageAvailableListener(
            {
                if (!closed)
                    try {
                        it.acquireLatestImage()?.use(process)
                    } catch (_: Exception) {
                        main.post { if (!closed) stop("Error de lectura de pantalla") }
                    }
            },
            worker,
        )
        display =
            requireNotNull(
                projection.createVirtualDisplay(
                    "ReactHack",
                    w,
                    h,
                    dpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    source.surface,
                    null,
                    main,
                )
            )
    }

    override fun onCapturedContentResize(width: Int, height: Int) {
        if (!closed && (width != size.x || height != size.y)) stop("Se modificó el área capturada")
    }

    override fun onStop() {
        if (!closed) stop("Android finalizó la captura")
    }

    fun close() {
        if (closed) return
        closed = true
        reader?.setOnImageAvailableListener(null, null)
        display?.release()
        projection.unregisterCallback(this)
        projection.stop()
        // Close only after the last borrowed image has returned.
        worker.post { reader?.close() }
        thread.quitSafely()
    }
}
