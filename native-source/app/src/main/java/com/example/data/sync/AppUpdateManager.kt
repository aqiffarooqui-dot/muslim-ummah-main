package com.example.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AppUpdateInfo(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val latestVersion: String = "1.0.0",
    val latestVersionCode: Int = 0,
    val whatsNew: List<String> = emptyList(),
    val downloadUrl: String? = null,
    val isMandatory: Boolean = false,
    val hasUpdate: Boolean = false,
    val isPreview: Boolean = false
)

object AppUpdateManager {
    private const val TAG = "AppUpdateManager"
    private const val OWNER_EMAIL = "aqiffarooqui@gmail.com"
    private const val PUBLIC_CONFIG_URL = "https://raw.githubusercontent.com/aqiffarooqui-dot/muslim-ummah-main/main/update.json"
    private const val PREVIEW_CONFIG_URL = "https://raw.githubusercontent.com/aqiffarooqui-dot/muslim-ummah-main/main/preview.json"
    private val currentVersion: String get() = BuildConfig.VERSION_NAME
    private val currentVersionCode: Int get() = BuildConfig.VERSION_CODE
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val scope = CoroutineScope(Dispatchers.IO)
    private val httpClient by lazy { OkHttpClient.Builder().retryOnConnectionFailure(true).build() }
    private var previewCandidate: AppUpdateInfo? = null

    private val _updateState = MutableStateFlow(AppUpdateInfo(currentVersion = currentVersion))
    val updateState: StateFlow<AppUpdateInfo> = _updateState.asStateFlow()
    private val _checkMessage = MutableStateFlow<String?>(null)
    val checkMessage: StateFlow<String?> = _checkMessage.asStateFlow()

    init {
        listenForPublicReleases()
        checkForUpdates()
        // Refresh private preview/public metadata periodically while the app remains open.
        scope.launch {
            while (true) {
                delay(30L * 60L * 1000L)
                checkForUpdates()
            }
        }
    }

    private fun isOwnerTester(): Boolean {
        val user = FirebaseAuth.getInstance().currentUser
        return user?.email.equals(OWNER_EMAIL, ignoreCase = true) && user?.isEmailVerified == true
    }

