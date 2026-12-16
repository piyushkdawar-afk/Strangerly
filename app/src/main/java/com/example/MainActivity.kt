package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.authStateFlow
import com.example.auth.configureAppCheck
import com.example.auth.signOut
import com.example.data.AiModerationService
import com.example.data.ChatAndMatchmakingRepository
import com.example.data.PreferencesRepository
import com.example.data.UserAndSafetyRepository
import com.example.data.UserSettings
import com.example.localization.stringsFor
import com.example.model.AppThemeMode
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.components.StrangerlyLogo
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PremiumPlanScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.StrangerlyTheme
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.MatchmakingState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val HOME = "home"
    const val CONNECTIONS = "connections"
    const val PROFILE = "profile"
    const val CHAT = "chat/{roomId}"
    const val SETTINGS = "settings"
    const val PREMIUM = "premium"
    const val ADMIN = "admin"

    fun chat(roomId: String): String = "chat/$roomId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        setContent {
            StrangerlyRoot()
        }
    }
}

@Composable
private fun StrangerlyRoot() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val prefsRepo = remember(appContext) { PreferencesRepository(appContext) }
    val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val strings = remember(settings.appLanguage) { stringsFor(settings.appLanguage) }
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        StrangerlyTheme(
            darkTheme = settings.themeMode == AppThemeMode.DARK,
            lateNightMode = false
        ) {
            AuthScreen(
                strings = strings,
                onAuthSuccess = {}
            )
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedSession(
                uid = uid,
                prefsRepo = prefsRepo,
                settings = settings
            )
        }
    }
}

