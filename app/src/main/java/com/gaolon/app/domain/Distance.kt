package com.gaolon.app.domain

import java.util.Locale
import kotlin.math.roundToInt

object Distance {
    fun stride(heightCm: Int, override: Double? = null) = override ?: (heightCm * 0.415 / 100.0)
    // Selalu dari total langkah mentah; tidak ada pembulatan per sesi.
    fun meters(rawSteps: List<Int>, stride: Double) = rawSteps.sum() * stride
    fun format(m: Double) =
        if (m < 1000) "${m.roundToInt()} m" else String.format(Locale.US, "%.2f km", m / 1000)
}
