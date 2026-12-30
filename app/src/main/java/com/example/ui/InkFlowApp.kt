package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.repository.InkFlowRepository
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.HistoryBookmarksScreen
import com.example.ui.screens.ImportScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.InkFlowTheme
import com.example.ui.viewmodel.AppMessage
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.DiscoverViewModel
import com.example.ui.viewmodel.ReaderViewModel
import com.example.ui.viewmodel.SeriesDetailViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val LIBRARY = "library"
    const val DISCOVER = "discover"
    const val IMPORT = "import"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val DETAIL = "detail/{seriesId}"
    const val READER = "reader/{seriesId}/{chapterId}?page={page}"

    fun detail(seriesId: String) = "detail/${Uri.encode(seriesId)}"
    fun reader(seriesId: String, chapterId: String, page: Int? = null): String {
        val base = "reader/${Uri.encode(seriesId)}/${Uri.encode(chapterId)}"
        return if (page != null) "$base?page=$page" else "$base?page=-1"
    }
}

private enum class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LIBRARY(Routes.LIBRARY, R.string.nav_library, Icons.Rounded.LocalLibrary, Icons.Outlined.LocalLibrary, "nav_library"),
    DISCOVER(Routes.DISCOVER, R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    IMPORT(Routes.IMPORT, R.string.nav_import, Icons.Rounded.FileUpload, Icons.Outlined.FileUpload, "nav_import"),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun InkFlowApp(repository: InkFlowRepository) {
    val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory(repository))
    val discoverViewModel: DiscoverViewModel = viewModel(factory = DiscoverViewModel.Factory(repository))

    val preferences by appViewModel.preferences.collectAsStateWithLifecycle()
    val libraryState by appViewModel.libraryState.collectAsStateWithLifecycle()
    val history by appViewModel.history.collectAsStateWithLifecycle()
    val bookmarks by appViewModel.bookmarks.collectAsStateWithLifecycle()
    val storageBytes by appViewModel.localStorageBytes.collectAsStateWithLifecycle()
    val discoverState by discoverViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        appViewModel.messages.collect { message ->
            val text = when (message) {
                is AppMessage.Info -> message.text
                is AppMessage.Error -> message.text
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val showTopLevelChrome = currentRoute in TopLevelTab.entries.map { it.route }
    val isReaderRoute = currentRoute?.startsWith("reader/") == true

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    InkFlowTheme(darkTheme = preferences.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp && showTopLevelChrome

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = if (isReaderRoute) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                bottomBar = {
                    if (showTopLevelChrome && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 0.dp
                        ) {
                            TopLevelTab.entries.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            TopLevelTab.entries.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("${tab.testTag}_rail")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.LIBRARY,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.LIBRARY) {
                            LibraryScreen(
                                uiState = libraryState,
                                onOriginFilterSelect = appViewModel::selectOriginFilter,
                                onSearchQueryChange = appViewModel::updateLibrarySearch,
                                onSortChange = appViewModel::updateLibrarySort,
                                onSeriesClick = { series ->
                                    navController.navigate(Routes.detail(series.id))
                                },
                                onResumeClick = { series ->
                                    val chId = series.lastReadChapterId
                                    if (chId != null) {
                                        navController.navigate(
                                            Routes.reader(series.id, chId, series.lastReadPageIndex)
                                        )
                                    } else {
                                        navController.navigate(Routes.detail(series.id))
                                    }
                                },
                                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                                onGoToDiscover = { navigateToTab(Routes.DISCOVER) },
                                onGoToImport = { navigateToTab(Routes.IMPORT) }
                            )
                        }

                        composable(Routes.DISCOVER) {
                            val libraryIds = remember(libraryState.allItems) {
                                libraryState.allItems.map { it.id }.toSet()
                            }
                            DiscoverScreen(
                                uiState = discoverState,
                                libraryIds = libraryIds,
                                onQueryChange = discoverViewModel::onQueryChange,
                                onSearchSubmit = discoverViewModel::submitSearch,
                                onOriginSelect = discoverViewModel::selectOrigin,
                                onStatusSelect = discoverViewModel::selectStatus,
                                onLoadMore = discoverViewModel::loadMore,
                                onRetry = discoverViewModel::retry,
                                onSeriesClick = { catalogSeries ->
                                    scope.launch {
                                        val id = discoverViewModel.cacheForNavigation(catalogSeries)
                                        navController.navigate(Routes.detail(id))
                                    }
                                }
                            )
                        }

                        composable(Routes.IMPORT) {
                            val localSeries = remember(libraryState.allItems) {
                                libraryState.allItems.filter { it.isLocal }
                            }
                            ImportScreen(
                                localSeries = localSeries,
                                isImporting = libraryState.isImporting,
                                onImportCbz = { uri, title, origin ->
                                    appViewModel.importCbz(uri, title, origin) { newSeriesId ->
                                        navController.navigate(Routes.detail(newSeriesId))
                                    }
                                },
                                onImportImages = { uris, title, origin ->
                                    appViewModel.importImages(uris, title, origin) { newSeriesId ->
                                        navController.navigate(Routes.detail(newSeriesId))
                                    }
                                },
                                onSeriesClick = { series ->
                                    navController.navigate(Routes.detail(series.id))
                                },
                                onDeleteLocalSeries = { series ->
                                    appViewModel.deleteSeries(series.id, series.title)
                                }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                localStorageBytes = storageBytes,
                                onDarkThemeChange = appViewModel::setDarkTheme,
                                onDefaultMangaModeChange = appViewModel::setDefaultMangaMode,
                                onDefaultManhwaModeChange = appViewModel::setDefaultManhwaMode,
                                onDefaultManhuaModeChange = appViewModel::setDefaultManhuaMode,
                                onReaderBgChange = appViewModel::setReaderBackground,
                                onKeepScreenOnChange = appViewModel::setKeepScreenOn,
                                onTapNavigationChange = appViewModel::setTapNavigation,
                                onDataSaverChange = appViewModel::setDataSaver,
                                onIncludeSuggestiveChange = appViewModel::setIncludeSuggestive,
                                onClearCache = appViewModel::clearPageCache
                            )
                        }

                        composable(Routes.HISTORY) {
                            HistoryBookmarksScreen(
                                history = history,
                                bookmarks = bookmarks,
                                onBack = { navController.popBackStack() },
                                onResumeSeries = { series ->
                                    val chId = series.lastReadChapterId
                                    if (chId != null) {
                                        navController.navigate(
                                            Routes.reader(series.id, chId, series.lastReadPageIndex)
                                        )
                                    } else {
                                        navController.navigate(Routes.detail(series.id))
                                    }
                                },
                                onOpenSeriesDetail = { id ->
                                    navController.navigate(Routes.detail(id))
                                },
                                onOpenBookmark = { bm ->
                                    navController.navigate(
                                        Routes.reader(bm.seriesId, bm.chapterId, bm.pageIndex)
                                    )
                                },
                                onDeleteBookmark = appViewModel::deleteBookmark,
                                onClearHistory = appViewModel::clearHistory
                            )
                        }

                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("seriesId") { type = NavType.StringType })
                        ) { entry ->
                            val seriesId = Uri.decode(entry.arguments?.getString("seriesId").orEmpty())
                            val detailVm: SeriesDetailViewModel = viewModel(
                                key = "detail_$seriesId",
                                factory = SeriesDetailViewModel.Factory(seriesId, repository)
                            )
                            val series by detailVm.series.collectAsStateWithLifecycle()
                            val chapters by detailVm.chapters.collectAsStateWithLifecycle()
                            val seriesBookmarks by detailVm.bookmarks.collectAsStateWithLifecycle()
                            val isRefreshing by detailVm.isRefreshing.collectAsStateWithLifecycle()
                            val errorMessage by detailVm.errorMessage.collectAsStateWithLifecycle()
                            val sortAscending by detailVm.sortAscending.collectAsStateWithLifecycle()

                            SeriesDetailScreen(
                                series = series,
                                chapters = chapters,
                                bookmarks = seriesBookmarks,
                                isRefreshing = isRefreshing,
                                errorMessage = errorMessage,
                                sortAscending = sortAscending,
                                onBack = { navController.popBackStack() },
                                onToggleLibrary = detailVm::toggleLibrary,
                                onRefresh = detailVm::refresh,
                                onToggleSortOrder = detailVm::toggleSortOrder,
                                onSetPreferredMode = detailVm::setPreferredReadingMode,
                                onChapterClick = { chapter, jumpPage ->
                                    navController.navigate(
                                        Routes.reader(seriesId, chapter.id, jumpPage)
                                    )
                                },
                                onToggleChapterRead = detailVm::toggleChapterRead,
                                onMarkAllRead = detailVm::markAllRead,
                                onAppendLocalChapter = detailVm::appendLocalChapter,
                                onDeleteBookmark = detailVm::deleteBookmark
                            )
                        }

                        composable(
                            route = Routes.READER,
                            arguments = listOf(
                                navArgument("seriesId") { type = NavType.StringType },
                                navArgument("chapterId") { type = NavType.StringType },
                                navArgument("page") {
                                    type = NavType.IntType
                                    defaultValue = -1
                                }
                            )
                        ) { entry ->
                            val seriesId = Uri.decode(entry.arguments?.getString("seriesId").orEmpty())
                            val chapterId = Uri.decode(entry.arguments?.getString("chapterId").orEmpty())
                            val pageArg = entry.arguments?.getInt("page") ?: -1
                            val initialPage = if (pageArg >= 0) pageArg else null

                            val readerVm: ReaderViewModel = viewModel(
                                key = "reader_${seriesId}_$chapterId",
                                factory = ReaderViewModel.Factory(
                                    seriesId = seriesId,
                                    chapterId = chapterId,
                                    initialPage = initialPage,
                                    repository = repository
                                )
                            )
                            val readerState by readerVm.uiState.collectAsStateWithLifecycle()

                            ReaderScreen(
                                uiState = readerState,
                                onBack = { navController.popBackStack() },
                                onPageChanged = readerVm::onPageChanged,
                                onSetReadingMode = readerVm::setReadingMode,
                                onSetBackground = readerVm::setBackground,
                                onSetKeepScreenOn = readerVm::setKeepScreenOn,
                                onToggleBookmark = readerVm::toggleBookmarkCurrentPage,
                                onPrevChapter = readerVm::openPrevChapter,
                                onNextChapter = readerVm::openNextChapter,
                                onRetry = readerVm::retry
                            )
                        }
                    }
                }
            }
        }
    }
}
