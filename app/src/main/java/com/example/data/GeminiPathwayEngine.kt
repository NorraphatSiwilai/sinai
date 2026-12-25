package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiPathwayEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val BRIDGE_TYPE_VALUES = BridgeType.entries.map { it.name }

private const val SYSTEM_INSTRUCTION =
    "You are Synapse, a neuroscience-informed learning coach helping learners turn isolated facts into connected neural pathways. " +
        "Always prioritize conceptual bridges, structural analogies, causal links, vivid sensory memory hooks, and active-recall prompts that test relationships rather than rote memorization. " +
        "Be warm, sharp, clear, and concise."

class GeminiPathwayEngine {

    private val bridgeSchema = Schema.obj(
        properties = mapOf(
            "relationLabel" to Schema.string(description = "Short 2-5 word verb phrase describing how concept A links to concept B"),
            "bridgeType" to Schema.enumeration(BRIDGE_TYPE_VALUES, description = "Cognitive bridge category"),
            "explanation" to Schema.string(description = "Clear 2-4 sentence explanation showing how these ideas belong in one mental model"),
            "memoryHook" to Schema.string(description = "One vivid sticky sentence or sensory analogy anchoring both concepts together"),
            "recallQuestion" to Schema.string(description = "An active recall question testing the relationship between the two ideas"),
        )
    )

