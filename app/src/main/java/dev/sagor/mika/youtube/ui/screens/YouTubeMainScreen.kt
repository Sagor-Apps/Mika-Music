package dev.sagor.mika.youtube.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLoginDialog
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeTab
import dev.sagor.mika.youtube.ui.components.AddToYouTubePlaylistSheet
import dev.sagor.mika.youtube.ui.components.LocalYouTubeSessionLogin
import dev.sagor.mika.youtube.ui.components.YouTubeAccountSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.shareYouTubeVideoLink
import dev.sagor.mika.youtube.viewmodel.YouTubeMainViewModel
import kotlin.math.absoluteValue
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
    val channelUpdatesState by viewModel.channelUpdatesState.collectAsStateWithLifecycle()
    val isRefreshingChannelUpdates by viewModel.isRefreshingChannelUpdates.collectAsStateWithLifecycle()
    val playlists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val playlistSortOrder by viewModel.playlistSortOrder.collectAsStateWithLifecycle()

    val sessionLogin = LocalYouTubeSessionLogin.current
    var showAccountSheet by remember { mutableStateOf(false) }
    var showGoogleLoginDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistTargetVideo by remember { mutableStateOf<Video?>(null) }

    val tabs = YouTubeTab.entries
    val selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = selectedTabIndex,
        pageCount = { tabs.size }
    )
    val pagerEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    var scrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var targetPage by remember { mutableStateOf<Int?>(null) }

    fun animateToTab(idx: Int) {
        val clamped = idx.coerceIn(0, tabs.lastIndex)
        targetPage = clamped
        scrollJob?.cancel()
        scrollJob = scope.launch {
            try {
                if (pagerState.currentPage != clamped || pagerState.currentPageOffsetFraction != 0f) {
                    pagerState.animateScrollToPage(
                        page = clamped,
                        animationSpec = tween(durationMillis = 240, easing = pagerEasing)
                    )
                }
            } finally {
                if (targetPage == clamped) {
                    // Ensure pager always snaps cleanly to the final page if animation ended early.
                    if (pagerState.currentPage != clamped || pagerState.currentPageOffsetFraction != 0f) {
                        runCatching { pagerState.scrollToPage(clamped) }
                    }
                    targetPage = null
                }
            }
        }
    }

    LaunchedEffect(selectedTab) {
        val idx = tabs.indexOf(selectedTab).coerceAtLeast(0)
        if (targetPage == null && (pagerState.settledPage != idx || pagerState.currentPage != idx)) {
            animateToTab(idx)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val pending = targetPage
                if (pending != null && pending != settled) return@collect
                targetPage = null
                tabs.getOrNull(settled)?.let { tab ->
                    if (tab != selectedTab) {
                        viewModel.selectTab(tab)
                    }
                }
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

    if (showGoogleLoginDialog && sessionLogin != null) {
        GoogleSessionWebViewLoginDialog(
            sessionLogin = sessionLogin,
            onSignedIn = {
                showGoogleLoginDialog = false
                viewModel.signInWithGoogle()
            },
            onDismiss = { showGoogleLoginDialog = false }
        )
    }

    if (showAccountSheet) {
        YouTubeAccountSheet(
            account = account,
            onSignInWithGoogle = {
                if (sessionLogin != null) {
                    showGoogleLoginDialog = true
                } else {
                    viewModel.signInWithGoogle()
                }
            },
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = "YouTube",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = LocalMikaHeadingFontFamily.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOnline) Color(0xFF10B981).copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) Color(0xFF10B981) else MaterialTheme.colorScheme.error)
                                )
                                Text(
                                    text = if (isOnline) "Live" else "Offline",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isOnline) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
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
                    MikaTooltipIconButton(
                        description = "YouTube Settings",
                        onClick = onOpenYouTubeSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("youtube_top_settings_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Settings,
                            contentDescription = "YouTube Settings",
                            modifier = Modifier.size(mikaScaledIcon(21.dp))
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
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.background,
                    edgePadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youtube_sub_tab_row")
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        Tab(
                            selected = selectedTabIndex == idx,
                            onClick = {
                                if (selectedTab != tab) {
                                    viewModel.selectTab(tab)
                                }
                                animateToTab(idx)
                            },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selectedTabIndex == idx) FontWeight.Bold else FontWeight.Medium
                                    )
                                    val newUploadsCount = if (tab == YouTubeTab.CHANNELS) {
                                        channels.count { it.hasNewVideo }
                                    } else 0
                                    if (newUploadsCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.testTag("youtube_subtab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = selectedTab == YouTubeTab.PLAYLISTS,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.86f, animationSpec = tween(220, easing = pagerEasing)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.86f, animationSpec = tween(160))
            ) {
                val miniInset = dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset.current
                ExtendedFloatingActionButton(
                    onClick = { showCreatePlaylistDialog = true },
                    icon = { Icon(MikaIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text("New playlist", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .padding(bottom = maxOf(miniInset + 12.dp, if (bottomNavVisible) 76.dp else 12.dp))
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
            val pageModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                    val scale = lerp(0.965f, 1f, 1f - pageOffset)
                    scaleX = scale
                    scaleY = scale
                    alpha = lerp(0.68f, 1f, 1f - pageOffset)
                }

            Box(modifier = pageModifier) {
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
                            bottomPadding = extraBottomPadding,
                            channelUpdatesState = channelUpdatesState,
                            isRefreshingUpdates = isRefreshingChannelUpdates,
                            onRequestUpdates = { force -> viewModel.loadChannelUpdates(forceRefresh = force) },
                            onOpenVideo = { onOpenWatch(it.id) },
                            onWatchLater = viewModel::toggleWatchLater,
                            onAddToPlaylist = { playlistTargetVideo = it },
                            onShareVideo = { shareYouTubeVideoLink(context, it) }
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
                            onRequestNewPlaylist = { showCreatePlaylistDialog = true },
                            bottomPadding = extraBottomPadding
                        )
                    }
                }
            }
        }
    }
}
