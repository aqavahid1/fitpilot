package com.fitpilot.fitness.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.ai.AiShareSelections
import com.fitpilot.fitness.ai.GeminiCoachService
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.PendingAiConsent
import com.fitpilot.fitness.ui.theme.*

@Composable
fun AiConsentDialog(
    pending: PendingAiConsent,
    snapshot: FitPilotSnapshot,
    gemini: GeminiCoachService,
    strings: Str,
    onDismiss: () -> Unit,
    onApprove: (AiShareSelections) -> Unit
) {
    var shareProfile by remember { mutableStateOf(false) }
    var shareWorkouts by remember { mutableStateOf(false) }
    var shareNutrition by remember { mutableStateOf(false) }
    var shareMeasurements by remember { mutableStateOf(false) }
    var shareInjuries by remember { mutableStateOf(false) }
    var shareMemory by remember(pending) {
        mutableStateOf(pending.defaultShareMemory && pending.memoryContextPreview.isNotBlank())
    }

    val selections = AiShareSelections(
        shareGoalsAndProfile = shareProfile,
        shareWorkoutHistory = shareWorkouts,
        shareNutritionAndWater = shareNutrition,
        shareMeasurements = shareMeasurements,
        shareInjurySafetyNotes = shareInjuries,
        sharePersistentMemory = shareMemory
    )

    val previewText = remember(pending, selections, snapshot) {
        gemini.buildExactConsentPayload(
            prompt = pending.prompt,
            selections = selections,
            snapshot = snapshot,
            includesPhoto = pending.photoBitmap != null,
            memoryContext = pending.memoryContextPreview
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.PrivacyTip,
                contentDescription = null,
                tint = PrimaryBlue
            )
        },
        title = {
            Text(
                text = strings.consentTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.consentSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )

                ConsentToggleRow(
                    label = if (strings.isFa) "هدف، سطح تجربه و زمان در دسترس" else "Goals, experience & available time",
                    checked = shareProfile,
                    onCheckedChange = { shareProfile = it }
                )
                ConsentToggleRow(
                    label = if (strings.isFa) "تاریخچه تمرین‌های اخیر" else "Recent workout history",
                    checked = shareWorkouts,
                    onCheckedChange = { shareWorkouts = it }
                )
                ConsentToggleRow(
                    label = if (strings.isFa) "خلاصه تغذیه و آب امروز" else "Today's nutrition & water summary",
                    checked = shareNutrition,
                    onCheckedChange = { shareNutrition = it }
                )
                ConsentToggleRow(
                    label = if (strings.isFa) "وزن و اندازه‌گیری‌های بدن" else "Weight & body measurements",
                    checked = shareMeasurements,
                    onCheckedChange = { shareMeasurements = it }
                )
                ConsentToggleRow(
                    label = if (strings.isFa) "محدودیت‌ها و دردهای ثبت‌شده" else "Reported pain & safety notes",
                    checked = shareInjuries,
                    onCheckedChange = { shareInjuries = it }
                )
                if (pending.memoryContextPreview.isNotBlank()) {
                    ConsentToggleRow(
                        label = if (strings.isFa) "حافظه پایدار فیتو (خلاصه و ترجیحات)" else "Fito persistent memory (facts & summaries)",
                        checked = shareMemory,
                        onCheckedChange = { shareMemory = it }
                    )
                }
                if (!pending.memoryError.isNullOrBlank()) {
                    Text(
                        text = pending.memoryError,
                        style = MaterialTheme.typography.bodySmall,
                        color = RedDanger,
                        modifier = Modifier.testTag("consent_memory_error")
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.consentPreviewLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkNavyText
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceBlueTint)
                        .padding(10.dp)
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkNavyText,
                        modifier = Modifier.testTag("consent_payload_preview")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApprove(selections) },
                modifier = Modifier.testTag("consent_approve_button")
            ) {
                Text(strings.consentApprove)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("consent_cancel_button")
            ) {
                Text(strings.consentCancel)
            }
        }
    )
}

@Composable
private fun ConsentToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
