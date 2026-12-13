package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeTab
import dev.sagor.mika.youtube.ui.components.AddToYouTubePlaylistSheet
import dev.sagor.mika.youtube.ui.components.YouTubeAccountSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.shareYouTubeVideoLink
import dev.sagor.mika.youtube.viewmodel.YouTubeMainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeMainScreen(
    viewModel: YouTubeMainViewModel,
    bottomNavVisible: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWatch: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenYouTubeSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val feedState by viewModel.homeFeedState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingHome.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val history by viewModel.historyState.collectAsStateWithLifecycle()
    val library by viewModel.libraryState.collectAsStateWithLifecycle()
    val account by viewModel.accountState.collectAsStateWithLifecycle()
    val channels by viewModel.subscribedChannels.collectAsStateWithLifecycle()
    val playlists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val playlistSortOrder by viewModel.playlistSortOrder.collectAsStateWithLifecycle()

    var showAccountSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistTargetVideo by remember { mutableStateOf<Video?>(null) }

    val tabs = YouTubeTab.entries
    val pagerState = rememberPagerState(
        initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0),
        pageCount = { tabs.size }
    )

    LaunchedEffect(selectedTab) {
        val targetIdx = tabs.indexOf(selectedTab).coerceAtLeast(0)
        if (pagerState.currentPage != targetIdx) {
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                tabs.getOrNull(page)?.let { viewModel.selectTab(it) }
            }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val res = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.undoActionLabel,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                event.onUndo?.invoke()
            }
        }
    }

    if (showAccountSheet) {
        YouTubeAccountSheet(
            account = account,
            onSignInWithGoogle = viewModel::signInWithGoogle,
            onSignOut = viewModel::signOut,
            onOpenSettings = onOpenYouTubeSettings,
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showCreatePlaylistDialog) {
        YouTubePlaylistCreateDialog(
            onConfirm = { title, desc, privacy ->
                viewModel.createPlaylist(title, desc, privacy)
                playlistTargetVideo = null
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistTargetVideo?.let { targetVideo ->
        AddToYouTubePlaylistSheet(
            video = targetVideo,
            playlists = playlists,
            onToggleAddToPlaylist = { pl -> viewModel.addVideoToPlaylist(pl.id, targetVideo) },
            onRequestNewPlaylist = { showCreatePlaylistDialog = true },
            onDismiss = { playlistTargetVideo = null }
        )
    }

    val extraBottomPadding = if (bottomNavVisible) 136.dp else 96.dp

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (bottomNavVisible) 84.dp else 16.dp)
            )
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Open menu",
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("youtube_drawer_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.DrawerMenu,
                            contentDescription = "Open menu",
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    Text(
                        text = "YouTube",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = LocalMikaHeadingFontFamily.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    MikaTooltipIconButton(
                        description = "Search YouTube",
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("youtube_search_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Search,
                            contentDescription = "Search YouTube",
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { showAccountSheet = true }
                            .testTag("youtube_account_button")
                    ) {
                        if (account.isSignedIn) {
                            YouTubeImage(
                                url = account.avatarUrl,
                                contentDescription = account.name,
                                fallbackTitle = account.name,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.User,
                                        contentDescription = "Sign in",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                YouTubeOfflineBanner(visible = !isOnline)

                SecondaryScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.background,
                    edgePadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youtube_sub_tab_row")
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        Tab(
                            selected = pagerState.currentPage == idx,
                            onClick = {
                                viewModel.selectTab(tab)
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            },
                            text = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (pagerState.currentPage == idx) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("youtube_subtab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == YouTubeTab.PLAYLISTS) {
                ExtendedFloatingActionButton(
                    onClick = { showCreatePlaylistDialog = true },
                    icon = { Icon(MikaIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text("New playlist", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .padding(bottom = if (bottomNavVisible) 76.dp else 12.dp)
                        .testTag("yt_new_playlist_fab")
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_main_screen")
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (tabs[page]) {
                YouTubeTab.HOME -> {
                    val saved = remember { viewModel.getTabScrollPosition(YouTubeTab.HOME) }
                    val homeListState = rememberLazyListState(saved.first, saved.second)
                    LaunchedEffect(homeListState) {
                        snapshotFlow {
                            homeListState.firstVisibleItemIndex to homeListState.firstVisibleItemScrollOffset
                        }.collect { (idx, off) ->
                            viewModel.saveTabScrollPosition(YouTubeTab.HOME, idx, off)
                        }
                    }
                    YouTubeHomeTab(
                        listState = homeListState,
                        categories = viewModel.categories,
                        selectedCategory = selectedCategory,
                        feedState = feedState,
                        recentlyPlayed = history,
                        isRefreshing = isRefreshing,
                        isOnline = isOnline,
                        onSelectCategory = viewModel::selectCategory,
                        onRefresh = viewModel::refreshHomeFeed,
                        onRetry = viewModel::retryHomeFeed,
                        onOpenVideo = { onOpenWatch(it.id) },
                        onOpenChannel = onOpenChannel,
                        onWatchLater = viewModel::toggleWatchLater,
                        onAddToPlaylist = { playlistTargetVideo = it },
                        onShareVideo = { shareYouTubeVideoLink(context, it) },
                        bottomPadding = extraBottomPadding
                    )
                }

                YouTubeTab.CHANNELS -> {
                    val saved = remember { viewModel.getTabScrollPosition(YouTubeTab.CHANNELS) }
                    val chListState = rememberLazyListState(saved.first, saved.second)
                    LaunchedEffect(chListState) {
                        snapshotFlow {
                            chListState.firstVisibleItemIndex to chListState.firstVisibleItemScrollOffset
                        }.collect { (idx, off) ->
                            viewModel.saveTabScrollPosition(YouTubeTab.CHANNELS, idx, off)
                        }
                    }
                    YouTubeChannelsTab(
                        listState = chListState,
                        channels = channels,
                        onChannelClick = onOpenChannel,
                        bottomPadding = extraBottomPadding
                    )
                }

                YouTubeTab.PLAYLISTS -> {
                    val saved = remember { viewModel.getTabScrollPosition(YouTubeTab.PLAYLISTS) }
                    val plListState = rememberLazyListState(saved.first, saved.second)
                    LaunchedEffect(plListState) {
                        snapshotFlow {
                            plListState.firstVisibleItemIndex to plListState.firstVisibleItemScrollOffset
                        }.collect { (idx, off) ->
                            viewModel.saveTabScrollPosition(YouTubeTab.PLAYLISTS, idx, off)
                        }
                    }
                    YouTubePlaylistsTab(
                        listState = plListState,
                        playlists = playlists,
                        sortOrder = playlistSortOrder,
                        onChangeSortOrder = viewModel::setPlaylistSortOrder,
                        onOpenPlaylist = onOpenPlaylist,
                        onDuplicatePlaylist = viewModel::duplicatePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        bottomPadding = extraBottomPadding + 64.dp
                    )
                }

                YouTubeTab.LIBRARY -> {
                    val saved = remember { viewModel.getTabScrollPosition(YouTubeTab.LIBRARY) }
                    val libListState = rememberLazyListState(saved.first, saved.second)
                    LaunchedEffect(libListState) {
                        snapshotFlow {
                            libListState.firstVisibleItemIndex to libListState.firstVisibleItemScrollOffset
                        }.collect { (idx, off) ->
                            viewModel.saveTabScrollPosition(YouTubeTab.LIBRARY, idx, off)
                        }
                    }
                    YouTubeLibraryTab(
                        listState = libListState,
                        history = history,
                        library = library,
                        playlists = playlists,
                        onOpenVideo = { onOpenWatch(it.id) },
                        onRemoveHistoryEntry = viewModel::removeFromHistory,
                        onClearHistory = viewModel::clearWatchHistory,
                        onToggleLike = viewModel::toggleLike,
                        onToggleWatchLater = viewModel::toggleWatchLater,
                        onOpenPlaylist = onOpenPlaylist,
                        bottomPadding = extraBottomPadding
                    )
                }
            }
        }
    }
}
