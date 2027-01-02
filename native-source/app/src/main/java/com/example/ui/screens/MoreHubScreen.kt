package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.viewmodel.MuslimUiState

@Composable
fun MoreHubScreen(
    uiState: MuslimUiState,
    onNavigate: (String) -> Unit,
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("more_hub_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Text(
                text = "More Islamic Features",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "AI assistant, spiritual milestones, Tasbih & supplications",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))
        }

        // 1. Muslim Ummah AI
        if (uiState.appFeatures.firstOrNull { it.id == "ai" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "✨ Muslim Ummah AI",
                subtitle = "Coming Soon · Carefully reviewed Islamic learning companion",
                icon = Icons.Default.AutoAwesome,
                accentColor = Color(0xFF673AB7),
                isHighlight = true,
                onClick = { onNavigate("ai_assistant") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 2. My Journey (Personal Dashboard)
        if (uiState.appFeatures.firstOrNull { it.id == "journey" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "🌿 My Journey",
                subtitle = "Private statistics: Quran reading time, Khatam, prayers & Tasbih",
                icon = Icons.Default.Timeline,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = { onNavigate("my_journey") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 3. Digital Tasbih
        if (uiState.appFeatures.firstOrNull { it.id == "tasbih" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "Digital Tasbih Counter",
                subtitle = "SubhanAllah, Alhamdulillah, Allahu Akbar circular counter with haptics",
                icon = Icons.Default.RadioButtonChecked,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = { onNavigate("tasbih") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 4. Duas & Azkar (Hisn al-Muslim)
        if (uiState.appFeatures.firstOrNull { it.id == "duas" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "Duas & Supplications",
                subtitle = "Hisn al-Muslim (حصن المسلم) prayers for morning, evening & protection",
                icon = Icons.Default.VolunteerActivism,
                accentColor = Color(0xFF5E35B1),
                onClick = { onNavigate("duas") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 5. 99 Names of Allah
        if (uiState.appFeatures.firstOrNull { it.id == "names" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "99 Names of Allah",
                subtitle = "Asma'ul Husna (أسماء الله الحسنى) with meanings and reflections",
                icon = Icons.Default.Star,
                accentColor = Color(0xFFE65100),
                onClick = { onNavigate("names") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 6. Hijri Calendar & Fasting
        if (uiState.appFeatures.firstOrNull { it.id == "calendar" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "Islamic Hijri Calendar",
                subtitle = "1447 AH moon phases, Sunnah fasts timeline, and Eid holidays",
                icon = Icons.Default.CalendarMonth,
                accentColor = Color(0xFF00796B),
                onClick = { onNavigate("calendar") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 7. Ramadan & Qada Tracker
        if (uiState.appFeatures.firstOrNull { it.id == "ramadan" }?.status != com.example.data.feature.FeatureStatus.HIDDEN || uiState.appFeatures.firstOrNull { it.id == "qada" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = "Ramadan & Qada Tracker",
                subtitle = "Suhoor & Iftar times, missed Salah counter, and fasting logs",
                icon = Icons.Default.Restaurant,
                accentColor = Color(0xFFD84315),
                onClick = { onNavigate("fasting_qada") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // Feedback and support is available to every signed-in user.
        if (uiState.appFeatures.firstOrNull { it.id == "feedback" }?.status != com.example.data.feature.FeatureStatus.HIDDEN) {
        item {
            MoreNavigationCard(
                title = if (uiState.isAdmin) "Feedback & Support Inbox" else "Feedback & Support",
                subtitle = if (uiState.isAdmin) "Review reports, acknowledge and reply to users" else "Report a bug, share an idea or contact support",
                icon = Icons.Default.SupportAgent,
                accentColor = Color(0xFF00897B),
                isHighlight = true,
                onClick = { onNavigate("support") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

                }

        // 8. Super Admin Console (if Admin)
        if (uiState.isAdmin) {
            item {
                MoreNavigationCard(
                    title = "👑 Super Admin Console",
                    subtitle = "User database, subscription manager & analytics for aqiffarooqui@gmail.com",
                    icon = Icons.Default.AdminPanelSettings,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    isHighlight = true,
                    onClick = { onNavigate("admin") }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }


    }
}

@Composable
private fun MoreNavigationCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isHighlight: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = accentColor.copy(alpha = if (isHighlight) 0.12f else 0.065f)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.15f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(24.dp))
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Navigate",
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}
