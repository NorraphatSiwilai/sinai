package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Concept
import com.example.data.Connection
import com.example.data.GraphStats
import com.example.data.UiState
import com.example.ui.components.AddOrEditConceptDialog
import com.example.ui.components.BridgeTypeBadge
import com.example.ui.components.NeuralCanvas
import com.example.ui.theme.LocalSynapseAccents

@Composable
fun AtlasScreen(
    conceptsState: UiState<List<Concept>>,
    connectionsState: UiState<List<Connection>>,
    stats: GraphStats,
    selectedTopic: String,
    selectedConceptId: String?,
    onSelectTopic: (String) -> Unit,
    onSelectConcept: (String?) -> Unit,
    onAddConcept: (title: String, summary: String, topic: String, anchor: String) -> Unit,
    onUpdateConcept: (id: String, title: String, summary: String, topic: String, anchor: String, mastery: Long) -> Unit,
    onMoveConceptEnd: (id: String, posX: Double, posY: Double) -> Unit,
    onDeleteConcept: (id: String) -> Unit,
    onOpenBridgeForConcept: (conceptId: String) -> Unit,
    onOpenTopicWebBuilder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingConcept by remember { mutableStateOf<Concept?>(null) }

    val allConcepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val allConnections = (connectionsState as? UiState.Success)?.data.orEmpty()

    val topics = remember(allConcepts) {
        listOf("All") + allConcepts.map { it.topic }.distinct().sorted()
    }
    val visibleConcepts = remember(allConcepts, selectedTopic) {
        if (selectedTopic == "All") allConcepts
        else allConcepts.filter { it.topic == selectedTopic }
    }
    val visibleIds = remember(visibleConcepts) { visibleConcepts.map { it.id }.toSet() }
    val visibleConnections = remember(allConnections, visibleIds) {
        allConnections.filter { it.fromConceptId in visibleIds && it.toConceptId in visibleIds }
    }
    val selectedConcept = remember(allConcepts, selectedConceptId) {
        allConcepts.firstOrNull { it.id == selectedConceptId }
    }
    val selectedLinks = remember(allConnections, selectedConceptId) {
        if (selectedConceptId == null) emptyList()
        else allConnections.filter {
            it.fromConceptId == selectedConceptId || it.toConceptId == selectedConceptId
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(accents.canvasBackground)
    ) {
        when {
            conceptsState is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            conceptsState is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Couldn't load your atlas",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = conceptsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = accents.isolatedFact,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            allConcepts.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_pathway_empty_1798121912386)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_pathway_empty_1798121912386,
                        contentDescription = "Empty neural pathway map waiting to connect",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .aspectRatio(4f / 3f)
                            .clip(MaterialTheme.shapes.large),
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = "Map your first pathway",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Start with a topic web synthesized by Gemini or drop in your first concept node to begin connecting ideas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 360.dp),
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onOpenTopicWebBuilder,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("empty_build_web_button"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Build Topic Web with Gemini")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("empty_add_concept_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Single Concept")
                    }
                }
            }

            else -> {
                val connectedIds = remember(allConnections) {
                    buildSet {
                        allConnections.forEach {
                            add(it.fromConceptId)
                            add(it.toConceptId)
                        }
                    }
                }
                val isolatedConcepts = remember(allConcepts, connectedIds) {
                    allConcepts.filter { it.id !in connectedIds }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isDesktopLayout = maxWidth >= 840.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            // Full-bleed interactive neural map canvas
                            NeuralCanvas(
                                concepts = visibleConcepts,
                                connections = visibleConnections,
                                selectedConceptId = selectedConceptId,
                                onSelectConcept = onSelectConcept,
                                onMoveConceptEnd = onMoveConceptEnd,
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Top floating HUD: Title, stats pills, and topic filter chips
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            text = "Synapse Study Atlas",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            text = if (isDesktopLayout) {
                                                "Drag nodes to arrange • Click to inspect pathways"
                                            } else {
                                                "Drag nodes • Tap to inspect links"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!isDesktopLayout) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniStatChip(
                                                count = stats.totalConnections.toString(),
                                                label = "LINKS",
                                                tint = accents.activeBridge,
                                                container = accents.activeContainer.copy(alpha = 0.92f),
                                            )
                                            MiniStatChip(
                                                count = stats.isolatedCount.toString(),
                                                label = "SOLO",
                                                tint = if (stats.isolatedCount > 0) accents.isolatedFact else accents.strongPathway,
                                                container = if (stats.isolatedCount > 0) {
                                                    accents.isolatedContainer.copy(alpha = 0.92f)
                                                } else {
                                                    accents.strongContainer.copy(alpha = 0.92f)
                                                },
                                            )
                                        }
                                    }
                                }

                                if (topics.size > 1) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        topics.forEach { topic ->
                                            FilterChip(
                                                selected = selectedTopic == topic,
                                                onClick = { onSelectTopic(topic) },
                                                label = { Text(topic) },
                                            )
                                        }
                                    }
                                }
                            }

                            // Compact / phone selected node drawer
                            if (!isDesktopLayout) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = selectedConcept != null,
                                    enter = slideInVertically { it / 2 } + fadeIn(),
                                    exit = slideOutVertically { it / 2 } + fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                ) {
                                    if (selectedConcept != null) {
                                        SelectedConceptCard(
                                            concept = selectedConcept,
                                            links = selectedLinks,
                                            allConcepts = allConcepts,
                                            onDismiss = { onSelectConcept(null) },
                                            onEdit = { editingConcept = selectedConcept },
                                            onDelete = { onDeleteConcept(selectedConcept.id) },
                                            onBridge = { onOpenBridgeForConcept(selectedConcept.id) },
                                        )
                                    }
                                }
                            }

                            // Quick add FAB (always visible on desktop since inspector sits in side pane)
                            if (isDesktopLayout || selectedConcept == null) {
                                FloatingActionButton(
                                    onClick = { showAddDialog = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(20.dp)
                                        .testTag("add_concept_fab"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add concept node")
                                }
                            }
                        }

                        if (isDesktopLayout) {
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DesktopInspectorPane(
                                stats = stats,
                                isolatedConcepts = isolatedConcepts,
                                selectedConcept = selectedConcept,
                                selectedLinks = selectedLinks,
                                allConcepts = allConcepts,
                                onSelectConcept = onSelectConcept,
                                onAddConceptClick = { showAddDialog = true },
                                onEditConcept = { editingConcept = it },
                                onDeleteConcept = onDeleteConcept,
                                onOpenBridgeForConcept = onOpenBridgeForConcept,
                                onOpenTopicWebBuilder = onOpenTopicWebBuilder,
                                modifier = Modifier
                                    .width(348.dp)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddOrEditConceptDialog(
            defaultTopic = if (selectedTopic == "All") "General" else selectedTopic,
            onDismiss = { showAddDialog = false },
            onSave = { title, summary, topic, anchor, _ ->
                onAddConcept(title, summary, topic, anchor)
            },
        )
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
}

@Composable
private fun MiniStatChip(
    count: String,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun SelectedConceptCard(
    concept: Concept,
    links: List<Connection>,
    allConcepts: List<Concept>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onBridge: () -> Unit,
) {
    val accents = LocalSynapseAccents.current
    val conceptMap = remember(allConcepts) { allConcepts.associateBy { it.id } }
    val isIsolated = links.isEmpty()

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            if (isIsolated) accents.isolatedFact.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .testTag("selected_concept_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isIsolated) accents.isolatedContainer else accents.activeContainer,
                        ) {
                            Text(
                                text = if (isIsolated) "ISOLATED FACT" else "${links.size} PATHWAY${if (links.size == 1) "" else "S"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isIsolated) accents.isolatedFact else accents.activeBridge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = concept.topic.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = concept.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit concept")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete concept",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close concept card")
                    }
                }
            }

            if (concept.summary.isNotBlank()) {
                Text(
                    text = concept.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (concept.mentalAnchor.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accents.strongContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Anchor: ${concept.mentalAnchor}",
                        style = MaterialTheme.typography.bodySmall,
                        color = accents.strongPathway,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            if (links.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    links.take(4).forEach { edge ->
                        val otherId = if (edge.fromConceptId == concept.id) edge.toConceptId else edge.fromConceptId
                        val otherTitle = conceptMap[otherId]?.title ?: "Concept"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = accents.activeBridge,
                                )
                                Text(
                                    text = "${edge.relationLabel} $otherTitle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                BridgeTypeBadge(bridgeType = edge.parsedBridgeType)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBridge,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bridge_from_selected_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isIsolated) "Connect This Fact" else "Add Pathway")
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Refine")
                }
            }
        }
    }
}

@Composable
private fun DesktopInspectorPane(
    stats: GraphStats,
    isolatedConcepts: List<Concept>,
    selectedConcept: Concept?,
    selectedLinks: List<Connection>,
    allConcepts: List<Concept>,
    onSelectConcept: (String?) -> Unit,
    onAddConceptClick: () -> Unit,
    onEditConcept: (Concept) -> Unit,
    onDeleteConcept: (String) -> Unit,
    onOpenBridgeForConcept: (String) -> Unit,
    onOpenTopicWebBuilder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = if (selectedConcept == null) "WORKBENCH OVERVIEW" else "NODE INSPECTOR",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Compact 2x2 metrics grid
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OverviewStatTile(
                value = stats.totalConcepts.toString(),
                label = "Concepts",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            OverviewStatTile(
                value = stats.totalConnections.toString(),
                label = "Pathways",
                tint = accents.activeBridge,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OverviewStatTile(
                value = stats.isolatedCount.toString(),
                label = "Isolated",
                tint = if (stats.isolatedCount > 0) accents.isolatedFact else accents.strongPathway,
                modifier = Modifier.weight(1f),
            )
            OverviewStatTile(
                value = stats.strongPathways.toString(),
                label = "Strong",
                tint = accents.strongPathway,
                modifier = Modifier.weight(1f),
            )
        }

        if (selectedConcept != null) {
            SelectedConceptCard(
                concept = selectedConcept,
                links = selectedLinks,
                allConcepts = allConcepts,
                onDismiss = { onSelectConcept(null) },
                onEdit = { onEditConcept(selectedConcept) },
                onDelete = { onDeleteConcept(selectedConcept.id) },
                onBridge = { onOpenBridgeForConcept(selectedConcept.id) },
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenTopicWebBuilder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Build Topic Web")
                }
                OutlinedButton(
                    onClick = onAddConceptClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("New Concept Node")
                }
            }

            if (isolatedConcepts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ISOLATED FACTS (${isolatedConcepts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = accents.isolatedFact,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    isolatedConcepts.take(8).forEach { concept ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, accents.isolatedFact.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectConcept(concept.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = concept.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = concept.topic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onOpenBridgeForConcept(concept.id) }) {
                                    Text("Bridge")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewStatTile(
    value: String,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = tint,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

