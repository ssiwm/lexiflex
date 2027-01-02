package com.engapp.lexiflow.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.engapp.lexiflow.domain.ProAccessState
import com.engapp.lexiflow.domain.TrialAndProPolicy
import com.engapp.lexiflow.ui.components.GlassNavItem
import com.engapp.lexiflow.ui.components.LiquidGlassBottomBar
import com.engapp.lexiflow.ui.feedback.LocalFeedbackEngine
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.screens.ArtStudioScreen
import com.engapp.lexiflow.ui.screens.ArticleReaderScreen
import com.engapp.lexiflow.ui.screens.AudioCommuteScreen
import com.engapp.lexiflow.ui.screens.DictionaryScreen
import com.engapp.lexiflow.ui.screens.IdiomQuizScreen
import com.engapp.lexiflow.ui.screens.IdiomsScreen
import com.engapp.lexiflow.ui.screens.LearnScreen
import com.engapp.lexiflow.ui.screens.PolishTrapsQuizScreen
import com.engapp.lexiflow.ui.screens.ProUnlockScreen
import com.engapp.lexiflow.ui.screens.ProfileScreen
import com.engapp.lexiflow.ui.screens.QuizArenaScreen
import com.engapp.lexiflow.ui.screens.ReviewsHubScreen
import com.engapp.lexiflow.ui.screens.RoleplayScreen
import com.engapp.lexiflow.ui.screens.SettingsScreen
import com.engapp.lexiflow.ui.screens.SrsReviewScreen
import com.engapp.lexiflow.ui.screens.TrackDetailScreen
import com.engapp.lexiflow.ui.screens.TracksScreen
import com.engapp.lexiflow.ui.screens.TriageScreen
import com.engapp.lexiflow.ui.screens.WordDetailScreen
import com.engapp.lexiflow.ui.screens.WritingLabScreen
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

private data class BottomNavTab(
    val route: String,
    val labelPl: String,
    val labelEn: String,
    val icon: ImageVector
) {
    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)
}

