package dev.maxxing.github.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.composables.icons.lucide.ShieldAlert
import com.composables.icons.lucide.FolderGit2
import com.composables.icons.lucide.GitPullRequest
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Inbox
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import dev.maxxing.github.app.fonts.ProvideAppTypographyFont
import dev.maxxing.github.app.notifications.PlatformNotifier
import dev.maxxing.github.app.ui.AppUpdateBottomSheet
import dev.maxxing.github.app.ui.GistsScreen
import dev.maxxing.github.app.ui.HomeScreen
import dev.maxxing.github.app.ui.IssuePullDetailPane
import dev.maxxing.github.app.ui.IssuesPullsScreen
import dev.maxxing.github.app.ui.LocalExpressiveUiEnabled
import dev.maxxing.github.app.ui.LocalNavigateToRepo
import dev.maxxing.github.app.ui.LocalNavigateToUser
import dev.maxxing.github.app.ui.ManageAccountsDialog
import dev.maxxing.github.app.ui.NotificationsScreen
import dev.maxxing.github.app.ui.RepoDetailScreen
import dev.maxxing.github.app.ui.ReposScreen
import dev.maxxing.github.app.ui.SettingsScreen
import dev.maxxing.github.app.ui.SignInScreen
import dev.maxxing.github.app.ui.UserProfileScreen
import dev.maxxing.github.auth.openUrlInBrowser
import dev.maxxing.github.model.AppBranding
import dev.maxxing.github.model.AppLanguage
import dev.maxxing.github.model.AuthSession
import dev.maxxing.github.model.ProviderType
import dev.maxxing.github.model.RepoSummary
import dev.maxxing.github.network.createProviderImageHttpClient
import dev.maxxing.github.ui.components.LocalDockContainerActive
import dev.maxxing.github.ui.components.LocalDockContainerSlideX
import dev.maxxing.github.ui.components.MaxxingLoadingState
import dev.maxxing.github.ui.components.MaxxingPredictiveBackState
import dev.maxxing.github.ui.components.MaxxingPredictiveOverlayHost
import dev.maxxing.github.ui.components.MaxxingPredictiveStackHost
import dev.maxxing.github.ui.components.PredictiveBackVisualState
import dev.maxxing.github.ui.components.applyPredictiveBackBackground
import dev.maxxing.github.ui.components.applyPredictiveBackExit
import dev.maxxing.github.ui.components.applyPredictiveBackForeground
import dev.maxxing.github.ui.components.rememberMaxxingPredictiveBackState
import dev.maxxing.github.ui.components.resetPredictiveBackTransform
import dev.maxxing.github.ui.i18n.AppStrings
import dev.maxxing.github.ui.i18n.appStrings
import dev.maxxing.github.ui.theme.MaxxingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class AppDestination(
    val shell: ShellDestination,
    val icon: ImageVector
) {
    HOME(ShellDestination.HOME, Lucide.House),
    INBOX(ShellDestination.INBOX, Lucide.Inbox),
    ISSUES_PRS(ShellDestination.ISSUES_PRS, Lucide.GitPullRequest),
    REPOS(ShellDestination.REPOS, Lucide.FolderGit2),
    SETTINGS(ShellDestination.SETTINGS, Lucide.Settings);

    fun label(strings: AppStrings): String = when (this) {
        HOME -> strings.navHome
        INBOX -> strings.navInbox
        ISSUES_PRS -> strings.navIssues
        REPOS -> strings.navRepos
        SETTINGS -> strings.navSettings
    }
}

/**
 * Stable session key for app-level side effects: stays equal across OAuth token refreshes
 * (which replace [AuthSession]), while distinguishing signed-out, unresolved login, different
 * providers/instances, and different accounts.
 */
internal fun sessionEffectKey(session: AuthSession?): Triple<Boolean, String?, String?> =
    if (session == null) {
        Triple(false, null, null)
    } else {
        val login = session.userLogin?.trim()?.lowercase()?.ifEmpty { null }
        val scopeId = session.accountId.trim().ifEmpty {
            session.userId?.toString().orEmpty()
        }
        Triple(
            true,
            login,
            "${session.providerType.name}:${session.resolvedWebBaseUrl()}:$scopeId"
        )
    }

