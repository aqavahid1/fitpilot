package com.fitpilot.fitness.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.ai.ChatTurn
import com.fitpilot.fitness.data.local.VoiceSettings
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.AiUiState
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import com.fitpilot.fitness.voice.VoiceCoachManager

@Composable
fun FitoCoachScreen(
    isOnline: Boolean,
    chatHistory: List<ChatTurn>,
    aiState: AiUiState,
    voiceSettings: VoiceSettings,
    voiceCoach: VoiceCoachManager,
    strings: Str,
    activeMemoryCount: Int = 0,
    persistentMemoryEnabled: Boolean = true,
    lastMemorySavedNote: String? = null,
    onStartNewChat: () -> Unit = {},
    onOpenMemorySettings: () -> Unit = {},
    onAskFito: (String) -> Unit,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onGenerateWorkoutCard: (() -> Unit)? = null
) {
    val isFa = strings.isFa
    val isBusy = aiState is AiUiState.Loading || aiState is AiUiState.Streaming
    var inputText by rememberSaveable { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var showVoiceControls by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                voiceStatus = if (isFa) "در حال شنیدن..." else "Listening..."
                voiceCoach.startListening(
                    isFa = isFa,
                    onResult = { recognized ->
                        voiceStatus = null
                        inputText = recognized
                    },
                    onError = { err -> voiceStatus = err }
                )
            } else {
                voiceStatus = if (isFa) "مجوز میکروفون رد شد." else "Microphone permission denied."
            }
        }
    )

    ResponsiveContentContainer(modifier = Modifier.background(BackgroundLight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Fito Header Card
            FitPilotCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FitoAnimatedAvatar(
                        size = 66.dp,
                        mood = when (aiState) {
                            is AiUiState.Loading, is AiUiState.Streaming -> FitoMood.COACHING
                            is AiUiState.Error -> FitoMood.EMPATHETIC
                            else -> FitoMood.HAPPY_WAVE
                        },
                        animateJumpWave = false
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFa) "فیتو — مربی هوشمند اسمارت‌فیت" else "Fito — SmartFit Coach",
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryBlue
                        )
                        Text(
                            text = if (isFa) "پیش از ارسال هر داده، رضایت صریح شما گرفته می‌شود."
                            else "Explicit consent is required before any data is shared.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedNavyText
                        )
                    }
                    IconButton(
                        onClick = { showVoiceControls = !showVoiceControls },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PrimaryBlueSoft)
                    ) {
                        Icon(
                            imageVector = if (voiceSettings.audioEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voice settings",
                            tint = PrimaryBlue
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = onOpenMemorySettings,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Psychology,
                                contentDescription = null,
                                tint = if (persistentMemoryEnabled) PrimaryBlue else MutedNavyText,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (persistentMemoryEnabled) {
                                    if (isFa) "حافظه فعال ($activeMemoryCount)" else "Memory On ($activeMemoryCount)"
                                } else {
                                    if (isFa) "حافظه خاموش" else "Memory Off"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("fito_memory_chip")
                    )
                    if (onGenerateWorkoutCard != null) {
                        AssistChip(
                            onClick = onGenerateWorkoutCard,
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(if (isFa) "کارت تمرین" else "Build Plan", style = MaterialTheme.typography.labelSmall)
                            },
                            modifier = Modifier.testTag("fito_build_workout_card_btn")
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    AssistChip(
                        onClick = onStartNewChat,
                        enabled = !isBusy && chatHistory.isNotEmpty(),
                        leadingIcon = {
                            Icon(Icons.Default.AddComment, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(if (isFa) "گفت‌وگوی جدید" else "New Chat", style = MaterialTheme.typography.labelSmall)
                        },
                        modifier = Modifier.testTag("fito_new_chat_btn")
                    )
                }
                if (!lastMemorySavedNote.isNullOrBlank()) {
                    FitPilotStatusBanner(
                        tone = BannerTone.SUCCESS,
                        message = lastMemorySavedNote
                    )
                }
            }

            if (showVoiceControls) {
                FitPilotCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isFa) "پخش صوتی فیتو" else "Fito Audio Output", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = voiceSettings.audioEnabled,
                            onCheckedChange = {
                                if (!it) voiceCoach.stopSpeaking()
                                onUpdateVoiceSettings(voiceSettings.copy(audioEnabled = it))
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = voiceSettings.voiceGender == "FEMALE",
                            onClick = { onUpdateVoiceSettings(voiceSettings.copy(voiceGender = "FEMALE")) },
                            label = { Text(if (isFa) "صدای خانم" else "Female Voice") }
                        )
                        FilterChip(
                            selected = voiceSettings.voiceGender == "MALE",
                            onClick = { onUpdateVoiceSettings(voiceSettings.copy(voiceGender = "MALE")) },
                            label = { Text(if (isFa) "صدای آقا" else "Male Voice") }
                        )
                    }
                    Text(
                        text = "${if (isFa) "سرعت گفتار" else "Speech Speed"}: ${"%.1f".format(voiceSettings.speechRate)}x",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = voiceSettings.speechRate,
                        onValueChange = { onUpdateVoiceSettings(voiceSettings.copy(speechRate = it)) },
                        valueRange = 0.6f..1.5f
                    )
                }
            }

            if (!isOnline) {
                FitPilotStatusBanner(
                    tone = BannerTone.WARNING,
                    message = strings.offlineNotice
                )
            }

            // Horizontal Scrollable Quick Prompts (clean & compact)
            val quickPrompts = if (isFa) listOf(
                "پیشنهاد برنامه تمرین هفتگی متناسب با شرایط من",
                "تحلیل تمرین‌های اخیر و خستگی من",
                "پیشنهاد وعده غذایی سالم و متعادل",
                "تحلیل پیشرفت هفتگی و انگیزه"
            ) else listOf(
                "Suggest a personalized weekly workout plan",
                "Analyze my recent workouts and fatigue",
                "Suggest a balanced healthy meal",
                "Analyze my weekly progress"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { q ->
                    AssistChip(
                        onClick = { onAskFito(q) },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SecondaryPurple, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(q, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Chat Transcript
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (chatHistory.isEmpty() && aiState is AiUiState.Idle) {
                    item {
                        FitPilotEmptyState(
                            icon = Icons.Default.Forum,
                            title = if (isFa) "گفت‌وگو با مربی فیتو" else "Start a Chat with Fito",
                            message = if (isFa)
                                "سوالی درباره تمرین در خانه، فرم صحیح حرکات، تغذیه متعادل یا تنظیم شدت تمرین بپرسید یا از گزینه‌های سریع بالا استفاده کنید."
                            else
                                "Ask about home workouts, safe posture, balanced meals, or pick a quick prompt above."
                        )
                    }
                }

                items(chatHistory) { turn ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (turn.isUser) 18.dp else 4.dp,
                                bottomEnd = if (turn.isUser) 4.dp else 18.dp
                            ),
                            border = if (turn.isUser) null else BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (turn.isUser) Brush.linearGradient(listOf(PrimaryBlue, PrimaryBlueDeep))
                                        else Brush.linearGradient(listOf(BackgroundSubtle, BackgroundSubtle))
                                    )
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (turn.isUser) Color.White else DarkNavyText
                                )
                            }
                        }
                    }
                }

                when (aiState) {
                    is AiUiState.Loading -> {
                        item {
                            FitPilotLoadingCard(
                                message = if (isFa) "فیتو در حال آماده‌سازی پاسخ..." else "Fito is preparing your coaching response..."
                            )
                        }
                    }
                    is AiUiState.Streaming -> {
                        item {
                            Surface(
                                color = SurfaceWhite,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, PrimaryBlueLight),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Text(aiState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    is AiUiState.Error -> {
                        item {
                            FitPilotStatusBanner(
                                tone = BannerTone.ERROR,
                                title = if (isFa) "عدم دریافت پاسخ" else "Response Unavailable",
                                message = aiState.message
                            )
                        }
                    }
                    else -> Unit
                }
            }

            if (voiceStatus != null) {
                FitPilotStatusBanner(tone = BannerTone.INFO, message = voiceStatus!!)
            }

            // Input Row + Mic
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (voiceCoach.hasRecordPermission()) {
                            voiceStatus = if (isFa) "در حال شنیدن..." else "Listening..."
                            voiceCoach.startListening(
                                isFa = isFa,
                                onResult = { recognized ->
                                    voiceStatus = null
                                    inputText = recognized
                                },
                                onError = { err -> voiceStatus = err }
                            )
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PrimaryBlueSoft)
                        .testTag("fito_mic_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = PrimaryBlue)
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(if (isFa) "پیام به فیتو..." else "Ask Fito...") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fito_chat_input"),
                    maxLines = 3
                )

                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isBusy) {
                            inputText = ""
                            onAskFito(trimmed)
                        }
                    },
                    enabled = !isBusy && inputText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (!isBusy && inputText.isNotBlank()) PrimaryBlue else MutedNavyText.copy(alpha = 0.4f))
                        .testTag("fito_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                }
            }
        }
    }
}
