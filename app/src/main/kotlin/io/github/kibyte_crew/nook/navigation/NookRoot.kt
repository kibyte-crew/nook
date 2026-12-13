package io.github.kibyte_crew.nook.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.albums.AlbumDetailScreen
import io.github.kibyte_crew.nook.ui.albums.AlbumsScreen
import io.github.kibyte_crew.nook.ui.backup.BackupScreen
import io.github.kibyte_crew.nook.ui.backup.GoogleServices
import io.github.kibyte_crew.nook.ui.backup.LocalGoogleServices
import io.github.kibyte_crew.nook.ui.backup.WithBackupBadges
import io.github.kibyte_crew.nook.ui.designsystem.FloatingTabBar
import io.github.kibyte_crew.nook.ui.designsystem.LocalDestinationScope
import io.github.kibyte_crew.nook.ui.designsystem.LocalSharedTransitionScope
import io.github.kibyte_crew.nook.ui.designsystem.LocalTabBarInset
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Tab
import io.github.kibyte_crew.nook.ui.designsystem.TabBarAction
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.export.ExportScreen
import io.github.kibyte_crew.nook.ui.faces.NameScreen
import io.github.kibyte_crew.nook.ui.faces.PeopleScreen
import io.github.kibyte_crew.nook.ui.faces.PersonScreen
import io.github.kibyte_crew.nook.ui.faces.ReviewScreen
import io.github.kibyte_crew.nook.ui.faces.TogetherScreen
import io.github.kibyte_crew.nook.ui.gallery.GalleryScreen
import io.github.kibyte_crew.nook.ui.importer.rememberImportLauncher
import io.github.kibyte_crew.nook.ui.lock.FailedUnlockNotice
import io.github.kibyte_crew.nook.ui.lock.PinScreen
import io.github.kibyte_crew.nook.ui.lock.PinTask
import io.github.kibyte_crew.nook.ui.lock.UnlockScreen
import io.github.kibyte_crew.nook.ui.onboarding.OnboardingScreen
import io.github.kibyte_crew.nook.ui.replaced.ReplacedScreen
import io.github.kibyte_crew.nook.ui.restore.RestoreScreen
import io.github.kibyte_crew.nook.ui.settings.FaceRestoreSheet
import io.github.kibyte_crew.nook.ui.settings.SettingsScreen
import io.github.kibyte_crew.nook.ui.show.ShowScreen
import io.github.kibyte_crew.nook.ui.stats.StatsScreen
import io.github.kibyte_crew.nook.ui.trash.LocalOfferUndo
import io.github.kibyte_crew.nook.ui.trash.TrashScreen
import io.github.kibyte_crew.nook.ui.trash.rememberTrashUndo
import io.github.kibyte_crew.nook.ui.viewer.SlideshowScreen
import io.github.kibyte_crew.nook.ui.viewer.ViewerScreen
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Gate: onboarding until a PIN exists; afterwards the vault UI, replaced by the unlock screen
 * whenever [io.github.kibyte_crew.nook.data.security.AppLock] is locked.
 *
 * The vault leaves composition while locked rather than being covered: dialogs and bottom sheets
 * are separate windows and would otherwise draw on top of the lock screen. The state holder and
 * the back-stack ViewModels bring users back to where they were.
 */
