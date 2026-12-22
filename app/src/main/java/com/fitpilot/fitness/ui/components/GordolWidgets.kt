package com.fitpilot.fitness.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.ui.theme.*
import kotlin.math.roundToInt

fun toLocaleDigits(input: Any, isFa: Boolean): String {
    val raw = input.toString()
    if (!isFa) return raw
    val faDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val sb = StringBuilder(raw.length)
    for (ch in raw) {
        if (ch in '0'..'9') sb.append(faDigits[ch - '0']) else sb.append(ch)
    }
    return sb.toString()
}

data class GordolNavItemSpec(
    val tag: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * Floating frosted bottom pill navigation dock + separate dark circular '+' Quick-Add FAB.
 */
@Composable
fun GordolFloatingPillNav(
    items: List<GordolNavItemSpec>,
    onQuickAddClick: () -> Unit,
    isFa: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = PillDockBg.copy(alpha = 0.96f),
            shape = RoundedCornerShape(36.dp),
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
            modifier = Modifier
                .weight(1f)
                .height(62.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val bg by animateColorAsState(
                        targetValue = if (item.selected) SurfaceWhite else Color.Transparent,
                        animationSpec = tween(220),
                        label = "nav_pill_bg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 5.dp, horizontal = 2.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .then(
                                if (item.selected) {
                                    Modifier.border(1.5.dp, DarkNavyText, CircleShape)
                                } else Modifier
                            )
                            .clickable(onClick = item.onClick)
                            .testTag(item.tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (item.selected) item.activeIcon else item.inactiveIcon,
                                contentDescription = item.label,
                                tint = if (item.selected) DarkNavyText else MutedNavyText,
                                modifier = Modifier.size(21.dp)
                            )
                            if (item.selected) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryBlue)
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            onClick = onQuickAddClick,
            shape = CircleShape,
            color = InkDarkPill,
            shadowElevation = 12.dp,
            modifier = Modifier
                .size(60.dp)
                .testTag("fab_quick_add")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (isFa) "افزودن سریع" else "Quick Add",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Dark floating 4-row Quick-Add menu triggered by the circular '+' button.
 */
@Composable
fun GordolQuickAddSheet(
    remainingCalories: Int,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onWorkoutClick: () -> Unit,
    onLogMealPhotoClick: () -> Unit,
    onDescribeMealClick: () -> Unit,
    onSearchMealClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onDismiss)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 88.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = DarkSurfaceSheet,
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, DarkSurfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickAddRow(
                    icon = Icons.Default.FitnessCenter,
                    iconBg = PrimaryBlue,
                    title = if (isFa) "تمرین" else "Workout",
                    subtitle = if (isFa) "${toLocaleDigits(remainingCalories, true)} کالری باقی‌مانده" else "$remainingCalories kcal remaining",
                    onClick = { onDismiss(); onWorkoutClick() },
                    tag = "quick_add_workout"
                )
                HorizontalDivider(color = DarkSurfaceBorder.copy(alpha = 0.7f))
                QuickAddRow(
                    icon = Icons.Default.PhotoCamera,
                    iconBg = SecondaryPurple,
                    title = if (isFa) "ثبت با عکس" else "Log Meal Photo",
                    subtitle = if (isFa) "برآورد هوشمند غذا با رضایت شما" else "Smart photo estimate with consent",
                    onClick = { onDismiss(); onLogMealPhotoClick() },
                    tag = "quick_add_photo"
                )
                HorizontalDivider(color = DarkSurfaceBorder.copy(alpha = 0.7f))
                QuickAddRow(
                    icon = Icons.Default.EditNote,
                    iconBg = TealAccent,
                    title = if (isFa) "توضیح غذا" else "Describe Meal",
                    subtitle = if (isFa) "با کمک مربی هوشمند فیتو" else "Ask Fito AI Coach to estimate",
                    onClick = { onDismiss(); onDescribeMealClick() },
                    tag = "quick_add_describe"
                )
                HorizontalDivider(color = DarkSurfaceBorder.copy(alpha = 0.7f))
                QuickAddRow(
                    icon = Icons.Default.RestaurantMenu,
                    iconBg = GreenSuccess,
                    title = if (isFa) "جست‌وجوی غذا" else "Add / Search Meal",
                    subtitle = if (isFa) "ثبت دستی دقیق وعده غذایی" else "Log exact calories and macros",
                    onClick = { onDismiss(); onSearchMealClick() },
                    tag = "quick_add_search"
                )
            }
        }
    }
}

