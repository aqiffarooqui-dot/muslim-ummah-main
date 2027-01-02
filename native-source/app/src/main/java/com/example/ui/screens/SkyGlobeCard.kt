package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class SkyWeather(val temperature: String, val description: String, val humidity: String, val wind: String)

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
    var weather by remember(cityName, latitude, longitude) { mutableStateOf<SkyWeather?>(null) }
    var weatherUnavailable by remember(cityName, latitude, longitude) { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(60_000L)
        }
    }
    LaunchedEffect(latitude, longitude) {
        weather = null
        weatherUnavailable = false
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto"
                val body = URL(url).readText()
                val current = JSONObject(body).getJSONObject("current")
                val code = current.optInt("weather_code", -1)
                SkyWeather(
                    temperature = "${current.optDouble("temperature_2m").toInt()}°C",
                    description = weatherDescription(code),
                    humidity = "${current.optInt("relative_humidity_2m")}% humidity",
                    wind = "${current.optDouble("wind_speed_10m").toInt()} km/h wind"
                )
            }.getOrNull()
        }
        weather = result
        weatherUnavailable = result == null
    }
    val isDay = sunriseMillis != null && sunsetMillis != null && now in sunriseMillis..sunsetMillis
    val moonAge = remember(now) {
        val synodicMonth = 29.530588853
        val knownNewMoon = 947182440000.0
        (((now - knownNewMoon) / 86_400_000.0) % synodicMonth + synodicMonth) % synodicMonth
    }
    val moonPhase = when {
        moonAge < 1.85 || moonAge > 27.68 -> "New moon"
        moonAge < 7.38 -> "Waxing crescent"
        moonAge < 9.22 -> "First quarter"
        moonAge < 14.77 -> "Waxing gibbous"
        moonAge < 16.61 -> "Full moon"
        moonAge < 22.15 -> "Waning gibbous"
        moonAge < 24.00 -> "Last quarter"
        else -> "Waning crescent"
    }
    val moonDay = moonAge.toInt() + 1
    val sunDirection = if (!isDay) "Below horizon" else {
        val fraction = if (sunriseMillis != null && sunsetMillis != null && sunsetMillis > sunriseMillis) ((now - sunriseMillis).toFloat() / (sunsetMillis - sunriseMillis)).coerceIn(0f, 1f) else 0.5f
        when { fraction < 0.22f -> "East / ESE"; fraction < 0.42f -> "South-East"; fraction < 0.62f -> "South"; fraction < 0.82f -> "South-West"; else -> "West / WSW" }
    }
    val transition = rememberInfiniteTransition(label = "earth_rotation")
    val rotation by transition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(8_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "earth_rotation_angle"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "moon_orbit"
    )
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF071C2D))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("EARTH • SUN • MOON", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Your sky right now", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(cityName, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = Color(0xFF15364A), shape = CircleShape) {
                    Text(if (isDay) "DAYLIGHT" else "NIGHT SKY", color = Color(0xFFFFD27D), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(154.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(132.dp).rotate(rotation).graphicsLayer { rotationY = rotation * 1.7f }.clip(CircleShape).background(
                        Brush.radialGradient(listOf(Color(0xFF8CE0C0), Color(0xFF168B78), Color(0xFF073E50)))
                    ))
                    Canvas(Modifier.size(132.dp).clip(CircleShape)) {
                        val landColor = Color(0xFFB6D89A).copy(alpha = 0.82f)
                        val continentOne = Path().apply {
                            moveTo(size.width * 0.16f, size.height * 0.25f)
                            cubicTo(size.width * 0.28f, size.height * 0.12f, size.width * 0.42f, size.height * 0.22f, size.width * 0.39f, size.height * 0.36f)
                            lineTo(size.width * 0.31f, size.height * 0.45f)
                            lineTo(size.width * 0.28f, size.height * 0.62f)
                            lineTo(size.width * 0.19f, size.height * 0.48f)
                            close()
                        }
                        val continentTwo = Path().apply {
                            moveTo(size.width * 0.53f, size.height * 0.20f)
                            cubicTo(size.width * 0.72f, size.height * 0.12f, size.width * 0.88f, size.height * 0.29f, size.width * 0.79f, size.height * 0.43f)
                            lineTo(size.width * 0.69f, size.height * 0.48f)
                            lineTo(size.width * 0.65f, size.height * 0.70f)
                            lineTo(size.width * 0.54f, size.height * 0.55f)
                            close()
                        }
                        drawPath(continentOne, landColor)
                        drawPath(continentTwo, landColor)
                    }
                    Box(Modifier.size(132.dp).clip(CircleShape).background(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF061522).copy(alpha = 0.72f)))
                    ))
                    Box(Modifier.size(164.dp).rotate(orbit).padding(start = 4.dp, top = 4.dp), contentAlignment = Alignment.TopEnd) {
                        Box(Modifier.size(23.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFF5F1D7), Color(0xFF9BA8B7)))))
                    }
                    Box(Modifier.offset(x = 65.dp, y = (-48).dp).size(33.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFF1A8), Color(0xFFFF9E43)))))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkyFact(Icons.Default.WbSunny, "Sun", sunDirection, Color(0xFFFFC66D))
                    SkyFact(Icons.Default.NightsStay, "Moon", "$moonPhase • Day $moonDay", Color(0xFFC9D8FF))
                    SkyFact(Icons.Default.Cloud, "Weather", weather?.temperature ?: if (weatherUnavailable) "Unavailable" else "Loading…", Color(0xFF8BD7E8))
                    if (weather != null) {
                        Text(weather!!.description, color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Text("${weather!!.humidity} · ${weather!!.wind}", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SUNRISE", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(sunriseMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("SUNSET", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(sunsetMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Hijri date • $hijriDate   |   Moon age is an astronomical estimate; local sighting may differ.", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SkyFact(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Column {
            Text(title, color = Color(0xFF9FB2C1), style = MaterialTheme.typography.labelSmall)
            Text(value, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun weatherDescription(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2 -> "Mostly clear"
    3 -> "Cloudy"
    45, 48 -> "Fog"
    51, 53, 55 -> "Drizzle"
    61, 63, 65 -> "Rain"
    71, 73, 75 -> "Snow"
    80, 81, 82 -> "Rain showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Current conditions"
}
