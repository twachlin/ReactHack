package com.example.reacthack

import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import com.example.reacthack.domain.detection.ColorDetectionStrategy
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.detection.FrameProcessor
import com.example.reacthack.domain.metrics.Samples
import com.example.reacthack.domain.model.Config
import java.nio.ByteBuffer
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameIntegrationTest {
    @Test
    fun compareDetectorsWithIdenticalPixels() {
        val c = Config()
        val areas = c.regions(1080, 2400)
        val stride = 1080 * 4
        val frame = ByteBuffer.allocateDirect(stride * 2400)
        for (area in areas) {
            val rgb = if (area.id == 4) c.color else 0x373b48
            for (y in area.y - area.half until area.y + area.half) for (x in
                area.x - area.half until area.x + area.half) frame.putInt(
                y * stride + x * 4,
                (rgb shl 8) or 255,
            )
        }
        val detectors = listOf(false, true).map { ColorDetectionStrategy(c.copy(hsv = it), areas) }
        val samples = listOf(Samples(), Samples())
        repeat(600) { pass ->
            repeat(2) { index ->
                val i = (index + pass) % 2
                val detector = detectors[i]
                val start = SystemClock.elapsedRealtimeNanos()
                val result = detector.detect(frame, stride, 4, start)
                val elapsed = SystemClock.elapsedRealtimeNanos() - start
                assertEquals(4, (result as? Detection.Hit)?.region?.id)
                if (pass >= 100) samples[i].add(elapsed)
            }
        }
        Log.i("ReactHackTiming", "RGB ${samples[0].summary()} HSV ${samples[1].summary()}")
    }

    @Test
    fun reuseReaderBeyondMaxImages() {
        val c = Config()
        val processor = FrameProcessor(c, 360, 720)
        val samples = ArrayBlockingQueue<Detection>(1)
        val worker = HandlerThread("Synthetic").apply { start() }
        val reader = ImageReader.newInstance(360, 720, PixelFormat.RGBA_8888, 3)
        val surface = reader.surface
        var time = 0L
        try {
            reader.setOnImageAvailableListener(
                { source ->
                    source
                        .acquireLatestImage()
                        ?.use { image ->
                            val plane = image.planes.single()
                            time += 20_000_000
                            processor.process(
                                plane.buffer,
                                plane.rowStride,
                                plane.pixelStride,
                                time,
                            )
                        }
                        ?.let { samples.offer(it) }
                },
                Handler(worker.looper),
            )
            val paint = Paint().apply { color = c.color or 0xff000000.toInt() }
            for (area in c.regions(360, 720)) {
                val canvas = surface.lockCanvas(null)
                canvas.drawColor(0xff373b48.toInt())
                canvas.drawCircle(area.x.toFloat(), area.y.toFloat(), 24f, paint)
                surface.unlockCanvasAndPost(canvas)
                val detection = samples.poll(3, TimeUnit.SECONDS)
                assertEquals(area.id, (detection as? Detection.Hit)?.region?.id)
            }
        } finally {
            reader.setOnImageAvailableListener(null, null)
            worker.quitSafely()
            worker.join(2000)
            reader.close()
        }
    }
}
