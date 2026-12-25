package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiTaskState
import com.example.data.AnchorSuggestion
import com.example.data.Concept
import com.example.data.GeneratedBridge
import com.example.data.GeneratedCluster
import com.example.data.UiState
import com.example.ui.components.BridgeTypeBadge
import com.example.ui.theme.LocalSynapseAccents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgeScreen(
    conceptsState: UiState<List<Concept>>,
    subTab: Int,
    prefillFromId: String?,
    bridgeState: AiTaskState<GeneratedBridge>,
    anchorState: AiTaskState<List<AnchorSuggestion>>,
    clusterState: AiTaskState<GeneratedCluster>,
    isSaving: Boolean,
    onSelectSubTab: (Int) -> Unit,
    onForgeBridge: (from: Concept, to: Concept, focusNote: String) -> Unit,
    onSaveBridge: (fromId: String, toId: String, bridge: GeneratedBridge) -> Unit,
    onClearBridge: () -> Unit,
    onSuggestAnchors: (fact: String) -> Unit,
    onAcceptAnchor: (title: String, summary: String, topic: String, suggestion: AnchorSuggestion) -> Unit,
    onClearAnchors: () -> Unit,
    onGenerateCluster: (topic: String) -> Unit,
    onSaveCluster: (cluster: GeneratedCluster) -> Unit,
    onClearCluster: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val concepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val accents = LocalSynapseAccents.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
        ) {
            Text(
                text = "Pathway Bridge",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ask Gemini to connect ideas into memorable mental models.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            val tabs = listOf("Connect", "Anchor Fact", "Topic Web")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = subTab == index,
                        onClick = { onSelectSubTab(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier.testTag("bridge_tab_$index"),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (subTab) {
                0 -> ConnectTwoSection(
                    concepts = concepts,
                    prefillFromId = prefillFromId,
                    bridgeState = bridgeState,
                    isSaving = isSaving,
                    onForge = onForgeBridge,
                    onSave = onSaveBridge,
                    onClear = onClearBridge,
                    onJumpToWeb = { onSelectSubTab(2) },
                )

                1 -> AnchorFactSection(
                    concepts = concepts,
                    anchorState = anchorState,
                    isSaving = isSaving,
                    onSuggest = onSuggestAnchors,
                    onAccept = onAcceptAnchor,
                    onClear = onClearAnchors,
                    onJumpToWeb = { onSelectSubTab(2) },
                )

                else -> TopicWebSection(
                    clusterState = clusterState,
                    isSaving = isSaving,
                    onGenerate = onGenerateCluster,
                    onSaveCluster = onSaveCluster,
                    onClear = onClearCluster,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = accents.aiContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = accents.aiSpark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tip: Strong memories come from relationships — always ask \"why does A trigger or resemble B?\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectTwoSection(
    concepts: List<Concept>,
    prefillFromId: String?,
    bridgeState: AiTaskState<GeneratedBridge>,
    isSaving: Boolean,
    onForge: (from: Concept, to: Concept, focusNote: String) -> Unit,
    onSave: (fromId: String, toId: String, bridge: GeneratedBridge) -> Unit,
    onClear: () -> Unit,
    onJumpToWeb: () -> Unit,
) {
    val accents = LocalSynapseAccents.current
    var fromConcept by remember(concepts) { mutableStateOf<Concept?>(concepts.firstOrNull()) }
    var toConcept by remember(concepts) { mutableStateOf<Concept?>(concepts.getOrNull(1)) }
    var focusNote by remember { mutableStateOf("") }

    LaunchedEffect(prefillFromId, concepts) {
        if (prefillFromId != null) {
            val picked = concepts.firstOrNull { it.id == prefillFromId }
            if (picked != null) {
                fromConcept = picked
                if (toConcept == null || toConcept?.id == picked.id) {
                    toConcept = concepts.firstOrNull { it.id != picked.id }
                }
            }
        }
    }

    if (concepts.size < 2) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.Hub, contentDescription = null, tint = accents.activeBridge, modifier = Modifier.size(34.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Need at least 2 concepts", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Build a 5-concept Topic Web with Gemini in seconds, or add two nodes on the Atlas first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onJumpToWeb) {
                    Text("Open Topic Web Builder")
                }
            }
        }
        return
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ConceptDropdown(
                label = "Concept A",
                selected = fromConcept,
                options = concepts,
                onSelect = {
                    fromConcept = it
                    onClear()
                },
            )
            ConceptDropdown(
                label = "Concept B",
                selected = toConcept,
                options = concepts.filter { it.id != fromConcept?.id },
                onSelect = {
                    toConcept = it
                    onClear()
                },
            )
            OutlinedTextField(
                value = focusNote,
                onValueChange = { if (it.length <= 240) focusNote = it },
                label = { Text("Optional focus or confusion") },
                placeholder = { Text("e.g., I mix these two up during exams") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            val canForge = fromConcept != null && toConcept != null && fromConcept?.id != toConcept?.id
            Button(
                onClick = {
                    val a = fromConcept ?: return@Button
                    val b = toConcept ?: return@Button
                    onForge(a, b, focusNote)
                },
                enabled = canForge && bridgeState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("forge_bridge_button"),
            ) {
                if (bridgeState is AiTaskState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Forging neural bridge...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Synthesize Pathway")
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    when (bridgeState) {
        is AiTaskState.Error -> {
            ErrorCard(message = bridgeState.message, onRetry = {
                val a = fromConcept
                val b = toConcept
                if (a != null && b != null) onForge(a, b, focusNote)
            })
        }

        is AiTaskState.Success -> {
            val bridge = bridgeState.data
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accents.strongPathway.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generated_bridge_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BridgeTypeBadge(bridge.bridgeType)
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = accents.strongPathway)
                    }
                    Text(
                        text = "${fromConcept?.title.orEmpty()}  →  ${bridge.relationLabel}  →  ${toConcept?.title.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = bridge.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (bridge.memoryHook.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accents.strongContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("BRAIN ANCHOR", style = MaterialTheme.typography.labelSmall, color = accents.strongPathway)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(bridge.memoryHook, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                    }
                    if (bridge.recallQuestion.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accents.activeContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("RECALL PROMPT", style = MaterialTheme.typography.labelSmall, color = accents.activeBridge)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(bridge.recallQuestion, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val a = fromConcept ?: return@Button
                                val b = toConcept ?: return@Button
                                onSave(a.id, b.id, bridge)
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_generated_bridge_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSaving) "Saving..." else "Save to Atlas")
                        }
                        OutlinedButton(onClick = onClear, shape = RoundedCornerShape(12.dp)) {
                            Text("Discard")
                        }
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun AnchorFactSection(
    concepts: List<Concept>,
    anchorState: AiTaskState<List<AnchorSuggestion>>,
    isSaving: Boolean,
    onSuggest: (fact: String) -> Unit,
    onAccept: (title: String, summary: String, topic: String, suggestion: AnchorSuggestion) -> Unit,
    onClear: () -> Unit,
    onJumpToWeb: () -> Unit,
) {
    val accents = LocalSynapseAccents.current
    var newTitle by remember { mutableStateOf("") }
    var newTopic by remember { mutableStateOf(concepts.firstOrNull()?.topic ?: "General") }
    var isolatedFact by remember { mutableStateOf("") }

    if (concepts.isEmpty()) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.Anchor, contentDescription = null, tint = accents.activeBridge, modifier = Modifier.size(34.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Build your base anchors first", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Once you have a few concepts in your Atlas, paste any tricky fact here and Gemini will find the best brain anchors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onJumpToWeb) {
                    Text("Create a Topic Web")
                }
            }
        }
        return
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = newTitle,
                onValueChange = { if (it.length <= 80) newTitle = it },
                label = { Text("Short concept name") },
                placeholder = { Text("e.g., Myelin Sheath") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newTopic,
                onValueChange = { if (it.length <= 48) newTopic = it },
                label = { Text("Topic") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = isolatedFact,
                onValueChange = { if (it.length <= 500) isolatedFact = it },
                label = { Text("Fact you keep forgetting") },
                placeholder = { Text("Paste the isolated fact or definition here...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("isolated_fact_input"),
            )
            Button(
                onClick = { onSuggest(isolatedFact.ifBlank { newTitle }) },
                enabled = (isolatedFact.isNotBlank() || newTitle.isNotBlank()) && anchorState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("find_anchors_button"),
            ) {
                if (anchorState is AiTaskState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Scanning your atlas...")
                } else {
                    Icon(Icons.Rounded.Anchor, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Find Best Mental Anchors")
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    when (anchorState) {
        is AiTaskState.Error -> {
            ErrorCard(anchorState.message) { onSuggest(isolatedFact.ifBlank { newTitle }) }
        }

        is AiTaskState.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RECOMMENDED ANCHORS",
                        style = MaterialTheme.typography.labelMedium,
                        color = accents.activeBridge,
                    )
                    TextButton(onClick = onClear) { Text("Clear") }
                }
                anchorState.data.forEach { suggestion ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accents.activeBridge.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BridgeTypeBadge(suggestion.bridgeType)
                                Text(
                                    text = "→ ${suggestion.targetTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accents.activeBridge,
                                )
                            }
                            Text(
                                text = suggestion.relationLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = suggestion.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (suggestion.memoryHook.isNotBlank()) {
                                Text(
                                    text = "Hook: ${suggestion.memoryHook}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accents.strongPathway,
                                )
                            }
                            Button(
                                onClick = {
                                    val finalTitle = newTitle.trim().ifBlank {
                                        isolatedFact.trim().take(36)
                                    }
                                    onAccept(
                                        finalTitle,
                                        isolatedFact.trim(),
                                        newTopic.trim().ifBlank { "General" },
                                        suggestion,
                                    )
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (isSaving) "Anchoring..." else "Add & Link to ${suggestion.targetTitle}")
                            }
                        }
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun TopicWebSection(
    clusterState: AiTaskState<GeneratedCluster>,
    isSaving: Boolean,
    onGenerate: (topic: String) -> Unit,
    onSaveCluster: (cluster: GeneratedCluster) -> Unit,
    onClear: () -> Unit,
) {
    val accents = LocalSynapseAccents.current
    var topicInput by remember { mutableStateOf("") }
    val presets = listOf("Photosynthesis", "Spaced Repetition", "Supply & Demand", "Synaptic Plasticity")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Generate an interconnected 5-concept web for any subject you're studying.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = topicInput,
                onValueChange = { if (it.length <= 64) topicInput = it },
                label = { Text("Subject or chapter") },
                placeholder = { Text("e.g., Quantum Entanglement") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topic_web_input"),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = topicInput == preset,
                        onClick = { topicInput = preset },
                        label = { Text(preset) },
                    )
                }
            }
            Button(
                onClick = { onGenerate(topicInput) },
                enabled = topicInput.trim().isNotEmpty() && clusterState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_topic_web_button"),
            ) {
                if (clusterState is AiTaskState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Weaving neural web...")
                } else {
                    Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Concept Web")
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    when (clusterState) {
        is AiTaskState.Error -> {
            ErrorCard(clusterState.message) { onGenerate(topicInput) }
        }

        is AiTaskState.Success -> {
            val cluster = clusterState.data
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accents.strongPathway.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generated_cluster_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${cluster.topic} • ${cluster.nodes.size} nodes, ${cluster.edges.size} pathways",
                        style = MaterialTheme.typography.titleMedium,
                        color = accents.strongPathway,
                    )
                    cluster.nodes.forEach { node ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(node.title, style = MaterialTheme.typography.titleSmall)
                                if (node.summary.isNotBlank()) {
                                    Text(
                                        node.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onSaveCluster(cluster) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_cluster_button"),
                        ) {
                            Text(if (isSaving) "Saving..." else "Add Web to Atlas")
                        }
                        OutlinedButton(onClick = onClear, shape = RoundedCornerShape(12.dp)) {
                            Text("Discard")
                        }
                    }
                }
            }
        }

        else -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConceptDropdown(
    label: String,
    selected: Concept?,
    options: List<Concept>,
    onSelect: (Concept) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selected?.let { "${it.title} (${it.topic})" }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { concept ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(concept.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                concept.topic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onSelect(concept)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    val accents = LocalSynapseAccents.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = accents.isolatedContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Gemini couldn't complete this request",
                style = MaterialTheme.typography.titleSmall,
                color = accents.isolatedFact,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(10.dp)) {
                Text("Try Again")
            }
        }
    }
}
