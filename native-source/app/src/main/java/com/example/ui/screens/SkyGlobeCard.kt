package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class SkyWeatherMini(val temperature: String, val summary: String)

private data class EphemerisVector(
    val x: Double, val y: Double, val z: Double,
    val vx: Double, val vy: Double, val vz: Double
) {
    fun at(days: Double) = copy(
        x = x + vx * days, y = y + vy * days, z = z + vz * days
    )
}

private data class RealSkySnapshot(
    val epochMillis: Long,
    val earth: EphemerisVector,
    val moon: EphemerisVector,
    val sun: EphemerisVector
)

private fun fetchJplVector(targetId: Int, utcEpoch: String): EphemerisVector {
    val parameters = linkedMapOf(
        "format" to "json",
        "COMMAND" to "'$targetId'",
        "OBJ_DATA" to "'NO'",
        "MAKE_EPHEM" to "'YES'",
        "EPHEM_TYPE" to "'VECTORS'",
        "CENTER" to "'500@0'",
        "TLIST" to "'$utcEpoch'",
        "TLIST_TYPE" to "'CAL'",
        "TIME_TYPE" to "'UT'",
        "REF_PLANE" to "'ECLIPTIC'",
        "OUT_UNITS" to "'AU-D'",
        "VEC_TABLE" to "'2'",
        "VEC_CORR" to "'NONE'"
    )
    val query = parameters.entries.joinToString("&") {
        "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
    }
    val connection = (URL("https://ssd.jpl.nasa.gov/api/horizons.api?$query").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15_000
        readTimeout = 15_000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "MuslimUmmah-Android/1.2")
    }
    try {
        val response = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(response)
        if (json.has("error")) error(json.optString("error"))
        val result = json.optString("result")
        fun component(label: String): Double {
            val match = Regex("(?i)\\b$label\\s*=\\s*([-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[Ee][-+]?\\d+)?)")
                .find(result) ?: error("JPL response missing $label for object $targetId")
            return match.groupValues[1].toDouble()
        }
        return EphemerisVector(
            component("X"), component("Y"), component("Z"),
            component("VX"), component("VY"), component("VZ")
        )
    } finally {
        connection.disconnect()
    }
}

private suspend fun loadJplSnapshot(): RealSkySnapshot = withContext(Dispatchers.IO) {
    val epochMillis = System.currentTimeMillis()
    val utcEpoch = SimpleDateFormat("yyyy-MMM-dd HH:mm:ss", Locale.US).format(Date(epochMillis))
    coroutineScope {
        val earth = async { fetchJplVector(399, utcEpoch) }
        val moon = async { fetchJplVector(301, utcEpoch) }
        val sun = async { fetchJplVector(10, utcEpoch) }
        RealSkySnapshot(epochMillis, earth.await(), moon.await(), sun.await())
    }
}

private fun vectorDistance(x: Double, y: Double, z: Double): Double =
    kotlin.math.sqrt(x * x + y * y + z * z)

