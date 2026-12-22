package com.fitpilot.fitness.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.data.local.MemoryCategory
import com.fitpilot.fitness.data.local.MemorySettings
import com.fitpilot.fitness.data.repository.DecryptedConversation
import com.fitpilot.fitness.data.repository.DecryptedFitoMemory
import com.fitpilot.fitness.data.repository.DecryptedWorkoutMemory
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryManagementSection(
    memorySettings: MemorySettings,
    activeMemories: List<DecryptedFitoMemory>,
    allMemories: List<DecryptedFitoMemory>,
    conversations: List<DecryptedConversation>,
    workoutMemories: List<DecryptedWorkoutMemory>,
    strings: Str,
    onUpdateMemorySettings: (MemorySettings) -> Unit,
    onAddMemory: (category: String, key: String, title: String, value: String, isHealthSensitive: Boolean) -> Unit,
    onEditMemory: (id: Long, newTitle: String, newValue: String) -> Unit,
    onDeleteMemory: (id: Long) -> Unit,
    onClearConversationMemory: () -> Unit,
    onClearAllMemories: () -> Unit
) {
    val isFa = strings.isFa
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    var selectedFilter by remember { mutableStateOf("ALL") }
    var editingMemory by remember { mutableStateOf<DecryptedFitoMemory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showClearConvConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var expandedHistoryKey by remember { mutableStateOf<String?>(null) }

    val filterOptions = remember(isFa) {
        listOf(
            "ALL" to (if (isFa) "همه" else "All"),
            "PROFILE" to (if (isFa) "پروفایل و هدف" else "Profile & Goals"),
            "PREFS" to (if (isFa) "ترجیحات و تجهیزات" else "Prefs & Gear"),
            "HEALTH" to (if (isFa) "سلامت و درد" else "Health & Safety"),
            "CHAT" to (if (isFa) "گفت‌وگو و تمرین" else "Chat & Workouts")
        )
    }

    val filteredMemories = remember(activeMemories, selectedFilter) {
        activeMemories.filter { mem ->
            when (selectedFilter) {
                "PROFILE" -> mem.category in setOf(MemoryCategory.PROFILE, MemoryCategory.GOAL)
                "PREFS" -> mem.category in setOf(MemoryCategory.PREFERENCE, MemoryCategory.EQUIPMENT, MemoryCategory.INTENSITY, MemoryCategory.NUTRITION, MemoryCategory.HABIT)
                "HEALTH" -> mem.isHealthSensitive || mem.category in setOf(MemoryCategory.INJURY, MemoryCategory.RESTRICTION)
                "CHAT" -> mem.category in setOf(MemoryCategory.CONVERSATION_FACT, MemoryCategory.EXERCISE_FEEDBACK, MemoryCategory.OPEN_QUESTION)
                else -> true
            }
        }
    }

    FitPilotCard {
        FitPilotSectionHeader(
            title = if (isFa) "مدیریت حافظه هوشمند فیتو" else "Fito Persistent Memory",
            icon = Icons.Default.Psychology,
            tint = PrimaryBlue,
            subtitle = if (isFa) "تداوم بین گفت‌وگوها، بدون سوالات تکراری" else "Continuity across chats without repeating questions"
        )

        FitPilotStatusBanner(
            tone = BannerTone.INFO,
            message = if (isFa)
                "تمام حافظه فیتو با رمزنگاری AES-256 فقط روی حساب همین دستگاه ذخیره می‌شود. پیام‌های فعلی شما همیشه بر اطلاعات قدیمی اولویت دارند و ایمنی مفاصل هرگز نادیده گرفته نمی‌شود."
            else
                "Fito's memory is AES-256 encrypted locally and isolated per account. Your current message always overrides outdated memories and safety filters."
        )

        // Master Enable / Disable Persistent Memory Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isFa) "فعال‌سازی حافظه پایدار فیتو" else "Enable Persistent Memory",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkNavyText
                )
                Text(
                    if (isFa) "ذخیره ترجیحات، تجهیزات و خلاصه گفت‌وگوها" else "Remember goals, gear & conversation summaries",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )
            }
            Switch(
                checked = memorySettings.persistentMemoryEnabled,
                onCheckedChange = {
                    onUpdateMemorySettings(memorySettings.copy(persistentMemoryEnabled = it))
                },
                modifier = Modifier.testTag("memory_enabled_switch")
            )
        }

        // Independent Consent B: Send Relevant Memory Context to Firebase AI Logic
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isFa) "ارسال خودکار حافظه به فیتو (هوش مصنوعی)" else "Share Memory with Fito AI",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkNavyText
                )
                Text(
                    if (isFa) "ارسال خودکار نکات مرتبط در درخواست‌های تأییدشده هوش مصنوعی" else "Automatically include relevant facts in consented Gemini requests",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )
            }
            Switch(
                checked = memorySettings.allowAiMemorySharing,
                enabled = memorySettings.persistentMemoryEnabled,
                onCheckedChange = {
                    onUpdateMemorySettings(memorySettings.copy(allowAiMemorySharing = it))
                },
                modifier = Modifier.testTag("memory_ai_sharing_switch")
            )
        }

        // Explicit Health Memory Consent Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isFa) "رضایت ذخیره حافظه سلامت و درد" else "Allow Health & Injury Memory",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkNavyText
                )
                Text(
                    if (isFa) "برای به یاد سپردن محدودیت‌ها و دردهای گفته‌شده در چت" else "Explicit consent for pain/injury notes in chat memory",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )
            }
            Switch(
                checked = memorySettings.allowHealthMemoryStorage,
                onCheckedChange = {
                    onUpdateMemorySettings(memorySettings.copy(allowHealthMemoryStorage = it))
                },
                modifier = Modifier.testTag("memory_health_consent_switch")
            )
        }

        // Summary Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartFitStatTile(
                label = if (isFa) "نکات فعال" else "Saved Facts",
                value = "${activeMemories.size}",
                icon = Icons.Default.BookmarkAdded,
                tint = PrimaryBlue,
                modifier = Modifier.weight(1f)
            )
            SmartFitStatTile(
                label = if (isFa) "گفت‌وگوها" else "Chats",
                value = "${conversations.size}",
                icon = Icons.Default.Forum,
                tint = SecondaryPurple,
                modifier = Modifier.weight(1f)
            )
            SmartFitStatTile(
                label = if (isFa) "حافظه تمرین" else "Workouts",
                value = "${workoutMemories.size}",
                icon = Icons.Default.FitnessCenter,
                tint = TealAccent,
                modifier = Modifier.weight(1f)
            )
        }

        // Category Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filterOptions) { (id, label) ->
                FilterChip(
                    selected = selectedFilter == id,
                    onClick = { selectedFilter = id },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_memory_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isFa) "افزودن نکته" else "Add Fact", maxLines = 1)
            }
            OutlinedButton(
                onClick = { showClearConvConfirm = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("clear_conversation_memory_btn")
            ) {
                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isFa) "پاک‌کردن چت" else "Clear Chats", maxLines = 1)
            }
        }

        // Stored Facts List
        if (filteredMemories.isEmpty()) {
            Surface(
                color = BackgroundSubtle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isFa) "هنوز نکته‌ای در این بخش ذخیره نشده است." else "No saved memories in this category yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            filteredMemories.take(20).forEach { mem ->
                val historyItems = allMemories.filter { it.memoryKey == mem.memoryKey && !it.isActive }
                Surface(
                    color = BackgroundLight,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (mem.isHealthSensitive) OrangeWarning.copy(alpha = 0.45f) else DividerSoft),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_item_${mem.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = mem.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkNavyText
                                    )
                                    if (mem.isHealthSensitive) {
                                        Surface(
                                            color = OrangeWarning.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (isFa) "سلامت" else "Health",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OrangeWarning,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${mem.source} • ${dateFmt.format(Date(mem.updatedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedNavyText
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { editingMemory = mem },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_memory_${mem.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit memory", modifier = Modifier.size(18.dp), tint = PrimaryBlue)
                                }
                                IconButton(
                                    onClick = { onDeleteMemory(mem.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_memory_${mem.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory", modifier = Modifier.size(18.dp), tint = RedDanger)
                                }
                            }
                        }
                        Text(
                            text = mem.value,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkNavyText
                        )
                        if (historyItems.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    expandedHistoryKey = if (expandedHistoryKey == mem.memoryKey) null else mem.memoryKey
                                },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = if (isFa) "تاریخچه تغییرات (${historyItems.size})" else "Past values (${historyItems.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryBlue
                                )
                            }
                            if (expandedHistoryKey == mem.memoryKey) {
                                historyItems.take(5).forEach { old ->
                                    Text(
                                        text = "• ${dateFmt.format(Date(old.updatedAt))}: ${old.value}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedNavyText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Past Conversation Summaries Preview
        if (conversations.isNotEmpty()) {
            HorizontalDivider(color = DividerSoft)
            Text(
                text = if (isFa) "خلاصه گفت‌وگوهای ذخیره‌شده" else "Saved Conversation Summaries",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = DarkNavyText
            )
            conversations.take(3).forEach { conv ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceBlueTint)
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${conv.title} (${conv.messageCount} ${if (isFa) "پیام" else "msgs"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                        Text(
                            text = conv.summary.ifBlank { if (isFa) "بدون خلاصه" else "No summary yet" },
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkNavyText
                        )
                    }
                }
            }
        }

        if (activeMemories.isNotEmpty() || conversations.isNotEmpty() || workoutMemories.isNotEmpty()) {
            TextButton(
                onClick = { showClearAllConfirm = true },
                colors = ButtonDefaults.textButtonColors(contentColor = RedDanger),
                modifier = Modifier
                    .align(Alignment.End)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("clear_all_fito_memory_btn")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isFa) "پاک‌کردن کل حافظه فیتو" else "Clear All Fito Memory")
            }
        }
    }

    // Add Memory Dialog
    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(MemoryCategory.PREFERENCE) }
        var isHealth by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isFa) "افزودن نکته به حافظه فیتو" else "Add Memory Fact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isFa) "عنوان (مثلاً تجهیزات)" else "Label (e.g. Equipment)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text(if (isFa) "مقدار (مثلاً ۲ دمبل ۵ کیلویی)" else "Value (e.g. pair of 5kg dumbbells)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isHealth, onCheckedChange = {
                            isHealth = it
                            category = if (it) MemoryCategory.RESTRICTION else MemoryCategory.PREFERENCE
                        })
                        Text(
                            if (isFa) "اطلاعات حساس سلامت/آسیب" else "Health / injury sensitive fact",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isHealth && !memorySettings.allowHealthMemoryStorage) {
                        Text(
                            text = if (isFa) "برای ذخیره اطلاعات سلامت، ابتدا گزینه رضایت ذخیره حافظه سلامت را فعال کنید."
                            else "Enable 'Allow Health & Injury Memory' first to store health-sensitive facts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OrangeWarning
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && value.isNotBlank() && (!isHealth || memorySettings.allowHealthMemoryStorage),
                    onClick = {
                        onAddMemory(category, title.lowercase().replace(" ", "_"), title, value, isHealth)
                        showAddDialog = false
                    }
                ) { Text(if (isFa) "ذخیره" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(if (isFa) "انصراف" else "Cancel") }
            }
        )
    }

    // Edit Memory Dialog
    editingMemory?.let { mem ->
        var title by remember(mem.id) { mutableStateOf(mem.title) }
        var value by remember(mem.id) { mutableStateOf(mem.value) }
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            title = { Text(if (isFa) "ویرایش حافظه" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isFa) "عنوان" else "Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text(if (isFa) "مقدار" else "Value") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = value.isNotBlank(),
                    onClick = {
                        onEditMemory(mem.id, title, value)
                        editingMemory = null
                    }
                ) { Text(if (isFa) "به‌روزرسانی" else "Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) { Text(if (isFa) "انصراف" else "Cancel") }
            }
        )
    }

    if (showClearConvConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConvConfirm = false },
            title = { Text(if (isFa) "پاک‌کردن حافظه گفت‌وگوها" else "Clear Conversation Memory") },
            text = {
                Text(
                    if (isFa) "تاریخچه پیام‌ها، خلاصه گفت‌وگوها و نکات استخراج‌شده از چت پاک می‌شوند. اطلاعات پروفایل و تمرین‌ها حفظ می‌شود."
                    else "Chat transcripts, summaries, and chat-extracted facts will be cleared. Your profile and workout memory remain."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showClearConvConfirm = false; onClearConversationMemory() },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text(if (isFa) "پاک کن" else "Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConvConfirm = false }) { Text(if (isFa) "انصراف" else "Cancel") }
            }
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text(if (isFa) "پاک‌کردن کامل حافظه فیتو" else "Clear All Fito Memory") },
            text = {
                Text(
                    if (isFa) "تمام نکات ذخیره‌شده، خلاصه‌ها و حافظه تمرین فیتو برای این حساب حذف می‌شود."
                    else "All stored facts, conversation summaries, and workout memories for this account will be deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showClearAllConfirm = false; onClearAllMemories() },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text(if (isFa) "حذف همه" else "Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) { Text(if (isFa) "انصراف" else "Cancel") }
            }
        )
    }
}
