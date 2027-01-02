package com.example.data.support

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SeasonalCalendarConfig(
    val ramadanStartDate: String = "",
    val ramadanDayCount: Int = 30,
    val timetableOverrides: Map<String, Map<String, String>> = emptyMap(),
    val hijriAdjustmentDays: Int = 0,
    val updatedAtMillis: Long = 0L
)

object SeasonalCalendarManager {
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private val _config = MutableStateFlow(SeasonalCalendarConfig())
    val config: StateFlow<SeasonalCalendarConfig> = _config.asStateFlow()

    @Synchronized
    fun startListening() {
        if (listener != null) return
        listener = firestore.collection("configuration").document("seasonal_calendar")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val raw = snapshot.get("timetableOverrides") as? Map<*, *> ?: emptyMap<Any, Any>()
                val overrides = raw.mapNotNull { (date, value) ->
                    val fields = value as? Map<*, *> ?: return@mapNotNull null
                    date.toString() to fields.entries.associate { it.key.toString() to it.value.toString() }
                }.toMap()
                _config.value = SeasonalCalendarConfig(
                    ramadanStartDate = snapshot.getString("ramadanStartDate").orEmpty(),
                    ramadanDayCount = (snapshot.getLong("ramadanDayCount") ?: 30L).toInt().coerceIn(29, 30),
                    timetableOverrides = overrides,
                    hijriAdjustmentDays = (snapshot.getLong("hijriAdjustmentDays") ?: 0L).toInt().coerceIn(-2, 2),
                    updatedAtMillis = snapshot.getLong("updatedAtMillis") ?: 0L
                )
            }
    }

    suspend fun publish(config: SeasonalCalendarConfig): Result<Unit> = runCatching {
        val user = FirebaseAuth.getInstance().currentUser ?: throw IllegalStateException("Admin sign-in required.")
        require(user.email.equals("aqiffarooqui@gmail.com", ignoreCase = true) && user.isEmailVerified) {
            "Only the verified owner account can update seasonal data."
        }
        require(config.ramadanStartDate.isBlank() || config.ramadanStartDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            "Ramadan start date must use YYYY-MM-DD."
        }
        val overrides = config.timetableOverrides.mapValues { (_, values) ->
            mapOf("sehri" to values["sehri"].orEmpty(), "iftar" to values["iftar"].orEmpty())
        }
        firestore.collection("configuration").document("seasonal_calendar").set(
            mapOf(
                "ramadanStartDate" to config.ramadanStartDate,
                "ramadanDayCount" to config.ramadanDayCount.coerceIn(29, 30),
                "timetableOverrides" to overrides,
                "hijriAdjustmentDays" to config.hijriAdjustmentDays.coerceIn(-2, 2),
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedBy" to user.email
            ),
            SetOptions.merge()
        ).await()
        _config.value = config.copy(updatedAtMillis = System.currentTimeMillis())
    }
}