@Composable
private fun AuthenticatedSession(
    uid: String,
    prefsRepo: PreferencesRepository,
    settings: UserSettings
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = remember(settings.appLanguage) { stringsFor(settings.appLanguage) }

    val db = remember(appContext) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val userRepo = remember(db) { UserAndSafetyRepository(db) }
    val chatRepo = remember(db) { ChatAndMatchmakingRepository(db) }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_$uid",
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    userRepo = userRepo,
                    chatRepo = chatRepo,
                    prefsRepo = prefsRepo,
                    currentUserId = uid
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, mainViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mainViewModel.setOnlinePresence(true)
                Lifecycle.Event.ON_STOP -> mainViewModel.setOnlinePresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accountState by mainViewModel.accountState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isInChatRoute = currentRoute == Routes.CHAT

    StrangerlyTheme(
        darkTheme = settings.themeMode == AppThemeMode.DARK,
        lateNightMode = settings.lateNightMode && isInChatRoute
    ) {
        when (val accState = accountState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StrangerlyLogo(size = 56.dp)
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Could not load your Strangerly profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = accState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        beforeSignOut = { mainViewModel.prepareSignOut() }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.logoutLabel)
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val account = accState.data
                when {
                    account == null -> {
                        OnboardingScreen(
                            strings = strings,
                            onComplete = { anonName, avatarId, lang, country, gender, interests ->
                                mainViewModel.completeOnboarding(
                                    anonymousName = anonName,
                                    avatarId = avatarId,
                                    appLanguage = lang,
                                    country = country,
                                    gender = gender,
                                    interests = interests
                                )
                            }
                        )
                    }

                    account.suspended -> {
                        SuspendedLockoutScreen(
                            reason = "Your Strangerly account was suspended after safety moderation review (${account.strikes} strike(s)).",
                            logoutLabel = strings.logoutLabel,
                            onLogout = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    beforeSignOut = { mainViewModel.prepareSignOut() }
                                )
                            }
                        )
                    }

                    else -> {
                        val onlineCount by mainViewModel.onlineCount.collectAsStateWithLifecycle()
                        val blockedUsers by mainViewModel.blockedUsers.collectAsStateWithLifecycle()
                        val connections by mainViewModel.connections.collectAsStateWithLifecycle()
                        val subscription by mainViewModel.subscription.collectAsStateWithLifecycle()
                        val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
                        val matchmakingState by mainViewModel.matchmakingState.collectAsStateWithLifecycle()
                        val statusBanner by mainViewModel.statusBanner.collectAsStateWithLifecycle()
                        val adminReports by mainViewModel.adminReports.collectAsStateWithLifecycle()
                        val adminUsers by mainViewModel.adminUsers.collectAsStateWithLifecycle()
                        val adminActions by mainViewModel.adminActions.collectAsStateWithLifecycle()
                        val adminActiveRooms by mainViewModel.adminActiveRoomsCount.collectAsStateWithLifecycle()

                        val snackbarHostState = remember { SnackbarHostState() }

                        LaunchedEffect(statusBanner) {
                            val msg = statusBanner
                            if (!msg.isNullOrBlank()) {
                                snackbarHostState.showSnackbar(msg)
                                mainViewModel.clearStatusBanner()
                            }
                        }

                        LaunchedEffect(matchmakingState) {
                            val matched = matchmakingState as? MatchmakingState.Matched
                            if (matched != null) {
                                mainViewModel.consumeMatchedRoom()
                                navController.navigate(Routes.chat(matched.roomId)) {
                                    launchSingleTop = true
                                }
                            }
                        }

                        val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.CONNECTIONS, Routes.PROFILE)

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (showBottomBar) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 4.dp
                                    ) {
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.HOME,
                                            onClick = {
                                                navController.navigate(Routes.HOME) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(Icons.Rounded.Home, contentDescription = strings.navHome) },
                                            label = { Text(strings.navHome) },
                                            modifier = Modifier.testTag("nav_home")
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.CONNECTIONS,
                                            onClick = {
                                                navController.navigate(Routes.CONNECTIONS) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(Icons.Rounded.Favorite, contentDescription = strings.navConnections) },
                                            label = { Text(strings.navConnections) },
                                            modifier = Modifier.testTag("nav_connections")
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.PROFILE,
                                            onClick = {
                                                navController.navigate(Routes.PROFILE) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(Icons.Rounded.Person, contentDescription = strings.navProfile) },
                                            label = { Text(strings.navProfile) },
                                            modifier = Modifier.testTag("nav_profile")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = Routes.HOME,
                                modifier = if (showBottomBar) {
                                    Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                } else {
                                    Modifier.fillMaxSize()
                                }
                            ) {
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        account = account,
                                        onlineCount = onlineCount,
                                        matchmakingState = matchmakingState,
                                        strings = strings,
                                        onFindStranger = { mainViewModel.startMatchmaking(account) },
                                        onCancelMatchmaking = { mainViewModel.resetMatchmakingToIdle() },
                                        onExpandSearch = { mainViewModel.acceptRelaxPreferences(account) },
                                        onUpdateQuickPreferences = { interests, prefLang, country, prefGender ->
                                            mainViewModel.updatePreferences(
                                                anonymousName = account.anonymousName,
                                                avatarId = account.avatarId,
                                                preferredLanguage = prefLang,
                                                appLanguage = settings.appLanguage,
                                                country = country,
                                                gender = account.gender,
                                                preferredGender = prefGender,
                                                interests = interests
                                            )
                                        },
                                        onOpenProfile = {
                                            navController.navigate(Routes.PROFILE) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenSettings = {
                                            navController.navigate(Routes.SETTINGS) {
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable(Routes.CONNECTIONS) {
                                    ConnectionsScreen(
                                        currentUserId = account.userId,
                                        connections = connections,
                                        strings = strings,
                                        onOpenChat = { roomId ->
                                            mainViewModel.openReconnectedRoom(roomId) { readyId ->
                                                navController.navigate(Routes.chat(readyId)) {
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        onRenameConnection = { conn, partnerUid, nickname ->
                                            mainViewModel.updateConnectionNickname(conn, partnerUid, nickname)
                                        },
                                        onRemoveConnection = { conn ->
                                            mainViewModel.removeConnection(conn.id)
                                        },
                                        onBlockPartner = { partnerUid, partnerName, connId ->
                                            mainViewModel.blockAndRemoveConnection(partnerUid, partnerName, connId)
                                        }
                                    )
                                }

                                composable(Routes.PROFILE) {
                                    ProfileScreen(
                                        account = account,
                                        settings = settings,
                                        isAdmin = isAdmin,
                                        strings = strings,
                                        onSaveProfile = { name, avatarId, prefLang, appLang, country, gender, prefGender, interests ->
                                            mainViewModel.updatePreferences(
                                                anonymousName = name,
                                                avatarId = avatarId,
                                                preferredLanguage = prefLang,
                                                appLanguage = appLang,
                                                country = country,
                                                gender = gender,
                                                preferredGender = prefGender,
                                                interests = interests
                                            )
                                        },
                                        onOpenSettings = {
                                            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                        },
                                        onOpenPremium = {
                                            navController.navigate(Routes.PREMIUM) { launchSingleTop = true }
                                        },
                                        onOpenAdmin = {
                                            navController.navigate(Routes.ADMIN) { launchSingleTop = true }
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.CHAT,
                                    arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                                ) { entry ->
                                    val roomId = entry.arguments?.getString("roomId").orEmpty()
                                    val chatViewModel: ChatViewModel = viewModel(
                                        key = "chat_${uid}_$roomId",
                                        factory = viewModelFactory {
                                            initializer {
                                                ChatViewModel(
                                                    chatRepo = chatRepo,
                                                    userRepo = userRepo,
                                                    aiService = AiModerationService(),
                                                    roomId = roomId,
                                                    currentUserId = uid
                                                )
                                            }
                                        }
                                    )

                                    ChatScreen(
                                        viewModel = chatViewModel,
                                        account = account,
                                        settings = settings,
                                        strings = strings,
                                        onToggleLateNightMode = { enabled ->
                                            mainViewModel.setLateNightMode(enabled)
                                        },
                                        onFindNextStranger = {
                                            navController.popBackStack(Routes.HOME, inclusive = false)
                                            mainViewModel.startMatchmaking(account)
                                        },
                                        onReturnHome = {
                                            navController.popBackStack(Routes.HOME, inclusive = false)
                                        }
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        blockedUsers = blockedUsers,
                                        strings = strings,
                                        onBack = { navController.popBackStack() },
                                        onThemeChanged = { mainViewModel.setThemeMode(it) },
                                        onAppLanguageChanged = { mainViewModel.setAppLanguage(it) },
                                        onConfirmBeforeNextChanged = { mainViewModel.setConfirmBeforeNext(it) },
                                        onReadReceiptsChanged = { mainViewModel.setReadReceipts(it) },
                                        onNotificationsChanged = { mainViewModel.setNotifications(it) },
                                        onUnblockUser = { mainViewModel.unblockUser(it) },
                                        onOpenPremium = {
                                            navController.navigate(Routes.PREMIUM) { launchSingleTop = true }
                                        },
                                        onLogout = {
                                            signOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                beforeSignOut = { mainViewModel.prepareSignOut() }
                                            )
                                        },
                                        onDeleteAccount = {
                                            mainViewModel.deleteAccount {
                                                signOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            }
                                        }
                                    )
                                }

                                composable(Routes.PREMIUM) {
                                    PremiumPlanScreen(
                                        subscription = subscription,
                                        strings = strings,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.ADMIN) {
                                    AdminDashboardScreen(
                                        onlineCount = onlineCount,
                                        activeRoomsCount = adminActiveRooms,
                                        reports = adminReports,
                                        users = adminUsers,
                                        actions = adminActions,
                                        onAppear = { mainViewModel.loadAdminStreams() },
                                        onResolveReport = { report, status, suspendUser, reason ->
                                            mainViewModel.adminResolveReport(report, status, suspendUser, reason)
                                        },
                                        onToggleSuspend = { targetUid, suspend, reason ->
                                            mainViewModel.adminToggleSuspend(targetUid, suspend, reason)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuspendedLockoutScreen(
    reason: String?,
    logoutLabel: String,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Account Suspended",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = reason?.takeIf { it.isNotBlank() }
                        ?: "Your Strangerly account was suspended for violating community safety guidelines.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onLogout,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(logoutLabel)
                }
            }
        }
    }
}
