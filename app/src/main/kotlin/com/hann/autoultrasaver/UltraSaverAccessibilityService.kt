package com.hann.autoultrasaver

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat

class UltraSaverAccessibilityService : AccessibilityService() {

  companion object {
    @Volatile
    var instance: UltraSaverAccessibilityService? = null
      private set

    fun hasSecureSettingsPermission(context: Context): Boolean =
      context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
        PackageManager.PERMISSION_GRANTED

    fun isServiceEnabled(context: Context): Boolean {
      if (instance != null) return true
      var boundIds = ""
      try {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val bound = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        boundIds = bound.joinToString(",") { it.id }
        if (bound.any {
            it.id.contains(context.packageName, ignoreCase = true) ||
              it.resolveInfo?.serviceInfo?.packageName == context.packageName
          }) {
          return true
        }
      } catch (e: Exception) {
        android.util.Log.e("OtoUltra", "am check failed", e)
      }
      val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
      )
      Log.d("OtoUltra", "isServiceEnabled check: inst=${instance != null}, bound=[$boundIds]")
      if (enabledServices == null) return false
      return enabledServices.split(':').any { entry ->
        entry.trim().contains(context.packageName, ignoreCase = true)
      }
    }

    /**
     * If WRITE_SECURE_SETTINGS is granted (via ADB), automatically re-enables our
     * AccessibilityService if HyperOS turned it off during Ultra Battery Saver.
     */
    fun ensureAccessibilityEnabled(context: Context): Boolean {
      if (isServiceEnabled(context)) return true
      if (!hasSecureSettingsPermission(context)) return false
      return try {
        val component = ComponentName(context, UltraSaverAccessibilityService::class.java).flattenToString()
        val current = Settings.Secure.getString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        val updated = if (current.isBlank()) {
          component
        } else {
          "$current:$component"
        }
        Settings.Secure.putString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
          updated
        )
        Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        TrackerStateHolder.update { it.copy(isAccessibilityEnabled = true) }
        true
      } catch (e: Exception) {
        android.util.Log.e("OtoUltra", "ensureAccessibilityEnabled failed", e)
        false
      }
    }

    fun isNormalBatterySaverActive(context: Context): Boolean {
      return try {
        Settings.Global.getInt(context.contentResolver, "low_power", 0) == 1
      } catch (e: Exception) {
        Log.e("OtoUltra", "isNormalBatterySaverActive failed", e)
        false
      }
    }

    fun hasDndAccess(context: Context): Boolean {
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      return nm.isNotificationPolicyAccessGranted
    }

    fun openDndSettings(context: Context) {
      try {
        context.startActivity(
          Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      } catch (_: Exception) {
      }
    }

    fun setDndEnabled(context: Context, enable: Boolean): Boolean {
      return try {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(
          if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
          else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        true
      } catch (e: Exception) {
        Log.e("OtoUltra", "setDndEnabled failed", e)
        false
      }
    }

    fun setNormalBatterySaver(context: Context, enable: Boolean): Boolean {
      if (hasSecureSettingsPermission(context)) {
        return try {
          Settings.Global.putInt(context.contentResolver, "low_power", if (enable) 1 else 0)
          if (enable && SaverPrefs.isDndOnSaverEnabled(context)) {
            setDndEnabled(context, true)
          }
          TrackerStateHolder.update {
            it.copy(
              statusMessage = if (enable) "Normal Pil Tasarrufu açıldı!" else "Normal Pil Tasarrufu kapatıldı."
            )
          }
          true
        } catch (_: Exception) {
          false
        }
      }
      if (enable) {
        try {
          context.startActivity(
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          )
        } catch (_: Exception) {
        }
      }
      return false
    }

    fun triggerConfiguredSaver(context: Context) {
      if (SaverPrefs.getSaverMode(context) == 1) {
        setNormalBatterySaver(context, true)
      } else {
        triggerUltraBatterySaver(context)
      }
    }

    fun triggerUltraBatterySaver(context: Context) {
      launchSuperPowerSettings(context, SaverPrefs.ACTION_ENABLE, "Ultra Pil Tasarrufu ekranı açılıyor...")
    }

    fun disableUltraBatterySaver(context: Context) {
      launchSuperPowerSettings(context, SaverPrefs.ACTION_DISABLE, "Normal moda dönülüyor...")
    }

    private fun launchSuperPowerSettings(context: Context, action: String, message: String) {
      val oem = OemBatterySaver.currentOemFamily()
      ensureAccessibilityEnabled(context)
      if (!isServiceEnabled(context)) {
        if (oem != OemFamily.XIAOMI && hasSecureSettingsPermission(context)) {
          val ok = setNormalBatterySaver(context, action == SaverPrefs.ACTION_ENABLE)
          if (ok) return
        }
        TrackerStateHolder.update {
          it.copy(statusMessage = "Hata: Erişilebilirlik servisi açık değil!")
        }
        Handler(Looper.getMainLooper()).post {
          Toast.makeText(
            context.applicationContext,
            "${OemBatterySaver.ultraFeatureLabel(oem)} için Erişilebilirlik servisini açmalısınız.",
            Toast.LENGTH_LONG
          ).show()
        }
        return
      }
      instance?.resetClickState()
      SaverPrefs.setPendingAction(context, action)
      TrackerStateHolder.update { it.copy(statusMessage = message) }
      val intents = OemBatterySaver.buildUltraSaverIntents(oem)
      var launched = false
      for (candidate in intents) {
        candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        try {
          context.startActivity(candidate)
          if (action == SaverPrefs.ACTION_ENABLE && SaverPrefs.isDndOnSaverEnabled(context)) {
            setDndEnabled(context, true)
          }
          launched = true
          break
        } catch (_: Exception) {
        }
      }
      if (!launched) {
        SaverPrefs.setPendingAction(context, SaverPrefs.ACTION_NONE)
        if (hasSecureSettingsPermission(context) &&
          setNormalBatterySaver(context, action == SaverPrefs.ACTION_ENABLE)
        ) {
          TrackerStateHolder.update {
            it.copy(statusMessage = "Ultra ekranı bulunamadı, Normal Pil Tasarrufu uygulandı.")
          }
        } else {
          TrackerStateHolder.update {
            it.copy(statusMessage = "${OemBatterySaver.ultraFeatureLabel(oem)} ekranı açılamadı.")
          }
        }
      }
    }
  }

  @Volatile
  private var switchClickedAt = 0L
  private var screenReceiverRegistered = false
  private val serviceHandler = Handler(Looper.getMainLooper())
  private val followUpRunnable = Runnable { processActiveWindow() }

  fun resetClickState() {
    switchClickedAt = 0L
  }

  private val screenStateReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
      val action = intent?.action ?: return
      val appCtx = context.applicationContext
      when (action) {
        Intent.ACTION_SCREEN_OFF -> {
          MonitorScheduler.cancelChecks(appCtx)
          MonitorScheduler.scheduleNightIdleCheck(appCtx)
          BackgroundWork.run {
            SaverPrefs.recordChargingScreenTick(appCtx, false)
          }
        }
        Intent.ACTION_SCREEN_ON,
        Intent.ACTION_POWER_DISCONNECTED -> {
          MonitorScheduler.cancelNightIdleCheck(appCtx)
          if (action == Intent.ACTION_POWER_DISCONNECTED) {
            SaverPrefs.clearChargeGuardSent(appCtx)
          }
          BackgroundWork.run {
            if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
              MonitorScheduler.evaluateAndScheduleNext(appCtx)
            }
          }
        }
        Intent.ACTION_POWER_CONNECTED -> {
          BackgroundWork.run {
            if (SaverPrefs.isAutoDisableNormalOnCharge(appCtx) &&
              isNormalBatterySaverActive(appCtx)
            ) {
              setNormalBatterySaver(appCtx, false)
            }
            UltraSaverWidgetProvider.updateAll(appCtx)
          }
        }
      }
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    TrackerStateHolder.update { it.copy(isAccessibilityEnabled = true) }
    try {
      serviceInfo?.let { info ->
        info.packageNames = OemBatterySaver.supportedAccessibilityPackages().toTypedArray()
        setServiceInfo(info)
      }
    } catch (e: Exception) {
      Log.w("OtoUltra", "Could not narrow accessibility package filter", e)
    }
    if (!screenReceiverRegistered) {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
      }
      ContextCompat.registerReceiver(
        this,
        screenStateReceiver,
        filter,
        ContextCompat.RECEIVER_NOT_EXPORTED
      )
      screenReceiverRegistered = true
    }
  }

  override fun onUnbind(intent: Intent?): Boolean {
    cleanupService()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    cleanupService()
    super.onDestroy()
  }

  private fun cleanupService() {
    instance = null
    serviceHandler.removeCallbacks(followUpRunnable)
    TrackerStateHolder.update { it.copy(isAccessibilityEnabled = false) }
    if (screenReceiverRegistered) {
      try { unregisterReceiver(screenStateReceiver) } catch (_: Exception) {}
      screenReceiverRegistered = false
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    processActiveWindow()
  }

  private fun processActiveWindow() {
    val action = SaverPrefs.getPendingAction(this)
    if (action == SaverPrefs.ACTION_NONE) return
    val root = rootInActiveWindow ?: return
    val pkg = root.packageName?.toString() ?: return
    val oem = OemBatterySaver.currentOemFamily()
    if (pkg !in OemBatterySaver.supportedAccessibilityPackages(oem)) return

    val now = System.currentTimeMillis()
    val clickedRecently = switchClickedAt > 0L && (now - switchClickedAt) < 15_000L
    // 1. Check dialog positive button immediately; text-based fallback only after switch click
    val confirmNode = findConfirmButton(root, allowTextFallback = clickedRecently)
    if (confirmNode != null) {
      confirmNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      switchClickedAt = now
      serviceHandler.removeCallbacks(followUpRunnable)
      SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
      TrackerStateHolder.update {
        it.copy(
          statusMessage = if (action == SaverPrefs.ACTION_ENABLE)
            "${OemBatterySaver.ultraFeatureLabel(oem)} etkinleştirildi!"
          else
            "Normal moda dönüldü!"
        )
      }
      return
    }

    val cooldownMs = if (oem == OemFamily.SAMSUNG) 550L else 1500L
    if (now - switchClickedAt < cooldownMs) return

    // 2. Find the main "Ultra pil tasarrufu" switch row
    val targetSwitch = findUltraSaverSwitch(root) ?: return
    val wantChecked = (action == SaverPrefs.ACTION_ENABLE)
    @Suppress("DEPRECATION")
    val currentlyChecked = targetSwitch.isChecked

    if (currentlyChecked != wantChecked) {
      val clicked = clickNodeOrParent(targetSwitch)
      if (clicked) {
        switchClickedAt = now
        if (!wantChecked) {
          // Turning OFF usually doesn't show a confirmation dialog
          SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
        } else if (oem == OemFamily.SAMSUNG) {
          serviceHandler.removeCallbacks(followUpRunnable)
          serviceHandler.postDelayed(followUpRunnable, 650L)
        }
        TrackerStateHolder.update {
          it.copy(
            statusMessage = if (wantChecked)
              "Anahtara basıldı, onay bekleniyor..."
            else
              "${OemBatterySaver.ultraFeatureLabel(oem)} kapatılıyor..."
          )
        }
      }
    } else if (oem == OemFamily.SAMSUNG && wantChecked) {
      // On One UI, Standart/Maksimum radio buttons are enabled after main switch is ON
      val maxModeRow = findSamsungMaximumModeRow(root)
      if (maxModeRow != null && maxModeRow.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
        switchClickedAt = now
        serviceHandler.removeCallbacks(followUpRunnable)
        serviceHandler.postDelayed(followUpRunnable, 850L)
        TrackerStateHolder.update {
          it.copy(statusMessage = "Maksimum Güç Tasarrufu seçiliyor...")
        }
      } else {
        serviceHandler.removeCallbacks(followUpRunnable)
        SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
        TrackerStateHolder.update {
          it.copy(statusMessage = "Maksimum Güç Tasarrufu etkinleştirildi!")
        }
      }
    } else {
      SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
      TrackerStateHolder.update {
        it.copy(
          statusMessage = if (wantChecked)
            "${OemBatterySaver.ultraFeatureLabel(oem)} zaten açık."
          else
            "Zaten normal modda."
        )
      }
    }
  }

  override fun onInterrupt() = Unit

  private fun findSamsungMaximumModeRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    val candidates = (root.findAccessibilityNodeInfosByText("Maksimum") ?: emptyList()) +
      (root.findAccessibilityNodeInfosByText("Maximum") ?: emptyList())
    for (textNode in candidates) {
      val txt = textNode.text?.toString()?.trim()?.lowercase() ?: continue
      if (txt != "maksimum" && txt != "maximum") continue
      var row: AccessibilityNodeInfo? = textNode.parent
      while (row != null && !(row.isClickable && row.isEnabled)) {
        row = row.parent
      }
      if (row != null && hasUncheckedRadioButton(row)) {
        return row
      }
    }
    return null
  }

  private fun hasUncheckedRadioButton(node: AccessibilityNodeInfo): Boolean {
    if (node.isCheckable &&
      node.className?.toString()?.contains("RadioButton") == true &&
      !@Suppress("DEPRECATION") node.isChecked
    ) {
      return true
    }
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (hasUncheckedRadioButton(child)) return true
    }
    return false
  }

  private fun findUltraSaverSwitch(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (OemBatterySaver.currentOemFamily() == OemFamily.SAMSUNG) {
      val seslSwitches = root.findAccessibilityNodeInfosByViewId("com.samsung.android.lool:id/sesl_switchbar_switch")
      val seslSwitch = seslSwitches?.firstOrNull { it.isCheckable }
      if (seslSwitch != null) return seslSwitch
    }
    val keywords = OemBatterySaver.ultraSwitchKeywords()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.isCheckable) {
        val ownText = "${node.contentDescription ?: ""} ${node.text ?: ""}".lowercase()
        val parentText = "${node.parent?.contentDescription ?: ""} ${node.parent?.text ?: ""} " +
          "${node.parent?.parent?.contentDescription ?: ""} ${node.parent?.parent?.text ?: ""}"
        val combined = "$ownText ${parentText.lowercase()}"
        if (keywords.any { combined.contains(it) }) {
          return node
        }
        val parent = node.parent
        if (parent != null && hasMatchingChildText(parent, keywords)) {
          return node
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.isCheckable && node.className?.toString()?.contains("Switch") == true) {
        return node
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return null
  }

  private fun hasMatchingChildText(parent: AccessibilityNodeInfo, keywords: List<String>): Boolean {
    return hasMatchingDescendantText(parent, keywords, maxDepth = 1)
  }

  private fun hasMatchingDescendantText(
    node: AccessibilityNodeInfo,
    keywords: List<String>,
    maxDepth: Int
  ): Boolean {
    if (maxDepth < 0) return false
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val txt = "${child.text ?: ""} ${child.contentDescription ?: ""}".lowercase()
      if (keywords.any { txt.contains(it) }) return true
      if (maxDepth > 0 && hasMatchingDescendantText(child, keywords, maxDepth - 1)) return true
    }
    return false
  }

  private fun findConfirmButton(root: AccessibilityNodeInfo, allowTextFallback: Boolean): AccessibilityNodeInfo? {
    val byId = root.findAccessibilityNodeInfosByViewId("android:id/button1")
    if (!byId.isNullOrEmpty()) {
      val btn = byId.firstOrNull { it.isClickable && it.isEnabled }
      if (btn != null) return btn
    }
    if (!allowTextFallback) return null
    val keywords = listOf(
      "tamam", "etkinleştir", "aç", "kapat", "çık", "sınırla", "devam", "kabul",
      "ok", "turn on", "enable", "turn off", "limit", "continue", "done"
    )
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      val txt = node.text?.toString()?.trim()?.lowercase() ?: ""
      if (node.isClickable && node.isEnabled && keywords.any { txt == it }) {
        return node
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return null
  }

  private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
    var current: AccessibilityNodeInfo? = node
    while (current != null) {
      if (current.isClickable && current.isEnabled) {
        return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
      current = current.parent
    }
    return false
  }
}
