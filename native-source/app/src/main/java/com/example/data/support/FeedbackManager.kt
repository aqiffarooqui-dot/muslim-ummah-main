package com.example.data.support

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SupportFeedback(
    val id: String,
    val userId: String,
    val userEmail: String,
    val userName: String,
    val category: String,
    val subject: String,
    val message: String,
    val status: String,
    val adminReply: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

object FeedbackManager {
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private var userListener: ListenerRegistration? = null
    private var adminListener: ListenerRegistration? = null
    private val _userFeedback = MutableStateFlow<List<SupportFeedback>>(emptyList())
    private val _adminFeedback = MutableStateFlow<List<SupportFeedback>>(emptyList())
    val userFeedback: StateFlow<List<SupportFeedback>> = _userFeedback.asStateFlow()
    val adminFeedback: StateFlow<List<SupportFeedback>> = _adminFeedback.asStateFlow()

    @Synchronized
    fun startListening(userId: String, isAdmin: Boolean) {
        userListener?.remove()
        adminListener?.remove()
        if (userId.isBlank()) return
        userListener = firestore.collection("feedback")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    _userFeedback.value = snapshot.documents.mapNotNull(::toFeedback).sortedByDescending { it.createdAtMillis }
                }
            }
        if (isAdmin) {
            adminListener = firestore.collection("feedback").addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    _adminFeedback.value = snapshot.documents.mapNotNull(::toFeedback).sortedByDescending { it.createdAtMillis }
                }
            }
        } else {
            _adminFeedback.value = emptyList()
        }
    }

    suspend fun submit(category: String, subject: String, message: String): Result<Unit> {
        return runCatching {
            val user = FirebaseAuth.getInstance().currentUser
                ?: throw IllegalStateException("Please sign in before sending feedback.")
            require(subject.isNotBlank() && message.isNotBlank()) { "Subject and message are required." }
            val ref = firestore.collection("feedback").document()
            ref.set(
                mapOf(
                    "userId" to user.uid,
                    "userEmail" to (user.email ?: ""),
                    "userName" to (user.displayName ?: ""),
                    "category" to category,
                    "subject" to subject.trim(),
                    "message" to message.trim(),
                    "status" to "NEW",
                    "adminReply" to null,
                    "createdAtMillis" to System.currentTimeMillis(),
                    "updatedAtMillis" to System.currentTimeMillis()
                )
            ).await()
        }
    }

    suspend fun acknowledge(id: String, reply: String = ""): Result<Unit> = runCatching {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Admin sign-in required.")
        require(user.email.equals("aqiffarooqui@gmail.com", ignoreCase = true)) { "Admin access required." }
        firestore.collection("feedback").document(id).update(
            mapOf(
                "status" to if (reply.isBlank()) "ACKNOWLEDGED" else "REPLIED",
                "adminReply" to reply.trim().ifBlank { null },
                "updatedAtMillis" to System.currentTimeMillis()
            )
        ).await()
    }

    private fun toFeedback(doc: com.google.firebase.firestore.DocumentSnapshot): SupportFeedback? {
        val userId = doc.getString("userId") ?: return null
        return SupportFeedback(
            id = doc.id,
            userId = userId,
            userEmail = doc.getString("userEmail").orEmpty(),
            userName = doc.getString("userName").orEmpty(),
            category = doc.getString("category").orEmpty(),
            subject = doc.getString("subject").orEmpty(),
            message = doc.getString("message").orEmpty(),
            status = doc.getString("status") ?: "NEW",
            adminReply = doc.getString("adminReply"),
            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L,
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }
}
