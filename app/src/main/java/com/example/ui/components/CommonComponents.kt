package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BridgeType
import com.example.data.Concept
import com.example.data.Connection
import com.example.ui.theme.LocalSynapseAccents

@Composable
fun BridgeTypeBadge(
    bridgeType: BridgeType,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    val (bg, fg) = when (bridgeType) {
        BridgeType.ANALOGY -> accents.aiContainer to accents.aiSpark
        BridgeType.CAUSE_EFFECT -> accents.strongContainer to accents.strongPathway
        BridgeType.CONTRAST -> accents.isolatedContainer to accents.isolatedFact
        BridgeType.HIERARCHY -> accents.activeContainer to accents.activeBridge
        BridgeType.APPLICATION -> accents.strongContainer to accents.strongPathway
        BridgeType.HISTORICAL -> accents.activeContainer to accents.activeBridge
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = bridgeType.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun StrengthDots(
    strength: Long,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    val activeColor = when {
        strength >= 4L -> accents.strongPathway
        strength >= 2L -> accents.activeBridge
        else -> accents.isolatedFact
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..5) {
            Box(
                modifier = Modifier
                    .size(if (i <= strength) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (i <= strength) activeColor
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
fun AddOrEditConceptDialog(
    existing: Concept? = null,
    defaultTopic: String = "",
    onDismiss: () -> Unit,
    onSave: (title: String, summary: String, topic: String, mentalAnchor: String, mastery: Long) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var summary by remember(existing) { mutableStateOf(existing?.summary.orEmpty()) }
    var topic by remember(existing) { mutableStateOf(existing?.topic ?: defaultTopic.ifBlank { "General" }) }
    var anchor by remember(existing) { mutableStateOf(existing?.mentalAnchor.orEmpty()) }
    var mastery by remember(existing) { mutableFloatStateOf((existing?.masteryLevel ?: 1L).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (existing == null) "New Concept Node" else "Edit Concept",
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close dialog")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Concept title") },
                    placeholder = { Text("e.g., Neuroplasticity") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("concept_title_input"),
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { if (it.length <= 48) topic = it },
                    label = { Text("Topic cluster") },
                    placeholder = { Text("e.g., Neuroscience") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("concept_topic_input"),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 600) summary = it },
                    label = { Text("Core idea (optional)") },
                    placeholder = { Text("Explain it briefly in your own words") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = anchor,
                    onValueChange = { if (it.length <= 280) anchor = it },
                    label = { Text("Mental hook (optional)") },
                    placeholder = { Text("A vivid analogy or image") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "MASTERY LEVEL: ${mastery.toInt()}/5",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = mastery,
                        onValueChange = { mastery = it },
                        valueRange = 0f..5f,
                        steps = 4,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.trim(),
                        summary.trim(),
                        topic.trim().ifBlank { "General" },
                        anchor.trim(),
                        mastery.toLong(),
                    )
                    onDismiss()
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_concept_button"),
            ) {
                Text(if (existing == null) "Add Node" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun EditConnectionDialog(
    connection: Connection,
    fromTitle: String,
    toTitle: String,
    onDismiss: () -> Unit,
    onSave: (relationLabel: String, bridgeType: BridgeType, explanation: String, memoryHook: String, recallQuestion: String) -> Unit,
    onDelete: () -> Unit,
) {
    var relation by remember(connection) { mutableStateOf(connection.relationLabel) }
    var bridgeType by remember(connection) { mutableStateOf(connection.parsedBridgeType) }
    var explanation by remember(connection) { mutableStateOf(connection.explanation) }
    var memoryHook by remember(connection) { mutableStateOf(connection.memoryHook) }
    var recallQuestion by remember(connection) { mutableStateOf(connection.recallQuestion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "$fromTitle → $toTitle",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BridgeType.entries.forEach { type ->
                        FilterChip(
                            selected = bridgeType == type,
                            onClick = { bridgeType = type },
                            label = { Text(type.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = relation,
                    onValueChange = { if (it.length <= 60) relation = it },
                    label = { Text("Link phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { if (it.length <= 1500) explanation = it },
                    label = { Text("Why they connect") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = memoryHook,
                    onValueChange = { if (it.length <= 320) memoryHook = it },
                    label = { Text("Memory hook") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = recallQuestion,
                    onValueChange = { if (it.length <= 400) recallQuestion = it },
                    label = { Text("Recall question") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(relation, bridgeType, explanation, memoryHook, recallQuestion)
                    onDismiss()
                },
                enabled = relation.isNotBlank() && explanation.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    onDelete()
                    onDismiss()
                }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete pathway",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
fun NeuralStatusBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.AutoAwesome,
    title: String,
    subtitle: String,
    tint: Color,
    container: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = container,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = tint)
                }
            }
        }
    }
}

@Composable
fun EmptyMapArt(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(LocalSynapseAccents.current.strongContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Hub,
                contentDescription = null,
                tint = LocalSynapseAccents.current.strongPathway,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onPrimary) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(primaryLabel)
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onSecondary) {
                Text(secondaryLabel)
            }
        }
    }
}
