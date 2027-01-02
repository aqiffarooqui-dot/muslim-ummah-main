package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.support.SeasonalCalendarConfig
import com.example.data.support.SeasonalCalendarManager
import com.example.ui.viewmodel.MuslimUiState
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun AdminSeasonalSettingsScreen(uiState: MuslimUiState, modifier: Modifier = Modifier) {
    val config by SeasonalCalendarManager.config.collectAsState()
    val scope = rememberCoroutineScope()
    var startDate by remember(config) { mutableStateOf(config.ramadanStartDate) }
    var dayCount by remember(config) { mutableStateOf(config.ramadanDayCount.toString()) }
    var hijriAdjustment by remember(config) { mutableStateOf(config.hijriAdjustmentDays.toString()) }
    var timetableText by remember(config) {
        mutableStateOf(config.timetableOverrides.entries.joinToString("\n") { (date, times) -> "$date, ${times["sehri"].orEmpty()}, ${times["iftar"].orEmpty()}" })
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    if (!uiState.isAdmin) {
        Box(modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text("Verified admin access required.")
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Seasonal & Ramadan Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Manage dates and verified local timetable overrides. Changes sync to users through Firestore.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Ramadan calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Ramadan 1 start date (YYYY-MM-DD)") },
                        placeholder = { Text("2027-02-09") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(value = dayCount, onValueChange = { dayCount = it.filter(Char::isDigit).take(2) }, label = { Text("Number of fasting days (29 or 30)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = hijriAdjustment, onValueChange = { hijriAdjustment = it.filter { ch -> ch.isDigit() || ch == '-' }.take(2) }, label = { Text("Hijri date adjustment (-2 to +2 days)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Manual Suhoor / Iftar overrides", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("One date per line: YYYY-MM-DD, Sehri end, Iftar. Example: 2027-02-09, 05:31 AM, 06:02 PM. Leave blank to use calculated prayer times.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = timetableText, onValueChange = { timetableText = it }, modifier = Modifier.fillMaxWidth(), minLines = 5, maxLines = 12)
                    Text("Use timings verified by your local mosque / Ruet-e-Hilal authority. Overrides are shown to all users for matching dates.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Button(
                onClick = {
                    if (busy) return@Button
                    val days = dayCount.toIntOrNull()
                    val adjustment = hijriAdjustment.toIntOrNull()
                    val parsedStart = runCatching { if (startDate.isBlank()) null else LocalDate.parse(startDate.trim()) }.getOrNull()
                    val overrides = mutableMapOf<String, Map<String, String>>()
                    var invalidLine = false
                    timetableText.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                        val parts = line.split(",").map { it.trim() }
                        if (parts.size != 3 || runCatching { LocalDate.parse(parts[0]) }.isFailure) invalidLine = true
                        else overrides[parts[0]] = mapOf("sehri" to parts[1], "iftar" to parts[2])
                    }
                    if ((startDate.isNotBlank() && parsedStart == null) || days == null || days !in 29..30 || adjustment == null || adjustment !in -2..2 || invalidLine) {
                        status = "Check the date, day count, Hijri adjustment and timetable line format."
                        return@Button
                    }
                    busy = true
                    status = null
                    scope.launch {
                        val result = SeasonalCalendarManager.publish(
                            SeasonalCalendarConfig(startDate.trim(), days ?: 30, overrides, adjustment ?: 0)
                        )
                        busy = false
                        status = if (result.isSuccess) "Seasonal calendar published. Connected users will receive the updated data automatically." else result.exceptionOrNull()?.localizedMessage ?: "Could not publish seasonal settings."
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.CloudUpload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Publish seasonal settings")
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            if (config.updatedAtMillis > 0) {
                Text("Last published: ${java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(config.updatedAtMillis))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
