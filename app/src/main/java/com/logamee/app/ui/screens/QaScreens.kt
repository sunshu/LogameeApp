package com.logamee.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.logamee.app.data.model.QaCommentDto
import com.logamee.app.data.model.QaQuestionDto
import com.logamee.app.data.repository.LogameeRepository
import com.logamee.app.ui.components.MarkdownContent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QaListScreen(
    repository: LogameeRepository,
    onOpenDetail: (Int) -> Unit
) {
    var sortBy by remember { mutableStateOf("latest") }
    var questions by remember { mutableStateOf<List<QaQuestionDto>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var loadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun load(sort: String, scrollToTop: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            errorMsg = null
            page = 1
            hasMore = true
            repository.getCachedQaQuestions(sort)?.let { cached ->
                questions = cached
                if (scrollToTop) runCatching { listState.scrollToItem(0) }
            }
            isRefreshing = true
            try {
                val list = repository.getQaQuestions(page = 1, sortBy = sort)
                questions = list
                hasMore = list.size >= 10
                if (scrollToTop) runCatching { listState.scrollToItem(0) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (questions.isEmpty()) errorMsg = e.message ?: "加载失败"
            } finally {
                isRefreshing = false
            }
        }
    }

    fun loadMore() {
        if (isLoadingMore || isRefreshing || !hasMore || questions.isEmpty()) return
        scope.launch {
            isLoadingMore = true
            val nextPage = page + 1
            runCatching { repository.getQaQuestions(page = nextPage, sortBy = sortBy) }
                .onSuccess { more ->
                    if (more.isEmpty()) {
                        hasMore = false
                    } else {
                        val existingIds = questions.map { it.id }.toSet()
                        val fresh = more.filter { it.id !in existingIds }
                        if (fresh.isEmpty()) {
                            hasMore = false
                        } else {
                            questions = questions + fresh
                            page = nextPage
                            hasMore = more.size >= 10
                        }
                    }
                }
            isLoadingMore = false
        }
    }

    LaunchedEffect(sortBy) { load(sortBy, scrollToTop = true) }

    LaunchedEffect(listState, questions.size, hasMore, isRefreshing, isLoadingMore) {
        if (questions.isEmpty() || !hasMore || isRefreshing || isLoadingMore) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (lastVisible >= questions.size - 3 && questions.isNotEmpty()) {
                    loadMore()
                }
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("问答社区", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = { load(sortBy) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                if (isRefreshing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                com.logamee.app.ui.components.SegmentedPillBar(
                    labels = listOf("最新", "热门"),
                    selectedIndex = if (sortBy == "latest") 0 else 1,
                    onSelect = { idx -> sortBy = if (idx == 0) "latest" else "hot" },
                    modifier = Modifier.width(180.dp)
                )
            }

            when {
                isRefreshing && questions.isEmpty() -> com.logamee.app.ui.components.ShimmerListPlaceholder(
                    itemCount = 5,
                    showThumbnail = false,
                    modifier = Modifier.fillMaxSize()
                )
                errorMsg != null && questions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("加载失败：$errorMsg", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { load(sortBy) }) { Text("重试") }
                    }
                }
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(questions, key = { it.id }) { q ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDetail(q.id) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (q.isTop == true || q.isPinned == true || q.resolvedCourseName != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (q.isTop == true || q.isPinned == true) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "置顶",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        q.resolvedCourseName?.let { courseName ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = courseName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }

                                Text(
                                    text = q.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (q.cleanedContent.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = q.cleanedContent,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        q.author?.resolvedAvatar?.let { avatar ->
                                            AsyncImage(
                                                model = avatar,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(18.dp).clip(CircleShape)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = q.author?.displayName ?: "学员",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        IconStat(Icons.Outlined.Visibility, "${q.viewsCount ?: 0}")
                                        IconStat(Icons.Outlined.ChatBubbleOutline, "${q.repliesCount ?: 0}")
                                        IconStat(Icons.Outlined.ThumbUp, "${q.likesCount ?: 0}")
                                    }
                                }
                            }
                        }
                    }

                    if (questions.isNotEmpty()) {
                        item(key = "qa_load_more_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isLoadingMore -> CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                    hasMore -> OutlinedButton(onClick = { loadMore() }) {
                                        Text("加载更多")
                                    }
                                    else -> Text(
                                        text = "已加载全部问答",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconStat(icon: ImageVector, count: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = count,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QaDetailScreen(
    questionId: Int,
    repository: LogameeRepository,
    onBack: () -> Unit
) {
    var question by remember { mutableStateOf<QaQuestionDto?>(null) }
    var comments by remember { mutableStateOf<List<QaCommentDto>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            errorMsg = null
            repository.getCachedQaDetail(questionId)?.let { cached ->
                question = cached.question
                comments = cached.comments
            }
            isRefreshing = true
            runCatching { repository.getQaDetail(questionId) }
                .onSuccess { bundle ->
                    question = bundle.question
                    comments = bundle.comments
                }
                .onFailure { if (question == null) errorMsg = it.message ?: "加载失败" }
            isRefreshing = false
        }
    }

    LaunchedEffect(questionId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = { Text("问答详情", fontWeight = FontWeight.SemiBold) },
                    actions = {
                        val savedItems by repository.offlineStore.readingLaterFlow.collectAsState()
                        val key = "qa:$questionId"
                        val isSaved = savedItems.any { it.key == key }
                        val iconScale = com.logamee.app.ui.components.rememberBounceScale(isSaved)
                        IconButton(onClick = {
                            val q = question ?: return@IconButton
                            scope.launch {
                                repository.offlineStore.toggleReadingLater(
                                    com.logamee.app.data.local.ReadingLaterItem(
                                        key = key,
                                        type = "qa",
                                        title = q.title,
                                        subtitle = q.author?.displayName,
                                        questionId = questionId
                                    )
                                )
                            }
                        }) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isSaved) "取消稍后阅读" else "加入稍后阅读",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.scale(iconScale)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                if (isRefreshing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    ) { innerPadding ->
        when {
            isRefreshing && question == null -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            question == null -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(errorMsg ?: "加载失败", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { load() }) { Text("重试") }
                }
            }

            else -> {
                val q = question!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = q.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        q.author?.resolvedAvatar?.let { avatar ->
                                            AsyncImage(
                                                model = avatar,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = q.author?.displayName ?: "学员",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        IconStat(Icons.Outlined.Visibility, "${q.viewsCount ?: 0}")
                                        IconStat(Icons.Outlined.ThumbUp, "${q.likesCount ?: 0}")
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(14.dp))
                                MarkdownContent(markdown = q.cleanedContent)
                            }
                        }
                    }

                    item {
                        Text(
                            text = "全部回复 (${comments.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    if (comments.isEmpty()) {
                        item {
                            Text(
                                text = "暂无回复",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            comment.author?.resolvedAvatar?.let { avatar ->
                                                AsyncImage(
                                                    model = avatar,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(24.dp).clip(CircleShape)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                text = comment.author?.displayName ?: "热心同学",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            if (comment.author?.resolvedRoleLabel == "讲师") {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "讲师",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (comment.isAccepted == true) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "已采纳",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    MarkdownContent(markdown = comment.content)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
