package com.hann.autoultrasaver

import android.content.BroadcastReceiver
import android.util.Log
import java.util.concurrent.Executors

object BackgroundWork {
  private val executor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "OtoUltra-BG").apply { isDaemon = true }
  }

  fun run(block: () -> Unit) {
    executor.execute {
      try {
        block()
      } catch (e: Exception) {
        Log.e("OtoUltra", "Background task failed", e)
      }
    }
  }

  fun BroadcastReceiver.runAsync(block: () -> Unit) {
    val pending = goAsync()
    executor.execute {
      try {
        block()
      } catch (e: Exception) {
        Log.e("OtoUltra", "Receiver async task failed", e)
      } finally {
        pending.finish()
      }
    }
  }
}
