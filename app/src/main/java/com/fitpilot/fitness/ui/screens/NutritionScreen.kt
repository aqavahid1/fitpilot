package com.fitpilot.fitness.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.fitpilot.fitness.data.local.MealLogEntity
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.FoodEstimateUiState
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NutritionScreen(
    snapshot: FitPilotSnapshot,
    foodEstimateState: FoodEstimateUiState,
    strings: Str,
    onLogWater: (Int) -> Unit,
    onLogMeal: (String, String, Int, Int, Int, Int, String?, Boolean) -> Unit,
    onDeleteMeal: (Long) -> Unit,
    onAnalyzeFoodPhoto: (Bitmap, String?) -> Unit,
    onClearFoodEstimate: () -> Unit,
    onAskFitoMeals: (String) -> Unit
) {
    val isFa = strings.isFa
    val context = LocalContext.current
    val profile = snapshot.profile

    var mealName by rememberSaveable { mutableStateOf("") }
    var mealType by rememberSaveable { mutableStateOf("LUNCH") }
    var caloriesText by rememberSaveable { mutableStateOf("") }
    var proteinText by rememberSaveable { mutableStateOf("") }
    var carbsText by rememberSaveable { mutableStateOf("") }
    var fatText by rememberSaveable { mutableStateOf("") }
    var pendingPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var isEstimateFlag by rememberSaveable { mutableStateOf(false) }
    var estimateNote by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraOutputUri by remember { mutableStateOf<Uri?>(null) }

    // Interactive local fasting timer
    var fastingRunning by rememberSaveable { mutableStateOf(false) }
    var fastingSeconds by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(fastingRunning) {
        while (fastingRunning) {
            delay(1000L)
            fastingSeconds += 1
        }
    }

    fun decodeAndPersistLowMemBitmap(uri: Uri): Pair<Bitmap, String?>? {
        return try {
            val maxDim = 1024
            val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val scale = maxOf(w, h).toFloat() / maxDim.toFloat()
                    if (scale > 1f) {
                        decoder.setTargetSize((w / scale).toInt().coerceAtLeast(1), (h / scale).toInt().coerceAtLeast(1))
                    }
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                var sampleSize = 1
                val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxSide / sampleSize > maxDim * 2) sampleSize *= 2
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize; inPreferredConfig = Bitmap.Config.RGB_565 }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            } ?: return null

            val persistedPath = try {
                val dir = File(context.filesDir, "meal_photos").apply { mkdirs() }
                val dest = File(dir, "meal_${System.currentTimeMillis()}.jpg")
                FileOutputStream(dest).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out) }
                Uri.fromFile(dest).toString()
            } catch (_: Exception) { uri.toString() }
            bmp to persistedPath
        } catch (_: OutOfMemoryError) { null } catch (_: Exception) { null }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let { decodeAndPersistLowMemBitmap(it)?.let { (b, p) -> onAnalyzeFoodPhoto(b, p) } } }
    )

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { ok ->
            val u = cameraOutputUri
            if (ok && u != null) decodeAndPersistLowMemBitmap(u)?.let { (b, p) -> onAnalyzeFoodPhoto(b, p) }
        }
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val dir = File(context.cacheDir, "food_photos").apply { mkdirs() }
                val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(context, "com.fitpilot.fitness.fileprovider", file)
                cameraOutputUri = uri
                takePictureLauncher.launch(uri)
            }
        }
    )

    LaunchedEffect(foodEstimateState) {
        if (foodEstimateState is FoodEstimateUiState.Ready) {
            val est = foodEstimateState.estimate
            mealName = est.foodName
            caloriesText = est.calories.toString()
            proteinText = est.proteinG.toString()
            carbsText = est.carbsG.toString()
            fatText = est.fatG.toString()
            pendingPhotoUri = foodEstimateState.photoUri
            isEstimateFlag = true
            estimateNote = est.disclaimer
        }
    }

    val todayMeals = snapshot.mealLogs.filter { it.epochDay == snapshot.todayEpochDay }
    val waterGoal = (profile?.dailyWaterGoalMl ?: 2200).coerceAtLeast(1)
    val calGoal = (profile?.dailyCalorieGoal ?: 2000).coerceAtLeast(1)
    val burnedCalories = snapshot.workoutLogs.filter { it.epochDay == snapshot.todayEpochDay }.sumOf { it.estimatedCalories } + snapshot.todayActivity.cardioCalories
    val remaining = (calGoal - snapshot.todayCalories + burnedCalories).coerceAtLeast(0)
    val proteinTarget = ((profile?.let { (snapshot.measurements.weightKg ?: 70f) * 1.6f } ?: 110f).toInt()).coerceIn(60, 200)
    val carbsTarget = ((calGoal * 0.45f) / 4f).toInt().coerceAtLeast(120)
    val fatTarget = ((calGoal * 0.25f) / 9f).toInt().coerceAtLeast(40)

    ResponsiveContentContainer(modifier = Modifier.background(CanvasOffWhite)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. GORDOL HERO BENTO: Remaining kcal Card + Stacked Eaten & Burned Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderBlueTint),
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1.35f).fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = if (isFa) "کالری مانده" else "Remaining",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MutedNavyText
                                )
                                FitoAnimatedAvatar(size = 40.dp, mood = FitoMood.HAPPY_WAVE, animateJumpWave = false)
                            }
                            Column {
                                Text(
                                    text = toLocaleDigits(remaining, isFa),
                                    fontSize = 36.sp,
                                    lineHeight = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                                Text(
                                    text = if (isFa) "هدف: ${toLocaleDigits(calGoal, true)} kcal" else "Goal: $calGoal kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryBlue
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFa) "خورده‌شده" else "Eaten", style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                                Text(
                                    text = toLocaleDigits(snapshot.todayCalories, isFa),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFa) "سوزانده‌شده" else "Burned", style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                                Text(
                                    text = toLocaleDigits(burnedCalories, isFa),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OrangeWarning
                                )
                            }
                        }
                    }
                }
            }

            // 2. Horizontal 3-Macro Mini Ring Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MacroMiniRingTile(
                        label = if (isFa) "کربوهیدرات" else "Carbs",
                        current = snapshot.todayCarbsG,
                        target = carbsTarget,
                        color = SecondaryPurple,
                        isFa = isFa,
                        modifier = Modifier.weight(1f)
                    )
                    MacroMiniRingTile(
                        label = if (isFa) "پروتئین" else "Protein",
                        current = snapshot.todayProteinG,
                        target = proteinTarget,
                        color = PrimaryBlue,
                        isFa = isFa,
                        modifier = Modifier.weight(1f)
                    )
                    MacroMiniRingTile(
                        label = if (isFa) "چربی" else "Fat",
                        current = snapshot.todayFatG,
                        target = fatTarget,
                        color = OrangeWarning,
                        isFa = isFa,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. 2x2 Gordol Metric Tile Grid (Water w/ add_water_250 | Activity | Weight | Fasting Timer)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Water tile with REQUIRED testTag("add_water_250")
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (isFa) "آب" else "Water", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                    Surface(
                                        onClick = { onLogWater(250) },
                                        shape = CircleShape,
                                        color = PrimaryBlueSoft,
                                        modifier = Modifier.minimumInteractiveComponentSize().size(48.dp).testTag("add_water_250")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "+250ml", tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = "${toLocaleDigits(snapshot.todayWaterMl, isFa)} / ${toLocaleDigits(waterGoal, isFa)} ml",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TealAccent
                                )
                                LinearProgressIndicator(
                                    progress = { (snapshot.todayWaterMl.toFloat() / waterGoal).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                                    color = TealAccent,
                                    trackColor = TealAccentSoft
                                )
                            }
                        }

                        // Activity tile
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (isFa) "فعالیت" else "Activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(OrangeWarningSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.DirectionsWalk, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "${toLocaleDigits(snapshot.todayActivity.steps, isFa)} ${if (isFa) "گام" else "steps"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                                LinearProgressIndicator(
                                    progress = { (snapshot.todayActivity.steps.toFloat() / (profile?.dailyStepGoal ?: 7000)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                                    color = OrangeWarning,
                                    trackColor = OrangeWarningSoft
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Weight mini card
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isFa) "وزن فعلی" else "Weight", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                Text(
                                    text = snapshot.measurements.weightKg?.let { "${toLocaleDigits("%.1f".format(it), isFa)} kg" }
                                        ?: (if (isFa) "ثبت نشده" else "Not set"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(10) { i ->
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(if (i % 3 == 0) 12.dp else 7.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(if (i == 5) PrimaryBlue else DividerSoft)
                                        )
                                    }
                                }
                            }
                        }

                        // Working Fasting Timer card
                        Surface(
                            onClick = { fastingRunning = !fastingRunning },
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, if (fastingRunning) GreenSuccess else BorderBlueTint),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (isFa) "فستینگ" else "Fasting", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                    Icon(
                                        imageVector = if (fastingRunning) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                        contentDescription = null,
                                        tint = if (fastingRunning) GreenSuccess else PrimaryBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = "%02d:%02d:%02d".format(fastingSeconds / 3600, (fastingSeconds % 3600) / 60, fastingSeconds % 60),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fastingRunning) GreenSuccess else DarkNavyText
                                )
                                Text(
                                    text = if (fastingRunning) (if (isFa) "در حال شمارش" else "Running") else (if (isFa) "برای شروع بزن" else "Tap to start"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedNavyText
                                )
                            }
                        }
                    }
                }
            }

            // 4. Smart Photo / Camera / Fito Suggestion Actions + Meal Form
            item {
                FitPilotCard {
                    FitPilotSectionHeader(
                        title = if (isFa) "ثبت وعده غذایی" else "Log a Meal",
                        icon = Icons.Default.RestaurantMenu,
                        tint = PrimaryBlue
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("food_photo_picker_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "عکس غذا" else "Photo")
                        }
                        OutlinedButton(
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "دوربین" else "Camera")
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            onAskFitoMeals(
                                if (isFa) "با توجه به اهدافم یک وعده غذایی سالم و متعادل پیشنهاد بده."
                                else "Suggest a balanced meal aligned with my daily goal."
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFa) "پیشنهاد وعده از فیتو" else "Fito Meal Suggestion")
                    }

                    when (foodEstimateState) {
                        is FoodEstimateUiState.Loading -> FitPilotLoadingCard(if (isFa) "در حال برآورد غذا..." else "Estimating meal...")
                        is FoodEstimateUiState.Error -> FitPilotStatusBanner(BannerTone.ERROR, foodEstimateState.message)
                        else -> Unit
                    }

                    if (estimateNote != null) {
                        FitPilotStatusBanner(BannerTone.WARNING, "${if (isFa) "برآورد تقریبی:" else "Estimate:"} $estimateNote")
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "BREAKFAST" to (if (isFa) "صبحانه" else "Breakfast"),
                            "LUNCH" to (if (isFa) "ناهار" else "Lunch"),
                            "DINNER" to (if (isFa) "شام" else "Dinner"),
                            "SNACK" to (if (isFa) "میان‌وعده" else "Snack")
                        ).forEach { (id, lbl) ->
                            GordolPillChipOption(lbl, mealType == id, { mealType = id })
                        }
                    }

                    OutlinedTextField(
                        value = mealName,
                        onValueChange = { mealName = it },
                        label = { Text(if (isFa) "نام غذا" else "Meal Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("meal_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(caloriesText, { caloriesText = it.filter(Char::isDigit).take(5) }, label = { Text(if (isFa) "کالری" else "kcal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f).testTag("meal_cal_input"))
                        OutlinedTextField(proteinText, { proteinText = it.filter(Char::isDigit).take(4) }, label = { Text("P") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(carbsText, { carbsText = it.filter(Char::isDigit).take(4) }, label = { Text("C") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(fatText, { fatText = it.filter(Char::isDigit).take(4) }, label = { Text("F") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }

                    GordolDarkPillButton(
                        text = if (isFa) "ثبت وعده غذایی" else "Save Meal",
                        icon = Icons.Default.AddCircleOutline,
                        onClick = {
                            if (mealName.isNotBlank()) {
                                onLogMeal(
                                    mealType, mealName,
                                    caloriesText.toIntOrNull() ?: 0,
                                    proteinText.toIntOrNull() ?: 0,
                                    carbsText.toIntOrNull() ?: 0,
                                    fatText.toIntOrNull() ?: 0,
                                    pendingPhotoUri, isEstimateFlag
                                )
                                mealName = ""; caloriesText = ""; proteinText = ""; carbsText = ""; fatText = ""
                                pendingPhotoUri = null; isEstimateFlag = false; estimateNote = null
                                onClearFoodEstimate()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_meal_button")
                    )
                }
            }

            // 5. Today's Meals List
            if (todayMeals.isEmpty()) {
                item {
                    FitPilotEmptyState(
                        icon = Icons.Default.RestaurantMenu,
                        title = if (isFa) "امروز هنوز وعده‌ای ثبت نشده" else "No Meals Logged Today",
                        message = if (isFa) "وعده‌هایت را دستی یا با عکس ثبت کن." else "Add a meal above or scan a photo."
                    )
                }
            } else {
                items(todayMeals, key = { it.id }) { meal ->
                    MealRowCard(meal = meal, isFa = isFa, onDelete = { onDeleteMeal(meal.id) })
                }
            }
        }
    }
}

@Composable
private fun MacroMiniRingTile(
    label: String,
    current: Int,
    target: Int,
    color: Color,
    isFa: Boolean,
    modifier: Modifier = Modifier
) {
    val ratio = (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderBlueTint),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GordolMiniProgressRing(progress = ratio, ringColor = color, sizeDp = 50.dp, strokeWidthDp = 5.dp) {
                Text(
                    text = toLocaleDigits(current, isFa),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkNavyText
                )
            }
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
            Text(
                text = "/ ${toLocaleDigits(target, isFa)}g",
                style = MaterialTheme.typography.labelSmall,
                color = MutedNavyText
            )
        }
    }
}

@Composable
private fun MealRowCard(meal: MealLogEntity, isFa: Boolean, onDelete: () -> Unit) {
    FitPilotCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!meal.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = meal.photoUri,
                    contentDescription = meal.name,
                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(GreenSuccessSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Restaurant, contentDescription = null, tint = GreenSuccess, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(meal.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                Text(
                    text = "${toLocaleDigits(meal.calories, isFa)} kcal • P:${meal.proteinG}g C:${meal.carbsG}g F:${meal.fatG}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete meal", tint = RedDanger)
            }
        }
    }
}
