package com.fitpilot.fitness

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitpilot.fitness.ai.configureAppCheck
import com.fitpilot.fitness.data.local.WorkoutPlanEntity
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.FitPilotViewModel
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.screens.*
import com.fitpilot.fitness.ui.theme.*

enum class MainSection {
    HOME,
    WORKOUT,
    CHALLENGES,
    NUTRITION,
    PROFILE
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val vm: FitPilotViewModel = viewModel()
            FitPilotAppRoot(vm = vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitPilotAppRoot(vm: FitPilotViewModel) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val activeLang by vm.activeLang.collectAsStateWithLifecycle()
    val scheduleApproved by vm.scheduleApproved.collectAsStateWithLifecycle()
    val stepReading by vm.stepReading.collectAsStateWithLifecycle()
    val chatHistory by vm.chatHistory.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val foodEstimateState by vm.foodEstimateState.collectAsStateWithLifecycle()
    val pendingConsent by vm.pendingConsent.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
    val memorySettings by vm.memorySettings.collectAsStateWithLifecycle()
    val fitoMemories by vm.fitoMemories.collectAsStateWithLifecycle()
    val allFitoMemories by vm.allFitoMemories.collectAsStateWithLifecycle()
    val fitoConversations by vm.fitoConversations.collectAsStateWithLifecycle()
    val fitoWorkoutMemories by vm.fitoWorkoutMemories.collectAsStateWithLifecycle()
    val lastMemorySavedNote by vm.lastMemorySavedNote.collectAsStateWithLifecycle()
    val activeGeneratedWorkout by vm.activeGeneratedWorkout.collectAsStateWithLifecycle()
    val workoutGenerationState by vm.workoutGenerationState.collectAsStateWithLifecycle()

    val strings = remember(activeLang) { Str(activeLang) }
    val isFa = strings.isFa
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            snackbarHostState.showSnackbar(statusMsg!!)
            vm.clearStatusMessage()
        }
    }

    FitPilotTheme(isRtl = activeLang.isRtl) {
        val profile = snapshot.profile
        if (profile == null) {
            OnboardingScreen(
                activeLang = activeLang,
                strings = strings,
                onLanguageChange = { vm.setOnboardingLanguage(it) },
                onComplete = { name, age, goal, exp, life, act, mins, meas, sfProfile, painIds, painSev, painNotes ->
                    vm.completeOnboarding(
                        name, age, goal, exp, life, act, mins, meas,
                        sfProfile, painIds, painSev, painNotes
                    )
                }
            )
            return@FitPilotTheme
        }

        var currentSection by rememberSaveable { mutableStateOf(MainSection.HOME) }
        var showFitoCoach by rememberSaveable { mutableStateOf(false) }
        var showQuickAdd by remember { mutableStateOf(false) }
        var workoutVenueIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Home, 1 = Gym/Full Body
        var planToRun by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
        var generatedWorkoutToRun by remember { mutableStateOf<PersonalizedWorkoutCardData?>(null) }

        if (showQuickAdd) {
            BackHandler { showQuickAdd = false }
        } else if (showFitoCoach) {
            BackHandler { showFitoCoach = false }
        } else if (currentSection != MainSection.HOME) {
            BackHandler { currentSection = MainSection.HOME }
        }

        val navItems = remember(strings) {
            listOf(
                NavTabSpec(MainSection.HOME, Icons.Filled.Home, Icons.Outlined.Home, strings.navHome),
                NavTabSpec(MainSection.WORKOUT, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, strings.navWorkout),
                NavTabSpec(MainSection.CHALLENGES, Icons.Filled.BarChart, Icons.Outlined.BarChart, if (isFa) "آمار" else "Stats"),
                NavTabSpec(MainSection.NUTRITION, Icons.Filled.Restaurant, Icons.Outlined.Restaurant, strings.navNutrition),
                NavTabSpec(MainSection.PROFILE, Icons.Filled.Person, Icons.Outlined.Person, strings.navProfile)
            )
        }

        val remainingCalories = (profile.dailyCalorieGoal - snapshot.todayCalories).coerceAtLeast(0)

        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(CanvasOffWhite)) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = CanvasOffWhite,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (showFitoCoach) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = SurfaceWhite,
                                titleContentColor = DarkNavyText
                            ),
                            navigationIcon = {
                                IconButton(onClick = { showFitoCoach = false }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FitoAnimatedAvatar(size = 32.dp, mood = FitoMood.COACHING, animateJumpWave = false)
                                    Column {
                                        Text(
                                            text = strings.fitoName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = DarkNavyText
                                        )
                                        Text(
                                            text = if (isFa) "مربی هوشمند اسمارت‌فیت" else "SmartFit AI Coach",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedNavyText
                                        )
                                    }
                                }
                            }
                        )
                    } else {
                        GordolTopBarRow(
                            isFa = isFa,
                            onOpenFito = { showFitoCoach = true },
                            onOpenSettings = { currentSection = MainSection.PROFILE }
                        ) {
                            when (currentSection) {
                                MainSection.HOME, MainSection.WORKOUT -> {
                                    GordolSegmentedToggle(
                                        firstLabel = if (isFa) "خانه" else "Home",
                                        secondLabel = if (isFa) "باشگاه" else "Gym",
                                        selectedIndex = workoutVenueIndex,
                                        onSelect = { workoutVenueIndex = it }
                                    )
                                }
                                MainSection.NUTRITION -> {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SurfaceWhite,
                                        shadowElevation = 2.dp,
                                        border = BorderStroke(1.dp, BorderBlueTint),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = if (isFa) "امروز" else "Today",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkNavyText
                                            )
                                        }
                                    }
                                }
                                MainSection.CHALLENGES -> {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SurfaceWhite,
                                        shadowElevation = 2.dp,
                                        border = BorderStroke(1.dp, BorderBlueTint),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.BarChart, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = if (isFa) "آمار این هفته" else "This Week",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkNavyText
                                            )
                                        }
                                    }
                                }
                                MainSection.PROFILE -> {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SurfaceWhite,
                                        shadowElevation = 2.dp,
                                        border = BorderStroke(1.dp, BorderBlueTint),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkNavyText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    if (!showFitoCoach && useNavigationRail) {
                        NavigationRail(
                            containerColor = SurfaceWhite,
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            navItems.forEach { item ->
                                val selected = currentSection == item.section
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentSection = item.section },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.activeIcon else item.inactiveIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = DarkNavyText,
                                        selectedTextColor = PrimaryBlue,
                                        indicatorColor = PrimaryBlueSoft,
                                        unselectedIconColor = MutedNavyText,
                                        unselectedTextColor = MutedNavyText
                                    ),
                                    modifier = Modifier.testTag("nav_${item.section.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (showFitoCoach) {
                            Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                                FitoCoachScreen(
                                    isOnline = vm.gemini.isOnline(),
                                    chatHistory = chatHistory,
                                    aiState = aiState,
                                    voiceSettings = snapshot.voiceSettings,
                                    voiceCoach = vm.voiceCoach,
                                    strings = strings,
                                    activeMemoryCount = fitoMemories.size,
                                    persistentMemoryEnabled = memorySettings.persistentMemoryEnabled,
                                    lastMemorySavedNote = lastMemorySavedNote,
                                    onStartNewChat = { vm.startNewFitoConversation() },
                                    onOpenMemorySettings = {
                                        showFitoCoach = false
                                        currentSection = MainSection.PROFILE
                                    },
                                    onAskFito = { prompt -> vm.requestGeminiConsent(prompt) },
                                    onUpdateVoiceSettings = { vm.updateVoiceSettings(it) },
                                    onGenerateWorkoutCard = {
                                        vm.generateFitoPersonalizedWorkout(isGymMode = workoutVenueIndex == 1)
                                        showFitoCoach = false
                                        currentSection = MainSection.HOME
                                    }
                                )
                            }
                        } else {
                            when (currentSection) {
                                MainSection.HOME -> HomeScreen(
                                    snapshot = snapshot,
                                    stepReading = stepReading,
                                    repo = vm.repo,
                                    strings = strings,
                                    isGymMode = workoutVenueIndex == 1,
                                    activeGeneratedWorkout = activeGeneratedWorkout,
                                    workoutGenerationState = workoutGenerationState,
                                    onGenerateFitoWorkout = {
                                        vm.generateFitoPersonalizedWorkout(isGymMode = workoutVenueIndex == 1)
                                    },
                                    onStartGeneratedWorkout = { gw ->
                                        generatedWorkoutToRun = gw
                                        currentSection = MainSection.WORKOUT
                                    },
                                    onStartWorkout = { plan ->
                                        generatedWorkoutToRun = null
                                        planToRun = plan
                                        currentSection = MainSection.WORKOUT
                                    },
                                    onQuickWater = { ml -> vm.logWater(ml) },
                                    onOpenNutrition = { currentSection = MainSection.NUTRITION },
                                    onOpenFitoCoach = { showFitoCoach = true },
                                    onOpenChallenges = { currentSection = MainSection.CHALLENGES },
                                    onOpenReports = { currentSection = MainSection.CHALLENGES },
                                    onOpenRoute = { currentSection = MainSection.WORKOUT },
                                    onStepPermissionGranted = { vm.startStepTrackingIfPermitted() }
                                )
                                MainSection.CHALLENGES -> ChallengesScreen(
                                    snapshot = snapshot,
                                    strings = strings,
                                    onOpenWorkouts = { currentSection = MainSection.WORKOUT }
                                )
                                MainSection.WORKOUT -> WorkoutsScreen(
                                    snapshot = snapshot,
                                    stepReading = stepReading,
                                    repo = vm.repo,
                                    strings = strings,
                                    scheduleApproved = scheduleApproved,
                                    initialPlanToRun = planToRun,
                                    onConsumeInitialPlan = { planToRun = null },
                                    initialGeneratedWorkoutToRun = generatedWorkoutToRun,
                                    onConsumeInitialGeneratedWorkout = { generatedWorkoutToRun = null },
                                    onGeneratedWorkoutProgress = { id, progress ->
                                        vm.recordGeneratedWorkoutProgress(id, progress)
                                    },
                                    onCompleteGeneratedWorkout = { gw, sec, json, fat, exProg, discomforts ->
                                        vm.completeGeneratedWorkout(gw, sec, json, fat, exProg, discomforts)
                                    },
                                    onSavePlan = { id, tFa, tEn, cat, diff, mins, exIds ->
                                        vm.saveCustomPlan(id, tFa, tEn, cat, diff, mins, exIds)
                                    },
                                    onDuplicatePlan = { vm.duplicatePlan(it) },
                                    onDeletePlan = { vm.deletePlan(it) },
                                    onSaveSchedule = { vm.saveApprovedWeeklySchedule(it) },
                                    onCompleteWorkout = { pid, tFa, tEn, cat, sec, json, fat, res ->
                                        vm.completeWorkout(pid, tFa, tEn, cat, sec, json, fat, res)
                                    },
                                    onLogCardio = { name, min, cal -> vm.logCardioSession(name, min, cal) },
                                    onAskFito = { prompt ->
                                        showFitoCoach = true
                                        vm.requestGeminiConsent(prompt)
                                    }
                                )
                                MainSection.NUTRITION -> NutritionScreen(
                                    snapshot = snapshot,
                                    foodEstimateState = foodEstimateState,
                                    strings = strings,
                                    onLogWater = { vm.logWater(it) },
                                    onLogMeal = { type, name, cal, p, c, f, uri, est ->
                                        vm.logMeal(type, name, cal, p, c, f, uri, est)
                                    },
                                    onDeleteMeal = { vm.deleteMeal(it) },
                                    onAnalyzeFoodPhoto = { bmp, uri -> vm.requestFoodPhotoConsent(bmp, uri) },
                                    onClearFoodEstimate = { vm.clearFoodEstimate() },
                                    onAskFitoMeals = { prompt ->
                                        showFitoCoach = true
                                        vm.requestGeminiConsent(prompt)
                                    }
                                )
                                MainSection.PROFILE -> ProfileScreen(
                                    snapshot = snapshot,
                                    activeLang = activeLang,
                                    strings = strings,
                                    onSwitchLanguage = { vm.switchLanguage(it) },
                                    onSaveProfile = { name, goal, exp, life, mins, kcal, water, steps, meas ->
                                        vm.updateProfile(name, goal, exp, life, mins, kcal, water, steps, meas)
                                    },
                                    onSaveInjury = { id, z, s, sev, onset, dur, ctx, notes, cleared ->
                                        vm.saveInjury(id, z, s, sev, onset, dur, ctx, notes, cleared)
                                    },
                                    onDeleteInjury = { vm.deleteInjury(it) },
                                    onUpdateNotifications = { vm.updateNotificationSettings(it) },
                                    onSendTestReminder = { vm.sendTestReminderIfAllowed() },
                                    onExportPlainJson = { vm.exportPlainJson() },
                                    onExportEncrypted = { pwd -> vm.exportEncryptedBackup(pwd) },
                                    onRestoreEncrypted = { pay, pwd -> vm.restoreEncryptedBackup(pay, pwd) },
                                    onDeleteAllData = { vm.deleteAllData() },
                                    memorySettings = memorySettings,
                                    activeMemories = fitoMemories,
                                    allMemories = allFitoMemories,
                                    conversations = fitoConversations,
                                    workoutMemories = fitoWorkoutMemories,
                                    onUpdateMemorySettings = { vm.updateMemorySettings(it) },
                                    onAddMemory = { cat, key, title, value, sensitive ->
                                        vm.addOrUpdateManualMemory(cat, key, title, value, sensitive)
                                    },
                                    onEditMemory = { id, title, value -> vm.editMemory(id, title, value) },
                                    onDeleteMemory = { vm.deleteMemory(it) },
                                    onClearConversationMemory = { vm.clearConversationMemory() },
                                    onClearAllMemories = { vm.clearAllFitoMemories() }
                                )
                            }

                            // Floating Bottom Pill Navigation Dock + Dark '+' Quick-Add FAB
                            if (!useNavigationRail) {
                                GordolFloatingPillNav(
                                    items = navItems.map { spec ->
                                        GordolNavItemSpec(
                                            tag = "nav_${spec.section.name.lowercase()}",
                                            activeIcon = spec.activeIcon,
                                            inactiveIcon = spec.inactiveIcon,
                                            label = spec.label,
                                            selected = currentSection == spec.section,
                                            onClick = { currentSection = spec.section }
                                        )
                                    },
                                    onQuickAddClick = { showQuickAdd = !showQuickAdd },
                                    isFa = isFa,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }

            if (showQuickAdd && !showFitoCoach) {
                GordolQuickAddSheet(
                    remainingCalories = remainingCalories,
                    isFa = isFa,
                    onDismiss = { showQuickAdd = false },
                    onWorkoutClick = { currentSection = MainSection.WORKOUT },
                    onLogMealPhotoClick = { currentSection = MainSection.NUTRITION },
                    onDescribeMealClick = {
                        showFitoCoach = true
                        vm.requestGeminiConsent(
                            if (isFa) "می‌خواهم وعده غذایی‌ام را توضیح بدهم تا کالری و درشت‌مغذی‌ها را تخمین بزنی."
                            else "I want to describe my meal so you can estimate calories and macros."
                        )
                    },
                    onSearchMealClick = { currentSection = MainSection.NUTRITION }
                )
            }
        }

        // Explicit Per-Request Gemini Data Consent Dialog
        if (pendingConsent != null) {
            AiConsentDialog(
                pending = pendingConsent!!,
                snapshot = snapshot,
                gemini = vm.gemini,
                strings = strings,
                onDismiss = { vm.dismissConsent() },
                onApprove = { selections -> vm.approveAndSendConsent(selections) }
            )
        }
    }
}

private data class NavTabSpec(
    val section: MainSection,
    val activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String
)
