package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.EnvironmentalRecord
import com.example.data.ForumComment
import com.example.data.ForumPost
import com.example.data.Observation
import com.example.data.SharedEntry
import com.example.data.SharedProject
import com.example.data.SurveyProject

@Composable
fun ExploreScreen(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    appLanguage: String,
    surveys: List<SurveyProject>,
    observations: List<Observation>,
    envRecords: List<EnvironmentalRecord>,
    sharedProjects: List<SharedProject>,
    selectedSharedProjectId: String?,
    sharedEntries: List<SharedEntry>,
    forumPosts: List<ForumPost>,
    selectedForumPostId: String?,
    forumComments: List<ForumComment>,
    availableBehaviors: List<String>,
    availableHabitats: List<String>,
    isSaving: Boolean,
    onEditObservation: (Observation) -> Unit,
    onDeleteObservation: (Observation) -> Unit,
    onStartQuickLog: () -> Unit,
    onApplySpecies: (String, String, String) -> Unit,
    onSelectSharedProject: (String?) -> Unit,
    onPublishSurvey: (SurveyProject, List<String>, Boolean) -> Unit,
    onUpdateCollaborators: (String, List<String>, Boolean) -> Unit,
    onUpdateSharedProjectInfo: (String, String, String, String) -> Unit,
    onAddSharedObservation: (String, String, String, String, Int, String, String, String, String) -> Unit,
    onDeleteSharedProject: (String) -> Unit,
    onDeleteSharedEntry: (String, String) -> Unit,
    onSelectForumPost: (String?) -> Unit,
    onCreateForumPost: (String, String, String) -> Unit,
    onDeleteForumPost: (String) -> Unit,
    onToggleForumPostReaction: (String, String) -> Unit,
    onAddForumComment: (String, String) -> Unit,
    onDeleteForumComment: (String, String) -> Unit,
    onToggleForumCommentReaction: (String, String, String) -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) }
    val tabs = if (appLanguage == "en") {
        listOf("Records", "Species", "Photos", "Shared", "Forum")
    } else {
        listOf("記錄清單", "物種查詢", "照片庫", "共享平台", "討論區")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("explore_tab_$idx"),
                )
            }
        }

        when (subTab) {
            0 -> RecordsScreen(
                surveys = surveys,
                observations = observations,
                onEditObservation = onEditObservation,
                onDeleteObservation = onDeleteObservation,
                onStartQuickLog = onStartQuickLog,
            )
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
            ) {
                item {
                    SpeciesLookupContent(
                        onApplySpecies = onApplySpecies,
                        onNotify = onNotify,
                    )
                }
            }
            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
            ) {
                item {
                    PhotoLibraryContent(
                        surveys = surveys,
                        observations = observations,
                        currentUserName = currentUserName,
                        onNotify = onNotify,
                    )
                }
            }
            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
            ) {
                item {
                    SharedHubContent(
                        currentUserId = currentUserId,
                        currentUserEmail = currentUserEmail,
                        surveys = surveys,
                        observations = observations,
                        envRecords = envRecords,
                        sharedProjects = sharedProjects,
                        selectedProjectId = selectedSharedProjectId,
                        sharedEntries = sharedEntries,
                        availableBehaviors = availableBehaviors,
                        availableHabitats = availableHabitats,
                        isSaving = isSaving,
                        onSelectProject = onSelectSharedProject,
                        onPublishSurvey = onPublishSurvey,
                        onUpdateCollaborators = onUpdateCollaborators,
                        onUpdateProjectInfo = onUpdateSharedProjectInfo,
                        onAddSharedObservation = onAddSharedObservation,
                        onDeleteSharedProject = onDeleteSharedProject,
                        onDeleteSharedEntry = onDeleteSharedEntry,
                        onNotify = onNotify,
                    )
                }
            }
            4 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
            ) {
                item {
                    ForumContent(
                        currentUserId = currentUserId,
                        posts = forumPosts,
                        selectedPostId = selectedForumPostId,
                        comments = forumComments,
                        isSaving = isSaving,
                        onSelectPost = onSelectForumPost,
                        onCreatePost = onCreateForumPost,
                        onDeletePost = onDeleteForumPost,
                        onTogglePostReaction = onToggleForumPostReaction,
                        onAddComment = onAddForumComment,
                        onDeleteComment = onDeleteForumComment,
                        onToggleCommentReaction = onToggleForumCommentReaction,
                    )
                }
            }
        }
    }
}

