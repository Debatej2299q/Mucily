package dev.mucily.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.mucily.MainViewModel
import dev.mucily.PlaybackState
import dev.mucily.ui.components.AmbientBackground
import dev.mucily.ui.components.MucilyBottomBar
import dev.mucily.ui.components.MiniPlayer
import dev.mucily.ui.components.topLevelRoutes
import dev.mucily.ui.screens.DiscoverScreen
import dev.mucily.ui.screens.HomeScreen
import dev.mucily.ui.screens.LibraryScreen
import dev.mucily.ui.screens.LikedScreen
import dev.mucily.ui.screens.PlayerScreen
import dev.mucily.ui.screens.PlaylistScreen
import dev.mucily.ui.screens.StudioScreen
import dev.mucily.ui.theme.MucilyTheme
import dev.mucily.ui.theme.Ink

@Composable
fun MucilyRoot(vm: MainViewModel) {
    val mood by vm.mood.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()

    MucilyTheme(mood) {
        val nav = rememberNavController()
        val snackbar = remember { SnackbarHostState() }
        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route
        val showChrome = route == null || route in topLevelRoutes

        var askedPermission by rememberSaveable { mutableStateOf(false) }
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { vm.onPermissionResult() }

        var askedNotifications by rememberSaveable { mutableStateOf(false) }
        val notificationLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted -> vm.onNotificationPermissionResult(granted) }

        LaunchedEffect(Unit) {
            // Read the value instead of collecting the whole library here:
            // every play-count/favourite update would otherwise recompose
            // the entire navigation tree.
            if (!vm.library.value.permission && !askedPermission) {
                askedPermission = true
                permissionLauncher.launch(vm.requiredPermissions())
            }
        }

        // Android 13+: the playback notification needs its own grant. Ask as
        // soon as something starts playing instead of silently hiding the
        // lock-screen / shade controls.
        LaunchedEffect(playback.isPlaying) {
            if (playback.isPlaying && !askedNotifications && !vm.hasNotificationPermission()) {
                askedNotifications = true
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        LaunchedEffect(Unit) {
            vm.messages.collect { message ->
                snackbar.showSnackbar(message)
            }
        }

        fun navigateTopLevel(target: String) {
            if (route == target) return
            nav.navigate(target) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(Ink),
        ) {
            if (settings.showAmbient) {
                AmbientBackground(mood)
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (showChrome) {
                        Column(Modifier.navigationBarsPadding()) {
                            if (playback.track != null) {
                                MiniPlayerHost(
                                    vm = vm,
                                    playback = playback,
                                    accent = mood.accent,
                                    onOpen = { nav.navigate("player") },
                                    onToggle = { vm.togglePlay() },
                                    onNext = { vm.next() },
                                )
                            }
                            MucilyBottomBar(
                                currentRoute = route,
                                onNavigate = { navigateTopLevel(it) },
                                accent = mood.accent,
                            )
                        }
                    }
                },
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "home",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    composable("home") {
                        HomeScreen(
                            vm = vm,
                            onOpenPlayer = { nav.navigate("player") },
                            onOpenPlaylist = { id -> nav.navigate("playlist/$id") },
                            onOpenLiked = { nav.navigate("liked") },
                            onOpenDiscover = { navigateTopLevel("discover") },
                            onOpenStudio = { navigateTopLevel("studio") },
                            onRequestPermission = { permissionLauncher.launch(vm.requiredPermissions()) },
                        )
                    }
                    composable("library") {
                        LibraryScreen(
                            vm = vm,
                            onOpenPlaylist = { id -> nav.navigate("playlist/$id") },
                            onRequestPermission = { permissionLauncher.launch(vm.requiredPermissions()) },
                        )
                    }
                    composable("discover") {
                        DiscoverScreen(vm)
                    }
                    composable("studio") {
                        StudioScreen(
                            vm = vm,
                            onRequestPermission = { permissionLauncher.launch(vm.requiredPermissions()) },
                        )
                    }
                    composable("player") {
                        PlayerScreen(vm = vm, onBack = { nav.popBackStack() })
                    }
                    composable("liked") {
                        LikedScreen(vm = vm, onBack = { nav.popBackStack() })
                    }
                    composable(
                        route = "playlist/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                    ) { entry ->
                        PlaylistScreen(
                            vm = vm,
                            playlistId = entry.arguments?.getLong("id") ?: 0L,
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Collects the position clock inside the bottom bar, so the tick never
 * propagates up into the navigation host.
 */
@Composable
private fun MiniPlayerHost(
    vm: MainViewModel,
    playback: PlaybackState,
    accent: Color,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    val track = playback.track ?: return
    val position by vm.positionMs.collectAsStateWithLifecycle()
    val progress = if (playback.durationMs > 0L) {
        (position.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    MiniPlayer(
        track = track,
        artwork = playback.artwork,
        isPlaying = playback.isPlaying,
        isBuffering = playback.isBuffering,
        progress = progress,
        accent = accent,
        onOpen = onOpen,
        onToggle = onToggle,
        onNext = onNext,
    )
}