@Composable
fun SkyGlobeCard(
    cityName: String,
    latitude: Double,
    longitude: Double,
    sunriseMillis: Long?,
    sunsetMillis: Long?,
    hijriDate: String,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var snapshot by remember { mutableStateOf<RealSkySnapshot?>(null) }
    var ephemerisError by remember { mutableStateOf(false) }
    var weather by remember(cityName, latitude, longitude) { mutableStateOf<SkyWeatherMini?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // JPL Horizons DE ephemerides are refreshed periodically. Position + velocity
    // vectors interpolate the bodies at the live clock between authoritative samples.
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { loadJplSnapshot() }
                .onSuccess { snapshot = it; ephemerisError = false }
                .onFailure { ephemerisError = true }
            delay(10 * 60 * 1_000L)
        }
    }

    LaunchedEffect(latitude, longitude) {
        weather = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto"
                val current = JSONObject(URL(url).readText()).getJSONObject("current")
                val code = current.optInt("weather_code", -1)
                val summary = when (code) {
                    0 -> "Clear sky"
                    1, 2 -> "Mostly clear"
                    3 -> "Cloudy"
                    45, 48 -> "Fog"
                    in 51..67 -> "Drizzle / rain"
                    in 71..77 -> "Snow"
                    in 80..82 -> "Rain showers"
                    in 95..99 -> "Thunderstorm"
                    else -> "Current weather"
                }
                SkyWeatherMini("${current.optDouble("temperature_2m").toInt()}°C", summary)
            }.getOrNull()
        }
    }

    val dateLabel = remember(now) {
        SimpleDateFormat("EEE, dd MMM yyyy • hh:mm:ss a", Locale.getDefault()).format(Date(now))
    }
    val sunrise = sunriseMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—"
    val sunset = sunsetMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—"

    val elapsedDays = snapshot?.let { (now - it.epochMillis).toDouble() / 86_400_000.0 } ?: 0.0
    val earth = snapshot?.earth?.at(elapsedDays)
    val moon = snapshot?.moon?.at(elapsedDays)
    val sun = snapshot?.sun?.at(elapsedDays)
    val earthSunX = if (earth != null && sun != null) earth.x - sun.x else 0.0
    val earthSunY = if (earth != null && sun != null) earth.y - sun.y else 0.0
    val earthSunZ = if (earth != null && sun != null) earth.z - sun.z else 0.0
    val moonEarthX = if (moon != null && earth != null) moon.x - earth.x else 0.0
    val moonEarthY = if (moon != null && earth != null) moon.y - earth.y else 0.0
    val moonEarthZ = if (moon != null && earth != null) moon.z - earth.z else 0.0
    val sunDistanceKm = vectorDistance(earthSunX, earthSunY, earthSunZ) * 149_597_870.7
    val moonDistanceKm = vectorDistance(moonEarthX, moonEarthY, moonEarthZ) * 149_597_870.7
    val phaseFraction = if (earth != null && moon != null && sun != null) {
        val moonToSunX = sun.x - moon.x
        val moonToSunY = sun.y - moon.y
        val moonToSunZ = sun.z - moon.z
        val moonToEarthX = earth.x - moon.x
        val moonToEarthY = earth.y - moon.y
        val moonToEarthZ = earth.z - moon.z
        val denominator = vectorDistance(moonToSunX, moonToSunY, moonToSunZ) *
            vectorDistance(moonToEarthX, moonToEarthY, moonToEarthZ)
        if (denominator > 0) ((1.0 - (moonToSunX * moonToEarthX + moonToSunY * moonToEarthY + moonToSunZ * moonToEarthZ) / denominator) / 2.0).coerceIn(0.0, 1.0) else 0.0
    } else 0.0
    val phaseName = when {
        phaseFraction < 0.03 -> "New Moon"
        phaseFraction < 0.22 -> "Waxing / waning crescent"
        phaseFraction < 0.28 -> "First / last quarter"
        phaseFraction < 0.48 -> "Gibbous"
        else -> "Full Moon"
    }
    val dataTime = snapshot?.let { SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).format(Date(it.epochMillis)) } ?: "Waiting for JPL…"

    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF071C2D))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("EARTH • SUN • MOON", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Actual astronomical positions", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(cityName, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Surface(color = if (snapshot != null) Color(0xFF15364A) else Color(0xFF49351C), shape = RoundedCornerShape(50)) {
                    Text(
                        if (snapshot != null) "JPL LIVE" else if (ephemerisError) "RETRYING" else "LOADING",
                        color = if (snapshot != null) Color(0xFF8FE0C8) else Color(0xFFFFD27D),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Canvas(
                modifier = Modifier.fillMaxWidth().height(116.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF04111E))
            ) {
                val center = Offset(size.width * 0.43f, size.height * 0.52f)
                val scale = minOf(size.width * 0.31f, size.height * 0.34f)
                val sunPoint = center
                drawCircle(Color(0xFFFFC65C).copy(alpha = 0.10f), 15f, sunPoint)
                drawCircle(Color(0xFFFFC65C), 7f, sunPoint)
                drawCircle(Color(0xFF35516A).copy(alpha = 0.5f), scale, sunPoint, style = Stroke(width = 0.8f))
                if (snapshot != null) {
                    val earthPoint = Offset(center.x + earthSunX.toFloat() * scale, center.y - earthSunY.toFloat() * scale)
                    drawLine(Color(0xFF47738A).copy(alpha = 0.65f), sunPoint, earthPoint, strokeWidth = 1f)
                    drawCircle(Color(0xFF52A8FF), 5.2f, earthPoint)
                    val moonAngleX = moonEarthX
                    val moonAngleY = moonEarthY
                    val moonLength = hypot(moonAngleX, moonAngleY).coerceAtLeast(1e-12)
                    val moonPoint = Offset(
                        earthPoint.x + (moonAngleX / moonLength * 17.0).toFloat(),
                        earthPoint.y - (moonAngleY / moonLength * 17.0).toFloat()
                    )
                    drawCircle(Color(0xFF6D91B2).copy(alpha = 0.55f), 17f, earthPoint, style = Stroke(width = 0.8f))
                    drawCircle(Color(0xFFE2EAF4), 2.8f, moonPoint)
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 10f; isAntiAlias = true }
                        drawText("SUN", sunPoint.x - 11f, sunPoint.y - 12f, paint)
                        drawText("EARTH", earthPoint.x - 16f, earthPoint.y + 17f, paint)
                        drawText("MOON", moonPoint.x + 5f, moonPoint.y - 3f, paint)
                    }
                } else {
                    drawCircle(Color(0xFF6A8295), 4f, Offset(center.x + scale, center.y))
                }
            }

            Text(
                "Heliocentric ecliptic view • Moon inset enlarged 17× for visibility • diagram not to scale",
                color = Color(0xFFB9C9D4),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (snapshot != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Earth–Sun", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(String.format(Locale.US, "%.3f million km", sunDistanceKm / 1_000_000.0), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Earth–Moon", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(String.format(Locale.US, "%,.0f km", moonDistanceKm), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Moon illumination", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text("${(phaseFraction * 100).toInt()}% • $phaseName", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(
                    if (ephemerisError) "JPL position data is temporarily unavailable. Retrying; no simulated positions are shown." else "Loading actual Earth, Moon and Sun state vectors from NASA/JPL…",
                    color = Color(0xFFFFD27D), style = MaterialTheme.typography.labelSmall, lineHeight = 14.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dateLabel, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Year ${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now))}", color = Color(0xFFFFD27D), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Text("JPL sample: $dataTime • positions interpolated using JPL velocity vectors", color = Color(0xFF8FA8B8), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("☀ Sunrise $sunrise · Sunset $sunset", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(weather?.let { "${it.temperature} · ${it.summary}" } ?: "Weather loading…", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("Hijri date • $hijriDate", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
        }
    }
}
