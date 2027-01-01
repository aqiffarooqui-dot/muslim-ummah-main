package com.example.data.sync

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log

object ApkDownloadManager {
    private const val PREFS = "muslim_ummah_apk_update"
    private const val KEY_DOWNLOAD_ID = "download_id"
    private const val TAG = "ApkDownloadManager"

    fun enqueue(context: Context, url: String): Long {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Muslim Ummah update")
            .setDescription("Downloading the latest app update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "muslim-ummah-update.apk")
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_DOWNLOAD_ID, id).apply()
        return id
    }

    fun installPendingUpdate(context: Context, requestPermission: Boolean = true): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id < 0L) return false
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return false
        val status = try {
            if (!cursor.moveToFirst()) return false
            cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        } finally {
            cursor.close()
        }
        if (status == DownloadManager.STATUS_FAILED) {
            prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
            Log.e(TAG, "APK download failed")
            return false
        }
        if (status != DownloadManager.STATUS_SUCCESSFUL) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:\${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return false
        }

        val apkUri = manager.getUriForDownloadedFile(id) ?: return false
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(installIntent)
            prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
            true
        } catch (error: Exception) {
            Log.e(TAG, "Unable to open Android package installer", error)
            false
        }
    }
}

class ApkDownloadCompletedReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
            ApkDownloadManager.installPendingUpdate(context)
        }
    }
}
