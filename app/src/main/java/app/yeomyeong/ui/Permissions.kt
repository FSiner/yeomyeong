package app.yeomyeong.ui

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.yeomyeong.alarm.Scheduler

data class Perms(
    val overlay: Boolean,
    val usage: Boolean,
    val camera: Boolean,
    val battery: Boolean,
    val notifications: Boolean,
    val exact: Boolean,
) {
    /** 이것들이 없으면 잠금이 제대로 덮이지 않는다. */
    val lockReady get() = overlay && usage && camera
    val all get() = lockReady && battery && notifications && exact

    companion object {
        fun read(context: Context): Perms {
            val pm = context.getSystemService(PowerManager::class.java)
            return Perms(
                overlay = Settings.canDrawOverlays(context),
                usage = hasUsage(context),
                camera = granted(context, Manifest.permission.CAMERA),
                battery = pm.isIgnoringBatteryOptimizations(context.packageName),
                notifications = Build.VERSION.SDK_INT < 33 || granted(context, Manifest.permission.POST_NOTIFICATIONS),
                exact = Scheduler.canExact(context),
            )
        }

        private fun granted(context: Context, p: String) =
            ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

        @Suppress("DEPRECATION")
        private fun hasUsage(context: Context): Boolean {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            return if (mode == AppOpsManager.MODE_DEFAULT) {
                granted(context, Manifest.permission.PACKAGE_USAGE_STATS)
            } else {
                mode == AppOpsManager.MODE_ALLOWED
            }
        }
    }
}

object PermIntents {
    private fun pkg(context: Context) = Uri.parse("package:${context.packageName}")

    fun overlay(context: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg(context))
    fun usage(@Suppress("UNUSED_PARAMETER") context: Context) = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    fun battery(context: Context) = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(context))
    fun exact(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(context))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(context))
    fun appDetails(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(context))

    fun open(context: Context, intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(appDetails(context)) } }
    }
}
