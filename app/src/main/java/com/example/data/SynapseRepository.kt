package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.cos
import kotlin.math.sin

class SynapseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your neural atlas.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Active account changed. Please retry.")
        }
        return uid
    }

    private fun conceptsCol(uid: String) =
        db.collection("users").document(uid).collection("concepts")

    private fun connectionsCol(uid: String) =
        db.collection("users").document(uid).collection("connections")

    private fun coachCol(uid: String) =
        db.collection("users").document(uid).collection("coachMessages")

    fun observeConcepts(userId: String): Flow<List<Concept>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/concepts"
        emitAll(
            conceptsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Concept::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeConnections(userId: String): Flow<List<Connection>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/connections"
        emitAll(
            connectionsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Connection::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCoachMessages(userId: String): Flow<List<CoachMessage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/coachMessages"
        emitAll(
            coachCol(uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CoachMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addConcept(
        userId: String,
        title: String,
        summary: String,
        topic: String,
        mentalAnchor: String = "",
        posX: Double? = null,
        posY: Double? = null,
        existingCount: Int = 0,
    ): Result<String> {
        var docPath = "users/$userId/concepts"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Concept title cannot be empty." }
            val cleanSummary = summary.trim().take(600)
            val cleanTopic = topic.trim().ifBlank { "General" }.take(48)
            val cleanAnchor = mentalAnchor.trim().take(280)

            val angle = existingCount * 1.15
            val radius = (0.18 + (existingCount % 4) * 0.08).coerceAtMost(0.38)
            val finalX = (posX ?: (0.5 + cos(angle) * radius)).coerceIn(0.08, 0.92)
            val finalY = (posY ?: (0.5 + sin(angle) * radius)).coerceIn(0.10, 0.90)

            val docRef = conceptsCol(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "topic" to cleanTopic,
                "mentalAnchor" to cleanAnchor,
                "posX" to finalX,
                "posY" to finalY,
                "masteryLevel" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConcept(
        userId: String,
        conceptId: String,
        title: String,
        summary: String,
        topic: String,
        mentalAnchor: String,
        masteryLevel: Long,
    ): Result<Unit> {
        val docPath = "users/$userId/concepts/$conceptId"
        return try {
            val uid = requireUserId(userId)
            require(conceptId.isNotBlank()) { "Concept ID is required." }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Concept title cannot be empty." }
            val payload = mapOf(
                "title" to cleanTitle,
                "summary" to summary.trim().take(600),
                "topic" to topic.trim().ifBlank { "General" }.take(48),
                "mentalAnchor" to mentalAnchor.trim().take(280),
                "masteryLevel" to masteryLevel.coerceIn(0L, 5L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            conceptsCol(uid).document(conceptId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConceptPosition(
        userId: String,
        conceptId: String,
        posX: Double,
        posY: Double,
    ): Result<Unit> {
        val docPath = "users/$userId/concepts/$conceptId"
        return try {
            val uid = requireUserId(userId)
            require(conceptId.isNotBlank()) { "Concept ID is required." }
            conceptsCol(uid).document(conceptId).update(
                mapOf(
                    "posX" to posX.coerceIn(0.06, 0.94),
                    "posY" to posY.coerceIn(0.08, 0.92),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConcept(
        userId: String,
        conceptId: String,
        attachedConnectionIds: List<String>,
    ): Result<Unit> {
        val docPath = "users/$userId/concepts/$conceptId"
        return try {
            val uid = requireUserId(userId)
            require(conceptId.isNotBlank()) { "Concept ID is required." }
            val batch = db.batch()
            attachedConnectionIds.distinct().forEach { connId ->
                if (connId.isNotBlank()) {
                    batch.delete(connectionsCol(uid).document(connId))
                }
            }
            batch.delete(conceptsCol(uid).document(conceptId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addConnection(
        userId: String,
        fromConceptId: String,
        toConceptId: String,
        relationLabel: String,
        bridgeType: BridgeType,
        explanation: String,
        memoryHook: String,
        recallQuestion: String,
        aiGenerated: Boolean,
    ): Result<String> {
        var docPath = "users/$userId/connections"
        return try {
            val uid = requireUserId(userId)
            require(fromConceptId.isNotBlank() && toConceptId.isNotBlank()) {
                "Choose two concepts to bridge."
            }
            require(fromConceptId != toConceptId) {
                "Choose two different concepts to connect."
            }
            val cleanRelation = relationLabel.trim().ifBlank { "connects to" }.take(60)
            val cleanExplanation = explanation.trim().ifBlank { "Linked concept pathway." }.take(1500)
            val docRef = connectionsCol(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "fromConceptId" to fromConceptId,
                "toConceptId" to toConceptId,
                "relationLabel" to cleanRelation,
                "bridgeType" to bridgeType.name,
                "explanation" to cleanExplanation,
                "memoryHook" to memoryHook.trim().take(320),
                "recallQuestion" to recallQuestion.trim().take(400),
                "strength" to 2L,
                "reviewCount" to 0L,
                "aiGenerated" to aiGenerated,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConnectionReview(
        userId: String,
        connectionId: String,
        newStrength: Long,
        newReviewCount: Long,
    ): Result<Unit> {
        val docPath = "users/$userId/connections/$connectionId"
        return try {
            val uid = requireUserId(userId)
            require(connectionId.isNotBlank()) { "Connection ID is required." }
            connectionsCol(uid).document(connectionId).update(
                mapOf(
                    "strength" to newStrength.coerceIn(1L, 5L),
                    "reviewCount" to newReviewCount.coerceIn(0L, 100000L),
                    "lastReviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConnectionContent(
        userId: String,
        connectionId: String,
        relationLabel: String,
        bridgeType: BridgeType,
        explanation: String,
        memoryHook: String,
        recallQuestion: String,
    ): Result<Unit> {
        val docPath = "users/$userId/connections/$connectionId"
        return try {
            val uid = requireUserId(userId)
            require(connectionId.isNotBlank()) { "Connection ID is required." }
            val cleanRelation = relationLabel.trim().take(60)
            val cleanExplanation = explanation.trim().take(1500)
            require(cleanRelation.isNotEmpty()) { "Connection label cannot be empty." }
            require(cleanExplanation.isNotEmpty()) { "Explanation cannot be empty." }
            connectionsCol(uid).document(connectionId).update(
                mapOf(
                    "relationLabel" to cleanRelation,
                    "bridgeType" to bridgeType.name,
                    "explanation" to cleanExplanation,
                    "memoryHook" to memoryHook.trim().take(320),
                    "recallQuestion" to recallQuestion.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConnection(userId: String, connectionId: String): Result<Unit> {
        val docPath = "users/$userId/connections/$connectionId"
        return try {
            val uid = requireUserId(userId)
            require(connectionId.isNotBlank()) { "Connection ID is required." }
            connectionsCol(uid).document(connectionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveConceptWithAnchor(
        userId: String,
        title: String,
        summary: String,
        topic: String,
        mentalAnchor: String,
        anchorTargetId: String,
        suggestion: AnchorSuggestion,
        existingCount: Int,
    ): Result<String> {
        val docPath = "users/$userId/concepts"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Concept title cannot be empty." }
            val angle = existingCount * 1.15
            val radius = (0.18 + (existingCount % 4) * 0.08).coerceAtMost(0.38)
            val posX = (0.5 + cos(angle) * radius).coerceIn(0.08, 0.92)
            val posY = (0.5 + sin(angle) * radius).coerceIn(0.10, 0.90)

            val conceptRef = conceptsCol(uid).document()
            val connRef = connectionsCol(uid).document()

            val batch = db.batch()
            batch.set(
                conceptRef,
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "summary" to summary.trim().take(600),
                    "topic" to topic.trim().ifBlank { "General" }.take(48),
                    "mentalAnchor" to mentalAnchor.trim().take(280),
                    "posX" to posX,
                    "posY" to posY,
                    "masteryLevel" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                connRef,
                mapOf(
                    "userId" to uid,
                    "fromConceptId" to conceptRef.id,
                    "toConceptId" to anchorTargetId,
                    "relationLabel" to suggestion.relationLabel.trim().ifBlank { "anchors to" }.take(60),
                    "bridgeType" to suggestion.bridgeType.name,
                    "explanation" to suggestion.explanation.trim().ifBlank { "Bridged concept." }.take(1500),
                    "memoryHook" to suggestion.memoryHook.trim().take(320),
                    "recallQuestion" to suggestion.recallQuestion.trim().take(400),
                    "strength" to 2L,
                    "reviewCount" to 0L,
                    "aiGenerated" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(conceptRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClusterAtomic(
        userId: String,
        cluster: GeneratedCluster,
    ): Result<Int> {
        val docPath = "users/$userId/concepts"
        return try {
            val uid = requireUserId(userId)
            require(cluster.nodes.isNotEmpty()) { "Generated web contained no concepts." }
            val batch = db.batch()
            val keyToDocId = mutableMapOf<String, String>()
            val cleanTopic = cluster.topic.trim().ifBlank { "General" }.take(48)

            cluster.nodes.forEachIndexed { index, node ->
                val ref = conceptsCol(uid).document()
                keyToDocId[node.key] = ref.id
                val cleanTitle = node.title.trim().ifBlank { "Concept ${index + 1}" }.take(80)
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "summary" to node.summary.trim().take(600),
                        "topic" to cleanTopic,
                        "mentalAnchor" to node.mentalAnchor.trim().take(280),
                        "posX" to node.posX.coerceIn(0.10, 0.90),
                        "posY" to node.posY.coerceIn(0.12, 0.88),
                        "masteryLevel" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            cluster.edges.forEach { edge ->
                val fromId = keyToDocId[edge.fromKey]
                val toId = keyToDocId[edge.toKey]
                if (fromId != null && toId != null && fromId != toId) {
                    val connRef = connectionsCol(uid).document()
                    batch.set(
                        connRef,
                        mapOf(
                            "userId" to uid,
                            "fromConceptId" to fromId,
                            "toConceptId" to toId,
                            "relationLabel" to edge.relationLabel.trim().ifBlank { "connects to" }.take(60),
                            "bridgeType" to edge.bridgeType.name,
                            "explanation" to edge.explanation.trim().ifBlank { "Conceptual pathway." }.take(1500),
                            "memoryHook" to edge.memoryHook.trim().take(320),
                            "recallQuestion" to edge.recallQuestion.trim().take(400),
                            "strength" to 2L,
                            "reviewCount" to 0L,
                            "aiGenerated" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(cluster.nodes.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCoachMessage(
        userId: String,
        sender: String,
        content: String,
    ): Result<Unit> {
        val docPath = "users/$userId/coachMessages"
        return try {
            val uid = requireUserId(userId)
            val safeSender = if (sender == "MODEL") "MODEL" else "USER"
            val cleanContent = content.trim().take(4000)
            require(cleanContent.isNotEmpty()) { "Message cannot be empty." }
            coachCol(uid).document().set(
                mapOf(
                    "userId" to uid,
                    "sender" to safeSender,
                    "content" to cleanContent,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCoachHistory(userId: String, messageIds: List<String>): Result<Unit> {
        val docPath = "users/$userId/coachMessages"
        return try {
            val uid = requireUserId(userId)
            if (messageIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            messageIds.forEach { id ->
                if (id.isNotBlank()) batch.delete(coachCol(uid).document(id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
