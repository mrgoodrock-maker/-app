package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ForumCatalog
import com.example.data.ForumComment
import com.example.data.ForumPost
import com.example.ui.components.FieldBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForumContent(
    currentUserId: String,
    posts: List<ForumPost>,
    selectedPostId: String?,
    comments: List<ForumComment>,
    isSaving: Boolean,
    onSelectPost: (String?) -> Unit,
    onCreatePost: (category: String, title: String, content: String) -> Unit,
    onDeletePost: (String) -> Unit,
    onTogglePostReaction: (postId: String, emoji: String) -> Unit,
    onAddComment: (postId: String, content: String) -> Unit,
    onDeleteComment: (postId: String, commentId: String) -> Unit,
    onToggleCommentReaction: (postId: String, commentId: String, emoji: String) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf("全部") }
    var showNewPostDialog by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }

    val activePost = remember(posts, selectedPostId) {
        posts.firstOrNull { it.id == selectedPostId }
    }
    val filteredPosts = remember(posts, selectedCategory) {
        if (selectedCategory == "全部") posts else posts.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "生態公開討論區",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "與全體調查夥伴交流物種辨識、調查經驗與田野發現，支援留言討論與表情圖案回饋。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Button(
                    onClick = { showNewPostDialog = true },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("forum_new_post_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("發布討論主題")
                }
            }
        }

        if (activePost != null) {
            // Post Detail + Comments + Emoji Reactions
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldBadge(
                            text = activePost.category,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activePost.authorId == currentUserId) {
                                IconButton(
                                    onClick = {
                                        onDeletePost(activePost.id)
                                        onSelectPost(null)
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "刪除貼文",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            TextButton(onClick = { onSelectPost(null) }) {
                                Text("返回列表")
                            }
                        }
                    }

                    Text(activePost.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${activePost.authorName} · ${formatTimestamp(activePost.createdAt?.seconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = activePost.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    ReactionBar(
                        currentUserId = currentUserId,
                        reactions = activePost.reactions,
                        onToggle = { emoji -> onTogglePostReaction(activePost.id, emoji) },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "留言討論（${comments.size}）",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (comments.isEmpty()) {
                        Text(
                            text = "目前尚無留言，成為第一個回應的夥伴吧！",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        comments.forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${c.authorName} · ${formatTimestamp(c.createdAt?.seconds)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (c.authorId == currentUserId || activePost.authorId == currentUserId) {
                                            IconButton(
                                                onClick = { onDeleteComment(activePost.id, c.id) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "刪除留言",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(c.content, style = MaterialTheme.typography.bodyMedium)
                                    ReactionBar(
                                        currentUserId = currentUserId,
                                        reactions = c.reactions,
                                        onToggle = { emoji -> onToggleCommentReaction(activePost.id, c.id, emoji) },
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    // Add comment composer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it.take(1500) },
                            placeholder = { Text("寫下你的想法或辨識建議…") },
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("forum_comment_input"),
                        )
                        IconButton(
                            onClick = {
                                val text = commentDraft.trim()
                                if (text.isNotEmpty()) {
                                    onAddComment(activePost.id, text)
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank() && !isSaving,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                                .testTag("forum_send_comment_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "送出留言",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        } else {
            // Category filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (listOf("全部") + ForumCatalog.categories).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                    )
                }
            }

            if (filteredPosts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "此分類目前尚無討論主題，點擊上方「發布討論主題」來開啟交流吧！",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                filteredPosts.forEach { post ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPost(post.id) }
                            .testTag("forum_post_card_${post.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FieldBadge(
                                    text = post.category,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "${post.authorName} · ${formatTimestamp(post.createdAt?.seconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = post.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = post.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ReactionBar(
                                    currentUserId = currentUserId,
                                    reactions = post.reactions,
                                    onToggle = { emoji -> onTogglePostReaction(post.id, emoji) },
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${post.commentCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPostDialog) {
        var category by remember { mutableStateOf(ForumCatalog.categories.first()) }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var showError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showNewPostDialog = false },
            title = { Text("發布新討論主題") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("選擇討論分類", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ForumCatalog.categories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(120)
                            if (it.isNotBlank()) showError = false
                        },
                        label = { Text("主題標題 *") },
                        placeholder = { Text("例如：想請問這隻溪鳥的辨識特徵？") },
                        singleLine = true,
                        isError = showError && title.isBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forum_post_title_input"),
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = {
                            content = it.take(3000)
                            if (it.isNotBlank()) showError = false
                        },
                        label = { Text("討論內容 *") },
                        placeholder = { Text("分享觀察地點、時間、環境特徵或問題…") },
                        minLines = 4,
                        maxLines = 8,
                        isError = showError && content.isBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forum_post_content_input"),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPostDialog = false }) { Text("取消") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank() || content.isBlank()) {
                            showError = true
                        } else {
                            onCreatePost(category, title.trim(), content.trim())
                            showNewPostDialog = false
                        }
                    },
                    modifier = Modifier.testTag("forum_submit_post_button"),
                ) {
                    Text("發布")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReactionBar(
    currentUserId: String,
    reactions: Map<String, List<String>>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ForumCatalog.reactionEmojis.forEach { emoji ->
            val users = reactions[emoji].orEmpty()
            val reacted = currentUserId in users
            val count = users.size
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (reacted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                border = if (reacted) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
                modifier = Modifier
                    .clickable { onToggle(emoji) },
            ) {
                Text(
                    text = if (count > 0) "$emoji $count" else emoji,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reacted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp),
                )
            }
        }
    }
}

private fun formatTimestamp(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return "剛剛"
    return SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(seconds * 1000L))
}
