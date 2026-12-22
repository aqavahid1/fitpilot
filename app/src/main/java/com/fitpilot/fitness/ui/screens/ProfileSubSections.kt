package com.fitpilot.fitness.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.fitpilot.fitness.data.local.NotificationSettings
import com.fitpilot.fitness.data.repository.DecryptedInjury
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.notifications.ReminderScheduler
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InjurySafetySection(
    snapshot: FitPilotSnapshot,
    strings: Str,
    onSaveInjury: (Long, String, String, Int, String, String, String, String, Boolean) -> Unit,
    onDeleteInjury: (Long) -> Unit
) {
    val isFa = strings.isFa
    var selectedSide by remember { mutableStateOf("FRONT") }
    var selectedZone by remember { mutableStateOf(BodyZone.KNEES) }
    var severity by remember { mutableIntStateOf(4) }
    var onsetText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("") }
    var painContext by remember { mutableStateOf("MOVEMENT") } // REST, MOVEMENT, BOTH
    var notes by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf(0L) }
    var followUpAcknowledged by remember { mutableStateOf(false) }

    val activeZoneIds = snapshot.activeInjuries.map { it.entity.bodyZoneId }.toSet()

    FitPilotCard {
        FitPilotSectionHeader(
            title = strings.injurySafetyTitle,
            icon = Icons.Default.HealthAndSafety,
            tint = OrangeWarning
        )

        FitPilotStatusBanner(
            tone = BannerTone.WARNING,
            message = strings.nonDiagnosticDisclaimer
        )

        BodyMapSelector(
            selectedZone = selectedZone,
            selectedSide = selectedSide,
            activeZoneIds = activeZoneIds,
            isFa = isFa,
            onSelectSide = { selectedSide = it },
            onSelectZone = { selectedZone = it }
        )

        Text(
            "${if (isFa) "شدت درد (۱ تا ۱۰)" else "Pain Severity (1-10)"}: $severity",
            style = MaterialTheme.typography.titleSmall,
            color = DarkNavyText
        )
        Slider(value = severity.toFloat(), onValueChange = { severity = it.toInt() }, valueRange = 1f..10f, steps = 8)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "MOVEMENT" to (if (isFa) "هنگام حرکت" else "On Movement"),
                "REST" to (if (isFa) "در استراحت" else "At Rest"),
                "BOTH" to (if (isFa) "هر دو" else "Both")
            ).forEach { (id, lbl) ->
                FilterChip(
                    selected = painContext == id,
                    onClick = { painContext = id },
                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        OutlinedTextField(
            value = onsetText,
            onValueChange = { onsetText = it },
            label = { Text(if (isFa) "شروع درد (مثلاً پس از دویدن یا ناگهانی)" else "Onset (e.g. sudden / gradual)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = durationText,
            onValueChange = { durationText = it },
            label = { Text(if (isFa) "مدت زمان (مثلاً ۳ روز)" else "Duration (e.g. 3 days)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(if (isFa) "یادداشت‌های ایمنی (رمزنگاری‌شده)" else "Safety Notes (Encrypted)") },
            modifier = Modifier.fillMaxWidth()
        )

        // Follow-up Safety Questions & Warning Signs
        Surface(color = PrimaryBlueSoft, shape = RoundedCornerShape(14.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isFa) "پرسش‌های ایمنی و علائم هشدار:" else "Safety Follow-up & Warning Signs:",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryBlue
                )
                Text(
                    text = if (isFa)
                        "• آیا درد تیرکشنده، بی‌حسی، گزگز، تورم شدید یا ناپایداری مفصل دارید؟\n" +
                            "• آیا درد با استراحت بهتر می‌شود یا در شب بدتر است؟\n" +
                            "در صورت شدت ۷+ یا علائم هشدار، ورزش روی این ناحیه را متوقف کرده و حتماً ارزیابی تخصصی پزشکی انجام دهید."
                    else
                        "• Do you feel sharp radiating pain, numbness, swelling, or joint instability?\n" +
                            "• Does it ease with rest or worsen at night?\n" +
                            "For severity 7+ or warning signs, pause affected workouts and seek professional medical clearance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkNavyText
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Checkbox(checked = followUpAcknowledged, onCheckedChange = { followUpAcknowledged = it })
                    Text(
                        if (isFa) "سوالات ایمنی را خواندم و تمرین‌های مرتبط متوقف شوند" else "Acknowledged — pause aggravating exercises",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Button(
            onClick = {
                onSaveInjury(editingId, selectedZone.id, selectedSide, severity, onsetText, durationText, painContext, notes, false)
                editingId = 0L; onsetText = ""; durationText = ""; notes = ""
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_injury_button")
        ) {
            Text(
                if (editingId > 0L) (if (isFa) "به‌روزرسانی سابقه درد" else "Update Pain Record")
                else (if (isFa) "ثبت درد و فعال‌سازی فیلتر ایمنی" else "Log Pain & Activate Safety Filter")
            )
        }

        if (snapshot.injuries.isEmpty()) {
            FitPilotStatusBanner(
                tone = BannerTone.SUCCESS,
                message = if (isFa) "هیچ درد یا محدودیت فعالی ثبت نشده است." else "No active pain or injury restrictions logged."
            )
        } else {
            snapshot.injuries.forEach { rec ->
                InjuryHistoryRow(
                    record = rec,
                    isFa = isFa,
                    onToggleClearance = {
                        onSaveInjury(
                            rec.entity.id, rec.entity.bodyZoneId, rec.entity.bodySide, rec.entity.severity,
                            rec.entity.onsetText, rec.entity.durationText, rec.entity.painContext, rec.notes, !rec.entity.clearedForExercise
                        )
                    },
                    onEdit = {
                        editingId = rec.entity.id
                        selectedZone = BodyZone.entries.find { it.id == rec.entity.bodyZoneId } ?: BodyZone.KNEES
                        selectedSide = rec.entity.bodySide
                        severity = rec.entity.severity
                        onsetText = rec.entity.onsetText
                        durationText = rec.entity.durationText
                        painContext = rec.entity.painContext
                        notes = rec.notes
                    },
                    onDelete = {
                        if (editingId == rec.entity.id) {
                            editingId = 0L; onsetText = ""; durationText = ""; notes = ""
                        }
                        onDeleteInjury(rec.entity.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun InjuryHistoryRow(
    record: DecryptedInjury,
    isFa: Boolean,
    onToggleClearance: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val zone = BodyZone.entries.find { it.id == record.entity.bodyZoneId }
    val requiresProfessionalClearance = record.entity.severity >= 7
    Surface(color = BackgroundLight, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${if (isFa) zone?.titleFa else zone?.titleEn} • ${record.entity.severity}/10",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (record.entity.clearedForExercise) GreenSuccess else OrangeWarning
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = RedDanger, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (record.notes.isNotBlank()) {
                Text(record.notes, style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
            }
            TextButton(onClick = onToggleClearance, contentPadding = PaddingValues(0.dp)) {
                Text(
                    if (record.entity.clearedForExercise) {
                        if (isFa) "تأیید‌شده برای بازگشت ✓ (لمس برای توقف مجدد)" else "Cleared to resume ✓ (tap to pause)"
                    } else if (requiresProfessionalClearance) {
                        if (isFa) "آسیب شدید: تأیید پزشک/فیزیوتراپیست پیش از ادامه" else "Severe: Confirm professional clearance to resume"
                    } else {
                        if (isFa) "علامت‌گذاری بهبودی / بازگشت تدریجی" else "Mark cleared for gradual return"
                    }
                )
            }
        }
    }
}

@Composable
fun ReportsAndChallengesSection(snapshot: FitPilotSnapshot, strings: Str) {
    val isFa = strings.isFa
    val weeklyLogs = snapshot.workoutLogs.filter { it.epochDay >= snapshot.todayEpochDay - 6 }
    val monthlyLogs = snapshot.workoutLogs.filter { it.epochDay >= snapshot.todayEpochDay - 29 }
    val weeklyMinTotal = weeklyLogs.sumOf { (it.durationSeconds / 60).coerceAtLeast(if (it.durationSeconds > 0) 1 else 0) }
    val monthlyMinTotal = monthlyLogs.sumOf { (it.durationSeconds / 60).coerceAtLeast(if (it.durationSeconds > 0) 1 else 0) }
    val monthlyCaloriesTotal = monthlyLogs.sumOf { it.estimatedCalories }

    val muscleCounts = remember(snapshot.workoutLogs) {
        val counts = mutableMapOf(
            "legs" to 0,
            "core" to 0,
            "upper" to 0,
            "mobility" to 0
        )
        snapshot.workoutLogs.forEach { log ->
            try {
                val arr = org.json.JSONArray(log.setsSummaryJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ex = com.fitpilot.fitness.domain.ExerciseCatalog.findById(obj.optString("id")) ?: continue
                    val sets = obj.optInt("sets", 1).coerceAtLeast(1)
                    when {
                        ex.category == com.fitpilot.fitness.domain.WorkoutCategory.YOGA ||
                            ex.category == com.fitpilot.fitness.domain.WorkoutCategory.STRETCHING -> counts["mobility"] = (counts["mobility"] ?: 0) + sets
                        ex.category == com.fitpilot.fitness.domain.WorkoutCategory.CORE -> counts["core"] = (counts["core"] ?: 0) + sets
                        ex.affectedZones.any { it == BodyZone.KNEES || it == BodyZone.HIPS || it == BodyZone.ANKLES } -> counts["legs"] = (counts["legs"] ?: 0) + sets
                        else -> counts["upper"] = (counts["upper"] ?: 0) + sets
                    }
                }
            } catch (_: Exception) {
                when (log.category) {
                    "CORE" -> counts["core"] = (counts["core"] ?: 0) + 3
                    "YOGA", "LIGHT", "STRETCHING" -> counts["mobility"] = (counts["mobility"] ?: 0) + 3
                    "CARDIO" -> counts["legs"] = (counts["legs"] ?: 0) + 3
                    else -> counts["upper"] = (counts["upper"] ?: 0) + 3
                }
            }
        }
        counts
    }
    val maxMuscleCount = (muscleCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

    FitPilotCard {
        FitPilotSectionHeader(
            title = strings.progressReportTitle,
            icon = Icons.Default.BarChart,
            tint = PrimaryBlue
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartFitStatTile(
                label = if (isFa) "هفته جاری" else "This Week",
                value = "${weeklyLogs.size} ${if (isFa) "جلسه" else "sess"}",
                icon = Icons.Default.CalendarMonth,
                tint = PrimaryBlue,
                modifier = Modifier.weight(1f)
            )
            SmartFitStatTile(
                label = if (isFa) "دقایق ماه" else "Month Min",
                value = "$monthlyMinTotal",
                icon = Icons.Default.Schedule,
                tint = SecondaryPurple,
                modifier = Modifier.weight(1f)
            )
            SmartFitStatTile(
                label = if (isFa) "کالری ماه" else "Month kcal",
                value = "~$monthlyCaloriesTotal",
                icon = Icons.Default.LocalFireDepartment,
                tint = OrangeWarning,
                modifier = Modifier.weight(1f)
            )
        }

        val weeklyMinutes = (6 downTo 0).map { offset ->
            val d = snapshot.todayEpochDay - offset
            snapshot.workoutLogs.filter { it.epochDay == d }
                .sumOf { (it.durationSeconds / 60).coerceAtLeast(if (it.durationSeconds > 0) 1 else 0) }
                .toFloat()
        }
        SimpleBarComparisonChart(
            labels = if (isFa) listOf("۶-", "۵-", "۴-", "۳-", "۲-", "دیروز", "امروز") else listOf("-6", "-5", "-4", "-3", "-2", "Yest", "Today"),
            values = weeklyMinutes,
            barColor = PrimaryBlue
        )

        HorizontalDivider(color = DividerSoft)

        Text(
            text = if (isFa) "روند وزن و شاخص توده بدنی (BMI)" else "Weight Trend & Live BMI",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = DarkNavyText
        )
        BmiGaugeBar(
            heightCm = snapshot.measurements.heightCm,
            weightKg = snapshot.measurements.weightKg,
            isFa = isFa
        )
        val weights = snapshot.weightHistory.take(10).reversed().map { it.weightKg }
        SimpleLineTrendChart(
            values = weights,
            emptyText = if (isFa) "برای مشاهده نمودار روند، وزن خود را ذخیره کنید." else "Save your weight above to view your trend."
        )

        HorizontalDivider(color = DividerSoft)

        Text(
            text = if (isFa) "پیشرفت گروه‌های عضلانی (بر اساس تمرین‌های واقعی)" else "Muscle Group Progress (Logged Sets)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = DarkNavyText
        )
        MuscleProgressList(
            entries = listOf(
                MuscleProgressEntry("پایین‌تنه و پاها", "Legs & Glutes", muscleCounts["legs"] ?: 0, (muscleCounts["legs"] ?: 0).toFloat() / maxMuscleCount, PrimaryBlue),
                MuscleProgressEntry("شکم و میان‌تنه", "Abs & Core", muscleCounts["core"] ?: 0, (muscleCounts["core"] ?: 0).toFloat() / maxMuscleCount, SecondaryPurple),
                MuscleProgressEntry("بالاتنه و بازو", "Upper Body", muscleCounts["upper"] ?: 0, (muscleCounts["upper"] ?: 0).toFloat() / maxMuscleCount, TealAccent),
                MuscleProgressEntry("یوگا و انعطاف", "Yoga & Mobility", muscleCounts["mobility"] ?: 0, (muscleCounts["mobility"] ?: 0).toFloat() / maxMuscleCount, GreenSuccess)
            ),
            isFa = isFa
        )

        HorizontalDivider(color = DividerSoft)
        Text(strings.weeklyChallenges, style = MaterialTheme.typography.titleSmall, color = DarkNavyText)
        snapshot.challenges.forEach { ch ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isFa) ch.titleFa else ch.titleEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkNavyText,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (ch.completed) GreenSuccessSoft else PrimaryBlueSoft,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "${ch.currentCount}/${ch.targetCount}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (ch.completed) GreenSuccess else PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationsAndPrivacySection(
    snapshot: FitPilotSnapshot,
    strings: Str,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onSendTestReminder: () -> Unit,
    onExportPlainJson: suspend () -> String,
    onExportEncrypted: suspend (String) -> String,
    onRestoreEncrypted: suspend (String, String) -> Unit,
    onDeleteAllData: () -> Unit
) {
    val isFa = strings.isFa
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notif = snapshot.notificationSettings

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> if (granted) onSendTestReminder() }
    )

    var inspectJson by remember { mutableStateOf<String?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var restorePayload by remember { mutableStateOf("") }
    var privacyStatus by remember { mutableStateOf<Pair<BannerTone, String>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Notifications Card
    FitPilotCard {
        FitPilotSectionHeader(
            title = if (isFa) "تنظیمات یادآورها و ساعات سکوت" else "Notifications & Quiet Hours",
            icon = Icons.Default.NotificationsActive,
            tint = PrimaryBlue,
            subtitle = "${if (isFa) "ساعات سکوت" else "Quiet Hours"}: ${notif.quietStartHour}:00 – ${notif.quietEndHour}:00"
        )

        ToggleRow(if (isFa) "مکث سراسری تمام یادآورها" else "Global Pause", notif.globalPaused) {
            onUpdateNotifications(notif.copy(globalPaused = it))
        }
        ToggleRow(if (isFa) "یادآور تمرین" else "Workout Reminders", notif.workoutEnabled) {
            onUpdateNotifications(notif.copy(workoutEnabled = it))
        }
        ToggleRow(if (isFa) "یادآور آب" else "Water Reminders", notif.waterEnabled) {
            onUpdateNotifications(notif.copy(waterEnabled = it))
        }
        ToggleRow(if (isFa) "یادآور وعده غذایی" else "Meal Reminders", notif.mealEnabled) {
            onUpdateNotifications(notif.copy(mealEnabled = it))
        }
        ToggleRow(if (isFa) "چالش‌ها و پیشرفت" else "Challenges & Progress", notif.challengeEnabled) {
            onUpdateNotifications(notif.copy(challengeEnabled = it, progressEnabled = it))
        }
        ToggleRow(if (isFa) "انگیزه فیتو" else "Fito Motivation", notif.motivationEnabled) {
            onUpdateNotifications(notif.copy(motivationEnabled = it))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    onUpdateNotifications(notif.copy(snoozedUntilMillis = System.currentTimeMillis() + 2 * 3600_000L))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text(if (isFa) "تعویق ۲ ساعته" else "Snooze 2h") }

            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderScheduler.hasNotificationPermission(context)) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestReminder()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text(if (isFa) "تست یادآور" else "Test Reminder") }
        }
    }

    Spacer(Modifier.height(14.dp))

    // Encrypted Local Storage & Backup/Restore Card
    FitPilotCard {
        FitPilotSectionHeader(
            title = if (isFa) "حریم خصوصی و پشتیبان رمزنگاری‌شده" else "Privacy & Encrypted Local Backup",
            icon = Icons.Default.Lock,
            tint = PrimaryBlue
        )
        FitPilotStatusBanner(
            tone = BannerTone.INFO,
            message = if (isFa)
                "تمام اطلاعات منحصراً روی دستگاه شما و با رمزنگاری AES-256 ذخیره می‌شود. هیچ همگام‌سازی ابری یا بک‌آپ خودکار ابری وجود ندارد."
            else
                "All data stays strictly on your device with AES-256 local encryption. Zero cloud fitness sync."
        )

        OutlinedButton(
            onClick = { scope.launch { inspectJson = onExportPlainJson() } },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(if (isFa) "مشاهده داده‌های ذخیره‌شده من" else "Inspect My Stored Data")
        }

        OutlinedTextField(
            value = backupPassword,
            onValueChange = { backupPassword = it },
            label = { Text(if (isFa) "رمز عبور پشتیبان (حداقل ۴ کاراکتر)" else "Backup Passphrase (min 4 chars)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_password_input")
        )

        Button(
            onClick = {
                scope.launch {
                    try {
                        val enc = onExportEncrypted(backupPassword)
                        restorePayload = enc
                        val dir = File(context.filesDir, "backups").apply { mkdirs() }
                        val file = File(dir, "fitpilot_backup.fpbak")
                        file.writeText(enc)
                        val uri = FileProvider.getUriForFile(context, "com.fitpilot.fitness.fileprovider", file)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "SmartFit Encrypted Backup"))
                        privacyStatus = BannerTone.SUCCESS to (if (isFa) "پشتیبان رمزنگاری‌شده ساخته شد." else "Encrypted backup created.")
                    } catch (e: Exception) {
                        privacyStatus = BannerTone.ERROR to (e.localizedMessage ?: "Export error")
                    }
                }
            },
            enabled = backupPassword.length >= 4,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("export_encrypted_backup_btn")
        ) {
            Text(if (isFa) "ساخت و اشتراک‌گذاری پشتیبان رمزنگاری‌شده" else "Export & Share Encrypted Backup")
        }

        OutlinedTextField(
            value = restorePayload,
            onValueChange = { restorePayload = it },
            label = { Text(if (isFa) "متن پشتیبان رمزنگاری‌شده برای بازیابی" else "Paste Encrypted Backup Payload to Restore") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = {
                scope.launch {
                    try {
                        onRestoreEncrypted(restorePayload, backupPassword)
                        privacyStatus = BannerTone.SUCCESS to (if (isFa) "بازیابی رمزنگاری‌شده با موفقیت انجام شد." else "Encrypted backup restored.")
                    } catch (e: Exception) {
                        privacyStatus = BannerTone.ERROR to (e.localizedMessage ?: "Restore error")
                    }
                }
            },
            enabled = backupPassword.length >= 4 && restorePayload.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("restore_encrypted_backup_btn")
        ) {
            Text(if (isFa) "بازیابی از پشتیبان رمزنگاری‌شده" else "Restore Encrypted Backup")
        }

        if (privacyStatus != null) {
            FitPilotStatusBanner(
                tone = privacyStatus!!.first,
                message = privacyStatus!!.second
            )
        }

        OutlinedButton(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDanger),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("delete_all_data_btn")
        ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isFa) "حذف کامل تمام اطلاعات دستگاه" else "Delete All Device Data")
        }
    }

    if (inspectJson != null) {
        AlertDialog(
            onDismissRequest = { inspectJson = null },
            title = { Text(if (isFa) "بازرسی داده‌های محلی" else "Stored Local Data") },
            text = {
                Text(
                    inspectJson!!,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { Button(onClick = { inspectJson = null }) { Text("OK") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isFa) "تأیید حذف کامل" else "Confirm Complete Deletion") },
            text = {
                Text(
                    if (isFa) "تمام پروفایل، تمرین‌ها، وعده‌ها و سوابق شما از این دستگاه پاک می‌شود."
                    else "All local profile, workouts, meals, and injury logs will be permanently deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteAllData() },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text(if (isFa) "حذف کن" else "Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(if (isFa) "انصراف" else "Cancel") }
            }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
