package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DiversityMetric
import com.example.data.EcoRepository
import com.example.data.EnvironmentalRecord
import com.example.data.ForumComment
import com.example.data.ForumPost
import com.example.data.Observation
import com.example.data.SharedEntry
import com.example.data.SharedProject
import com.example.data.SurveyProject
import com.example.data.UserPreferences
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

enum class EcoTab(val labelZh: String, val labelEn: String) {
    HUB("總覽", "Hub"),
    LOG("記錄", "Log"),
    RECORDS("探索", "Explore"),
    ANALYTICS("分析", "Stats"),
    SETTINGS("設定", "Settings");

    fun label(lang: String): String = if (lang == "en") labelEn else labelZh
}

sealed interface UiEvent {
    data class Message(val text: String, val isError: Boolean = false) : UiEvent
    data object ObservationSaved : UiEvent
    data object EnvironmentSaved : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class EcoViewModel(
    private val repository: EcoRepository,
    val currentUserId: String,
    val currentUserEmail: String = "",
    val currentUserName: String = "",
) : ViewModel() {

    val preferencesState: StateFlow<UserPreferences> =
        repository.observePreferences(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UserPreferences(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UserPreferences(userId = currentUserId),
            )

    val surveysState: StateFlow<DataUiState<List<SurveyProject>>> =
        repository.observeSurveys(currentUserId)
            .map<List<SurveyProject>, DataUiState<List<SurveyProject>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataUiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading,
            )

    val observationsState: StateFlow<DataUiState<List<Observation>>> =
        repository.observeObservations(currentUserId)
            .map<List<Observation>, DataUiState<List<Observation>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataUiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading,
            )

    val environmentState: StateFlow<List<EnvironmentalRecord>> =
        repository.observeEnvironmentRecords(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    val sharedProjectsState: StateFlow<List<SharedProject>> =
        repository.observeSharedProjects(currentUserId, currentUserEmail)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    private val _selectedSharedProjectId = MutableStateFlow<String?>(null)
    val selectedSharedProjectId: StateFlow<String?> = _selectedSharedProjectId.asStateFlow()

    val sharedEntriesState: StateFlow<List<SharedEntry>> =
        _selectedSharedProjectId
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(emptyList())
                else repository.observeSharedEntries(pid)
            }
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    val forumPostsState: StateFlow<List<ForumPost>> =
        repository.observeForumPosts()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    private val _selectedForumPostId = MutableStateFlow<String?>(null)
    val selectedForumPostId: StateFlow<String?> = _selectedForumPostId.asStateFlow()

