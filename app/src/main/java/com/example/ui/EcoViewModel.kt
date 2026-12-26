package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DiversityMetric
import com.example.data.EcoRepository
import com.example.data.Observation
import com.example.data.SurveyProject
import com.example.data.UserPreferences
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

enum class EcoTab(val label: String) {
    HUB("總覽"),
    LOG("記錄"),
    RECORDS("清單"),
    ANALYTICS("分析"),
    SETTINGS("設定"),
}

sealed interface UiEvent {
    data class Message(val text: String, val isError: Boolean = false) : UiEvent
    data object ObservationSaved : UiEvent
}

class EcoViewModel(
    private val repository: EcoRepository,
    val currentUserId: String,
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

    private val _selectedTab = MutableStateFlow(EcoTab.HUB)
    val selectedTab: StateFlow<EcoTab> = _selectedTab.asStateFlow()

    private val _activeSurveyId = MutableStateFlow<String?>(null)
    val activeSurveyId: StateFlow<String?> = _activeSurveyId.asStateFlow()

    private val _editingObservation = MutableStateFlow<Observation?>(null)
    val editingObservation: StateFlow<Observation?> = _editingObservation.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    fun selectTab(tab: EcoTab) {
        _selectedTab.value = tab
    }

    fun startQuickLog(surveyId: String? = null) {
        if (surveyId != null) {
            _activeSurveyId.value = surveyId
        }
        _editingObservation.value = null
        _selectedTab.value = EcoTab.LOG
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

    fun deleteSurvey(survey: SurveyProject, allObservations: List<Observation>) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val childIds = allObservations.filter { it.surveyId == survey.id }.map { it.id }
            val result = repository.deleteSurveyWithObservations(survey.id, childIds)
            _isSaving.value = false
            result.onSuccess {
                if (_activeSurveyId.value == survey.id) {
                    _activeSurveyId.value = null
                }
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
                notes = notes,
                photoLocalPath = photoLocalPath,
                photoFileName = photoFileName,
            )
            _isSaving.value = false
            result.onSuccess {
                _editingObservation.value = null
                _events.tryEmit(
                    UiEvent.Message(
                        if (existingId.isNullOrBlank()) "已新增「${speciesName.trim()}」(${totalCount} 隻/株)"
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

    fun saveCustomBehaviors(list: List<String>) {
        if (_isSaving.value) return
        val cleaned = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.savePreferences(customBehaviors = cleaned)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新自訂行為名詞"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun saveCustomHabitats(list: List<String>) {
        if (_isSaving.value) return
        val cleaned = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.savePreferences(customHabitats = cleaned)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新自訂棲地名詞"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun saveCustomMicroHabitats(list: List<String>) {
        if (_isSaving.value) return
        val cleaned = list.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(40)
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.savePreferences(customMicroHabitats = cleaned)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已更新自訂微棲地名詞"))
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
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(UiEvent.Message("已恢復所有生態名詞為預設值"))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message(friendlyFirestoreMessage(err), isError = true))
            }
        }
    }

    fun notifyMessage(text: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.Message(text, isError = isError))
    }
}
