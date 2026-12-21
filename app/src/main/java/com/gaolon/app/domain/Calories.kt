package com.gaolon.app.domain
import kotlin.math.roundToInt
// Estimasi kalori aktif berjalan: sekitar 0,5 kkal per kg per km.
object Calories { fun active(meters: Double, weightKg: Int) = (meters / 1000 * weightKg * 0.5).roundToInt() }
