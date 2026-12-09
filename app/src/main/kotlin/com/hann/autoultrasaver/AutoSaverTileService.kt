package com.hann.autoultrasaver

import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class AutoSaverTileService : TileService() {

  private val mainHandler = Handler(Looper.getMainLooper())

  override fun onStartListening() {
    super.onStartListening()
    updateTileAsync()
  }

  override fun onClick() {
    super.onClick()
    val next = !SaverPrefs.isAutoMonitorEnabled(this)
    SaverPrefs.setAutoMonitorEnabled(this, next)
    val appCtx = applicationContext
    BackgroundWork.run {
      if (next) {
        MonitorScheduler.scheduleNextCheck(appCtx, 5_000L)
      } else {
        MonitorScheduler.cancelChecks(appCtx)
        MonitorScheduler.cancelDelayedTrigger(appCtx)
        NotificationHelper.cancelCountdown(appCtx)
      }
      UltraSaverWidgetProvider.updateAll(appCtx)
    }
    updateTileAsync()
  }

  private fun updateTileAsync() {
    val appCtx = applicationContext
    BackgroundWork.run {
      val s = AppStrings.fromContext(appCtx)
      val enabled = SaverPrefs.isAutoMonitorEnabled(appCtx)
      val vacation = SaverPrefs.isVacationMode(appCtx)
      val triggered = SaverPrefs.wasTriggeredToday(appCtx)
      val targetMin = SaverPrefs.getEffectiveTargetMinutes(appCtx)
      val todayMin = if (enabled && !vacation && !triggered) {
        (UsageStatsHelper.getTodayScreenTimeSeconds(appCtx) / 60L).toInt()
      } else 0
      val remaining = (targetMin - todayMin).coerceAtLeast(0)

      mainHandler.post {
        val tile = qsTile ?: return@post
        tile.state = if (enabled && !vacation) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Oto Ultra"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_launcher_foreground)
        tile.subtitle = when {
          !enabled -> s.tileClosed
          vacation -> s.tileFrozen
          triggered -> s.tileDone
          else -> s.tileRemainingFmt(remaining)
        }
        tile.updateTile()
      }
    }
  }
}
