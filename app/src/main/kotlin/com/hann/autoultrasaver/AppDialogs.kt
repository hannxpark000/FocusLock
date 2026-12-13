package com.hann.autoultrasaver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.app.AlarmManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.drawable.toBitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FeedbackDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  var type by remember { mutableStateOf(FeedbackType.BUG) }
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var includeLogs by remember { mutableStateOf(true) }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.feedbackDialogTitle) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CompactChoiceChip(
            label = s.feedbackTypeBug,
            selected = type == FeedbackType.BUG,
            onClick = { type = FeedbackType.BUG },
            modifier = Modifier.weight(1f)
          )
          CompactChoiceChip(
            label = s.feedbackTypeFeature,
            selected = type == FeedbackType.FEATURE,
            onClick = { type = FeedbackType.FEATURE },
            modifier = Modifier.weight(1f)
          )
        }
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          placeholder = { Text(s.feedbackTitleHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          placeholder = { Text(s.feedbackDescHint) },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth().clickable { includeLogs = !includeLogs },
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(checked = includeLogs, onCheckedChange = { includeLogs = it })
          Spacer(modifier = Modifier.width(6.dp))
          Text(s.feedbackIncludeLogs, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              if (title.isBlank() || description.isBlank()) {
                Toast.makeText(context, s.feedbackEmptyToast, Toast.LENGTH_SHORT).show()
                return@Button
              }
              val diag = FeedbackHelper.buildDeviceDiagnostics(context, includeLogs)
              val fullBody = FeedbackHelper.composeFullBody(description, diag)
              val ok = FeedbackHelper.openGitHubIssue(context, type, title, fullBody)
              if (ok) onDismiss() else Toast.makeText(context, s.feedbackNoBrowserToast, Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
          ) {
            Text(s.feedbackSendGitHub, maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              if (title.isBlank() || description.isBlank()) {
                Toast.makeText(context, s.feedbackEmptyToast, Toast.LENGTH_SHORT).show()
                return@OutlinedButton
              }
              val diag = FeedbackHelper.buildDeviceDiagnostics(context, includeLogs)
              val fullBody = FeedbackHelper.composeFullBody(description, diag)
              val ok = FeedbackHelper.openEmailClient(context, type, title, fullBody)
              if (ok) onDismiss() else Toast.makeText(context, s.feedbackNoEmailToast, Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
          ) {
            Text(s.feedbackSendEmail, maxLines = 1)
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun LogsDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  var refreshTrigger by remember { mutableIntStateOf(0) }
  var selectedFilter by remember { mutableIntStateOf(0) }
  val logs by produceState(initialValue = emptyList<String>(), refreshTrigger) {
    value = withContext(Dispatchers.IO) { AppLogger.getLogs(context.applicationContext) }
  }
  val filteredLogs = remember(logs, selectedFilter) {
    when (selectedFilter) {
      1 -> logs.filter {
        it.contains("tetik", ignoreCase = true) ||
          it.contains("Ultra", ignoreCase = true) ||
          it.contains("Tasarruf", ignoreCase = true) ||
          it.contains("trigger", ignoreCase = true)
      }
      2 -> logs.filter {
        it.contains("ertel", ignoreCase = true) ||
          it.contains("snooze", ignoreCase = true) ||
          it.contains("kilit", ignoreCase = true)
      }
      3 -> logs.filter { line ->
        val isTrigger = line.contains("tetik", ignoreCase = true) ||
          line.contains("Ultra", ignoreCase = true) ||
          line.contains("Tasarruf", ignoreCase = true) ||
          line.contains("trigger", ignoreCase = true)
        val isSnooze = line.contains("ertel", ignoreCase = true) ||
          line.contains("snooze", ignoreCase = true) ||
          line.contains("kilit", ignoreCase = true)
        !isTrigger && !isSnooze
      }
      else -> logs
    }
  }
  val logScope = rememberCoroutineScope()
  val txtExportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/plain")
  ) { uri ->
    if (uri != null) {
      logScope.launch(Dispatchers.IO) {
        val ok = try {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(filteredLogs.joinToString("\n").toByteArray(Charsets.UTF_8))
          }
          true
        } catch (_: Exception) {
          false
        }
        withContext(Dispatchers.Main) {
          if (ok) Toast.makeText(context, s.logsSavedTxtToast, Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.logsTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            0 to s.logFilterAll,
            1 to s.logFilterTriggers,
            2 to s.logFilterSnoozes,
            3 to s.logFilterOther
          ).forEach { (fid, flabel) ->
            CompactChoiceChip(
              label = flabel,
              selected = selectedFilter == fid,
              onClick = { selectedFilter = fid },
              modifier = Modifier.weight(1f)
            )
          }
        }
        if (filteredLogs.isEmpty()) {
          Text(s.noLogsYet, style = MaterialTheme.typography.bodySmall)
        } else {
          LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
            items(filteredLogs) { line ->
              Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp))
            }
          }
        }
      }
    },
    dismissButton = {
      Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        TextButton(enabled = logs.isNotEmpty(), onClick = { AppLogger.clear(context); refreshTrigger += 1 }) { Text(s.clear) }
        TextButton(
          enabled = filteredLogs.isNotEmpty(),
          onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("FocusLockLogs", filteredLogs.joinToString("\n")))
            Toast.makeText(context, s.copied, Toast.LENGTH_SHORT).show()
          }
        ) { Text(s.copy) }
        TextButton(enabled = filteredLogs.isNotEmpty(), onClick = { txtExportLauncher.launch("focuslock-logs.txt") }) { Text(s.exportTxtBtn) }
        TextButton(
          enabled = filteredLogs.isNotEmpty(),
          onClick = {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_SUBJECT, s.logsTitle)
              putExtra(Intent.EXTRA_TEXT, filteredLogs.joinToString("\n"))
            }
            try {
              context.startActivity(Intent.createChooser(shareIntent, s.shareBtn))
            } catch (_: Exception) {}
          }
        ) { Text(s.shareBtn) }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun ConditionSimulatorDialog(state: TrackerUiState, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val liveBlock by produceState<String?>(
    initialValue = state.blockReason,
    state.blockReason,
    state.isVacationMode,
    state.pauseWhileCharging
  ) {
    value = withContext(Dispatchers.IO) {
      SmartConditions.getBlockingReason(context.applicationContext)
    }
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier = Modifier.size(34.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          }
        }
        Text(s.simulatorTitle, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        HealthRow(s.healthUsage, state.hasUsageAccess)
        HealthRow(s.healthAcc, state.saverMode == 1 || state.isAccessibilityEnabled)
        HorizontalDivider()
        val block = liveBlock
        Text(
          text = if (block == null) s.simulatorReady else s.simulatorBlockedFmt(block),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = if (block == null) EmeraldPrimary else Color(0xFFD97706)
        )
      }
    },
    dismissButton = {
      TextButton(onClick = {
        val intent = Intent(context, CountdownActivity::class.java).apply {
          putExtra(CountdownActivity.EXTRA_FORCE_ULTRA, state.saverMode != 1)
          putExtra(CountdownActivity.EXTRA_TRIGGER_REASON, s.countdownReasonLimit)
          putExtra(CountdownActivity.EXTRA_PREVIEW_MODE, true)
        }
        context.startActivity(intent)
      }) { Text(s.simulatorPreviewBtn) }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun SaveCustomProfileDialog(
  initialName: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val s = LocalAppStrings.current
  var name by remember { mutableStateOf(initialName) }
  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.saveCustomProfileTitle) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 24) name = it },
        singleLine = true,
        placeholder = { Text(s.customProfileHint) },
        modifier = Modifier.fillMaxWidth()
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    confirmButton = {
      TextButton(onClick = { onSave(name) }) { Text(s.saveBtn) }
    }
  )
}

