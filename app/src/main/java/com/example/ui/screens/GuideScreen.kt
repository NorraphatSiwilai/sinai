package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BridgeType
import com.example.data.CoachMessage
import com.example.data.Concept
import com.example.data.Connection
import com.example.data.UiState
import com.example.ui.components.AddOrEditConceptDialog
import com.example.ui.components.BridgeTypeBadge
import com.example.ui.components.EditConnectionDialog
import com.example.ui.components.StrengthDots
import com.example.ui.theme.LocalSynapseAccents

@Composable
fun GuideScreen(
    userEmail: String?,
    conceptsState: UiState<List<Concept>>,
    connectionsState: UiState<List<Connection>>,
    coachMessagesState: UiState<List<CoachMessage>>,
    coachStreaming: String?,
    coachSending: Boolean,
    coachError: String?,
    onSendCoachMessage: (String) -> Unit,
    onClearCoachHistory: () -> Unit,
    onUpdateConcept: (id: String, title: String, summary: String, topic: String, anchor: String, mastery: Long) -> Unit,
    onUpdateConnection: (id: String, relationLabel: String, bridgeType: BridgeType, explanation: String, memoryHook: String, recallQuestion: String) -> Unit,
    onDeleteConnection: (id: String) -> Unit,
    onJumpToBridge: (conceptId: String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableIntStateOf(0) }
    val concepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val connections = (connectionsState as? UiState.Success)?.data.orEmpty()
    val coachMessages = (coachMessagesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 16.dp),
    ) {
        val isDesktopLayout = maxWidth >= 840.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isDesktopLayout) Modifier else Modifier.widthIn(max = 640.dp))
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isDesktopLayout -> "Coach & Library"
                                mode == 0 -> "Gemini Coach"
                                else -> "Pathway Library"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!isDesktopLayout) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val tabs = listOf("Gemini Coach", "Library")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        tabs.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = mode == idx,
                                onClick = { mode = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                                modifier = Modifier.testTag("guide_tab_$idx"),
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isDesktopLayout) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    CoachChatSection(
                        messages = coachMessages,
                        streamingText = coachStreaming,
                        isSending = coachSending,
                        errorMessage = coachError,
                        onSend = onSendCoachMessage,
                        onClear = onClearCoachHistory,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LibrarySection(
                        concepts = concepts,
                        connections = connections,
                        onUpdateConcept = onUpdateConcept,
                        onUpdateConnection = onUpdateConnection,
                        onDeleteConnection = onDeleteConnection,
                        onJumpToBridge = onJumpToBridge,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else if (mode == 0) {
                CoachChatSection(
                    messages = coachMessages,
                    streamingText = coachStreaming,
                    isSending = coachSending,
                    errorMessage = coachError,
                    onSend = onSendCoachMessage,
                    onClear = onClearCoachHistory,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            } else {
                LibrarySection(
                    concepts = concepts,
                    connections = connections,
                    onUpdateConcept = onUpdateConcept,
                    onUpdateConnection = onUpdateConnection,
                    onDeleteConnection = onDeleteConnection,
                    onJumpToBridge = onJumpToBridge,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
        }
    }
}

@Composable
private fun CoachChatSection(
    messages: List<CoachMessage>,
    streamingText: String?,
    isSending: Boolean,
    errorMessage: String?,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "Which isolated facts should I connect first?",
        "Give me a memory palace analogy for my map",
        "Quiz me on my weakest pathway",
    )

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Column(modifier = modifier.padding(horizontal = 20.dp)) {
        if (messages.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClear) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear chat")
                }
            }
        }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = accents.aiContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(accents.aiSpark.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accents.aiSpark,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "Your Neural Coach",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Text(
                                text = "I read your live Atlas — including isolated facts and weak links — so I can tell you exactly what your brain should connect next.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            quickPrompts.forEach { prompt ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSend(prompt) },
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.sender}_${it.hashCode()}" } }) { msg ->
                ChatBubble(
                    text = msg.content,
                    isModel = msg.isFromModel,
                )
            }

            if (streamingText != null) {
                item(key = "streaming_reply") {
                    ChatBubble(
                        text = streamingText.ifEmpty { "Thinking through your pathways..." },
                        isModel = true,
                        isStreaming = streamingText.isEmpty(),
                    )
                }
            }
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accents.isolatedContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = accents.isolatedFact,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 1500) draft = it },
                placeholder = { Text("Ask what to connect next...") },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("coach_message_input"),
            )
            FilledIconButton(
                onClick = {
                    val toSend = draft
                    draft = ""
                    onSend(toSend)
                },
                enabled = draft.isNotBlank() && !isSending,
                modifier = Modifier.testTag("send_coach_message_button"),
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    text: String,
    isModel: Boolean,
    isStreaming: Boolean = false,
) {
    val accents = LocalSynapseAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isModel) Arrangement.Start else Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isModel) 4.dp else 18.dp,
                bottomEnd = if (isModel) 18.dp else 4.dp,
            ),
            color = if (isModel) MaterialTheme.colorScheme.surface else accents.strongContainer,
            border = if (isModel) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isStreaming) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isModel) MaterialTheme.colorScheme.onSurface else accents.strongPathway,
                )
            }
        }
    }
}

