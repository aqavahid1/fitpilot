package com.fitpilot.fitness.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.FitnessProgressionCatalog
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengesScreen(
    snapshot: FitPilotSnapshot,
    strings: Str,
    onOpenWorkouts: () -> Unit
) {
    val isFa = strings.isFa
    val profile = snapshot.profile ?: return
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Stats, 1=Challenges, 2=Badges

    val weekStart = snapshot.todayEpochDay - 6
    val weeklyLogs = snapshot.workoutLogs.filter { it.epochDay >= weekStart }
    val weeklyMeals = snapshot.mealLogs.filter { it.epochDay >= weekStart }
    val weeklyMinutes = weeklyLogs.sumOf { (it.durationSeconds / 60).coerceAtLeast(if (it.durationSeconds > 0) 1 else 0) }
    val weeklyCaloriesBurned = weeklyLogs.sumOf { it.estimatedCalories }
    val weeklyDaysActive = (weeklyLogs.map { it.epochDay } + weeklyMeals.map { it.epochDay }).distinct().size
    val weeklyScore = ((weeklyLogs.size * 22) + (weeklyMeals.size * 6) + (snapshot.todayWaterMl / 250) * 4).coerceIn(0, 100)

    val unlockedBadgeIds = remember(profile.unlockedBadgesCsv) {
        profile.unlockedBadgesCsv.split(",").filter { it.isNotBlank() }.toSet()
    }

    val weekdayLabels = if (isFa) listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    else listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")

    val dailyWorkoutMin = (6 downTo 0).map { offset ->
        val day = snapshot.todayEpochDay - offset
        snapshot.workoutLogs.filter { it.epochDay == day }.sumOf { (it.durationSeconds / 60).coerceAtLeast(if (it.durationSeconds > 0) 1 else 0) }.toFloat()
    }
    val dailyWater = (6 downTo 0).map { offset ->
        val day = snapshot.todayEpochDay - offset
        snapshot.waterLogs.filter { it.epochDay == day }.sumOf { it.amountMl }.toFloat()
    }
    val dailyProtein = (6 downTo 0).map { offset ->
        val day = snapshot.todayEpochDay - offset
        snapshot.mealLogs.filter { it.epochDay == day }.sumOf { it.proteinG }.toFloat()
    }

    Column(modifier = Modifier.fillMaxSize().background(CanvasOffWhite)) {
        // Gordol pill tab switcher
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = PillDockBg,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                val tabs = if (isFa) listOf("آمار", "چالش‌ها", "نشان‌ها") else listOf("Stats", "Challenges", "Badges")
                tabs.forEachIndexed { idx, lbl ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) SurfaceWhite else Color.Transparent,
                        shadowElevation = if (active) 2.dp else 0.dp,
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) DarkNavyText else MutedNavyText)
                        }
                    }
                }
            }
        }

        ResponsiveContentContainer(modifier = Modifier.weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        // Semi-Circular Arc Score Gauge Hero Card (All Unlocked — zero Plus locks!)
                        item {
                            FitPilotCard(containerColor = SurfaceWhite, borderColor = BorderBlueTint) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    GordolSemiArcGauge(
                                        progress = weeklyScore / 100f,
                                        valueText = toLocaleDigits(weeklyScore, isFa),
                                        subtitleText = if (isFa) "امتیاز این هفته" else "Weekly Score"
                                    )
                                    HorizontalDivider(color = DividerSoft)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        StatsSummaryCol(toLocaleDigits(weeklyDaysActive, isFa), if (isFa) "روز ثبت" else "Days")
                                        StatsSummaryCol(toLocaleDigits(weeklyMeals.size, isFa), if (isFa) "وعده" else "Meals")
                                        StatsSummaryCol(toLocaleDigits(weeklyLogs.size, isFa), if (isFa) "جلسه تمرین" else "Workouts")
                                    }
                                }
                            }
                        }

                        // Workout Time Card
                        item {
                            FitPilotCard {
                                FitPilotSectionHeader(
                                    title = if (isFa) "زمان تمرین" else "Workout Time",
                                    icon = Icons.Default.Schedule,
                                    tint = PrimaryBlue,
                                    subtitle = if (isFa) "${toLocaleDigits(weeklyMinutes, true)} دقیقه این هفته • ~${toLocaleDigits(weeklyCaloriesBurned, true)} kcal" else "$weeklyMinutes min • ~$weeklyCaloriesBurned kcal"
                                )
                                SimpleBarComparisonChart(labels = weekdayLabels, values = dailyWorkoutMin, barColor = PrimaryBlue)
                            }
                        }

                        // Hydration Card
                        item {
                            FitPilotCard {
                                FitPilotSectionHeader(
                                    title = if (isFa) "آب دریافتی" else "Water Intake",
                                    icon = Icons.Default.WaterDrop,
                                    tint = TealAccent
                                )
                                SimpleBarComparisonChart(
                                    labels = weekdayLabels,
                                    values = dailyWater,
                                    barColor = TealAccent,
                                    goalLine = profile.dailyWaterGoalMl.toFloat()
                                )
                            }
                        }

                        // Protein Card
                        item {
                            FitPilotCard {
                                FitPilotSectionHeader(
                                    title = if (isFa) "پروتئین دریافتی" else "Protein Intake",
                                    icon = Icons.Default.Restaurant,
                                    tint = SecondaryPurple
                                )
                                SimpleBarComparisonChart(labels = weekdayLabels, values = dailyProtein, barColor = SecondaryPurple)
                            }
                        }

                        // Body Measurements + Live BMI
                        item {
                            FitPilotCard {
                                FitPilotSectionHeader(
                                    title = if (isFa) "اندازه‌های بدن" else "Body Measurements",
                                    icon = Icons.Default.MonitorWeight,
                                    tint = GreenSuccess
                                )
                                BmiGaugeBar(
                                    heightCm = snapshot.measurements.heightCm,
                                    weightKg = snapshot.measurements.weightKg,
                                    isFa = isFa
                                )
                                SimpleLineTrendChart(
                                    values = snapshot.weightHistory.take(10).reversed().map { it.weightKg },
                                    emptyText = if (isFa) "برای مشاهده نمودار روند وزن را از پروفایل ثبت کن." else "Log weight from Profile to see trend."
                                )
                            }
                        }
                    }

                    1 -> {
                        if (snapshot.challenges.isEmpty()) {
                            item {
                                FitPilotEmptyState(
                                    icon = Icons.Default.Flag,
                                    title = if (isFa) "چالشی ثبت نشده" else "No Challenges Yet",
                                    message = if (isFa) "با شروع اولین تمرین چالش‌ها فعال می‌شوند." else "Start a workout to unlock challenges.",
                                    actionLabel = if (isFa) "رفتن به تمرین‌ها" else "Browse Workouts",
                                    onAction = onOpenWorkouts
                                )
                            }
                        } else {
                            items(snapshot.challenges, key = { it.id }) { ch ->
                                val ratio = (ch.currentCount.toFloat() / ch.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
                                FitPilotCard {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        SmartFitChip(
                                            label = if (ch.period == "WEEKLY") (if (isFa) "هفتگی" else "Weekly") else (if (isFa) "ماهانه" else "Monthly"),
                                            containerColor = if (ch.completed) GreenSuccessSoft else PrimaryBlueSoft,
                                            contentColor = if (ch.completed) GreenSuccess else PrimaryBlueDeep
                                        )
                                        SmartFitChip(label = "+${toLocaleDigits(ch.xpReward, isFa)} XP", containerColor = OrangeWarningSoft, contentColor = OrangeWarning, icon = Icons.Default.Star)
                                    }
                                    Text(if (isFa) ch.titleFa else ch.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                    Text(if (isFa) ch.descriptionFa else ch.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
                                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)), color = if (ch.completed) GreenSuccess else PrimaryBlue, trackColor = DividerSoft)
                                    Text("${toLocaleDigits(ch.currentCount, isFa)} / ${toLocaleDigits(ch.targetCount, isFa)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (ch.completed) GreenSuccess else PrimaryBlue)
                                }
                            }
                        }
                    }

                    else -> {
                        items(FitnessProgressionCatalog.badges, key = { it.id }) { badge ->
                            val unlocked = badge.id in unlockedBadgeIds
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = SurfaceWhite,
                                border = BorderStroke(1.dp, if (unlocked) PrimaryBlue else BorderBlueTint),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(46.dp).clip(CircleShape).background(if (unlocked) PrimaryBlueSoft else BackgroundSubtle),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(if (unlocked) Icons.Default.Verified else Icons.Default.Lock, contentDescription = null, tint = if (unlocked) PrimaryBlue else SoftGrayText)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(if (isFa) badge.titleFa else badge.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                        Text(
                                            text = if (unlocked) (if (isFa) "باز شده ✓" else "Unlocked ✓") else (if (isFa) "با تداوم تمرین باز می‌شود" else "Earned through steady activity"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (unlocked) GreenSuccess else MutedNavyText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsSummaryCol(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DarkNavyText)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
    }
}
