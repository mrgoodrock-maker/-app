package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EcoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "請先使用 Google 帳號登入後再存取調查資料。" }
        return uid
    }

    private fun surveysRef(uid: String) =
        db.collection("users").document(uid).collection("surveys")

    private fun observationsRef(uid: String) =
        db.collection("users").document(uid).collection("observations")

    private fun preferencesDocRef(uid: String) =
        db.collection("users").document(uid).collection("settings").document("preferences")

    fun observePreferences(expectedUid: String): Flow<UserPreferences> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "登入帳號已變更。" }
        val path = "users/$uid/settings/preferences"
        emitAll(
            preferencesDocRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserPreferences::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: UserPreferences(userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: (error as? Exception)
                    if (root != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    emit(UserPreferences(userId = uid))
                }
        )
    }

    suspend fun savePreferences(
        customBehaviors: List<String>? = null,
        customHabitats: List<String>? = null,
        customMicroHabitats: List<String>? = null,
        selectedMetrics: List<String>? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = preferencesDocRef(uid)
            path = docRef.path
            val existing = docRef.get().await()

            val cleanMap = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            customBehaviors?.let { list ->
                cleanMap["customBehaviors"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
            }
            customHabitats?.let { list ->
                cleanMap["customHabitats"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
            }
            customMicroHabitats?.let { list ->
                cleanMap["customMicroHabitats"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
            }
            selectedMetrics?.let { list ->
                cleanMap["selectedMetrics"] = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15)
            }

            if (existing.exists()) {
                docRef.update(cleanMap).await()
            } else {
                cleanMap["userId"] = uid
                cleanMap["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(cleanMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeSurveys(expectedUid: String): Flow<List<SurveyProject>> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "登入帳號已變更。" }
        val path = "users/$uid/surveys"
        emitAll(
            surveysRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SurveyProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<SurveyProject> { it.surveyDate }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: (error as? Exception)
                    if (root != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeObservations(expectedUid: String): Flow<List<Observation>> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "登入帳號已變更。" }
        val path = "users/$uid/observations"
        emitAll(
            observationsRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Observation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<Observation> { it.observedAtText }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: (error as? Exception)
                    if (root != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSurvey(
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/surveys"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDate = surveyDate.trim()
            val cleanHabitat = primaryHabitat.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 80) { "調查名稱需為 1–80 字。" }
            require(cleanDate.isNotEmpty() && cleanDate.length <= 20) { "請輸入有效的調查日期。" }
            require(cleanHabitat.isNotEmpty() && cleanHabitat.length <= 40) { "請選擇主要棲地環境。" }
            val docRef = surveysRef(uid).document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "location" to location.trim().take(120),
                "surveyDate" to cleanDate,
                "weather" to weather.trim().take(40),
                "primaryHabitat" to cleanHabitat,
                "notes" to notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSurvey(
        surveyId: String,
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/surveys/$surveyId"
        return try {
            val uid = requireUserId()
            require(surveyId.isNotBlank()) { "缺少調查專案 ID。" }
            val cleanTitle = title.trim()
            val cleanDate = surveyDate.trim()
            val cleanHabitat = primaryHabitat.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 80) { "調查名稱需為 1–80 字。" }
            require(cleanDate.isNotEmpty() && cleanDate.length <= 20) { "請輸入有效的調查日期。" }
            require(cleanHabitat.isNotEmpty() && cleanHabitat.length <= 40) { "請選擇主要棲地環境。" }
            val docRef = surveysRef(uid).document(surveyId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "location" to location.trim().take(120),
                    "surveyDate" to cleanDate,
                    "weather" to weather.trim().take(40),
                    "primaryHabitat" to cleanHabitat,
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteSurveyWithObservations(surveyId: String, observationIds: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/surveys/$surveyId"
        return try {
            val uid = requireUserId()
            require(surveyId.isNotBlank()) { "缺少調查專案 ID。" }
            val batch = db.batch()
            observationIds.forEach { obsId ->
                if (obsId.isNotBlank()) {
                    batch.delete(observationsRef(uid).document(obsId))
                }
            }
            val surveyRef = surveysRef(uid).document(surveyId)
            path = surveyRef.path
            batch.delete(surveyRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveObservation(
        existingId: String?,
        surveyId: String,
        surveyTitle: String,
        speciesName: String,
        scientificName: String,
        taxonGroup: String,
        totalCount: Int,
        primaryBehavior: String,
        behaviorCounts: Map<String, Int>,
        habitat: String,
        microHabitat: String,
        observedAtText: String,
        weather: String,
        latitude: String,
        longitude: String,
        elevationMeters: String,
        notes: String,
        photoLocalPath: String,
        photoFileName: String,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/observations"
        return try {
            val uid = requireUserId()
            val cleanSpecies = speciesName.trim()
            val cleanSurveyTitle = surveyTitle.trim().take(80)
            val cleanTaxon = taxonGroup.trim().take(30)
            val cleanBehavior = primaryBehavior.trim().take(40)
            val cleanHabitat = habitat.trim().take(40)
            val cleanObservedAt = observedAtText.trim().take(30)
            require(surveyId.isNotBlank()) { "請先選擇或建立調查專案。" }
            require(cleanSurveyTitle.isNotEmpty()) { "缺少調查專案名稱。" }
            require(cleanSpecies.isNotEmpty() && cleanSpecies.length <= 80) { "物種名稱需為 1–80 字。" }
            require(cleanTaxon.isNotEmpty()) { "請選擇物種分類。" }
            require(totalCount in 1..100000) { "個體數量需介於 1 至 100,000。" }
            require(cleanBehavior.isNotEmpty()) { "請選擇主要行為。" }
            require(cleanHabitat.isNotEmpty()) { "請選擇棲地環境。" }
            require(cleanObservedAt.isNotEmpty()) { "請輸入觀察時間。" }

            val normalizedBehaviors: Map<String, Long> = behaviorCounts
                .entries
                .filter { it.key.isNotBlank() && it.value > 0 }
                .take(20)
                .associate { it.key.trim().take(40) to it.value.toLong() }

            val baseFields = mutableMapOf<String, Any>(
                "surveyId" to surveyId,
                "surveyTitle" to cleanSurveyTitle,
                "speciesName" to cleanSpecies,
                "scientificName" to scientificName.trim().take(100),
                "taxonGroup" to cleanTaxon,
                "totalCount" to totalCount.toLong(),
                "primaryBehavior" to cleanBehavior,
                "behaviorCounts" to normalizedBehaviors,
                "habitat" to cleanHabitat,
                "microHabitat" to microHabitat.trim().take(80),
                "observedAtText" to cleanObservedAt,
                "weather" to weather.trim().take(40),
                "latitude" to latitude.trim().take(30),
                "longitude" to longitude.trim().take(30),
                "elevationMeters" to elevationMeters.trim().take(20),
                "notes" to notes.trim().take(1000),
                "photoLocalPath" to photoLocalPath.trim().take(500),
                "photoFileName" to photoFileName.trim().take(120),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            if (existingId.isNullOrBlank()) {
                val docRef = observationsRef(uid).document()
                path = docRef.path
                baseFields["userId"] = uid
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseFields).await()
                Result.success(docRef.id)
            } else {
                val docRef = observationsRef(uid).document(existingId)
                path = docRef.path
                docRef.update(baseFields).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path,
            )
            Result.failure(e)
        }
    }

    suspend fun deleteObservation(observationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/observations/$observationId"
        return try {
            val uid = requireUserId()
            require(observationId.isNotBlank()) { "缺少記錄 ID。" }
            val docRef = observationsRef(uid).document(observationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
