package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.app.NotificationManagerCompat
import com.example.data.model.CalculationMethod
import com.example.data.model.CityLocation
import com.example.data.model.JuristicMethod
import com.example.data.model.PrayerCalculator
import com.example.data.model.QuranTranslationLanguage
import com.example.ui.theme.AppThemeType
import com.example.ui.viewmodel.MuslimUiState
import com.example.BuildConfig
import com.example.data.sync.AppUpdateManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    uiState: MuslimUiState,
    onSelectCity: (CityLocation) -> Unit,
    onSetMethod: (CalculationMethod) -> Unit,
    onSetJuristic: (JuristicMethod) -> Unit,
    onSetTheme: (AppThemeType) -> Unit = {},
    onOpenAuth: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    onSelectReciter: (String) -> Unit = {},
    onSelectAdhan: (String) -> Unit = {},
    onSetPrayerNotifications: (Boolean) -> Unit = {},
    onSetDailyReminders: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onSetTahajjudReminder: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCityDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showJuristicDialog by remember { mutableStateOf(false) }
    var showReciterDialog by remember { mutableStateOf(false) }
    var showAdhanDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showReleaseNotesDialog by remember { mutableStateOf(false) }

    // Notification preferences persist across screen recreation and device restarts.
    val context = LocalContext.current
    val notificationPrefs = remember(context) {
        context.getSharedPreferences("muslim_ummah_prayer", android.content.Context.MODE_PRIVATE)
    }
    var prayerNotifsEnabled by remember { mutableStateOf(notificationPrefs.getBoolean("prayer_notifications_enabled", true)) }
    var dailyQuranReminder by remember { mutableStateOf(false) }
    var dailyHadithReminder by remember { mutableStateOf(notificationPrefs.getBoolean("daily_hadith_reminder_enabled", true)) }
    var dailyDuaReminder by remember { mutableStateOf(notificationPrefs.getBoolean("daily_dua_reminder_enabled", true)) }
    var tahajjudReminder by remember { mutableStateOf(notificationPrefs.getBoolean("tahajjud_reminder_enabled", false)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationStatusRevision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notificationStatusRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val appNotificationsAllowed = remember(context, notificationStatusRevision) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val prayerChannelImportance = remember(context, notificationStatusRevision) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.getNotificationChannel("channel_prayer_times")?.importance
        } else null
    }
    val fcmChannelImportance = remember(context, notificationStatusRevision) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.getNotificationChannel("muslim_ummah_updates")?.importance
        } else null
    }
    val reminderChannelImportance = remember(context, notificationStatusRevision) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.getNotificationChannel("channel_daily_reminders")?.importance
        } else null
    }

    val recitersList = listOf(
        "Sheikh Mishary Rashid Alafasy",
        "Sheikh Abdul Basit Abdul Samad",
        "Sheikh Abdur-Rahman As-Sudais",
        "Sheikh Saud Ash-Shuraim",
        "Sheikh Saad Al-Ghamdi"
    )

    val adhanList = listOf(
        "Makkah Al-Mukarramah Adhan",
        "Madinah Al-Munawwarah Adhan",
        "Al-Aqsa Mosque (Jerusalem) Adhan",
        "Cairo Al-Azhar Historic Adhan"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Text(
                text = "Settings & Preferences",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Personalize your Muslim Ummah experience",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Appearance & Themes (Section 13)
        item {
            SettingsCategoryHeader(title = "Appearance & Themes", icon = Icons.Default.Palette)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Visual Theme",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose your preferred aesthetic palette",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(AppThemeType.values()) { theme ->
                            val isSelected = uiState.currentTheme == theme
                            Surface(
                                onClick = {
                                    if (theme.isPremium && !uiState.isPremium) {
                                        onOpenPaywall()
                                    } else {
                                        onSetTheme(theme)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = theme.primaryColor,
                                        modifier = Modifier.size(16.dp)
                                    ) {}
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = theme.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (theme.isPremium) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = "👑", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Account & Subscription Status
        item {
            SettingsCategoryHeader(title = "Account & Subscription", icon = Icons.Default.AccountCircle)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = uiState.currentUser?.displayName ?: "Guest User",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = uiState.currentUser?.email ?: "Not signed in",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (uiState.isPremium) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (uiState.isPremium) "👑 PRO ACTIVE" else "FREE TIER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isPremium) Color(0xFFC5A059) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAuth,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Manage Account")
                        }
                        OutlinedButton(
                            onClick = onRestorePurchases,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restore Purchases")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Prayer Timing & Juristic Options
        item {
            SettingsCategoryHeader(title = "Prayer Calculation", icon = Icons.Default.AccessTime)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column {
                    SettingsRowItem(
                        title = "Location",
                        subtitle = "${uiState.selectedCity.name}, ${uiState.selectedCity.country}",
                        icon = Icons.Default.LocationOn,
                        onClick = { showCityDialog = true }
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsRowItem(
                        title = "Calculation Method",
                        subtitle = uiState.calculationMethod.title,
                        icon = Icons.Default.Calculate,
                        onClick = { showMethodDialog = true }
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsRowItem(
                        title = "Asr Juristic Rule",
                        subtitle = uiState.juristicMethod.title,
                        icon = Icons.Default.Balance,
                        onClick = { showJuristicDialog = true }
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsRowItem(
                        title = "Adhan Voice",
                        subtitle = uiState.selectedAdhanSound,
                        icon = Icons.Default.NotificationsActive,
                        onClick = { showAdhanDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Notification Preferences
        item {
            SettingsCategoryHeader(title = "Notifications & Reminders", icon = Icons.Default.Notifications)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    NotificationToggleRow(
                        title = "Prayer Adhan Notifications",
                        subtitle = "Alert at Fajr, Dhuhr, Asr, Maghrib, Isha",
                        checked = prayerNotifsEnabled,
                        onCheckedChange = { prayerNotifsEnabled = it; onSetPrayerNotifications(it) }
                    )
                    TextButton(
                        onClick = {
                            val intent = android.content.Intent(
                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                            ).putExtra(
                                android.provider.Settings.EXTRA_APP_PACKAGE,
                                context.packageName
                            )
                            runCatching { context.startActivity(intent) }.onFailure {
                                val appDetailsIntent = android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(appDetailsIntent) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Android notification & channel settings")
                    }
                    Text(
                        text = buildString {
                            append(if (appNotificationsAllowed) "App notifications: allowed" else "App notifications: BLOCKED")
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                append("\nPrayer channel: ")
                                append(if (prayerChannelImportance == null) "not created" else if (prayerChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE) "blocked" else "enabled")
                                append("\nMessage updates channel: ")
                                append(if (fcmChannelImportance == null) "not created yet" else if (fcmChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE) "blocked" else "enabled")
                                append("\nDaily reminders channel: ")
                                append(if (reminderChannelImportance == null) "not created yet" else if (reminderChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE) "blocked" else "enabled")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!appNotificationsAllowed ||
                            prayerChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE ||
                            fcmChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE ||
                            reminderChannelImportance == android.app.NotificationManager.IMPORTANCE_NONE
                        ) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
                        val exactAllowed = alarmManager?.canScheduleExactAlarms() == true
                        Text(
                            text = if (exactAllowed) {
                                "Precise prayer alarm access is enabled."
                            } else {
                                "For more punctual prayer alerts, allow Alarms & reminders access in Android settings. Without it, Android may delay alerts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                        if (!exactAllowed) {
                            TextButton(
                                onClick = {
                                    val intent = android.content.Intent(
                                        android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        android.net.Uri.parse("package:${context.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                }
                            ) {
                                Text("Allow precise prayer alerts")
                            }
                        }
                    }
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                    NotificationToggleRow(
                        title = "Daily Quran Ayah Reminder",
                        subtitle = "Coming Soon — Quran content is being verified.",
                        checked = false,
                        onCheckedChange = {},
                        enabled = false
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                    NotificationToggleRow(
                        title = "Daily Hadith Reminder",
                        subtitle = "A short daily reminder with a cited source.",
                        checked = dailyHadithReminder,
                        onCheckedChange = { dailyHadithReminder = it; onSetDailyReminders(dailyQuranReminder, it, dailyDuaReminder) }
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                    NotificationToggleRow(
                        title = "Daily Dua Reminder",
                        subtitle = "Daily dhikr and supplication reminder",
                        checked = dailyDuaReminder,
                        onCheckedChange = { dailyDuaReminder = it; onSetDailyReminders(dailyQuranReminder, dailyHadithReminder, it) }
                    )
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                    NotificationToggleRow(
                        title = "Tahajjud & Night Vigil Reminder",
                        subtitle = "Pre-Fajr wake up notification",
                        checked = tahajjudReminder,
                        onCheckedChange = { tahajjudReminder = it; onSetTahajjudReminder(it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Quran audio controls remain visible as a clear Coming Soon status,
        // but cannot launch incomplete recitation flows while the Quran tab is disabled.
        item {
            SettingsCategoryHeader(title = "Quran & Audio Recitation", icon = Icons.Default.RecordVoiceOver)
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Quran recitation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Coming Soon — reciter audio and the complete verified Quran experience are being prepared.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Privacy Policy & Terms
        item {
            SettingsCategoryHeader(title = "About & Privacy", icon = Icons.Default.Info)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column {
                    if (uiState.appFeatures.firstOrNull { it.id == "about" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
                        SettingsRowItem(
                            title = "About Muslim Ummah",
                            subtitle = "Developer and app information",
                            icon = Icons.Default.Info,
                            onClick = { showAboutDialog = true }
                        )
                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (uiState.appFeatures.firstOrNull { it.id == "privacy_policy" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
                        SettingsRowItem(
                            title = "Privacy Policy & Terms",
                            subtitle = "Privacy information and app terms",
                            icon = Icons.Default.Shield,
                            onClick = { showPrivacyDialog = true }
                        )
                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (uiState.appFeatures.firstOrNull { it.id == "release_notes" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
                        SettingsRowItem(
                            title = "What's New",
                            subtitle = "Latest release notes and feature changes",
                            icon = Icons.Default.NewReleases,
                            onClick = { showReleaseNotesDialog = true }
                        )
                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (uiState.appFeatures.firstOrNull { it.id == "about" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
                        SettingsRowItem(
                            title = "App Version",
                            subtitle = "Muslim Ummah v${BuildConfig.VERSION_NAME} (Beta / Early Access)",
                            icon = Icons.Default.Smartphone,
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
            }

            val updateCheckMessage by AppUpdateManager.checkMessage.collectAsStateWithLifecycle()
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onCheckForUpdates,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Check for new update")
            }
            updateCheckMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Account & Authentication Section
        item {
            val user = uiState.currentUser
            SettingsCategoryHeader(title = "Account & Authentication", icon = Icons.Default.AccountCircle)
            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = user?.displayName?.take(1)?.uppercase() ?: "U",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.displayName ?: "Google User",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = user?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Status: ${user?.planType ?: "Free"} • Cloud Sync Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = "Log Out", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log Out from Muslim Ummah", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Dialogs
    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("Select City") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(PrayerCalculator.POPULAR_CITIES) { city ->
                        Surface(
                            onClick = {
                                onSelectCity(city)
                                showCityDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            color = if (city.name == uiState.selectedCity.name) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Text(
                                text = "${city.name}, ${city.country}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityDialog = false }) { Text("Close") } }
        )
    }

    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("Calculation Method") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(CalculationMethod.values()) { method ->
                        Surface(
                            onClick = {
                                onSetMethod(method)
                                showMethodDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            color = if (method == uiState.calculationMethod) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Text(
                                text = method.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMethodDialog = false }) { Text("Close") } }
        )
    }

    if (showJuristicDialog) {
        AlertDialog(
            onDismissRequest = { showJuristicDialog = false },
            title = { Text("Asr Juristic Method") },
            text = {
                Column {
                    JuristicMethod.values().forEach { juristic ->
                        Surface(
                            onClick = {
                                onSetJuristic(juristic)
                                showJuristicDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            color = if (juristic == uiState.juristicMethod) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Text(
                                text = juristic.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showJuristicDialog = false }) { Text("Close") } }
        )
    }

    if (showReciterDialog) {
        AlertDialog(
            onDismissRequest = { showReciterDialog = false },
            title = { Text("Select Quran Reciter") },
            text = {
                Column {
                    recitersList.forEach { reciter ->
                        Surface(
                            onClick = {
                                onSelectReciter(reciter)
                                showReciterDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            color = if (reciter == uiState.selectedReciter) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Text(
                                text = reciter,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReciterDialog = false }) { Text("Close") } }
        )
    }

    if (showAdhanDialog) {
        AlertDialog(
            onDismissRequest = { showAdhanDialog = false },
            title = { Text("Select Adhan Sound") },
            text = {
                Column {
                    adhanList.forEach { adhan ->
                        Surface(
                            onClick = {
                                onSelectAdhan(adhan)
                                showAdhanDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            color = if (adhan == uiState.selectedAdhanSound) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Text(
                                text = adhan,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdhanDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy & Terms") },
            text = {
                Column {
                    Text(
                        text = "Muslim Ummah uses the following data to provide its features:\\n\\n" +
                                "• Account: Firebase Authentication handles sign-in. Your account email and basic profile details identify your account.\\n" +
                                "• Location: Your selected city or device location is used for prayer times and Qibla. Coordinates may be sent to Open-Meteo for local weather.\\n" +
                                "• Cloud data: Bookmarks, reading positions, feedback and support replies may be stored in Firebase Cloud Firestore under account/admin access rules.\\n" +
                                "• Notifications: Firebase Cloud Messaging may process a device token to deliver app announcements and supported alerts.\\n" +
                                "• External data: Weather and the latest available Earth imagery are retrieved from Open-Meteo and NASA EPIC; those services have their own privacy terms.\\n" +
                                "• No advertising SDK is used in the current build. Data is not end-to-end encrypted; Firebase provides transport and at-rest protections.",
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 20.sp
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Understood") } }
        )
    }

    if (showReleaseNotesDialog) {
        AlertDialog(
            onDismissRequest = { showReleaseNotesDialog = false },
            title = { Text("What's New in Muslim Ummah") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Premium Home and Islamic Essentials", fontWeight = FontWeight.Bold)
                    Text("All Islamic Essentials stay visible with their live availability status. Quran and Hadith share one navigation destination, and Settings has its own tab.")
                    Text("Earth & Sky", fontWeight = FontWeight.Bold)
                    Text("Latest available NASA EPIC Earth imagery, local weather and sunrise/sunset. Moon phase is marked as an estimate; this is not a live satellite video.")
                    Text("Ramadan & Hijri Calendar", fontWeight = FontWeight.Bold)
                    Text("Ramadan dates and timetable overrides can be managed by the admin. The Hijri calendar supports a 70-year forward range with Gregorian dates.")
                    Text("Feedback & Support", fontWeight = FontWeight.Bold)
                    Text("Send feedback, report issues, and receive acknowledgement or replies in the in-app notification centre.")
                    Text("Beta / Early Access: report any incorrect dates or timings to the admin before relying on them for religious observances.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showReleaseNotesDialog = false }) { Text("Close") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Mosque, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "About Muslim Ummah",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Developer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Mohd Aqif Farooqui",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Lead Android Architect & Islamic Software Engineer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Purpose & Mission",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Muslim Ummah (أمة المسلمين) is built as a pure, reverent, and distractions-free digital Islamic companion. Designed with modern Android architecture and native Jetpack Compose to support daily prayers, remembrance, and learning.",
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Text(
                            text = "Authentic Core Features",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• Quran: Coming Soon while the complete text and translations undergo verification.\\n" +
                                   "• Hadith Library: Searchable canonical collections with chapters, translations, bookmarks and notes.\\n" +
                                   "• Prayer & Qibla: Location-aware prayer calculations, countdowns, reminders and compass direction.\\n" +
                                   "• Ramadan: Calculated upcoming dates, Suhoor/Iftar timetable, fasting and worship trackers, duas and Zakat planner. Admin-published dates and timetable overrides sync to users.\\n" +
                                   "• Hijri Calendar: Multi-year Hijri calendar explorer with Gregorian date pairing; calculated dates may differ from local moon sighting.\\n" +
                                   "• Earth & Sky: Latest available NASA EPIC Earth image, Open-Meteo local weather, sunrise/sunset and estimated lunar phase.\\n" +
                                   "• Duas, Azkar, 99 Names of Allah and Digital Tasbih.\\n" +
                                   "• Feedback & Support: Users can submit feedback and track admin acknowledgement or replies.\\n" +
                                   "• Notifications: In-app support updates and administrator announcements.",
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Text(
                            text = "Premium Experience Overview",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Muslim Ummah offers 4 reference subscription plans with premium themes, advanced fasting and Qada tracking, custom Dhikr, and supported cloud sync. Quran reading and recitations are Coming Soon. The current build does not show ads to any user. Actual checkout prices are supplied by Google Play.",
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Text(
                            text = "Credits & Attributions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• Planned Quran text & translation sources: Tanzil Project & King Fahd Quran Printing Complex (KFQPC).\n" +
                                   "• Hadith texts: Shamela & Sunnah.com corpus archives.\n" +
                                   "• Prayer calculation algorithms: PrayTimes.org astronomical formulas.\n" +
                                   "• Planned audio recitation sources: EveryAyah.com & Quran Central open repositories.",
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Text(
                            text = "Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Beta / Early Access",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SettingsCategoryHeader(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(imageVector = icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
        }
        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Open", tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
