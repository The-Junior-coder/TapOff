package com.tapoff.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

object AccessibilityUtils {

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (PowerAccessibilityService.isRunning) {
            return true
        }

        val expectedComponent = ComponentName(context, PowerAccessibilityService::class.java)
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val enabledServices = am?.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        if (enabledServices != null) {
            for (serviceInfo in enabledServices) {
                val resolveInfo = serviceInfo.resolveInfo?.serviceInfo ?: continue
                if (resolveInfo.packageName == expectedComponent.packageName &&
                    resolveInfo.name == expectedComponent.className
                ) {
                    return true
                }
            }
        }

        val enabledSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val flattened = expectedComponent.flattenToString()
        val shortFlattened = expectedComponent.flattenToShortString()
        return enabledSetting.split(':').any {
            it.equals(flattened, ignoreCase = true) ||
                it.equals(shortFlattened, ignoreCase = true)
        }
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        val accessibilityIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(accessibilityIntent)
            true
        } catch (_: Exception) {
            val fallbackIntent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(fallbackIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
