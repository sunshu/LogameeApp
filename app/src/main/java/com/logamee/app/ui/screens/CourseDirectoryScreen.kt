package com.logamee.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.rotate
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.logamee.app.data.model.ChapterDto
import com.logamee.app.data.model.LessonSummaryDto
import com.logamee.app.data.model.QaQuestionDto
import com.logamee.app.data.repository.CourseDirectoryBundle
import com.logamee.app.data.repository.LogameeRepository
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDirectoryScreen(
    courseId: Int,
    repository: LogameeRepository,
    onBack: () -> Unit,
    onOpenLesson: (courseId: Int, lessonId: Int, title: String) -> Unit,
    onOpenOfflineLesson: (lessonId: Int) -> Unit,
    onOpenQaDetail: (Int) -> Unit
) {
    var bundle by remember { mutableStateOf<CourseDirectoryBundle?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableIntStateOf(0) }
    var isDownloadMode by remember { mutableStateOf(false) }
    var extraQaQuestions by remember(courseId) { mutableStateOf<List<QaQuestionDto>>(emptyList()) }
    var qaPage by remember(courseId) { mutableIntStateOf(1) }
    var isLoadingMoreQa by remember(courseId) { mutableStateOf(false) }
    var hasMoreQa by remember(courseId) { mutableStateOf(true) }
    val expandedChapters = remember { mutableStateMapOf<Int, Boolean>() }
    val downloadingLessons = remember { mutableStateMapOf<Int, Boolean>() }
    val downloadingChapters = remember { mutableStateMapOf<Int, String>() }
    val downloadedLessonIds by repository.offlineStore.downloadedLessonIdsFlow.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun ensureDefaultExpanded(data: CourseDirectoryBundle) {
        if (expandedChapters.isEmpty() && data.chapters.isNotEmpty()) {
            val lastLessonId = data.enrollment?.lastLessonId
            val targetChapter = data.chapters.firstOrNull { ch ->
                ch.lessons.any { it.id == lastLessonId }
            } ?: data.chapters.first()
            expandedChapters[targetChapter.id] = true
        }
    }

    fun load() {
        scope.launch {
            errorMsg = null
            repository.getCachedCourseDirectory(courseId)?.let { cached ->
                bundle = cached
                ensureDefaultExpanded(cached)
            }
            isRefreshing = true
            runCatching { repository.getCourseDirectory(courseId) }
                .onSuccess { data ->
                    bundle = data
                    extraQaQuestions = emptyList()
                    qaPage = 1
                    hasMoreQa = data.qaQuestions.size < data.qaTotal || data.qaQuestions.size >= 10
                    ensureDefaultExpanded(data)
                }
                .onFailure { e ->
                    if (bundle == null) errorMsg = e.message ?: "加载课程目录失败"
                }
            isRefreshing = false
        }
    }

    fun loadMoreQa() {
        if (isLoadingMoreQa || !hasMoreQa) return
        val baseIds = bundle?.qaQuestions?.map { it.id }.orEmpty().toSet()
        val extraIds = extraQaQuestions.map { it.id }.toSet()
        scope.launch {
            isLoadingMoreQa = true
            val nextPage = qaPage + 1
            runCatching { repository.getQaQuestions(page = nextPage, sortBy = "latest", courseId = courseId) }
                .onSuccess { more ->
                    val fresh = more.filter { it.id !in baseIds && it.id !in extraIds }
                    if (fresh.isEmpty()) {
                        hasMoreQa = false
                    } else {
                        extraQaQuestions = extraQaQuestions + fresh
                        qaPage = nextPage
                        val totalLoaded = baseIds.size + extraQaQuestions.size
                        val expectedTotal = bundle?.qaTotal ?: 0
                        hasMoreQa = (expectedTotal > 0 && totalLoaded < expectedTotal) || more.size >= 10
                    }
                }
            isLoadingMoreQa = false
        }
    }

    LaunchedEffect(courseId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = {
                        Text(
                            text = bundle?.course?.name?.ifBlank { "课程目录" } ?: "课程目录",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        if (activeTab == 0 && bundle != null) {
                            if (isDownloadMode) {
                                androidx.compose.material3.TextButton(
                                    onClick = { isDownloadMode = false }
                                ) {
                                    Text("完成", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                IconButton(onClick = { isDownloadMode = true }) {
                                    Icon(Icons.Default.Download, contentDescription = "离线缓存")
                                }
                            }
                        }
                        IconButton(onClick = { load() }) {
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
        when {
            isRefreshing && bundle == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            bundle == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(errorMsg ?: "无法加载课程", color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(onClick = { load() }) { Text("重试") }
                    }
                }
            }
            else -> {
                val data = bundle!!
                val completedSet = remember(data.completedLessons) {
                    data.completedLessons?.completedLessons?.toSet().orEmpty()
                }
                val totalLessons = data.completedLessons?.totalLessons
                    ?: data.chapters.sumOf { it.lessons.size }
                val completedCount = data.completedLessons?.totalCompleted ?: completedSet.size
                val rawProgress = data.completedLessons?.progress
                    ?: data.enrollment?.progress
                    ?: 0.0
                val progressPct = if (rawProgress.isNaN()) 0.0 else rawProgress.coerceIn(0.0, 100.0)

                val lastLessonId = data.enrollment?.lastLessonId
                    ?: data.chapters.firstOrNull()?.lessons?.firstOrNull()?.id
                val lastLessonTitle = remember(data.chapters, lastLessonId) {
                    data.chapters.flatMap { it.lessons }.firstOrNull { it.id == lastLessonId }?.title
                }
                val coverUrl = data.course.resolvedCoverImage

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!coverUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = coverUrl,
                                            contentDescription = data.course.name,
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier
                                                .size(width = 112.dp, height = 70.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = data.course.name,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (!data.course.subtitle.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = data.course.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    MiniStatItem(value = "${data.chapters.size}", label = "章节")
                                    MiniStatItem(value = "$totalLessons", label = "小节")
                                    MiniStatItem(value = "${data.qaTotal}", label = "答疑")
                                    data.course.resolvedVersion?.let { ver ->
                                        MiniStatItem(value = ver, label = "版本")
                                    }
                                }

                                if (data.enrollment != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "学习进度 · $completedCount / $totalLessons 节",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${progressPct.roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    com.logamee.app.ui.components.AnimatedProgressBar(
                                        targetProgress = (progressPct / 100.0).toFloat(),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }

                                if (lastLessonId != null) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (data.enrollment?.lastLessonId != null) "上次读到" else "开始学习",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = lastLessonTitle ?: "第 1 节",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val anchorHeading = data.enrollment?.resolvedAnchorHeading
                                                if (!anchorHeading.isNullOrBlank()) {
                                                    Text(
                                                        text = anchorHeading,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    onOpenLesson(courseId, lastLessonId, lastLessonTitle ?: data.course.name)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("继续学习")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Tab(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                text = { Text("目录 (${data.chapters.size}章)") }
                            )
                            Tab(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                text = { Text("答疑讨论 (${data.qaTotal})") }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (activeTab == 0) {
                        if (isDownloadMode) {
                            item(key = "download_mode_banner") {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "离线缓存模式：点击章节右侧云朵可整章缓存，或展开后单节缓存",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        itemsIndexed(data.chapters, key = { _, ch -> ch.id }) { index, chapter ->
                            val isExpanded = expandedChapters[chapter.id] == true
                            val chapterProgress = downloadingChapters[chapter.id]
                            ChapterAccordionItem(
                                index = index + 1,
                                chapter = chapter,
                                isExpanded = isExpanded,
                                isDownloadMode = isDownloadMode,
                                completedSet = completedSet,
                                downloadedSet = downloadedLessonIds,
                                downloadingLessons = downloadingLessons,
                                chapterDownloadProgress = chapterProgress,
                                onToggle = { expandedChapters[chapter.id] = !isExpanded },
                                onDownloadChapter = {
                                    if (downloadingChapters.containsKey(chapter.id)) return@ChapterAccordionItem
                                    downloadingChapters[chapter.id] = "0/${chapter.lessons.size}"
                                    scope.launch {
                                        runCatching {
                                            repository.downloadChapterOffline(
                                                courseId = courseId,
                                                courseName = data.course.name,
                                                chapter = chapter
                                            ) { done, total ->
                                                downloadingChapters[chapter.id] = "$done/$total"
                                            }
                                        }.onSuccess { count ->
                                            downloadingChapters.remove(chapter.id)
                                            snackbarHostState.showSnackbar("已离线缓存「${chapter.title}」共 $count 节")
                                        }.onFailure { e ->
                                            downloadingChapters.remove(chapter.id)
                                            snackbarHostState.showSnackbar("缓存失败：${e.message ?: "请检查网络或权限"}")
                                        }
                                    }
                                },
                                onDownloadLesson = { lesson ->
                                    if (downloadingLessons[lesson.id] == true) return@ChapterAccordionItem
                                    downloadingLessons[lesson.id] = true
                                    scope.launch {
                                        runCatching {
                                            repository.downloadLessonOffline(
                                                courseId = courseId,
                                                courseName = data.course.name,
                                                chapterTitle = chapter.title,
                                                lesson = lesson
                                            )
                                        }.onSuccess {
                                            downloadingLessons.remove(lesson.id)
                                            snackbarHostState.showSnackbar("已离线缓存：${lesson.title}")
                                        }.onFailure { e ->
                                            downloadingLessons.remove(lesson.id)
                                            snackbarHostState.showSnackbar("缓存失败：${e.message ?: "请检查网络或权限"}")
                                        }
                                    }
                                },
                                onOpenOffline = { lesson ->
                                    onOpenOfflineLesson(lesson.id)
                                },
                                onLessonClick = { lesson ->
                                    onOpenLesson(courseId, lesson.id, lesson.title)
                                }
                            )
                        }
                    } else {
                        val allCourseQa = data.qaQuestions + extraQaQuestions
                        if (allCourseQa.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("本课程暂无答疑记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(allCourseQa, key = { it.id }) { qa ->
                                CourseQaItemCard(qa = qa, onClick = { onOpenQaDetail(qa.id) })
                            }
                            item(key = "course_qa_load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isLoadingMoreQa -> CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp
                                        )
                                        hasMoreQa -> OutlinedButton(onClick = { loadMoreQa() }) {
                                            Text("加载更多答疑")
                                        }
                                        else -> Text(
                                            text = "已加载全部答疑 (${allCourseQa.size})",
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
}

@Composable
private fun MiniStatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChapterAccordionItem(
    index: Int,
    chapter: ChapterDto,
    isExpanded: Boolean,
    isDownloadMode: Boolean,
    completedSet: Set<Int>,
    downloadedSet: Set<Int>,
    downloadingLessons: Map<Int, Boolean>,
    chapterDownloadProgress: String?,
    onToggle: () -> Unit,
    onDownloadChapter: () -> Unit,
    onDownloadLesson: (LessonSummaryDto) -> Unit,
    onOpenOffline: (LessonSummaryDto) -> Unit,
    onLessonClick: (LessonSummaryDto) -> Unit
) {
    val doneInChapter = chapter.lessons.count { completedSet.contains(it.id) }
    val allDone = chapter.lessons.isNotEmpty() && doneInChapter == chapter.lessons.size
    val allDownloaded = chapter.lessons.isNotEmpty() && chapter.lessons.all { downloadedSet.contains(it.id) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (allDone) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$index",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (allDone) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            chapterDownloadProgress != null -> "正在缓存本章 ($chapterDownloadProgress)…"
                            doneInChapter > 0 -> "${chapter.lessons.size} 小节 · 已学 $doneInChapter/${chapter.lessons.size}"
                            else -> "${chapter.lessons.size} 小节"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            chapterDownloadProgress != null -> MaterialTheme.colorScheme.primary
                            allDone -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (chapterDownloadProgress != null) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else if (isDownloadMode) {
                    IconButton(onClick = onDownloadChapter) {
                        Icon(
                            imageVector = if (allDownloaded) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                            contentDescription = if (allDownloaded) "本章已离线缓存" else "缓存整章",
                            tint = if (allDownloaded) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                val arrowRotation by animateFloatAsState(
                    targetValue = if (isExpanded) 180f else 0f,
                    animationSpec = tween(220),
                    label = "chapter_arrow"
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .rotate(arrowRotation)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = tween(180)
                ) + fadeOut(tween(140))
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    chapter.lessons.forEachIndexed { idx, lesson ->
                        val isDone = completedSet.contains(lesson.id)
                        val isDownloaded = downloadedSet.contains(lesson.id)
                        val isLessonDownloading = downloadingLessons[lesson.id] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLessonClick(lesson) }
                                .padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "已完成",
                                    tint = Color(0xFF1C7C72),
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    lesson.resolvedDuration?.let { dur ->
                                        Text(
                                            text = dur,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (lesson.contentTypes.contains("video")) {
                                        LessonTagBadge("视频", MaterialTheme.colorScheme.primary)
                                    }
                                    if (lesson.contentTypes.contains("exercise") || lesson.contentTypes.contains("quiz")) {
                                        LessonTagBadge("习题", Color(0xFFB45309))
                                    }
                                    if (lesson.isTrialAvailable == true) {
                                        LessonTagBadge("试读", MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                            }
                            if (isLessonDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else if (isDownloaded) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpenOffline(lesson) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.OfflinePin,
                                            contentDescription = "离线阅读",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "离线读",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            } else if (isDownloadMode) {
                                IconButton(onClick = { onDownloadLesson(lesson) }) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "缓存本节",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                        if (idx < chapter.lessons.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 44.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonTagBadge(label: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun CourseQaItemCard(
    qa: QaQuestionDto,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = qa.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = qa.cleanedContent,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${qa.author?.displayName ?: "学员"} · ${qa.viewsCount ?: 0} 浏览 · ${qa.repliesCount ?: 0} 回复 · ${qa.likesCount ?: 0} 赞",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