@Composable
private fun LibrarySection(
    concepts: List<Concept>,
    connections: List<Connection>,
    onUpdateConcept: (id: String, title: String, summary: String, topic: String, anchor: String, mastery: Long) -> Unit,
    onUpdateConnection: (id: String, relationLabel: String, bridgeType: BridgeType, explanation: String, memoryHook: String, recallQuestion: String) -> Unit,
    onDeleteConnection: (id: String) -> Unit,
    onJumpToBridge: (conceptId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    var query by remember { mutableStateOf("") }
    var editingConcept by remember { mutableStateOf<Concept?>(null) }
    var editingConnection by remember { mutableStateOf<Connection?>(null) }

    val conceptMap = remember(concepts) { concepts.associateBy { it.id } }
    val degreeMap = remember(connections) {
        val map = mutableMapOf<String, Int>()
        connections.forEach {
            map[it.fromConceptId] = (map[it.fromConceptId] ?: 0) + 1
            map[it.toConceptId] = (map[it.toConceptId] ?: 0) + 1
        }
        map
    }

    val filteredConcepts = remember(concepts, query) {
        if (query.isBlank()) concepts
        else concepts.filter {
            it.title.contains(query, true) ||
                it.topic.contains(query, true) ||
                it.summary.contains(query, true)
        }
    }
    val filteredConnections = remember(connections, conceptMap, query) {
        if (query.isBlank()) connections
        else connections.filter {
            val a = conceptMap[it.fromConceptId]?.title.orEmpty()
            val b = conceptMap[it.toConceptId]?.title.orEmpty()
            a.contains(query, true) || b.contains(query, true) || it.relationLabel.contains(query, true)
        }
    }

    Column(modifier = modifier.padding(horizontal = 20.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search concepts or pathways") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("library_search_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier.weight(1f),
        ) {
            item {
                Text(
                    text = "CONCEPTS (${filteredConcepts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(filteredConcepts, key = { "c_${it.id}" }) { concept ->
                val degree = degreeMap[concept.id] ?: 0
                val isIsolated = degree == 0
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isIsolated) accents.isolatedFact.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingConcept = concept }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = concept.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isIsolated) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = accents.isolatedContainer,
                                    ) {
                                        Text(
                                            text = "SOLO",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accents.isolatedFact,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${concept.topic} • $degree link${if (degree == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isIsolated) {
                            TextButton(onClick = { onJumpToBridge(concept.id) }) {
                                Text("Bridge")
                            }
                        } else {
                            IconButton(onClick = { editingConcept = concept }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${concept.title}")
                            }
                        }
                    }
                }
            }

            if (filteredConnections.isNotEmpty()) {
                item {
                    Text(
                        text = "PATHWAYS (${filteredConnections.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                items(filteredConnections, key = { "e_${it.id}" }) { conn ->
                    val fromTitle = conceptMap[conn.fromConceptId]?.title ?: "Concept"
                    val toTitle = conceptMap[conn.toConceptId]?.title ?: "Concept"
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingConnection = conn },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                BridgeTypeBadge(conn.parsedBridgeType)
                                StrengthDots(conn.strength)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = accents.activeBridge,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "$fromTitle → $toTitle",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = conn.relationLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    editingConcept?.let { target ->
        AddOrEditConceptDialog(
            existing = target,
            onDismiss = { editingConcept = null },
            onSave = { title, summary, topic, anchor, mastery ->
                onUpdateConcept(target.id, title, summary, topic, anchor, mastery)
            },
        )
    }

    editingConnection?.let { target ->
        EditConnectionDialog(
            connection = target,
            fromTitle = conceptMap[target.fromConceptId]?.title ?: "Concept A",
            toTitle = conceptMap[target.toConceptId]?.title ?: "Concept B",
            onDismiss = { editingConnection = null },
            onSave = { rel, type, exp, hook, q ->
                onUpdateConnection(target.id, rel, type, exp, hook, q)
            },
            onDelete = { onDeleteConnection(target.id) },
        )
    }
}
