package com.emad.datafirewall

import android.content.Context
import android.content.pm.PackageManager

class FirewallManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val appPackageName = context.packageName

    companion object {
        private const val PREFS_NAME = "firewall_prefs"
        private const val KEY_ALLOWED = "allowed_packages"
        private const val KEY_DURATION = "duration_minutes"
        private const val KEY_ENABLED = "firewall_enabled"

        val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b"
        )
        val DURATION_OPTIONS = listOf(0, 5, 15, 30, 60) // 0 = دائم
    }

    fun getAllowedPackages(): MutableSet<String> {
        val saved = prefs.getStringSet(KEY_ALLOWED, null)
        return if (saved != null) {
            saved.toMutableSet()
        } else {
            WHATSAPP_PACKAGES.toMutableSet().also { setAllowedPackages(it) }
        }
    }

    fun setAllowedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_ALLOWED, packages.toSet()).apply()
    }

    fun isAllowed(packageName: String): Boolean {
        return getAllowedPackages().contains(packageName)
    }

    fun setAppAllowed(packageName: String, allowed: Boolean) {
        val current = getAllowedPackages()
        if (allowed) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        setAllowedPackages(current)
    }

    fun setWhatsAppOnly() {
        setAllowedPackages(WHATSAPP_PACKAGES)
    }

    fun allowAll(installedPackages: Collection<String>) {
        setAllowedPackages(installedPackages.toSet())
    }

    fun clearAllAllowed() {
        setAllowedPackages(emptySet())
    }

    /**
     * القائمة النهائية التي تُمرَّر إلى VpnService:
     * تشمل التطبيقات المسموحة + حزمة التطبيق نفسه لتفادي أي تعارض.
     */
    fun getBypassPackagesForVpn(): List<String> {
        return (getAllowedPackages() + appPackageName).distinct()
    }

    fun getDurationMinutes(): Int = prefs.getInt(KEY_DURATION, 0)

    fun setDurationMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_DURATION, minutes).apply()
    }

    fun cycleDurationMinutes(): Int {
        val current = getDurationMinutes()
        val idx = DURATION_OPTIONS.indexOf(current)
        val next = DURATION_OPTIONS[(idx + 1) % DURATION_OPTIONS.size]
        setDurationMinutes(next)
        return next
    }

    fun setFirewallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isFirewallEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun getAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }
}
