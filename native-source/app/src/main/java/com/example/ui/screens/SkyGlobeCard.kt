package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SkyWeather(val temperature: String, val description: String, val humidity: String, val wind: String)
private data class EarthCapture(val imageUrl: String, val capturedAt: String)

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
    var earthCapture by remember { mutableStateOf<EarthCapture?>(null) }
    var earthUnavailable by remember { mutableStateOf(false) }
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
                val current = JSONObject(URL(url).readText()).getJSONObject("current")
                SkyWeather(
                    "${current.optDouble("temperature_2m").toInt()}°C",
                    weatherDescription(current.optInt("weather_code", -1)),
                    "${current.optInt("relative_humidity_2m")}% humidity",
                    "${current.optDouble("wind_speed_10m").toInt()} km/h wind"
                )
            }.getOrNull()
        }
        weather = result
        weatherUnavailable = result == null
    }
    LaunchedEffect(Unit) {
        val capture = withContext(Dispatchers.IO) {
            runCatching {
                val items = JSONArray(URL("https://epic.gsfc.nasa.gov/api/natural/latest").readText())
                if (items.length() == 0) null else {
                    val item = items.getJSONObject(0)
                    val image = item.getString("image")
                    val date = item.getString("date").substringBefore(" ")
                    val parts = date.split("-")
                    EarthCapture(
                        "https://epic.gsfc.nasa.gov/archive/natural/${parts[0]}/${parts[1]}/${parts[2]}/png/$image.png",
                        item.optString("date", "Latest available capture")
                    )
                }
            }.getOrNull()
        }
        earthCapture = capture
        earthUnavailable = capture == null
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
        when {
            fraction < 0.22f -> "East / ESE"
            fraction < 0.42f -> "South-East"
            fraction < 0.62f -> "South"
            fraction < 0.82f -> "South-West"
            else -> "West / WSW"
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF071C2D))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("EARTH • SUN • MOON", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Sky & Earth right now", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(cityName, color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = Color(0xFF15364A), shape = CircleShape) {
                    Text(if (isDay) "DAYLIGHT" else "NIGHT", color = Color(0xFFFFD27D), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().height(176.dp),
                contentAlignment = Alignment.Center
            ) {
                if (earthCapture != null) {
                    AsyncImage(
                        model = earthCapture!!.imageUrl,
                        contentDescription = "Latest available NASA EPIC full-disk Earth image showing the sunlit and night regions",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(168.dp).clip(CircleShape).background(Color(0xFF102D40))
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🌍", style = MaterialTheme.typography.displayLarge)
                        Text(if (earthUnavailable) "Latest Earth image unavailable" else "Loading latest Earth image…", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            earthCapture?.let {
                Text("NASA EPIC capture: ${it.capturedAt} UTC · latest available image, not a live video feed", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkyFact(Icons.Default.WbSunny, "Sun", sunDirection, Color(0xFFFFC66D), Modifier.weight(1f))
                SkyFact(Icons.Default.NightsStay, "Moon", "$moonPhase · Day $moonDay", Color(0xFFC9D8FF), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkyFact(Icons.Default.Cloud, "Weather", weather?.temperature ?: if (weatherUnavailable) "Unavailable" else "Loading…", Color(0xFF8BD7E8), Modifier.weight(1f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("CONDITIONS", color = Color(0xFF9FB2C1), style = MaterialTheme.typography.labelSmall)
                    Text(weather?.description ?: "—", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(weather?.let { "${it.humidity} · ${it.wind}" } ?: "Weather feed", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("SUNRISE", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(sunriseMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("SUNSET", color = Color(0xFF9FD8D0), style = MaterialTheme.typography.labelSmall)
                    Text(sunsetMillis?.let { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it)) } ?: "—", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Hijri date • $hijriDate", color = Color(0xFFB9C9D4), style = MaterialTheme.typography.labelSmall)
            Text("Moon phase/day is an estimate from a lunar-cycle model. Local moon sighting can differ; exact topocentric Moon position is not claimed.", color = Color(0xFF8FA8B8), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SkyFact(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF102D40)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Column(Modifier.weight(1f)) {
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
