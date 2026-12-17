package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.cloud.GoogleAuthHelper
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.media.CallForegroundService
import com.example.ui.KsMeetApp
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.TermsOfServiceScreen
import com.example.ui.theme.KsMeetTheme
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.MeetingViewModel
import com.example.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container by lazy { AppContainer(applicationContext) }

    private val pendingDeepLinkFlow = MutableStateFlow<String?>(null)
    private val pendingLeaveCallFlow = MutableStateFlow(false)
    private val activeMeetingFlow = MutableStateFlow(false)

    private var isInPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleJoinIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPip()) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    activeMeetingFlow.collect { active ->
                        runCatching {
                            setPictureInPictureParams(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .setAutoEnterEnabled(active)
                                    .build(),
                            )
                        }
                    }
                }
            }
        }

        setContent {
            val applySystemBars: (Boolean) -> Unit = remember {
                { useDarkBars ->
                    val style = if (useDarkBars) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
            }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    val next = auth.currentUser
                    val prevUid = currentUser?.uid
                    if (prevUid != null && prevUid != next?.uid) {
                        activeMeetingFlow.value = false
                        pendingLeaveCallFlow.value = false
                        viewModelStore.clear()
                    }
                    currentUser = next
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()
            val pendingLeaveCall by pendingLeaveCallFlow.collectAsStateWithLifecycle()

            val user = currentUser
            if (user == null) {
                val prefs by container.preferencesRepository.preferences
                    .collectAsStateWithLifecycle(initialValue = UserPreferences(isLoaded = false))
                val systemDark = isSystemInDarkTheme()
                val darkTheme = when (prefs.themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> systemDark
                }
                var legalPage by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(darkTheme) { applySystemBars(darkTheme) }
                BackHandler(enabled = legalPage != null) { legalPage = null }

                KsMeetTheme(darkTheme = darkTheme, reduceMotion = prefs.reduceMotion) {
                    when (legalPage) {
                        "privacy" -> PrivacyPolicyScreen(onBack = { legalPage = null })
                        "terms" -> TermsOfServiceScreen(onBack = { legalPage = null })
                        else -> AuthScreen(
                            onOpenPrivacy = { legalPage = "privacy" },
                            onOpenTerms = { legalPage = "terms" },
                        )
                    }
                }
            } else {
                val uid = user.uid
                key(uid) {
                    val appViewModel = remember(uid) {
                        ViewModelProvider(
                            this@MainActivity,
                            AppViewModel.factory(
                                currentUserId = uid,
                                meetingRepository = container.meetingRepository,
                                preferencesRepository = container.preferencesRepository,
                                cloudSync = container.cloudSync,
                                reminderScheduler = container.reminderScheduler,
                                tokenClient = container.tokenClient,
                            ),
                        )["app_$uid", AppViewModel::class.java]
                    }
                    val workspaceViewModel = remember(uid) {
                        ViewModelProvider(
                            this@MainActivity,
                            WorkspaceViewModel.factory(
                                currentUserId = uid,
                                repository = container.workspaceRepository,
                                cloudSync = container.cloudSync,
                            ),
                        )["ws_$uid", WorkspaceViewModel::class.java]
                    }
                    val meetingViewModel = remember(uid) {
                        ViewModelProvider(
                            this@MainActivity,
                            MeetingViewModel.factory(
                                context = applicationContext,
                                currentUserId = uid,
                                meetingRepository = container.meetingRepository,
                                workspaceRepository = container.workspaceRepository,
                                preferencesRepository = container.preferencesRepository,
                                cloudSync = container.cloudSync,
                                tokenClient = container.tokenClient,
                                roomController = container.roomController,
                                micLevelMonitor = container.micLevelMonitor,
                                captionsController = container.captionsController,
                            ),
                        )["mtg_$uid", MeetingViewModel::class.java]
                    }

                    KsMeetApp(
                        appViewModel = appViewModel,
                        workspaceViewModel = workspaceViewModel,
                        meetingViewModel = meetingViewModel,
                        currentUserEmail = user.email,
                        onSignOut = {
                            lifecycleScope.launch {
                                GoogleAuthHelper.signOut(applicationContext) {
                                    meetingViewModel.forceLeaveForSignOut()
                                }
                            }
                        },
                        pendingDeepLink = pendingDeepLink,
                        onConsumeDeepLink = { pendingDeepLinkFlow.value = null },
                        pendingLeaveCall = pendingLeaveCall,
                        onConsumeLeaveCall = { pendingLeaveCallFlow.value = false },
                        onActiveMeetingChanged = { activeMeetingFlow.value = it },
                        isInPipMode = isInPipMode,
                        onEnterPip = ::enterPip,
                        onSystemBarDarkChanged = applySystemBars,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleJoinIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (activeMeetingFlow.value) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterPip(): Boolean {
        if (!supportsPip() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build(),
            )
        }.getOrDefault(false)
    }

    private fun handleJoinIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(CallForegroundService.EXTRA_LEAVE_CALL, false)) {
            intent.removeExtra(CallForegroundService.EXTRA_LEAVE_CALL)
            pendingLeaveCallFlow.value = true
            return
        }
        val dataString = intent.dataString ?: return
        pendingDeepLinkFlow.value = dataString
    }

    private fun supportsPip(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
}
