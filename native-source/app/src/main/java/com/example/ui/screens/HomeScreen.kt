package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CityLocation
import com.example.data.model.PrayerCalculator
import com.example.data.model.PrayerTime
import com.example.ui.viewmodel.MuslimUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: MuslimUiState,
    onNavigate: (String) -> Unit,
    onTogglePrayer: (String) -> Unit,
    onSelectCity: (CityLocation) -> Unit,
    onRequestLocation: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    notificationCount: Int = 0,
    modifier: Modifier = Modifier
) {
    var showCityDialog by remember { mutableStateOf(false) }

    val prayersList = uiState.prayerTimes?.allList ?: emptyList()
    var trackerNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { trackerNow = System.currentTimeMillis(); kotlinx.coroutines.delay(30_000L) } }
    val todayFormatted = remember {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_scroll"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Status Message Banner (Toast/Alert)
        if (uiState.statusMessage != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Top App Bar Greeting, User Account & Location
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Assalamu Alaikum",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = uiState.currentHijriDate.formatted,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = todayFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.isAdmin) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(shape = RoundedCornerShape(7.dp), color = Color(0xFFFFD54F)) {
                                Text("ADMIN CONSOLE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), fontWeight = FontWeight.ExtraBold, color = Color(0xFF19362E), modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                            }
                        }
                    }

                    // Account, notifications and location
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.appFeatures.firstOrNull { it.id == "notifications" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
                        Box {
                            IconButton(onClick = onOpenNotifications, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = MaterialTheme.colorScheme.primary)
                            }
                            if (notificationCount > 0) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp)
                                        .size(9.dp).clip(CircleShape).background(Color(0xFFE53935))
                                )
                            }
                        }
                        }

                        Surface(
                            onClick = onOpenAuth,
                            shape = CircleShape,
                            color = if (uiState.isAdmin) Color(0xFFFFD54F).copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_user_account_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (uiState.isAdmin) {
                                    Text(text = "👑", fontSize = 16.sp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "Profile",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Location Button
                        Surface(
                            onClick = { showCityDialog = true },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("location_selector_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Location",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = uiState.selectedCity.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 78.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Premium Upgrade Banner (if not premium)
        if (!uiState.isPremium) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clickable { onOpenPaywall() }
                        .testTag("home_upgrade_premium_banner"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = "Upgrade",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Upgrade to Muslim Ummah Premium",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Premium Themes • Qada Tracker • Tasbih Tools",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Go",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Hero Prayer Countdown Card
        item {
            val prayerTimes = uiState.prayerTimes
            val nextPrayer = prayerTimes?.nextPrayer
            val remainingMillis = prayerTimes?.timeRemainingMillis ?: 0L

            val hours = (remainingMillis / (1000 * 60 * 60)).coerceAtLeast(0)
            val minutes = ((remainingMillis % (1000 * 60 * 60)) / (1000 * 60)).coerceAtLeast(0)
            val seconds = ((remainingMillis % (1000 * 60)) / 1000).coerceAtLeast(0)
            val countdownStr = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("prayer_countdown_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0F6E56),
                                    Color(0xFF084B3A)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "NEXT PRAYER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD4EFE6),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = nextPrayer?.name ?: "Fajr",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = nextPrayer?.arabicName ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFFD54F)
                                )
                            }

                            // Big Countdown
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-$countdownStr",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFD54F)
                                )
                                Text(
                                    text = nextPrayer?.timeString ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Progress Indicator
                        LinearProgressIndicator(
                            progress = { prayerTimes?.progressFraction ?: 0.5f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFFFFD54F),
                            trackColor = Color.White.copy(alpha = 0.2f),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Prayer Times Row
                        LazyRow(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(prayersList) { prayer ->
                                PrayerTimeMiniChip(
                                    prayer = prayer,
                                    isNext = prayer.isNext,
                                    isCurrent = prayer.isCurrent
                                )
                            }
                        }
                    }
                }
            }
        }

        val earthSkyStatus = uiState.appFeatures.firstOrNull { it.id == "earth_sky" }?.status
        if (earthSkyStatus != com.example.data.feature.FeatureStatus.HIDDEN) {
            item {
                if (earthSkyStatus == null || earthSkyStatus == com.example.data.feature.FeatureStatus.ENABLED) {
                    SkyGlobeCard(cityName = uiState.selectedCity.name, latitude = uiState.selectedCity.latitude, longitude = uiState.selectedCity.longitude, sunriseMillis = uiState.prayerTimes?.sunrise?.timeMillis, sunsetMillis = uiState.prayerTimes?.maghrib?.timeMillis, hijriDate = uiState.currentHijriDate.formatted)
                } else {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Earth, Sun & Moon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(if (earthSkyStatus == com.example.data.feature.FeatureStatus.COMING_SOON) "COMING SOON" else "TEMPORARILY UNAVAILABLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }

        // Continue Reading & AI Assistant Quick Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                // Muslim Ummah AI Quick Banner
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate("ai_assistant") },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "✨", fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Ask Muslim Ummah AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Source-aware Islamic guidance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Ask AI", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.appFeatures.firstOrNull { it.id == "hadith" }?.status == com.example.data.feature.FeatureStatus.ENABLED &&
                    uiState.appFeatures.firstOrNull { it.id == "hadith_continue" }?.status != com.example.data.feature.FeatureStatus.HIDDEN &&
                    uiState.appFeatures.firstOrNull { it.id == "hadith_continue" }?.status != com.example.data.feature.FeatureStatus.DISABLED &&
                    uiState.appFeatures.firstOrNull { it.id == "hadith_continue" }?.status != com.example.data.feature.FeatureStatus.COMING_SOON) {
                // Continue Hadith
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate("hadith") },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LibraryBooks, contentDescription = "Hadith", tint = Color(0xFFE65100), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Continue Hadith", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.lastHadithPosition?.bookName ?: "Sahih al-Bukhari",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.lastHadithPosition?.hadithNumber ?: "Hadith 1",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }

            }
        }

        // Islamic Essentials always lists every feature; status is shown on open.
        item {
            val actions = listOf(
                Triple("qibla", "Qibla Compass", "${uiState.distanceToKaabaKm.toInt()} km to Kaaba") to Icons.Default.Explore,
                Triple("calendar", "Hijri Calendar", "Islamic dates & events") to Icons.Default.CalendarMonth,
                Triple("tasbih", "Digital Tasbih", "${uiState.tasbihCount}/${uiState.tasbihTarget} Dhikr") to Icons.Default.RadioButtonChecked,
                Triple("duas", "Duas & Azkar", "Hisn al-Muslim") to Icons.Default.VolunteerActivism,
                Triple("names", "99 Names", "Asma’ul Husna") to Icons.Default.Star,
                Triple("quran", "Quran", "Reading and recitation") to Icons.Default.MenuBook,
                Triple("hadith", "Hadith Library", "Bukhari, Muslim & Sunan") to Icons.Default.LibraryBooks,
                Triple("qada", "Qada Tracker", "Missed Salah and fasting") to Icons.Default.Restaurant,
                Triple("ramadan", "Ramadan", "Calendar, timetable and tracker") to Icons.Default.NightsStay,
                Triple("prayer", "Prayer Times", "Daily Salah schedule") to Icons.Default.AccessTime,
                Triple("ai", "Muslim Ummah AI", "Islamic learning companion") to Icons.Default.AutoAwesome,
                Triple("journey", "My Journey", "Your worship milestones") to Icons.Default.Timeline,
                Triple("settings", "Settings", "App preferences and account") to Icons.Default.Settings
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Islamic Essentials", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                actions.filter { (details, _) ->
                    val id = when (details.first) { "qada" -> "qada"; "journey" -> "journey"; "prayer" -> "prayer_times"; else -> details.first }
                    uiState.appFeatures.firstOrNull { it.id == id }?.status != com.example.data.feature.FeatureStatus.HIDDEN
                }.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { (details, icon) ->
                            val (route, title, subtitle) = details
                            val featureId = when (route) { "qada" -> "qada"; "journey" -> "journey"; "prayer" -> "prayer_times"; else -> route }
                            val featureStatus = uiState.appFeatures.firstOrNull { it.id == featureId }?.status
                            val statusLabel = when (featureStatus) {
                                com.example.data.feature.FeatureStatus.COMING_SOON -> " • COMING SOON"
                                com.example.data.feature.FeatureStatus.DISABLED -> " • TEMPORARILY UNAVAILABLE"
                                else -> ""
                            }
                            val accent = when (route) {
                                "qibla" -> Color(0xFF168B78)
                                "calendar" -> Color(0xFF5C6BC0)
                                "tasbih" -> Color(0xFF00897B)
                                "duas" -> Color(0xFF8E44AD)
                                "names" -> Color(0xFFE58A22)
                                "hadith" -> Color(0xFF1976D2)
                                "qada" -> Color(0xFF00897B)
                                "ai" -> Color(0xFF7E57C2)
                                else -> Color(0xFF388E3C)
                            }
                            QuickActionCard(title = title, subtitle = subtitle + statusLabel, icon = icon, accentColor = accent, modifier = Modifier.weight(1f), onClick = {
                                onNavigate(when (route) { "qada" -> "fasting_qada"; "ai" -> "ai_assistant"; "journey" -> "my_journey"; else -> route })
                            })
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (uiState.isAdmin) QuickActionCard(title = "👑 Super Admin Console", subtitle = "Manage Users, Subscriptions & Analytics", icon = Icons.Default.AdminPanelSettings, accentColor = MaterialTheme.colorScheme.secondary, modifier = Modifier.fillMaxWidth(), onClick = { onNavigate("admin") })
            }
        }
        // Daily Hadith Card (Prophetic Wisdom)
        if (uiState.appFeatures.firstOrNull { it.id == "hadith" }?.status != com.example.data.feature.FeatureStatus.HIDDEN &&
            uiState.appFeatures.firstOrNull { it.id == "daily_hadith" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clickable { onNavigate("hadith") },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MenuBook, contentDescription = "Hadith", tint = Color(0xFF00796B), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Hadith of the Day",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00796B)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFE0F2F1)
                        ) {
                            Text(
                                text = "Sahih",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00796B),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "\"Actions are judged by intentions, and every person will get the reward according to what he has intended.\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Sahih al-Bukhari • Narrated by 'Umar bin Al-Khattab (رضي الله عنه)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        }
        // Daily prayer tracker with elapsed unchecked prayers clearly marked as missed.
        item {
            val tracker = uiState.prayerTracker
            val entries = listOf(
                Triple("Fajr", "الفجر", uiState.prayerTimes?.fajr?.timeMillis ?: 0L) to tracker.fajrDone,
                Triple("Dhuhr", "الظهر", uiState.prayerTimes?.dhuhr?.timeMillis ?: 0L) to tracker.dhuhrDone,
                Triple("Asr", "العصر", uiState.prayerTimes?.asr?.timeMillis ?: 0L) to tracker.asrDone,
                Triple("Maghrib", "المغرب", uiState.prayerTimes?.maghrib?.timeMillis ?: 0L) to tracker.maghribDone,
                Triple("Isha", "العشاء", uiState.prayerTimes?.isha?.timeMillis ?: 0L) to tracker.ishaDone
            )
            val completed = entries.count { it.second }
            val missed = entries.count { !it.second && it.first.third > 0L && trackerNow > it.first.third }
            val progress by androidx.compose.animation.core.animateFloatAsState(completed / 5f, animationSpec = androidx.compose.animation.core.tween(650), label = "daily_prayer_progress")
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("prayer_tracker_card"), shape = RoundedCornerShape(24.dp), border = CardDefaults.outlinedCardBorder()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Daily Prayer Tracker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("$completed of 5 completed • $missed missed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary) }
                        }
                    }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                    entries.forEach { (prayer, done) ->
                        val (name, arabic, timeMillis) = prayer
                        val missedPrayer = !done && timeMillis > 0L && trackerNow > timeMillis
                        val time = uiState.prayerTimes?.allList?.firstOrNull { it.name.equals(name, true) }?.timeString ?: "—"
                        PrayerCheckItem(name, arabic, time, done, if (done) "COMPLETED" else if (missedPrayer) "MISSED" else "UPCOMING") { onTogglePrayer(name) }
                    }
                    Text("Unchecked prayers automatically show as missed after their time passes. You can still update the tracker manually.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    // City Selector Dialog
    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text(text = "Select City for Prayer Times") },
            text = {
                Column {
                    Button(
                        onClick = {
                            onRequestLocation()
                            showCityDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("use_device_gps_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.MyLocation, contentDescription = "GPS")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Use Current Device Location (GPS)")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Or choose Indian metro / holy city:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    ) {
                        items(PrayerCalculator.POPULAR_CITIES) { city ->
                        val isSelected = city.name == uiState.selectedCity.name
                        Surface(
                            onClick = {
                                onSelectCity(city)
                                showCityDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = city.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = city.country,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun PrayerTimeMiniChip(
    prayer: PrayerTime,
    isNext: Boolean,
    isCurrent: Boolean
) {
    val bgColor = when {
        isNext -> Color(0xFFFFD54F)
        isCurrent -> Color.White.copy(alpha = 0.25f)
        else -> Color.Transparent
    }
    val textColor = when {
        isNext -> Color(0xFF1B3B32)
        else -> Color.White
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = prayer.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isNext || isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
        Text(
            text = prayer.timeString.replace(" AM", "").replace(" PM", ""),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = accentColor.copy(alpha = 0.075f)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 82.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PrayerCheckItem(
    name: String,
    arabic: String,
    time: String,
    isDone: Boolean,
    status: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = isDone,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("prayer_check_$name")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = time,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = arabic, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = when (status) { "COMPLETED" -> Color(0xFFDCF4E8); "MISSED" -> Color(0xFFFFE3E0); else -> MaterialTheme.colorScheme.surfaceVariant }
            ) {
                Text(status, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    color = when (status) { "COMPLETED" -> Color(0xFF176B45); "MISSED" -> Color(0xFFB3261E); else -> MaterialTheme.colorScheme.onSurfaceVariant })
            }
        }
    }
}