    private val anchorSuggestionsSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                description = "Up to 3 strongest bridges connecting the isolated fact to existing concepts",
                items = Schema.obj(
                    properties = mapOf(
                        "targetConceptId" to Schema.string(description = "Exact ID of an existing concept from the provided list"),
                        "targetTitle" to Schema.string(description = "Title of that existing concept"),
                        "relationLabel" to Schema.string(description = "Short 2-5 word verb phrase"),
                        "bridgeType" to Schema.enumeration(BRIDGE_TYPE_VALUES),
                        "explanation" to Schema.string(description = "Clear 2-3 sentence explanation of the neural bridge"),
                        "memoryHook" to Schema.string(description = "Sticky 1-sentence visual or metaphorical anchor"),
                        "recallQuestion" to Schema.string(description = "Active recall prompt testing the link"),
                    )
                )
            )
        )
    )

    private val clusterSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Concise topic title"),
            "nodes" to Schema.array(
                description = "Exactly 5 core interlocking concepts for this topic",
                items = Schema.obj(
                    properties = mapOf(
                        "key" to Schema.string(description = "Short unique key like n1, n2, n3, n4, n5"),
                        "title" to Schema.string(description = "Concise concept name (2-5 words)"),
                        "summary" to Schema.string(description = "Clear 1-2 sentence core idea"),
                        "mentalAnchor" to Schema.string(description = "One memorable visual analogy or hook"),
                        "posX" to Schema.double(description = "Normalized X coordinate between 0.14 and 0.86, well spaced"),
                        "posY" to Schema.double(description = "Normalized Y coordinate between 0.16 and 0.84, well spaced"),
                    )
                )
            ),
            "edges" to Schema.array(
                description = "5 to 6 meaningful synaptic connections linking the 5 nodes with no self-loops",
                items = Schema.obj(
                    properties = mapOf(
                        "fromKey" to Schema.string(description = "Source node key"),
                        "toKey" to Schema.string(description = "Target node key"),
                        "relationLabel" to Schema.string(description = "Short 2-5 word verb phrase"),
                        "bridgeType" to Schema.enumeration(BRIDGE_TYPE_VALUES),
                        "explanation" to Schema.string(description = "2-3 sentences connecting both nodes"),
                        "memoryHook" to Schema.string(description = "One sticky anchor sentence"),
                        "recallQuestion" to Schema.string(description = "Active recall question testing the link"),
                    )
                )
            )
        )
    )

    private fun structuredConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel) =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBridgeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(bridgeSchema, 4096, ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }
    private val fallbackBridgeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(bridgeSchema, 4096, ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }

    private val primaryAnchorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(anchorSuggestionsSchema, 6144, ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }
    private val fallbackAnchorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(anchorSuggestionsSchema, 6144, ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }

    private val primaryClusterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(clusterSchema, 8192, ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }
    private val fallbackClusterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(clusterSchema, 8192, ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }
    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTION) },
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamToString(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val text = chunk.text
            if (!text.isNullOrEmpty()) {
                buffer.append(text)
            }
        }
        return buffer.toString()
    }

    suspend fun generateBridge(
        fromTitle: String,
        fromSummary: String,
        toTitle: String,
        toSummary: String,
        userContext: String,
    ): GeneratedBridge {
        val prompt = buildString {
            appendLine("Create a memorable neural pathway connecting these two concepts so the learner never treats them as isolated facts.")
            appendLine("Concept A: $fromTitle" + if (fromSummary.isNotBlank()) " — $fromSummary" else "")
            appendLine("Concept B: $toTitle" + if (toSummary.isNotBlank()) " — $toSummary" else "")
            if (userContext.isNotBlank()) {
                appendLine("Learner focus or confusion: $userContext")
            }
            appendLine("Focus on WHY they connect, a vivid mental hook, and one active-recall question testing the bridge itself.")
        }

        val jsonRaw = runWithFallback(primaryBridgeModel, fallbackBridgeModel) { model ->
            streamToString(model, prompt)
        }
        if (jsonRaw.isBlank()) throw IllegalStateException("Gemini returned an empty bridge response.")
        val obj = JSONObject(jsonRaw)
        return GeneratedBridge(
            relationLabel = obj.optString("relationLabel", "connects to").trim().take(60),
            bridgeType = BridgeType.safeValueOf(obj.optString("bridgeType")),
            explanation = obj.optString("explanation", "").trim().take(1500),
            memoryHook = obj.optString("memoryHook", "").trim().take(320),
            recallQuestion = obj.optString("recallQuestion", "").trim().take(400),
        )
    }

    suspend fun suggestAnchors(
        isolatedFact: String,
        existingConcepts: List<Concept>,
    ): List<AnchorSuggestion> {
        val candidateList = existingConcepts.take(24).joinToString("\n") { c ->
            "- id=${c.id} | title=${c.title} | topic=${c.topic} | summary=${c.summary.take(120)}"
        }
        val prompt = buildString {
            appendLine("The learner is struggling to remember this isolated fact:")
            appendLine("\"$isolatedFact\"")
            appendLine()
            appendLine("Existing concepts already in the learner's brain map:")
            appendLine(candidateList)
            appendLine()
            appendLine("Pick up to 3 existing concepts from the list above that form the strongest, most memorable neural anchors for this isolated fact. Use the EXACT `targetConceptId` values shown.")
        }

        val jsonRaw = runWithFallback(primaryAnchorModel, fallbackAnchorModel) { model ->
            streamToString(model, prompt)
        }
        if (jsonRaw.isBlank()) throw IllegalStateException("Gemini returned empty anchor suggestions.")
        val root = JSONObject(jsonRaw)
        val array = root.optJSONArray("suggestions") ?: return emptyList()
        val validIds = existingConcepts.associateBy { it.id }
        val results = mutableListOf<AnchorSuggestion>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val targetId = item.optString("targetConceptId", "").trim()
            val matchedConcept = validIds[targetId] ?: continue
            results.add(
                AnchorSuggestion(
                    targetConceptId = matchedConcept.id,
                    targetTitle = matchedConcept.title,
                    relationLabel = item.optString("relationLabel", "anchors to").trim().take(60),
                    bridgeType = BridgeType.safeValueOf(item.optString("bridgeType")),
                    explanation = item.optString("explanation", "").trim().take(1500),
                    memoryHook = item.optString("memoryHook", "").trim().take(320),
                    recallQuestion = item.optString("recallQuestion", "").trim().take(400),
                )
            )
        }
        return results
    }

    suspend fun generateCluster(topic: String): GeneratedCluster {
        val prompt = buildString {
            appendLine("Build an interconnected 5-concept neural pathway starter map for the topic: \"$topic\".")
            appendLine("Position the 5 nodes naturally around the canvas (posX in 0.14..0.86, posY in 0.16..0.84) with clear separation so edges never crowd.")
            appendLine("Create 5 to 6 high-insight edges connecting these concepts so zero nodes are isolated. Use only the keys declared in `nodes` for `fromKey` and `toKey`.")
        }

        val jsonRaw = runWithFallback(primaryClusterModel, fallbackClusterModel) { model ->
            streamToString(model, prompt)
        }
        if (jsonRaw.isBlank()) throw IllegalStateException("Gemini returned an empty topic web.")
        val root = JSONObject(jsonRaw)
        val parsedTopic = root.optString("topic", topic).trim().ifBlank { topic }.take(48)
        val nodesArray = root.optJSONArray("nodes") ?: throw IllegalStateException("No nodes generated.")
        val edgesArray = root.optJSONArray("edges")

        val nodes = mutableListOf<ClusterNode>()
        for (i in 0 until nodesArray.length()) {
            val obj = nodesArray.optJSONObject(i) ?: continue
            val key = obj.optString("key", "n${i + 1}").trim()
            val title = obj.optString("title", "").trim().take(80)
            if (title.isEmpty()) continue
            nodes.add(
                ClusterNode(
                    key = key,
                    title = title,
                    summary = obj.optString("summary", "").trim().take(600),
                    mentalAnchor = obj.optString("mentalAnchor", "").trim().take(280),
                    posX = obj.optDouble("posX", 0.5).let { if (it.isNaN()) 0.5 else it.coerceIn(0.14, 0.86) },
                    posY = obj.optDouble("posY", 0.5).let { if (it.isNaN()) 0.5 else it.coerceIn(0.16, 0.84) },
                )
            )
        }

        val validKeys = nodes.map { it.key }.toSet()
        val edges = mutableListOf<ClusterEdge>()
        if (edgesArray != null) {
            for (i in 0 until edgesArray.length()) {
                val obj = edgesArray.optJSONObject(i) ?: continue
                val fromKey = obj.optString("fromKey", "").trim()
                val toKey = obj.optString("toKey", "").trim()
                if (fromKey in validKeys && toKey in validKeys && fromKey != toKey) {
                    edges.add(
                        ClusterEdge(
                            fromKey = fromKey,
                            toKey = toKey,
                            relationLabel = obj.optString("relationLabel", "connects to").trim().take(60),
                            bridgeType = BridgeType.safeValueOf(obj.optString("bridgeType")),
                            explanation = obj.optString("explanation", "").trim().take(1500),
                            memoryHook = obj.optString("memoryHook", "").trim().take(320),
                            recallQuestion = obj.optString("recallQuestion", "").trim().take(400),
                        )
                    )
                }
            }
        }
        return GeneratedCluster(topic = parsedTopic, nodes = nodes, edges = edges)
    }

    suspend fun streamFeynmanCoaching(
        fromTitle: String,
        toTitle: String,
        relationLabel: String,
        recallQuestion: String,
        onDelta: (String) -> Unit,
    ): String {
        val prompt = buildString {
            appendLine("The learner struggled to recall this neural pathway:")
            appendLine("$fromTitle —[$relationLabel]→ $toTitle")
            if (recallQuestion.isNotBlank()) appendLine("Recall question: $recallQuestion")
            appendLine("Give a punchy, memorable Feynman-style re-explanation (under 140 words) with an everyday visual analogy and a quick 2-word mental trigger they can keep in their head.")
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamCoachReply(
        recentHistory: List<CoachMessage>,
        userMessage: String,
        graphContextSummary: String,
        onDelta: (String) -> Unit,
    ): String {
        val historyContent = mutableListOf<Content>()
        if (graphContextSummary.isNotBlank()) {
            historyContent.add(
                content("user") { text("Here is a snapshot of my current neural map for context:\n$graphContextSummary") }
            )
            historyContent.add(
                content("model") { text("Got it — I can see your concepts, connections, and isolated facts. Ask me what to connect next!") }
            )
        }
        recentHistory.takeLast(10).forEach { msg ->
            historyContent.add(
                content(if (msg.isFromModel) "model" else "user") { text(msg.content) }
            )
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = historyContent)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