@Composable
private fun QuickAddRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(iconBg.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconBg,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PlayerTextMuted
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = PlayerTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Floating Pill Top Header matching Gordol chrome:
 * Left/start slot (segmented toggle, date pill, or title pill) + Coach pill + circular Settings gear.
 */
@Composable
fun GordolTopBarRow(
    isFa: Boolean,
    onOpenFito: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    startContent: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = startContent
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onOpenFito,
                shape = RoundedCornerShape(999.dp),
                color = SurfaceWhite,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, BorderBlueTint),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("topbar_fito_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FitoAnimatedAvatar(
                        size = 24.dp,
                        mood = FitoMood.HAPPY_WAVE,
                        animateJumpWave = false
                    )
                    Text(
                        text = if (isFa) "چت با مربی" else "Fito Coach",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = onOpenSettings,
                shape = CircleShape,
                color = SurfaceWhite,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, BorderBlueTint),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = if (isFa) "تنظیمات" else "Settings",
                        tint = DarkNavyText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GordolSegmentedToggle(
    firstLabel: String,
    secondLabel: String,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = PillDockBg,
        border = BorderStroke(1.dp, BorderBlueTint),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(firstLabel, secondLabel).forEachIndexed { idx, label ->
                val active = selectedIndex == idx
                Surface(
                    onClick = { onSelect(idx) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) SurfaceWhite else Color.Transparent,
                    shadowElevation = if (active) 2.dp else 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) DarkNavyText else MutedNavyText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GordolBluePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            disabledContainerColor = PrimaryBlueDisabled,
            disabledContentColor = Color.White.copy(alpha = 0.9f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
        modifier = modifier.height(54.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun GordolDarkPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = InkDarkPill,
            contentColor = Color.White,
            disabledContainerColor = MutedNavyText.copy(alpha = 0.4f),
            disabledContentColor = Color.White
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
        modifier = modifier.height(54.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Interactive horizontal tick-mark ruler slider matching Gordol onboarding age/minutes/height/weight/waist step.
 */
@Composable
fun GordolTickRulerSlider(
    value: Int,
    range: IntRange,
    unitLabel: String,
    isFa: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = toLocaleDigits(value, isFa),
                fontSize = 54.sp,
                lineHeight = 58.sp,
                fontWeight = FontWeight.Bold,
                color = DarkNavyText
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MutedNavyText,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundSubtle)
                .pointerInput(range, value) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                            val stepPx = 22f
                            if (dragAccumulator >= stepPx) {
                                val steps = (dragAccumulator / stepPx).toInt()
                                dragAccumulator -= steps * stepPx
                                onValueChange((value - steps).coerceIn(range))
                            } else if (dragAccumulator <= -stepPx) {
                                val steps = (-dragAccumulator / stepPx).toInt()
                                dragAccumulator += steps * stepPx
                                onValueChange((value + steps).coerceIn(range))
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                val cx = size.width / 2f
                val spacing = 22f
                val ticksEachSide = ((size.width / 2f) / spacing).toInt() + 1
                for (offset in -ticksEachSide..ticksEachSide) {
                    val v = value + offset
                    if (v !in range) continue
                    val x = cx + offset * spacing
                    val isMajor = v % 5 == 0
                    val tickH = if (offset == 0) size.height * 0.62f else if (isMajor) size.height * 0.42f else size.height * 0.24f
                    val color = when {
                        offset == 0 -> PrimaryBlue
                        isMajor -> DarkNavyText.copy(alpha = 0.5f)
                        else -> MutedNavyText.copy(alpha = 0.35f)
                    }
                    drawLine(
                        color = color,
                        start = Offset(x, size.height - 10f - tickH),
                        end = Offset(x, size.height - 10f),
                        strokeWidth = if (offset == 0) 6f else if (isMajor) 3.5f else 2f,
                        cap = StrokeCap.Round
                    )
                }
            }
            // Center indicator needle badge
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(PrimaryBlue)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(toLocaleDigits(range.first, isFa), style = MaterialTheme.typography.labelSmall, color = SoftGrayText)
            Text(
                if (isFa) "برای تغییر بکشید یا دکمه‌ها را بزنید" else "Drag ruler or use − / +",
                style = MaterialTheme.typography.labelSmall,
                color = MutedNavyText
            )
            Text(toLocaleDigits(range.last, isFa), style = MaterialTheme.typography.labelSmall, color = SoftGrayText)
        }
    }
}

/**
 * Semi-circular arc score gauge for the Statistics screen.
 */
@Composable
fun GordolSemiArcGauge(
    progress: Float,
    valueText: String,
    subtitleText: String,
    accentColor: Color = PrimaryBlue,
    trackColor: Color = DividerSoft,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "semi_arc_gauge"
    )
    Box(
        modifier = modifier
            .width(220.dp)
            .height(132.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val stroke = 26f
            val arcW = size.width
            val arcH = size.height * 1.78f
            val topLeft = Offset(0f, 0f)
            val arcSize = Size(arcW, arcH)
            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.01f) {
                drawArc(
                    brush = Brush.horizontalGradient(listOf(accentColor, PrimaryBlueLight)),
                    startAngle = 180f,
                    sweepAngle = animated * 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Text(
                text = valueText,
                fontSize = 38.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                color = DarkNavyText
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = MutedNavyText
            )
        }
    }
}

/**
 * 3-bar emerald intensity meter matching Gordol daily workout exercise rows.
 */
@Composable
fun GordolSignalIntensityBars(
    level: Int, // 1..3
    activeColor: Color = GreenSuccess,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(8.dp, 12.dp, 16.dp).forEachIndexed { idx, h ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(h)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (idx < level.coerceIn(1, 3)) activeColor else DividerSoft)
            )
        }
    }
}

/**
 * Compact circular ring used on Home weekly goal card, Nutrition macro rings, and Profile level badge.
 */
@Composable
fun GordolMiniProgressRing(
    progress: Float,
    ringColor: Color = PrimaryBlue,
    trackColor: Color = DividerSoft,
    sizeDp: Dp = 54.dp,
    strokeWidthDp: Dp = 5.5.dp,
    modifier: Modifier = Modifier,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "mini_ring"
    )
    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidthDp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animated > 0.01f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

/**
 * Emerald green pill toggle switch matching Gordol warm-up/cooldown and player settings sheets.
 */
@Composable
fun GordolEmeraldSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) GreenSuccess else Color(0xFFD5D9E0),
        animationSpec = tween(200),
        label = "emerald_switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f),
        label = "emerald_switch_thumb"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(50.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Dark-selected / soft-gray-unselected pill option matching Gordol onboarding pills.
 */
@Composable
fun GordolPillChipOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) InkDarkPill else BackgroundSubtle,
        border = BorderStroke(1.dp, if (selected) InkDarkPill else Color.Transparent),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else DarkNavyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