    /** Manual and startup check. Owner receives preview.json; everyone else receives update.json. */
    fun checkForUpdates() {
        _checkMessage.value = "Checking for updates…"
        scope.launch {
            val ownerPreview = isOwnerTester()
            val url = if (ownerPreview) PREVIEW_CONFIG_URL else PUBLIC_CONFIG_URL
            try {
                val request = Request.Builder().url(url)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        _checkMessage.value = "Update check failed (HTTP ${response.code}). Please try again."
                        Log.w(TAG, "OTA metadata request failed: HTTP ${response.code}")
                        return@launch
                    }
                    val body = response.body?.string()
                    if (body.isNullOrBlank()) {
                        _checkMessage.value = "No update information was returned."
                        return@launch
                    }
                    val config = JSONObject(body)
                    val candidate = parseConfig(config, ownerPreview)
                    if (ownerPreview) previewCandidate = candidate
                    applyCandidate(candidate)
                    _checkMessage.value = if (candidate.hasUpdate) {
                        if (ownerPreview) "Preview update found. Only your owner account can see it." else "Update available."
                    } else {
                        "You're using the latest available version."
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "OTA check failed: ${e.message}", e)
                _checkMessage.value = "Could not check updates. Check your internet connection and try again."
            }
        }
    }

    private fun parseConfig(config: JSONObject, preview: Boolean): AppUpdateInfo {
        val latest = config.optString("latestVersion", currentVersion)
        val latestCode = config.optInt("latestVersionCode", 0)
        val url = config.optString("downloadUrl").takeIf { it.isNotBlank() }
        val notesJson = config.optJSONArray("whatsNew")
        val notes = buildList {
            if (notesJson != null) for (index in 0 until notesJson.length()) {
                notesJson.optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        return AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = latest,
            latestVersionCode = latestCode,
            whatsNew = notes,
            downloadUrl = url,
            isMandatory = config.optBoolean("isMandatory", false),
            hasUpdate = isUpdateNewer(currentVersionCode, latestCode, currentVersion, latest) && !url.isNullOrBlank(),
            isPreview = preview
        )
    }

    private fun listenForPublicReleases() {
        try {
            firestore.collection("configuration").document("app_update")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Public release listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    val latest = snapshot.getString("latestVersion") ?: currentVersion
                    val latestCode = (snapshot.getLong("latestVersionCode") ?: 0L).toInt()
                    val url = snapshot.getString("downloadUrl")
                    val notes = snapshot.get("whatsNew") as? List<*>
                    val candidate = AppUpdateInfo(
                        currentVersion = currentVersion,
                        latestVersion = latest,
                        latestVersionCode = latestCode,
                        whatsNew = notes?.mapNotNull { it?.toString() } ?: emptyList(),
                        downloadUrl = url,
                        isMandatory = snapshot.getBoolean("isMandatory") ?: false,
                        hasUpdate = isUpdateNewer(currentVersionCode, latestCode, currentVersion, latest) && !url.isNullOrBlank()
                    )
                    applyCandidate(candidate)
                }
        } catch (e: Exception) {
            Log.w(TAG, "Could not initialize public release listener: ${e.message}")
        }
    }

    private fun applyCandidate(candidate: AppUpdateInfo) {
        val current = _updateState.value
        // Keep the newest candidate when both the private preview and public release exist.
        if (candidate.latestVersionCode >= current.latestVersionCode || !current.hasUpdate) {
            _updateState.value = candidate
        }
    }

    fun releasePreviewForEveryone(onResult: (Result<Unit>) -> Unit) {
        if (!isOwnerTester()) {
            onResult(Result.failure(IllegalAccessException("Only the verified owner account can publish a public release.")))
            return
        }
        val preview = previewCandidate
        if (preview == null || preview.downloadUrl.isNullOrBlank() || preview.latestVersionCode > currentVersionCode) {
            onResult(Result.failure(IllegalStateException("No valid preview APK is available. Check for updates first.")))
            return
        }
        val payload = mapOf(
            "latestVersion" to preview.latestVersion,
            "latestVersionCode" to preview.latestVersionCode,
            "downloadUrl" to preview.downloadUrl,
            "isMandatory" to preview.isMandatory,
            "whatsNew" to preview.whatsNew,
            "channel" to "public",
            "releasedBy" to OWNER_EMAIL,
            "releasedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        firestore.collection("configuration").document("app_update").set(payload)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun isUpdateNewer(currentCode: Int, candidateCode: Int, current: String, candidate: String): Boolean {
        if (candidateCode > 0 && currentCode > 0) return candidateCode > currentCode
        return isVersionNewer(current, candidate)
    }

    private fun isVersionNewer(current: String, candidate: String): Boolean {
        return try {
            val curParts = current.split(".").map { it.toIntOrNull() ?: 0 }
            val canParts = candidate.split(".").map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(curParts.size, canParts.size)) {
                val c = curParts.getOrElse(i) { 0 }
                val target = canParts.getOrElse(i) { 0 }
                if (target > c) return true
                if (target < c) return false
            }
            false
        } catch (_: Exception) { false }
    }

    fun launchUpdate(context: Context, url: String?) {
        if (url.isNullOrBlank()) {
            _checkMessage.value = "The update download link is unavailable."
            return
        }
        try {
            ApkDownloadManager.enqueue(context, url)
            _checkMessage.value = "Download started. Android will ask you to install it when the APK is ready."
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start APK download: $url", e)
            _checkMessage.value = "Could not start the APK download. Please try again."
        }
    }

    fun dismissUpdate() {
        _updateState.value = _updateState.value.copy(hasUpdate = false)
    }
}