private val bottomTabs = listOf(
    BottomNavTab("learn", "Nauka", "Learn", Icons.Default.School),
    BottomNavTab("reviews", "Powtórki", "Reviews", Icons.Default.Replay),
    BottomNavTab("dictionary", "Słownik", "Dictionary", Icons.Default.Book),
    BottomNavTab("tracks", "Ścieżki", "Tracks", Icons.Default.Layers),
    BottomNavTab("idioms", "Idiomy", "Idioms", Icons.Default.AutoAwesome)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LexiNavHost(viewModel: LexiViewModel) {
    val navController = rememberNavController()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val persistedSettings by viewModel.persistedSettings.collectAsStateWithLifecycle()
    val proAccessState by viewModel.proAccessState.collectAsStateWithLifecycle()
    val hasFullAccess = TrialAndProPolicy.hasFullAccess(proAccessState)
    val appLang = persistedSettings?.resolvedLang() ?: AppLang.PL
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "learn"
    val baseRoute = currentRoute.substringBefore("?")
    val isTopLevel = bottomTabs.any { it.route == baseRoute }
    val isApple = LexiTheme.isApple
    val showStandardTopBar = !isApple && isTopLevel && baseRoute != "learn"
    val fullBleedRoute = (isApple && isTopLevel) || baseRoute == "learn" || !isTopLevel

    fun navigateTopLevel(targetRoute: String) {
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateGated(targetRoute: String, topLevel: Boolean = false) {
        val allowed = hasFullAccess || TrialAndProPolicy.isRouteFreeAfterTrial(targetRoute)
        val destination = if (allowed) targetRoute else "pro_unlock"
        if (allowed && topLevel) {
            navigateTopLevel(destination)
        } else {
            runCatching { navController.navigate(destination) { launchSingleTop = true } }
        }
    }

    val incomingEvent by viewModel.incomingEvent.collectAsStateWithLifecycle()
    var pendingReaderText by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReaderUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var handledFirstRunOnboarding by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(persistedSettings) {
        val loaded = persistedSettings ?: return@LaunchedEffect
        if (!handledFirstRunOnboarding) {
            handledFirstRunOnboarding = true
            if (!loaded.profile.onboardingCompleted && incomingEvent == null && baseRoute == "learn") {
                navController.navigate("onboarding") {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(incomingEvent?.nonce, persistedSettings) {
        val evt = incomingEvent ?: return@LaunchedEffect
        if (persistedSettings == null) return@LaunchedEffect
        when {
            evt.openWordId != null -> {
                if (evt.openWordId > 0L) {
                    navController.navigate("word/${evt.openWordId}") { launchSingleTop = true }
                }
                viewModel.consumeIncomingEvent()
            }
            !evt.startRoute.isNullOrBlank() -> {
                val target = evt.startRoute
                val targetBase = target.substringBefore("?")
                if (com.engapp.lexiflow.domain.NavRouteValidator.isAllowedStartRoute(target)) {
                    if (bottomTabs.any { it.route == targetBase }) {
                        navigateGated(targetBase, topLevel = true)
                    } else {
                        navigateGated(target)
                    }
                }
                viewModel.consumeIncomingEvent()
            }
            evt.readerText != null || evt.readerUrl != null -> {
                pendingReaderText = evt.readerText
                pendingReaderUrl = evt.readerUrl
                navigateGated("article_reader")
                viewModel.consumeIncomingEvent()
            }
        }
    }

    CompositionLocalProvider(
        LocalAppLang provides appLang,
        LocalFeedbackEngine provides viewModel.feedbackEngine
    ) {
    Scaffold(
        contentWindowInsets = if (fullBleedRoute) WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (showStandardTopBar) {
                TopAppBar(
                    title = {
                        val title = when (baseRoute) {
                            "reviews" -> tr("Powtórki • SRS", "Reviews • SRS")
                            "dictionary" -> tr("Słownik", "Dictionary")
                            "tracks" -> tr("Ścieżki i listy", "Tracks & Lists")
                            "idioms" -> tr("Idiomy i phrasale", "Idioms & Phrasals")
                            else -> "LexiFlow B1–C2"
                        }
                        Text(text = title, fontWeight = FontWeight.Bold)
                    },
                    actions = {
                        if (baseRoute == "dictionary") {
                            IconButton(onClick = {
                                pendingReaderText = null
                                pendingReaderUrl = null
                                navigateGated("article_reader")
                            }) {
                                Icon(Icons.AutoMirrored.Filled.Article, contentDescription = tr("Czytnik artykułów", "Article Reader"))
                            }
                        }
                        IconButton(onClick = { navController.navigate("settings") }) {
                            Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia", "Settings"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        bottomBar = {
            if (isTopLevel) {
                if (LexiTheme.isApple) {
                    LiquidGlassBottomBar(
                        items = bottomTabs.map { tab ->
                            GlassNavItem(
                                route = tab.route,
                                label = tab.label(appLang),
                                icon = tab.icon,
                                badgeCount = if (tab.route == "reviews") stats.dueNow else 0,
                                isLocked = !hasFullAccess && !TrialAndProPolicy.isRouteFreeAfterTrial(tab.route)
                            )
                        },
                        selectedRoute = baseRoute,
                        onSelect = { targetRoute ->
                            viewModel.feedbackEngine.tick()
                            navigateGated(targetRoute, topLevel = true)
                        }
                    )
                } else {
                    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                    val cappedDensity = remember(baseDensity) {
                        androidx.compose.ui.unit.Density(
                            density = baseDensity.density,
                            fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
                        )
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides cappedDensity
                    ) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        bottomTabs.forEach { tab ->
                            val selected = baseRoute == tab.route
                            val tabLabel = tab.label(appLang)
                            val isLocked = !hasFullAccess && !TrialAndProPolicy.isRouteFreeAfterTrial(tab.route)
                            val dueDesc = when {
                                isLocked -> com.engapp.lexiflow.ui.i18n.tr("Pro, zablokowane", "Pro, locked")
                                tab.route == "reviews" && stats.dueNow > 0 -> com.engapp.lexiflow.ui.i18n.tr(
                                    "${stats.dueNow} do powtórki",
                                    "${stats.dueNow} due"
                                )
                                else -> null
                            }
                            NavigationBarItem(
                                modifier = if (dueDesc != null) {
                                    Modifier.semantics { stateDescription = dueDesc }
                                } else Modifier,
                                selected = selected,
                                onClick = {
                                    viewModel.feedbackEngine.tick()
                                    navigateGated(tab.route, topLevel = true)
                                },
                                icon = {
                                    if (isLocked) {
                                        BadgedBox(
                                            badge = {
                                                Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                                    Icon(
                                                        Icons.Default.Lock,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(tab.icon, contentDescription = null)
                                        }
                                    } else if (tab.route == "reviews" && stats.dueNow > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                                    Text(
                                                        text = if (stats.dueNow > 99) "99+" else "${stats.dueNow}",
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(tab.icon, contentDescription = null)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = null)
                                    }
                                },
                                label = { Text(tabLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "learn",
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable("learn") {
                LearnScreen(
                    viewModel = viewModel,
                    onStartSrs = { mode -> navigateGated("srs_session?mode=$mode") },
                    onStartTriage = { startId ->
                        if (startId != null && startId > 0) navigateGated("triage_session?wordId=$startId")
                        else navigateGated("triage_session?wordId=-1")
                    },
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onOpenSearch = { navigateTopLevel("dictionary") },
                    onOpenTracks = { navigateGated("tracks", topLevel = true) },
                    onOpenTrack = { tid -> navigateGated("track/$tid") },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenArtStudio = { navigateGated("art_studio") },
                    onOpenReader = {
                        pendingReaderText = null
                        pendingReaderUrl = null
                        navigateGated("article_reader")
                    },
                    onOpenCommute = { navigateGated("audio_commute") },
                    onOpenPolishTraps = { navigateGated("polish_traps_quiz") },
                    onOpenRoleplay = { navigateGated("roleplay") },
                    onOpenReviews = { navigateGated("reviews", topLevel = true) },
                    onOpenPhrasals = { navigateGated("phrasals") },
                    onOpenWriting = { navigateGated("writing?wordId=-1") },
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenQuizArena = { navigateGated("quiz_arena") },
                    onOpenDailyChallenge = { navigateGated("quiz_arena?daily=true") },
                    onOpenProUnlock = { navController.navigate("pro_unlock") { launchSingleTop = true } }
                )
            }
            composable(
                route = "quiz_arena?daily={daily}",
                arguments = listOf(navArgument("daily") { type = NavType.BoolType; defaultValue = false })
            ) { entry ->
                val autoDaily = entry.arguments?.getBoolean("daily") ?: false
                QuizArenaScreen(
                    viewModel = viewModel,
                    autoStartDaily = autoDaily,
                    onBack = { navController.popBackStack() },
                    onOpenPolishTraps = { navController.navigate("polish_traps_quiz") },
                    onOpenIdiomQuiz = { navController.navigate("idiom_quiz?type=IDIOM") },
                    onOpenPhrasalQuiz = { navController.navigate("idiom_quiz?type=PHRASAL_VERB") },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable("onboarding") {
                ProfileScreen(
                    viewModel = viewModel,
                    isOnboarding = true,
                    onFinished = {
                        navController.navigate("learn") {
                            popUpTo("onboarding") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("profile") {
                ProfileScreen(
                    viewModel = viewModel,
                    isOnboarding = false,
                    onFinished = { navController.popBackStack() },
                    onReplayOnboarding = { navController.navigate("onboarding") },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable("reviews") {
                ReviewsHubScreen(
                    viewModel = viewModel,
                    onStartSrs = { mode, deck, limit, tid ->
                        navController.navigate("srs_session?mode=$mode&deck=$deck&limit=$limit&trackId=$tid")
                    },
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onOpenCommute = { navController.navigate("audio_commute") },
                    onOpenIdioms = { navigateTopLevel("idioms") },
                    onOpenPhrasals = { navController.navigate("phrasals") },
                    onOpenWriting = { navController.navigate("writing?wordId=-1") },
                    onOpenRoleplay = { navController.navigate("roleplay") },
                    onOpenQuizArena = { navController.navigate("quiz_arena") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("dictionary") {
                DictionaryScreen(
                    viewModel = viewModel,
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onOpenReader = {
                        pendingReaderText = null
                        pendingReaderUrl = null
                        navigateGated("article_reader")
                    },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("tracks") {
                TracksScreen(
                    viewModel = viewModel,
                    onOpenTrack = { trackId -> navController.navigate("track/$trackId") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("idioms") {
                IdiomsScreen(
                    viewModel = viewModel,
                    initialTab = 0,
                    isTopLevel = true,
                    onBack = {},
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onOpenSettings = { navController.navigate("settings") },
                    onStartQuiz = { typeKey -> navController.navigate("idiom_quiz?type=$typeKey") }
                )
            }
            composable("phrasals") {
                IdiomsScreen(
                    viewModel = viewModel,
                    initialTab = 1,
                    isTopLevel = false,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onOpenSettings = { navController.navigate("settings") },
                    onStartQuiz = { typeKey -> navController.navigate("idiom_quiz?type=$typeKey") }
                )
            }
            composable(
                route = "writing?wordId={wordId}",
                arguments = listOf(navArgument("wordId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                val wordId = entry.arguments?.getLong("wordId") ?: -1L
                WritingLabScreen(
                    viewModel = viewModel,
                    preselectedWordId = if (wordId > 0) wordId else null,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenRoleplay = { navController.navigate("roleplay") }
                )
            }
            composable(
                route = "srs_session?mode={mode}&deck={deck}&limit={limit}&trackId={trackId}",
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType; defaultValue = "ADAPTIVE" },
                    navArgument("deck") { type = NavType.StringType; defaultValue = "DUE_NOW" },
                    navArgument("limit") { type = NavType.IntType; defaultValue = 20 },
                    navArgument("trackId") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val modeKey = entry.arguments?.getString("mode") ?: "ADAPTIVE"
                val deckKey = entry.arguments?.getString("deck") ?: "DUE_NOW"
                val limit = entry.arguments?.getInt("limit") ?: 20
                val trackId = entry.arguments?.getString("trackId") ?: ""
                SrsReviewScreen(
                    viewModel = viewModel,
                    initialModeKey = modeKey,
                    deckKey = deckKey,
                    sessionLimit = limit,
                    trackId = trackId,
                    onBack = { navController.popBackStack() },
                    onPracticeWriting = { id -> navController.navigate("writing?wordId=$id") }
                )
            }
            composable(
                route = "triage_session?wordId={wordId}",
                arguments = listOf(navArgument("wordId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                val startId = entry.arguments?.getLong("wordId") ?: -1L
                TriageScreen(
                    viewModel = viewModel,
                    initialWordId = if (startId > 0) startId else null,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { id -> navController.navigate("word/$id") },
                    onPracticeWriting = { id -> navController.navigate("writing?wordId=$id") },
                    onOpenArtStudio = { navController.navigate("art_studio") }
                )
            }
            composable(
                route = "word/{wordId}",
                arguments = listOf(navArgument("wordId") { type = NavType.LongType })
            ) { entry ->
                val wordId = entry.arguments?.getLong("wordId") ?: return@composable
                WordDetailScreen(
                    wordId = wordId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onPracticeWriting = { id -> navigateGated("writing?wordId=$id") },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable(
                route = "track/{trackId}",
                arguments = listOf(navArgument("trackId") { type = NavType.StringType })
            ) { entry ->
                val trackId = entry.arguments?.getString("trackId") ?: return@composable
                TrackDetailScreen(
                    trackId = trackId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable(
                route = "idiom_quiz?type={type}",
                arguments = listOf(navArgument("type") { type = NavType.StringType; defaultValue = "IDIOM" })
            ) { entry ->
                val filterType = entry.arguments?.getString("type") ?: "IDIOM"
                IdiomQuizScreen(
                    viewModel = viewModel,
                    filterType = filterType,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenArtStudio = { navigateGated("art_studio") },
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenProUnlock = { navController.navigate("pro_unlock") { launchSingleTop = true } }
                )
            }
            composable("pro_unlock") {
                ProUnlockScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("art_studio") {
                ArtStudioScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("article_reader") {
                ArticleReaderScreen(
                    viewModel = viewModel,
                    initialText = pendingReaderText,
                    initialUrl = pendingReaderUrl,
                    onInitialConsumed = {
                        pendingReaderText = null
                        pendingReaderUrl = null
                    },
                    onBack = {
                        pendingReaderText = null
                        pendingReaderUrl = null
                        navController.popBackStack()
                    },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable("audio_commute") {
                AudioCommuteScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable("polish_traps_quiz") {
                PolishTrapsQuizScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { id -> navController.navigate("word/$id") }
                )
            }
            composable("roleplay") {
                RoleplayScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
        }
    }
    }
}
