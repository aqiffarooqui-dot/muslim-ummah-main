package com.example.data.subscription

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class SubscriptionPlanConfig(
    val id: String,
    val name: String,
    val durationDays: Int,
    val priceInr: Int,
    val isEnabled: Boolean = true,
    val badge: String? = null,
    val googlePlayProductId: String? = null
) {
    val formattedPrice: String
        get() = "₹$priceInr"

    val periodDescription: String
        get() = when (id) {
            "plan_7_days" -> "7 days access"
            "plan_1_month" -> "Billed monthly"
            "plan_3_months" -> "Save 23% • ₹${(priceInr / 3)}/mo"
            "plan_9_months" -> "Save 44% • ₹${(priceInr / 9)}/mo"
            else -> "$durationDays days"
        }
}

object SubscriptionPricingManager {
    private const val TAG = "SubscriptionPricing"
    private object FeatureControlOwner { const val EMAIL = "aqiffarooqui@gmail.com" }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    private val DEFAULT_CONFIGS = SubscriptionPricingMath.defaultConfigs

    private val _plansState = MutableStateFlow(DEFAULT_CONFIGS)
    val plansState: StateFlow<List<SubscriptionPlanConfig>> = _plansState.asStateFlow()

    private var pricingListener: ListenerRegistration? = null
    private var listeningUid: String? = null

    /**
     * Attach the live pricing listener only after Firebase authentication is ready.
     * Firestore rules protect configuration/pricing from unauthenticated reads.
     * Rebind when the signed-in account changes so sign-out/sign-in does not leave a dead listener.
     */
    @Synchronized
    fun startListening() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (listeningUid == user.uid && pricingListener != null) return

        pricingListener?.remove()
        pricingListener = null
        listeningUid = user.uid

        try {
            pricingListener = firestore.collection("configuration").document("pricing")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Error listening to cloud pricing: ${error.message}")
                        synchronized(this) {
                            pricingListener?.remove()
                            pricingListener = null
                            listeningUid = null
                        }
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val plansList = DEFAULT_CONFIGS.map { defaultPlan ->
                            val priceFromCloud = (snapshot.get("${defaultPlan.id}_price") as? Number)?.toInt()
                            val enabledFromCloud = snapshot.getBoolean("${defaultPlan.id}_enabled") ?: defaultPlan.isEnabled
                            val badgeFromCloud = snapshot.getString("${defaultPlan.id}_badge") ?: defaultPlan.badge
                            defaultPlan.copy(
                                priceInr = priceFromCloud ?: defaultPlan.priceInr,
                                isEnabled = enabledFromCloud,
                                badge = badgeFromCloud
                            )
                        }
                        _plansState.value = plansList
                        Log.d(TAG, "Applied live cloud pricing configuration successfully for authenticated user")
                    }
                }
        } catch (e: Exception) {
            pricingListener = null
            listeningUid = null
            Log.w(TAG, "Failed to initialize cloud pricing listener: ${e.message}")
        }
    }

    /**
     * Pricing Calculator helper for Admin Panel:
     * Given a base plan and its newly proposed price, generates sensible proportional price suggestions
     * for all other plans based on duration and progressive bulk discounts.
     * Ends figures cleanly in 9 or 0.
     */
    fun calculateSuggestedPrices(basePlanId: String, basePrice: Int): Map<String, Int> =
        SubscriptionPricingMath.calculateSuggestedPrices(DEFAULT_CONFIGS, basePlanId, basePrice)

    /**
     * Publishes modified subscription pricing directly to Firestore (/configuration/pricing).
     * Protected by Firestore security rules so only authorized admins can publish.
     */
    suspend fun publishPricingToCloud(
        updatedPlans: List<SubscriptionPlanConfig>,
        adminEmail: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val user = FirebaseAuth.getInstance().currentUser
                ?: throw IllegalAccessException("Sign in with the verified owner account before publishing prices.")
            if (!user.email.equals(FeatureControlOwner.EMAIL, ignoreCase = true) ||
                !adminEmail.equals(FeatureControlOwner.EMAIL, ignoreCase = true) ||
                !user.isEmailVerified
            ) {
                throw IllegalAccessException("Only the verified owner account can publish subscription prices.")
            }
            if (updatedPlans.isEmpty() || updatedPlans.any { it.priceInr <= 0 }) {
                throw IllegalArgumentException("Every enabled subscription plan must have a price greater than zero.")
            }
            user.getIdToken(true).await()

            val docRef = firestore.collection("configuration").document("pricing")
            val payload = hashMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to adminEmail
            )

            for (plan in updatedPlans) {
                payload["${plan.id}_price"] = plan.priceInr
                payload["${plan.id}_enabled"] = plan.isEnabled
                if (plan.badge != null) {
                    payload["${plan.id}_badge"] = plan.badge ?: FieldValue.delete()
                }
            }

            docRef.set(payload, SetOptions.merge()).await()
            _plansState.value = updatedPlans
            Log.d(TAG, "Successfully published updated pricing configuration to Firestore")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to publish pricing to Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun getPlanById(planId: String): SubscriptionPlanConfig {
        return _plansState.value.find { it.id == planId } ?: DEFAULT_CONFIGS[1]
    }
}
