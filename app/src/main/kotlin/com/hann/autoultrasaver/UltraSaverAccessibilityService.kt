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
import android.os.SystemClock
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

    private val rebindLock = Any()
    @Volatile
    private var lastRebindAttemptElapsedMs = 0L

    fun hasSecureSettingsPermission(context: Context): Boolean =
      context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
        PackageManager.PERMISSION_GRANTED

    internal fun matchesPackageEntry(entry: String, packageName: String): Boolean {
      val trimmed = entry.trim()
      if (trimmed.isEmpty()) return false
      val slashIdx = trimmed.indexOf('/')
      val entryPkg = if (slashIdx > 0) trimmed.substring(0, slashIdx) else trimmed
      return entryPkg.equals(packageName, ignoreCase = true)
    }

    internal fun isServiceBoundInSystem(context: Context): Boolean {
      return try {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val bound = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        bound.any {
          it.resolveInfo?.serviceInfo?.packageName == context.packageName ||
            it.id.startsWith("${context.packageName}/", ignoreCase = true)
        }
      } catch (e: Exception) {
        Log.e("OtoUltra", "am check failed", e)
        false
      }
    }

    internal fun isServiceListedInSecureSettings(context: Context): Boolean {
      val globallyEnabled = try {
        Settings.Secure.getInt(
          context.contentResolver,
          Settings.Secure.ACCESSIBILITY_ENABLED,
          0
        ) == 1
      } catch (_: Exception) {
        false
      }
      if (!globallyEnabled) return false
      val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
      ) ?: return false
      return enabledServices.split(':').any { entry ->
        matchesPackageEntry(entry, context.packageName)
      }
    }

    internal data class ServiceUpdatePlan(
      val alreadyListed: Boolean,
      val withoutUs: String,
      val restored: String
    )

    internal fun planAccessibilityServicesUpdate(
      current: String,
      component: String,
      packageName: String
    ): ServiceUpdatePlan {
      val entries = current.split(':').map { it.trim() }.filter { it.isNotEmpty() }
      val alreadyListed = entries.any {
        it.equals(component, ignoreCase = true) || matchesPackageEntry(it, packageName)
      }
      val withoutUs = entries.filterNot {
        it.equals(component, ignoreCase = true) || matchesPackageEntry(it, packageName)
      }.joinToString(":")
      val restored = if (withoutUs.isBlank()) component else "$withoutUs:$component"
      return ServiceUpdatePlan(
        alreadyListed = alreadyListed,
        withoutUs = withoutUs,
        restored = restored
      )
    }

    fun isServiceEnabled(context: Context): Boolean {
      if (instance != null || isServiceBoundInSystem(context)) return true
      return isServiceListedInSecureSettings(context)
    }

    /**
     * If WRITE_SECURE_SETTINGS is granted (via ADB), automatically re-enables our
     * AccessibilityService if HyperOS turned it off during Ultra Battery Saver.
     * Never cycles/toggles an already-bound service.
     */
    fun ensureAccessibilityEnabled(
      context: Context,
      forceRebindIfListed: Boolean = false
    ): Boolean {
      if (instance != null || isServiceBoundInSystem(context)) return true
      if (!hasSecureSettingsPermission(context)) return isServiceEnabled(context)
      return synchronized(rebindLock) {
        if (instance != null || isServiceBoundInSystem(context)) return@synchronized true
        try {
          val cr = context.contentResolver
          val component = ComponentName(context, UltraSaverAccessibilityService::class.java).flattenToString()
          val current = Settings.Secure.getString(
            cr,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
          ) ?: ""
          val globallyEnabled = Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
          val plan = planAccessibilityServicesUpdate(current, component, context.packageName)

          if (plan.alreadyListed) {
            if (!globallyEnabled) {
              Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }
            // Give the system a brief window to finish an in-flight bind on cold start or after restoring ACCESSIBILITY_ENABLED=1
            if ((!forceRebindIfListed || !globallyEnabled) && Looper.myLooper() != Looper.getMainLooper()) {
              repeat(4) {
                if (instance != null || isServiceBoundInSystem(context)) return@synchronized true
                try { Thread.sleep(100L) } catch (_: InterruptedException) {}
              }
            }
            if (instance != null || isServiceBoundInSystem(context)) {
              TrackerStateHolder.update { it.copy(isAccessibilityEnabled = true) }
              return@synchronized true
            }
            // Never wipe/cycle ENABLED_ACCESSIBILITY_SERVICES during passive checks (onResume,
            // BootReceiver, MonitorScheduler) when the service is already listed in Settings.
            if (!forceRebindIfListed) {
              val listed = isServiceListedInSecureSettings(context)
              TrackerStateHolder.update { it.copy(isAccessibilityEnabled = listed) }
              return@synchronized listed
            }
            val now = SystemClock.elapsedRealtime()
            val cooldownPassed = lastRebindAttemptElapsedMs == 0L || (now - lastRebindAttemptElapsedMs) >= 15_000L
            if (!cooldownPassed) {
              val listed = isServiceListedInSecureSettings(context)
              TrackerStateHolder.update { it.copy(isAccessibilityEnabled = listed) }
              return@synchronized listed
            }
            // Service is listed in Settings but genuinely unbound/dead when actively needed (e.g. after HyperOS Ultra Saver): cycle once
            lastRebindAttemptElapsedMs = now
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, plan.withoutUs)
            if (Looper.myLooper() != Looper.getMainLooper()) {
              try { Thread.sleep(150L) } catch (_: InterruptedException) {}
            }
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, plan.restored)
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
          } else {
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, plan.restored)
            if (!globallyEnabled) {
              Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }
          }

          if (Looper.myLooper() != Looper.getMainLooper()) {
            repeat(6) {
              if (instance != null || isServiceBoundInSystem(context)) return@repeat
              try { Thread.sleep(100L) } catch (_: InterruptedException) {}
            }
          }
          val enabled = instance != null || isServiceEnabled(context)
          TrackerStateHolder.update { it.copy(isAccessibilityEnabled = enabled) }
          enabled
        } catch (e: Exception) {
          Log.e("OtoUltra", "ensureAccessibilityEnabled failed", e)
          false
        }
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
      if (!enable &&
        OemBatterySaver.currentOemFamily() == OemFamily.SAMSUNG &&
        OemBatterySaver.isUltraSaverActive(context)
      ) {
        // Avoid writing low_power=0 underneath Samsung minimal_battery_use=1
        disableUltraBatterySaver(context)
        return true
      }
      if (hasSecureSettingsPermission(context)) {
        return try {
          Settings.Global.putInt(context.contentResolver, "low_power", if (enable) 1 else 0)
          if (enable && SaverPrefs.isDndOnSaverEnabled(context)) {
            setDndEnabled(context, true)
          }
          true
        } catch (_: Exception) {
          false
        }
      }
      if (enable) {
        val launchCtx = instance ?: context
        try {
          launchCtx.startActivity(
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

    fun refreshServiceInfo(context: Context) {
      instance?.applyPackageFilter()
    }

    fun triggerUltraBatterySaver(context: Context) {
      launchSuperPowerSettings(context, SaverPrefs.ACTION_ENABLE)
    }

    fun disableUltraBatterySaver(context: Context) {
      launchSuperPowerSettings(context, SaverPrefs.ACTION_DISABLE)
    }

    private fun launchSuperPowerSettings(context: Context, action: String) {
      val oem = OemBatterySaver.currentOemFamily()
      ensureAccessibilityEnabled(context, forceRebindIfListed = true)
      if (!isServiceEnabled(context)) {
        if (oem != OemFamily.XIAOMI && hasSecureSettingsPermission(context)) {
          val ok = setNormalBatterySaver(context, action == SaverPrefs.ACTION_ENABLE)
          if (ok) return
        }
        val s = AppStrings.fromContext(context)
        val featureName = OemBatterySaver.ultraFeatureLabel(oem, english = s.isEnglish)
        val toastMsg = if (s.isEnglish) {
          "Enable Accessibility service for $featureName."
        } else {
          "$featureName için Erişilebilirlik servisini açmalısınız."
        }
        Handler(Looper.getMainLooper()).post {
          Toast.makeText(
            context.applicationContext,
            toastMsg,
            Toast.LENGTH_LONG
          ).show()
        }
        return
      }
      instance?.resetClickState()
      SaverPrefs.setPendingAction(context, action)
      val launchCtx = instance ?: context
      val intents = OemBatterySaver.buildUltraSaverIntents(oem)
      var launched = false
      for (candidate in intents) {
        candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        try {
          launchCtx.startActivity(candidate)
          if (action == SaverPrefs.ACTION_ENABLE && SaverPrefs.isDndOnSaverEnabled(context)) {
            setDndEnabled(context, true)
          }
          Log.i("OtoUltra", "launchSuperPowerSettings action=$action instance=${instance != null}")
          instance?.scheduleWindowProcess()
          launched = true
          break
        } catch (_: Exception) {
        }
      }
      if (!launched) {
        SaverPrefs.setPendingAction(context, SaverPrefs.ACTION_NONE)
        if (hasSecureSettingsPermission(context)) {
          setNormalBatterySaver(context, action == SaverPrefs.ACTION_ENABLE)
        }
      }
    }
  }

  @Volatile
  private var switchClickedAt = 0L
  @Volatile
  private var samsungReToggleCount = 0
  private var screenReceiverRegistered = false
  private val serviceHandler = Handler(Looper.getMainLooper())
  private val followUpRunnable = Runnable { processActiveWindow() }

  fun resetClickState() {
    switchClickedAt = 0L
    samsungReToggleCount = 0
  }

  fun scheduleWindowProcess() {
    serviceHandler.removeCallbacks(followUpRunnable)
    serviceHandler.postDelayed(followUpRunnable, 350L)
    serviceHandler.postDelayed(followUpRunnable, 1200L)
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
            SaverPrefs.resetContinuousSession(appCtx)
          }
        }
        Intent.ACTION_USER_PRESENT -> {
          BackgroundWork.run {
            if (SaverPrefs.isPendingMidnightDisable(appCtx)) {
              SaverPrefs.setPendingMidnightDisable(appCtx, false)
              if (OemBatterySaver.isUltraSaverActive(appCtx)) {
                disableUltraBatterySaver(appCtx)
              } else if (isNormalBatterySaverActive(appCtx)) {
                setNormalBatterySaver(appCtx, false)
              }
            }
          }
        }
        Intent.ACTION_SCREEN_ON -> {
          MonitorScheduler.cancelNightIdleCheck(appCtx)
          BackgroundWork.run {
            if (SaverPrefs.isPendingMidnightDisable(appCtx)) {
              val km = appCtx.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
              if (km?.isKeyguardLocked != true) {
                SaverPrefs.setPendingMidnightDisable(appCtx, false)
                if (OemBatterySaver.isUltraSaverActive(appCtx)) {
                  disableUltraBatterySaver(appCtx)
                } else if (isNormalBatterySaverActive(appCtx)) {
                  setNormalBatterySaver(appCtx, false)
                }
              }
            }
            if (SaverPrefs.isMorningSummaryEnabled(appCtx) &&
              !SaverPrefs.wasMorningSummarySentToday(appCtx)
            ) {
              val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
              if (hour in 5..11) {
                SaverPrefs.markMorningSummarySentToday(appCtx)
                val s = AppStrings.fromContext(appCtx)
                val streak = SaverPrefs.getStoredStreakDays(appCtx)
                val target = SaverPrefs.getEffectiveTargetMinutes(appCtx)
                NotificationHelper.showMorningSummary(
                  appCtx,
                  s.morningNotifTitle,
                  s.morningNotifBodyFmt(streak, target)
                )
              }
            }
            if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
              MonitorScheduler.evaluateAndScheduleNext(appCtx)
            }
          }
        }
        Intent.ACTION_POWER_DISCONNECTED -> {
          SaverPrefs.clearChargeGuardSent(appCtx)
          BackgroundWork.run {
            if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
              MonitorScheduler.evaluateAndScheduleNext(appCtx)
            }
          }
        }
        Intent.ACTION_POWER_CONNECTED -> {
          BackgroundWork.run {
            val batt = SmartConditions.readBatterySnapshot(appCtx)
            val overheatActive = SmartConditions.shouldTriggerChargingOverheat(
              isCharging = true,
              isTempEnabled = SaverPrefs.isTempThresholdEnabled(appCtx),
              tempCelsius = batt.tempCelsius,
              thresholdCelsius = SaverPrefs.getTempThresholdCelsius(appCtx),
              overheatGuardEnabled = SaverPrefs.isChargingOverheatGuardEnabled(appCtx)
            )
            if (SaverPrefs.isAutoDisableNormalOnCharge(appCtx) &&
              !overheatActive &&
              isNormalBatterySaverActive(appCtx) &&
              !OemBatterySaver.isUltraSaverActive(appCtx)
            ) {
              setNormalBatterySaver(appCtx, false)
            }
            if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
              MonitorScheduler.evaluateAndScheduleNext(appCtx)
            } else {
              UltraSaverWidgetProvider.updateAll(appCtx)
            }
          }
        }
      }
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    TrackerStateHolder.update { it.copy(isAccessibilityEnabled = true) }
    applyPackageFilter()
    if (!screenReceiverRegistered) {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_USER_PRESENT)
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
    if (SaverPrefs.getPendingAction(this) != SaverPrefs.ACTION_NONE) {
      Log.i("OtoUltra", "onServiceConnected with pendingAction=${SaverPrefs.getPendingAction(this)}")
      scheduleWindowProcess()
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
    TrackerStateHolder.update { it.copy(isAccessibilityEnabled = isServiceEnabled(this)) }
    if (screenReceiverRegistered) {
      try { unregisterReceiver(screenStateReceiver) } catch (_: Exception) {}
      screenReceiverRegistered = false
    }
  }

  private fun applyPackageFilter() {
    try {
      serviceInfo?.let { info ->
        val base = OemBatterySaver.supportedAccessibilityPackages()
        val extra = if (SaverPrefs.isMindfulPauseEnabled(this)) {
          SaverPrefs.getMindfulPauseApps(this)
        } else {
          emptySet()
        }
        info.packageNames = (base + extra).distinct().toTypedArray()
        setServiceInfo(info)
      }
    } catch (e: Exception) {
      Log.w("OtoUltra", "Could not update accessibility package filter", e)
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      val pkg = event.packageName?.toString() ?: ""
      if (pkg.isNotEmpty() && SaverPrefs.isMindfulPauseEnabled(this) && !SaverPrefs.isVacationMode(this)) {
        val selected = SaverPrefs.getMindfulPauseApps(this)
        val now = System.currentTimeMillis()
        if (MindfulPauseHelper.shouldTriggerPause(
            packageName = pkg,
            enabled = true,
            selectedApps = selected,
            nowMs = now,
            ownPackageName = packageName
          )
        ) {
          MindfulPauseHelper.markLaunched(pkg, now)
          try {
            startActivity(
              Intent(this, MindfulPauseActivity::class.java).apply {
                putExtra(MindfulPauseActivity.EXTRA_TARGET_PACKAGE, pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
              }
            )
          } catch (_: Exception) {
          }
          return
        }
      }
    }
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
    if (confirmNode != null && confirmNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
      switchClickedAt = now
      serviceHandler.removeCallbacks(followUpRunnable)
      SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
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
      val innerCheck = findInnerCheckable(targetSwitch)
      val clicked = clickNodeOrParent(targetSwitch) || (innerCheck != null && clickNodeOrParent(innerCheck))
      Log.i("OtoUltra", "processActiveWindow action=$action clicked=$clicked pkg=$pkg")
      if (clicked) {
        switchClickedAt = now
        if (!wantChecked && oem == OemFamily.SAMSUNG) {
          // Turning OFF on One UI immediately exits power saving without a confirm dialog
          SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
        } else {
          serviceHandler.removeCallbacks(followUpRunnable)
          serviceHandler.postDelayed(followUpRunnable, 650L)
        }
      }
    } else if (oem == OemFamily.SAMSUNG && wantChecked) {
      if (OemBatterySaver.isUltraSaverActive(this)) {
        serviceHandler.removeCallbacks(followUpRunnable)
        SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
        return
      }
      // On One UI, Standart/Maksimum radio buttons are enabled after main switch is ON.
      val maxModeRow = findSamsungMaximumModeRow(root)
      if (maxModeRow != null && maxModeRow.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
        switchClickedAt = now
        serviceHandler.removeCallbacks(followUpRunnable)
        serviceHandler.postDelayed(followUpRunnable, 650L)
      } else if (samsungReToggleCount < 1) {
        // On One UI 9+, selecting Maksimum while the switch is already ON updates the radio
        // without setting minimal_battery_use=1 until the switch is cycled OFF -> ON.
        val innerCheck = findInnerCheckable(targetSwitch)
        val clickedOff = clickNodeOrParent(targetSwitch) || (innerCheck != null && clickNodeOrParent(innerCheck))
        if (clickedOff) {
          samsungReToggleCount += 1
          switchClickedAt = now
          serviceHandler.removeCallbacks(followUpRunnable)
          serviceHandler.postDelayed(followUpRunnable, 650L)
        } else {
          serviceHandler.removeCallbacks(followUpRunnable)
          SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
        }
      } else {
        serviceHandler.removeCallbacks(followUpRunnable)
        SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
      }
    } else {
      SaverPrefs.setPendingAction(this, SaverPrefs.ACTION_NONE)
    }
  }

  override fun onInterrupt() = Unit

  private fun findSamsungMaximumModeRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    val searchTerms = listOf(
      "Maksimum", "Maximum", "Máximo", "Maximal", "Massimo", "Maksymalne",
      "Максимальное", "最大", "최대", "أقصى", "अधिकतम"
    )
    val acceptedExact = setOf(
      "maksimum", "maximum", "máximo", "maximal", "massimo", "maksymalne",
      "максимальное", "最大", "최대", "أقصى", "अधिकतम"
    )
    val candidates = searchTerms.flatMap { term ->
      root.findAccessibilityNodeInfosByText(term) ?: emptyList()
    }
    for (textNode in candidates) {
      val txt = OemBatterySaver.normalizeKeywordText(textNode.text?.toString()?.trim() ?: "")
      if (txt !in acceptedExact) continue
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
      val seslIds = listOf(
        "com.samsung.android.lool:id/sesl_switchbar_switch",
        "com.samsung.android.sm:id/sesl_switchbar_switch"
      )
      for (vid in seslIds) {
        val seslSwitch = root.findAccessibilityNodeInfosByViewId(vid)?.firstOrNull { it.isCheckable }
        if (seslSwitch != null) return seslSwitch
      }
    }
    val keywords = OemBatterySaver.ultraSwitchKeywords()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.isCheckable) {
        val ownText = OemBatterySaver.normalizeKeywordText("${node.contentDescription ?: ""} ${node.text ?: ""}")
        val parentText = OemBatterySaver.normalizeKeywordText(
          "${node.parent?.contentDescription ?: ""} ${node.parent?.text ?: ""} " +
            "${node.parent?.parent?.contentDescription ?: ""} ${node.parent?.parent?.text ?: ""}"
        )
        val combined = "$ownText $parentText"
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

  private fun findInnerCheckable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (child.isCheckable && child.isClickable) return child
      val nested = findInnerCheckable(child)
      if (nested != null) return nested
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
      val txt = OemBatterySaver.normalizeKeywordText("${child.text ?: ""} ${child.contentDescription ?: ""}")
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
      "tamam", "etkinleştir", "uygula", "aç", "kapat", "çık", "sınırla", "devam", "kabul",
      "ok", "apply", "turn on", "enable", "turn off", "limit", "continue", "done",
      "aceptar", "aplicar", "activar", "anwenden", "appliquer", "применить", "确定", "適用", "적용"
    )
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      val txt = OemBatterySaver.normalizeKeywordText(node.text?.toString()?.trim() ?: "")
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