@Composable
fun GitHubMaxxingApp(
    deepLinkUrl: String? = null,
    deepLinkNonce: Long = 0L,
    onConsumeDeepLink: () -> Unit = {},
    onDarkThemeChanged: (Boolean) -> Unit = {},
    container: AppContainer = remember { AppContainer() },
    /**
     * iOS shares one `AppContainer` between the UI, notification actions and
     * the APNs bridge, so it also needs a single, mutex-guarded
     * session-initialization entry point (`IosAppGraph.ensureSessionLoaded`).
     * The default keeps Android / Desktop behaviour identical.
     */
    initializeSession: suspend () -> Unit = { container.sessionManager.initialize() },
    /**
     * A request to show the Inbox tab (e.g. an iOS notification tap without an issue/PR
     * number). The value is a nonce that changes per request; `null` means no request. It is
     * applied once the user is authenticated, then [onConsumeInboxRequest] is called. The defaults
     * keep Android / Desktop behaviour identical.
     */
    inboxRequest: Long? = null,
    onConsumeInboxRequest: () -> Unit = {},
    onLanguageChanged: (AppLanguage) -> Unit = {}
) {
    setSingletonImageLoaderFactory { context ->
        val imageHttpClient = createProviderImageHttpClient {
            container.sessionManager.session.value
        }
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
                add(KtorNetworkFetcherFactory(httpClient = { imageHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .crossfade(false)
            .build()
    }
    val isInitialized by container.sessionManager.isInitialized.collectAsState()
    val session by container.sessionManager.session.collectAsState()
    val themePrefs by container.sessionManager.themePreferences.collectAsState()
    val notifPrefs by container.sessionManager.notificationPreferences.collectAsState()
    val experimentalPrefs by container.sessionManager.experimentalPreferences.collectAsState()

    val viewerProfile by container.viewerProfile.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val sessionKey = sessionEffectKey(session)
    val isSignedIn = sessionKey.first
    var hasAutoCheckedUpdates by remember { mutableStateOf(false) }

    // A secure-storage failure while loading the session (e.g. iOS Keychain
    // before first unlock) is shown with a retry instead of crashing or leaving
    // the splash forever. Nothing is deleted or signed out on failure.
    var sessionLoadError by remember { mutableStateOf<Throwable?>(null) }
    var sessionLoadAttempt by remember { mutableStateOf(0) }
    var isDiskCacheReady by remember { mutableStateOf(false) }

    LaunchedEffect(sessionLoadAttempt) {
        if (sessionLoadAttempt == 0) PlatformNotifier.ensureInitialized()
        sessionLoadError = catchingSecureStorage { initializeSession() }.exceptionOrNull()
        val loadedLogin = container.sessionManager.session.value?.userLogin
        if (loadedLogin != null || container.sessionManager.session.value != null) {
            runCatching { container.hydrateFromDisk(loadedLogin) }
        }
        isDiskCacheReady = true
    }

    LaunchedEffect(isInitialized) {
        if (!isInitialized || hasAutoCheckedUpdates) return@LaunchedEffect
        hasAutoCheckedUpdates = true
        if (platformCapabilities.supportsInAppUpdates &&
            container.sessionManager.updatePreferences.value.autoCheckOnLaunch
        ) {
            container.checkForUpdates(manual = false)
        }
    }

    // Keyed by signed-in state + login so token refreshes don't re-trigger warm-up,
    // while signed-in sessions with an unresolved userLogin still fetch the viewer profile.
    LaunchedEffect(sessionKey) {
        if (!isSignedIn) return@LaunchedEffect
        val knownLogin = session?.userLogin?.trim()?.takeIf { it.isNotEmpty() }
        container.hydrateFromDisk(knownLogin)
        if (knownLogin != null) {
            container.warmUpWorkspace(knownLogin)
        }
        val loaded = container.refreshViewerProfile()
        val resolvedLogin = loaded?.login?.trim()?.takeIf { it.isNotEmpty() } ?: knownLogin
        if (resolvedLogin != null && !resolvedLogin.equals(knownLogin, ignoreCase = true)) {
            container.hydrateFromDisk(resolvedLogin)
            container.warmUpWorkspace(resolvedLogin)
        } else if (knownLogin == null) {
            container.warmUpWorkspace(resolvedLogin)
        }
    }

    LaunchedEffect(isInitialized, isSignedIn, notifPrefs.osNotificationsEnabled) {
        // Wait for the stored session/prefs to load; otherwise the initial null session
        // would cancel the periodic background work on every cold start.
        if (!isInitialized) return@LaunchedEffect
        PlatformNotifier.syncBackgroundSchedule(
            enabled = isSignedIn && notifPrefs.osNotificationsEnabled
        )
    }

    // Keep foreground flag synced so background/foreground syncs never post OS alerts while open.
    DisposableEffect(lifecycleOwner) {
        val currentState = lifecycleOwner.lifecycle.currentState
        container.setAppInForeground(currentState.isAtLeast(Lifecycle.State.STARTED))
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> container.setAppInForeground(true)
                Lifecycle.Event.ON_STOP -> container.setAppInForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            container.setAppInForeground(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Foreground real-time notification watcher across Android & Linux Desktop.
    // repeatOnLifecycle(STARTED) runs one immediate sync on launch / foreground return,
    // then polls at the configured interval while visible and pauses in the background.
    // Always suppresses OS alerts while open while still advancing seen markers.
    LaunchedEffect(sessionKey, notifPrefs, lifecycleOwner) {
        if (!isSignedIn) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                container.syncNotifications(suppressOsAlerts = true)
                val intervalMs = (notifPrefs.pollIntervalMinutes.coerceAtLeast(1)) * 60_000L
                delay(intervalMs)
            }
        }
    }

    val resolvedDarkTheme = themePrefs.darkModeOverride ?: isSystemInDarkTheme()
    LaunchedEffect(resolvedDarkTheme) {
        onDarkThemeChanged(resolvedDarkTheme)
    }

    LaunchedEffect(themePrefs.language) {
        onLanguageChanged(themePrefs.language)
        PlatformNotifier.updateLanguage(themePrefs.language)
    }

    ProvideAppTypographyFont(
        primary = themePrefs.primaryFont,
        fallback = themePrefs.fallbackFont
    ) { fontFamilyOverride ->
        MaxxingTheme(
            seedColorHex = themePrefs.seedColorHex,
            monochromePresetSelected = themePrefs.monochromePresetSelected,
            useDynamicColor = themePrefs.useDynamicColor,
            darkThemeOverride = themePrefs.darkModeOverride,
            fontFamilyOverride = fontFamilyOverride,
            language = themePrefs.language
        ) {
            CompositionLocalProvider(
                LocalExpressiveUiEnabled provides experimentalPrefs.expressiveUiEnabled
            ) {
            val strings = appStrings()
            when {
                // A secure-storage failure while loading the session (e.g. iOS Keychain before
                // first unlock) is shown with a retry instead of crashing or leaving the splash.
                !isInitialized && sessionLoadError != null -> {
                    SessionLoadErrorScreen(
                        error = sessionLoadError,
                        onRetry = { sessionLoadAttempt += 1 }
                    )
                }

                !isInitialized || (session != null && !isDiskCacheReady) -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MaxxingLoadingState(message = strings.startingApp(AppBranding.APP_NAME))
                        }
                    }
                }

                session == null -> {
                    SignInScreen(
                        sessionManager = container.sessionManager,
                        onSignedIn = { /* session StateFlow transitions automatically */ }
                    )
                }

                else -> {
                    MainAuthenticatedShell(
                        container = container,
                        deepLinkUrl = deepLinkUrl,
                        deepLinkNonce = deepLinkNonce,
                        onConsumeDeepLink = onConsumeDeepLink,
                        inboxRequest = inboxRequest,
                        onConsumeInboxRequest = onConsumeInboxRequest
                    )
                }
            }

            if (platformCapabilities.supportsInAppUpdates) {
                AppUpdateBottomSheet(
                    container = container,
                    onMessage = {}
                )
            }
            }
        }
    }
}

