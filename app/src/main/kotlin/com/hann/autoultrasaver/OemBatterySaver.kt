package com.hann.autoultrasaver

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

enum class OemFamily {
  XIAOMI,
  SAMSUNG,
  OPLUS,
  HUAWEI_HONOR,
  PIXEL_AOSP
}

object OemBatterySaver {

  private val deviceOemFamily: OemFamily by lazy {
    detectOemFamily(Build.MANUFACTURER ?: "", Build.BRAND ?: "")
  }

  fun currentOemFamily(): OemFamily = deviceOemFamily

  fun detectOemFamily(
    manufacturer: String = Build.MANUFACTURER ?: "",
    brand: String = Build.BRAND ?: ""
  ): OemFamily {
    val combined = "$manufacturer $brand".lowercase(Locale.ROOT)
    return when {
      combined.contains("xiaomi") ||
        combined.contains("redmi") ||
        combined.contains("poco") ||
        combined.contains("blackshark") -> OemFamily.XIAOMI
      combined.contains("samsung") -> OemFamily.SAMSUNG
      combined.contains("oppo") ||
        combined.contains("realme") ||
        combined.contains("oneplus") -> OemFamily.OPLUS
      combined.contains("huawei") ||
        combined.contains("honor") -> OemFamily.HUAWEI_HONOR
      else -> OemFamily.PIXEL_AOSP
    }
  }

  fun oemDisplayName(family: OemFamily = currentOemFamily()): String {
    return when (family) {
      OemFamily.XIAOMI -> "Xiaomi / HyperOS (MIUI)"
      OemFamily.SAMSUNG -> "Samsung (One UI)"
      OemFamily.OPLUS -> "OPPO / Realme / OnePlus"
      OemFamily.HUAWEI_HONOR -> "Huawei / Honor"
      OemFamily.PIXEL_AOSP -> "Pixel / Android"
    }
  }

  /**
   * Normalizes UI text for case-insensitive keyword matching safely on Turkish and all other locales:
   * maps both dotted 'İ' and ASCII 'I' cleanly so "XIAOMI"/"MAXIMUM" and "MAKSİMUM"/"PİL" both match.
   */
  internal fun normalizeKeywordText(raw: String): String {
    return raw.replace('İ', 'i').replace('I', 'i').lowercase(Locale.ROOT)
  }

  fun ultraFeatureLabel(
    family: OemFamily = currentOemFamily(),
    english: Boolean = false
  ): String {
    return if (english) {
      when (family) {
        OemFamily.XIAOMI -> "Ultra Battery Saver"
        OemFamily.SAMSUNG -> "Maximum Power Saving"
        OemFamily.OPLUS -> "Super Power Saving"
        OemFamily.HUAWEI_HONOR -> "Ultra Power Saving"
        OemFamily.PIXEL_AOSP -> "Extreme Battery Saver"
      }
    } else {
      when (family) {
        OemFamily.XIAOMI -> "Ultra Pil Tasarrufu"
        OemFamily.SAMSUNG -> "Maksimum Güç Tasarrufu"
        OemFamily.OPLUS -> "Süper Güç Tasarrufu"
        OemFamily.HUAWEI_HONOR -> "Ultra Pil Tasarrufu"
        OemFamily.PIXEL_AOSP -> "Ekstrem Pil Tasarrufu"
      }
    }
  }

  fun accessibilityPathHint(
    family: OemFamily = currentOemFamily(),
    english: Boolean = false
  ): String {
    return if (english) {
      when (family) {
        OemFamily.XIAOMI -> "Settings -> Additional settings -> Accessibility -> Downloaded apps -> FocusLock"
        OemFamily.SAMSUNG -> "Settings -> Accessibility -> Installed apps -> FocusLock"
        OemFamily.OPLUS -> "Settings -> Additional settings -> Accessibility -> Downloaded services -> FocusLock"
        OemFamily.HUAWEI_HONOR -> "Settings -> Accessibility features -> Accessibility -> Installed services -> FocusLock"
        OemFamily.PIXEL_AOSP -> "Settings -> Accessibility -> Downloaded apps -> FocusLock"
      }
    } else {
      when (family) {
        OemFamily.XIAOMI -> "Ayarlar -> Ek ayarlar -> Erişilebilirlik -> İndirilen uygulamalar -> FocusLock"
        OemFamily.SAMSUNG -> "Ayarlar -> Erişilebilirlik -> Yüklü uygulamalar -> FocusLock"
        OemFamily.OPLUS -> "Ayarlar -> Ek ayarlar -> Erişilebilirlik -> İndirilen hizmetler -> FocusLock"
        OemFamily.HUAWEI_HONOR -> "Ayarlar -> Erişilebilirlik özellikleri -> Erişilebilirlik -> Yüklü hizmetler -> FocusLock"
        OemFamily.PIXEL_AOSP -> "Ayarlar -> Erişilebilirlik -> İndirilen uygulamalar -> FocusLock"
      }
    }
  }

