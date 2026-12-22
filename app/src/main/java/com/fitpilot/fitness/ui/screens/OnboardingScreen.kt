package com.fitpilot.fitness.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.data.local.SmartFitOnboardingProfile
import com.fitpilot.fitness.data.repository.BodyMeasurements
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.i18n.AppLang
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import kotlin.math.roundToInt

private const val TOTAL_STEPS = 11

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    activeLang: AppLang,
    strings: Str,
    onLanguageChange: (AppLang) -> Unit,
    onComplete: (
        name: String,
        ageYears: Int,
        goal: String,
        experience: String,
        lifestyle: String,
        activityLevel: String,
        availableMinutes: Int,
        measurements: BodyMeasurements,
        onboardingProfile: SmartFitOnboardingProfile,
        initialPainZoneIds: List<String>,
        initialPainSeverity: Int,
        initialPainNotes: String
    ) -> Unit
) {
    val isFa = strings.isFa
    var step by rememberSaveable { mutableIntStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(false) }

    // Core identity
    var ageText by rememberSaveable { mutableStateOf("25") }
    var name by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("PREFER_NOT_TO_SAY") }

    // Goals, motivation & honest barriers
    var goal by rememberSaveable { mutableStateOf("FAT_LOSS") }
    var selectedMotivations by rememberSaveable { mutableStateOf("ENERGY") }
    var selectedBarriers by rememberSaveable { mutableStateOf("") }

    // Schedule & time
    var lifestyle by rememberSaveable { mutableStateOf("MODERATE") }
    var sittingHours by rememberSaveable { mutableStateOf("4_TO_6") }
    var availableMinutes by rememberSaveable { mutableIntStateOf(20) }
    var daysPerWeek by rememberSaveable { mutableIntStateOf(4) }
    var selectedDaysCsv by rememberSaveable { mutableStateOf("1,3,5,7") }

    // Focus muscles & experience
    var selectedTargetMuscles by rememberSaveable { mutableStateOf("full_body,core") }
    var experience by rememberSaveable { mutableStateOf("BEGINNER") }
    var difficultyPreference by rememberSaveable { mutableStateOf("ADAPTIVE") }

    // Pain / Injury body map
    var hasPain by rememberSaveable { mutableStateOf(false) }
    var bodyMapSide by rememberSaveable { mutableStateOf("FRONT") }
    var currentZoneId by rememberSaveable { mutableStateOf(BodyZone.KNEES.id) }
    var selectedPainZoneIdsCsv by rememberSaveable { mutableStateOf("") }
    var painSeverity by rememberSaveable { mutableIntStateOf(4) }
    var painNotes by rememberSaveable { mutableStateOf("") }

    // Habits
    var sleepHabit by rememberSaveable { mutableStateOf("BALANCED") }
    var nutritionHabit by rememberSaveable { mutableStateOf("BALANCED") }
    var mealsPerDay by rememberSaveable { mutableStateOf("3") }

    // Measurements
    var heightCm by rememberSaveable { mutableIntStateOf(173) }
    var weightKg by rememberSaveable { mutableIntStateOf(74) }
    var waistCm by rememberSaveable { mutableIntStateOf(86) }

    val progressAnimated by animateFloatAsState(
        targetValue = (step + 1).toFloat() / TOTAL_STEPS.toFloat(),
        animationSpec = tween(durationMillis = 320),
        label = "onboarding_progress"
    )

    BackHandler(enabled = step > 0) { step -= 1 }

    fun toggleCsv(csv: String, id: String): String {
        val set = csv.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(id)) set.remove(id)
        return set.joinToString(",")
    }

    fun goNext() {
        if (step < TOTAL_STEPS - 1) step += 1
    }

    fun finishOnboarding() {
        val parsedAge = (ageText.toIntOrNull() ?: 25).coerceIn(1, 120)
        val finalName = name.trim().ifBlank { if (isFa) "ورزشکار" else "Athlete" }
        val activityLevel = if (lifestyle == "DESK_JOB") "SEDENTARY" else lifestyle
        val painList = if (hasPain) {
            selectedPainZoneIdsCsv.split(",").filter { it.isNotBlank() }
        } else emptyList()

        onComplete(
            finalName,
            parsedAge,
            goal,
            experience,
            lifestyle,
            activityLevel,
            availableMinutes,
            BodyMeasurements(
                heightCm = heightCm.toFloat(),
                weightKg = weightKg.toFloat(),
                waistCm = waistCm.toFloat()
            ),
            SmartFitOnboardingProfile(
                gender = gender,
                motivationsCsv = selectedMotivations,
                barriersCsv = selectedBarriers,
                sleepHabit = sleepHabit,
                nutritionHabit = nutritionHabit,
                sittingHours = sittingHours,
                daysPerWeek = daysPerWeek,
                targetMusclesCsv = selectedTargetMuscles,
                difficultyPreference = difficultyPreference
            ),
            painList,
            painSeverity,
            painNotes
        )
    }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BackgroundLight)
                    .statusBarsPadding()
            ) {
                // Ultra-thin Gordol 3.dp blue top progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(DividerSoft)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressAnimated)
                            .background(PrimaryBlue)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (step > 0) {
                            IconButton(
                                onClick = { step -= 1 },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(BackgroundSubtle)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.backBtn,
                                    tint = DarkNavyText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { muted = !muted },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(BackgroundSubtle)
                            ) {
                                Icon(
                                    imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Audio",
                                    tint = MutedNavyText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isFa) "اسمارت‌فیت • روز اول" else "SmartFit • Day One",
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedNavyText
                    )

                    Surface(
                        onClick = { onLanguageChange(if (isFa) AppLang.EN else AppLang.FA) },
                        shape = RoundedCornerShape(999.dp),
                        color = BackgroundSubtle,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_language_toggle")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFa) "EN" else "فا",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = DarkNavyText
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            val isRulerStep = step == 3 || step == 8
            Surface(color = BackgroundLight) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRulerStep && step == 3) {
                        OnboardingCircleStepper(Icons.Default.Remove) {
                            availableMinutes = (availableMinutes - 5).coerceAtLeast(10)
                        }
                    }
                    val ctaTag = when (step) {
                        0 -> "onboarding_step0_next"
                        1 -> "onboarding_step1_next"
                        TOTAL_STEPS - 1 -> "onboarding_finish_button"
                        else -> "onboarding_next_btn"
                    }
                    GordolBluePillButton(
                        text = when (step) {
                            0 -> if (isFa) "شروع کنیم" else "Let's Start"
                            TOTAL_STEPS - 1 -> if (isFa) "بزن بریم" else "Start SmartFit"
                            else -> if (isFa) "ادامه" else "Continue"
                        },
                        onClick = { if (step == TOTAL_STEPS - 1) finishOnboarding() else goNext() },
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .widthIn(max = 280.dp)
                            .testTag(ctaTag)
                    )
                    if (isRulerStep && step == 3) {
                        OnboardingCircleStepper(Icons.Default.Add) {
                            availableMinutes = (availableMinutes + 5).coerceAtMost(60)
                        }
                    }
                }
            }
        }
    ) { padding ->
        ResponsiveContentContainer(modifier = Modifier.padding(padding)) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally { if (targetState > initialState) 44 else -44 }) togetherWith
                        (fadeOut(tween(170)) + slideOutHorizontally { if (targetState > initialState) -44 else 44 })
                },
                label = "gordol_onboarding"
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (current) {
                        0 -> StepWelcomeIdentity(
                            isFa = isFa,
                            strings = strings,
                            name = name,
                            ageText = ageText,
                            gender = gender,
                            onNameChange = { name = it },
                            onAgeChange = { ageText = it.filter(Char::isDigit).take(3) },
                            onGenderChange = { gender = it }
                        )

                        1 -> StepGoalAndMotivation(
                            isFa = isFa,
                            goal = goal,
                            selectedMotivations = selectedMotivations,
                            onGoalChange = { goal = it },
                            onToggleMotivation = { selectedMotivations = toggleCsv(selectedMotivations, it) }
                        )

                        2 -> StepBarriersChecklist(
                            isFa = isFa,
                            selectedBarriers = selectedBarriers,
                            onToggle = { selectedBarriers = toggleCsv(selectedBarriers, it) }
                        )

                        3 -> StepScheduleAndMinutes(
                            isFa = isFa,
                            daysPerWeek = daysPerWeek,
                            selectedDaysCsv = selectedDaysCsv,
                            availableMinutes = availableMinutes,
                            onDaysPerWeek = { daysPerWeek = it },
                            onToggleDay = { selectedDaysCsv = toggleCsv(selectedDaysCsv, it) },
                            onMinutesChange = { availableMinutes = it }
                        )

                        4 -> StepMinutesArcConfirmation(
                            isFa = isFa,
                            availableMinutes = availableMinutes,
                            daysPerWeek = daysPerWeek
                        )

                        5 -> StepMuscleHoneycomb(
                            isFa = isFa,
                            selectedTargetMuscles = selectedTargetMuscles,
                            onToggle = { selectedTargetMuscles = toggleCsv(selectedTargetMuscles, it) }
                        )

                        6 -> StepExperienceAndActivity(
                            isFa = isFa,
                            experience = experience,
                            difficultyPreference = difficultyPreference,
                            lifestyle = lifestyle,
                            sittingHours = sittingHours,
                            onExperience = { experience = it },
                            onDifficulty = { difficultyPreference = it },
                            onLifestyle = { lifestyle = it },
                            onSitting = { sittingHours = it }
                        )

                        7 -> StepInjuryBodyMap(
                            isFa = isFa,
                            hasPain = hasPain,
                            bodyMapSide = bodyMapSide,
                            currentZoneId = currentZoneId,
                            selectedPainZoneIdsCsv = selectedPainZoneIdsCsv,
                            painSeverity = painSeverity,
                            onHasPain = { hasPain = it; if (!it) selectedPainZoneIdsCsv = "" },
                            onSide = { bodyMapSide = it },
                            onZoneSelect = { zone ->
                                hasPain = true
                                currentZoneId = zone.id
                                selectedPainZoneIdsCsv = toggleCsv(selectedPainZoneIdsCsv, zone.id)
                            },
                            onSeverity = { painSeverity = it }
                        )

                        8 -> StepBodyMeasurementsRulers(
                            isFa = isFa,
                            heightCm = heightCm,
                            weightKg = weightKg,
                            waistCm = waistCm,
                            onHeight = { heightCm = it },
                            onWeight = { weightKg = it },
                            onWaist = { waistCm = it }
                        )

                        9 -> StepHabitsAndStartingPointBento(
                            isFa = isFa,
                            mealsPerDay = mealsPerDay,
                            nutritionHabit = nutritionHabit,
                            sleepHabit = sleepHabit,
                            heightCm = heightCm,
                            weightKg = weightKg,
                            waistCm = waistCm,
                            onMeals = { mealsPerDay = it },
                            onNutrition = { nutritionHabit = it },
                            onSleep = { sleepHabit = it }
                        )

                        else -> StepPlanReadyAndReminders(
                            isFa = isFa,
                            name = name.ifBlank { if (isFa) "دوست عزیز" else "Friend" },
                            goal = goal,
                            daysPerWeek = daysPerWeek,
                            availableMinutes = availableMinutes,
                            weightKg = weightKg,
                            heightCm = heightCm,
                            selectedTargetMuscles = selectedTargetMuscles
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun GordolEditorialHeading(
    eyebrow: String,
    primaryHeadline: String,
    secondaryHeadline: String? = null,
    secondaryColor: Color = SoftGrayText,
    subtitle: String? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelLarge,
            color = MutedNavyText,
            textAlign = TextAlign.Center
        )
        Text(
            text = primaryHeadline,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            color = DarkNavyText,
            textAlign = TextAlign.Center
        )
        if (!secondaryHeadline.isNullOrBlank()) {
            Text(
                text = secondaryHeadline,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = secondaryColor,
                textAlign = TextAlign.Center
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedNavyText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OnboardingCircleStepper(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = BackgroundSubtle,
        modifier = Modifier.size(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = DarkNavyText, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun StepWelcomeIdentity(
    isFa: Boolean,
    strings: Str,
    name: String,
    ageText: String,
    gender: String,
    onNameChange: (String) -> Unit,
    onAgeChange: (String) -> Unit,
    onGenderChange: (String) -> Unit
) {
    GordolEditorialHeading(
        eyebrow = if (isFa) "روز اول تو" else "Your Day One",
        primaryHeadline = if (isFa) "این بار،" else "This time,",
        secondaryHeadline = if (isFa) "برای خودت." else "for yourself.",
        subtitle = if (isFa) "من فیتو هستم؛ یک قدم کوچک به سمت حال بهتر." else "I'm Fito — one small step to feeling stronger."
    )

    FitoAnimatedAvatar(
        size = 112.dp,
        mood = FitoMood.HAPPY_WAVE,
        animateJumpWave = true
    )

    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        placeholder = { Text(if (isFa) "چی صدات کنیم؟ (نام تو)" else "What should we call you?") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_name_input")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        listOf(
            "FEMALE" to (if (isFa) "خانم" else "Female"),
            "MALE" to (if (isFa) "آقا" else "Male"),
            "PREFER_NOT_TO_SAY" to (if (isFa) "نامشخص" else "Skip")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(
                label = lbl,
                selected = gender == id,
                onClick = { onGenderChange(id) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    OutlinedTextField(
        value = ageText,
        onValueChange = onAgeChange,
        label = { Text(strings.ageInputLabel) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_age_input")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepGoalAndMotivation(
    isFa: Boolean,
    goal: String,
    selectedMotivations: String,
    onGoalChange: (String) -> Unit,
    onToggleMotivation: (String) -> Unit
) {
    FitoAnimatedAvatar(size = 86.dp, mood = FitoMood.COACHING, animateJumpWave = false)
    GordolEditorialHeading(
        eyebrow = if (isFa) "مسیر تو" else "Your Path",
        primaryHeadline = if (isFa) "دنبال چه تغییری؟" else "What change do you want?",
        subtitle = if (isFa) "تا سه‌تا دلیل که برات مهمه انتخاب کن." else "Pick your main goal and up to 3 feelings."
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            "FAT_LOSS" to (if (isFa) "کم کردن وزن" else "Fat Loss"),
            "MUSCLE_TONE" to (if (isFa) "قدرت و عضله" else "Build Strength"),
            "GENERAL_WELLNESS" to (if (isFa) "حفظ وزن و سلامتی" else "Stay Healthy"),
            "FLEXIBILITY" to (if (isFa) "انعطاف و یوگا" else "Flexibility"),
            "ENDURANCE" to (if (isFa) "استقامت و انرژی" else "Endurance")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(label = lbl, selected = goal == id, onClick = { onGoalChange(id) })
        }
    }

    HorizontalDivider(color = DividerSoft, modifier = Modifier.padding(vertical = 4.dp))

    Text(
        text = if (isFa) "چه حسی می‌خوای؟" else "How do you want to feel?",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = DarkNavyText
    )
    val motSet = selectedMotivations.split(",").filter { it.isNotBlank() }.toSet()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            "ENERGY" to (if (isFa) "انرژی بیشتر" else "More Energy"),
            "CONFIDENCE" to (if (isFa) "اعتماد به نفس" else "Confidence"),
            "SLEEP" to (if (isFa) "خواب بهتر" else "Better Sleep"),
            "FOCUS" to (if (isFa) "تمرکز" else "Focus"),
            "STRENGTH" to (if (isFa) "قدرت" else "Strength"),
            "MOOD" to (if (isFa) "حال بهتر" else "Better Mood"),
            "HEALTH" to (if (isFa) "سلامتی بلندمدت" else "Long-term Health"),
            "PRIDE" to (if (isFa) "احساس غرور" else "Feel Proud")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(label = lbl, selected = id in motSet, onClick = { onToggleMotivation(id) })
        }
    }
}

@Composable
private fun StepBarriersChecklist(
    isFa: Boolean,
    selectedBarriers: String,
    onToggle: (String) -> Unit
) {
    val barrierSet = selectedBarriers.split(",").filter { it.isNotBlank() }.toSet()
    GordolEditorialHeading(
        eyebrow = if (isFa) "یک شروع آگاهانه" else "Honest Start",
        primaryHeadline = if (isFa) "چی سد راهته؟" else "What gets in the way?",
        subtitle = if (isFa) "هر موردی که به تو نزدیکه رو انتخاب کن." else "Pick any that feel familiar."
    )

    val barriers = listOf(
        Triple("TIME", if (isFa) "وقت ندارم" else "Short on time", if (isFa) "جلسه‌های کوتاه ۱۵ دقیقه‌ای می‌سازیم که جا بشه." else "We'll design crisp 15-minute sessions."),
        Triple("MOTIVATION", if (isFa) "انگیزه‌ام زود می‌پره" else "Motivation fades fast", if (isFa) "قدم‌های کوچیک و جشن گرفتن پیوستگی کمکت می‌کنه." else "Small wins and streaks keep momentum alive."),
        Triple("START", if (isFa) "نمی‌دونم از کجا شروع کنم" else "Not sure where to start", if (isFa) "فیتو دقیقاً می‌گه امروز کدوم حرکت رو بزنی." else "Fito maps out today's exact routine."),
        Triple("DISTRACTION", if (isFa) "گوشی و حواس‌پرتی" else "Distractions", if (isFa) "پخش‌کننده تمام‌صفحه تمرکزت رو نگه می‌داره." else "Focused workout player keeps you locked in."),
        Triple("CRAVINGS", if (isFa) "هوس و بی‌برنامگی" else "Irregular eating", if (isFa) "ثبت ساده وعده و آب بدون سخت‌گیری." else "Simple meal & water tracking, zero guilt."),
        Triple("PAIN_FEAR", if (isFa) "نگرانی از آسیب یا درد" else "Fear of injury", if (isFa) "فیلتر ایمنی خودکار حرکات پرفشار را متوقف می‌کند." else "Auto safety filter pauses risky exercises.")
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        barriers.forEach { (id, title, reassurance) ->
            val selected = id in barrierSet
            Surface(
                onClick = { onToggle(id) },
                shape = RoundedCornerShape(22.dp),
                color = if (selected) InkDarkPill else BackgroundSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else DarkNavyText
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (selected) PrimaryBlue else Color.Transparent)
                                .border(2.dp, if (selected) PrimaryBlue else MutedNavyText.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    AnimatedVisibility(visible = selected) {
                        Text(
                            text = reassurance,
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryBlueLight,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepScheduleAndMinutes(
    isFa: Boolean,
    daysPerWeek: Int,
    selectedDaysCsv: String,
    availableMinutes: Int,
    onDaysPerWeek: (Int) -> Unit,
    onToggleDay: (String) -> Unit,
    onMinutesChange: (Int) -> Unit
) {
    GordolEditorialHeading(
        eyebrow = if (isFa) "برنامه هفتگی" else "Weekly Rhythm",
        primaryHeadline = if (isFa) "چند روز و چند دقیقه؟" else "How often & how long?",
        subtitle = if (isFa) "برنامه‌ات دقیقاً با وقت واقعی تو تنظیم می‌شه." else "Fits your actual week."
    )

    // Circular numbered 1..7 selector buttons
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        (1..7).forEach { d ->
            val selected = daysPerWeek == d
            Surface(
                onClick = { onDaysPerWeek(d) },
                shape = CircleShape,
                color = if (selected) InkDarkPill else BackgroundSubtle,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = toLocaleDigits(d, isFa),
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else DarkNavyText
                    )
                }
            }
        }
    }

    // Sat-Fri pill day chips
    val daySet = selectedDaysCsv.split(",").filter { it.isNotBlank() }.toSet()
    val dayPairs = if (isFa) listOf("1" to "ش", "2" to "ی", "3" to "د", "4" to "س", "5" to "چ", "6" to "پ", "7" to "ج")
    else listOf("1" to "Sat", "2" to "Sun", "3" to "Mon", "4" to "Tue", "5" to "Wed", "6" to "Thu", "7" to "Fri")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        dayPairs.forEach { (id, lbl) ->
            val sel = id in daySet
            Surface(
                onClick = { onToggleDay(id) },
                shape = RoundedCornerShape(999.dp),
                color = if (sel) PrimaryBlue else BackgroundSubtle,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) Color.White else DarkNavyText
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(6.dp))

    GordolTickRulerSlider(
        value = availableMinutes,
        range = 10..60,
        unitLabel = if (isFa) "دقیقه" else "min",
        isFa = isFa,
        onValueChange = onMinutesChange
    )
}

@Composable
private fun StepMinutesArcConfirmation(
    isFa: Boolean,
    availableMinutes: Int,
    daysPerWeek: Int
) {
    Spacer(Modifier.height(12.dp))
    Box(
        modifier = Modifier.size(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 20f
            drawArc(
                color = DividerSoft,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val sweep = ((availableMinutes.toFloat() / 60f).coerceIn(0.18f, 1f)) * 360f
            drawArc(
                color = PrimaryBlue,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = toLocaleDigits(availableMinutes, isFa),
                fontSize = 54.sp,
                fontWeight = FontWeight.Bold,
                color = DarkNavyText
            )
            Text(
                text = if (isFa) "دقیقه در روز" else "min / session",
                style = MaterialTheme.typography.labelLarge,
                color = MutedNavyText
            )
        }
    }
    GordolEditorialHeading(
        eyebrow = if (isFa) "${toLocaleDigits(daysPerWeek, true)} جلسه در هفته" else "$daysPerWeek sessions / week",
        primaryHeadline = if (isFa) "${toLocaleDigits(availableMinutes, true)} دقیقه،" else "$availableMinutes minutes,",
        secondaryHeadline = if (isFa) "کوتاه و کافی." else "short & effective.",
        secondaryColor = PrimaryBlue,
        subtitle = if (isFa) "پیوستگی خیلی مهم‌تر از جلسات طولانی و خسته‌کننده‌ست." else "Consistency always beats exhausting marathons."
    )
    FitoAnimatedAvatar(size = 86.dp, mood = FitoMood.CHEERING, animateJumpWave = false)
}

@Composable
private fun StepMuscleHoneycomb(
    isFa: Boolean,
    selectedTargetMuscles: String,
    onToggle: (String) -> Unit
) {
    val selectedSet = selectedTargetMuscles.split(",").filter { it.isNotBlank() }.toSet()
    GordolEditorialHeading(
        eyebrow = if (isFa) "تمرکز بدنی" else "Target Focus",
        primaryHeadline = if (isFa) "روی کجا تمرکز کنیم؟" else "Where should we focus?",
        subtitle = if (isFa) "یک یا چند ناحیه را انتخاب کن." else "Tap one or more target zones."
    )

    val rows = listOf(
        listOf(
            Triple("core", if (isFa) "شکم" else "Abs", Icons.Default.Adjust),
            Triple("chest", if (isFa) "سینه" else "Chest", Icons.Default.FitnessCenter)
        ),
        listOf(
            Triple("arms", if (isFa) "بازو" else "Arms", Icons.Default.AccessibilityNew),
            Triple("full_body", if (isFa) "کل بدن" else "Full Body", Icons.Default.Star),
            Triple("legs", if (isFa) "پا" else "Legs", Icons.Default.DirectionsRun)
        ),
        listOf(
            Triple("glutes", if (isFa) "باسن" else "Glutes", Icons.Default.Bolt),
            Triple("back_mobility", if (isFa) "سرشانه و پشت" else "Back & Shoulders", Icons.Default.SelfImprovement)
        )
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { (id, label, icon) ->
                    val selected = id in selectedSet
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable { onToggle(id) }
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) PrimaryBlueSoft else BackgroundSubtle)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) CoralHighlight else BorderBlueTint,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) PrimaryBlue else MutedNavyText,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryBlue)
                                        .border(2.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) DarkNavyText else MutedNavyText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepExperienceAndActivity(
    isFa: Boolean,
    experience: String,
    difficultyPreference: String,
    lifestyle: String,
    sittingHours: String,
    onExperience: (String) -> Unit,
    onDifficulty: (String) -> Unit,
    onLifestyle: (String) -> Unit,
    onSitting: (String) -> Unit
) {
    GordolEditorialHeading(
        eyebrow = if (isFa) "سطح تو" else "Your Level",
        primaryHeadline = if (isFa) "تجربه ورزشی و تحرکت" else "Experience & daily activity",
        subtitle = if (isFa) "هر زمان خواستی از تنظیمات تغییرش بده." else "Adjustable anytime."
    )

    val levels = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")
    val levelLabels = if (isFa) listOf("تازه‌کار", "متوسط", "حرفه‌ای") else listOf("Beginner", "Intermediate", "Pro")
    val expIndex = levels.indexOf(experience).coerceAtLeast(0)

    FitPilotCard(containerColor = BackgroundSubtle, borderColor = Color.Transparent) {
        Text(
            text = levelLabels[expIndex],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = PrimaryBlue,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Slider(
            value = expIndex.toFloat(),
            onValueChange = { onExperience(levels[it.roundToInt().coerceIn(0, 2)]) },
            valueRange = 0f..2f,
            steps = 1
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            levelLabels.forEachIndexed { idx, lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == expIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == expIndex) DarkNavyText else MutedNavyText
                )
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "GENTLE" to (if (isFa) "ملایم" else "Gentle"),
            "ADAPTIVE" to (if (isFa) "هوشمند" else "Adaptive"),
            "CHALLENGING" to (if (isFa) "چالشی" else "Challenging")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, difficultyPreference == id, { onDifficulty(id) }, Modifier.weight(1f))
        }
    }

    HorizontalDivider(color = DividerSoft)
    Text(if (isFa) "تحرک روزانه" else "Daily Movement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "DESK_JOB" to (if (isFa) "کم‌تحرک" else "Seated"),
            "MODERATE" to (if (isFa) "متوسط" else "Moderate"),
            "ACTIVE" to (if (isFa) "پرتحرک" else "Active")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, lifestyle == id, { onLifestyle(id) }, Modifier.weight(1f))
        }
    }

    Text(if (isFa) "ساعت نشستن در روز" else "Sitting Hours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "UNDER_4" to (if (isFa) "کمتر ۴" else "<4h"),
            "4_TO_6" to (if (isFa) "۴ تا ۶" else "4–6h"),
            "OVER_6" to (if (isFa) "۶+" else "6+h")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, sittingHours == id, { onSitting(id) }, Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepInjuryBodyMap(
    isFa: Boolean,
    hasPain: Boolean,
    bodyMapSide: String,
    currentZoneId: String,
    selectedPainZoneIdsCsv: String,
    painSeverity: Int,
    onHasPain: (Boolean) -> Unit,
    onSide: (String) -> Unit,
    onZoneSelect: (BodyZone) -> Unit,
    onSeverity: (Int) -> Unit
) {
    val activeZoneIds = selectedPainZoneIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
    val currentZone = BodyZone.entries.find { it.id == currentZoneId } ?: BodyZone.KNEES

    GordolEditorialHeading(
        eyebrow = if (isFa) "ایمنی مفاصل" else "Joint Safety",
        primaryHeadline = if (isFa) "جایی درد یا آسیب داره؟" else "Any pain or injuries?",
        subtitle = if (isFa) "فیتو حرکات پرفشار روی اون ناحیه رو متوقف می‌کنه." else "We automatically pause stressful movements."
    )

    BodyMapSelector(
        selectedZone = currentZone,
        selectedSide = bodyMapSide,
        activeZoneIds = activeZoneIds,
        isFa = isFa,
        onSelectSide = onSide,
        onSelectZone = onZoneSelect
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GordolPillChipOption(
            label = if (isFa) "هیچ‌کدوم" else "None",
            selected = !hasPain || activeZoneIds.isEmpty(),
            onClick = { onHasPain(false) }
        )
        BodyZone.entries.forEach { zone ->
            GordolPillChipOption(
                label = if (isFa) zone.titleFa else zone.titleEn,
                selected = hasPain && zone.id in activeZoneIds,
                onClick = { onZoneSelect(zone) }
            )
        }
    }

    if (hasPain && activeZoneIds.isNotEmpty()) {
        FitPilotCard(containerColor = OrangeWarningSoft, borderColor = OrangeWarning.copy(alpha = 0.3f)) {
            Text(
                text = if (isFa) "شدت درد: ${toLocaleDigits(painSeverity, true)} از ۱۰" else "Severity: $painSeverity / 10",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = DarkNavyText
            )
            Slider(value = painSeverity.toFloat(), onValueChange = { onSeverity(it.roundToInt()) }, valueRange = 1f..10f, steps = 8)
        }
    }
}

@Composable
private fun StepBodyMeasurementsRulers(
    isFa: Boolean,
    heightCm: Int,
    weightKg: Int,
    waistCm: Int,
    onHeight: (Int) -> Unit,
    onWeight: (Int) -> Unit,
    onWaist: (Int) -> Unit
) {
    GordolEditorialHeading(
        eyebrow = if (isFa) "نقطه شروع" else "Starting Point",
        primaryHeadline = if (isFa) "قد، وزن و دور کمر" else "Height, weight & waist",
        subtitle = if (isFa) "برای محاسبه دقیق‌تر BMI و هدف کالری." else "Used locally for BMI & calorie targets."
    )

    FitPilotCard(containerColor = BackgroundSubtle, borderColor = Color.Transparent) {
        GordolTickRulerSlider(heightCm, 140..215, if (isFa) "سانتی‌متر" else "cm", isFa, onHeight)
    }
    FitPilotCard(containerColor = BackgroundSubtle, borderColor = Color.Transparent) {
        GordolTickRulerSlider(weightKg, 40..160, if (isFa) "کیلو" else "kg", isFa, onWeight)
    }
    FitPilotCard(containerColor = BackgroundSubtle, borderColor = Color.Transparent) {
        GordolTickRulerSlider(waistCm, 55..140, if (isFa) "سانتی‌متر کمر" else "cm waist", isFa, onWaist)
    }
}

@Composable
private fun StepHabitsAndStartingPointBento(
    isFa: Boolean,
    mealsPerDay: String,
    nutritionHabit: String,
    sleepHabit: String,
    heightCm: Int,
    weightKg: Int,
    waistCm: Int,
    onMeals: (String) -> Unit,
    onNutrition: (String) -> Unit,
    onSleep: (String) -> Unit
) {
    val hMeters = (heightCm / 100f).coerceAtLeast(1.2f)
    val bmi = (weightKg / (hMeters * hMeters)).coerceIn(12f, 45f)
    val minHealthy = (18.5f * hMeters * hMeters).roundToInt()
    val maxHealthy = (24.9f * hMeters * hMeters).roundToInt()
    val ratio = waistCm.toFloat() / heightCm.toFloat().coerceAtLeast(1f)

    GordolEditorialHeading(
        eyebrow = if (isFa) "نقطه شروع تو" else "Your Snapshot",
        primaryHeadline = if (isFa) "اینجایی که هستی." else "Where you're starting.",
        subtitle = if (isFa) "تخمین، نه تشخیص پزشکی." else "Estimate, not a medical diagnosis."
    )

    // Gordol Bento: Vibrant Blue BMI Card + White Height Card
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = PrimaryBlue,
            modifier = Modifier.weight(1.2f).height(124.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("BMI", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                Column {
                    Text(
                        text = toLocaleDigits("%.1f".format(bmi), isFa),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = when {
                            bmi < 18.5f -> if (isFa) "کمبود وزن" else "Underweight"
                            bmi < 25f -> if (isFa) "محدوده سالم" else "Healthy Range"
                            bmi < 30f -> if (isFa) "کمی بالاتر" else "Above Target"
                            else -> if (isFa) "نیاز به برنامه" else "Focus Area"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BackgroundSubtle,
            modifier = Modifier.weight(0.8f).height(124.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isFa) "قد / کمر" else "Height", style = MaterialTheme.typography.labelMedium, color = MutedNavyText)
                Column {
                    Text(
                        text = toLocaleDigits(heightCm, isFa),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText
                    )
                    Text(
                        text = if (isFa) "WHtR: ${toLocaleDigits("%.2f".format(ratio), true)}" else "WHtR: %.2f".format(ratio),
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue
                    )
                }
            }
        }
    }

    // Healthy weight range marker card
    FitPilotCard(containerColor = BackgroundSubtle, borderColor = Color.Transparent) {
        Text(
            text = if (isFa) "محدوده وزن سالم قد تو: ${toLocaleDigits(minHealthy, true)} تا ${toLocaleDigits(maxHealthy, true)} کیلو" else "Healthy range: $minHealthy–$maxHealthy kg",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = DarkNavyText
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(DividerSoft)
        ) {
            val markerFraction = ((weightKg - 45f) / 75f).coerceIn(0.08f, 0.92f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .fillMaxHeight()
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(999.dp))
                    .background(GreenSuccess)
            )
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .offset(x = maxWidth * markerFraction - 6.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(InkDarkPill)
                )
            }
        }
        Text(
            text = if (isFa) "تو، ${toLocaleDigits(weightKg, true)} کیلو" else "You, $weightKg kg",
            style = MaterialTheme.typography.labelMedium,
            color = DarkNavyText,
            fontWeight = FontWeight.Bold
        )
    }

    Text(if (isFa) "تعداد وعده‌های روزانه" else "Meals per day", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "1_2" to (if (isFa) "۱ تا ۲" else "1–2"),
            "3" to (if (isFa) "۳" else "3"),
            "4_5" to (if (isFa) "۴ تا ۵" else "4–5"),
            "IRR" to (if (isFa) "نامنظم" else "Irregular")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, mealsPerDay == id, { onMeals(id) }, Modifier.weight(1f))
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "SHORT" to (if (isFa) "خواب < ۶" else "<6h Sleep"),
            "BALANCED" to (if (isFa) "خواب ۶-۸" else "6–8h"),
            "GOOD" to (if (isFa) "خواب ۸+" else "8h+")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, sleepHabit == id, { onSleep(id) }, Modifier.weight(1f))
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "BALANCED" to (if (isFa) "متعادل" else "Balanced"),
            "HIGH_PROTEIN" to (if (isFa) "پرپروتئین" else "High Protein"),
            "IRREGULAR" to (if (isFa) "نیاز به نظم" else "Need Plan")
        ).forEach { (id, lbl) ->
            GordolPillChipOption(lbl, nutritionHabit == id, { onNutrition(id) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepPlanReadyAndReminders(
    isFa: Boolean,
    name: String,
    goal: String,
    daysPerWeek: Int,
    availableMinutes: Int,
    weightKg: Int,
    heightCm: Int,
    selectedTargetMuscles: String
) {
    val calGoal = when (goal) {
        "FAT_LOSS" -> (weightKg * 26).coerceIn(1450, 2600)
        "MUSCLE_TONE" -> (weightKg * 32).coerceIn(1800, 3200)
        else -> (weightKg * 29).coerceIn(1600, 2900)
    }
    val proteinG = (weightKg * 1.6f).roundToInt().coerceIn(60, 190)

    GordolEditorialHeading(
        eyebrow = if (isFa) "برنامه اختصاصی آماده است" else "Your Plan Is Ready",
        primaryHeadline = if (isFa) "$name، همه‌چی حاضره." else "$name, you're all set.",
        subtitle = if (isFa) "ساخته‌شده با توجه به هدف، زمان و ایمنی بدن تو." else "Tailored to your goal, schedule, and joint safety."
    )

    // Bento Hero: Blue daily calories card + 2 white tiles
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = PrimaryBlue,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (isFa) "هدف کالری روزانه" else "Daily Calorie Target", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.86f))
                Text(
                    text = "${toLocaleDigits(calGoal, isFa)} kcal",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            FitoAnimatedAvatar(size = 66.dp, mood = FitoMood.CHEERING, animateJumpWave = true)
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(22.dp), color = BackgroundSubtle, modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (isFa) "جلسه هفتگی" else "Sessions / wk", style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                Text(
                    text = "${toLocaleDigits(daysPerWeek, isFa)} × ${toLocaleDigits(availableMinutes, isFa)}'",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkNavyText
                )
            }
        }
        Surface(shape = RoundedCornerShape(22.dp), color = BackgroundSubtle, modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (isFa) "هدف پروتئین" else "Protein Target", style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                Text(
                    text = "${toLocaleDigits(proteinG, isFa)}g",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
            }
        }
    }

    FitPilotCard(containerColor = SurfaceWhite, borderColor = BorderBlueTint) {
        Text(if (isFa) "چرا این برنامه برای تو ساخته شده:" else "Why this fits you:", fontWeight = FontWeight.Bold, color = DarkNavyText)
        listOf(
            if (isFa) "فیلتر ایمنی مفاصل و حافظه هوشمند فیتو فعاله." else "Joint safety filter & Fito memory enabled.",
            if (isFa) "بدون نیاز به وسیله، قابل اجرا در خانه (${toLocaleDigits(heightCm, true)} cm / ${toLocaleDigits(weightKg, true)} kg)." else "No equipment needed, built for home.",
            if (isFa) "تمرکز ویژه روی: ${selectedTargetMuscles.replace(",", " • ")}" else "Targeted areas: ${selectedTargetMuscles.replace(",", " • ")}"
        ).forEach { reason ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                Text(reason, style = MaterialTheme.typography.bodySmall, color = DarkNavyText)
            }
        }
    }

    // Floating Reminders Preview Card
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = PastelIce,
        border = BorderStroke(1.dp, BorderBlueTint),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(PrimaryBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isFa) "فیتو • یادآور هوشمند" else "Fito • Gentle Reminder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = DarkNavyText)
                Text(if (isFa) "وقت یه تمرین ${toLocaleDigits(availableMinutes, true)} دقیقه‌ای کوتاهه!" else "Time for a quick $availableMinutes-min reset!", style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
            }
        }
    }
}
