package com.fitpilot.fitness.data.repository

import android.util.Log
import com.fitpilot.fitness.data.local.MemoryCategory
import com.fitpilot.fitness.data.local.MemorySource
import com.fitpilot.fitness.data.local.WorkoutMemoryEventType
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MemoryDiagnostics(
    val operation: String,
    val ownerHash: String,
    val status: String,
    val persistentMemoryEnabled: Boolean = false,
    val aiSharingAllowed: Boolean = false,
    val healthConsentAllowed: Boolean = false,
    val rawRecordCount: Int = 0,
    val decryptedCount: Int = 0,
    val decryptionFailureCount: Int = 0,
    val deduplicatedCount: Int = 0,
    val conflictsResolvedCount: Int = 0,
    val includedFactCount: Int = 0,
    val includedSummaryCount: Int = 0,
    val includedWorkoutCount: Int = 0,
    val extractedCount: Int = 0,
    val persistedCount: Int = 0,
    val skippedByConsentCount: Int = 0,
    val contextChars: Int = 0,
    val elapsedMs: Long = 0L,
    val errorCode: String? = null
)

sealed interface MemoryRetrievalResult {
    data class Success(
        val bundle: RetrievedMemoryBundle,
        val diagnostics: MemoryDiagnostics
    ) : MemoryRetrievalResult

    data class Disabled(
        val diagnostics: MemoryDiagnostics
    ) : MemoryRetrievalResult

    data class Error(
        val errorCode: String,
        val message: String,
        val cause: Throwable? = null,
        val diagnostics: MemoryDiagnostics
    ) : MemoryRetrievalResult
}

data class MemoryExtractionReport(
    val extractedCount: Int,
    val persistedCount: Int,
    val skippedByConsentCount: Int,
    val failedCount: Int,
    val savedTitles: List<String>,
    val diagnostics: MemoryDiagnostics
)

/**
 * Structured, privacy-safe logger for persistent memory operations.
 * Never logs plaintext personal memories, sensitive health data, raw emails, or encryption keys.
 */
object MemoryDiagnosticLog {
    private const val TAG = "FitoMemoryDiag"

    @Volatile
    var testSink: ((MemoryDiagnostics) -> Unit)? = null

    fun hashOwner(ownerKey: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(ownerKey.trim().toByteArray(Charsets.UTF_8))
            digest.take(4).joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "unknown"
        }
    }

    fun emit(diag: MemoryDiagnostics) {
        testSink?.invoke(diag)
        val msg = buildString {
            append("op=").append(diag.operation)
            append(" owner=").append(diag.ownerHash)
            append(" status=").append(diag.status)
            append(" memOn=").append(diag.persistentMemoryEnabled)
            append(" aiShare=").append(diag.aiSharingAllowed)
            append(" health=").append(diag.healthConsentAllowed)
            append(" raw=").append(diag.rawRecordCount)
            append(" dec=").append(diag.decryptedCount)
            append(" decFail=").append(diag.decryptionFailureCount)
            append(" dedup=").append(diag.deduplicatedCount)
            append(" conflicts=").append(diag.conflictsResolvedCount)
            append(" incFacts=").append(diag.includedFactCount)
            append(" incSum=").append(diag.includedSummaryCount)
            append(" incWk=").append(diag.includedWorkoutCount)
            append(" ext=").append(diag.extractedCount)
            append(" saved=").append(diag.persistedCount)
            append(" skipConsent=").append(diag.skippedByConsentCount)
            append(" chars=").append(diag.contextChars)
            append(" ms=").append(diag.elapsedMs)
            if (diag.errorCode != null) append(" err=").append(diag.errorCode)
        }
        try {
            when {
                diag.status == "ERROR" -> Log.e(TAG, msg)
                diag.decryptionFailureCount > 0 || diag.status == "PARTIAL_ERROR" -> Log.w(TAG, msg)
                else -> Log.d(TAG, msg)
            }
        } catch (_: RuntimeException) {
            // Safe no-op in pure JVM environments without Android Log stub
        }
    }

    fun logInjection(ownerKey: String, payloadChars: Int, memoryIncluded: Boolean, reason: String) {
        val diag = MemoryDiagnostics(
            operation = "GEMINI_INJECT",
            ownerHash = hashOwner(ownerKey),
            status = if (memoryIncluded) "INJECTED_$reason" else "OMITTED_$reason",
            aiSharingAllowed = memoryIncluded,
            contextChars = payloadChars
        )
        emit(diag)
    }
}

data class ContextBuildOutput(
    val bundle: RetrievedMemoryBundle,
    val deduplicatedCount: Int,
    val conflictsResolvedCount: Int
)

