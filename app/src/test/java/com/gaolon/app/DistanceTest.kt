package com.gaolon.app

import com.gaolon.app.domain.Distance
import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTest {
    @Test fun sesiKecil() = assertEquals("127 m",
        Distance.format(Distance.meters(listOf(45, 46, 79), Distance.stride(180))))
}
