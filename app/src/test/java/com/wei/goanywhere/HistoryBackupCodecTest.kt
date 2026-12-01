package com.wei.goanywhere

import com.wei.goanywhere.core.util.HistoryBackupCodec
import com.wei.goanywhere.data.local.db.LocationHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryBackupCodecTest {

    @Test
    fun exportAndImportJsonPreservesPinAndMetadata() {
        val original = listOf(
            LocationHistoryEntity(
                id = 1,
                name = "公司",
                wgs84Lng = 116.40,
                wgs84Lat = 39.90,
                bd09Lng = 116.41,
                bd09Lat = 39.91,
                timestampMillis = 1_700_000_000_000L,
                isPinned = true,
                pinnedAtMillis = 1_700_000_010_000L
            ),
            LocationHistoryEntity(
                id = 2,
                name = "家",
                wgs84Lng = 121.47,
                wgs84Lat = 31.23,
                bd09Lng = 121.48,
                bd09Lat = 31.24,
                timestampMillis = 1_700_000_005_000L,
                isPinned = false,
                pinnedAtMillis = 0L
            )
        )

        val json = HistoryBackupCodec.exportJson(original)
        val restored = HistoryBackupCodec.importJson(json)

        assertEquals(2, restored.size)
        assertEquals("公司", restored[0].name)
        assertTrue(restored[0].isPinned)
        assertEquals(1_700_000_010_000L, restored[0].pinnedAtMillis)
        assertEquals(121.47, restored[1].wgs84Lng, 1e-6)
    }
}