@Composable
internal fun AppUsageDetailDialog(
  app: AppUsageItem,
  totalTodaySeconds: Long,
  accentColor: Color,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val sharePct = if (totalTodaySeconds > 0L) ((app.seconds * 100L) / totalTodaySeconds).toInt().coerceIn(0, 100) else 0
  var days by remember { mutableIntStateOf(7) }
  val trendData by produceState(initialValue = emptyList<Pair<String, Int>>(), app.packageName, days) {
    value = withContext(Dispatchers.IO) {
      UsageStatsHelper.getAppLast7DaysMinutes(context.applicationContext, app.packageName, days)
    }
  }
  val maxMin = (trendData.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
  val barRise = remember(days, trendData.size) { Animatable(0f) }
  LaunchedEffect(days, trendData) {
    if (trendData.isNotEmpty()) {
      barRise.snapTo(0.05f)
      barRise.animateTo(
        1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
      )
    }
  }
  var selectedBarIdx by remember(days, trendData.size) { mutableIntStateOf(-1) }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = accentColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
          modifier = Modifier.size(38.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            AppIconImage(packageName = app.packageName, modifier = Modifier.size(28.dp))
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = app.appName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${formatFriendlyDuration(app.seconds, s)} • ${s.appDetailShareFmt(sharePct)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(if (days == 7) s.appDetailLast7Days else s.appDetailLast30Days, style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactChoiceChip(label = if (s.isEnglish) "7d" else "7g", selected = days == 7, onClick = { days = 7 })
            CompactChoiceChip(label = if (s.isEnglish) "30d" else "30g", selected = days == 30, onClick = { days = 30 })
          }
        }
        AnimatedContent(
          targetState = days to trendData,
          transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
          label = "app_detail_chart"
        ) { (currentDays, data) ->
          if (data.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = accentColor)
            }
          } else {
            val tertiaryColor = MaterialTheme.colorScheme.tertiary
            val selectedBarBrush = remember(tertiaryColor) {
              Brush.verticalGradient(listOf(tertiaryColor, tertiaryColor.copy(alpha = 0.55f)))
            }
            val normalBarBrush = remember(accentColor) {
              Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.55f)))
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .then(if (currentDays > 7) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .height(104.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.Bottom
            ) {
              data.forEachIndexed { idx, (label, mins) ->
                val frac = (mins.toFloat() / maxMin.toFloat()).coerceIn(0.08f, 1f)
                val isSelected = selectedBarIdx == idx
                val barColor = if (isSelected) tertiaryColor else accentColor
                Column(
                  modifier = (if (currentDays > 7) Modifier.width(30.dp) else Modifier.weight(1f))
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { selectedBarIdx = if (isSelected) -1 else idx },
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Bottom
                ) {
                  Text(
                    "${mins}${s.minUnit}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                  )
                  Box(
                    modifier = Modifier
                      .fillMaxWidth(if (isSelected) 0.68f else 0.55f)
                      .height((60f * frac).dp)
                      .graphicsLayer {
                        scaleY = barRise.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                      }
                      .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                      .background(if (isSelected) selectedBarBrush else normalBarBrush)
                  )
                  Spacer(Modifier.height(3.dp))
                  Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun BtDevicePickerDialog(
  selectedDevices: Set<String>,
  onSave: (Set<String>) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val connected = remember { SmartConditions.getConnectedBluetoothAudioNames(context) }
  val allKnown = remember(connected, selectedDevices) {
    (connected + selectedDevices).distinct().sorted()
  }
  var current by remember { mutableStateOf(selectedDevices) }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.btPickerTitle) },
    text = {
      if (allKnown.isEmpty()) {
        Text(s.btNoConnectedDevices, style = MaterialTheme.typography.bodySmall)
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          allKnown.forEach { name ->
            val checked = current.contains(name)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { current = if (checked) current - name else current + name }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = { isChecked -> current = if (isChecked) current + name else current - name }
              )
              Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 6.dp))
            }
          }
        }
      }
    },
    dismissButton = {
      Row {
        if (current.isNotEmpty()) {
          TextButton(onClick = { onSave(emptySet()) }) { Text(s.clear) }
        }
        TextButton(onClick = onDismiss) { Text(s.close) }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSave(current) }) { Text(s.saveBtn) }
    }
  )
}

