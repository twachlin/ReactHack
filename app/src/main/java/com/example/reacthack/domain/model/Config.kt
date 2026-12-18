package com.example.reacthack.domain.model

enum class Mode {
    Observe,
    Auto,
    Benchmark,
}

data class Center(val x: Float, val y: Float)

data class Config(
    val rows: Int = 3,
    val columns: Int = 3,
    val left: Int = 8,
    val top: Int = 27,
    val width: Int = 84,
    val height: Int = 42,
    val sample: Int = 12,
    val gap: Int = 22,
    val centers: Map<Int, Center> = emptyMap(),
    val color: Int = 0x19E4BD,
    val tolerance: Int = 30,
    val saturation: Int = 40,
    val brightness: Int = 45,
    val threshold: Int = 75,
    val hsv: Boolean = false,
    val scale: Int = 100,
    val rate: Int = 60,
    val pacedClicks: Boolean = true,
    val duration: Int = 40,
    val diagnostics: Boolean = true,
    val floatingCounter: Boolean = true,
    val target: String = "",
    val calibrated: Boolean = false,
) {
    /**
     * Screen-relative centers measured on the 720 × 1560 portrait reference. The integer percentage
     * bounds enclose the grid, but cannot express its exact spacing.
     */
    fun lowerPracticeGrid(): Config {
        val xs = listOf(177, 360, 543)
        val ys = listOf(802, 984, 1167)
        return copy(
            rows = 3,
            columns = 3,
            left = 12,
            top = 45,
            width = 76,
            height = 36,
            gap = 12,
            centers =
                (0 until 9).associateWith { i -> Center(xs[i % 3] / 720f, ys[i / 3] / 1560f) },
            calibrated = false,
        )
    }

    fun center(i: Int) =
        centers[i]
            ?: Center(
                (left + (i % columns + .5f) * width / columns) / 100,
                (top + (i / columns + .5f) * height / rows) / 100,
            )

    fun valid(): Boolean {
        if (
            rows !in 1..6 ||
                columns !in 1..6 ||
                left !in 0..95 ||
                top !in 0..95 ||
                width !in 5..100 - left ||
                height !in 5..100 - top ||
                sample !in 2..40 ||
                gap !in 0..40 ||
                scale !in 25..100 ||
                rate !in 1..120 ||
                duration !in 10..300 ||
                tolerance !in 0..90 ||
                saturation !in 0..100 ||
                brightness !in 0..100 ||
                threshold !in 51..100 ||
                color !in 0..0xffffff
        )
            return false
        return (0 until rows * columns).all {
            val c = center(it)
            c.x >= left / 100f &&
                c.x < (left + width) / 100f &&
                c.y >= top / 100f &&
                c.y < (top + height) / 100f
        }
    }

    fun regions(w: Int, h: Int): List<Region> {
        require(valid())
        val cell = minOf(w * width / 100f / columns, h * height / 100f / rows)
        val half = maxOf(1, (cell * sample / 200).toInt())
        return List(rows * columns) { i ->
                val c = center(i)
                val x = (c.x * w).toInt()
                val y = (c.y * h).toInt()
                require(
                    x - half >= w * left / 100 &&
                        x + half <= w * (left + width) / 100 &&
                        y - half >= h * top / 100 &&
                        y + half <= h * (top + height) / 100
                )
                Region(i, c, x, y, half)
            }
            .also { list ->
                for (a in list) for (b in list) if (a.id < b.id) {
                    require(
                        kotlin.math.abs(a.x - b.x) >= 2 * half ||
                            kotlin.math.abs(a.y - b.y) >= 2 * half
                    )
                }
            }
    }
}

data class Region(val id: Int, val center: Center, val x: Int, val y: Int, val half: Int)
