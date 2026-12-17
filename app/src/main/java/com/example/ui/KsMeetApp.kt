package com.example.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.cloud.FirestoreErrorHandler
import com.example.cloud.InviteTargetType
import com.example.data.MeetingEntity
import com.example.data.ThemeMode
import com.example.navigation.AppRoute
import com.example.navigation.MainTab
import com.example.ui.components.JoinByCodeDialog
import com.example.ui.components.SeemeLogo
import com.example.ui.components.SeemeSplashScreen
import com.example.ui.components.ShareCodeDialog
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DocEditorScreen
import com.example.ui.screens.DocsHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InMeetingScreen
import com.example.ui.screens.MeetingNotesListScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PreJoinScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ScheduleMeetingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarredItemsScreen
import com.example.ui.screens.TeamChatScreen
import com.example.ui.screens.TeamChatShortcutScreen
import com.example.ui.screens.TeamChatThreadScreen
import com.example.ui.screens.TermsOfServiceScreen
import com.example.ui.screens.WhiteboardEditorScreen
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KsMeetTheme
import com.example.ui.theme.seemeTween
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.MeetingViewModel
import com.example.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.launch

@Composable
fun KsMeetApp(
    appViewModel: AppViewModel,
    workspaceViewModel: WorkspaceViewModel,
    meetingViewModel: MeetingViewModel,
    currentUserEmail: String? = null,
    onSignOut: () -> Unit = {},
    pendingDeepLink: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    pendingLeaveCall: Boolean = false,
    onConsumeLeaveCall: () -> Unit = {},
    onActiveMeetingChanged: (Boolean) -> Unit = {},
    isInPipMode: Boolean,
    onEnterPip: () -> Boolean,
    onSystemBarDarkChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs by appViewModel.preferences.collectAsStateWithLifecycle()
    val allMeetings by appViewModel.allMeetings.collectAsStateWithLifecycle()
    val upcoming by appViewModel.upcomingMeetings.collectAsStateWithLifecycle()
    val past by appViewModel.pastMeetings.collectAsStateWithLifecycle()
    val starredMeetings by appViewModel.starredMeetings.collectAsStateWithLifecycle()
    val isTestingSpeaker by appViewModel.isTestingSpeaker.collectAsStateWithLifecycle()
    val queuedDeepLink by appViewModel.pendingDeepLinkMeetingId.collectAsStateWithLifecycle()
    val isInActiveMeeting by appViewModel.isInActiveMeeting.collectAsStateWithLifecycle()
    val appSyncError by appViewModel.syncError.collectAsStateWithLifecycle()
    val meetingJoinCodes by appViewModel.meetingJoinCodes.collectAsStateWithLifecycle()

    val totalUnread by workspaceViewModel.totalUnread.collectAsStateWithLifecycle()
    val threads by workspaceViewModel.threads.collectAsStateWithLifecycle()
    val starredMessages by workspaceViewModel.starredMessages.collectAsStateWithLifecycle()
    val starredDocs by workspaceViewModel.starredDocs.collectAsStateWithLifecycle()
    val starredWhiteboards by workspaceViewModel.starredWhiteboards.collectAsStateWithLifecycle()
    val meetingNotes by workspaceViewModel.meetingNotes.collectAsStateWithLifecycle()
    val wsSyncError by workspaceViewModel.syncError.collectAsStateWithLifecycle()
    val workspaceJoinCodes by workspaceViewModel.joinCodes.collectAsStateWithLifecycle()

    var shareTarget by remember { mutableStateOf<Triple<InviteTargetType, String, String>?>(null) }
    var shareBusy by remember { mutableStateOf(false) }
    var joinCodeOpen by remember { mutableStateOf(false) }
    var joinBusy by remember { mutableStateOf(false) }
    var joinError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isInActiveMeeting) {
        onActiveMeetingChanged(isInActiveMeeting)
    }

    LaunchedEffect(pendingDeepLink) {
        if (pendingDeepLink != null) {
            appViewModel.queueDeepLink(pendingDeepLink)
            onConsumeDeepLink()
        }
    }

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (prefs.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    KsMeetTheme(darkTheme = darkTheme, reduceMotion = prefs.reduceMotion) {
        if (!prefs.isLoaded) {
            LaunchedEffect(Unit) { onSystemBarDarkChanged(true) }
            SeemeSplashScreen()
            return@KsMeetTheme
        }

        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val destination = backStackEntry?.destination

        val isDarkStageRoute = destination?.hasRoute<AppRoute.PreJoin>() == true ||
            destination?.hasRoute<AppRoute.InMeeting>() == true

        LaunchedEffect(darkTheme, isInActiveMeeting, isDarkStageRoute) {
            onSystemBarDarkChanged(darkTheme || isInActiveMeeting || isDarkStageRoute)
        }

        fun showMessage(msg: String) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }

        fun openMeetingPreJoin(meeting: MeetingEntity) {
            navController.navigate(
                AppRoute.PreJoin(
                    meetingId = meeting.id,
                    isHost = meeting.isHost,
                    initialTitle = meeting.title,
                    initialPasscode = meeting.passcode,
                ),
            )
        }

        val startDestination: AppRoute = remember {
            if (prefs.onboardingComplete) AppRoute.Home else AppRoute.Onboarding
        }

        LaunchedEffect(prefs.onboardingComplete) {
            if (prefs.onboardingComplete && destination?.hasRoute<AppRoute.Onboarding>() == true) {
                navController.navigate(AppRoute.Home) {
                    popUpTo<AppRoute.Onboarding> { inclusive = true }
                }
            }
        }

        LaunchedEffect(prefs.onboardingComplete, queuedDeepLink) {
            if (prefs.onboardingComplete && queuedDeepLink != null) {
                val id = appViewModel.consumeDeepLink() ?: return@LaunchedEffect
                navController.navigate(AppRoute.PreJoin(meetingId = id, isHost = false))
            }
        }

        LaunchedEffect(pendingLeaveCall, destination) {
            if (pendingLeaveCall && destination != null && !destination.hasRoute<AppRoute.InMeeting>()) {
                onConsumeLeaveCall()
            }
        }

        LaunchedEffect(appSyncError) {
            appSyncError?.let {
                showMessage(it)
                appViewModel.consumeSyncError()
            }
        }

        LaunchedEffect(wsSyncError) {
            wsSyncError?.let {
                showMessage(it)
                workspaceViewModel.consumeSyncError()
            }
        }

        LaunchedEffect(workspaceViewModel, prefs.notificationsEnabled, prefs.chatNotificationsEnabled) {
            workspaceViewModel.incomingChatAlert.collect { alert ->
                if (prefs.notificationsEnabled && prefs.chatNotificationsEnabled) {
                    showMessage(alert)
                }
            }
        }

        val showMainNav = destination != null && (
            destination.hasRoute<AppRoute.Home>() ||
                destination.hasRoute<AppRoute.TeamChat>() ||
                destination.hasRoute<AppRoute.Docs>() ||
                destination.hasRoute<AppRoute.Calendar>() ||
                destination.hasRoute<AppRoute.More>()
            )

        fun selectTab(tab: MainTab) {
            navController.navigate(tab.route) {
                popUpTo<AppRoute.Home> {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun openWhiteboardsTab() {
            navController.navigate(AppRoute.Docs(initialSegment = 1)) {
                popUpTo<AppRoute.Home> {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = false
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val useRail = maxWidth >= 600.dp

            val navHostContent: @Composable (Modifier) -> Unit = { mod ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { fadeIn(seemeTween(180, prefs.reduceMotion)) },
                    exitTransition = { fadeOut(seemeTween(160, prefs.reduceMotion)) },
                    popEnterTransition = { fadeIn(seemeTween(180, prefs.reduceMotion)) },
                    popExitTransition = { fadeOut(seemeTween(160, prefs.reduceMotion)) },
                    modifier = mod,
                ) {
                    composable<AppRoute.Onboarding> {
                        OnboardingScreen(
                            appViewModel = appViewModel,
                            onOpenPrivacy = { navController.navigate(AppRoute.PrivacyPolicy) },
                            onOpenTerms = { navController.navigate(AppRoute.TermsOfService) },
                        )
                    }
                    composable<AppRoute.Home> {
                        HomeScreen(
                            prefs = prefs,
                            upcomingMeetings = upcoming,
                            pastMeetings = past,
                            onChangeStatus = appViewModel::setPresenceStatus,
                            onNewMeeting = {
                                val id = MeetingFormatters.generateMeetingId()
                                navController.navigate(
                                    AppRoute.PreJoin(meetingId = id, isHost = true),
                                )
                            },
                            onShareScreen = {
                                val id = MeetingFormatters.generateMeetingId()
                                navController.navigate(
                                    AppRoute.PreJoin(
                                        meetingId = id,
                                        isHost = true,
                                        autoShareScreen = true,
                                    ),
                                )
                            },
                            onJoinMeeting = { id, name, passcode ->
                                navController.navigate(
                                    AppRoute.PreJoin(
                                        meetingId = id,
                                        isHost = false,
                                        initialPasscode = passcode,
                                        overrideDisplayName = name,
                                    ),
                                )
                            },
                            onScheduleMeeting = { navController.navigate(AppRoute.Schedule()) },
                            onEditMeeting = { meetingId ->
                                navController.navigate(AppRoute.Schedule(editMeetingId = meetingId))
                            },
                            onStartMeeting = ::openMeetingPreJoin,
                            onToggleStarMeeting = appViewModel::toggleMeetingStarred,
                            onDeleteMeeting = { meetingId ->
                                appViewModel.deleteMeeting(meetingId)
                                showMessage("Meeting deleted")
                            },
                            onOpenCalendar = { selectTab(MainTab.CALENDAR) },
                            onOpenHistory = { navController.navigate(AppRoute.MeetingHistory) },
                            observeAttendance = appViewModel::observeAttendance,
                            onShareMeetingCode = { meeting ->
                                shareTarget = Triple(InviteTargetType.MEETING, meeting.id, meeting.title)
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.TeamChat> {
                        TeamChatScreen(
                            displayName = prefs.displayName,
                            workspaceViewModel = workspaceViewModel,
                            onOpenThread = { id -> navController.navigate(AppRoute.TeamChatThread(id)) },
                            onOpenShortcut = { filter -> navController.navigate(AppRoute.TeamChatShortcut(filter)) },
                            onOpenJoinByCode = {
                                joinError = null
                                joinCodeOpen = true
                            },
                            onOpenShareCode = { id, title ->
                                shareTarget = Triple(InviteTargetType.THREAD, id, title)
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.TeamChatThread> { entry ->
                        val args = entry.toRoute<AppRoute.TeamChatThread>()
                        TeamChatThreadScreen(
                            threadId = args.threadId,
                            displayName = prefs.displayName,
                            workspaceViewModel = workspaceViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenShareCode = { id, title ->
                                shareTarget = Triple(InviteTargetType.THREAD, id, title)
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.TeamChatShortcut> { entry ->
                        val args = entry.toRoute<AppRoute.TeamChatShortcut>()
                        TeamChatShortcutScreen(
                            filter = args.filter,
                            workspaceViewModel = workspaceViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenThread = { id -> navController.navigate(AppRoute.TeamChatThread(id)) },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.Docs> { entry ->
                        val args = entry.toRoute<AppRoute.Docs>()
                        DocsHubScreen(
                            initialSegment = args.initialSegment,
                            ownerName = prefs.displayName,
                            workspaceViewModel = workspaceViewModel,
                            onOpenDoc = { id -> navController.navigate(AppRoute.DocEditor(id)) },
                            onOpenWhiteboard = { id -> navController.navigate(AppRoute.WhiteboardEditor(id)) },
                            onOpenShareCode = { type, id, title ->
                                shareTarget = Triple(type, id, title)
                            },
                            onOpenJoinByCode = {
                                joinError = null
                                joinCodeOpen = true
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.DocEditor> { entry ->
                        val args = entry.toRoute<AppRoute.DocEditor>()
                        DocEditorScreen(
                            docId = args.docId,
                            workspaceViewModel = workspaceViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenShareCode = { id, title ->
                                shareTarget = Triple(InviteTargetType.DOC, id, title)
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.WhiteboardEditor> { entry ->
                        val args = entry.toRoute<AppRoute.WhiteboardEditor>()
                        WhiteboardEditorScreen(
                            whiteboardId = args.whiteboardId,
                            workspaceViewModel = workspaceViewModel,
                            onBack = { navController.popBackStack() },
                            onShareCode = { id, title ->
                                shareTarget = Triple(InviteTargetType.WHITEBOARD, id, title)
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.Calendar> {
                        CalendarScreen(
                            hostName = prefs.displayName,
                            allMeetings = allMeetings,
                            onScheduleForDate = { dateMillis ->
                                navController.navigate(AppRoute.Schedule(initialDateMillis = dateMillis))
                            },
                            onEditMeeting = { id ->
                                navController.navigate(AppRoute.Schedule(editMeetingId = id))
                            },
                            onStartMeeting = ::openMeetingPreJoin,
                            onToggleStarMeeting = appViewModel::toggleMeetingStarred,
                            onDeleteMeeting = { id ->
                                appViewModel.deleteMeeting(id)
                                showMessage("Meeting deleted")
                            },
                            onOpenJoinByCode = {
                                joinError = null
                                joinCodeOpen = true
                            },
                            onShareMeetingCode = { meeting ->
                                shareTarget = Triple(InviteTargetType.MEETING, meeting.id, meeting.title)
                            },
                            observeAttendance = appViewModel::observeAttendance,
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.More> {
                        MoreScreen(
                            prefs = prefs,
                            currentUserEmail = currentUserEmail,
                            onSignOut = onSignOut,
                            onChangeStatus = appViewModel::setPresenceStatus,
                            onOpenSettings = { navController.navigate(AppRoute.Settings) },
                            onOpenWhiteboards = ::openWhiteboardsTab,
                            onOpenMeetingHistory = { navController.navigate(AppRoute.MeetingHistory) },
                            onOpenMeetingNotes = { navController.navigate(AppRoute.MeetingNotes) },
                            onOpenStarred = { navController.navigate(AppRoute.StarredItems) },
                            onOpenPrivacy = { navController.navigate(AppRoute.PrivacyPolicy) },
                            onOpenTerms = { navController.navigate(AppRoute.TermsOfService) },
                        )
                    }
                    composable<AppRoute.MeetingHistory> {
                        MeetingsScreen(
                            hostName = prefs.displayName,
                            upcomingMeetings = upcoming,
                            pastMeetings = past,
                            onBack = { navController.popBackStack() },
                            onScheduleNew = { navController.navigate(AppRoute.Schedule()) },
                            onStartMeeting = ::openMeetingPreJoin,
                            onEditMeeting = { meeting ->
                                navController.navigate(AppRoute.Schedule(editMeetingId = meeting.id))
                            },
                            onToggleStarMeeting = { meeting, starred ->
                                appViewModel.toggleMeetingStarred(meeting.id, starred)
                            },
                            onDeleteMeeting = { meeting ->
                                appViewModel.deleteMeeting(meeting.id)
                                showMessage("Meeting deleted")
                            },
                            onShareMeetingCode = { meeting ->
                                shareTarget = Triple(InviteTargetType.MEETING, meeting.id, meeting.title)
                            },
                            observeAttendance = appViewModel::observeAttendance,
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.MeetingNotes> {
                        MeetingNotesListScreen(
                            notes = meetingNotes,
                            workspaceViewModel = workspaceViewModel,
                            onBack = { navController.popBackStack() },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.StarredItems> {
                        val starredThreads = remember(threads) { threads.filter { it.isStarred } }
                        StarredItemsScreen(
                            hostName = prefs.displayName,
                            starredMessages = starredMessages,
                            starredThreads = starredThreads,
                            starredDocs = starredDocs,
                            starredWhiteboards = starredWhiteboards,
                            starredMeetings = starredMeetings,
                            onBack = { navController.popBackStack() },
                            onOpenThread = { id -> navController.navigate(AppRoute.TeamChatThread(id)) },
                            onOpenDoc = { id -> navController.navigate(AppRoute.DocEditor(id)) },
                            onOpenWhiteboard = { id -> navController.navigate(AppRoute.WhiteboardEditor(id)) },
                            onStartMeeting = ::openMeetingPreJoin,
                            onEditMeeting = { id ->
                                navController.navigate(AppRoute.Schedule(editMeetingId = id))
                            },
                            onToggleStarMeeting = appViewModel::toggleMeetingStarred,
                            onDeleteMeeting = { id ->
                                appViewModel.deleteMeeting(id)
                                showMessage("Meeting deleted")
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.Settings> {
                        SettingsScreen(
                            prefs = prefs,
                            isTestingSpeaker = isTestingSpeaker,
                            appViewModel = appViewModel,
                            onOpenPrivacy = { navController.navigate(AppRoute.PrivacyPolicy) },
                            onOpenTerms = { navController.navigate(AppRoute.TermsOfService) },
                            currentUserEmail = currentUserEmail,
                            onSignOut = onSignOut,
                            onShowMessage = ::showMessage,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<AppRoute.PreJoin> { entry ->
                        val args = entry.toRoute<AppRoute.PreJoin>()
                        PreJoinScreen(
                            args = args,
                            prefs = prefs,
                            meetingViewModel = meetingViewModel,
                            onBack = { navController.popBackStack() },
                            onEnteredMeeting = { meetingId ->
                                navController.navigate(AppRoute.InMeeting(meetingId)) {
                                    popUpTo<AppRoute.PreJoin> { inclusive = true }
                                }
                            },
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.InMeeting> {
                        InMeetingScreen(
                            meetingViewModel = meetingViewModel,
                            workspaceViewModel = workspaceViewModel,
                            isInPipMode = isInPipMode,
                            onActiveStateChanged = appViewModel::setInActiveMeeting,
                            onMinimize = onEnterPip,
                            onOpenSettings = { navController.navigate(AppRoute.Settings) },
                            onExitedMeeting = {
                                navController.navigate(AppRoute.Home) {
                                    popUpTo<AppRoute.InMeeting> { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            pendingLeaveCall = pendingLeaveCall,
                            onConsumeLeaveCall = onConsumeLeaveCall,
                            onShowMessage = ::showMessage,
                        )
                    }
                    composable<AppRoute.Schedule> { entry ->
                        val args = entry.toRoute<AppRoute.Schedule>()
                        ScheduleMeetingScreen(
                            editMeetingId = args.editMeetingId,
                            hostName = prefs.displayName,
                            appViewModel = appViewModel,
                            onBack = { navController.popBackStack() },
                            onStartMeeting = { meeting ->
                                navController.navigate(
                                    AppRoute.PreJoin(
                                        meetingId = meeting.id,
                                        isHost = true,
                                        initialTitle = meeting.title,
                                        initialPasscode = meeting.passcode,
                                    ),
                                ) {
                                    popUpTo<AppRoute.Schedule> { inclusive = true }
                                }
                            },
                            onShowMessage = ::showMessage,
                            initialDateMillis = args.initialDateMillis,
                        )
                    }
                    composable<AppRoute.PrivacyPolicy> {
                        PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                    }
                    composable<AppRoute.TermsOfService> {
                        TermsOfServiceScreen(onBack = { navController.popBackStack() })
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showMainNav && !useRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = isTabSelected(destination, tab)
                                    val labelText = stringResource(tabLabelRes(tab))
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectTab(tab) },
                                        icon = {
                                            TabIconWithBadge(
                                                tab = tab,
                                                selected = selected,
                                                contentDescription = labelText,
                                                unreadCount = if (tab == MainTab.TEAM_CHAT) totalUnread else 0,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = labelText,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showMainNav && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .safeDrawingPadding(),
                            header = {
                                Spacer(modifier = Modifier.height(12.dp))
                                SeemeLogo(size = 36.dp)
                                Spacer(modifier = Modifier.height(16.dp))
                            },
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = isTabSelected(destination, tab)
                                val labelText = stringResource(tabLabelRes(tab))
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectTab(tab) },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            contentDescription = labelText,
                                            unreadCount = if (tab == MainTab.TEAM_CHAT) totalUnread else 0,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = labelText,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val contentInsetModifier = when {
                        showMainNav && useRail -> Modifier
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                        showMainNav -> Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        else -> Modifier
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(contentInsetModifier),
                    ) {
                        navHostContent(Modifier.fillMaxSize())
                    }
                }
            }

            shareTarget?.let { (type, id, title) ->
                val itemLabel = when (type) {
                    InviteTargetType.THREAD -> "conversation"
                    InviteTargetType.DOC -> "document"
                    InviteTargetType.WHITEBOARD -> "whiteboard"
                    InviteTargetType.MEETING -> "meeting"
                }
                val currentCode = if (type == InviteTargetType.MEETING) {
                    meetingJoinCodes[id]
                } else {
                    workspaceJoinCodes[id]
                }
                val isOwner = if (type == InviteTargetType.MEETING) {
                    allMeetings.firstOrNull { it.id == id }?.isHost == true
                } else {
                    workspaceViewModel.isOwnerOf(id)
                }
                ShareCodeDialog(
                    title = stringResource(R.string.share_code_action),
                    itemLabel = itemLabel,
                    currentCode = currentCode,
                    isOwner = isOwner,
                    isBusy = shareBusy,
                    onGenerate = {
                        shareBusy = true
                        val callback: (Result<String>) -> Unit = { result ->
                            shareBusy = false
                            result.onFailure { err ->
                                showMessage(FirestoreErrorHandler.toUserMessage(err))
                            }
                        }
                        if (type == InviteTargetType.MEETING) {
                            appViewModel.createMeetingShareCode(id, callback)
                        } else {
                            workspaceViewModel.createShareCode(type, id, callback)
                        }
                    },
                    onRevoke = {
                        shareBusy = true
                        val callback: (Result<Unit>) -> Unit = { result ->
                            shareBusy = false
                            result.onSuccess {
                                showMessage("Share code revoked")
                            }.onFailure { err ->
                                showMessage(FirestoreErrorHandler.toUserMessage(err))
                            }
                        }
                        if (type == InviteTargetType.MEETING) {
                            appViewModel.revokeMeetingShareCode(id, callback)
                        } else {
                            workspaceViewModel.revokeShareCode(type, id, callback)
                        }
                    },
                    onCopy = { code ->
                        SystemActions.copyToClipboard(context, "Share code", code)
                        showMessage("Share code copied")
                    },
                    onShare = { code ->
                        SystemActions.shareText(
                            context,
                            title,
                            "Join \"$title\" in SEEME with share code: $code",
                        )
                    },
                    onDismiss = {
                        if (!shareBusy) shareTarget = null
                    },
                )
            }

            if (joinCodeOpen) {
                JoinByCodeDialog(
                    title = stringResource(R.string.join_code_action),
                    hint = stringResource(R.string.join_code_hint),
                    isBusy = joinBusy,
                    errorMessage = joinError,
                    onClearError = { joinError = null },
                    onSubmit = { code ->
                        joinBusy = true
                        joinError = null
                        appViewModel.redeemShareCode(code) { result ->
                            joinBusy = false
                            result.onSuccess { joined ->
                                joinCodeOpen = false
                                when (joined.targetType) {
                                    InviteTargetType.THREAD -> {
                                        navController.navigate(AppRoute.TeamChatThread(joined.targetId))
                                    }
                                    InviteTargetType.DOC -> {
                                        navController.navigate(AppRoute.DocEditor(joined.targetId))
                                    }
                                    InviteTargetType.WHITEBOARD -> {
                                        navController.navigate(AppRoute.WhiteboardEditor(joined.targetId))
                                    }
                                    InviteTargetType.MEETING -> {
                                        selectTab(MainTab.CALENDAR)
                                        showMessage("Meeting added to your calendar")
                                    }
                                }
                            }.onFailure { err ->
                                joinError = FirestoreErrorHandler.toUserMessage(err)
                            }
                        }
                    },
                    onDismiss = {
                        if (!joinBusy) joinCodeOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    selected: Boolean,
    contentDescription: String,
    unreadCount: Int,
) {
    if (unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = DangerRed,
                    contentColor = Color.White,
                ) {
                    Text(
                        text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                        fontSize = 10.sp,
                    )
                }
            },
        ) {
            Icon(
                imageVector = tabIcon(tab, selected),
                contentDescription = contentDescription,
            )
        }
    } else {
        Icon(
            imageVector = tabIcon(tab, selected),
            contentDescription = contentDescription,
        )
    }
}

private fun isTabSelected(destination: NavDestination?, tab: MainTab): Boolean {
    if (destination == null) return false
    return when (tab) {
        MainTab.HOME -> destination.hasRoute<AppRoute.Home>()
        MainTab.TEAM_CHAT -> destination.hasRoute<AppRoute.TeamChat>()
        MainTab.DOCS -> destination.hasRoute<AppRoute.Docs>()
        MainTab.CALENDAR -> destination.hasRoute<AppRoute.Calendar>()
        MainTab.MORE -> destination.hasRoute<AppRoute.More>()
    }
}

private fun tabLabelRes(tab: MainTab): Int = when (tab) {
    MainTab.HOME -> R.string.nav_home
    MainTab.TEAM_CHAT -> R.string.nav_team_chat
    MainTab.DOCS -> R.string.nav_docs
    MainTab.CALENDAR -> R.string.nav_calendar
    MainTab.MORE -> R.string.nav_more
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.TEAM_CHAT -> if (selected) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline
    MainTab.DOCS -> if (selected) Icons.Rounded.Description else Icons.Outlined.Description
    MainTab.CALENDAR -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
    MainTab.MORE -> if (selected) Icons.Rounded.MoreHoriz else Icons.Outlined.MoreHoriz
}
