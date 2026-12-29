package com.logamee.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.logamee.app.data.remote.NetworkModule
import com.logamee.app.data.repository.LogameeRepository
import com.logamee.app.data.update.AppUpdateInfo
import com.logamee.app.data.update.AppUpdateManager
import com.logamee.app.ui.components.UpdateDialog
import com.logamee.app.ui.screens.BlogDetailScreen
import com.logamee.app.ui.screens.BlogListScreen
import com.logamee.app.ui.screens.CourseDirectoryScreen
import com.logamee.app.ui.screens.CoursesScreen
import com.logamee.app.ui.screens.LessonReaderScreen
import com.logamee.app.ui.screens.LoginScreen
import com.logamee.app.ui.screens.ProfileScreen
import com.logamee.app.ui.screens.QaDetailScreen
import com.logamee.app.ui.screens.QaListScreen
import com.logamee.app.ui.theme.LogameeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as LogameeApplication).repository
        setContent {
            LogameeTheme {
                LogameeRootApp(repository = repository)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (com.logamee.app.ui.PipVideoController.isFullscreenVideoActive) {
            com.logamee.app.ui.PipVideoController.enterPip(this)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        com.logamee.app.ui.PipVideoController.onPipModeChanged(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        if (com.logamee.app.ui.PipVideoController.isInPipMode.value) {
            com.logamee.app.ui.PipVideoController.onPipDismissed()
        }
    }
}

private enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    COURSES("tab_courses", "教材", Icons.AutoMirrored.Filled.MenuBook),
    QA("tab_qa", "问答", Icons.Default.Forum),
    BLOG("tab_blog", "博客", Icons.AutoMirrored.Filled.Article),
    PROFILE("tab_profile", "我的", Icons.Default.Person)
}

@Composable
private fun LogameeRootApp(repository: LogameeRepository) {
    var isInitialized by remember { mutableStateOf(false) }
    var startDestination by remember { mutableStateOf("login") }
    var pendingLessonTitle by remember { mutableStateOf("教材阅读") }
    var startupUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showSessionExpiredDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching {
            kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                repository.init()
            }
        }.onFailure { e ->
            com.logamee.app.telemetry.BuglyReporter.reportNonFatal("Startup", "MainActivity init failed", e)
        }
        startDestination = if (!repository.accessToken.isNullOrBlank()) {
            MainTab.COURSES.route
        } else {
            "login"
        }
        isInitialized = true
    }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        NetworkModule.sessionExpiredFlow.collect {
            if (!showSessionExpiredDialog) {
                repository.clearSessionOnly()
                com.logamee.app.audio.AudiobookController.stopAndClose()
                showSessionExpiredDialog = true
            }
        }
    }

    LaunchedEffect(isInitialized) {
        if (isInitialized) {
            launch { repository.refreshProfileIfNeeded() }
            runCatching { AppUpdateManager.checkLatestRelease() }
                .onSuccess { info ->
                    if (info.hasUpdate && info.tagName != repository.ignoredUpdateTag) {
                        startupUpdate = info
                    }
                }
        }
    }

    if (!showSessionExpiredDialog) {
        startupUpdate?.let { info ->
            UpdateDialog(
                updateInfo = info,
                onDismiss = { startupUpdate = null },
                onIgnoreVersion = {
                    scope.launch {
                        repository.ignoreUpdateVersion(info.tagName)
                    }
                    startupUpdate = null
                }
            )
        }
    }

    if (!isInitialized) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val navController = rememberNavController()
    val appContext = androidx.compose.ui.platform.LocalContext.current

    if (showSessionExpiredDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    text = "登录状态已失效",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text("当前登录凭证已失效（401），请重新登录以继续使用。")
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        showSessionExpiredDialog = false
                        navController.navigate("login") {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                ) {
                    Text("重新登录")
                }
            }
        )
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        if (!currentRoute.isNullOrBlank()) {
            com.logamee.app.telemetry.BuglyReporter.setCurrentRoute(appContext, currentRoute)
        }
    }
    val showBottomBar = MainTab.entries.any { it.route == currentRoute }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(MainTab.COURSES.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val tabRoutes = remember { MainTab.entries.map { it.route }.toSet() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
            enterTransition = {
                val targetRoute = targetState.destination.route
                if (targetRoute in tabRoutes) {
                    fadeIn(animationSpec = tween(180))
                } else {
                    slideInHorizontally(
                        initialOffsetX = { it / 4 },
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(200))
                }
            },
            exitTransition = {
                val targetRoute = targetState.destination.route
                if (targetRoute in tabRoutes) {
                    fadeOut(animationSpec = tween(140))
                } else {
                    slideOutHorizontally(
                        targetOffsetX = { -it / 8 },
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(160))
                }
            },
            popEnterTransition = {
                val initialRoute = initialState.destination.route
                if (initialRoute in tabRoutes) {
                    fadeIn(animationSpec = tween(160))
                } else {
                    slideInHorizontally(
                        initialOffsetX = { -it / 8 },
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(180))
                }
            },
            popExitTransition = {
                val initialRoute = initialState.destination.route
                if (initialRoute in tabRoutes) {
                    fadeOut(animationSpec = tween(140))
                } else {
                    slideOutHorizontally(
                        targetOffsetX = { it / 4 },
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(180))
                }
            }
        ) {
            composable("login") {
                LoginScreen(
                    repository = repository,
                    onLoginSuccess = {
                        navController.navigate(MainTab.COURSES.route) {
                            popUpTo("login") { inclusive = true }
                        }
                    },
                    onSkipLogin = {
                        navController.navigate(MainTab.COURSES.route) {
                            popUpTo("login") { inclusive = true }
                        }
                    }
                )
            }

            composable(MainTab.COURSES.route) {
                CoursesScreen(
                    repository = repository,
                    onOpenCourseDirectory = { courseId ->
                        navController.navigate("course_dir/$courseId")
                    },
                    onContinueLesson = { courseId, lessonId, title ->
                        pendingLessonTitle = title
                        navController.navigate("lesson/$courseId/$lessonId")
                    },
                    onRequireLogin = {
                        navController.navigate("login")
                    }
                )
            }

            composable(MainTab.QA.route) {
                QaListScreen(
                    repository = repository,
                    onOpenDetail = { qid -> navController.navigate("qa_detail/$qid") }
                )
            }

            composable(MainTab.BLOG.route) {
                BlogListScreen(
                    repository = repository,
                    onOpenDetail = { slug, title ->
                        val encSlug = Uri.encode(slug)
                        val encTitle = Uri.encode(title)
                        navController.navigate("blog_detail?slug=$encSlug&title=$encTitle")
                    }
                )
            }

            composable(MainTab.PROFILE.route) {
                ProfileScreen(
                    repository = repository,
                    onOpenNotifications = {
                        navController.navigate("notifications")
                    },
                    onOpenOfflineShelf = {
                        navController.navigate("offline_shelf")
                    },
                    onRequireLogin = {
                        navController.navigate("login")
                    },
                    onLoggedOut = {
                        navController.navigate("login") {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable("offline_shelf") {
                com.logamee.app.ui.screens.OfflineShelfScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onOpenOfflineLesson = { lid ->
                        navController.navigate("offline_reader/$lid")
                    },
                    onOpenBlogDetail = { slug, title ->
                        val encSlug = Uri.encode(slug)
                        val encTitle = Uri.encode(title)
                        navController.navigate("blog_detail?slug=$encSlug&title=$encTitle")
                    },
                    onOpenQaDetail = { qid ->
                        navController.navigate("qa_detail/$qid")
                    }
                )
            }

            composable(
                route = "offline_reader/{lessonId}",
                arguments = listOf(navArgument("lessonId") { type = NavType.IntType })
            ) { entry ->
                val lid = entry.arguments?.getInt("lessonId") ?: 0
                com.logamee.app.ui.screens.OfflineReaderScreen(
                    lessonId = lid,
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onOpenOnline = { cid, onlineLid, title ->
                        pendingLessonTitle = title
                        navController.navigate("lesson/$cid/$onlineLid")
                    }
                )
            }

            composable(
                route = "course_dir/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.IntType })
            ) { entry ->
                val courseId = entry.arguments?.getInt("courseId") ?: 0
                CourseDirectoryScreen(
                    courseId = courseId,
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { cid, lid, title ->
                        pendingLessonTitle = title
                        navController.navigate("lesson/$cid/$lid")
                    },
                    onOpenOfflineLesson = { lid ->
                        navController.navigate("offline_reader/$lid")
                    },
                    onOpenQaDetail = { qid ->
                        navController.navigate("qa_detail/$qid")
                    }
                )
            }

            composable(
                route = "lesson/{courseId}/{lessonId}",
                arguments = listOf(
                    navArgument("courseId") { type = NavType.IntType },
                    navArgument("lessonId") { type = NavType.IntType }
                )
            ) { entry ->
                val courseId = entry.arguments?.getInt("courseId") ?: 0
                val lessonId = entry.arguments?.getInt("lessonId") ?: 0
                LessonReaderScreen(
                    title = pendingLessonTitle,
                    targetUrl = "${NetworkModule.WEB_BASE_URL}/course-learning/$courseId/$lessonId?via=catalog",
                    accessToken = repository.accessToken,
                    refreshToken = repository.refreshToken,
                    currentUserJson = repository.currentUserJson,
                    showTopBar = false,
                    authAlreadySynced = repository.webAuthSyncedInSession,
                    onAuthSynced = { repository.webAuthSyncedInSession = true },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("notifications") {
                LessonReaderScreen(
                    title = "消息通知中心",
                    targetUrl = "${NetworkModule.WEB_BASE_URL}/notifications",
                    accessToken = repository.accessToken,
                    refreshToken = repository.refreshToken,
                    currentUserJson = repository.currentUserJson,
                    showTopBar = true,
                    authAlreadySynced = repository.webAuthSyncedInSession,
                    onAuthSynced = { repository.webAuthSyncedInSession = true },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "qa_detail/{questionId}",
                arguments = listOf(navArgument("questionId") { type = NavType.IntType })
            ) { entry ->
                val questionId = entry.arguments?.getInt("questionId") ?: 0
                QaDetailScreen(
                    questionId = questionId,
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "blog_detail?slug={slug}&title={title}",
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType; defaultValue = "" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "博客详情" }
                )
            ) { entry ->
                val slug = entry.arguments?.getString("slug").orEmpty()
                val title = entry.arguments?.getString("title").orEmpty()
                BlogDetailScreen(
                    slug = slug,
                    initialTitle = title,
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }
            }

            val audiobookState by com.logamee.app.audio.AudiobookController.state.collectAsState()
            val isOnSourcePage = remember(backStackEntry, audiobookState.sourceRoute) {
                val src = audiobookState.sourceRoute ?: return@remember false
                val args = backStackEntry?.arguments
                when (currentRoute) {
                    "lesson/{courseId}/{lessonId}" -> {
                        val cid = args?.getInt("courseId") ?: -1
                        val lid = args?.getInt("lessonId") ?: -1
                        src == "lesson/$cid/$lid"
                    }
                    "offline_reader/{lessonId}" -> {
                        val lid = args?.getInt("lessonId") ?: -1
                        src == "offline_reader/$lid"
                    }
                    "blog_detail?slug={slug}&title={title}" -> {
                        val slug = args?.getString("slug").orEmpty()
                        slug.isNotBlank() && src.startsWith("blog_detail?slug=${Uri.encode(slug)}")
                    }
                    else -> false
                }
            }

            if (currentRoute != "login") {
                com.logamee.app.ui.components.AudiobookPlayerBar(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    isOnSourcePage = isOnSourcePage,
                    onOpenSource = { route ->
                        if (!isOnSourcePage) {
                            runCatching {
                                navController.navigate(route) {
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}
