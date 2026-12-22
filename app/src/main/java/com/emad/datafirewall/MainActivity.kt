package com.emad.datafirewall

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private val vpnRequestCode = 100

    private lateinit var manager: FirewallManager
    private lateinit var statusText: TextView
    private lateinit var allowedSummaryText: TextView
    private lateinit var toggleBtn: Button
    private lateinit var timerBtn: Button
    private lateinit var appsContainer: LinearLayout

    private var installedUserApps: List<ApplicationInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = FirewallManager(this)

        buildUI()
        loadInstalledApps()
        refreshAllUI()
    }

    override fun onResume() {
        super.onResume()
        refreshAllUI()
    }

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(36, 48, 36, 36)
        }

        val title = TextView(this).apply {
            text = "حارس البيانات (أوفلاين)"
            textSize = 22f
            setTextColor(Color.parseColor("#E0E0E0"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }
        root.addView(title)

        statusText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        root.addView(statusText)

        allowedSummaryText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#A5D6A7"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 22)
        }
        root.addView(allowedSummaryText)

        toggleBtn = Button(this).apply {
            textSize = 17f
            setTextColor(Color.WHITE)
            background = roundedBg("#2E7D32", 24f)
            setPadding(24, 28, 24, 28)
            setOnClickListener {
                if (FirewallVpnService.isRunning) stopFirewall() else prepareAndStartFirewall()
            }
        }
        root.addView(toggleBtn)

        // أزرار التحكم السريع بالمسموح والمؤقت
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 20, 0, 10)
        }

        timerBtn = Button(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E0E0E0"))
            background = roundedBg("#262626", 18f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 10, 0)
            }
            setOnClickListener {
                manager.cycleDurationMinutes()
                updateTimerText()
                if (FirewallVpnService.isRunning) refreshFirewall()
            }
        }
        row1.addView(timerBtn)

        val whatsappOnlyBtn = Button(this).apply {
            text = "واتساب فقط"
            textSize = 14f
            setTextColor(Color.parseColor("#E0E0E0"))
            background = roundedBg("#1F3A3D", 18f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(10, 0, 0, 0)
            }
            setOnClickListener {
                manager.setWhatsAppOnly()
                renderAppsList()
                refreshAllUI()
                if (FirewallVpnService.isRunning) refreshFirewall()
            }
        }
        row1.addView(whatsappOnlyBtn)
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 18)
        }

        val allowAllBtn = Button(this).apply {
            text = "سماح للكل"
            textSize = 13f
            setTextColor(Color.parseColor("#E0E0E0"))
            background = roundedBg("#242424", 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 10, 0)
            }
            setOnClickListener {
                manager.allowAll(installedUserApps.map { it.packageName })
                renderAppsList()
                refreshAllUI()
                if (FirewallVpnService.isRunning) refreshFirewall()
            }
        }
        row2.addView(allowAllBtn)

        val blockAllBtn = Button(this).apply {
            text = "حجب الكل"
            textSize = 13f
            setTextColor(Color.parseColor("#E0E0E0"))
            background = roundedBg("#242424", 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(10, 0, 0, 0)
            }
            setOnClickListener {
                manager.clearAllAllowed()
                renderAppsList()
                refreshAllUI()
                if (FirewallVpnService.isRunning) refreshFirewall()
            }
        }
        row2.addView(blockAllBtn)
        root.addView(row2)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        appsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(appsContainer)
        root.addView(scrollView)

        setContentView(root)
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val allowed = manager.getAllowedPackages()
        installedUserApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { app ->
                val isUserApp = (app.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                (isUserApp || allowed.contains(app.packageName)) && app.packageName != packageName
            }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        renderAppsList()
    }

    private fun renderAppsList() {
        appsContainer.removeAllViews()
        val pm = packageManager
        val allowed = manager.getAllowedPackages()

        val allowedApps = installedUserApps.filter { allowed.contains(it.packageName) }
        val blockedApps = installedUserApps.filter { !allowed.contains(it.packageName) }

        addSectionHeader("المسموح لهم بالإنترنت (${allowedApps.size})")
        if (allowedApps.isEmpty()) {
            addEmptyHint("لا يوجد أي تطبيق مسموح حالياً (الكل محجوب)")
        } else {
            allowedApps.forEach { addAppRow(pm, it, isAllowedInitial = true) }
        }

        addSectionHeader("المحجوبون (${blockedApps.size})")
        blockedApps.forEach { addAppRow(pm, it, isAllowedInitial = false) }
    }

    private fun addSectionHeader(title: String) {
        val tv = TextView(this).apply {
            text = title
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#B0B0B0"))
            setPadding(0, 18, 0, 10)
        }
        appsContainer.addView(tv)
    }

    private fun addEmptyHint(text: String) {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(Color.parseColor("#7A7A7A"))
            setPadding(8, 8, 8, 12)
        }
        appsContainer.addView(tv)
    }

    private fun addAppRow(pm: PackageManager, app: ApplicationInfo, isAllowedInitial: Boolean) {
        val pkg = app.packageName
        val label = pm.getApplicationLabel(app).toString()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(if (isAllowedInitial) "#1A2B22" else "#1E1E1E", 16f)
            setPadding(28, 22, 28, 22)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 12)
            }
        }

        val nameView = TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.parseColor("#E0E0E0"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val switchView = Switch(this).apply {
            isChecked = isAllowedInitial
            setOnCheckedChangeListener { _, checked ->
                manager.setAppAllowed(pkg, checked)
                renderAppsList()
                refreshAllUI()
                if (FirewallVpnService.isRunning) refreshFirewall()
            }
        }

        row.addView(nameView)
        row.addView(switchView)
        appsContainer.addView(row)
    }

    private fun refreshAllUI() {
        updateTimerText()
        val allowed = manager.getAllowedPackages()
        val names = allowed.take(3).joinToString("، ") { manager.getAppLabel(packageManager, it) }
        allowedSummaryText.text = if (allowed.isEmpty()) {
            "المسموح: لا يوجد"
        } else if (allowed.size > 3) {
            "المسموح (${allowed.size}): $names..."
        } else {
            "المسموح (${allowed.size}): $names"
        }

        if (FirewallVpnService.isRunning) {
            statusText.text = "الحماية مفعّلة"
            statusText.setTextColor(Color.parseColor("#66BB6A"))
            toggleBtn.text = "إيقاف الحماية"
            toggleBtn.background = roundedBg("#C62828", 24f)
        } else {
            statusText.text = "الحماية متوقفة (الإنترنت مفتوح للجميع)"
            statusText.setTextColor(Color.parseColor("#9E9E9E"))
            toggleBtn.text = "تشغيل الحماية"
            toggleBtn.background = roundedBg("#2E7D32", 24f)
        }
    }

    private fun updateTimerText() {
        val d = manager.getDurationMinutes()
        timerBtn.text = if (d == 0) "المؤقت: دائم" else "المؤقت: $d د"
    }

    private fun prepareAndStartFirewall() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            startActivityForResult(intent, vpnRequestCode)
        } else {
            startFirewall()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == vpnRequestCode && resultCode == RESULT_OK) {
            startFirewall()
        }
    }

    private fun startFirewall() {
        val intent = Intent(this, FirewallVpnService::class.java).apply {
            action = FirewallVpnService.ACTION_START
            putExtra(FirewallVpnService.EXTRA_DURATION_MINUTES, manager.getDurationMinutes())
        }
        startService(intent)
        FirewallVpnService.isRunning = true
        refreshAllUI()
    }

    private fun refreshFirewall() {
        val intent = Intent(this, FirewallVpnService::class.java).apply {
            action = FirewallVpnService.ACTION_REFRESH
        }
        startService(intent)
    }

    private fun stopFirewall() {
        val intent = Intent(this, FirewallVpnService::class.java).apply {
            action = FirewallVpnService.ACTION_STOP
        }
        startService(intent)
        FirewallVpnService.isRunning = false
        refreshAllUI()
    }

    private fun roundedBg(hexColor: String, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hexColor))
            cornerRadius = radius
        }
    }
}
