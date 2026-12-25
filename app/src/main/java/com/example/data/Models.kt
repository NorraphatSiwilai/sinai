package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BridgeType(val label: String, val hint: String) {
    ANALOGY("Analogy", "Structural mirror"),
    CAUSE_EFFECT("Cause & Effect", "Drives or triggers"),
    CONTRAST("Contrast", "Key difference"),
    HIERARCHY("Hierarchy", "Part of a system"),
    APPLICATION("Application", "Used in practice"),
    HISTORICAL("Sequence", "Leads over time");

    companion object {
        fun safeValueOf(raw: String?): BridgeType =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: ANALOGY
    }
}

@Keep
@IgnoreExtraProperties
data class Concept(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val topic: String = "General",
    val mentalAnchor: String = "",
    val posX: Double = 0.5,
    val posY: Double = 0.5,
    val masteryLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Connection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromConceptId: String = "",
    val toConceptId: String = "",
    val relationLabel: String = "",
    val bridgeType: String = BridgeType.ANALOGY.name,
    val explanation: String = "",
    val memoryHook: String = "",
    val recallQuestion: String = "",
    val strength: Long = 1L,
    val reviewCount: Long = 0L,
    val aiGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val lastReviewedAt: Timestamp? = null,
) {
    val parsedBridgeType: BridgeType
        get() = BridgeType.safeValueOf(bridgeType)
}

@Keep
@IgnoreExtraProperties
data class CoachMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val isFromModel: Boolean
        get() = sender == "MODEL"
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class GraphStats(
    val totalConcepts: Int = 0,
    val totalConnections: Int = 0,
    val isolatedCount: Int = 0,
    val strongPathways: Int = 0,
    val averageStrength: Float = 0f,
)

data class GeneratedBridge(
    val relationLabel: String,
    val bridgeType: BridgeType,
    val explanation: String,
    val memoryHook: String,
    val recallQuestion: String,
)

data class AnchorSuggestion(
    val targetConceptId: String,
    val targetTitle: String,
    val relationLabel: String,
    val bridgeType: BridgeType,
    val explanation: String,
    val memoryHook: String,
    val recallQuestion: String,
)

data class ClusterNode(
    val key: String,
    val title: String,
    val summary: String,
    val mentalAnchor: String,
    val posX: Double,
    val posY: Double,
)

data class ClusterEdge(
    val fromKey: String,
    val toKey: String,
    val relationLabel: String,
    val bridgeType: BridgeType,
    val explanation: String,
    val memoryHook: String,
    val recallQuestion: String,
)

data class GeneratedCluster(
    val topic: String,
    val nodes: List<ClusterNode>,
    val edges: List<ClusterEdge>,
)

enum class AppTab(val label: String) {
    ATLAS("Atlas"),
    BRIDGE("Bridge"),
    RECALL("Recall"),
    GUIDE("Guide"),
}
