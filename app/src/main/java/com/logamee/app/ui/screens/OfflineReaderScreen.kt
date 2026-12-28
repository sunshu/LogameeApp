package com.logamee.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.logamee.app.audio.AudiobookController
import com.logamee.app.data.local.OfflineLessonMeta
import com.logamee.app.data.repository.LogameeRepository
import com.logamee.app.ui.components.MarkdownContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineReaderScreen(
    lessonId: Int,
    repository: LogameeRepository,
    onBack: () -> Unit,
    onOpenOnline: (courseId: Int, lessonId: Int, title: String) -> Unit
) {
    val context = LocalContext.current
    var meta by remember { mutableStateOf<OfflineLessonMeta?>(null) }
    var markdown by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(lessonId) {
        isLoading = true
        val loaded = repository.offlineStore.loadLessonMarkdown(lessonId)
        meta = loaded?.first
        markdown = loaded?.second
        isLoading = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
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
                            text = meta?.lessonTitle ?: "离线阅读",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    },
                    actions = {
                        val md = markdown
                        if (!md.isNullOrBlank()) {
                            IconButton(onClick = {
                                val paragraphs = AudiobookController.extractParagraphsFromMarkdown(md)
                                AudiobookController.start(
                                    context = context,
                                    title = meta?.lessonTitle ?: "离线教材",
                                    rawParagraphs = paragraphs,
                                    sourceRoute = "offline_reader/$lessonId"
                                )
                            }) {
                                Icon(Icons.Default.Headphones, contentDescription = "听书朗读")
                            }
                        }
                        TextButton(onClick = {
                            fontScale = when {
                                fontScale < 0.95f -> 1.0f
                                fontScale < 1.1f -> 1.15f
                                else -> 0.9f
                            }
                        }) {
                            Text(
                                text = when {
                                    fontScale < 0.95f -> "A-"
                                    fontScale > 1.05f -> "A+"
                                    else -> "A"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        meta?.let { m ->
                            IconButton(onClick = { onOpenOnline(m.courseId, m.lessonId, m.lessonTitle) }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = "在线模式打开")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    ) { innerPadding ->
        when {
            isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            meta == null || markdown == null -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("未找到该小节的离线缓存", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            else -> {
                val info = meta!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (info.hasVideo) {
                                        "离线阅读模式 · 视频与交互组件需联网查看"
                                    } else {
                                        "离线阅读模式 · 断网也可流畅阅读"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "在线版",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { onOpenOnline(info.courseId, info.lessonId, info.lessonTitle) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = info.courseName + " · " + info.chapterTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = info.lessonTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }

                    item {
                        MarkdownContent(
                            markdown = markdown!!,
                            fontScale = fontScale
                        )
                    }
                }
            }
        }
    }
}