    val forumCommentsState: StateFlow<List<ForumComment>> =
        _selectedForumPostId
            .flatMapLatest { postId ->
                if (postId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeForumComments(postId)
            }
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    private val _selectedTab = MutableStateFlow(EcoTab.HUB)
    val selectedTab: StateFlow<EcoTab> = _selectedTab.asStateFlow()

    private val _activeSurveyId = MutableStateFlow<String?>(null)
    val activeSurveyId: StateFlow<String?> = _activeSurveyId.asStateFlow()

    private val _editingObservation = MutableStateFlow<Observation?>(null)
    val editingObservation: StateFlow<Observation?> = _editingObservation.asStateFlow()

    private val _prefillSpecies = MutableStateFlow<Triple<String, String, String>?>(null)
    val prefillSpecies: StateFlow<Triple<String, String, String>?> = _prefillSpecies.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    fun selectTab(tab: EcoTab) {
        _selectedTab.value = tab
    }

    fun selectSharedProject(projectId: String?) {
        _selectedSharedProjectId.value = projectId
    }

    fun selectForumPost(postId: String?) {
        _selectedForumPostId.value = postId
    }

    fun startQuickLog(surveyId: String? = null) {
        if (surveyId != null) _activeSurveyId.value = surveyId
        _editingObservation.value = null
        _selectedTab.value = EcoTab.LOG
    }

    fun applySpeciesToQuickLog(commonName: String, scientificName: String, taxonGroup: String) {
        _editingObservation.value = null
        _prefillSpecies.value = Triple(commonName, scientificName, taxonGroup)
        _selectedTab.value = EcoTab.LOG
        _events.tryEmit(UiEvent.Message("已帶入「$commonName」至快速記錄"))
    }

    fun clearPrefillSpecies() {
        _prefillSpecies.value = null
    }

    fun startEditObservation(obs: Observation) {
        _activeSurveyId.value = obs.surveyId
        _editingObservation.value = obs
        _selectedTab.value = EcoTab.LOG
    }

    fun clearEditingObservation() {
        _editingObservation.value = null
    }

    fun selectActiveSurvey(surveyId: String?) {
        _activeSurveyId.value = surveyId
    }

    fun createSurvey(
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
        enabledLogFields: List<String> = emptyList(),
        enabledMorphometrics: List<String> = emptyList(),
        onCreated: ((String) -> Unit)? = null,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createSurvey(
                title = title,
                location = location,
                surveyDate = surveyDate,
                weather = weather,
                primaryHabitat = primaryHabitat,
                notes = notes,
                enabledLogFields = enabledLogFields,
                enabledMorphometrics = enabledMorphometrics,
            )
            _isSaving.value = false
            result.onSuccess { newId ->
                _activeSurveyId.value = newId
                _events.tryEmit(UiEvent.Message("已建立調查專案「${title.trim()}」"))
                onCreated?.invoke(newId)
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun updateSurvey(
        surveyId: String,
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
        enabledLogFields: List<String> = emptyList(),
        enabledMorphometrics: List<String> = emptyList(),
        onDone: (() -> Unit)? = null,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateSurvey(
                surveyId = surveyId,
                title = title,
                location = location,
                surveyDate = surveyDate,
                weather = weather,
                primaryHabitat = primaryHabitat,
                notes = notes,
                enabledLogFields = enabledLogFields,
                enabledMorphometrics = enabledMorphometrics,
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新調查專案"))
                onDone?.invoke()
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteSurvey(
        survey: SurveyProject,
        allObservations: List<Observation>,
        allEnvRecords: List<EnvironmentalRecord> = emptyList(),
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val childIds = allObservations.filter { it.surveyId == survey.id }.map { it.id }
            val envIds = allEnvRecords.filter { it.surveyId == survey.id }.map { it.id }
            val result = repository.deleteSurveyWithObservations(survey.id, childIds, envIds)
            _isSaving.value = false
            result.onSuccess {
                if (_activeSurveyId.value == survey.id) _activeSurveyId.value = null
                _events.tryEmit(UiEvent.Message("已刪除調查「${survey.title}」與 ${childIds.size} 筆記錄"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun saveObservation(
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
        observerName: String = currentUserName,
        notes: String,
        photoLocalPath: String,
        photoFileName: String,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveObservation(
                existingId = existingId,
                surveyId = surveyId,
                surveyTitle = surveyTitle,
                speciesName = speciesName,
                scientificName = scientificName,
                taxonGroup = taxonGroup,
                totalCount = totalCount,
                primaryBehavior = primaryBehavior,
                behaviorCounts = behaviorCounts,
                habitat = habitat,
                microHabitat = microHabitat,
                observedAtText = observedAtText,
                weather = weather,
                latitude = latitude,
                longitude = longitude,
                elevationMeters = elevationMeters,
                morphometrics = morphometrics,
                individualRecords = individualRecords,
                observerName = observerName.ifBlank { currentUserName },
                notes = notes,
                photoLocalPath = photoLocalPath,
                photoFileName = photoFileName,
            )
            _isSaving.value = false
            result.onSuccess {
                _editingObservation.value = null
                _events.tryEmit(
                    UiEvent.Message(
                        if (existingId.isNullOrBlank()) "已新增「${speciesName.trim()}」($totalCount 隻/株)"
                        else "已更新「${speciesName.trim()}」記錄"
                    )
                )
                _events.tryEmit(UiEvent.ObservationSaved)
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteObservation(obs: Observation) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteObservation(obs.id)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已刪除「${obs.speciesName}」記錄"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun saveEnvironmentRecord(
        surveyId: String,
        surveyTitle: String,
        recordedAtText: String,
        waterValues: Map<String, String>,
        substrateValues: Map<String, String>,
        notes: String,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveEnvironmentRecord(
                surveyId = surveyId,
                surveyTitle = surveyTitle,
                recordedAtText = recordedAtText,
                waterValues = waterValues,
                substrateValues = substrateValues,
                notes = notes,
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已儲存環境資料（水質／底質）"))
                _events.tryEmit(UiEvent.EnvironmentSaved)
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteEnvironmentRecord(recordId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteEnvironmentRecord(recordId)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已刪除環境資料記錄"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    // Shared collaboration platform actions
    fun publishSurveyToShared(
        survey: SurveyProject,
        observations: List<Observation>,
        envRecords: List<EnvironmentalRecord>,
        collaboratorEmails: List<String>,
        isPublicReadable: Boolean,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.publishSharedProject(
                survey = survey,
                observations = observations,
                envRecords = envRecords,
                ownerName = currentUserName,
                ownerEmail = currentUserEmail,
                collaboratorEmails = collaboratorEmails,
                isPublicReadable = isPublicReadable,
            )
            _isSaving.value = false
            result.onSuccess { pid ->
                _selectedSharedProjectId.value = pid
                _events.tryEmit(UiEvent.Message("已共享「${survey.title}」至共享資料平台"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun updateSharedCollaborators(
        projectId: String,
        collaboratorEmails: List<String>,
        isPublicReadable: Boolean,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateSharedProjectCollaborators(projectId, collaboratorEmails, isPublicReadable)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新共享權限與協作者名單"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun updateSharedProjectInfo(projectId: String, title: String, location: String, notes: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateSharedProjectNotes(projectId, title, location, notes)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新共享專案內容"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun addSharedObservation(
        projectId: String,
        speciesName: String,
        scientificName: String,
        taxonGroup: String,
        totalCount: Int,
        primaryBehavior: String,
        habitat: String,
        observedAtText: String,
        notes: String,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addSharedEntry(
                projectId = projectId,
                authorName = currentUserName,
                authorEmail = currentUserEmail,
                entryType = "observation",
                speciesName = speciesName,
                scientificName = scientificName,
                taxonGroup = taxonGroup,
                totalCount = totalCount,
                primaryBehavior = primaryBehavior,
                habitat = habitat,
                observedAtText = observedAtText,
                notes = notes,
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已協作新增「${speciesName.trim()}」"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteSharedProject(projectId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteSharedProject(projectId)
            _isSaving.value = false
            result.onSuccess {
                if (_selectedSharedProjectId.value == projectId) _selectedSharedProjectId.value = null
                _events.tryEmit(UiEvent.Message("已移除共享專案"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteSharedEntry(projectId: String, entryId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteSharedEntry(projectId, entryId)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已刪除共享記錄"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    // Preferences savers
    fun saveCustomBehaviors(list: List<String>) = savePrefList("行為名詞") { repository.savePreferences(customBehaviors = it) }(list)
    fun saveCustomHabitats(list: List<String>) = savePrefList("棲地名詞") { repository.savePreferences(customHabitats = it) }(list)
    fun saveCustomMicroHabitats(list: List<String>) = savePrefList("微棲地名詞") { repository.savePreferences(customMicroHabitats = it) }(list)
    fun saveCustomMorphometrics(list: List<String>) = savePrefList("性質測量欄位") { repository.savePreferences(customMorphometrics = it) }(list)
    fun saveCustomWaterMetrics(list: List<String>) = savePrefList("水質項目") { repository.savePreferences(customWaterMetrics = it) }(list)
    fun saveCustomSubstrateMetrics(list: List<String>) = savePrefList("底質項目") { repository.savePreferences(customSubstrateMetrics = it) }(list)

    private fun savePrefList(label: String, action: suspend (List<String>) -> Result<Unit>): (List<String>) -> Unit = { list ->
        if (!_isSaving.value) {
            val cleaned = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
            viewModelScope.launch {
                _isSaving.value = true
                val result = action(cleaned)
                _isSaving.value = false
                result.onSuccess {
                    _events.tryEmit(UiEvent.Message("已更新自訂$label"))
                }.onFailure { err ->
                    _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
                }
            }
        }
    }

    fun saveAppearance(appLanguage: String? = null, bgTheme: String? = null, fontScale: String? = null) {
        viewModelScope.launch {
            val result = repository.savePreferences(
                appLanguage = appLanguage,
                bgTheme = bgTheme,
                fontScale = fontScale,
            )
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已套用顯示設定"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun saveSelectedMetrics(metrics: Set<DiversityMetric>) {
        val safe = metrics.ifEmpty { DiversityMetric.defaultSelection }
        val orderedIds = DiversityMetric.entries.filter { it in safe }.map { it.name }
        viewModelScope.launch {
            val result = repository.savePreferences(selectedMetrics = orderedIds)
            result.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun resetTerminologyToDefaults() {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.savePreferences(
                customBehaviors = emptyList(),
                customHabitats = emptyList(),
                customMicroHabitats = emptyList(),
                customMorphometrics = emptyList(),
                customWaterMetrics = emptyList(),
                customSubstrateMetrics = emptyList(),
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已恢復所有生態名詞與測量項目為預設值"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    // Public Discussion Forum actions
    fun createForumPost(category: String, title: String, content: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createForumPost(
                authorName = currentUserName,
                authorEmail = currentUserEmail,
                category = category,
                title = title,
                content = content,
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已發布討論主題"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteForumPost(postId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteForumPost(postId)
            _isSaving.value = false
            result.onSuccess {
                if (_selectedForumPostId.value == postId) _selectedForumPostId.value = null
                _events.tryEmit(UiEvent.Message("已刪除討論貼文"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun addForumComment(postId: String, content: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addForumComment(
                postId = postId,
                authorName = currentUserName,
                content = content,
            )
            _isSaving.value = false
            result.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun deleteForumComment(postId: String, commentId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteForumComment(postId, commentId)
            _isSaving.value = false
            result.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun toggleForumPostReaction(postId: String, emoji: String) {
        viewModelScope.launch {
            repository.toggleForumPostReaction(postId, emoji).onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun toggleForumCommentReaction(postId: String, commentId: String, emoji: String) {
        viewModelScope.launch {
            repository.toggleForumCommentReaction(postId, commentId, emoji).onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun notifyMessage(text: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.Message(text, isError = isError))
    }
}
