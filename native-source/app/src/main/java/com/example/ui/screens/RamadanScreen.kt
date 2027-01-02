package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.data.model.PrayerCalculator
import com.example.ui.viewmodel.MuslimUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import android.icu.util.IslamicCalendar
import android.icu.util.Calendar as IcuCalendar
import java.text.SimpleDateFormat
import java.util.Date

private data class RamadanDay(
    val dayNumber: Int,
    val date: LocalDate,
    val sehriEnds: String,
    val iftar: String,
    val fajrMillis: Long,
    val maghribMillis: Long
)

@Composable
fun RamadanScreen(
    uiState: MuslimUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("muslim_ummah_ramadan", android.content.Context.MODE_PRIVATE)
    }
    val seasonalConfig by com.example.data.support.SeasonalCalendarManager.config.collectAsState()
    val calculatedStart = remember(uiState.currentHijriDate.year, uiState.currentHijriDate.monthNumber, uiState.selectedCity) {
        nextRamadanStartDate(uiState)
    }
    val ramadanStart = remember(seasonalConfig.ramadanStartDate, calculatedStart) {
        runCatching { if (seasonalConfig.ramadanStartDate.isBlank()) calculatedStart else LocalDate.parse(seasonalConfig.ramadanStartDate) }.getOrDefault(calculatedStart)
    }
    val schedule = remember(uiState.selectedCity, uiState.calculationMethod, uiState.juristicMethod, ramadanStart, seasonalConfig.ramadanDayCount, seasonalConfig.timetableOverrides) {
        buildRamadanSchedule(uiState, ramadanStart, seasonalConfig.ramadanDayCount, seasonalConfig.timetableOverrides)
    }
    val completedFasts = remember(prefs) {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("completed_fasts", emptySet()) ?: emptySet())
        }
    }
    val taraweehNights = remember(prefs) {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("taraweeh_nights", emptySet()) ?: emptySet())
        }
    }
    val worshipNights = remember(prefs) {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("worship_nights", emptySet()) ?: emptySet())
        }
    }
    val dailyTasksDone = remember(prefs) {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("daily_tasks_done", emptySet()) ?: emptySet())
        }
    }
    var selectedSection by remember { mutableIntStateOf(0) }
    var selectedTrackerDay by remember { mutableIntStateOf(1) }
    val dailyTasks = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha", "Qur'an reading", "Dhikr", "Charity / good deed")
    var assetsText by remember(prefs) { mutableStateOf(prefs.getString("zakat_assets", "") ?: "") }
    var liabilitiesText by remember(prefs) { mutableStateOf(prefs.getString("zakat_liabilities", "") ?: "") }
    var nisabText by remember(prefs) { mutableStateOf(prefs.getString("zakat_nisab", "") ?: "") }

    val netWealth = (assetsText.toAmount() - liabilitiesText.toAmount()).coerceAtLeast(0.0)
    val nisab = nisabText.toAmount()
    val zakatDue = nisab > 0.0 && netWealth >= nisab
    val zakatAmount = if (zakatDue) netWealth * 0.025 else 0.0
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val selectedZone = remember(uiState.selectedCity) {
        runCatching {
            uiState.selectedCity.timezoneId?.takeIf { it.isNotBlank() }?.let { ZoneId.of(it) }
                ?: ZoneOffset.ofTotalSeconds((uiState.selectedCity.timezoneOffsetHours * 3600.0).toInt())
        }.getOrDefault(ZoneOffset.ofHoursMinutes(5, 30))
    }
    val todayInSelectedCity = remember(nowMillis, selectedZone) {
        Instant.ofEpochMilli(nowMillis).atZone(selectedZone).toLocalDate()
    }
    val countdownTarget = remember(nowMillis, todayInSelectedCity, schedule) {
        val today = schedule.firstOrNull { it.date == todayInSelectedCity }
        when {
            today != null && nowMillis < today.fajrMillis -> "Sehri ends" to today.fajrMillis
            today != null && nowMillis < today.maghribMillis -> "Iftar" to today.maghribMillis
            today != null -> schedule.firstOrNull { it.date == todayInSelectedCity.plusDays(1) }
                ?.let { "Next sehri ends" to it.fajrMillis }
            todayInSelectedCity.isBefore(schedule.first().date) -> "First sehri ends (estimated)" to (schedule.firstOrNull()?.fajrMillis ?: 0L)
            else -> null
        }
    }
    val countdownText = countdownTarget?.let { (_, target) ->
        val seconds = ((target - nowMillis).coerceAtLeast(0L) / 1000L)
        String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600L, (seconds % 3600L) / 60L, seconds % 60L)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("ramadan_screen"),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Ramadan", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                "Islamic calendar • ${uiState.currentHijriDate.formatted}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedSection,
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                listOf("Overview", "Timetable", "Trackers", "Duas", "Zakat").forEachIndexed { index, label ->
                    Tab(
                        selected = selectedSection == index,
                        onClick = { selectedSection = index },
                        text = { Text(label, fontWeight = if (selectedSection == index) FontWeight.Bold else FontWeight.Medium) }
                    )
                }
            }
        }

        if (selectedSection == 0) {
        item {
            val hijri = uiState.currentHijriDate
            val todayGregorian = LocalDate.now(selectedZone)
            val hijriMonthCalendar = remember(hijri.year, hijri.monthNumber, selectedZone) {
                IslamicCalendar(android.icu.util.TimeZone.getTimeZone(selectedZone.id), Locale.getDefault()).apply { clear(); set(hijri.year, hijri.monthNumber - 1, 1) }
            }
            val monthDays = hijriMonthCalendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH).coerceIn(29, 30)
            Card(
                modifier = Modifier.fillMaxWidth().testTag("ramadan_hijri_calendar"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF102F35))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("LUNAR CALENDAR", color = Color(0xFF9EDBCB), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("${hijri.monthName} ${hijri.year} AH", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(hijri.arabicMonthName, color = Color(0xFFFFD27D), style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E4C4A)) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("MOON DATE", color = Color(0xFF9EDBCB), style = MaterialTheme.typography.labelSmall)
                                Text("${hijri.day}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Text("Gregorian: ${todayGregorian.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH))}", color = Color(0xFFC7D9D5), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").forEach {
                            Text(it, modifier = Modifier.weight(1f), color = Color(0xFF9EDBCB), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
                        }
                    }
                    val firstWeekdayOffset = (hijriMonthCalendar.get(IcuCalendar.DAY_OF_WEEK) - IcuCalendar.MONDAY + 7) % 7
                    (0 until 6).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (0..6).forEach { weekday ->
                                val day = week * 7 + weekday - firstWeekdayOffset + 1
                                val isToday = day == hijri.day
                                val gregorianDay = if (day in 1..monthDays) {
                                    hijriMonthCalendar.set(hijri.year, hijri.monthNumber - 1, day)
                                    SimpleDateFormat("d", Locale.ENGLISH).format(Date(hijriMonthCalendar.timeInMillis))
                                } else ""
                                Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                                    if (day in 1..monthDays) Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isToday) Color(0xFFFFD27D) else Color(0xFF1B4146)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("$day", color = if (isToday) Color(0xFF17352F) else Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium)
                                                Text(gregorianDay, color = if (isToday) Color(0xFF17352F) else Color(0xFFB7CBC7), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text("Dates are calculated estimates. The official Islamic date may differ with verified local moon sighting.", color = Color(0xFFB7CBC7), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("ramadan_hero_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NightsStay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("RAMADAN • ${uiState.currentHijriDate.year} AH PLANNING", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("${schedule.first().date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))} – ${schedule.last().date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Planning dates are calculated from the selected Hijri calendar unless an administrator publishes a verified local start date and timetable. The first fast may differ with local crescent sighting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f))
                    Text("Timings calculated for ${uiState.selectedCity.name}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Method: ${uiState.calculationMethod.title} • Asr: ${uiState.juristicMethod.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(countdownTarget?.first ?: "Ramadan schedule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(countdownText ?: "Calendar available", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (todayInSelectedCity.isBefore(schedule.first().date)) "Countdown is to the first planned fasting-day Fajr."
                        else "Countdown uses the selected city's calculated Fajr and Maghrib times.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        }

        if (selectedSection == 1) {
        item {
            SectionHeading("Suhoor & Iftar timetable", "Daily Fajr and Maghrib estimates for the selected location.")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                schedule.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { day ->
                            Card(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = if (day.dayNumber % 2 == 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("DAY ${day.dayNumber}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                        Text(day.date.format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("SEHRI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(day.sehriEnds, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("IFTAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(day.iftar, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        }

        if (selectedSection == 2) {
        item {
            SectionHeading("My fasting tracker", "Saved privately on this device. Mark a fast only after the day is complete.")
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), border = CardDefaults.outlinedCardBorder()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${completedFasts.size} of 30 fasts marked complete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val fastProgress by androidx.compose.animation.core.animateFloatAsState(completedFasts.size / 30f, animationSpec = androidx.compose.animation.core.tween(600), label = "fasting_progress")
                    LinearProgressIndicator(progress = { fastProgress }, modifier = Modifier.fillMaxWidth().height(8.dp), color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { selectedTrackerDay = (selectedTrackerDay - 1).coerceAtLeast(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Day $selectedTrackerDay", fontWeight = FontWeight.SemiBold)
                            Text(schedule[selectedTrackerDay - 1].date.format(dateFormatter), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { selectedTrackerDay = (selectedTrackerDay + 1).coerceAtMost(30) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                        }
                    }
                    val fastKey = schedule[selectedTrackerDay - 1].date.toString()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = fastKey in completedFasts,
                            onCheckedChange = { checked ->
                                if (checked) completedFasts.add(fastKey) else completedFasts.remove(fastKey)
                                prefs.edit().putStringSet("completed_fasts", completedFasts.toSet()).apply()
                            }
                        )
                        Text("Mark this fast as complete", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            SectionHeading("Daily Salah & good deeds", "A private day-by-day checklist saved on this device.")
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { selectedTrackerDay = (selectedTrackerDay - 1).coerceAtLeast(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Ramadan day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Ramadan day $selectedTrackerDay", fontWeight = FontWeight.Bold)
                            Text(schedule[selectedTrackerDay - 1].date.format(dateFormatter), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { selectedTrackerDay = (selectedTrackerDay + 1).coerceAtMost(30) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Ramadan day")
                        }
                    }
                    dailyTasks.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { task ->
                                val key = "$selectedTrackerDay:$task"
                                Surface(Modifier.weight(1f), shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.surface) {
                                    Row(Modifier.padding(end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = key in dailyTasksDone,
                                            onCheckedChange = { checked ->
                                                if (checked) dailyTasksDone.add(key) else dailyTasksDone.remove(key)
                                                prefs.edit().putStringSet("daily_tasks_done", dailyTasksDone.toSet()).apply()
                                            }
                                        )
                                        Text(task, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Text(
                        "These are personal reminders, not a judgement of worship or a replacement for your own religious guidance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SectionHeading("Taraweeh & last ten nights", "A personal checklist, not a prescribed number of rak'ahs or a religious ruling.")
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Taraweeh log", fontWeight = FontWeight.Bold)
                    val taraweehKey = selectedTrackerDay.toString()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = taraweehKey in taraweehNights,
                            onCheckedChange = { checked ->
                                if (checked) taraweehNights.add(taraweehKey) else taraweehNights.remove(taraweehKey)
                                prefs.edit().putStringSet("taraweeh_nights", taraweehNights.toSet()).apply()
                            }
                        )
                        Text("Night $selectedTrackerDay completed", style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Text("Last ten nights reflection", fontWeight = FontWeight.Bold)
                    Text("Tick a night after your worship and reflection. Laylat al-Qadr is sought throughout the last ten nights, especially the odd nights; do not treat a single date as guaranteed.")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (21..25).forEach { night ->
                            FilterChip(
                                selected = night.toString() in worshipNights,
                                onClick = {
                                    val key = night.toString()
                                    if (key in worshipNights) worshipNights.remove(key) else worshipNights.add(key)
                                    prefs.edit().putStringSet("worship_nights", worshipNights.toSet()).apply()
                                },
                                label = { Text(night.toString()) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (26..30).forEach { night ->
                            FilterChip(
                                selected = night.toString() in worshipNights,
                                onClick = {
                                    val key = night.toString()
                                    if (key in worshipNights) worshipNights.remove(key) else worshipNights.add(key)
                                    prefs.edit().putStringSet("worship_nights", worshipNights.toSet()).apply()
                                },
                                label = { Text(night.toString()) }
                            )
                        }
                    }
                }
            }
        }

        }

        if (selectedSection == 3) {
        item {
            SectionHeading("Ramadan duas", "Authentic wording with references; no fixed spoken formula is required for the intention to fast.")
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("At Iftar", fontWeight = FontWeight.Bold)
                    Text("ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ", style = MaterialTheme.typography.titleMedium)
                    Text("The thirst has gone, the veins are moistened, and the reward is confirmed, if Allah wills.", style = MaterialTheme.typography.bodyMedium)
                    Text("Reference: Sunan Abi Dawud 2357", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("A Qur'anic supplication", fontWeight = FontWeight.Bold)
                    Text("رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ", style = MaterialTheme.typography.titleMedium)
                    Text("Our Lord, grant us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.")
                    Text("Reference: Qur'an 2:201", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Fasting intention is in the heart. This app does not prescribe a compulsory verbal niyyah or a special fixed suhoor dua.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        }

        if (selectedSection == 4) {
        item {
            SectionHeading("Zakat planner", "A planning aid only. Enter your own current nisab threshold and eligible assets.")
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = assetsText,
                        onValueChange = { assetsText = it.filter { ch -> ch.isDigit() || ch == '.' }; prefs.edit().putString("zakat_assets", assetsText).apply() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Eligible zakatable assets (₹)") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = liabilitiesText,
                        onValueChange = { liabilitiesText = it.filter { ch -> ch.isDigit() || ch == '.' }; prefs.edit().putString("zakat_liabilities", liabilitiesText).apply() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Short-term eligible liabilities (₹)") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = nisabText,
                        onValueChange = { nisabText = it.filter { ch -> ch.isDigit() || ch == '.' }; prefs.edit().putString("zakat_nisab", nisabText).apply() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Current nisab threshold (₹) — enter manually") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        singleLine = true
                    )
                    HorizontalDivider()
                    Text("Net entered amount: ₹${netWealth.formatIndian()}", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (nisab <= 0.0) "Enter a current nisab value to check the estimate."
                        else if (zakatDue) "Indicative 2.5% calculation: ₹${zakatAmount.formatIndian()}"
                        else "Entered net amount is below the nisab value supplied.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "This estimate does not determine which assets, debts, business stock, gold/silver, or zakat year apply to your circumstances. Confirm eligibility, hawl and calculation with a qualified scholar. Nisab changes with market prices; no live market value is assumed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Prayer times are calculated from the selected city, calculation method and Asr setting. Fajr is used as the suhoor cut-off and Maghrib as the iftar time. Local mosques may apply precautionary adjustments; follow your trusted local timetable. All 2027 dates remain provisional until the local moon sighting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun buildRamadanSchedule(
    uiState: MuslimUiState,
    startDate: LocalDate,
    dayCount: Int,
    overrides: Map<String, Map<String, String>>
): List<RamadanDay> {
    val zone = runCatching {
        uiState.selectedCity.timezoneId?.takeIf { it.isNotBlank() }?.let { ZoneId.of(it) }
            ?: ZoneOffset.ofTotalSeconds((uiState.selectedCity.timezoneOffsetHours * 3600.0).toInt())
    }.getOrDefault(ZoneOffset.ofHoursMinutes(5, 30))
    return (0 until dayCount.coerceIn(29, 30)).map { index ->
        val date = startDate.plusDays(index.toLong())
        val localNoon = date.atTime(12, 0).atZone(zone)
        val calendar = Calendar.getInstance(TimeZone.getTimeZone(zone)).apply {
            clear()
            set(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0, 0)
        }
        val offsetHours = zone.rules.getOffset(localNoon.toInstant()).totalSeconds / 3600.0
        val times = PrayerCalculator.calculateTimes(
            calendar = calendar,
            latitude = uiState.selectedCity.latitude,
            longitude = uiState.selectedCity.longitude,
            timezoneOffsetHours = offsetHours,
            method = uiState.calculationMethod,
            juristic = uiState.juristicMethod,
            nowMillis = localNoon.toInstant().toEpochMilli(),
            timezoneId = zone.id
        )
        val override = overrides[date.toString()]
        val sehriText = override?.get("sehri")?.takeIf { it.isNotBlank() } ?: times.fajr.timeString
        val iftarText = override?.get("iftar")?.takeIf { it.isNotBlank() } ?: times.maghrib.timeString
        val sehriMillis = parseRamadanOverrideMillis(date, sehriText, zone) ?: times.fajr.timeMillis
        val iftarMillis = parseRamadanOverrideMillis(date, iftarText, zone) ?: times.maghrib.timeMillis
        RamadanDay(index + 1, date, sehriText, iftarText, sehriMillis, iftarMillis)
    }
}

private fun String.toAmount(): Double = toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
private fun Double.formatIndian(): String = String.format(Locale("en", "IN"), "%,.2f", this)


private fun nextRamadanStartDate(uiState: MuslimUiState): LocalDate {
    val zone = runCatching {
        uiState.selectedCity.timezoneId?.takeIf { it.isNotBlank() }?.let { ZoneId.of(it) }
            ?: ZoneOffset.ofTotalSeconds((uiState.selectedCity.timezoneOffsetHours * 3600.0).toInt())
    }.getOrDefault(ZoneOffset.ofHoursMinutes(5, 30))
    val current = uiState.currentHijriDate
    val year = if (current.monthNumber >= 9) current.year + 1 else current.year
    val calendar = IslamicCalendar(android.icu.util.TimeZone.getTimeZone(zone.id), Locale.getDefault())
    calendar.clear()
    calendar.set(year, 8, 1)
    return Instant.ofEpochMilli(calendar.timeInMillis).atZone(zone).toLocalDate()
}


private fun parseRamadanOverrideMillis(date: LocalDate, value: String, zone: ZoneId): Long? {
    val formats = listOf(
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH)
    )
    val time = formats.firstNotNullOfOrNull { formatter ->
        runCatching { java.time.LocalTime.parse(value.trim().uppercase(Locale.ENGLISH), formatter) }.getOrNull()
    } ?: return null
    return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}