@Composable
private fun SessionLoadErrorScreen(
    error: Throwable?,
    onRetry: () -> Unit
) {
    val strings = appStrings()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = strings.cannotOpenApp(AppBranding.APP_NAME),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.secureStorageLoadFailed(secureStorageErrorDetail(error)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onRetry) {
                Text(strings.tryAgain)
            }
        }
    }
}

@Composable
private fun MainAuthenticatedShell(
    container: AppContainer,
    deepLinkUrl: String?,
    deepLinkNonce: Long,
    onConsumeDeepLink: () -> Unit,
    inboxRequest: Long?,
    onConsumeInboxRequest: () -> Unit
) {
    val activeSession by container.sessionManager.session.collectAsState()
    val accounts by container.sessionManager.accounts.collectAsState()
    val activeAccountId by container.sessionManager.activeAccountId.collectAsState()
    val reauthRequiredIds by container.sessionManager.reauthRequiredAccountIds.collectAsState()
    val resolvedActiveId = activeAccountId ?: activeSession?.resolvedAccountId()

    var navState by rememberSaveable(stateSaver = ShellNavStateSaver) { mutableStateOf(ShellNavState()) }
    var visitedDestinations by remember { mutableStateOf(setOf(ShellDestination.HOME, navState.currentDestination)) }
    var tabResetEpochs by remember { mutableStateOf(emptyMap<ShellDestination, Int>()) }
    var notificationDeepLinkTarget by remember { mutableStateOf<IssuePullTarget?>(null) }
    var showManageAccounts by remember { mutableStateOf(false) }
    var manageInitialCategory by remember { mutableStateOf(ProviderType.GITHUB) }
    var lastAccountKey by remember { mutableStateOf(resolvedActiveId) }

    val expressiveUiEnabled = LocalExpressiveUiEnabled.current
    var exitingTab by remember { mutableStateOf<ShellDestination?>(null) }
    var lastAnimatedDestination by remember { mutableStateOf(navState.currentDestination) }
    val tabEnterProgress = remember { Animatable(1f) }
    val isPendingTabEnter = expressiveUiEnabled &&
        navState.currentDestination != ShellDestination.HOME &&
        lastAnimatedDestination != navState.currentDestination
    LaunchedEffect(navState.currentDestination, expressiveUiEnabled) {
        if (expressiveUiEnabled && navState.currentDestination != ShellDestination.HOME) {
            tabEnterProgress.snapTo(0f)
            lastAnimatedDestination = navState.currentDestination
            tabEnterProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 480f)
            )
        } else {
            lastAnimatedDestination = navState.currentDestination
            tabEnterProgress.snapTo(1f)
        }
    }
    var exitingTabVisual by remember { mutableStateOf(PredictiveBackVisualState()) }
    var exitingTabTouchYDeltaPx by remember { mutableFloatStateOf(0f) }
    var exitingTabWasTransforming by remember { mutableStateOf(false) }
    val tabExitAnim = remember { Animatable(0f) }

    LaunchedEffect(exitingTab) {
        if (exitingTab != null) {
            tabExitAnim.snapTo(0f)
            tabExitAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
            exitingTab = null
        } else if (tabExitAnim.value != 0f) {
            tabExitAnim.snapTo(0f)
        }
    }

    LaunchedEffect(navState.currentDestination, navState.hasOverlay, resolvedActiveId) {
        if (exitingTab != null && (navState.currentDestination != ShellDestination.HOME || navState.hasOverlay)) {
            exitingTab = null
        }
    }

    LaunchedEffect(resolvedActiveId) {
        if (resolvedActiveId != lastAccountKey) {
            lastAccountKey = resolvedActiveId
            exitingTab = null
            navState = navState.copy(
                profileBackStack = emptyList(),
                repoBackStack = emptyList(),
                repoBranchStack = emptyList(),
                overlayRepo = null,
                overlayIssue = null,
                overlayGistsUser = null
            )
            visitedDestinations = setOf(ShellDestination.HOME, navState.currentDestination)
        }
    }

    LaunchedEffect(navState.currentDestination) {
        visitedDestinations = visitedDestinations + navState.currentDestination
    }
    val unreadCount by container.unreadNotificationCount.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val openUserProfile: (String) -> Unit = { targetLogin ->
        navState = navState.openUserProfile(targetLogin)
    }
    val openRepoRoot: (owner: String, repoName: String) -> Unit = { targetOwner, targetRepo ->
        val cleanOwner = targetOwner.trim()
        val cleanRepo = targetRepo.trim()
        if (cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty()) {
            val summary = RepoSummary(
                id = "repo_${cleanOwner}_$cleanRepo",
                name = cleanRepo,
                owner = cleanOwner,
                fullName = "$cleanOwner/$cleanRepo",
                defaultBranch = "main"
            )
            navState = navState
                .copy(overlayIssue = null, overlayGistsUser = null)
                .openRepo(summary, initialBranch = null)
        }
    }
    val openBranch: (owner: String, repoName: String, branch: String) -> Unit = { targetOwner, targetRepo, branch ->
        val cleanOwner = targetOwner.trim()
        val cleanRepo = targetRepo.trim()
        val cleanBranch = branch.trim()
        if (cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty() && cleanBranch.isNotEmpty()) {
            val summary = RepoSummary(
                id = "branch_${cleanOwner}_${cleanRepo}_$cleanBranch",
                name = cleanRepo,
                owner = cleanOwner,
                fullName = "$cleanOwner/$cleanRepo",
                defaultBranch = cleanBranch
            )
            navState = navState
                .copy(overlayIssue = null, overlayGistsUser = null)
                .openRepo(summary, initialBranch = cleanBranch)
        }
    }

    // Nonce in the key so re-tapping the same deep link URL (same String value)
    // still re-launches this effect; parsing itself is unchanged.
    LaunchedEffect(deepLinkUrl, deepLinkNonce) {
        val raw = deepLinkUrl ?: return@LaunchedEffect
        when (val parsed = parseAppDeepLink(raw)) {
            is AppDeepLink.IssueOrPull -> {
                if (parsed.fromNotification) {
                    notificationDeepLinkTarget = parsed.target
                    navState = navState.selectBottomDestination(ShellDestination.INBOX)
                } else {
                    navState = navState.copy(overlayIssue = parsed.target, overlayGistsUser = null)
                    onConsumeDeepLink()
                }
            }
            is AppDeepLink.Repository -> {
                navState = navState.copy(overlayIssue = null, overlayGistsUser = null).openRepo(
                    RepoSummary(
                        id = "link_${parsed.owner}_${parsed.repo}",
                        name = parsed.repo,
                        owner = parsed.owner,
                        fullName = "${parsed.owner}/${parsed.repo}"
                    )
                )
                onConsumeDeepLink()
            }
            is AppDeepLink.User -> {
                navState = navState.openUserProfile(parsed.login)
                onConsumeDeepLink()
            }
            is AppDeepLink.ExternalWeb -> {
                openUrlInBrowser(parsed.url)
                onConsumeDeepLink()
            }
            null -> onConsumeDeepLink()
        }
    }

    LaunchedEffect(inboxRequest) {
        if (inboxRequest != null) {
            navState = navState.selectBottomDestination(ShellDestination.INBOX)
            onConsumeInboxRequest()
        }
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val onSwitchAccount: (String) -> Unit = { targetId ->
        scope.launch {
            container.switchAccount(targetId)
        }
    }
    val onOpenManageAccounts: () -> Unit = {
        manageInitialCategory = activeSession?.providerType ?: ProviderType.GITHUB
        showManageAccounts = true
    }

    val strings = appStrings()
    val accountSwitcherPill: @Composable () -> Unit = {
        val displayAccounts = if (accounts.isNotEmpty()) accounts else listOfNotNull(activeSession)
        dev.maxxing.github.app.ui.AccountSwitcherFloatingPill(
            activeAccount = activeSession,
            accounts = displayAccounts,
            reauthRequiredIds = reauthRequiredIds,
            onSwitchAccount = onSwitchAccount,
            onOpenManage = onOpenManageAccounts
        )
    }

    val shellContent: @Composable () -> Unit = {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                val isHomeTab = navState.currentDestination == ShellDestination.HOME
                lateinit var tabBackState: MaxxingPredictiveBackState
                tabBackState = rememberMaxxingPredictiveBackState(
                    enabled = !navState.hasOverlay &&
                        !isHomeTab &&
                        navState.settingsSection == null,
                    onBack = {
                        val outgoing = navState.currentDestination
                        if (outgoing != ShellDestination.HOME) {
                            exitingTabVisual = tabBackState.visual
                            exitingTabTouchYDeltaPx = tabBackState.touchYDeltaPx
                            exitingTabWasTransforming = tabBackState.isTransforming
                            exitingTab = outgoing
                        }
                        navState = navState.popBackOrReturnHome()
                    }
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    val renderedDestinations = visitedDestinations + ShellDestination.HOME + navState.currentDestination + listOfNotNull(exitingTab)
                    if (renderedDestinations.size > 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(0.5f)
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes.forEach { it.consume() }
                                        }
                                    }
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (exitingTab != null) 1.25f else 0.75f)
                            .drawBehind {
                                val scrimAlpha = when {
                                    exitingTab != null -> exitingTabVisual.scrimAlpha * (1f - (tabExitAnim.value / 0.7f).coerceIn(0f, 1f))
                                    !isHomeTab && tabBackState.isTransforming -> tabBackState.visual.scrimAlpha
                                    else -> 0f
                                }
                                if (scrimAlpha > 0.002f) {
                                    drawRect(Color.Black.copy(alpha = scrimAlpha))
                                }
                            }
                    )
                    renderedDestinations.forEach { dest ->
                        val isCurrentTab = dest == navState.currentDestination
                        val isExitingTab = exitingTab == dest && !isCurrentTab
                        val isHomeCandidate = !isHomeTab && dest == ShellDestination.HOME
                        val isTabActive = isCurrentTab && !navState.hasOverlay
                        val tabZ = when {
                            isExitingTab -> 1.5f
                            isCurrentTab -> 1f
                            isHomeCandidate -> 0.25f
                            else -> 0f
                        }
                        val tabModifier = Modifier
                            .fillMaxSize()
                            .zIndex(tabZ)
                            .graphicsLayer {
                                val isReturningHome = !isHomeTab && tabBackState.isTransforming
                                when {
                                    isExitingTab -> {
                                        if (!expressiveUiEnabled || exitingTabWasTransforming) {
                                            applyPredictiveBackExit(
                                                visual = exitingTabVisual,
                                                exitProgress = tabExitAnim.value,
                                                isTransforming = exitingTabWasTransforming,
                                                touchYDeltaPx = exitingTabTouchYDeltaPx
                                            )
                                        } else {
                                            val p = tabExitAnim.value
                                            resetPredictiveBackTransform(targetAlpha = (1f - p).coerceIn(0f, 1f))
                                            translationX = size.width * 0.32f * p
                                            scaleX = 1f - 0.03f * p
                                            scaleY = 1f - 0.03f * p
                                        }
                                    }
                                    isCurrentTab && exitingTab != null -> {
                                        if (!expressiveUiEnabled || exitingTabWasTransforming) {
                                            applyPredictiveBackBackground(
                                                visual = exitingTabVisual,
                                                exitProgress = tabExitAnim.value
                                            )
                                        } else {
                                            val p = tabExitAnim.value
                                            resetPredictiveBackTransform(targetAlpha = (0.65f + 0.35f * p).coerceIn(0f, 1f))
                                            translationX = -size.width * 0.14f * (1f - p)
                                        }
                                    }
                                    isCurrentTab && isReturningHome -> {
                                        applyPredictiveBackForeground(
                                            visual = tabBackState.visual,
                                            isTransforming = true,
                                            touchYDeltaPx = tabBackState.touchYDeltaPx
                                        )
                                    }
                                    expressiveUiEnabled && isCurrentTab && !isHomeTab && (isPendingTabEnter || tabEnterProgress.value < 0.999f) -> {
                                        val p = if (isPendingTabEnter) 0f else tabEnterProgress.value
                                        resetPredictiveBackTransform(targetAlpha = (0.25f + 0.75f * p).coerceIn(0f, 1f))
                                        translationX = size.width * (1f - p) * 0.24f
                                    }
                                    isCurrentTab -> {
                                        resetPredictiveBackTransform(targetAlpha = 1f)
                                    }
                                    isHomeCandidate && isReturningHome -> {
                                        applyPredictiveBackBackground(
                                            visual = tabBackState.visual,
                                            exitProgress = 0f
                                        )
                                    }
                                    expressiveUiEnabled && isHomeCandidate && (isPendingTabEnter || tabEnterProgress.value < 0.999f) -> {
                                        val p = if (isPendingTabEnter) 0f else tabEnterProgress.value
                                        resetPredictiveBackTransform(targetAlpha = (1f - 0.35f * p).coerceIn(0f, 1f))
                                        translationX = -size.width * p * 0.12f
                                    }
                                    else -> {
                                        resetPredictiveBackTransform(targetAlpha = 0f)
                                    }
                                }
                            }
                            .then(
                                if (isCurrentTab) {
                                    Modifier
                                } else {
                                    Modifier
                                        .focusProperties { canFocus = false }
                                        .clearAndSetSemantics {}
                                }
                            )
                        var tabWidthPx by remember(dest) { mutableFloatStateOf(0f) }
                        val tabDockSlideX: () -> Float = {
                            val isReturningHome = !isHomeTab && tabBackState.isTransforming
                            when {
                                isExitingTab && expressiveUiEnabled && !exitingTabWasTransforming -> {
                                    tabWidthPx * 0.32f * tabExitAnim.value
                                }
                                isCurrentTab && exitingTab != null && expressiveUiEnabled && !exitingTabWasTransforming -> {
                                    -tabWidthPx * 0.14f * (1f - tabExitAnim.value)
                                }
                                isCurrentTab && isReturningHome -> 0f
                                expressiveUiEnabled && isCurrentTab && !isHomeTab && (isPendingTabEnter || tabEnterProgress.value < 0.999f) -> {
                                    val p = if (isPendingTabEnter) 0f else tabEnterProgress.value
                                    tabWidthPx * (1f - p) * 0.24f
                                }
                                expressiveUiEnabled && isHomeCandidate && !isReturningHome && (isPendingTabEnter || tabEnterProgress.value < 0.999f) -> {
                                    val p = if (isPendingTabEnter) 0f else tabEnterProgress.value
                                    -tabWidthPx * p * 0.12f
                                }
                                else -> 0f
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RectangleShape,
                            shadowElevation = 0.dp,
                            modifier = tabModifier.onSizeChanged { tabWidthPx = it.width.toFloat() }
                        ) {
                            CompositionLocalProvider(
                                LocalDockContainerSlideX provides tabDockSlideX,
                                LocalDockContainerActive provides isTabActive
                            ) {
                            key(dest, resolvedActiveId ?: "_", tabResetEpochs[dest] ?: 0) {
                                val navigateBackToHome: () -> Unit = {
                                    val outgoing = navState.currentDestination
                                    if (outgoing != ShellDestination.HOME) {
                                        exitingTabVisual = PredictiveBackVisualState()
                                        exitingTabTouchYDeltaPx = 0f
                                        exitingTabWasTransforming = false
                                        exitingTab = outgoing
                                    }
                                    navState = navState.popBackOrReturnHome()
                                }
                                when (dest) {
                                    ShellDestination.HOME -> HomeScreen(
                                        container = container,
                                        unreadCount = unreadCount,
                                        isTabActive = isTabActive,
                                        onNavigateInbox = { navState = navState.selectBottomDestination(ShellDestination.INBOX) },
                                        onNavigateIssuesPrs = { navState = navState.selectBottomDestination(ShellDestination.ISSUES_PRS) },
                                        onNavigateRepos = { navState = navState.selectBottomDestination(ShellDestination.REPOS) },
                                        onNavigateSettings = { navState = navState.selectBottomDestination(ShellDestination.SETTINGS) },
                                        onOpenGists = { navState = navState.copy(overlayGistsUser = "") },
                                        onOpenUser = openUserProfile,
                                        onOpenBranch = openBranch,
                                        accountSwitcherPill = accountSwitcherPill,
                                        onMessage = showMessage
                                    )
                                    ShellDestination.INBOX -> NotificationsScreen(
                                        container = container,
                                        deepLinkTarget = notificationDeepLinkTarget,
                                        onConsumeDeepLink = {
                                            notificationDeepLinkTarget = null
                                            onConsumeDeepLink()
                                        },
                                        isTabActive = isTabActive,
                                        onBack = navigateBackToHome,
                                        onOpenBranch = openBranch,
                                        accountSwitcherPill = accountSwitcherPill,
                                        onMessage = showMessage
                                    )
                                    ShellDestination.ISSUES_PRS -> IssuesPullsScreen(
                                        container = container,
                                        isTabActive = isTabActive,
                                        onBack = navigateBackToHome,
                                        onOpenBranch = openBranch,
                                        accountSwitcherPill = accountSwitcherPill,
                                        onMessage = showMessage
                                    )
                                    ShellDestination.REPOS -> ReposScreen(
                                        container = container,
                                        isTabActive = isTabActive,
                                        onBack = navigateBackToHome,
                                        onOpenUser = openUserProfile,
                                        onOpenBranch = openBranch,
                                        accountSwitcherPill = accountSwitcherPill,
                                        onMessage = showMessage
                                    )
                                    ShellDestination.SETTINGS -> SettingsScreen(
                                        container = container,
                                        activeSection = navState.settingsSection,
                                        isTabActive = isTabActive,
                                        onBack = navigateBackToHome,
                                        onSelectSection = { section ->
                                            navState = if (section != null) {
                                                navState.openSettingsSection(section)
                                            } else {
                                                navState.popSettingsSection()
                                            }
                                        },
                                        onOpenUser = openUserProfile,
                                        onSwitchAccount = onSwitchAccount,
                                        onOpenManageAccounts = onOpenManageAccounts,
                                        onSignedOut = { navState = navState.selectBottomDestination(ShellDestination.HOME) },
                                        onMessage = showMessage
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                if (resolvedActiveId != null && resolvedActiveId in reauthRequiredIds && !navState.hasOverlay) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.large,
                        tonalElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .zIndex(5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Lucide.ShieldAlert,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.accountReauthBanner(activeSession?.userLogin ?: strings.unknownUser),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onOpenManageAccounts,
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(strings.reauthAction, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                val hasRepoOverlay = navState.activeRepo != null
                val hasIssueOverlay = navState.overlayIssue != null
                val hasGistsOverlay = navState.overlayGistsUser != null

                MaxxingPredictiveStackHost(
                    stack = navState.profileBackStack,
                    onBack = { navState = navState.copy(profileBackStack = navState.profileBackStack.dropLast(1)) },
                    backEnabled = !hasRepoOverlay && !hasIssueOverlay && !hasGistsOverlay,
                    contentKey = { it }
                ) { login, _ ->
                    UserProfileScreen(
                        login = login,
                        container = container,
                        onBack = { navState = navState.copy(profileBackStack = navState.profileBackStack.dropLast(1)) },
                        onOpenRepo = { navState = navState.openRepo(it) },
                        onOpenIssueOrPull = { navState = navState.copy(overlayIssue = it) },
                        onOpenUser = { nextLogin -> navState = navState.openUserProfile(nextLogin) },
                        onOpenGists = { targetUser -> navState = navState.copy(overlayGistsUser = targetUser) },
                        onMessage = showMessage
                    )
                }

                val overlayRepoStack: List<Pair<RepoSummary, String?>> = if (navState.repoBackStack.isNotEmpty()) {
                    navState.repoBackStack.mapIndexed { idx, repo ->
                        repo to navState.repoBranchStack.getOrNull(idx)
                    }
                } else {
                    listOfNotNull(navState.overlayRepo?.let { it to null })
                }

                MaxxingPredictiveStackHost(
                    stack = overlayRepoStack,
                    onBack = { navState = navState.popRepo() },
                    backEnabled = !hasIssueOverlay && !hasGistsOverlay,
                    contentKey = { (repo, branch) -> "${repo.fullName}@${branch.orEmpty()}" }
                ) { (repo, initialBranch), isTop ->
                    RepoDetailScreen(
                        repo = repo,
                        container = container,
                        initialBranch = initialBranch,
                        backEnabled = isTop && !hasIssueOverlay && !hasGistsOverlay,
                        onBack = { navState = navState.popRepo() },
                        onOpenIssueOrPull = { navState = navState.copy(overlayIssue = it) },
                        onOpenRepo = { navState = navState.openRepo(it) },
                        onOpenUser = openUserProfile,
                        onMessage = showMessage
                    )
                }

                MaxxingPredictiveOverlayHost(
                    target = navState.overlayIssue,
                    onBack = { navState = navState.copy(overlayIssue = null) },
                    backEnabled = !hasGistsOverlay
                ) { target ->
                    IssuePullDetailPane(
                        target = target,
                        container = container,
                        showBackButton = true,
                        onBack = { navState = navState.copy(overlayIssue = null) },
                        onOpenBranch = openBranch,
                        onMessage = showMessage
                    )
                }

                MaxxingPredictiveOverlayHost(
                    target = navState.overlayGistsUser,
                    onBack = { navState = navState.copy(overlayGistsUser = null) },
                    backEnabled = true,
                    contentKey = { it }
                ) { targetUser ->
                    GistsScreen(
                        container = container,
                        userLogin = targetUser.takeIf { it.isNotBlank() },
                        onBack = { navState = navState.copy(overlayGistsUser = null) },
                        onMessage = showMessage
                    )
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalNavigateToUser provides openUserProfile,
        LocalNavigateToRepo provides openRepoRoot
    ) {
        if (expressiveUiEnabled) {
            shellContent()
        } else {
            NavigationSuiteScaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            navigationSuiteItems = {
                AppDestination.entries.forEach { dest ->
                    val destLabel = dest.label(strings)
                    item(
                        icon = {
                            if (dest == AppDestination.INBOX && unreadCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                                        }
                                    }
                                ) {
                                    Icon(dest.icon, contentDescription = destLabel)
                                }
                            } else {
                                Icon(dest.icon, contentDescription = destLabel)
                            }
                        },
                        label = {
                            Text(
                                text = destLabel,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = !navState.hasOverlay && navState.currentDestination == dest.shell,
                        onClick = {
                            exitingTab = null
                            val wasSameActiveTab = !navState.hasOverlay && navState.currentDestination == dest.shell
                            navState = navState.selectBottomDestination(dest.shell)
                            if (wasSameActiveTab) {
                                tabResetEpochs = tabResetEpochs + (dest.shell to ((tabResetEpochs[dest.shell] ?: 0) + 1))
                            }
                        }
                    )
                }
            }
        ) {
            shellContent()
        }
    }
    }

    if (showManageAccounts) {
        val displayAccounts = if (accounts.isNotEmpty()) accounts else listOfNotNull(activeSession)
        ManageAccountsDialog(
            container = container,
            accounts = displayAccounts,
            activeAccountId = resolvedActiveId,
            reauthRequiredIds = reauthRequiredIds,
            initialCategory = manageInitialCategory,
            onDismiss = { showManageAccounts = false },
            onSwitchAccount = { targetId ->
                showManageAccounts = false
                onSwitchAccount(targetId)
            },
            onLogoutAccount = { targetId ->
                scope.launch {
                    catchingSecureStorage { container.logoutAccount(targetId) }
                        .onSuccess { remainingActive ->
                            if (remainingActive == null) {
                                showManageAccounts = false
                                navState = navState.selectBottomDestination(ShellDestination.HOME)
                            }
                        }
                        .onFailure {
                            showMessage(strings.secureStorageSignOutFailed(secureStorageErrorDetail(it)))
                        }
                }
            },
            onMessage = showMessage
        )
    }
}
