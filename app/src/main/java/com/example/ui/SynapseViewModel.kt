package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTaskState
import com.example.data.AnchorSuggestion
import com.example.data.AppTab
import com.example.data.BridgeType
import com.example.data.CoachMessage
import com.example.data.Concept
import com.example.data.Connection
import com.example.data.GeminiPathwayEngine
import com.example.data.GeneratedBridge
import com.example.data.GeneratedCluster
import com.example.data.GraphStats
import com.example.data.SynapseRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SynapseViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class SynapseViewModel(
    private val repository: SynapseRepository,
    private val aiEngine: GeminiPathwayEngine,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.ATLAS)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedTopic = MutableStateFlow("All")
    val selectedTopic: StateFlow<String> = _selectedTopic.asStateFlow()

    private val _selectedConceptId = MutableStateFlow<String?>(null)
    val selectedConceptId: StateFlow<String?> = _selectedConceptId.asStateFlow()

    private val _bridgePrefillFromId = MutableStateFlow<String?>(null)
    val bridgePrefillFromId: StateFlow<String?> = _bridgePrefillFromId.asStateFlow()

    private val _bridgeSubTab = MutableStateFlow(0)
    val bridgeSubTab: StateFlow<Int> = _bridgeSubTab.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    // Two-tier Flow error unwrapping for snapshots()
    val conceptsState: StateFlow<UiState<List<Concept>>> = repository.observeConcepts(currentUserId)
        .map<List<Concept>, UiState<List<Concept>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing concepts", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load concepts."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val connectionsState: StateFlow<UiState<List<Connection>>> =
        repository.observeConnections(currentUserId)
            .map<List<Connection>, UiState<List<Connection>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing connections", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load pathways."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val coachMessagesState: StateFlow<UiState<List<CoachMessage>>> =
        repository.observeCoachMessages(currentUserId)
            .map<List<CoachMessage>, UiState<List<CoachMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing coach messages", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load coach history."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val graphStats: StateFlow<GraphStats> = combine(conceptsState, connectionsState) { cState, eState ->
        val concepts = (cState as? UiState.Success)?.data.orEmpty()
        val connections = (eState as? UiState.Success)?.data.orEmpty()
        val connectedIds = buildSet {
            connections.forEach {
                add(it.fromConceptId)
                add(it.toConceptId)
            }
        }
        val isolated = concepts.count { it.id !in connectedIds }
        val strong = connections.count { it.strength >= 4L }
        val avg = if (connections.isNotEmpty()) {
            connections.map { it.strength.toFloat() }.average().toFloat()
        } else 0f
        GraphStats(
            totalConcepts = concepts.size,
            totalConnections = connections.size,
            isolatedCount = isolated,
            strongPathways = strong,
            averageStrength = avg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GraphStats())

    // AI generation states
    private val _bridgeState = MutableStateFlow<AiTaskState<GeneratedBridge>>(AiTaskState.Idle)
    val bridgeState: StateFlow<AiTaskState<GeneratedBridge>> = _bridgeState.asStateFlow()

    private val _anchorState = MutableStateFlow<AiTaskState<List<AnchorSuggestion>>>(AiTaskState.Idle)
    val anchorState: StateFlow<AiTaskState<List<AnchorSuggestion>>> = _anchorState.asStateFlow()

    private val _clusterState = MutableStateFlow<AiTaskState<GeneratedCluster>>(AiTaskState.Idle)
    val clusterState: StateFlow<AiTaskState<GeneratedCluster>> = _clusterState.asStateFlow()

    private val _feynmanHint = MutableStateFlow<String?>(null)
    val feynmanHint: StateFlow<String?> = _feynmanHint.asStateFlow()

    private val _feynmanLoading = MutableStateFlow(false)
    val feynmanLoading: StateFlow<Boolean> = _feynmanLoading.asStateFlow()

    private val _feynmanError = MutableStateFlow<String?>(null)
    val feynmanError: StateFlow<String?> = _feynmanError.asStateFlow()

    private val _coachStreaming = MutableStateFlow<String?>(null)
    val coachStreaming: StateFlow<String?> = _coachStreaming.asStateFlow()

    private val _coachSending = MutableStateFlow(false)
    val coachSending: StateFlow<Boolean> = _coachSending.asStateFlow()

    private val _coachError = MutableStateFlow<String?>(null)
    val coachError: StateFlow<String?> = _coachError.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectTopic(topic: String) {
        _selectedTopic.value = topic
    }

    fun selectConcept(id: String?) {
        _selectedConceptId.value = id
    }

    fun openBridgeForConcept(conceptId: String) {
        _bridgePrefillFromId.value = conceptId
        _bridgeSubTab.value = 0
        _selectedTab.value = AppTab.BRIDGE
    }

    fun openTopicWebBuilder() {
        _bridgeSubTab.value = 2
        _selectedTab.value = AppTab.BRIDGE
    }

    fun setBridgeSubTab(index: Int) {
        _bridgeSubTab.value = index
    }

    fun clearBridgeResult() {
        _bridgeState.value = AiTaskState.Idle
    }

    fun clearAnchorResult() {
        _anchorState.value = AiTaskState.Idle
    }

    fun clearClusterResult() {
        _clusterState.value = AiTaskState.Idle
    }

    fun clearFeynmanHint() {
        _feynmanHint.value = null
        _feynmanError.value = null
    }

    private fun currentConcepts(): List<Concept> =
        (conceptsState.value as? UiState.Success)?.data.orEmpty()

    private fun currentConnections(): List<Connection> =
        (connectionsState.value as? UiState.Success)?.data.orEmpty()

    fun addConcept(
        title: String,
        summary: String,
        topic: String,
        mentalAnchor: String,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addConcept(
                userId = currentUserId,
                title = title,
                summary = summary,
                topic = topic,
                mentalAnchor = mentalAnchor,
                existingCount = currentConcepts().size,
            )
            _isSaving.value = false
            result.onSuccess { newId ->
                _selectedConceptId.value = newId
                _toastMessages.tryEmit("Added \"$title\" to your atlas")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't add concept")
            }
        }
    }

    fun updateConcept(
        conceptId: String,
        title: String,
        summary: String,
        topic: String,
        mentalAnchor: String,
        masteryLevel: Long,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateConcept(
                userId = currentUserId,
                conceptId = conceptId,
                title = title,
                summary = summary,
                topic = topic,
                mentalAnchor = mentalAnchor,
                masteryLevel = masteryLevel,
            )
            _isSaving.value = false
            result.onSuccess {
                _toastMessages.tryEmit("Updated concept")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't update concept")
            }
        }
    }

    fun saveConceptPosition(conceptId: String, posX: Double, posY: Double) {
        viewModelScope.launch {
            repository.updateConceptPosition(currentUserId, conceptId, posX, posY)
        }
    }

    fun deleteConcept(conceptId: String) {
        viewModelScope.launch {
            val attached = currentConnections()
                .filter { it.fromConceptId == conceptId || it.toConceptId == conceptId }
                .map { it.id }
            val result = repository.deleteConcept(currentUserId, conceptId, attached)
            result.onSuccess {
                if (_selectedConceptId.value == conceptId) _selectedConceptId.value = null
                _toastMessages.tryEmit("Removed concept and linked pathways")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't delete concept")
            }
        }
    }

    fun forgeBridge(fromConcept: Concept, toConcept: Concept, focusNote: String) {
        viewModelScope.launch {
            _bridgeState.value = AiTaskState.Loading
            try {
                val bridge = aiEngine.generateBridge(
                    fromTitle = fromConcept.title,
                    fromSummary = fromConcept.summary,
                    toTitle = toConcept.title,
                    toSummary = toConcept.summary,
                    userContext = focusNote.trim(),
                )
                _bridgeState.value = AiTaskState.Success(bridge)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Bridge generation timed out", e)
                _bridgeState.value = AiTaskState.Error("Gemini timed out while building this bridge. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bridge generation failed", e)
                _bridgeState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to synthesize bridge.")
            }
        }
    }

    fun saveGeneratedBridge(
        fromConceptId: String,
        toConceptId: String,
        bridge: GeneratedBridge,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addConnection(
                userId = currentUserId,
                fromConceptId = fromConceptId,
                toConceptId = toConceptId,
                relationLabel = bridge.relationLabel,
                bridgeType = bridge.bridgeType,
                explanation = bridge.explanation,
                memoryHook = bridge.memoryHook,
                recallQuestion = bridge.recallQuestion,
                aiGenerated = true,
            )
            _isSaving.value = false
            result.onSuccess {
                _bridgeState.value = AiTaskState.Idle
                _toastMessages.tryEmit("Pathway saved to your neural atlas")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't save pathway")
            }
        }
    }

    fun saveManualConnection(
        fromConceptId: String,
        toConceptId: String,
        relationLabel: String,
        bridgeType: BridgeType,
        explanation: String,
        memoryHook: String,
        recallQuestion: String,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addConnection(
                userId = currentUserId,
                fromConceptId = fromConceptId,
                toConceptId = toConceptId,
                relationLabel = relationLabel,
                bridgeType = bridgeType,
                explanation = explanation,
                memoryHook = memoryHook,
                recallQuestion = recallQuestion,
                aiGenerated = false,
            )
            _isSaving.value = false
            result.onSuccess {
                _toastMessages.tryEmit("Manual bridge added")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't add bridge")
            }
        }
    }

    fun updateConnection(
        connectionId: String,
        relationLabel: String,
        bridgeType: BridgeType,
        explanation: String,
        memoryHook: String,
        recallQuestion: String,
    ) {
        viewModelScope.launch {
            val result = repository.updateConnectionContent(
                userId = currentUserId,
                connectionId = connectionId,
                relationLabel = relationLabel,
                bridgeType = bridgeType,
                explanation = explanation,
                memoryHook = memoryHook,
                recallQuestion = recallQuestion,
            )
            result.onSuccess {
                _toastMessages.tryEmit("Updated pathway")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't update pathway")
            }
        }
    }

    fun deleteConnection(connectionId: String) {
        viewModelScope.launch {
            val result = repository.deleteConnection(currentUserId, connectionId)
            result.onSuccess {
                _toastMessages.tryEmit("Deleted pathway")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't delete pathway")
            }
        }
    }

    fun suggestAnchorsForFact(isolatedFact: String) {
        val concepts = currentConcepts()
        if (concepts.isEmpty()) {
            _anchorState.value = AiTaskState.Error("Add at least one concept (or build a Topic Web) first so Gemini has anchors to connect to.")
            return
        }
        viewModelScope.launch {
            _anchorState.value = AiTaskState.Loading
            try {
                val suggestions = aiEngine.suggestAnchors(isolatedFact.trim(), concepts)
                if (suggestions.isEmpty()) {
                    _anchorState.value = AiTaskState.Error("No strong anchors matched. Try adding a related concept first.")
                } else {
                    _anchorState.value = AiTaskState.Success(suggestions)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Anchor suggestion timed out", e)
                _anchorState.value = AiTaskState.Error("Gemini timed out finding anchors. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Anchor suggestion failed", e)
                _anchorState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to suggest anchors.")
            }
        }
    }

    fun acceptAnchorSuggestion(
        newConceptTitle: String,
        newConceptSummary: String,
        topic: String,
        suggestion: AnchorSuggestion,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveConceptWithAnchor(
                userId = currentUserId,
                title = newConceptTitle,
                summary = newConceptSummary,
                topic = topic,
                mentalAnchor = suggestion.memoryHook,
                anchorTargetId = suggestion.targetConceptId,
                suggestion = suggestion,
                existingCount = currentConcepts().size,
            )
            _isSaving.value = false
            result.onSuccess { newId ->
                _selectedConceptId.value = newId
                _anchorState.value = AiTaskState.Idle
                _toastMessages.tryEmit("Anchored to ${suggestion.targetTitle}")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't anchor fact")
            }
        }
    }

    fun generateTopicCluster(topic: String) {
        viewModelScope.launch {
            _clusterState.value = AiTaskState.Loading
            try {
                val cluster = aiEngine.generateCluster(topic.trim())
                _clusterState.value = AiTaskState.Success(cluster)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Topic cluster generation timed out", e)
                _clusterState.value = AiTaskState.Error("Gemini timed out generating your web. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Topic cluster generation failed", e)
                _clusterState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to build topic web.")
            }
        }
    }

    fun saveCluster(cluster: GeneratedCluster) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveClusterAtomic(currentUserId, cluster)
            _isSaving.value = false
            result.onSuccess { count ->
                _clusterState.value = AiTaskState.Idle
                _selectedTopic.value = cluster.topic
                _selectedTab.value = AppTab.ATLAS
                _toastMessages.tryEmit("Added $count connected concepts for ${cluster.topic}")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't save topic web")
            }
        }
    }

    fun ratePathwayRecall(connection: Connection, newStrength: Long) {
        viewModelScope.launch {
            val result = repository.updateConnectionReview(
                userId = currentUserId,
                connectionId = connection.id,
                newStrength = newStrength.coerceIn(1L, 5L),
                newReviewCount = connection.reviewCount + 1L,
            )
            result.onSuccess {
                val label = when {
                    newStrength >= 4L -> "Pathway myelinated!"
                    newStrength >= 2L -> "Bridge growing stronger"
                    else -> "Marked for reinforcement"
                }
                _toastMessages.tryEmit(label)
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Couldn't record review")
            }
        }
    }

    fun requestFeynmanCoaching(connection: Connection, fromTitle: String, toTitle: String) {
        viewModelScope.launch {
            _feynmanLoading.value = true
            _feynmanError.value = null
            _feynmanHint.value = ""
            try {
                val finalText = aiEngine.streamFeynmanCoaching(
                    fromTitle = fromTitle,
                    toTitle = toTitle,
                    relationLabel = connection.relationLabel,
                    recallQuestion = connection.recallQuestion,
                ) { partial ->
                    _feynmanHint.value = partial
                }
                if (finalText.isBlank()) {
                    _feynmanHint.value = null
                    _feynmanError.value = "Gemini returned an empty coaching tip."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Feynman coaching timed out", e)
                _feynmanHint.value = null
                _feynmanError.value = "Coaching timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Feynman coaching failed", e)
                _feynmanHint.value = null
                _feynmanError.value = e.localizedMessage ?: "Failed to generate coaching tip."
            } finally {
                _feynmanLoading.value = false
            }
        }
    }

    fun sendCoachMessage(userMessage: String) {
        val clean = userMessage.trim()
        if (clean.isEmpty() || _coachSending.value) return
        viewModelScope.launch {
            _coachSending.value = true
            _coachError.value = null
            _coachStreaming.value = ""

            val saveUserResult = repository.addCoachMessage(currentUserId, "USER", clean)
            if (saveUserResult.isFailure) {
                _coachSending.value = false
                _coachStreaming.value = null
                _coachError.value = saveUserResult.exceptionOrNull()?.localizedMessage
                    ?: "Couldn't send message."
                return@launch
            }

            try {
                val concepts = currentConcepts()
                val connections = currentConnections()
                val connectedIds = buildSet {
                    connections.forEach { add(it.fromConceptId); add(it.toConceptId) }
                }
                val isolatedTitles = concepts.filter { it.id !in connectedIds }.map { it.title }
                val conceptMap = concepts.associateBy { it.id }
                val graphSummary = buildString {
                    appendLine("Total concepts: ${concepts.size}, Total pathways: ${connections.size}")
                    if (concepts.isNotEmpty()) {
                        appendLine("Concepts: " + concepts.take(20).joinToString(", ") { "${it.title} (${it.topic})" })
                    }
                    if (isolatedTitles.isNotEmpty()) {
                        appendLine("Isolated facts needing links: " + isolatedTitles.take(10).joinToString(", "))
                    }
                    if (connections.isNotEmpty()) {
                        val links = connections.take(12).mapNotNull { conn ->
                            val a = conceptMap[conn.fromConceptId]?.title ?: return@mapNotNull null
                            val b = conceptMap[conn.toConceptId]?.title ?: return@mapNotNull null
                            "$a --[${conn.relationLabel}]--> $b (strength ${conn.strength}/5)"
                        }
                        if (links.isNotEmpty()) appendLine("Existing pathways: " + links.joinToString("; "))
                    }
                }

                val history = (coachMessagesState.value as? UiState.Success)?.data.orEmpty()
                val reply = aiEngine.streamCoachReply(
                    recentHistory = history,
                    userMessage = clean,
                    graphContextSummary = graphSummary,
                ) { partial ->
                    _coachStreaming.value = partial
                }

                if (reply.isNotBlank()) {
                    repository.addCoachMessage(currentUserId, "MODEL", reply)
                } else {
                    _coachError.value = "Gemini returned an empty reply."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach chat timed out", e)
                _coachError.value = "Coach timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach chat failed", e)
                _coachError.value = e.localizedMessage ?: "Failed to get response from Gemini Coach."
            } finally {
                _coachStreaming.value = null
                _coachSending.value = false
            }
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch {
            val ids = (coachMessagesState.value as? UiState.Success)?.data.orEmpty().map { it.id }
            repository.clearCoachHistory(currentUserId, ids)
                .onSuccess { _toastMessages.tryEmit("Cleared coach conversation") }
                .onFailure { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to clear chat") }
        }
    }
}
