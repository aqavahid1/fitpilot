package com.fitpilot.fitness.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.data.local.MemorySettings
import com.fitpilot.fitness.data.local.NotificationSettings
import com.fitpilot.fitness.data.repository.BodyMeasurements
import com.fitpilot.fitness.data.repository.DecryptedConversation
import com.fitpilot.fitness.data.repository.DecryptedFitoMemory
import com.fitpilot.fitness.data.repository.DecryptedWorkoutMemory
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.i18n.AppLang
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*

@Composable
fun ProfileScreen(
    snapshot: FitPilotSnapshot,
    activeLang: AppLang,
    strings: Str,
    onSwitchLanguage: (AppLang) -> Unit,
    onSaveProfile: (String, String, String, String, Int, Int, Int, Int, BodyMeasurements) -> Unit,
    onSaveInjury: (Long, String, String, Int, String, String, String, String, Boolean) -> Unit,
    onDeleteInjury: (Long) -> Unit,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onSendTestReminder: () -> Unit,
    onExportPlainJson: suspend () -> String,
    onExportEncrypted: suspend (String) -> String,
    onRestoreEncrypted: suspend (String, String) -> Unit,
    onDeleteAllData: () -> Unit,
    memorySettings: MemorySettings = MemorySettings(),
    activeMemories: List<DecryptedFitoMemory> = emptyList(),
    allMemories: List<DecryptedFitoMemory> = emptyList(),
    conversations: List<DecryptedConversation> = emptyList(),
    workoutMemories: List<DecryptedWorkoutMemory> = emptyList(),
    onUpdateMemorySettings: (MemorySettings) -> Unit = {},
    onAddMemory: (String, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onEditMemory: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeleteMemory: (Long) -> Unit = {},
    onClearConversationMemory: () -> Unit = {},
    onClearAllMemories: () -> Unit = {}
) {
    val profile = snapshot.profile ?: return
    val isFa = strings.isFa

    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var weightText by remember(snapshot.measurements.weightKg) { mutableStateOf(snapshot.measurements.weightKg?.toString() ?: "") }
    var heightText by remember(snapshot.measurements.heightCm) { mutableStateOf(snapshot.measurements.heightCm?.toString() ?: "") }
    var waistText by remember(snapshot.measurements.waistCm) { mutableStateOf(snapshot.measurements.waistCm?.toString() ?: "") }
    var calorieGoal by remember(profile.dailyCalorieGoal) { mutableStateOf(profile.dailyCalorieGoal.toString()) }
    var waterGoal by remember(profile.dailyWaterGoalMl) { mutableStateOf(profile.dailyWaterGoalMl.toString()) }
    var stepGoal by remember(profile.dailyStepGoal) { mutableStateOf(profile.dailyStepGoal.toString()) }
    var savedBanner by remember { mutableStateOf(false) }

    val levelProgress = ((profile.xp % 200) / 200f).coerceIn(0.08f, 1f)
    val bestDurationMin = (snapshot.workoutLogs.maxOfOrNull { it.durationSeconds } ?: 0) / 60
    val bestCalories = snapshot.workoutLogs.maxOfOrNull { it.estimatedCalories } ?: 0

    ResponsiveContentContainer(modifier = Modifier.background(CanvasOffWhite)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. GORDOL PROFILE HERO CARD: Circular Level Ring + Name + 3 Soft-Gray Stat Tiles
            item {
                FitPilotCard(containerColor = SurfaceWhite, borderColor = BorderBlueTint) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GordolMiniProgressRing(
                                progress = levelProgress,
                                ringColor = PrimaryBlue,
                                trackColor = PrimaryBlueSoft,
                                sizeDp = 62.dp,
                                strokeWidthDp = 6.dp
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (isFa) "سطح" else "LV",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedNavyText
                                    )
                                    Text(
                                        text = toLocaleDigits(profile.level, isFa),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "${profile.name} (${toLocaleDigits(profile.ageYears, isFa)}+)",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                                Text(
                                    text = if (isFa) "اسمارت‌فیت • مربی فیتو" else "SmartFit • Coach Fito",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedNavyText
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { onSwitchLanguage(if (activeLang == AppLang.FA) AppLang.EN else AppLang.FA) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = BackgroundSubtle,
                                contentColor = DarkNavyText
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("profile_language_toggle")
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "EN" else "فارسی")
                        }
                    }

                    // 3 inner soft-gray stat tiles (`XP | چالش فعال | جلسه تمرین`)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileInnerTile(toLocaleDigits(profile.xp, isFa), "XP", Modifier.weight(1f))
                        ProfileInnerTile(toLocaleDigits(snapshot.challenges.count { !it.completed }, isFa), if (isFa) "چالش فعال" else "Challenges", Modifier.weight(1f))
                        ProfileInnerTile(toLocaleDigits(snapshot.workoutLogs.size, isFa), if (isFa) "جلسه تمرین" else "Workouts", Modifier.weight(1f))
                    }
                }
            }

            // 2. Personal Records Card (`رکوردها`)
            item {
                FitPilotCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(OrangeWarningSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isFa) "رکوردها" else "Personal Records", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
                            Text(
                                text = if (snapshot.workoutLogs.isEmpty()) {
                                    if (isFa) "اولین تمرینت رو بزن تا رکوردها ثبت شن." else "Complete your first workout to set records."
                                } else {
                                    if (isFa) "طولانی‌ترین: ${toLocaleDigits(bestDurationMin, true)} دقیقه • بیشترین کالری: ${toLocaleDigits(bestCalories, true)} kcal"
                                    else "Longest: ${bestDurationMin}m • Top burn: $bestCalories kcal"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedNavyText
                            )
                        }
                    }
                }
            }

            // 3. Personal Info & Goals Card
            item {
                FitPilotCard {
                    FitPilotSectionHeader(
                        title = if (isFa) "اطلاعات فردی و اهداف روزانه" else "Personal Info & Daily Goals",
                        icon = Icons.Default.Person,
                        tint = PrimaryBlue
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; savedBanner = false },
                        label = { Text(strings.yourNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(weightText, { weightText = it; savedBanner = false }, label = { Text(if (isFa) "وزن (kg)" else "Weight") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(heightText, { heightText = it; savedBanner = false }, label = { Text(if (isFa) "قد (cm)" else "Height") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(waistText, { waistText = it; savedBanner = false }, label = { Text(if (isFa) "کمر (cm)" else "Waist") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(calorieGoal, { calorieGoal = it.filter(Char::isDigit); savedBanner = false }, label = { Text(if (isFa) "هدف کالری" else "Kcal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(waterGoal, { waterGoal = it.filter(Char::isDigit); savedBanner = false }, label = { Text(if (isFa) "آب (ml)" else "Water") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(stepGoal, { stepGoal = it.filter(Char::isDigit); savedBanner = false }, label = { Text(if (isFa) "گام" else "Steps") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (savedBanner) {
                        FitPilotStatusBanner(
                            tone = BannerTone.SUCCESS,
                            message = if (isFa) "تغییرات پروفایل ذخیره و رمزنگاری شد." else "Profile changes saved locally."
                        )
                    }
                    GordolDarkPillButton(
                        text = if (isFa) "ذخیره تغییرات پروفایل" else "Save Profile Changes",
                        icon = Icons.Default.Save,
                        onClick = {
                            onSaveProfile(
                                name, profile.goal, profile.experience, profile.lifestyle,
                                profile.availableMinutesPerDay,
                                calorieGoal.toIntOrNull() ?: profile.dailyCalorieGoal,
                                waterGoal.toIntOrNull() ?: profile.dailyWaterGoalMl,
                                stepGoal.toIntOrNull() ?: profile.dailyStepGoal,
                                snapshot.measurements.copy(
                                    weightKg = weightText.toFloatOrNull(),
                                    heightCm = heightText.toFloatOrNull(),
                                    waistCm = waistText.toFloatOrNull()
                                )
                            )
                            savedBanner = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. Injury & Pain Safety Center
            item {
                InjurySafetySection(snapshot, strings, onSaveInjury, onDeleteInjury)
            }

            // 5. Fito Persistent Memory Management
            item {
                MemoryManagementSection(
                    memorySettings = memorySettings,
                    activeMemories = activeMemories,
                    allMemories = allMemories,
                    conversations = conversations,
                    workoutMemories = workoutMemories,
                    strings = strings,
                    onUpdateMemorySettings = onUpdateMemorySettings,
                    onAddMemory = onAddMemory,
                    onEditMemory = onEditMemory,
                    onDeleteMemory = onDeleteMemory,
                    onClearConversationMemory = onClearConversationMemory,
                    onClearAllMemories = onClearAllMemories
                )
            }

            // 6. Notifications & Encrypted Local Backup
            item {
                NotificationsAndPrivacySection(
                    snapshot = snapshot,
                    strings = strings,
                    onUpdateNotifications = onUpdateNotifications,
                    onSendTestReminder = onSendTestReminder,
                    onExportPlainJson = onExportPlainJson,
                    onExportEncrypted = onExportEncrypted,
                    onRestoreEncrypted = onRestoreEncrypted,
                    onDeleteAllData = onDeleteAllData
                )
            }
        }
    }
}

@Composable
private fun ProfileInnerTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = BackgroundSubtle, modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
        }
    }
}
