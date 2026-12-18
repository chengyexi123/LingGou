package com.linggou.app

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.linggou.app.core.designsystem.LaunchCurtainIntroOverlay
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LingGouTheme
import com.linggou.app.core.designsystem.LiquidGlassBottomBar
import com.linggou.app.core.designsystem.NavTabItem
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.designsystem.SunsetCanvas
import com.linggou.app.core.designsystem.rememberReducedMotion
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.feature.gallery.ExampleDetailScreen
import com.linggou.app.feature.gallery.GalleryScreen
import com.linggou.app.feature.profile.AiApiSettingsScreen
import com.linggou.app.feature.profile.ProfileScreen
import com.linggou.app.feature.profile.SettingsScreen
import com.linggou.app.feature.project.ProjectWorkspaceScreen
import com.linggou.app.feature.themes.ThemesScreen
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

private object Routes {
    const val GALLERY = "gallery"
    const val THEMES = "themes"
    const val PROJECT = "project"
    const val PROFILE = "profile"
    const val DETAIL = "detail/{id}"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "ai_settings"
}

private val MainTabs = listOf(
    NavTabItem(Routes.GALLERY, "灵感", Icons.Rounded.GridView),
    NavTabItem(Routes.THEMES, "创作", Icons.Rounded.Lightbulb),
    NavTabItem(Routes.PROJECT, "作品", Icons.Rounded.AutoAwesomeMotion),
    NavTabItem(Routes.PROFILE, "我的", Icons.Rounded.Person),
)

private fun tabOrder(route: String?): Int = when (route) {
    Routes.GALLERY -> 0
    Routes.THEMES -> 1
    Routes.PROJECT -> 2
    Routes.PROFILE -> 3
    else -> -1
}

