package com.example

import com.example.data.model.QiblaCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaCalculatorTest {
    @Test
    fun newDelhiBearingMatchesGeodesicReference() {
        val bearing = QiblaCalculator.calculateQiblaDirection(28.6139, 77.2090)
        assertEquals(266.6, bearing, 0.2)
        assertTrue(bearing >= 0.0 && bearing < 360.0)
    }

    @Test
    fun bearingIsNormalizedForLocationsAcrossTheDateLine() {
        val bearing = QiblaCalculator.calculateQiblaDirection(0.0, -179.9)
        assertTrue(bearing.isFinite())
        assertTrue(bearing >= 0.0 && bearing < 360.0)
    }

    @Test
    fun distanceToKaabaIsZeroAtKaabaCoordinates() {
        val distance = QiblaCalculator.calculateDistanceToKaabaKm(
            QiblaCalculator.KAABA_LATITUDE,
            QiblaCalculator.KAABA_LONGITUDE
        )
        assertEquals(0.0, distance, 0.001)
    }
}
