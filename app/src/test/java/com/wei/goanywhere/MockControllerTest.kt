package com.wei.goanywhere

import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.service.MockController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockControllerTest {

    @Test
    fun teleportAndMoveUpdateStateFlow() {
        val controller = MockController()
        val start = Wgs84Point(longitude = 116.40, latitude = 39.90)

        controller.teleport(start, altitude = 80.0)
        assertEquals(start, controller.state.value.currentWgs84)
        assertEquals(80.0, controller.state.value.altitude, 1e-6)

        controller.moveByMeters(
            speedMetersPerSec = 3.6,
            deltaEastMeters = 10.0,
            deltaNorthMeters = 5.0,
            bearingDegrees = 45f
        )
        assertTrue(controller.state.value.currentWgs84.longitude > start.longitude)
        assertTrue(controller.state.value.currentWgs84.latitude > start.latitude)
        assertEquals(3.6, controller.state.value.speedMetersPerSec, 1e-6)
        assertEquals(45f, controller.state.value.bearing, 1e-6f)

        controller.setJoystickVisible(false)
        assertFalse(controller.state.value.joystickVisible)
    }
}
