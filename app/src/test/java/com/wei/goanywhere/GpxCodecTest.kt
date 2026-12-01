package com.wei.goanywhere

import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.GpxCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class GpxCodecTest {

    @Test
    fun exportAndImportGpxRoundTrip() {
        val original = listOf(
            Wgs84Point(longitude = 116.397428, latitude = 39.909230),
            Wgs84Point(longitude = 116.401234, latitude = 39.912345),
            Wgs84Point(longitude = 116.405678, latitude = 39.915678)
        )
        val xml = GpxCodec.exportGpx(original, "Morning Run & Walk")
        val imported = GpxCodec.importGpx(xml)

        assertEquals(original.size, imported.size)
        for (i in original.indices) {
            assertEquals(original[i].longitude, imported[i].longitude, 1e-6)
            assertEquals(original[i].latitude, imported[i].latitude, 1e-6)
        }
    }
}
