package com.hann.autoultrasaver

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class VacationTileService : TileService() {

  override fun onStartListening() {
    super.onStartListening()
    refreshTile()
  }

  override fun onClick() {
    super.onClick()
    val appCtx = applicationContext
    val next = !SaverPrefs.isVacationMode(appCtx)
    if (next && SaverPrefs.getFocusLockMode(appCtx) != 0) {
      val s = AppStrings.fromContext(appCtx)
      android.widget.Toast.makeText(this, s.strictLockActiveToast, android.widget.Toast.LENGTH_SHORT).show()
      refreshTile()
      return
    }
    if (!next) {
      MonitorScheduler.cancelVacationExpiry(appCtx)
    }
    SaverPrefs.setVacationMode(appCtx, next)
    refreshTile()
    BackgroundWork.run {
      if (next) {
        MonitorScheduler.cancelChecks(appCtx)
        MonitorScheduler.cancelDelayedTrigger(appCtx)
        MonitorScheduler.cancelNightIdleCheck(appCtx)
        NotificationHelper.cancelCountdown(appCtx)
      } else if (SaverPrefs.isAutoMonitorEnabled(appCtx)) {
        MonitorScheduler.evaluateAndScheduleNext(appCtx)
      }
      UltraSaverWidgetProvider.updateAll(appCtx)
    }
  }

  private fun refreshTile() {
    val tile = qsTile ?: return
    val s = AppStrings.fromContext(this)
    val frozen = SaverPrefs.isVacationMode(this)
    tile.state = if (frozen) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.label = s.widgetFreezeBtn
    tile.subtitle = if (frozen) s.statusFrozen else s.statusActive
    tile.updateTile()
  }
}