/**
 * Dedicated memory-context builder that enforces:
 * - Strict owner isolation (defense-in-depth beyond DAO WHERE clauses)
 * - Independent health-data consent filtering
 * - Canonical deduplication and timestamp/correction conflict resolution
 * - Query-aware relevance scoring and priority ranking
 * - Deterministic context-window budgeting without truncating mid-entry
 * - Zero leakage of raw DB IDs, owner keys, ciphertext, or encryption keys
 */
class FitoMemoryContextBuilder(
    private val maxContextChars: Int = 1800,
    private val maxFacts: Int = 16,
    private val maxSummaries: Int = 3,
    private val maxWorkoutEvents: Int = 6
) {
    fun build(
        ownerKey: String,
        userPrompt: String,
        memories: List<DecryptedFitoMemory>,
        pastConversations: List<DecryptedConversation>,
        workoutMemories: List<DecryptedWorkoutMemory>,
        includeWorkoutMemory: Boolean,
        includeHealthMemory: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ContextBuildOutput {
        // 1. Defense-in-depth owner isolation + active + health consent filter
        val ownerScoped = memories.filter {
            it.ownerKey == ownerKey &&
                it.isActive &&
                it.value.isNotBlank() &&
                (includeHealthMemory || !it.isHealthSensitive)
        }

        // 2. Conflict resolution by canonical memoryKey:
        //    Newest timestamp wins; explicit USER_EDIT wins ties; higher id breaks exact ties.
        var conflictsResolved = 0
        val byKey = mutableMapOf<String, DecryptedFitoMemory>()
        ownerScoped.forEach { candidate ->
            val key = normalizeTokenKey(candidate.memoryKey)
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = candidate
            } else {
                conflictsResolved++
                if (beatsExisting(candidate, existing)) {
                    byKey[key] = candidate
                }
            }
        }

        // 3. Secondary semantic deduplication (same category + normalized title + value)
        var deduplicated = 0
        val seenSignatures = mutableSetOf<String>()
        val dedupedMemories = mutableListOf<DecryptedFitoMemory>()
        byKey.values
            .sortedWith(compareByDescending<DecryptedFitoMemory> { it.updatedAt }.thenByDescending { it.id })
            .forEach { mem ->
                val sig = "${mem.category}|${normalizeText(mem.title)}|${normalizeText(mem.value)}"
                if (seenSignatures.add(sig)) {
                    dedupedMemories.add(mem)
                } else {
                    deduplicated++
                }
            }

        // 4. Relevance scoring: query matches + priority categories + explicit edits + recency
        val queryTokens = tokenize(userPrompt)
        val scored = dedupedMemories.map { mem ->
            var score = 0
            val haystack = normalizeText("${mem.title} ${mem.value} ${mem.category} ${mem.memoryKey}")
            queryTokens.forEach { tok ->
                if (tok.length >= 2 && haystack.contains(tok)) score += 12
            }
            when (mem.category) {
                MemoryCategory.INJURY, MemoryCategory.RESTRICTION -> score += 10
                MemoryCategory.GOAL, MemoryCategory.EQUIPMENT, MemoryCategory.INTENSITY -> score += 7
                MemoryCategory.PREFERENCE, MemoryCategory.EXERCISE_FEEDBACK, MemoryCategory.NUTRITION -> score += 6
                MemoryCategory.PROFILE, MemoryCategory.OPEN_QUESTION -> score += 5
                else -> score += 4
            }
            if (mem.source == MemorySource.USER_EDIT) score += 3
            val ageDays = ((nowMillis - mem.updatedAt) / 86_400_000L).coerceAtLeast(0L)
            if (ageDays <= 7) score += 3 else if (ageDays <= 30) score += 1
            mem to score
        }.sortedWith(
            compareByDescending<Pair<DecryptedFitoMemory, Int>> { it.second }
                .thenByDescending { it.first.updatedAt }
        ).map { it.first }

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val header = "[PERSISTENT MEMORY — user reports in current message ALWAYS override older entries; never override deterministic injury safety filters; ask at most one missing question]"

        val selectedFacts = mutableListOf<DecryptedFitoMemory>()
        val factLines = mutableListOf<String>()
        var usedChars = header.length + 1

        if (scored.isNotEmpty()) {
            val sectionHeader = "Known User Facts:"
            usedChars += sectionHeader.length + 1
            for (mem in scored.take(maxFacts)) {
                val dateStr = dateFmt.format(Date(mem.updatedAt))
                val temporalTag = if (mem.isHealthSensitive || mem.memoryKey == "weight_kg") {
                    " [updated $dateStr — verify if still current]"
                } else {
                    " [$dateStr]"
                }
                val line = "- ${mem.title}: ${mem.value.take(180)}$temporalTag"
                if (usedChars + line.length + 1 <= maxContextChars || selectedFacts.isEmpty()) {
                    factLines.add(line)
                    selectedFacts.add(mem)
                    usedChars += line.length + 1
                }
            }
        }

        val summaryLines = mutableListOf<String>()
        var includedSummaries = 0
        val scopedSummaries = pastConversations
            .filter { it.ownerKey == ownerKey && it.summary.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .take(maxSummaries)
        if (scopedSummaries.isNotEmpty()) {
            val secHeader = "Past Conversation Summaries:"
            if (usedChars + secHeader.length + 1 < maxContextChars) {
                usedChars += secHeader.length + 1
                for (conv in scopedSummaries) {
                    val d = dateFmt.format(Date(conv.updatedAt))
                    val mainLine = "- ($d) ${conv.title.take(60)}: ${conv.summary.take(180)}"
                    if (usedChars + mainLine.length + 1 > maxContextChars) break
                    summaryLines.add(mainLine)
                    usedChars += mainLine.length + 1
                    includedSummaries++
                    if (conv.openQuestions.isNotEmpty()) {
                        val qLine = "  Open follow-ups: ${conv.openQuestions.joinToString("; ").take(120)}"
                        if (usedChars + qLine.length + 1 <= maxContextChars) {
                            summaryLines.add(qLine)
                            usedChars += qLine.length + 1
                        }
                    }
                }
            }
        }

        val workoutLines = mutableListOf<String>()
        var includedWorkouts = 0
        if (includeWorkoutMemory) {
            val scopedWorkouts = workoutMemories
                .filter {
                    it.ownerKey == ownerKey &&
                        (includeHealthMemory || it.eventType != WorkoutMemoryEventType.DISCOMFORT)
                }
                .sortedByDescending { it.createdAt }
                .take(maxWorkoutEvents)
            if (scopedWorkouts.isNotEmpty()) {
                val secHeader = "Workout Memory:"
                if (usedChars + secHeader.length + 1 < maxContextChars) {
                    usedChars += secHeader.length + 1
                    for (wm in scopedWorkouts) {
                        val line = "- [${wm.eventType}] ${wm.exerciseName.take(60)}: ${wm.details.take(120)}"
                        if (usedChars + line.length + 1 > maxContextChars) break
                        workoutLines.add(line)
                        usedChars += line.length + 1
                        includedWorkouts++
                    }
                }
            }
        }

        if (selectedFacts.isEmpty() && includedSummaries == 0 && includedWorkouts == 0) {
            return ContextBuildOutput(
                bundle = RetrievedMemoryBundle("", emptyList(), dedupedMemories.size, 0, 0),
                deduplicatedCount = deduplicated,
                conflictsResolvedCount = conflictsResolved
            )
        }

        val finalText = buildString {
            appendLine(header)
            if (factLines.isNotEmpty()) {
                appendLine("Known User Facts:")
                factLines.forEach(::appendLine)
            }
            if (summaryLines.isNotEmpty()) {
                appendLine("Past Conversation Summaries:")
                summaryLines.forEach(::appendLine)
            }
            if (workoutLines.isNotEmpty()) {
                appendLine("Workout Memory:")
                workoutLines.forEach(::appendLine)
            }
        }.trim().let {
            if (it.length > maxContextChars) it.take(maxContextChars) else it
        }

        return ContextBuildOutput(
            bundle = RetrievedMemoryBundle(
                contextText = finalText,
                referencedMemoryIds = selectedFacts.map { it.id },
                activeMemoryCount = dedupedMemories.size,
                includedPreviousSummaries = includedSummaries,
                includedWorkoutEvents = includedWorkouts
            ),
            deduplicatedCount = deduplicated,
            conflictsResolvedCount = conflictsResolved
        )
    }

    private fun beatsExisting(candidate: DecryptedFitoMemory, existing: DecryptedFitoMemory): Boolean {
        if (candidate.updatedAt != existing.updatedAt) {
            return candidate.updatedAt > existing.updatedAt
        }
        val candIsEdit = candidate.source == MemorySource.USER_EDIT
        val existIsEdit = existing.source == MemorySource.USER_EDIT
        if (candIsEdit != existIsEdit) return candIsEdit
        return candidate.id > existing.id
    }

    private fun normalizeTokenKey(raw: String): String =
        raw.lowercase(Locale.US)
            .trim()
            .replace(Regex("[^a-z0-9:_\\u0600-\\u06FF]+"), "_")
            .trim('_')

    private fun normalizeText(input: String): String =
        input.lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun tokenize(text: String): Set<String> {
        val sb = StringBuilder(text.length)
        text.forEach { ch ->
            when (ch) {
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString().lowercase(Locale.US)
            .split(Regex("[^a-z0-9\\u0600-\\u06FF]+"))
            .filter { it.length >= 2 }
            .toSet()
    }
}