@Composable
internal fun AppGroupLimitsDialog(
  groups: List<AppGroupLimit>,
  onSaveGroups: (List<AppGroupLimit>) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val apps by produceState(initialValue = emptyList<InstalledAppInfo>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getInstalledLaunchableApps(context) }
  }
  var showCreate by remember { mutableStateOf(false) }
  var groupName by remember { mutableStateOf("") }
  var limitMin by remember { mutableIntStateOf(60) }
  var selectedPkgs by remember { mutableStateOf(emptySet<String>()) }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query) { apps.filter { it.appName.contains(query, ignoreCase = true) } }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.groupLimitsTitle) },
    text = {
      if (!showCreate) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (groups.isEmpty()) {
            Text(s.groupLimitsSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            LazyColumn(modifier = Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              items(groups, key = { it.name }) { g ->
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(g.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                      Text("${g.packages.size} • ${g.limitMinutes} ${s.minUnit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onSaveGroups(groups.filterNot { it.name == g.name }) }) {
                      Text(s.deleteBtn)
                    }
                  }
                }
              }
            }
          }
          OutlinedButton(
            onClick = {
              groupName = ""
              limitMin = 60
              selectedPkgs = emptySet()
              query = ""
              showCreate = true
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) { Text(s.addGroupBtn) }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = groupName,
            onValueChange = { if (it.length <= 24) groupName = it },
            placeholder = { Text(s.groupNameHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.groupLimitMinFmt(limitMin), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilledTonalButton(onClick = { limitMin = (limitMin - 15).coerceAtLeast(15) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("-15") }
              FilledTonalButton(onClick = { limitMin = (limitMin + 15).coerceAtMost(360) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("+15") }
            }
          }
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(s.searchAppHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
            items(filtered, key = { it.packageName }) { app ->
              val checked = selectedPkgs.contains(app.packageName)
              Row(
                modifier = Modifier.fillMaxWidth().clickable {
                  selectedPkgs = if (checked) selectedPkgs - app.packageName else selectedPkgs + app.packageName
                }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Checkbox(checked = checked, onCheckedChange = { isChecked ->
                  selectedPkgs = if (isChecked) selectedPkgs + app.packageName else selectedPkgs - app.packageName
                })
                AppIconImage(packageName = app.packageName, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(app.appName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }
    },
    dismissButton = {
      if (showCreate) {
        TextButton(onClick = { showCreate = false }) { Text(s.close) }
      }
    },
    confirmButton = {
      if (showCreate) {
        TextButton(
          enabled = groupName.isNotBlank() && selectedPkgs.isNotEmpty(),
          onClick = {
            val newGroup = AppGroupLimit(groupName.trim(), selectedPkgs, limitMin)
            onSaveGroups(groups.filterNot { it.name.equals(newGroup.name, ignoreCase = true) } + newGroup)
            showCreate = false
          }
        ) { Text(s.saveBtn) }
      } else {
        TextButton(onClick = onDismiss) { Text(s.ok) }
      }
    }
  )
}

@Composable
internal fun WifiRulesDialog(
  rules: List<WifiProfileRule>,
  customProfiles: List<CustomProfile>,
  onSaveRules: (List<WifiProfileRule>) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  var ssidInput by remember { mutableStateOf("") }
  var profileIdx by remember { mutableIntStateOf(1) }
  var customName by remember { mutableStateOf(customProfiles.firstOrNull()?.name ?: "") }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.wifiRulesTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (rules.isNotEmpty()) {
          LazyColumn(modifier = Modifier.heightIn(max = 150.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(rules, key = { it.ssid }) { rule ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                val pLabel = when (rule.profileIndex) {
                  0 -> s.profileNormal
                  1 -> s.profileFocus
                  2 -> s.profileTravel
                  else -> rule.customProfileName.ifBlank { s.profileNormal }
                }
                Text("${rule.ssid} → $pLabel", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { onSaveRules(rules.filterNot { it.ssid == rule.ssid }) }) { Text(s.deleteBtn) }
              }
            }
          }
          HorizontalDivider()
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = ssidInput,
            onValueChange = { ssidInput = it },
            placeholder = { Text(s.wifiSsidHint) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          FilledTonalButton(
            onClick = {
              val cur = SmartConditions.getCurrentWifiSsid(context)
              if (cur != null) ssidInput = cur else Toast.makeText(context, s.wifiLocationPermToast, Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
          ) { Text(s.wifiUseCurrentBtn, maxLines = 1) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(0 to s.profileNormal, 1 to s.profileFocus, 2 to s.profileTravel).forEach { (idx, label) ->
            CompactChoiceChip(label = label, selected = profileIdx == idx, onClick = { profileIdx = idx }, modifier = Modifier.weight(1f))
          }
        }
        if (customProfiles.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            customProfiles.forEach { cp ->
              CompactChoiceChip(
                label = cp.name,
                selected = profileIdx == 3 && customName == cp.name,
                onClick = { profileIdx = 3; customName = cp.name }
              )
            }
          }
        }
        OutlinedButton(
          enabled = ssidInput.isNotBlank(),
          onClick = {
            val clean = ssidInput.trim()
            val newRule = WifiProfileRule(clean, profileIdx, if (profileIdx == 3) customName else "")
            onSaveRules(rules.filterNot { it.ssid.equals(clean, ignoreCase = true) } + newRule)
            ssidInput = ""
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) { Text(s.wifiAddRuleBtn) }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun AppLimitsPickerDialog(
  currentLimits: Map<String, Int>,
  onSetLimit: (String, Int?) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val apps by produceState(initialValue = emptyList<InstalledAppInfo>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getInstalledLaunchableApps(context) }
  }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query, currentLimits) {
    apps.filter { it.appName.contains(query, ignoreCase = true) }
      .sortedByDescending { currentLimits.containsKey(it.packageName) }
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.appLimitsDialogTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(s.searchAppHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
          items(filtered, key = { it.packageName }) { app ->
            val currentMin = currentLimits[app.packageName]
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                AppIconImage(packageName = app.packageName, modifier = Modifier.size(24.dp))
                Text(
                  app.appName,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              FilledTonalButton(
                onClick = {
                  val next = when (currentMin) {
                    null -> 15
                    15 -> 30
                    30 -> 45
                    45 -> 60
                    else -> null
                  }
                  onSetLimit(app.packageName, next)
                },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
              ) {
                Text(if (currentMin != null) "$currentMin ${s.minUnit}" else s.appLimitsNone)
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.ok) } }
  )
}

@Composable
internal fun AllAppsUsageDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val apps by produceState(initialValue = emptyList<AppUsageItem>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getTopUsedAppsToday(context, 40) }
  }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query) { apps.filter { it.appName.contains(query, ignoreCase = true) } }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier = Modifier.size(34.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          }
        }
        Text(s.allAppsUsageTitle, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (apps.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
          ) {
            Text(
              text = "${apps.size}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
      }
    },
    text = {
      val maxSec = (apps.firstOrNull()?.seconds ?: 1L).coerceAtLeast(1L)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text(s.searchAppHint) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          items(filtered, key = { it.packageName }) { app ->
            val frac = (app.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.03f, 1f)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  AppIconImage(packageName = app.packageName, modifier = Modifier.size(24.dp))
                  Text(app.appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(formatFriendlyDuration(app.seconds, s), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(3.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                )
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun SystemHealthDialog(state: TrackerUiState, onRequestReset: () -> Unit, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var resumeTick by remember { mutableIntStateOf(0) }
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }
  val (batteryExempt, canOverlay, exactAlarm) = remember(context, resumeTick) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    Triple(
      pm.isIgnoringBatteryOptimizations(context.packageName),
      Settings.canDrawOverlays(context),
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    )
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier = Modifier.size(34.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          }
        }
        Text(s.appHealthTitle, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        HealthRow(
          label = s.healthUsage,
          ok = state.hasUsageAccess,
          onClick = if (!state.hasUsageAccess) {
            {
              try {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
              } catch (_: Exception) {}
            }
          } else null
        )
        HealthRow(
          label = s.healthAcc,
          ok = state.isAccessibilityEnabled,
          onClick = if (!state.isAccessibilityEnabled) {
            {
              try {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
              } catch (_: Exception) {}
            }
          } else null
        )
        HealthRow(s.healthSecure, state.hasSecureSettings, isOptional = true)
        val diagMethod = when {
          state.hasSecureSettings -> s.oemDiagMethodSecure
          state.isAccessibilityEnabled -> s.oemDiagMethodAcc
          else -> s.oemDiagMethodFallback
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
              text = "${s.oemDiagTitle}: ${OemBatterySaver.oemDisplayName()}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              text = diagMethod,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        HealthRow(
          label = s.healthBatteryOpt,
          ok = batteryExempt,
          onClick = if (!batteryExempt) {
            { OemBatterySaver.requestBatteryOptimizationExemption(context) }
          } else null
        )
        HealthRow(
          label = s.healthOverlay,
          ok = canOverlay,
          onClick = if (!canOverlay) {
            {
              try {
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
              } catch (_: Exception) {
                try {
                  context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                } catch (_: Exception) {}
              }
            }
          } else null
        )
        HealthRow(
          label = s.healthExactAlarm,
          ok = exactAlarm,
          onClick = if (!exactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            {
              try {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
              } catch (_: Exception) {}
            }
          } else null
        )
      }
    },
    dismissButton = { TextButton(onClick = onRequestReset) { Text(s.resetSettings) } },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun OnboardingDialog(
  hasUsageAccess: Boolean,
  isAccessibilityEnabled: Boolean,
  currentTargetMinutes: Int,
  onSelectTarget: (Int) -> Unit,
  onOpenLanguagePicker: () -> Unit = {},
  onDone: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var resumeTick by remember { mutableIntStateOf(0) }
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }
  var step by remember { mutableIntStateOf(if (SaverPrefs.isDisclosureAccepted(context)) 1 else 0) }
  val batteryOptOk = remember(context, resumeTick) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDone,
    title = {
      Text(
        when (step) {
          0 -> s.disclosureTitle
          1 -> s.onboardingStep1Title
          2 -> s.onboardingStep2Title
          else -> s.onboardingStep3Title
        }
      )
    },
    text = {
      val animatedStepProgress by animateFloatAsState(
        targetValue = (step + 1) / 4f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "onboarding_prog"
      )
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(modifier = Modifier.fillMaxWidth().height(6.dp)) {
          LinearProgressIndicator(
            progress = { animatedStepProgress },
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp))
          )
          ShimmerBarOverlay(
            shimmerColor = Color.White,
            fraction = animatedStepProgress,
            cornerRadius = 3.dp,
            modifier = Modifier.fillMaxSize()
          )
        }
        AnimatedContent(
          targetState = step,
          transitionSpec = {
            (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { if (targetState >= initialState) it / 4 else -it / 4 }) togetherWith
              (fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { if (targetState >= initialState) -it / 4 else it / 4 })
          },
          label = "onboarding_step"
        ) { currentStep ->
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (currentStep) {
          0 -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End
            ) {
              OutlinedButton(
                onClick = onOpenLanguagePicker,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
              ) {
                Text(
                  text = "🌐 ${s.onboardingLangBtn}",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1
                )
              }
            }
            Text(s.disclosureBody, style = MaterialTheme.typography.bodySmall)
          }
          1 -> {
            Text(s.onboardingStep1Body, style = MaterialTheme.typography.bodySmall)
            HealthRow(s.healthUsage, hasUsageAccess)
            if (!hasUsageAccess) {
              Button(
                onClick = {
                  try { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Exception) {}
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) { Text(s.grantUsagePerm) }
            }
          }
          2 -> {
            Text(s.onboardingStep2Body, style = MaterialTheme.typography.bodySmall)
            HealthRow(s.healthAcc, isAccessibilityEnabled)
            if (!isAccessibilityEnabled) {
              Button(
                onClick = {
                  try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) { Text(s.openAccPerm) }
              Text(
                text = OemBatterySaver.accessibilityPathHint(english = s.isEnglish),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            HealthRow(s.healthBatteryOpt, batteryOptOk)
            if (!batteryOptOk) {
              OutlinedButton(
                onClick = { OemBatterySaver.requestBatteryOptimizationExemption(context) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) { Text(s.healthFixBtn) }
              Text(
                text = OemBatterySaver.batteryOptimizationHint(english = s.isEnglish),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          else -> {
            Text(s.onboardingStep3Body, style = MaterialTheme.typography.bodySmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(30, 60, 90, 120).forEach { mins ->
                CompactChoiceChip(
                  label = formatTargetLabel(mins, s),
                  selected = currentTargetMinutes == mins,
                  onClick = { onSelectTarget(mins) },
                  modifier = Modifier.weight(1f)
                )
              }
            }
          }
        }
          }
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDone) { Text(s.onboardingSkip) }
    },
    confirmButton = {
      when {
        step == 0 -> TextButton(onClick = {
          SaverPrefs.setDisclosureAccepted(context, true)
          step = 1
        }) { Text(s.disclosureAgreeBtn) }
        step < 3 -> TextButton(onClick = { step += 1 }) { Text(s.onboardingNext) }
        else -> TextButton(onClick = onDone) { Text(s.onboardingFinish) }
      }
    }
  )
}

@Composable
internal fun PrivacyDisclosureDialog(onDismiss: () -> Unit) {
  val s = LocalAppStrings.current
  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.disclosureTitle) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(s.disclosureBody, style = MaterialTheme.typography.bodySmall)
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.understood) } }
  )
}

internal object AppIconMemoryCache {
  private val cache = android.util.LruCache<String, ImageBitmap>(64)

  fun get(pkg: String): ImageBitmap? = cache.get(pkg)
  fun put(pkg: String, bmp: ImageBitmap) {
    cache.put(pkg, bmp)
  }
}

@Composable
internal fun AppIconImage(packageName: String, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val iconBitmap by produceState<ImageBitmap?>(
    initialValue = AppIconMemoryCache.get(packageName),
    key1 = packageName
  ) {
    if (value != null) return@produceState
    val loaded = withContext(Dispatchers.IO) {
      try {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        drawable.toBitmap(width = 72, height = 72).asImageBitmap()
      } catch (_: Exception) {
        null
      }
    }
    if (loaded != null) {
      AppIconMemoryCache.put(packageName, loaded)
      value = loaded
    }
  }
  val bmp = iconBitmap
  if (bmp != null) {
    Image(
      bitmap = bmp,
      contentDescription = null,
      modifier = modifier.clip(RoundedCornerShape(6.dp))
    )
  } else {
    Box(
      modifier = modifier
        .clip(RoundedCornerShape(6.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
    )
  }
}

@Composable
internal fun HealthRow(
  label: String,
  ok: Boolean,
  isOptional: Boolean = false,
  onClick: (() -> Unit)? = null
) {
  val s = LocalAppStrings.current
  val statusText = when {
    ok -> s.healthOk
    isOptional -> s.healthOptionalAdb
    onClick != null -> "${s.healthMissing} →"
    else -> s.healthMissing
  }
  val statusColor = when {
    ok -> EmeraldPrimary
    isOptional -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.error
  }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.heightIn(min = 44.dp) else Modifier)
      .clip(RoundedCornerShape(8.dp))
      .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
      .padding(horizontal = 4.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
    Text(statusText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = statusColor)
  }
}

@Composable
internal fun ExemptAppsPickerDialog(
  selectedPackages: Set<String>,
  onToggle: (String) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val apps by produceState(initialValue = emptyList<InstalledAppInfo>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getInstalledLaunchableApps(context) }
  }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query) { apps.filter { it.appName.contains(query, ignoreCase = true) } }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.exemptAppsTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text(s.searchAppHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
          items(filtered, key = { it.packageName }) { app ->
            val checked = selectedPackages.contains(app.packageName)
            Row(modifier = Modifier.fillMaxWidth().clickable { onToggle(app.packageName) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = checked, onCheckedChange = { onToggle(app.packageName) })
              Spacer(modifier = Modifier.width(6.dp))
              AppIconImage(packageName = app.packageName, modifier = Modifier.size(24.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(app.appName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    },
    dismissButton = { if (selectedPackages.isNotEmpty()) TextButton(onClick = onClearAll) { Text(s.clearAll) } },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.ok) } }
  )
}

@Composable
internal fun LanguagePickerDialog(
  selectedLanguage: Int,
  onSelect: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  val s = LocalAppStrings.current
  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = { Text(s.languageTitle) },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(AppStrings.supportedLanguages, key = { it.id }) { opt ->
          val label = if (opt.id == 0) AppStrings.languageDisplayName(0, s.langSystem) else opt.nativeName
          val selected = selectedLanguage == opt.id
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable {
                onSelect(opt.id)
                onDismiss()
              }
              .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            RadioButton(
              selected = selected,
              onClick = {
                onSelect(opt.id)
                onDismiss()
              }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = label,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

@Composable
internal fun RankTiersDialog(
  streakDays: Int,
  accentColor: Color,
  mood: CatMood = CatMood.HAPPY,
  streakFreezeEnabled: Boolean = true,
  freezesLeft: Int = StreakRankHelper.MAX_FREEZES_PER_MONTH,
  catName: String = "",
  onSaveCatName: (String) -> Unit = {},
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val current = StreakRankHelper.currentTier(streakDays)
  val currentLevel = current?.level ?: 0
  val currentSpec = remember(currentLevel) { StreakRankHelper.visualSpec(currentLevel) }
  val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val heroBgBrush = remember(currentLevel, isDarkSurface) {
    Brush.linearGradient(
      listOf(
        Color(if (isDarkSurface) currentSpec.darkBgStartArgb else currentSpec.lightBgStartArgb),
        Color(if (isDarkSurface) currentSpec.darkBgEndArgb else currentSpec.lightBgEndArgb)
      )
    )
  }
  val heroBorderBrush = remember(currentLevel) {
    Brush.linearGradient(listOf(Color(currentSpec.frameStartArgb), Color(currentSpec.frameEndArgb)))
  }
  var tapCount by remember { mutableIntStateOf(0) }
  val headerScale = remember { Animatable(0.95f) }
  LaunchedEffect(Unit) {
    headerScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
  }
  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        RankEmblemBadge(rankLevel = currentLevel, size = 28.dp)
        Text(s.rankDialogTitle, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.Transparent,
          border = BorderStroke(1.3.dp, heroBorderBrush),
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              scaleX = headerScale.value
              scaleY = headerScale.value
            }
        ) {
          Box(modifier = Modifier.fillMaxWidth().background(heroBgBrush)) {
            RankShimmerSweep(
              shimmerColor = Color(currentSpec.glowArgb),
              cornerRadius = 18.dp,
              modifier = Modifier.matchParentSize()
            )
            RankSparkleAura(
              sparkleColor = if (isDarkSurface) Color(currentSpec.glowArgb) else Color(currentSpec.lightTitleArgb),
              rankLevel = currentLevel,
              cornerRadius = 18.dp,
              modifier = Modifier.matchParentSize()
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              RankCatMascot(
                rankLevel = currentLevel,
                accentColor = accentColor,
                modifier = Modifier
                  .clip(RoundedCornerShape(16.dp))
                  .clickable {
                    tapCount += 1
                    val msg = if (mood == CatMood.SLEEPY) s.catSleepyQuote
                    else s.catTapQuotes[(tapCount - 1) % s.catTapQuotes.size]
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                  },
                size = 76.dp,
                mood = mood,
                tapTrigger = tapCount
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (catName.isNotBlank()) {
                  Text(
                    text = "🐾 $catName",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkSurface) Color.White else Color(0xFF0F172A)
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  RankEmblemBadge(rankLevel = currentLevel, size = 22.dp)
                  Text(
                    text = StreakRankHelper.tierName(currentLevel, s),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkSurface) Color(currentSpec.frameEndArgb) else Color(currentSpec.lightTitleArgb),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = s.streakDaysFmt(streakDays),
                  style = MaterialTheme.typography.bodySmall,
                  color = if (isDarkSurface) Color(0xFFCBD5E1) else Color(0xFF334155)
                )
                if (streakFreezeEnabled) {
                  Text(
                    text = s.streakFreezeLeftFmt(freezesLeft),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDarkSurface) Color(currentSpec.glowArgb) else Color(currentSpec.lightTitleArgb),
                    fontWeight = FontWeight.SemiBold
                  )
                }
              }
            }
          }
        }
        var nameDraft by remember(catName) { mutableStateOf(catName) }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = nameDraft,
            onValueChange = { if (it.length <= 18) nameDraft = it },
            placeholder = { Text(s.catNameHint) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          FilledTonalButton(
            onClick = { onSaveCatName(nameDraft) },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
          ) { Text(s.saveBtn, maxLines = 1) }
        }
        HorizontalDivider()
        LazyColumn(modifier = Modifier.heightIn(max = 310.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
          items(StreakRankHelper.tiers, key = { it.level }) { tier ->
            val unlocked = streakDays >= tier.minDays
            val isCurrent = current?.level == tier.level
            val tierSpec = remember(tier.level) { StreakRankHelper.visualSpec(tier.level) }
            val rowBg = when {
              isCurrent -> Color(tierSpec.primaryArgb).copy(alpha = if (isDarkSurface) 0.22f else 0.14f)
              unlocked -> Color(tierSpec.primaryArgb).copy(alpha = if (isDarkSurface) 0.12f else 0.08f)
              else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            }
            val rowBorder = if (isCurrent) {
              BorderStroke(1.2.dp, Color(tierSpec.frameEndArgb).copy(alpha = 0.75f))
            } else if (unlocked) {
              BorderStroke(0.8.dp, Color(tierSpec.frameStartArgb).copy(alpha = 0.35f))
            } else null

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = rowBg,
              border = rowBorder
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                  RankEmblemBadge(
                    rankLevel = tier.level,
                    size = 34.dp,
                    unlocked = unlocked,
                    animated = isCurrent
                  )
                  Column {
                    Text(
                      text = StreakRankHelper.tierName(tier.level, s),
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Medium,
                      color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                      text = s.rankReqDaysFmt(tier.minDays),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
                Text(
                  text = if (unlocked) "✓" else "${streakDays}/${tier.minDays}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = if (unlocked) {
                    if (isDarkSurface) Color(tierSpec.frameEndArgb) else Color(tierSpec.lightTitleArgb)
                  } else MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } }
  )
}

internal fun showSystemBiometricPrompt(
  context: Context,
  title: String,
  subtitle: String,
  cancelLabel: String,
  onSuccess: () -> Unit,
  onUnavailable: () -> Unit
) {
  try {
    val bm = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
    val canAuth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      bm?.canAuthenticate(
        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
          android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
      )
    } else {
      @Suppress("DEPRECATION")
      bm?.canAuthenticate()
    }
    if (canAuth != android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
      onUnavailable()
      return
    }
    val builder = android.hardware.biometrics.BiometricPrompt.Builder(context)
      .setTitle(title)
      .setSubtitle(subtitle)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      builder.setAllowedAuthenticators(
        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
          android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
      )
    } else {
      builder.setNegativeButton(cancelLabel, context.mainExecutor) { _, _ -> }
    }
    builder.build().authenticate(
      android.os.CancellationSignal(),
      context.mainExecutor,
      object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) {
          onSuccess()
        }
      }
    )
  } catch (_: Exception) {
    onUnavailable()
  }
}