  fun isUltraSaverActive(
    context: Context,
    family: OemFamily = currentOemFamily()
  ): Boolean {
    val cr = context.contentResolver
    return try {
      when (family) {
        OemFamily.XIAOMI ->
          Settings.System.getInt(cr, "power_supersave_mode_open", 0) == 1
        OemFamily.SAMSUNG ->
          Settings.System.getInt(cr, "minimal_battery_use", 0) == 1 ||
            Settings.System.getInt(cr, "emergency_mode", 0) == 1 ||
            Settings.System.getInt(cr, "ultra_powersaving_mode", 0) == 1
        OemFamily.OPLUS ->
          Settings.System.getInt(cr, "super_powersave_mode_state", 0) == 1 ||
            Settings.Secure.getInt(cr, "super_powersave_mode_state", 0) == 1
        OemFamily.HUAWEI_HONOR ->
          Settings.System.getInt(cr, "SmartModeStatus", 0) == 4 ||
            Settings.Secure.getInt(cr, "power_saving_on", 0) == 1
        OemFamily.PIXEL_AOSP ->
          Settings.Global.getInt(cr, "low_power", 0) == 1
      }
    } catch (_: Exception) {
      false
    }
  }

  fun buildUltraSaverIntents(family: OemFamily = currentOemFamily()): List<Intent> {
    return when (family) {
      OemFamily.XIAOMI -> listOf(
        Intent("com.miui.powercenter.SUPERPOWER_SAVE"),
        Intent().setComponent(
          ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerMainActivity")
        ),
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
      )
      OemFamily.SAMSUNG -> listOf(
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Intent("com.samsung.android.sm.ACTION_BATTERY"),
        Intent().setComponent(
          ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
        ),
        Intent().setComponent(
          ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity")
        )
      )
      OemFamily.OPLUS -> listOf(
        Intent("oplus.intent.action.POWER_USAGE_SUMMARY"),
        Intent().setComponent(
          ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerConsumptionActivity")
        ),
        Intent().setComponent(
          ComponentName("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity")
        ),
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
      )
      OemFamily.HUAWEI_HONOR -> listOf(
        Intent("huawei.intent.action.POWER_MANAGER"),
        Intent().setComponent(
          ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.power.ui.HwPowerManagerActivity")
        ),
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
      )
      OemFamily.PIXEL_AOSP -> listOf(
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
      )
    }
  }

  fun supportedAccessibilityPackages(family: OemFamily = currentOemFamily()): Set<String> {
    return when (family) {
      OemFamily.XIAOMI -> setOf("com.miui.securitycenter", "com.android.settings")
      OemFamily.SAMSUNG -> setOf("com.samsung.android.lool", "com.samsung.android.sm", "com.android.settings")
      OemFamily.OPLUS -> setOf("com.oplus.battery", "com.coloros.oppoguardelf", "com.android.settings")
      OemFamily.HUAWEI_HONOR -> setOf("com.huawei.systemmanager", "com.hihonor.systemmanager", "com.android.settings")
      OemFamily.PIXEL_AOSP -> setOf(
        "com.android.settings",
        "com.google.android.flipendo",
        "com.google.android.settings.intelligence"
      )
    }
  }

