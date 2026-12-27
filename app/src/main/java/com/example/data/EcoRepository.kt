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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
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

    private fun environmentRef(uid: String) =
        db.collection("users").document(uid).collection("environment")

    private fun preferencesDocRef(uid: String) =
        db.collection("users").document(uid).collection("settings").document("preferences")

    private fun sharedProjectsRef() =
        db.collection("sharedProjects")

    private fun forumPostsRef() =
        db.collection("forumPosts")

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
        customMorphometrics: List<String>? = null,
        customWaterMetrics: List<String>? = null,
        customSubstrateMetrics: List<String>? = null,
        selectedMetrics: List<String>? = null,
        appLanguage: String? = null,
        bgTheme: String? = null,
        fontScale: String? = null,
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
            customMorphometrics?.let { list ->
                cleanMap["customMorphometrics"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(30)
            }
            customWaterMetrics?.let { list ->
                cleanMap["customWaterMetrics"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(30)
            }
            customSubstrateMetrics?.let { list ->
                cleanMap["customSubstrateMetrics"] = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(30)
            }
            selectedMetrics?.let { list ->
                cleanMap["selectedMetrics"] = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15)
            }
            appLanguage?.let { cleanMap["appLanguage"] = it.trim().take(16) }
            bgTheme?.let { cleanMap["bgTheme"] = it.trim().take(20) }
            fontScale?.let { cleanMap["fontScale"] = it.trim().take(16) }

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

    fun observeEnvironmentRecords(expectedUid: String): Flow<List<EnvironmentalRecord>> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "登入帳號已變更。" }
        val path = "users/$uid/environment"
        emitAll(
            environmentRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EnvironmentalRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<EnvironmentalRecord> { it.recordedAtText }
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
                    emit(emptyList())
                }
        )
    }

    fun observeSharedProjects(expectedUid: String, userEmail: String): Flow<List<SharedProject>> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "登入帳號已變更。" }
        val normalizedEmail = userEmail.trim().lowercase()

        val ownedFlow = sharedProjectsRef()
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { it.toObjects(SharedProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { emit(emptyList()) }

        val collabFlow = if (normalizedEmail.isNotEmpty()) {
            sharedProjectsRef()
                .whereArrayContains("collaboratorEmails", normalizedEmail)
                .snapshots()
                .map { it.toObjects(SharedProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }

        val publicFlow = sharedProjectsRef()
            .whereEqualTo("isPublicReadable", true)
            .snapshots()
            .map { it.toObjects(SharedProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { emit(emptyList()) }

        emitAll(
            combine(ownedFlow, collabFlow, publicFlow) { owned, collab, pub ->
                (owned + collab + pub)
                    .distinctBy { it.id }
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
        )
    }

    fun observeSharedEntries(projectId: String): Flow<List<SharedEntry>> = flow {
        requireUserId()
        if (projectId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            sharedProjectsRef().document(projectId).collection("entries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SharedEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<SharedEntry> { it.observedAtText }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun createSurvey(
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
        enabledLogFields: List<String> = emptyList(),
        enabledMorphometrics: List<String> = emptyList(),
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
                "enabledLogFields" to enabledLogFields.take(20),
                "enabledMorphometrics" to enabledMorphometrics.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(30),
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
        enabledLogFields: List<String> = emptyList(),
        enabledMorphometrics: List<String> = emptyList(),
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
                    "enabledLogFields" to enabledLogFields.take(20),
                    "enabledMorphometrics" to enabledMorphometrics.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(30),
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

    suspend fun deleteSurveyWithObservations(
        surveyId: String,
        observationIds: List<String>,
        envRecordIds: List<String> = emptyList(),
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/surveys/$surveyId"
        return try {
            val uid = requireUserId()
            require(surveyId.isNotBlank()) { "缺少調查專案 ID。" }
            val batch = db.batch()
            observationIds.forEach { obsId ->
                if (obsId.isNotBlank()) batch.delete(observationsRef(uid).document(obsId))
            }
            envRecordIds.forEach { envId ->
                if (envId.isNotBlank()) batch.delete(environmentRef(uid).document(envId))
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
        morphometrics: Map<String, String> = emptyMap(),
        individualRecords: List<Map<String, String>> = emptyList(),
        observerName: String = "",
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

            val normalizedMorpho: Map<String, String> = morphometrics
                .entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .take(30)
                .associate { it.key.trim().take(40) to it.value.trim().take(40) }

            val normalizedIndividuals: List<Map<String, String>> = individualRecords
                .map { row ->
                    row.entries
                        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                        .take(32)
                        .associate { (k, v) ->
                            val cleanKey = k.trim().take(40)
                            val maxValLen = if (cleanKey == "_photoLocalPath") 500 else if (cleanKey == "_photoFileName") 160 else 60
                            cleanKey to v.trim().take(maxValLen)
                        }
                }
                .filter { it.isNotEmpty() }
                .take(50)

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
                "morphometrics" to normalizedMorpho,
                "individualRecords" to normalizedIndividuals,
                "observerName" to observerName.trim().take(60),
                "notes" to notes.trim().take(1000),
                "photoLocalPath" to photoLocalPath.trim().take(500),
                "photoFileName" to photoFileName.trim().take(160),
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

    suspend fun saveEnvironmentRecord(
        surveyId: String,
        surveyTitle: String,
        recordedAtText: String,
        waterValues: Map<String, String>,
        substrateValues: Map<String, String>,
        notes: String,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/environment"
        return try {
            val uid = requireUserId()
            require(surveyId.isNotBlank()) { "請先選擇調查專案。" }
            val cleanWater = waterValues.filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .entries.take(30).associate { it.key.trim().take(40) to it.value.trim().take(40) }
            val cleanSub = substrateValues.filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .entries.take(30).associate { it.key.trim().take(40) to it.value.trim().take(40) }
            val docRef = environmentRef(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "surveyId" to surveyId,
                    "surveyTitle" to surveyTitle.trim().take(80),
                    "recordedAtText" to recordedAtText.trim().take(30),
                    "waterValues" to cleanWater,
                    "substrateValues" to cleanSub,
                    "notes" to notes.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEnvironmentRecord(recordId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/environment/$recordId"
        return try {
            val uid = requireUserId()
            val docRef = environmentRef(uid).document(recordId)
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

    suspend fun publishSharedProject(
        survey: SurveyProject,
        observations: List<Observation>,
        envRecords: List<EnvironmentalRecord>,
        ownerName: String,
        ownerEmail: String,
        collaboratorEmails: List<String>,
        isPublicReadable: Boolean,
    ): Result<String> {
        var path = "sharedProjects"
        return try {
            val uid = requireUserId()
            val cleanEmails = collaboratorEmails
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && it.contains("@") }
                .distinct()
                .take(30)

            val docRef = sharedProjectsRef().document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "ownerName" to ownerName.trim().ifBlank { "生態調查員" }.take(80),
                    "ownerEmail" to ownerEmail.trim().lowercase().take(120),
                    "title" to survey.title.trim().take(80),
                    "location" to survey.location.trim().take(120),
                    "surveyDate" to survey.surveyDate.trim().take(20),
                    "weather" to survey.weather.trim().take(40),
                    "primaryHabitat" to survey.primaryHabitat.trim().take(40),
                    "notes" to survey.notes.trim().take(1000),
                    "collaboratorEmails" to cleanEmails,
                    "isPublicReadable" to isPublicReadable,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Copy initial observations & environment entries in batches (cap to 200 to stay light)
            val entriesRef = docRef.collection("entries")
            val obsSlice = observations.filter { it.surveyId == survey.id }.take(150)
            val envSlice = envRecords.filter { it.surveyId == survey.id }.take(50)
            if (obsSlice.isNotEmpty() || envSlice.isNotEmpty()) {
                val batch = db.batch()
                obsSlice.forEach { obs ->
                    val entryRef = entriesRef.document()
                    batch.set(
                        entryRef,
                        mapOf(
                            "projectId" to docRef.id,
                            "authorId" to uid,
                            "authorName" to ownerName.trim().ifBlank { "生態調查員" }.take(80),
                            "authorEmail" to ownerEmail.trim().lowercase().take(120),
                            "entryType" to "observation",
                            "speciesName" to obs.speciesName.take(80),
                            "scientificName" to obs.scientificName.take(100),
                            "taxonGroup" to obs.taxonGroup.take(30),
                            "totalCount" to obs.totalCount.coerceIn(0L, 100000L),
                            "primaryBehavior" to obs.primaryBehavior.take(40),
                            "habitat" to obs.habitat.take(40),
                            "observedAtText" to obs.observedAtText.take(30),
                            "morphometrics" to obs.morphometrics,
                            "waterValues" to emptyMap<String, String>(),
                            "substrateValues" to emptyMap<String, String>(),
                            "notes" to obs.notes.take(1000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                envSlice.forEach { env ->
                    val entryRef = entriesRef.document()
                    batch.set(
                        entryRef,
                        mapOf(
                            "projectId" to docRef.id,
                            "authorId" to uid,
                            "authorName" to ownerName.trim().ifBlank { "生態調查員" }.take(80),
                            "authorEmail" to ownerEmail.trim().lowercase().take(120),
                            "entryType" to "environment",
                            "speciesName" to "",
                            "scientificName" to "",
                            "taxonGroup" to "",
                            "totalCount" to 0L,
                            "primaryBehavior" to "",
                            "habitat" to "",
                            "observedAtText" to env.recordedAtText.take(30),
                            "morphometrics" to emptyMap<String, String>(),
                            "waterValues" to env.waterValues,
                            "substrateValues" to env.substrateValues,
                            "notes" to env.notes.take(1000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharedProjectCollaborators(
        projectId: String,
        collaboratorEmails: List<String>,
        isPublicReadable: Boolean,
    ): Result<Unit> {
        val path = "sharedProjects/$projectId"
        return try {
            requireUserId()
            val cleanEmails = collaboratorEmails
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && it.contains("@") }
                .distinct()
                .take(30)
            sharedProjectsRef().document(projectId).update(
                mapOf(
                    "collaboratorEmails" to cleanEmails,
                    "isPublicReadable" to isPublicReadable,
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

    suspend fun updateSharedProjectNotes(
        projectId: String,
        title: String,
        location: String,
        notes: String,
    ): Result<Unit> {
        val path = "sharedProjects/$projectId"
        return try {
            requireUserId()
            sharedProjectsRef().document(projectId).update(
                mapOf(
                    "title" to title.trim().take(80),
                    "location" to location.trim().take(120),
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

    suspend fun addSharedEntry(
        projectId: String,
        authorName: String,
        authorEmail: String,
        entryType: String,
        speciesName: String,
        scientificName: String,
        taxonGroup: String,
        totalCount: Int,
        primaryBehavior: String,
        habitat: String,
        observedAtText: String,
        notes: String,
    ): Result<String> {
        val path = "sharedProjects/$projectId/entries"
        return try {
            val uid = requireUserId()
            val entryRef = sharedProjectsRef().document(projectId).collection("entries").document()
            entryRef.set(
                mapOf(
                    "projectId" to projectId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "生態調查員" }.take(80),
                    "authorEmail" to authorEmail.trim().lowercase().take(120),
                    "entryType" to entryType,
                    "speciesName" to speciesName.trim().take(80),
                    "scientificName" to scientificName.trim().take(100),
                    "taxonGroup" to taxonGroup.trim().take(30),
                    "totalCount" to totalCount.coerceIn(0, 100000).toLong(),
                    "primaryBehavior" to primaryBehavior.trim().take(40),
                    "habitat" to habitat.trim().take(40),
                    "observedAtText" to observedAtText.trim().take(30),
                    "morphometrics" to emptyMap<String, String>(),
                    "waterValues" to emptyMap<String, String>(),
                    "substrateValues" to emptyMap<String, String>(),
                    "notes" to notes.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(entryRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedProject(projectId: String): Result<Unit> {
        val path = "sharedProjects/$projectId"
        return try {
            requireUserId()
            sharedProjectsRef().document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedEntry(projectId: String, entryId: String): Result<Unit> {
        val path = "sharedProjects/$projectId/entries/$entryId"
        return try {
            requireUserId()
            sharedProjectsRef().document(projectId).collection("entries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // Public Discussion Forum
    fun observeForumPosts(): Flow<List<ForumPost>> = flow {
        requireUserId()
        emitAll(
            forumPostsRef()
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ForumPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeForumComments(postId: String): Flow<List<ForumComment>> = flow {
        requireUserId()
        if (postId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            forumPostsRef().document(postId).collection("comments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ForumComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun createForumPost(
        authorName: String,
        authorEmail: String,
        category: String,
        title: String,
        content: String,
    ): Result<String> {
        val path = "forumPosts"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(3000)
            require(cleanTitle.isNotEmpty()) { "請輸入討論主題標題。" }
            require(cleanContent.isNotEmpty()) { "請輸入討論內容。" }
            val docRef = forumPostsRef().document()
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "生態夥伴" }.take(80),
                    "authorEmail" to authorEmail.trim().lowercase().take(120),
                    "category" to category.trim().ifBlank { "生態觀察" }.take(30),
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "reactions" to emptyMap<String, List<String>>(),
                    "commentCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteForumPost(postId: String): Result<Unit> {
        val path = "forumPosts/$postId"
        return try {
            requireUserId()
            forumPostsRef().document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addForumComment(
        postId: String,
        authorName: String,
        content: String,
    ): Result<String> {
        val path = "forumPosts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim().take(1500)
            require(postId.isNotBlank()) { "缺少討論主題 ID。" }
            require(cleanContent.isNotEmpty()) { "請輸入留言內容。" }
            val postRef = forumPostsRef().document(postId)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "生態夥伴" }.take(80),
                    "content" to cleanContent,
                    "reactions" to emptyMap<String, List<String>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteForumComment(postId: String, commentId: String): Result<Unit> {
        val path = "forumPosts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = forumPostsRef().document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentCount = postSnap.getLong("commentCount") ?: 0L
                tx.delete(commentRef)
                if (currentCount > 0L) {
                    tx.update(
                        postRef,
                        mapOf(
                            "commentCount" to (currentCount - 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleForumPostReaction(postId: String, emoji: String): Result<Unit> {
        val path = "forumPosts/$postId"
        return try {
            val uid = requireUserId()
            val postRef = forumPostsRef().document(postId)
            db.runTransaction { tx ->
                val snap = tx.get(postRef)
                @Suppress("UNCHECKED_CAST")
                val current = (snap.get("reactions") as? Map<String, List<String>>)?.toMutableMap() ?: mutableMapOf()
                val users = (current[emoji].orEmpty()).toMutableList()
                if (uid in users) users.remove(uid) else users.add(uid)
                if (users.isEmpty()) current.remove(emoji) else current[emoji] = users.distinct()
                tx.update(
                    postRef,
                    mapOf(
                        "reactions" to current,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleForumCommentReaction(postId: String, commentId: String, emoji: String): Result<Unit> {
        val path = "forumPosts/$postId/comments/$commentId"
        return try {
            val uid = requireUserId()
            val commentRef = forumPostsRef().document(postId).collection("comments").document(commentId)
            db.runTransaction { tx ->
                val snap = tx.get(commentRef)
                @Suppress("UNCHECKED_CAST")
                val current = (snap.get("reactions") as? Map<String, List<String>>)?.toMutableMap() ?: mutableMapOf()
                val users = (current[emoji].orEmpty()).toMutableList()
                if (uid in users) users.remove(uid) else users.add(uid)
                if (users.isEmpty()) current.remove(emoji) else current[emoji] = users.distinct()
                tx.update(
                    commentRef,
                    mapOf(
                        "reactions" to current,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
