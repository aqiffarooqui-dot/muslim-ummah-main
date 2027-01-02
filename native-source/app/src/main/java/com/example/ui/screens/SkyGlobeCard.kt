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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class SkyWeatherMini(val temperature: String, val summary: String)

private data class OrbitBody(
    val name: String,
    val periodDays: Double,
    val orbitRadius: Float,
    val bodyRadius: Float,
    val color: Color,
    val phaseDegrees: Double
)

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
    val animationStartedAt = remember { System.currentTimeMillis() }
    var weather by remember(cityName, latitude, longitude) { mutableStateOf<SkyWeatherMini?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1_000L)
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
        SimpleDateFormat("EEE, dd MMM yyyy  •  hh:mm:ss a", Locale.getDefault()).format(Date(now))
    }
    val sunrise = sunriseMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—"
    val sunset = sunsetMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—"

    // Initial positions are anchored to the real current date/time. The orbit animation
    // advances simulated time for visibility; the displayed clock remains real local time.
    val simulatedNow = now + ((now - animationStartedAt) * 17_280L)
    val daysSinceJ2000 = (simulatedNow - 946_728_000_000L).toDouble() / 86_400_000.0
    val planets = remember {
        listOf(
            OrbitBody("Mercury", 87.969, 13f, 2.2f, Color(0xFFB8A99A), 252.3),
            OrbitBody("Venus", 224.701, 20f, 3.1f, Color(0xFFE6B56C), 181.9),
            OrbitBody("Earth", 365.256, 28f, 3.8f, Color(0xFF52A8FF), 100.5),
            OrbitBody("Mars", 686.980, 36f, 3.0f, Color(0xFFE47755), 355.4),
            OrbitBody("Jupiter", 4332.59, 45f, 4.9f, Color(0xFFD8B58B), 34.4),
            OrbitBody("Saturn", 10_759.2, 53f, 4.4f, Color(0xFFE8D29A), 50.1),
            OrbitBody("Uranus", 30_688.5, 60f, 3.7f, Color(0xFF83D7D7), 314.1),
            OrbitBody("Neptune", 60_182.0, 66f, 3.7f, Color(0xFF6689E8), 304.3)
        )
    }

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
                    Text("Live Solar System", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(cityName, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Surface(color = Color(0xFF15364A), shape = RoundedCornerShape(50)) {
                    Text("LIVE", color = Color(0xFF8FE0C8), modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Canvas(
                modifier = Modifier.fillMaxWidth().height(108.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF04111E))
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val scale = min(size.width / 190f, size.height / 145f)
                val sunRadius = 7.2f * scale
                planets.forEach { body ->
                    val orbit = body.orbitRadius * scale
                    drawCircle(Color(0xFF35516A).copy(alpha = 0.48f), orbit, center, style = Stroke(width = 0.8f))
                }
                drawCircle(Color(0xFFFFC65C).copy(alpha = 0.12f), sunRadius * 2.5f, center)
                drawCircle(Color(0xFFFFC65C), sunRadius, center)

                var earthPoint = center
                planets.forEach { body ->
                    val angle = Math.toRadians(body.phaseDegrees + (daysSinceJ2000 / body.periodDays * 360.0) % 360.0)
                    val radius = body.orbitRadius * scale
                    val point = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius * 0.82f
                    )
                    if (body.name == "Earth") earthPoint = point
                    drawCircle(body.color, body.bodyRadius * scale, point)
                    if (body.name == "Saturn") {
                        drawOval(
                            color = Color(0xFFDCC58D).copy(alpha = 0.85f),
                            topLeft = Offset(point.x - 8f * scale, point.y - 2f * scale),
                            size = androidx.compose.ui.geometry.Size(16f * scale, 4f * scale),
                            style = Stroke(width = 1.4f * scale)
                        )
                    }
                }
                val moonAngle = Math.toRadians((daysSinceJ2000 / 27.321661 * 360.0) % 360.0)
                val moonPoint = Offset(
                    earthPoint.x + cos(moonAngle).toFloat() * 8f * scale,
                    earthPoint.y + sin(moonAngle).toFloat() * 8f * scale
                )
                drawCircle(Color(0xFFDAE4F1), 1.9f * scale, moonPoint)
            }

            Text(
                "Sun • Mercury • Venus • Earth + Moon • Mars • Jupiter • Saturn • Uranus • Neptune",
                color = Color(0xFFB9C9D4),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dateLabel, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Year ${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now))}", color = Color(0xFFFFD27D), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("☀ Sunrise $sunrise  ·  Sunset $sunset", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                Text(weather?.let { "${it.temperature} · ${it.summary}" } ?: "Weather loading…", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("Sun, 8 planets, Earth and Moon • orbit motion accelerated for viewing • orbital positions are an educational approximation.", color = Color(0xFF8FA8B8), style = MaterialTheme.typography.labelSmall, lineHeight = 13.sp)
            Text("Hijri date • $hijriDate", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
        }
    }
}