@Composable
fun NookRoot(viewModel: RootViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val vaultState = rememberSaveableStateHolder()
    val showing by viewModel.showing.collectAsStateWithLifecycle()
    // Ended here rather than when asked to leave, so the library never appears in between.
    LaunchedEffect(state.screen) { if (state.screen == Screen.LOCK) viewModel.endShow() }
    val context = LocalContext.current
    val googleServices = remember { GoogleServices.isAvailable(context) }
    CompositionLocalProvider(LocalGoogleServices provides googleServices) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Volt.Background))
            // Only entering the vault is animated. Locking must take it off the screen at once.
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    if (targetState.screen == Screen.VAULT && initialState.screen == Screen.LOCK) {
                        // The lock screen lifts off the library, which waits underneath. Both PINs alike.
                        (EnterTransition.None togetherWith slideOutVertically(tween(MOTION_MS)) { -it })
                            .apply { targetContentZIndex = -1f }
                    } else if (targetState.screen == Screen.VAULT && initialState.screen != Screen.LOADING) {
                        (fadeIn(tween(TRANSITION_MS)) + scaleIn(tween(TRANSITION_MS), initialScale = UNLOCK_SCALE))
                            .togetherWith(fadeOut(tween(TRANSITION_MS)))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                contentKey = { it.screen },
                label = "root"
            ) { shown ->
                when (shown.screen) {
                    Screen.LOADING -> Unit
                    Screen.ONBOARDING -> OnboardingNavHost()
                    Screen.LOCK -> UnlockScreen()
                    Screen.REPLACED -> ReplacedScreen()
                    // Asked of the live state too: a screen on its way out stays composed, and the
                    // vault must be gone the moment it is locked.
                    Screen.VAULT -> if (state.screen == Screen.VAULT) {
                        val decoy = (shown as RootState.Vault).decoy
                        val show = showing
                        if (show != null) {
                            ShowScreen(show)
                        } else {
                            // Each vault keeps its own place, so neither shows the other's screens.
                            vaultState.SaveableStateProvider(if (decoy) "other" else "vault") {
                                WithBackupBadges(decoy) { VaultNavHost(decoy) }
                                if (!decoy) {
                                    FailedUnlockNotice()
                                    FaceRestoreSheet()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class Screen { LOADING, ONBOARDING, LOCK, REPLACED, VAULT }

private val RootState.screen
    get() = when (this) {
        RootState.Loading -> Screen.LOADING
        RootState.Onboarding -> Screen.ONBOARDING
        is RootState.Vault -> when {
            locked -> Screen.LOCK
            replaced -> Screen.REPLACED
            else -> Screen.VAULT
        }
    }

private const val UNLOCK_SCALE = 0.96f
private val VIEWER_BAR_HEIGHT = 150.dp

@Composable
private fun OnboardingNavHost() {
    val nav = rememberNavController()
    NavHost(
        nav,
        startDestination = WelcomeRoute,
        enterTransition = { enterScreen(slide = true) },
        exitTransition = { exitScreen(slide = false) },
        popEnterTransition = { enterScreen(slide = false) },
        popExitTransition = { exitScreen(slide = true) },
        predictivePopEnterTransition = { enterScreen(slide = false) },
        predictivePopExitTransition = { exitScreen(slide = true) }
    ) {
        composable<WelcomeRoute> {
            OnboardingScreen(
                onSetPin = { nav.navigate(PinRoute(PinTask.SET.name)) },
                onRestore = { nav.navigate(RestoreRoute) }
            )
        }
        composable<RestoreRoute> { RestoreScreen(onBack = nav::popBackStack) }
        composable<PinRoute> { PinScreen(onDone = nav::popBackStack) }
    }
}

private data class TopLevel(val route: Any, val routeClass: KClass<*>, val icon: ImageVector, val label: Int)

private val topLevels = listOf(
    TopLevel(GalleryRoute, GalleryRoute::class, Icons.Outlined.PhotoLibrary, R.string.nav_photos),
    TopLevel(AlbumsRoute, AlbumsRoute::class, Icons.Outlined.PhotoAlbum, R.string.nav_albums),
    TopLevel(SettingsRoute, SettingsRoute::class, Icons.Outlined.Settings, R.string.nav_settings)
)

private fun NavBackStackEntry.isTab() = topLevels.any { destination.hasRoute(it.routeClass) }

private fun NavBackStackEntry.isViewer() =
    destination.hasRoute(ViewerRoute::class) || destination.hasRoute(SlideshowRoute::class)

/** Sideways movement is for going deeper or back. Tab switches and the viewer only fade. */
private fun slides(from: NavBackStackEntry, to: NavBackStackEntry) =
    !(from.isTab() && to.isTab()) && !from.isViewer() && !to.isViewer()

/**
 * The bottom bar floats over the navigation host instead of resizing it. Each destination reserves
 * its own bottom space, so nothing shifts while one screen animates into another.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VaultNavHost(decoy: Boolean) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    var selecting by remember { mutableStateOf(false) }
    // Hosted here so the floating bar and the empty gallery share one picker and progress dialog.
    val importPhotos = rememberImportLauncher(decoy)
    var creatingAlbum by rememberSaveable { mutableStateOf(false) }
    val libraryToTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val onTab = topLevels.any { t -> destination?.hierarchy?.any { it.hasRoute(t.routeClass) } == true }
    // Selection mode puts its own actions where the tabs are.
    val showBottomBar = onTab && !selecting

    val density = LocalDensity.current
    val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var measuredBar by remember { mutableStateOf<Dp?>(null) }
    val barHeight = measuredBar ?: (76.dp + systemBar)
    val undoHost = remember { SnackbarHostState() }
    val offerUndo = rememberTrashUndo(undoHost)

    Box(Modifier.fillMaxSize()) {
        SharedTransitionLayout(Modifier) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this, LocalOfferUndo provides offerUndo) {
                NavHost(
                    nav,
                    startDestination = GalleryRoute,
                    enterTransition = { enterScreen(slides(initialState, targetState)) },
                    // The screen left behind drifts the other way, and drifts back on return.
                    exitTransition = { exitScreen(slides(initialState, targetState), toStart = true) },
                    popEnterTransition = { enterScreen(slides(initialState, targetState), fromStart = true) },
                    popExitTransition = { exitScreen(slides(initialState, targetState)) },
                    predictivePopEnterTransition = { enterScreen(slides(initialState, targetState), fromStart = true) },
                    predictivePopExitTransition = { exitScreen(slides(initialState, targetState)) }
                ) {
                    composable<GalleryRoute> {
                        TabDestination(barHeight) {
                            GalleryScreen(
                                onOpenItem = { id -> nav.navigate(ViewerRoute(id.value)) },
                                onSelectionActive = { selecting = it },
                                onImport = importPhotos,
                                onOpenBackup = { nav.navigate(BackupRoute) },
                                onOpenHighlight = { nav.navigate(SlideshowRoute(highlight = it.key)) },
                                toTop = libraryToTop
                            )
                        }
                    }
                    composable<AddToAlbumRoute> {
                        Destination {
                            GalleryScreen(
                                addToAlbumId = it.toRoute<AddToAlbumRoute>().albumId,
                                onOpenItem = { },
                                onDone = nav::popBackStack
                            )
                        }
                    }
                    composable<AlbumsRoute> {
                        TabDestination(barHeight) {
                            AlbumsScreen(
                                onOpenAlbum = { id -> nav.navigate(AlbumDetailRoute(id.value)) },
                                onOpenTrash = { nav.navigate(TrashRoute) },
                                onOpenPerson = { id -> nav.navigate(PersonRoute(id)) },
                                onOpenPeople = { nav.navigate(PeopleRoute) },
                                creating = creatingAlbum,
                                onCreate = { creatingAlbum = true },
                                onCreatingDone = { creatingAlbum = false }
                            )
                        }
                    }
                    composable<AlbumDetailRoute> {
                        val albumId = it.toRoute<AlbumDetailRoute>().albumId
                        Destination {
                            AlbumDetailScreen(
                                onBack = nav::popBackStack,
                                onOpenItem = { id -> nav.navigate(ViewerRoute(id.value, albumId)) },
                                onAddItems = { nav.navigate(AddToAlbumRoute(albumId)) },
                                onSlideshow = { nav.navigate(SlideshowRoute(albumId)) }
                            )
                        }
                    }
                    composable<PeopleRoute> {
                        Destination {
                            PeopleScreen(
                                onBack = nav::popBackStack,
                                onOpenPerson = { id -> nav.navigate(PersonRoute(id)) },
                                onReview = { nav.navigate(FaceReviewRoute) },
                                onName = { nav.navigate(NamePeopleRoute) },
                                onTogether = { ids -> nav.navigate(TogetherRoute(ids.joinToString(","))) }
                            )
                        }
                    }
                    composable<NamePeopleRoute> {
                        Destination { NameScreen(onBack = nav::popBackStack) }
                    }
                    composable<TogetherRoute> {
                        Destination {
                            TogetherScreen(
                                onBack = nav::popBackStack,
                                onOpenItem = { id, ids -> nav.navigate(ViewerRoute(id.value, together = ids)) }
                            )
                        }
                    }
                    composable<FaceReviewRoute> {
                        Destination { ReviewScreen(onBack = nav::popBackStack) }
                    }
                    composable<PersonRoute> {
                        val personId = it.toRoute<PersonRoute>().personId
                        Destination {
                            PersonScreen(
                                onBack = nav::popBackStack,
                                onOpenItem = { id -> nav.navigate(ViewerRoute(id.value, personId = personId)) },
                                onSlideshow = { nav.navigate(SlideshowRoute(personId = personId)) },
                                onTogether = { nav.navigate(TogetherRoute(personId)) }
                            )
                        }
                    }
                    composable<TrashRoute> {
                        Destination {
                            TrashScreen(
                                onBack = nav::popBackStack,
                                onOpenItem = { nav.navigate(ViewerRoute(it.value, trashed = true)) }
                            )
                        }
                    }
                    composable<StatsRoute> {
                        Destination {
                            StatsScreen(
                                onBack = nav::popBackStack,
                                onOpenItem = { nav.navigate(ViewerRoute(it.value)) }
                            )
                        }
                    }
                    composable<SettingsRoute> {
                        TabDestination(barHeight) {
                            SettingsScreen(
                                onPin = { nav.navigate(PinRoute(it.name)) },
                                onBackup = { nav.navigate(BackupRoute) },
                                onExport = { nav.navigate(ExportRoute) },
                                onStats = { nav.navigate(StatsRoute) },
                                onFaces = { nav.navigate(PeopleRoute) },
                                onNamePeople = { nav.navigate(NamePeopleRoute) },
                                onCheckFaces = { nav.navigate(FaceReviewRoute) }
                            )
                        }
                    }
                    composable<PinRoute> { Destination { PinScreen(onDone = nav::popBackStack) } }
                    composable<ExportRoute> { Destination { ExportScreen(onBack = nav::popBackStack) } }
                    composable<BackupRoute> {
                        Destination {
                            BackupScreen(
                                onBack = nav::popBackStack,
                                onExport = { nav.navigate(ExportRoute) },
                                onRestore = { nav.navigate(RestoreRoute) }
                            )
                        }
                    }
                    composable<RestoreRoute> { Destination { RestoreScreen(onBack = nav::popBackStack) } }
                    composable<SlideshowRoute> {
                        Destination(PaddingValues()) { SlideshowScreen(onBack = nav::popBackStack) }
                    }
                    // Full bleed: the viewer handles system bars itself.
                    composable<ViewerRoute> {
                        Destination(PaddingValues()) {
                            ViewerScreen(
                                onBack = nav::popBackStack,
                                onOpenPerson = { id -> nav.navigate(PersonRoute(id)) },
                                onOpenAlbum = { id -> nav.navigate(AlbumDetailRoute(id.value)) }
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = showBottomBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(TRANSITION_MS)),
            exit = fadeOut(tween(TRANSITION_MS))
        ) {
            fun isOn(t: TopLevel) = destination?.hierarchy?.any { it.hasRoute(t.routeClass) } == true
            fun open(t: TopLevel) {
                // A tap on Library while already there goes back to the start of it.
                if (t.route == GalleryRoute && destination?.hasRoute(GalleryRoute::class) == true) {
                    libraryToTop.tryEmit(Unit)
                }
                nav.navigate(t.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            run {
                FloatingTabBar(
                    tabs = topLevels.map { t -> Tab(stringResource(t.label), t.icon, isOn(t)) { open(t) } },
                    modifier = Modifier.onSizeChanged { measuredBar = with(density) { it.height.toDp() } },
                    action = when {
                        destination?.hasRoute(GalleryRoute::class) == true ->
                            TabBarAction(Icons.Outlined.Add, stringResource(R.string.action_import), importPhotos)
                        destination?.hasRoute(AlbumsRoute::class) == true ->
                            TabBarAction(Icons.Outlined.Add, stringResource(R.string.album_new)) {
                                creatingAlbum = true
                            }
                        else -> null
                    }
                )
            }
        }
        SnackbarHost(
            undoHost,
            Modifier.align(Alignment.BottomCenter).padding(
                bottom = when {
                    showBottomBar -> barHeight
                    // Clear of the viewer's own actions.
                    backStack?.isViewer() == true -> systemBar + VIEWER_BAR_HEIGHT
                    else -> systemBar
                }
            )
        )
    }
}

/** A tab screen draws to the bottom edge and scrolls under the floating bar. */
@Composable
private fun AnimatedVisibilityScope.TabDestination(barHeight: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTabBarInset provides barHeight) {
        Destination(PaddingValues(), content)
    }
}

/** [padding] defaults to the system navigation bar. */
@Composable
private fun AnimatedVisibilityScope.Destination(padding: PaddingValues? = null, content: @Composable () -> Unit) {
    val reserved = padding
        ?: PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    CompositionLocalProvider(LocalDestinationScope provides this) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.background(Volt.Background).padding(reserved).consumeWindowInsets(reserved)) { content() }
        }
    }
}
