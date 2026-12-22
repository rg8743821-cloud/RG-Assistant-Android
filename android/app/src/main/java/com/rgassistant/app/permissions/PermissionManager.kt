package com.rgassistant.app.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.rgassistant.app.data.model.PermissionSnapshot

/**
 * Strictly tracks ONLY the 3 permissions RG Assistant needs:
 * 1. READ_CONTACTS
 * 2. CALL_PHONE
 * 3. RECORD_AUDIO
 *
 * Also checks Android battery optimization status so background "Hey RG"
 * listening isn't killed prematurely by OEM power managers.
 */
object PermissionManager {

    val REQUIRED_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.RECORD_AUDIO
    )

    fun snapshot(context: Context): PermissionSnapshot {
        return PermissionSnapshot(
            readContactsGranted = isGranted(context, Manifest.permission.READ_CONTACTS),
            callPhoneGranted = isGranted(context, Manifest.permission.CALL_PHONE),
            recordAudioGranted = isGranted(context, Manifest.permission.RECORD_AUDIO),
            ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context)
        )
    }

    fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun missingPermissions(context: Context): Array<String> {
        return REQUIRED_PERMISSIONS.filterNot { isGranted(context, it) }.toTypedArray()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            openAppSettings(context)
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openTtsSettings(context: Context) {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            openAppSettings(context)
        }
    }
}
