package com.fitpilot.fitness.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.data.local.WorkoutLogEntity
import com.fitpilot.fitness.ui.components.GordolDarkPillButton
import com.fitpilot.fitness.ui.components.toLocaleDigits
import com.fitpilot.fitness.ui.theme.*
import java.util.Calendar

/**
 * Signature Gordol Serpentine Dotted Weekly Workout Route (`هفته ۱ | ۰ از ۷`).
 */
@Composable
fun SerpentineWeeklyRouteCard(
    selectedDay: Int,
    logs: List<WorkoutLogEntity>,
    todayEpochDay: Long,
    isFa: Boolean,
    onSelectDay: (Int) -> Unit,
    onStartSelectedDay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayWeekIndex = ((Calendar.getInstance().get(Calendar.DAY_OF_WEEK) % 7) + 1)
    val completedCount = (1..7).count { day ->
        val dayEpoch = todayEpochDay + (day - todayWeekIndex)
        logs.any { it.epochDay == dayEpoch }
    }
    val dayNames = if (isFa) listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    else listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderBlueTint),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pill header `هفته ۱ | ۰ از ۷`
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BackgroundSubtle
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isFa) "هفته ۱" else "Week 1",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText
                    )
                    Text("|", color = SoftGrayText)
                    Text(
                        text = if (isFa) "${toLocaleDigits(completedCount, true)} از ۷" else "$completedCount of 7",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Serpentine Canvas dotted curved path + 7 circular day nodes
            val xFractions = listOf(0.50f, 0.78f, 0.56f, 0.24f, 0.44f, 0.74f, 0.50f)
            val nodeHeight = 62.dp
            val totalHeight = nodeHeight * 7

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                val rowHeightPx = heightPx / 7f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = Path()
                    val points = xFractions.mapIndexed { idx, fx ->
                        Offset(widthPx * fx, rowHeightPx * idx + rowHeightPx / 2f)
                    }
                    path.moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p1 = points[i]
                        val p2 = points[i + 1]
                        val midY = (p1.y + p2.y) / 2f
                        path.cubicTo(p1.x, midY, p2.x, midY, p2.x, p2.y)
                    }
                    drawPath(
                        path = path,
                        color = SoftGrayText.copy(alpha = 0.45f),
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 14f), 0f)
                        )
                    )
                }

                xFractions.forEachIndexed { idx, fx ->
                    val day = idx + 1
                    val dayEpoch = todayEpochDay + (day - todayWeekIndex)
                    val completed = logs.any { it.epochDay == dayEpoch }
                    val isToday = day == todayWeekIndex
                    val isSelected = day == selectedDay
                    val isFuture = day > todayWeekIndex && !completed

                    val centerOffsetX = maxWidth * fx - 32.dp
                    val centerOffsetY = nodeHeight * idx + 4.dp

                    Row(
                        modifier = Modifier
                            .offset(x = centerOffsetX.coerceIn(0.dp, (maxWidth - 130.dp).coerceAtLeast(0.dp)), y = centerOffsetY)
                            .clickable { onSelectDay(day) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopCenter) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected || isToday) 56.dp else 46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            completed -> GreenSuccess
                                            isToday || isSelected -> SurfaceWhite
                                            else -> BackgroundSubtle
                                        }
                                    )
                                    .border(
                                        width = if (isToday || isSelected) 3.dp else 1.5.dp,
                                        color = when {
                                            completed -> GreenSuccess
                                            isToday || isSelected -> InkDarkPill
                                            else -> BorderBlueTint
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    completed -> Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    isFuture -> Icon(Icons.Default.Lock, contentDescription = null, tint = SoftGrayText, modifier = Modifier.size(16.dp))
                                    else -> Text(
                                        text = toLocaleDigits(day, isFa),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isToday || isSelected) DarkNavyText else MutedNavyText
                                    )
                                }
                            }
                            if (isToday) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = InkDarkPill,
                                    modifier = Modifier.offset(y = (-8).dp)
                                ) {
                                    Text(
                                        text = if (isFa) "امروز" else "Today",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = dayNames[idx],
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday || isSelected) DarkNavyText else MutedNavyText
                        )
                    }
                }
            }

            // Bottom dark pill CTA `► ادامه روز X`
            GordolDarkPillButton(
                text = if (isFa) "ادامه روز ${toLocaleDigits(selectedDay, true)}" else "Continue Day $selectedDay",
                icon = Icons.Default.PlayArrow,
                onClick = onStartSelectedDay,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