  fun ultraSwitchKeywords(family: OemFamily = currentOemFamily()): List<String> {
    return when (family) {
      OemFamily.XIAOMI -> listOf(
        "ultra pil tasarrufu",
        "ultra battery saver",
        "süper tasarruf",
        "super power saver"
      )
      OemFamily.SAMSUNG -> listOf(
        "uygulamaları ve ana ekranı sınırla",
        "limit apps and home screen",
        "maksimum güç tasarrufu",
        "maximum power saving",
        "ultra power saving",
        "güç tasarrufu",
        "power saving"
      )
      OemFamily.OPLUS -> listOf(
        "süper güç tasarrufu",
        "super power saving",
        "ultra saving",
        "süper tasarruf",
        "pil tasarrufu",
        "power saving"
      )
      OemFamily.HUAWEI_HONOR -> listOf(
        "ultra pil",
        "ultra power",
        "süper pil",
        "pil tasarrufu",
        "power saving"
      )
      OemFamily.PIXEL_AOSP -> listOf(
        "ekstrem pil tasarrufu",
        "extreme battery saver",
        "pil tasarrufunu kullan",
        "use battery saver",
        "pil tasarrufu",
        "battery saver"
      )
    }
  }

  fun buildAutostartIntents(
    family: OemFamily = currentOemFamily(),
    packageName: String
  ): List<Intent> {
    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(
      Uri.fromParts("package", packageName, null)
    )
    return when (family) {
      OemFamily.XIAOMI -> listOf(
        Intent().setComponent(
          ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        ),
        Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
        fallback
      )
      OemFamily.SAMSUNG -> listOf(
        Intent().setComponent(
          ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
        ),
        Intent().setComponent(
          ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity")
        ),
        fallback
      )
      OemFamily.OPLUS -> listOf(
        Intent().setComponent(
          ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity")
        ),
        Intent().setComponent(
          ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity")
        ),
        fallback
      )
      OemFamily.HUAWEI_HONOR -> listOf(
        Intent().setComponent(
          ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
        ),
        fallback
      )
      OemFamily.PIXEL_AOSP -> listOf(fallback)
    }
  }

  fun batteryOptimizationHint(
    family: OemFamily = currentOemFamily(),
    english: Boolean = false
  ): String {
    return if (english) {
      when (family) {
        OemFamily.SAMSUNG -> "Samsung: Set Battery to 'Unrestricted' and add FocusLock to 'Never auto sleeping apps'."
        OemFamily.XIAOMI -> "HyperOS/MIUI: Set Battery saver to 'No restrictions' and enable 'Autostart'."
        OemFamily.OPLUS -> "ColorOS/OxygenOS: Allow background activity and 'Auto launch'."
        OemFamily.HUAWEI_HONOR -> "EMUI/MagicOS: Set App launch to Manual and allow background running."
        OemFamily.PIXEL_AOSP -> "Set Battery usage to 'Unrestricted' so the service is not stopped in Doze."
      }
    } else {
      when (family) {
        OemFamily.SAMSUNG -> "Samsung: Pil ayarını 'Kısıtlanmamış' yapın ve FocusLock'u 'Hiçbir zaman uyutulmayan uygulamalar' listesine ekleyin."
        OemFamily.XIAOMI -> "HyperOS/MIUI: Pil tasarrufunu 'Kısıtlama yok' yapın ve 'Otomatik başlatma' iznini açın."
        OemFamily.OPLUS -> "ColorOS/OxygenOS: Arka plan etkinliğine ve 'Otomatik başlatma'ya izin verin."
        OemFamily.HUAWEI_HONOR -> "EMUI/MagicOS: Uygulama başlatmayı Elle yönetin ve arka planda çalışmaya izin verin."
        OemFamily.PIXEL_AOSP -> "Servisin Doze modunda durdurulmaması için Pil kullanımını 'Kısıtlanmamış' yapın."
      }
    }
  }

  fun requestBatteryOptimizationExemption(
    context: Context,
    isPlayBuild: Boolean = UpdateChecker.isPlayBuild
  ) {
    if (!isPlayBuild) {
      try {
        context.startActivity(
          Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
          ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return
      } catch (_: Exception) {
      }
    }
    try {
      context.startActivity(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      return
    } catch (_: Exception) {
    }
    try {
      context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", context.packageName, null)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    } catch (_: Exception) {
    }
  }

  fun openBackgroundSettings(context: Context) {
    val intents = buildAutostartIntents(currentOemFamily(), context.packageName)
    for (intent in intents) {
      try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return
      } catch (_: Exception) {
      }
    }
  }
}
