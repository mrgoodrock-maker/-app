package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.EcoRepository
import com.example.ui.DataUiState
import com.example.ui.EcoTab
import com.example.ui.EcoViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.QuickLogScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EcoSurveyTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoSurveyTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedEcoApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
            )
        }
    }
}

@Composable
private fun AuthenticatedEcoApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: EcoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EcoViewModel(EcoRepository(db), currentUserId)
            }
        },
    )

    val preferencesState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val surveysState by viewModel.surveysState.collectAsStateWithLifecycle()
    val observationsState by viewModel.observationsState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeSurveyId by viewModel.activeSurveyId.collectAsStateWithLifecycle()
    val editingObservation by viewModel.editingObservation.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val effectiveBehaviors = remember(preferencesState) { preferencesState.effectiveBehaviors() }
    val effectiveHabitats = remember(preferencesState) { preferencesState.effectiveHabitats() }
    val effectiveMicroHabitats = remember(preferencesState) { preferencesState.effectiveMicroHabitats() }
    val selectedMetrics = remember(preferencesState) { preferencesState.effectiveSelectedMetrics() }

    val surveys = (surveysState as? DataUiState.Success)?.data.orEmpty()
    val observations = (observationsState as? DataUiState.Success)?.data.orEmpty()

    var showCreateSurveyDialog by remember { mutableStateOf(false) }
    var analyticsScopeSurveyId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.ObservationSaved -> {
                    // Stay ready for fast sequential logging
                }
            }
        }
    }

    if (selectedTab != EcoTab.HUB) {
        BackHandler {
            viewModel.selectTab(EcoTab.HUB)
        }
    }

    val navItems = listOf(
        Triple(EcoTab.HUB, Icons.Filled.Forest, Icons.Outlined.Forest),
        Triple(EcoTab.LOG, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
        Triple(EcoTab.RECORDS, Icons.Filled.ListAlt, Icons.Outlined.ListAlt),
        Triple(EcoTab.ANALYTICS, Icons.Filled.BarChart, Icons.Outlined.BarChart),
        Triple(EcoTab.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            },
            floatingActionButton = {
                if (selectedTab == EcoTab.HUB && surveys.isNotEmpty()) {
                    FloatingActionButton(
                        onClick = { viewModel.startQuickLog(surveys.first().id) },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("fab_quick_log"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "快速新增觀察記錄")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        navItems.forEach { (tab, filledIcon, outlinedIcon) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == EcoTab.ANALYTICS) analyticsScopeSurveyId = null
                                    viewModel.selectTab(tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) filledIcon else outlinedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        navItems.forEach { (tab, filledIcon, outlinedIcon) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == EcoTab.ANALYTICS) analyticsScopeSurveyId = null
                                    viewModel.selectTab(tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) filledIcon else outlinedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp),
                    ) {
                        when (selectedTab) {
                            EcoTab.HUB -> HubScreen(
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                surveysState = surveysState,
                                observationsState = observationsState,
                                availableHabitats = effectiveHabitats,
                                isSaving = isSaving,
                                onCreateSurvey = { title, loc, date, w, hab, notes ->
                                    viewModel.createSurvey(title, loc, date, w, hab, notes)
                                },
                                onUpdateSurvey = { id, title, loc, date, w, hab, notes ->
                                    viewModel.updateSurvey(id, title, loc, date, w, hab, notes)
                                },
                                onDeleteSurvey = { survey, allObs ->
                                    viewModel.deleteSurvey(survey, allObs)
                                },
                                onQuickLog = { surveyId -> viewModel.startQuickLog(surveyId) },
                                onOpenAnalytics = { surveyId ->
                                    analyticsScopeSurveyId = surveyId
                                    viewModel.selectTab(EcoTab.ANALYTICS)
                                },
                                onOpenSettings = { viewModel.selectTab(EcoTab.SETTINGS) },
                                onSignOut = {
                                    signOut(credentialManager, scope)
                                },
                                showCreateDialogExternal = showCreateSurveyDialog,
                                onDismissCreateDialog = { showCreateSurveyDialog = false },
                            )

                            EcoTab.LOG -> QuickLogScreen(
                                surveys = surveys,
                                pastObservations = observations,
                                activeSurveyId = activeSurveyId,
                                editingObservation = editingObservation,
                                availableBehaviors = effectiveBehaviors,
                                availableHabitats = effectiveHabitats,
                                availableMicroHabitats = effectiveMicroHabitats,
                                isSaving = isSaving,
                                onSelectSurvey = { viewModel.selectActiveSurvey(it) },
                                onCreateSurveyInline = { title, loc, date, w, hab, notes ->
                                    viewModel.createSurvey(title, loc, date, w, hab, notes)
                                },
                                onCancelEdit = {
                                    viewModel.clearEditingObservation()
                                    viewModel.selectTab(EcoTab.RECORDS)
                                },
                                onSaveObservation = { existingId, surveyId, surveyTitle, species, sci, taxon, total, beh, behCounts, hab, micro, time, w, lat, lon, elev, notes, photoPath, photoName ->
                                    viewModel.saveObservation(
                                        existingId = existingId,
                                        surveyId = surveyId,
                                        surveyTitle = surveyTitle,
                                        speciesName = species,
                                        scientificName = sci,
                                        taxonGroup = taxon,
                                        totalCount = total,
                                        primaryBehavior = beh,
                                        behaviorCounts = behCounts,
                                        habitat = hab,
                                        microHabitat = micro,
                                        observedAtText = time,
                                        weather = w,
                                        latitude = lat,
                                        longitude = lon,
                                        elevationMeters = elev,
                                        notes = notes,
                                        photoLocalPath = photoPath,
                                        photoFileName = photoName,
                                    )
                                },
                                onNotify = { msg, isErr -> viewModel.notifyMessage(msg, isErr) },
                            )

                            EcoTab.RECORDS -> RecordsScreen(
                                surveys = surveys,
                                observations = observations,
                                onEditObservation = { obs -> viewModel.startEditObservation(obs) },
                                onDeleteObservation = { obs -> viewModel.deleteObservation(obs) },
                                onStartQuickLog = { viewModel.startQuickLog() },
                            )

                            EcoTab.ANALYTICS -> AnalyticsScreen(
                                surveys = surveys,
                                observations = observations,
                                initialSurveyId = analyticsScopeSurveyId,
                                selectedMetrics = selectedMetrics,
                                onUpdateSelectedMetrics = { metrics -> viewModel.saveSelectedMetrics(metrics) },
                                onStartQuickLog = { viewModel.startQuickLog() },
                                onNotify = { msg, isErr -> viewModel.notifyMessage(msg, isErr) },
                            )

                            EcoTab.SETTINGS -> SettingsScreen(
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                behaviors = effectiveBehaviors,
                                habitats = effectiveHabitats,
                                microHabitats = effectiveMicroHabitats,
                                hasCustomBehaviors = preferencesState.customBehaviors.isNotEmpty(),
                                hasCustomHabitats = preferencesState.customHabitats.isNotEmpty(),
                                hasCustomMicroHabitats = preferencesState.customMicroHabitats.isNotEmpty(),
                                isSaving = isSaving,
                                onSaveBehaviors = { list -> viewModel.saveCustomBehaviors(list) },
                                onSaveHabitats = { list -> viewModel.saveCustomHabitats(list) },
                                onSaveMicroHabitats = { list -> viewModel.saveCustomMicroHabitats(list) },
                                onResetAllTerminology = { viewModel.resetTerminologyToDefaults() },
                                onSignOut = {
                                    signOut(credentialManager, scope)
                                },
                                onNotify = { msg, isErr -> viewModel.notifyMessage(msg, isErr) },
                            )
                        }
                    }
                }
            }
        }
    }
}
