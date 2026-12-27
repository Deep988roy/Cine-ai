package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CatalogEpisodeDoc
import com.example.data.model.CatalogMovieDoc
import com.example.data.model.CatalogSeriesDoc
import com.example.data.model.ContentKind
import com.example.data.model.CoverPreset
import com.example.data.model.MediaCategory
import com.example.data.model.PremiereReminder
import com.example.data.model.StreamChatMessage
import com.example.data.model.SubscriptionTier
import com.example.data.model.UpiTransaction
import com.example.data.model.UserProfile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "CinePulse Viewer").take(80)
                val email = (user.email?.takeIf { it.isNotBlank() } ?: "viewer@cinepulse.app").take(160)
                val photoUrl = user.photoUrl?.toString()?.take(500)

                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("email", email)
                    if (!photoUrl.isNullOrBlank()) {
                        put("photoUrl", photoUrl)
                    }
                    put("subscriptionTier", SubscriptionTier.FREE.name)
                    put("subscriptionExpiresAtMs", 0L)
                    put("premiereAlerts", true)
                    put("episodeAlerts", true)
                    put("downloadAlerts", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateNotificationPreferences(
        userId: String,
        premiereAlerts: Boolean,
        episodeAlerts: Boolean,
        downloadAlerts: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user update" }
            db.collection("users").document(uid).update(
                mapOf(
                    "premiereAlerts" to premiereAlerts,
                    "episodeAlerts" to episodeAlerts,
                    "downloadAlerts" to downloadAlerts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTransactions(userId: String): Flow<List<UpiTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user transaction observation" }
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UpiTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun initiateUpiTransaction(
        userId: String,
        txRef: String,
        upiVpa: String,
        upiApp: String
    ): Result<Unit> {
        val path = "users/$userId/transactions/$txRef"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user transaction" }
            require(txRef.matches(Regex("^[a-zA-Z0-9_\\-]{4,64}$"))) {
                "Invalid UPI transaction reference."
            }
            val payload = mapOf(
                "userId" to uid,
                "txRef" to txRef,
                "planId" to SubscriptionTier.PREMIUM_29.name,
                "amountInr" to 29L,
                "upiVpa" to upiVpa.trim().take(100),
                "upiApp" to upiApp.trim().take(40),
                "status" to "INITIATED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("transactions").document(txRef)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun finalizeUpiTransaction(
        userId: String,
        txRef: String,
        status: String,
        responseNote: String?,
        activateSubscription: Boolean
    ): Result<Unit> {
        val path = "users/$userId/transactions/$txRef"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user transaction finalization" }
            require(status in setOf("SUCCESS", "SUBMITTED", "FAILED")) {
                "Unsupported final UPI status."
            }

            val txRefDoc = db.collection("users").document(uid)
                .collection("transactions").document(txRef)
            val userDoc = db.collection("users").document(uid)

            val txUpdates = buildMap<String, Any> {
                put("status", status)
                if (!responseNote.isNullOrBlank()) {
                    put("responseNote", responseNote.trim().take(200))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.runBatch { batch ->
                batch.update(txRefDoc, txUpdates)
                if (activateSubscription) {
                    val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
                    batch.update(
                        userDoc,
                        mapOf(
                            "subscriptionTier" to SubscriptionTier.PREMIUM_29.name,
                            "subscriptionExpiresAtMs" to (System.currentTimeMillis() + thirtyDaysMs),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeStreamMessages(streamId: String): Flow<List<StreamChatMessage>> = flow {
        val uid = requireUserId()
        val path = "streams/$streamId/messages"
        emitAll(
            db.collection("streams").document(streamId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StreamChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChatMessage(
        streamId: String,
        senderName: String,
        senderTier: SubscriptionTier,
        text: String,
        reactionTag: String? = null
    ): Result<Unit> {
        val path = "streams/$streamId/messages"
        return try {
            val uid = requireUserId()
            val cleaned = text.trim()
            require(cleaned.isNotEmpty() && cleaned.length <= 280) {
                "Message must be 1 to 280 characters."
            }
            val safeSenderName = senderName.trim().ifBlank { "Viewer" }.take(80)
            val docRef = db.collection("streams").document(streamId)
                .collection("messages").document()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("streamId", streamId)
                put("senderName", safeSenderName)
                put("senderTier", senderTier.name)
                put("text", cleaned)
                if (!reactionTag.isNullOrBlank()) {
                    put("reactionTag", reactionTag.trim().take(24))
                }
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(streamId: String, messageId: String): Result<Unit> {
        val path = "streams/$streamId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("streams").document(streamId)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeReminders(userId: String): Flow<List<PremiereReminder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user reminder observation" }
        val path = "users/$uid/reminders"
        emitAll(
            db.collection("users").document(uid).collection("reminders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PremiereReminder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleReminder(
        userId: String,
        streamId: String,
        streamTitle: String,
        currentlyEnabled: Boolean
    ): Result<Boolean> {
        val path = "users/$userId/reminders/$streamId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user reminder write" }
            val docRef = db.collection("users").document(uid)
                .collection("reminders").document(streamId)
            if (currentlyEnabled) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "streamId" to streamId,
                        "streamTitle" to streamTitle.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Cloud Catalog (Creator Studio) ----

    fun observeCatalogMovies(): Flow<List<CatalogMovieDoc>> = flow {
        val uid = requireUserId()
        val path = "catalogMovies"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CatalogMovieDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCatalogMovie(
        movieId: String?,
        title: String,
        tagline: String,
        synopsis: String,
        category: MediaCategory,
        durationLabel: String,
        releaseYear: Int,
        streamUrl: String,
        downloadableUrl: String,
        liveBroadcast: Boolean,
        requiredTier: SubscriptionTier,
        coverPreset: CoverPreset,
        coverImageUrl: String?,
        directorAiModel: String,
        rating: String
    ): Result<String> {
        val isCreate = movieId.isNullOrBlank()
        val targetId = if (isCreate) {
            "cm_${System.currentTimeMillis()}_${(100..999).random()}"
        } else {
            movieId.trim()
        }
        val path = "catalogMovies/$targetId"
        return try {
            val uid = requireUserId()
            require(category != MediaCategory.ALL) { "Please select a specific category." }
            val cleanStream = streamUrl.trim()
            val cleanDownload = downloadableUrl.trim().ifBlank { cleanStream }
            require(cleanStream.startsWith("https://")) { "Stream URL must start with https://" }
            require(cleanDownload.startsWith("https://")) { "Download URL must start with https://" }
            val cleanCover = coverImageUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanCover != null) {
                require(cleanCover.startsWith("https://")) { "Cover image URL must start with https://" }
            }

            val docRef = db.collection("catalogMovies").document(targetId)
            val payload = buildMap<String, Any> {
                put("title", title.trim().take(120))
                put("tagline", tagline.trim().ifBlank { "New Release on CinePulse AI" }.take(160))
                put("synopsis", synopsis.trim().take(1000))
                put("category", category.name)
                put("durationLabel", durationLabel.trim().ifBlank { "HD" }.take(40))
                put("releaseYear", releaseYear.coerceIn(1900, 2100).toLong())
                put("streamUrl", cleanStream.take(1000))
                put("downloadableUrl", cleanDownload.take(1000))
                put("liveBroadcast", liveBroadcast)
                put("activeViewers", if (liveBroadcast) 1L else 0L)
                put("requiredTier", requiredTier.name)
                put("coverPreset", coverPreset.name)
                if (cleanCover != null) {
                    put("coverImageUrl", cleanCover.take(1000))
                }
                put("directorAiModel", directorAiModel.trim().ifBlank { "CinePulse Studio" }.take(80))
                put("rating", rating.trim().ifBlank { "4.8" }.take(10))
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (isCreate) {
                docRef.set(
                    payload + mapOf(
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updates = if (cleanCover == null) {
                    payload + ("coverImageUrl" to FieldValue.delete())
                } else {
                    payload
                }
                docRef.update(updates).await()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogMovie(movieId: String): Result<Unit> {
        val path = "catalogMovies/$movieId"
        return try {
            requireUserId()
            db.collection("catalogMovies").document(movieId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCatalogSeries(): Flow<List<CatalogSeriesDoc>> = flow {
        val uid = requireUserId()
        val path = "catalogSeries"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CatalogSeriesDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCatalogSeries(
        seriesId: String?,
        title: String,
        creator: String,
        description: String,
        category: MediaCategory,
        kind: ContentKind,
        totalEpisodesLabel: String,
        rating: String,
        requiredTier: SubscriptionTier,
        coverPreset: CoverPreset,
        coverImageUrl: String?
    ): Result<String> {
        val isCreate = seriesId.isNullOrBlank()
        val targetId = if (isCreate) {
            "cs_${System.currentTimeMillis()}_${(100..999).random()}"
        } else {
            seriesId.trim()
        }
        val path = "catalogSeries/$targetId"
        return try {
            val uid = requireUserId()
            require(category != MediaCategory.ALL) { "Please select a specific category." }
            val safeKind = if (kind == ContentKind.PODCAST) ContentKind.PODCAST else ContentKind.AUDIO_STORY
            val cleanCover = coverImageUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanCover != null) {
                require(cleanCover.startsWith("https://")) { "Cover image URL must start with https://" }
            }

            val docRef = db.collection("catalogSeries").document(targetId)
            val payload = buildMap<String, Any> {
                put("title", title.trim().take(120))
                put("creator", creator.trim().ifBlank { "CinePulse Originals" }.take(80))
                put("description", description.trim().take(1000))
                put("category", category.name)
                put("kind", safeKind.name)
                put("totalEpisodesLabel", totalEpisodesLabel.trim().ifBlank { "New Series" }.take(60))
                put("rating", rating.trim().ifBlank { "4.8" }.take(10))
                put("requiredTier", requiredTier.name)
                put("coverPreset", coverPreset.name)
                if (cleanCover != null) {
                    put("coverImageUrl", cleanCover.take(1000))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (isCreate) {
                docRef.set(
                    payload + mapOf(
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updates = if (cleanCover == null) {
                    payload + ("coverImageUrl" to FieldValue.delete())
                } else {
                    payload
                }
                docRef.update(updates).await()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogSeries(seriesId: String): Result<Unit> {
        val path = "catalogSeries/$seriesId"
        return try {
            requireUserId()
            // Remove child episodes first so there are no orphan docs
            val eps = db.collection("catalogSeries").document(seriesId)
                .collection("episodes").get().await()
            db.runBatch { batch ->
                eps.documents.forEach { batch.delete(it.reference) }
                batch.delete(db.collection("catalogSeries").document(seriesId))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSeriesEpisodes(seriesId: String): Flow<List<CatalogEpisodeDoc>> = flow {
        val uid = requireUserId()
        val path = "catalogSeries/$seriesId/episodes"
        emitAll(
            db.collection("catalogSeries").document(seriesId)
                .collection("episodes")
                .orderBy("episodeNumber", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CatalogEpisodeDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCatalogEpisode(
        seriesId: String,
        seriesTitle: String,
        episodeId: String?,
        episodeNumber: Int,
        title: String,
        summary: String,
        category: MediaCategory,
        kind: ContentKind,
        durationSeconds: Int,
        audioUrl: String,
        requiredTier: SubscriptionTier,
        coverPreset: CoverPreset,
        coverImageUrl: String?
    ): Result<String> {
        val isCreate = episodeId.isNullOrBlank()
        val targetId = if (isCreate) {
            "ce_${System.currentTimeMillis()}_${(100..999).random()}"
        } else {
            episodeId.trim()
        }
        val path = "catalogSeries/$seriesId/episodes/$targetId"
        return try {
            val uid = requireUserId()
            val cleanAudio = audioUrl.trim()
            require(cleanAudio.startsWith("https://")) { "Audio URL must start with https://" }
            val cleanCover = coverImageUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanCover != null) {
                require(cleanCover.startsWith("https://")) { "Cover image URL must start with https://" }
            }
            val safeKind = if (kind == ContentKind.PODCAST) ContentKind.PODCAST else ContentKind.AUDIO_STORY

            val docRef = db.collection("catalogSeries").document(seriesId)
                .collection("episodes").document(targetId)
            val payload = buildMap<String, Any> {
                put("seriesTitle", seriesTitle.trim().take(120))
                put("episodeNumber", episodeNumber.coerceIn(1, 10000).toLong())
                put("title", title.trim().take(120))
                put("summary", summary.trim().take(1000))
                put("category", category.name)
                put("kind", safeKind.name)
                put("durationSeconds", durationSeconds.coerceIn(1, 86400).toLong())
                put("audioUrl", cleanAudio.take(1000))
                put("requiredTier", requiredTier.name)
                put("coverPreset", coverPreset.name)
                if (cleanCover != null) {
                    put("coverImageUrl", cleanCover.take(1000))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (isCreate) {
                docRef.set(
                    payload + mapOf(
                        "ownerId" to uid,
                        "seriesId" to seriesId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updates = if (cleanCover == null) {
                    payload + ("coverImageUrl" to FieldValue.delete())
                } else {
                    payload
                }
                docRef.update(updates).await()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogEpisode(seriesId: String, episodeId: String): Result<Unit> {
        val path = "catalogSeries/$seriesId/episodes/$episodeId"
        return try {
            requireUserId()
            db.collection("catalogSeries").document(seriesId)
                .collection("episodes").document(episodeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
