package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HijriCalendarHelper
import com.example.data.model.IslamicEvent
import com.example.ui.viewmodel.MuslimUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import android.icu.util.IslamicCalendar
import android.icu.util.Calendar as IcuCalendar

@Composable
fun CalendarScreen(
    uiState: MuslimUiState,
    modifier: Modifier = Modifier
) {
    val hijriDate = uiState.currentHijriDate
    var selectedHijriYear by remember { mutableIntStateOf(hijriDate.year) }
    var selectedHijriMonth by remember { mutableIntStateOf((hijriDate.monthNumber - 1).coerceIn(0, 11)) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    val yearOptions = remember(hijriDate.year) { (hijriDate.year - 2..hijriDate.year + 70).toList() }
    val monthNames = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah")
    val monthCells = remember(selectedHijriYear, selectedHijriMonth) { buildHijriMonthCells(selectedHijriYear, selectedHijriMonth) }
    val cityTimeZone = remember(uiState.selectedCity) {
        val city = uiState.selectedCity
        city.timezoneId?.takeIf { it.isNotBlank() }?.let { TimeZone.getTimeZone(it) }
            ?: run {
                val offsetMinutes = (city.timezoneOffsetHours * 60.0).toInt()
                val sign = if (offsetMinutes >= 0) "+" else "-"
                val absoluteOffset = kotlin.math.abs(offsetMinutes)
                TimeZone.getTimeZone(
                    String.format(Locale.US, "GMT%s%02d:%02d", sign, absoluteOffset / 60, absoluteOffset % 60)
                )
            }
    }
    val gregorianFormatted = remember(hijriDate, uiState.prayerTimes?.date, cityTimeZone.id) {
        SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).apply {
            timeZone = cityTimeZone
        }.format(uiState.prayerTimes?.date ?: Date())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Text(
                text = "Islamic Hijri Calendar",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "التقويم الهجري • Lunar Islamic Date & Sacred Events",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Current Hijri Date Hero Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0F6E56), Color(0xFF074837))
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFD54F).copy(alpha = 0.2f),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NightsStay,
                                    contentDescription = "Moon",
                                    tint = Color(0xFFFFD54F),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "${hijriDate.day} ${hijriDate.monthName}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${hijriDate.year} AH",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD54F)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hijriDate.formattedArabic,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = gregorianFormatted,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD4EFE6)
                        )
                    }
                }
            }

            Text(
                text = "Hijri dates are calculated estimates and may differ by one day with local moon-sighting. Some event observances and practices vary across communities; follow trusted local scholarly guidance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Fasting Sunnah Info Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restaurant,
                            contentDescription = "Fasting",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = "Sunnah Fasting Days",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fasting is encouraged every Monday and Thursday, as well as the White Days (13th, 14th, 15th) of every Hijri month.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Important Islamic Holidays & Events",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Explore Hijri years", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Hijri and Gregorian dates together", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            OutlinedButton(onClick = { yearMenuExpanded = true }) { Text("$selectedHijriYear AH") }
                            DropdownMenu(expanded = yearMenuExpanded, onDismissRequest = { yearMenuExpanded = false }) {
                                yearOptions.forEach { year ->
                                    DropdownMenuItem(text = { Text("$year AH") }, onClick = { selectedHijriYear = year; yearMenuExpanded = false })
                                }
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(monthNames.size) { index ->
                            FilterChip(selected = selectedHijriMonth == index, onClick = { selectedHijriMonth = index }, label = { Text(monthNames[index], maxLines = 1) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                            Text(it, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    monthCells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { day ->
                                if (day == null) {
                                    Spacer(Modifier.weight(1f).aspectRatio(0.82f))
                                } else {
                                    Surface(
                                        modifier = Modifier.weight(1f).aspectRatio(0.82f),
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (selectedHijriYear == hijriDate.year && selectedHijriMonth == hijriDate.monthNumber - 1 && day.hijriDay == hijriDate.day) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    ) {
                                        Column(Modifier.fillMaxSize().padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text("${day.hijriDay}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(day.gregorianDay, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                }
                            }
                            repeat((7 - week.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Text("Calculated Hijri dates are planning estimates. Follow your local verified moon-sighting authority for religious observances.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(HijriCalendarHelper.ISLAMIC_EVENTS) { event ->
            IslamicEventCard(event = event)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun IslamicEventCard(event: IslamicEvent) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (event.isFastingDay) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Fasting",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = event.arabicName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(start = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${event.hijriDay}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Month ${event.hijriMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}


private data class HijriCalendarCell(val hijriDay: Int, val gregorianDay: String)

private fun buildHijriMonthCells(year: Int, month: Int): List<HijriCalendarCell?> {
    val calendar = IslamicCalendar(android.icu.util.TimeZone.getDefault(), Locale.getDefault())
    calendar.clear()
    calendar.set(year, month, 1)
    val leadingCells = (calendar.get(IcuCalendar.DAY_OF_WEEK) - IcuCalendar.SUNDAY).coerceIn(0, 6)
    val maxDay = calendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH).coerceIn(29, 30)
    val cells = MutableList<HijriCalendarCell?>(leadingCells) { null }
    for (day in 1..maxDay) {
        calendar.set(year, month, day)
        val gregorian = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(calendar.timeInMillis))
        cells.add(HijriCalendarCell(day, gregorian))
    }
    while (cells.size % 7 != 0) cells.add(null)
    return cells
}
