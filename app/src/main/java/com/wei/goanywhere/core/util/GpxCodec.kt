package com.wei.goanywhere.core.util

import com.wei.goanywhere.core.model.Wgs84Point
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

object GpxCodec {

    fun exportGpx(points: List<Wgs84Point>, routeName: String = "GoAnywhere Route"): String {
        val safeName = routeName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="GoAnywhere" xmlns="http://www.topografix.com/GPX/1/1">""")
            appendLine("  <trk>")
            appendLine("    <name>$safeName</name>")
            appendLine("    <trkseg>")
            for (pt in points) {
                appendLine(
                    String.format(
                        Locale.US,
                        """      <trkpt lat="%.7f" lon="%.7f" />""",
                        pt.latitude,
                        pt.longitude
                    )
                )
            }
            appendLine("    </trkseg>")
            appendLine("  </trk>")
            appendLine("</gpx>")
        }
    }

    fun importGpx(xml: String): List<Wgs84Point> {
        if (xml.isBlank()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val doc = factory.newDocumentBuilder()
            .parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        doc.documentElement.normalize()

        val tagOrder = listOf("trkpt", "rtept", "wpt")
        for (tag in tagOrder) {
            val nodes = doc.getElementsByTagName(tag)
            if (nodes.length > 0) {
                val result = ArrayList<Wgs84Point>(nodes.length)
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    val lat = el.getAttribute("lat").toDoubleOrNull()
                    val lon = el.getAttribute("lon").toDoubleOrNull()
                    if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                        result.add(Wgs84Point(longitude = lon, latitude = lat))
                    }
                }
                if (result.isNotEmpty()) return result
            }
        }
        return emptyList()
    }
}
