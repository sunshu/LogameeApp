package com.logamee.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.logamee.app.data.remote.NetworkModule
import com.logamee.app.data.repository.LogameeRepository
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

    LaunchedEffect(Unit) {
        repository.init()
        startDestination = if (!repository.accessToken.isNullOrBlank()) {
            MainTab.COURSES.route
        } else {
            "login"
        }
        isInitialized = true
    }

    if (!isInitialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = MainTab.entries.any { it.route == currentRoute }

    fun openReader(url: String, title: String) {
        val encodedUrl = Uri.encode(url)
        val encodedTitle = Uri.encode(title)
        navController.navigate("reader?url=$encodedUrl&title=$encodedTitle")
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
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
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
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
                        val url = "${NetworkModule.WEB_BASE_URL}/course-learning/$courseId/$lessonId?via=catalog"
                        openReader(url, title)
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
                        openReader("${NetworkModule.WEB_BASE_URL}/notifications", "消息通知中心")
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
                        val url = "${NetworkModule.WEB_BASE_URL}/course-learning/$cid/$lid?via=catalog"
                        openReader(url, title)
                    },
                    onOpenQaDetail = { qid ->
                        navController.navigate("qa_detail/$qid")
                    }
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

            composable(
                route = "reader?url={url}&title={title}",
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType; defaultValue = "" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "教材阅读" }
                )
            ) { entry ->
                val url = entry.arguments?.getString("url").orEmpty()
                val title = entry.arguments?.getString("title").orEmpty()
                LessonReaderScreen(
                    title = title,
                    targetUrl = url,
                    accessToken = repository.accessToken,
                    refreshToken = repository.refreshToken,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