@Composable
fun LingGouApp() {
    val context = LocalContext.current
    val sessionStore = remember(context) { SessionStore(context.applicationContext) }
    val repo = remember(context) { LingGouRepository(context.applicationContext, sessionStore) }
    val session by sessionStore.sessionFlow.collectAsState(initial = SessionState())

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val hazeState = remember { HazeState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    var showLaunchIntro by rememberSaveable { mutableStateOf(true) }
    var pendingInterviewProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    val introRevealProgress = remember {
        mutableFloatStateOf(if (reducedMotion || !showLaunchIntro) 1f else 0f)
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LingGouTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LingGouColors.PorcelainBase),
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val reveal = if (reducedMotion || !showLaunchIntro) {
                            1f
                        } else {
                            introRevealProgress.floatValue
                        }
                        val contentScale = 0.955f + 0.045f * reveal
                        scaleX = contentScale
                        scaleY = contentScale
                    },
                containerColor = Color.Transparent,
                contentColor = LingGouColors.EspressoInk,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (currentRoute?.startsWith("detail") == true) 80.dp else 84.dp),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = CircleShape,
                            containerColor = Color(0xFF252A34),
                            contentColor = Color.White,
                        )
                    }
                },
            ) { _ ->
                Box(modifier = Modifier.fillMaxSize()) {
                    SunsetCanvas(hazeState = hazeState) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.GALLERY,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                if (reducedMotion) {
                                    EnterTransition.None
                                } else {
                                    val fromIdx = tabOrder(initialState.destination.route)
                                    val toIdx = tabOrder(targetState.destination.route)
                                    when {
                                        targetState.destination.route == Routes.DETAIL ||
                                            targetState.destination.route == Routes.SETTINGS ||
                                            targetState.destination.route == Routes.AI_SETTINGS -> {
                                            slideInVertically(StringersMotion.PageSlideSpringIntOffset) { (it * 0.12f).toInt() } +
                                                scaleIn(StringersMotion.PageSlideSpringFloat, initialScale = 0.94f) +
                                                fadeIn(StringersMotion.PageSlideSpringFloat)
                                        }
                                        fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx -> {
                                            val dir = if (toIdx > fromIdx) 1 else -1
                                            slideInHorizontally(StringersMotion.PageSlideSpringIntOffset) { dir * (it * 0.22f).toInt() } +
                                                fadeIn(StringersMotion.PageSlideSpringFloat)
                                        }
                                        else -> fadeIn(StringersMotion.PageSlideSpringFloat)
                                    }
                                }
                            },
                            exitTransition = {
                                if (reducedMotion) {
                                    ExitTransition.None
                                } else {
                                    val fromIdx = tabOrder(initialState.destination.route)
                                    val toIdx = tabOrder(targetState.destination.route)
                                    when {
                                        fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx -> {
                                            val dir = if (toIdx > fromIdx) 1 else -1
                                            slideOutHorizontally(StringersMotion.PageSlideSpringIntOffset) { -dir * (it * 0.14f).toInt() } +
                                                fadeOut(StringersMotion.PageSlideSpringFloat)
                                        }
                                        else -> fadeOut(StringersMotion.PageSlideSpringFloat)
                                    }
                                }
                            },
                            popEnterTransition = {
                                if (reducedMotion) {
                                    EnterTransition.None
                                } else {
                                    fadeIn(StringersMotion.PageSlideSpringFloat)
                                }
                            },
                            popExitTransition = {
                                if (reducedMotion) {
                                    ExitTransition.None
                                } else if (
                                    initialState.destination.route == Routes.DETAIL ||
                                    initialState.destination.route == Routes.SETTINGS ||
                                    initialState.destination.route == Routes.AI_SETTINGS
                                ) {
                                    slideOutVertically(StringersMotion.PageSlideSpringIntOffset) { (it * 0.10f).toInt() } +
                                        scaleOut(StringersMotion.PageSlideSpringFloat, targetScale = 0.96f) +
                                        fadeOut(StringersMotion.PageSlideSpringFloat)
                                } else {
                                    fadeOut(StringersMotion.PageSlideSpringFloat)
                                }
                            },
                        ) {
                            composable(Routes.GALLERY) {
                                GalleryScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                                    onRequireLogin = { navigateTopTab(Routes.PROFILE) },
                                    onShowMessage = ::showMessage,
                                )
                            }

                            composable(Routes.THEMES) {
                                ThemesScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onRequireLogin = { navigateTopTab(Routes.PROFILE) },
                                    onOpenGallery = { navigateTopTab(Routes.GALLERY) },
                                    onProjectCreated = { projectId ->
                                        pendingInterviewProjectId = projectId
                                        navigateTopTab(Routes.PROJECT)
                                    },
                                    onShowMessage = ::showMessage,
                                )
                            }

                            composable(Routes.PROJECT) {
                                ProjectWorkspaceScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onRequireLogin = { navigateTopTab(Routes.PROFILE) },
                                    onOpenGalleryItem = { id -> navController.navigate("detail/$id") },
                                    onOpenGallery = { navigateTopTab(Routes.GALLERY) },
                                    pendingInterviewProjectId = pendingInterviewProjectId,
                                    onConsumePendingInterview = { pendingInterviewProjectId = null },
                                    onShowMessage = ::showMessage,
                                )
                            }

                            composable(Routes.PROFILE) {
                                ProfileScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onShowMessage = ::showMessage,
                                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onBack = { navController.popBackStack() },
                                    onOpenAiSettings = { navController.navigate(Routes.AI_SETTINGS) },
                                    onShowMessage = ::showMessage,
                                )
                            }

                            composable(Routes.AI_SETTINGS) {
                                AiApiSettingsScreen(
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onBack = { navController.popBackStack() },
                                    onShowMessage = ::showMessage,
                                )
                            }

                            composable(
                                route = Routes.DETAIL,
                                arguments = listOf(navArgument("id") { type = NavType.IntType }),
                            ) { entry ->
                                val id = entry.arguments?.getInt("id") ?: 1
                                ExampleDetailScreen(
                                    exampleId = id,
                                    repo = repo,
                                    session = session,
                                    hazeState = hazeState,
                                    onBack = { navController.popBackStack() },
                                    onRequireLogin = { navigateTopTab(Routes.PROFILE) },
                                    onCollectedToProject = { _ -> navigateTopTab(Routes.PROJECT) },
                                    onShowMessage = ::showMessage,
                                )
                            }
                        }
                    }

                    if (currentRoute in MainTabs.map { it.route }) {
                        LiquidGlassBottomBar(
                            hazeState = hazeState,
                            tabs = MainTabs,
                            currentRoute = currentRoute,
                            onTabClick = { tab -> navigateTopTab(tab.route) },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }

            if (showLaunchIntro) {
                LaunchCurtainIntroOverlay(
                    onRevealProgressChanged = { progress ->
                        introRevealProgress.floatValue = progress
                    },
                    onFinished = {
                        introRevealProgress.floatValue = 1f
                        showLaunchIntro = false
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
