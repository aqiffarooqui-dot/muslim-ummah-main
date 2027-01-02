package com.example.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AuthDialog
import com.example.ui.components.PaywallModal
import com.example.ui.screens.*
import com.example.ui.viewmodel.MuslimViewModel
import com.example.data.feature.FeatureControlManager
import com.example.data.feature.FeatureStatus
import com.example.data.sync.AppUpdateManager
import com.example.data.subscription.PlayBillingManager
import com.example.data.subscription.SubscriptionPricingManager
import kotlinx.coroutines.launch

sealed class Screen(val route: String, val label: String, val selectedIcon: ImageVector, val unselectedIcon: ImageVector) {
    // 6 Main Navigation Tabs
    object Home : Screen("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    object Quran : Screen("quran", "Quran", Icons.Filled.MenuBook, Icons.Outlined.MenuBook)
    object Hadith : Screen("hadith", "Hadith", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks)
    object Prayer : Screen("prayer", "Prayer", Icons.Filled.AccessTimeFilled, Icons.Outlined.AccessTime)
    object More : Screen("more", "More", Icons.Filled.Widgets, Icons.Outlined.Widgets)
    object Ramadan : Screen("ramadan", "Ramadan", Icons.Filled.NightsStay, Icons.Outlined.NightsStay)

    // Sub-screens
    object Qibla : Screen("qibla", "Qibla", Icons.Filled.Explore, Icons.Outlined.Explore)
    object AiAssistant : Screen("ai_assistant", "AI Assistant", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
    object MyJourney : Screen("my_journey", "My Journey", Icons.Filled.Timeline, Icons.Outlined.Timeline)
    object Tasbih : Screen("tasbih", "Tasbih", Icons.Filled.RadioButtonChecked, Icons.Outlined.RadioButtonUnchecked)
    object Duas : Screen("duas", "Duas", Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism)
    object NamesOfAllah : Screen("names", "99 Names", Icons.Filled.Star, Icons.Outlined.StarOutline)
    object Calendar : Screen("calendar", "Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    object Admin : Screen("admin", "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
    object AdminAnnouncements : Screen("admin_announcements", "Announcements", Icons.Filled.Campaign, Icons.Filled.Campaign)
    object FastingQada : Screen("fasting_qada", "Qada Tracker", Icons.Filled.Restaurant, Icons.Outlined.Restaurant)
    object Support : Screen("support", "Feedback & Support", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent)
    object Notifications : Screen("notifications", "Notifications", Icons.Filled.Notifications, Icons.Outlined.Notifications)
    object AdminSeasonal : Screen("admin_seasonal", "Seasonal Settings", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)
}

@Composable
fun MainAppScreen(
    viewModel: MuslimViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val tasbihHistory by viewModel.tasbihHistory.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val appFeatures by FeatureControlManager.features.collectAsStateWithLifecycle()
    val subscriptionPlans by SubscriptionPricingManager.plansState.collectAsStateWithLifecycle()
    val pricingScope = rememberCoroutineScope()
    val activeAnnouncement by com.example.data.announcement.AnnouncementManager.activeAnnouncement.collectAsStateWithLifecycle()
    val userFeedback by com.example.data.support.FeedbackManager.userFeedback.collectAsStateWithLifecycle()
    val adminFeedback by com.example.data.support.FeedbackManager.adminFeedback.collectAsStateWithLifecycle()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    var quranHadithTab by remember { mutableStateOf("quran") }
    var showAuthDialog by remember { mutableStateOf(false) }
    var showStartupAnnouncement by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(activeAnnouncement) {
        val announcement = activeAnnouncement
        if (announcement != null && announcement.isActive) {
            val isDismissed = com.example.data.announcement.AnnouncementManager.isDismissed(context, announcement.id)
            if (!isDismissed) {
                showStartupAnnouncement = true
            }
        }
    }

    // Runtime location permission launcher for device GPS
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.fetchDeviceLocation(context)
        } else {
            viewModel.showStatus("Location permission required for GPS prayer calculation.")
        }
    }

    val requestLocationAction = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.showStatus("Notifications are disabled. Enable them in Android app settings to receive reminders.")
        }
    }

    // Root Navigation Protection: Mandatory Authentication via Firebase
    if (uiState.currentUser == null) {
        LoginScreen(
            isLoading = uiState.isAuthLoading,
            errorMessage = uiState.authErrorMessage,
            onSignInWithEmail = { email, password ->
                viewModel.signInWithEmail(email, password)
            },
            onSignUpWithEmail = { email, password, name ->
                viewModel.signUpWithEmail(email, password, name)
            },
            onSendPasswordReset = { email, callback ->
                viewModel.sendPasswordReset(email, callback)
            },
            onGoogleSignInClick = { activity ->
                viewModel.signInWithGoogle(activity)
            },
            onDismissError = {
                viewModel.dismissAuthError()
            },
            modifier = modifier
        )
        return
    }

    LaunchedEffect(uiState.currentUser?.uid, uiState.isAdmin) {
        // Firestore pricing reads require authentication; bind the live listener after sign-in.
        SubscriptionPricingManager.startListening()
        com.example.data.support.FeedbackManager.startListening(uiState.currentUser?.uid.orEmpty(), uiState.isAdmin)
        com.example.data.support.SeasonalCalendarManager.startListening()
        // Resolve the correct public or owner-preview OTA channel after auth state is ready.
        AppUpdateManager.checkForUpdates()
        if (!uiState.currentUser?.uid.isNullOrBlank()) {
            // Retry restoration after Firebase sign-in so Play purchases are
            // verified against the correct Muslim Ummah account.
            PlayBillingManager.restorePurchases { _, _ -> }
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // System Back Handler
    BackHandler(enabled = currentScreen != Screen.Home) {
        currentScreen = when (currentScreen) {
            Screen.AdminAnnouncements -> Screen.Admin
            Screen.AiAssistant, Screen.MyJourney, Screen.Tasbih, Screen.Duas, Screen.NamesOfAllah, Screen.Calendar, Screen.Admin, Screen.FastingQada, Screen.Support, Screen.Notifications -> Screen.More
            Screen.AdminSeasonal -> Screen.Admin
            Screen.Settings -> Screen.Home
            Screen.Qibla -> Screen.Prayer
            else -> Screen.Home
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            val primaryScreens = listOf(Screen.Home, Screen.Ramadan, Screen.Quran, Screen.Prayer, Screen.More, Screen.Settings).filter { screen ->
                val featureId = when (screen) {
                    Screen.Ramadan -> "ramadan"
                    Screen.Prayer -> "prayer_times"
                    Screen.Settings -> "settings"
                    Screen.Quran -> null // Quran and Hadith share a destination; hide only when both are removed.
                    else -> null
                }
                when (screen) {
                    Screen.Quran -> appFeatures.none { it.id == "quran" && it.status == FeatureStatus.HIDDEN } ||
                        appFeatures.none { it.id == "hadith" && it.status == FeatureStatus.HIDDEN }
                    else -> featureId == null || appFeatures.firstOrNull { it.id == featureId }?.status != FeatureStatus.HIDDEN
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 5.dp
            ) {
            NavigationBar(
                modifier = Modifier
                    .testTag("bottom_nav_bar")
                    .height(76.dp),
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                primaryScreens.forEach { screen ->
                    val isSelected = when (screen) {
                        Screen.More -> currentScreen in listOf(
                            Screen.More,
                            Screen.AiAssistant,
                            Screen.MyJourney,
                            Screen.Tasbih,
                            Screen.Duas,
                            Screen.NamesOfAllah,
                            Screen.Calendar,
                            Screen.Admin,
                            Screen.AdminAnnouncements,
                            Screen.FastingQada,
                            Screen.Support,
                            Screen.Notifications,
                            Screen.AdminSeasonal
                        )
                        Screen.Ramadan -> currentScreen == Screen.Ramadan
                        Screen.Quran -> currentScreen == Screen.Quran || currentScreen == Screen.Hadith
                        Screen.Settings -> currentScreen == Screen.Settings
                        Screen.Prayer -> currentScreen in listOf(Screen.Prayer, Screen.Qibla)
                        else -> currentScreen == screen
                    }

                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (screen == Screen.Quran) {
                                quranHadithTab = if (appFeatures.any { it.id == "quran" && it.status == FeatureStatus.HIDDEN }) "hadith" else "quran"
                                currentScreen = Screen.Quran
                            } else currentScreen = screen
                        },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = screen.label
                            )
                        },
                        label = if (isSelected) ({
                            val navLabel = if (screen == Screen.Quran && appFeatures.any { it.id == "quran" && it.status == FeatureStatus.HIDDEN }) "Hadith" else screen.label
                            Text(
                                text = navLabel,
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
                                fontWeight = FontWeight.SemiBold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }) else null,
                        alwaysShowLabel = false,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier.testTag("nav_${screen.route}")
                    )
                }
            }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = currentScreen,
            label = "screen_transition",
            modifier = Modifier.padding(innerPadding)
        ) { screen ->
            val controlledId = when (screen) {
                Screen.Home -> "home"
                Screen.Settings -> "settings"
                Screen.Quran -> null
                Screen.Hadith -> "hadith"
                Screen.Prayer -> "prayer_times"
                Screen.Qibla -> "qibla"
                Screen.Ramadan -> "ramadan"
                Screen.AiAssistant -> "ai"
                Screen.MyJourney -> "journey"
                Screen.Tasbih -> "tasbih"
                Screen.Duas -> "duas"
                Screen.NamesOfAllah -> "names"
                Screen.Calendar -> "calendar"
                Screen.FastingQada -> "qada"
                Screen.Support -> "feedback"
                Screen.Notifications -> "notifications"
                Screen.AdminSeasonal -> null
                Screen.AdminAnnouncements -> "announcements"
                else -> null
            }
            val controlledFeature = appFeatures.firstOrNull { it.id == controlledId }
            if (controlledFeature?.status == FeatureStatus.HIDDEN) {
                Box(Modifier.fillMaxSize())
            } else if (controlledFeature != null && controlledFeature.status != FeatureStatus.ENABLED) {
                FeatureUnavailableScreen(featureName = controlledFeature.title, status = controlledFeature.status)
            } else {
            when (screen) {
                Screen.Home -> HomeScreen(
                    uiState = uiState,
                    onNavigate = { route ->
                        currentScreen = when (route) {
                            "qibla" -> Screen.Qibla
                            "quran" -> { quranHadithTab = "quran"; Screen.Quran }
                            "tasbih" -> Screen.Tasbih
                            "hadith" -> { quranHadithTab = "hadith"; Screen.Quran }
                            "duas" -> Screen.Duas
                            "names" -> Screen.NamesOfAllah
                            "calendar" -> Screen.Calendar
                            "settings" -> Screen.Settings
                            "admin" -> Screen.Admin
                            "fasting_qada" -> Screen.FastingQada
                            "support" -> Screen.Support
                            "notifications" -> Screen.Notifications
                            "prayer" -> Screen.Prayer
                            "ramadan" -> Screen.Ramadan
                            "ai_assistant" -> Screen.AiAssistant
                            "my_journey" -> Screen.MyJourney
                            else -> Screen.Home
                        }
                    },
                    onTogglePrayer = { viewModel.togglePrayer(it) },
                    onSelectCity = { viewModel.setCity(it) },
                    onRequestLocation = requestLocationAction,
                    onOpenPaywall = { viewModel.showPaywall("Muslim Ummah Premium") },
                    onOpenAuth = { showAuthDialog = true },
                    onOpenNotifications = { currentScreen = Screen.Notifications },
                    notificationCount = if (uiState.isAdmin) adminFeedback.count { it.status == "NEW" } else userFeedback.count { it.status != "NEW" } + if (activeAnnouncement?.isActive == true) 1 else 0
                )
                Screen.Quran -> Column(Modifier.fillMaxSize()) {
                    val quranHidden = appFeatures.any { it.id == "quran" && it.status == FeatureStatus.HIDDEN }
                    val hadithHidden = appFeatures.any { it.id == "hadith" && it.status == FeatureStatus.HIDDEN }
                    LaunchedEffect(quranHidden, hadithHidden) {
                        if (quranHidden && !hadithHidden) quranHadithTab = "hadith"
                        if (hadithHidden && !quranHidden) quranHadithTab = "quran"
                    }
                    if (!quranHidden && !hadithHidden) {
                        TabRow(selectedTabIndex = if (quranHadithTab == "quran") 0 else 1) {
                            Tab(selected = quranHadithTab == "quran", onClick = { quranHadithTab = "quran" }, text = { Text("Quran") }, icon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) })
                            Tab(selected = quranHadithTab == "hadith", onClick = { quranHadithTab = "hadith" }, text = { Text("Hadith") }, icon = { Icon(Icons.Outlined.LibraryBooks, contentDescription = null) })
                        }
                    } else if (!quranHidden) {
                        TabRow(selectedTabIndex = 0) { Tab(selected = true, onClick = { quranHadithTab = "quran" }, text = { Text("Quran") }, icon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) }) }
                    } else if (!hadithHidden) {
                        TabRow(selectedTabIndex = 0) { Tab(selected = true, onClick = { quranHadithTab = "hadith" }, text = { Text("Hadith") }, icon = { Icon(Icons.Outlined.LibraryBooks, contentDescription = null) }) }
                    }
                    when (quranHadithTab) {
                        "quran" -> {
                            val feature = appFeatures.firstOrNull { it.id == "quran" }
                            if (feature != null && feature.status != FeatureStatus.ENABLED) FeatureUnavailableScreen(feature.title, feature.status)
                            else QuranComingSoonScreen()
                        }
                        else -> {
                            val feature = appFeatures.firstOrNull { it.id == "hadith" }
                            if (feature != null && feature.status != FeatureStatus.ENABLED) FeatureUnavailableScreen(feature.title, feature.status)
                            else HadithScreen(
                                uiState = uiState,
                                onToggleBookmark = { type, ref, sec, title, sub -> viewModel.toggleBookmark(type, ref, sec, title, sub) },
                                isBookmarked = { type, ref, sec -> viewModel.isItemBookmarked(type, ref, sec) },
                                onSaveReadingPosition = { bookId, chapterName, hadithId, hadithNumber -> viewModel.saveHadithReadingPosition(bookId, chapterName, hadithId, hadithNumber) },
                                onAddNote = { bookId, hadithId, note -> viewModel.addHadithNote(bookId, hadithId, note) },
                                onShowPaywall = { viewModel.showPaywall(it) },
                                onShowStatus = { viewModel.showStatus(it) }
                            )
                        }
                    }
                }
                Screen.Hadith -> HadithScreen(
                    uiState = uiState,
                    onToggleBookmark = { type, ref, sec, title, sub ->
                        viewModel.toggleBookmark(type, ref, sec, title, sub)
                    },
                    isBookmarked = { type, ref, sec ->
                        viewModel.isItemBookmarked(type, ref, sec)
                    },
                    onSaveReadingPosition = { bookId, chapterName, hadithId, hadithNumber ->
                        viewModel.saveHadithReadingPosition(bookId, chapterName, hadithId, hadithNumber)
                    },
                    onAddNote = { bookId, hadithId, text ->
                        viewModel.addHadithNote(bookId, hadithId, text)
                    },
                    onShowPaywall = { viewModel.showPaywall(it) },
                    onShowStatus = { viewModel.showStatus(it) }
                )
                Screen.Prayer -> PrayerTimesScreen(
                    uiState = uiState,
                    onSetMethod = { viewModel.setCalculationMethod(it) },
                    onSetJuristic = { viewModel.setJuristicMethod(it) }
                )
                Screen.Qibla -> QiblaScreen(
                    uiState = uiState,
                    onRequestLocation = requestLocationAction,
                    onSetOffset = { viewModel.setCompassOffset(it) },
                    onResetOffset = { viewModel.resetCompassCalibration() }
                )
                Screen.Ramadan -> RamadanScreen(uiState = uiState)
                Screen.More -> MoreHubScreen(
                    uiState = uiState,
                    onNavigate = { route ->
                        currentScreen = when (route) {
                            "ai_assistant" -> Screen.AiAssistant
                            "my_journey" -> Screen.MyJourney
                            "tasbih" -> Screen.Tasbih
                            "duas" -> Screen.Duas
                            "names" -> Screen.NamesOfAllah
                            "calendar" -> Screen.Calendar
                            "settings" -> Screen.Settings
                            "admin" -> Screen.Admin
                            "fasting_qada" -> Screen.FastingQada
                            "support" -> Screen.Support
                            "qibla" -> Screen.Qibla
                            "hadith" -> { quranHadithTab = "hadith"; Screen.Quran }
                            else -> Screen.Home
                        }
                    },
                    onOpenPaywall = { viewModel.showPaywall("Muslim Ummah Premium") }
                )
                Screen.AiAssistant -> AiComingSoonScreen()
                Screen.MyJourney -> MyJourneyScreen(
                    uiState = uiState,
                    tasbihHistory = tasbihHistory,
                    bookmarks = bookmarks,
                    khatamProgress = uiState.khatamProgress,
                    onNavigate = { route ->
                        currentScreen = when (route) {
                            "quran" -> { quranHadithTab = "quran"; Screen.Quran }
                            "tasbih" -> Screen.Tasbih
                            "hadith" -> { quranHadithTab = "hadith"; Screen.Quran }
                            else -> Screen.Home
                        }
                    }
                )
                Screen.Tasbih -> TasbihScreen(
                    uiState = uiState,
                    tasbihHistory = tasbihHistory,
                    onIncrement = { viewModel.incrementTasbih() },
                    onReset = { viewModel.resetTasbih() },
                    onSelectDhikr = { viewModel.selectDhikr(it) },
                    onSetTarget = { viewModel.setTasbihTarget(it) },
                    onToggleVibration = { viewModel.toggleTasbihVibration() }
                )
                Screen.Duas -> DuasScreen(
                    uiState = uiState,
                    onCategorySelect = { viewModel.setDuaCategory(it) },
                    onSearchChange = { viewModel.setDuaSearch(it) },
                    onToggleBookmark = { type, ref, sec, title, sub ->
                        viewModel.toggleBookmark(type, ref, sec, title, sub)
                    },
                    isBookmarked = { type, ref, sec ->
                        viewModel.isItemBookmarked(type, ref, sec)
                    }
                )
                Screen.NamesOfAllah -> NamesOfAllahScreen(uiState = uiState)
                Screen.Calendar -> CalendarScreen(uiState = uiState)
                Screen.Support -> SupportFeedbackScreen(uiState = uiState)
                Screen.Notifications -> NotificationsScreen(uiState = uiState)
                Screen.AdminSeasonal -> AdminSeasonalSettingsScreen(uiState = uiState)
                Screen.FastingQada -> FastingQadaScreen(
                    uiState = uiState,
                    onIncrementQada = { viewModel.incrementQada(it) },
                    onDecrementQada = { viewModel.decrementQada(it) },
                    onShowPaywall = { viewModel.showPaywall(it) }
                )
                Screen.Admin -> AdminScreen(
                    uiState = uiState,
                    allUsers = allUsers,
                    onUpdateSubscription = { email, isPrem, plan, duration ->
                        viewModel.updateUserSubscription(email, isPrem, plan, duration)
                    },
                    onDeleteUser = { email -> viewModel.deleteUserByAdmin(email) },
                    onAddNewUser = { email, name, isPrem, plan ->
                        viewModel.addNewUserByAdmin(email, name, isPrem, plan)
                    },
                    onSearchChange = { viewModel.setAdminUserSearch(it) },
                    onFilterPlanChange = { viewModel.setAdminFilterPlan(it) },
                    subscriptionPlans = subscriptionPlans,
                    onPublishPricing = { updatedPlans ->
                        val adminEmail = uiState.currentUser?.email.orEmpty()
                        pricingScope.launch {
                            SubscriptionPricingManager.publishPricingToCloud(updatedPlans, adminEmail)
                                .onSuccess { viewModel.showStatus("Pricing updated. User-facing plan prices will refresh automatically; Google Play checkout prices remain controlled by Play Console.") }
                                .onFailure { error ->
                                    viewModel.showStatus("Pricing update failed: ${error.message ?: "Check admin permissions and internet connection."}")
                                }
                        }
                    },
                    onManageAnnouncements = { currentScreen = Screen.AdminAnnouncements },
                    onManageSeasonalSettings = { currentScreen = Screen.AdminSeasonal },
                    onReleaseUpdate = {
                        AppUpdateManager.releasePreviewForEveryone { result ->
                            result.onSuccess { viewModel.showStatus("Tested preview released to all users.") }
                                .onFailure { viewModel.showStatus(it.message ?: "Could not publish public update.") }
                        }
                    },
                    appFeatures = appFeatures,
                    onFeatureStatusChange = { id, status -> viewModel.updateFeatureStatus(id, status) }
                )
                Screen.AdminAnnouncements -> AdminAnnouncementsScreen(uiState = uiState)
                Screen.Settings -> SettingsScreen(
                    uiState = uiState,
                    onSelectCity = { viewModel.setCity(it) },
                    onSetMethod = { viewModel.setCalculationMethod(it) },
                    onSetJuristic = { viewModel.setJuristicMethod(it) },
                    onSetTheme = { viewModel.setTheme(it) },
                    onOpenAuth = { showAuthDialog = true },
                    onOpenAdmin = { currentScreen = Screen.Admin },
                    onOpenPaywall = { viewModel.showPaywall("Muslim Ummah Premium") },
                    onRestorePurchases = { viewModel.restorePurchases() },
                    onSelectReciter = { viewModel.setReciter(it) },
                    onSelectAdhan = { viewModel.setAdhanSound(it) },
                    onSetPrayerNotifications = { viewModel.setPrayerNotificationsEnabled(it) },
                    onSetDailyReminders = { quran, hadith, dua -> viewModel.setDailyReminderPreferences(quran, hadith, dua) },
                    onSetTahajjudReminder = { viewModel.setTahajjudReminderEnabled(it) },
                    onSignOut = { viewModel.signOutUser(context) },
                    onCheckForUpdates = { AppUpdateManager.checkForUpdates() }
                )
            }
            }
        }
    }

    // Paywall Dialog
    if (uiState.showPaywallModal) {
        PaywallModal(
            featureTrigger = uiState.paywallTriggerFeature,
            onDismiss = { viewModel.dismissPaywall() },
            onSubscribe = { act, planId -> viewModel.launchSubscriptionPurchase(act, planId) },
            onRestorePurchases = { viewModel.restorePurchases() }
        )
    }

    // Startup Announcement Dialog (Requirements 18, 19, 20)
    if (showStartupAnnouncement && activeAnnouncement != null) {
        val announcement = activeAnnouncement!!
        com.example.ui.components.AnnouncementDialog(
            announcement = announcement,
            onDismiss = {
                com.example.data.announcement.AnnouncementManager.dismissAnnouncement(context, announcement.id)
                showStartupAnnouncement = false
            },
            onCtaClick = {
                com.example.data.announcement.AnnouncementManager.dismissAnnouncement(context, announcement.id)
                showStartupAnnouncement = false
                announcement.ctaUrl?.let { url ->
                    try {
                        val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                        context.startActivity(browserIntent)
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }
        )
    }

    // Centralized App Update Dialog (Requirement 21)
    val updateInfo by com.example.data.sync.AppUpdateManager.updateState.collectAsStateWithLifecycle()
    if (updateInfo.hasUpdate) {
        com.example.ui.components.UpdateDialog(
            updateInfo = updateInfo,
            onDismiss = { com.example.data.sync.AppUpdateManager.dismissUpdate() }
        )
    }

    // Auth & Profile Dialog
    if (showAuthDialog) {
        AuthDialog(
            uiState = uiState,
            onDismiss = { showAuthDialog = false },
            onSignInWithGoogle = { activity ->
                viewModel.signInWithGoogle(activity)
                showAuthDialog = false
            },
            onSignOut = {
                viewModel.signOutUser(context)
                showAuthDialog = false
            },
            onUpgradeClick = {
                viewModel.showPaywall("Profile Upgrade")
            },
            onSyncCloudClick = {
                viewModel.triggerManualCloudSync()
            }
        )
    }
}


@Composable
private fun QuranComingSoonScreen() {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Column(
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Quran feature",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(22.dp).size(42.dp)
                )
            }
            Text(
                text = "Quran",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "COMING SOON",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = "The Quran experience is being carefully reviewed. It will return after the complete text and translations are verified.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}


@Composable
private fun FeatureUnavailableScreen(featureName: String, status: FeatureStatus) {
    val comingSoon = status == FeatureStatus.COMING_SOON
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (comingSoon) Icons.Outlined.Schedule else Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text(featureName, style = MaterialTheme.typography.headlineSmall)
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(if (comingSoon) "COMING SOON" else "TEMPORARILY UNAVAILABLE", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
            }
            Text(if (comingSoon) "This feature is being prepared. Please check back in a future update." else "This feature has been temporarily disabled by the app administrator.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
