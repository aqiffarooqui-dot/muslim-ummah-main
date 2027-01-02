package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.support.FeedbackManager
import com.example.data.support.SupportFeedback
import com.example.ui.viewmodel.MuslimUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SupportFeedbackScreen(uiState: MuslimUiState, modifier: Modifier = Modifier) {
    val userItems by FeedbackManager.userFeedback.collectAsState()
    val adminItems by FeedbackManager.adminFeedback.collectAsState()
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf("Feedback") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val items = if (uiState.isAdmin) adminItems else userItems

    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (uiState.isAdmin) "Feedback & Support Inbox" else "Feedback & Support", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(if (uiState.isAdmin) "Review user reports, acknowledge them, and send a reply." else "Share an issue, suggestion, or question. Track the acknowledgement and reply here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!uiState.isAdmin) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Send a message", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Feedback", "Bug report", "Support").forEach { value ->
                            FilterChip(selected = category == value, onClick = { category = value }, label = { Text(value) })
                        }
                    }
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Describe your feedback or issue") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    Button(onClick = {
                        if (busy || subject.isBlank() || message.isBlank()) return@Button
                        busy = true
                        statusMessage = null
                        scope.launch {
                            val result = FeedbackManager.submit(category, subject, message)
                            busy = false
                            statusMessage = if (result.isSuccess) "Your message was sent to the Muslim Ummah team." else result.exceptionOrNull()?.localizedMessage ?: "Could not send message."
                            if (result.isSuccess) { subject = ""; message = "" }
                        }
                    }, enabled = !busy && subject.isNotBlank() && message.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Send to Support")
                    }
                    statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
        item { Text(if (uiState.isAdmin) "User messages (${items.size})" else "Your messages (${items.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (items.isEmpty()) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(if (uiState.isAdmin) "No user feedback has arrived yet." else "No messages yet. Your sent feedback and support replies will appear here.", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(items, key = { it.id }) { item -> FeedbackCard(item, uiState.isAdmin) }
    }
}

@Composable
private fun FeedbackCard(item: SupportFeedback, isAdmin: Boolean) {
    val scope = rememberCoroutineScope()
    var reply by remember(item.id, item.adminReply) { mutableStateOf(item.adminReply.orEmpty()) }
    var busy by remember(item.id) { mutableStateOf(false) }
    var resultText by remember(item.id) { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), border = CardDefaults.outlinedCardBorder()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(item.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${item.category} · ${item.userName.ifBlank { item.userEmail }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(item.status.replace('_', ' '), modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Text(item.message, style = MaterialTheme.typography.bodyMedium)
            Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(item.createdAtMillis)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.adminReply?.let { adminReply ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("Admin reply", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(adminReply, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (isAdmin) {
                OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Reply (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        if (busy) return@OutlinedButton
                        busy = true
                        scope.launch {
                            val result = FeedbackManager.acknowledge(item.id)
                            busy = false
                            resultText = if (result.isSuccess) "Acknowledged" else result.exceptionOrNull()?.localizedMessage
                        }
                    }, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.MarkEmailRead, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Acknowledge", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(onClick = {
                        if (busy || reply.isBlank()) return@Button
                        busy = true
                        scope.launch {
                            val result = FeedbackManager.acknowledge(item.id, reply)
                            busy = false
                            resultText = if (result.isSuccess) "Reply sent" else result.exceptionOrNull()?.localizedMessage
                        }
                    }, enabled = !busy && reply.isNotBlank(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Reply", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                    }
                }
                resultText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            } else {
                Text(when (item.status) {
                    "ACKNOWLEDGED" -> "The team has acknowledged your message."
                    "REPLIED" -> "The team has replied to your message."
                    else -> "Waiting for the team to review your message."
                }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun NotificationsScreen(uiState: MuslimUiState, modifier: Modifier = Modifier) {
    val userItems by FeedbackManager.userFeedback.collectAsState()
    val adminItems by FeedbackManager.adminFeedback.collectAsState()
    val announcements by com.example.data.announcement.AnnouncementManager.allAnnouncements.collectAsState()
    val activeAnnouncements = announcements.filter { it.isActive }
    val items = if (uiState.isAdmin) adminItems.filter { it.status == "NEW" } else userItems.filter { it.status != "NEW" }
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Notifications", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Feedback acknowledgements, replies and new support requests.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (activeAnnouncements.isNotEmpty()) {
            item { Text("App announcements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(activeAnnouncements.take(12), key = { "announcement_${it.id}" }) { announcement ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(announcement.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(announcement.message, style = MaterialTheme.typography.bodySmall)
                        Text("Published by Muslim Ummah", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        if (items.isNotEmpty()) item { Text(if (uiState.isAdmin) "New support requests" else "Support updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (items.isEmpty() && activeAnnouncements.isEmpty()) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text("You're all caught up.", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(items, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(if (uiState.isAdmin) "New user feedback" else if (item.status == "REPLIED") "Support replied" else "Feedback acknowledged", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(item.subject, style = MaterialTheme.typography.bodyMedium)
                    if (uiState.isAdmin) Text("${item.userEmail} · ${item.message}", style = MaterialTheme.typography.bodySmall)
                    else item.adminReply?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text(item.status.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
