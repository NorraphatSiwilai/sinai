package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Concept
import com.example.data.Connection
import com.example.data.UiState
import com.example.ui.components.BridgeTypeBadge
import com.example.ui.components.EmptyMapArt
import com.example.ui.components.StrengthDots
import com.example.ui.theme.LocalSynapseAccents

@Composable
fun RecallScreen(
    conceptsState: UiState<List<Concept>>,
    connectionsState: UiState<List<Connection>>,
    feynmanHint: String?,
    feynmanLoading: Boolean,
    feynmanError: String?,
    onRatePathway: (connection: Connection, newStrength: Long) -> Unit,
    onRequestFeynman: (connection: Connection, fromTitle: String, toTitle: String) -> Unit,
    onClearFeynman: () -> Unit,
    onOpenBridgeBuilder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    val concepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val connections = (connectionsState as? UiState.Success)?.data.orEmpty()
    val conceptMap = remember(concepts) { concepts.associateBy { it.id } }

    // Order weakest pathways first so learners strengthen fragile bridges before strong ones
    val deck = remember(connections, concepts) {
        connections
            .filter { conceptMap.containsKey(it.fromConceptId) && conceptMap.containsKey(it.toConceptId) }
            .sortedWith(compareBy<Connection> { it.strength }.thenBy { it.reviewCount })
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }

    val safeIndex = if (deck.isEmpty()) 0 else currentIndex % deck.size
    val activeEdge = deck.getOrNull(safeIndex)

    LaunchedEffect(activeEdge?.id) {
        revealed = false
        onClearFeynman()
    }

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
                .widthIn(max = 580.dp),
        ) {
            Text(
                text = "Pathway Recall",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Practice the links between ideas to myelinate lasting memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (activeEdge == null) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EmptyMapArt(
                        title = "No pathways to train yet",
                        subtitle = "Forge your first connection in Bridge or build a Topic Web with Gemini, then return here to strengthen recall.",
                        primaryLabel = "Open Pathway Bridge",
                        onPrimary = onOpenBridgeBuilder,
                        modifier = Modifier.padding(vertical = 36.dp),
                    )
                }
                return@Column
            }

            val fromConcept = conceptMap[activeEdge.fromConceptId]
            val toConcept = conceptMap[activeEdge.toConceptId]
            val fromTitle = fromConcept?.title ?: "Concept A"
            val toTitle = toConcept?.title ?: "Concept B"

            // Deck progress indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "BRIDGE ${safeIndex + 1} OF ${deck.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "STRENGTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StrengthDots(strength = activeEdge.strength)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (safeIndex + 1).toFloat() / deck.size.toFloat() },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Hero Pathway Flashcard
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    when {
                        activeEdge.strength >= 4L -> accents.strongPathway.copy(alpha = 0.45f)
                        activeEdge.strength >= 2L -> accents.activeBridge.copy(alpha = 0.45f)
                        else -> accents.isolatedFact.copy(alpha = 0.5f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recall_pathway_card"),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BridgeTypeBadge(activeEdge.parsedBridgeType)

                    Spacer(modifier = Modifier.height(18.dp))

                    // Two bridged concept pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = fromTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accents.strongContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "connects to",
                                tint = accents.strongPathway,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = toTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = if (activeEdge.recallQuestion.isNotBlank()) {
                            activeEdge.recallQuestion
                        } else {
                            "How does \"$fromTitle\" connect to \"$toTitle\"?"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (!revealed) {
                        Button(
                            onClick = { revealed = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("reveal_pathway_button"),
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reveal Bridge")
                        }
                    }

                    AnimatedVisibility(visible = revealed) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accents.activeContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "RELATION: ${activeEdge.relationLabel.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accents.activeBridge,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = activeEdge.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }

                            if (activeEdge.memoryHook.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = accents.strongContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "BRAIN ANCHOR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accents.strongPathway,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = activeEdge.memoryHook,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "HOW STRONG WAS YOUR RECALL?",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onRatePathway(activeEdge, (activeEdge.strength - 1L).coerceAtLeast(1L))
                                        currentIndex = (safeIndex + 1) % deck.size
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = accents.isolatedFact,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rate_fragile_button"),
                                ) {
                                    Text("Fragile", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onRatePathway(activeEdge, (activeEdge.strength + 1L).coerceAtMost(3L))
                                        currentIndex = (safeIndex + 1) % deck.size
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = accents.activeBridge,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rate_growing_button"),
                                ) {
                                    Text("Growing", maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        onRatePathway(activeEdge, (activeEdge.strength + 1L).coerceIn(4L, 5L))
                                        currentIndex = (safeIndex + 1) % deck.size
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rate_strong_button"),
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Strong", maxLines = 1)
                                }
                            }

                            TextButton(
                                onClick = { onRequestFeynman(activeEdge, fromTitle, toTitle) },
                                enabled = !feynmanLoading,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("feynman_coach_button"),
                            ) {
                                if (feynmanLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Re-explaining...")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Re-explain Simply with Gemini")
                                }
                            }
                        }
                    }
                }
            }

            if (feynmanHint != null || feynmanError != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (feynmanError != null) accents.isolatedContainer else accents.aiContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = if (feynmanError != null) accents.isolatedFact else accents.aiSpark,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (feynmanError != null) "COACH ERROR" else "FEYNMAN RE-EXPLANATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (feynmanError != null) accents.isolatedFact else accents.aiSpark,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = feynmanError ?: feynmanHint.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = { currentIndex = (safeIndex + 1) % deck.size },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Skip to Next Bridge")
            }
        }
    }
}
