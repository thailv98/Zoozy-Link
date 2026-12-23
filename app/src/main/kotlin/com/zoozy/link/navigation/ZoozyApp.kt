package com.zoozy.link.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zoozy.link.AppContainer
import com.zoozy.link.core.billing.BillingProducts
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyTheme
import com.zoozy.link.core.designsystem.ZoozyUiPrefs
import com.zoozy.link.core.preferences.UserSettings
import com.zoozy.link.data.StoreMessage
import com.zoozy.link.feature.achievements.AchievementsScreen
import com.zoozy.link.feature.collection.CollectionScreen
import com.zoozy.link.feature.gameplay.GameRoute
import com.zoozy.link.feature.home.HomeScreen
import com.zoozy.link.feature.levels.LevelMapScreen
import com.zoozy.link.feature.missions.MissionsScreen
import com.zoozy.link.feature.onboarding.OnboardingScreen
import com.zoozy.link.feature.premium.PremiumScreen
import com.zoozy.link.feature.settings.SettingsScreen
import com.zoozy.link.feature.shop.ShopScreen
import com.zoozy.link.feature.splash.SplashScreen
import com.zoozy.link.feature.stats.StatisticsScreen
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.ui.LocalAppContainer

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LEVELS = "levels"
    const val GAME = "game/{mode}?level={level}&resume={resume}&size={size}"
    const val SETTINGS = "settings"
    const val SHOP = "shop"
    const val PREMIUM = "premium"
    const val COLLECTION = "collection"
    const val ACHIEVEMENTS = "achievements"
    const val MISSIONS = "missions"
    const val STATS = "stats"

    fun game(mode: GameMode, level: Int = 0, resume: Boolean = false, size: String = "MEDIUM") =
        "game/${mode.name}?level=$level&resume=$resume&size=$size"
}

@Composable
fun ZoozyApp(container: AppContainer, navController: NavHostController = rememberNavController()) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(container) {
        container.store.messages.collect { message ->
            val text = when (message) {
                is StoreMessage.Delivered -> deliveredText(message.productId)
                is StoreMessage.Pending -> "Your purchase is pending. It will be delivered once payment completes."
                StoreMessage.Canceled -> null
                StoreMessage.AlreadyOwned -> "You already own this item. Restoring it now."
                is StoreMessage.Error -> message.message
                is StoreMessage.Restored -> if (message.count > 0) "Purchases restored." else "No purchases to restore."
            }
            if (text != null) snackbar.showSnackbar(text)
        }
    }

    ZoozyTheme {
        CompositionLocalProvider(
            LocalAppContainer provides container,
            LocalZoozyUiPrefs provides ZoozyUiPrefs(reducedMotion = settings.reducedMotion),
        ) {
            Box(Modifier.fillMaxSize()) {
                ZoozyNavHost(navController, settings.reducedMotion)
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
                ) { data ->
                    Snackbar(containerColor = ZoozyColors.Ink, contentColor = Color.White, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                        Text(data.visuals.message)
                    }
                }
            }
        }
    }
}

private fun deliveredText(productId: String) = when (productId) {
    BillingProducts.PREMIUM_UNLOCK -> "Welcome to Zoozy Premium! Your perks are unlocked."
    BillingProducts.THEME_BUNDLE -> "Theme Bundle unlocked! Pick a theme in your Collection."
    BillingProducts.HINT_BUNDLE -> "Hint Bundle delivered: +15 hints and +10 shuffles."
    else -> "Coins delivered. Thank you!"
}

@Composable
private fun ZoozyNavHost(navController: NavHostController, reducedMotion: Boolean) {
    val duration = if (reducedMotion) 0 else 280
    val enter: AnimatedContentTransitionScope<*>.() -> EnterTransition = {
        if (reducedMotion) EnterTransition.None
        else fadeIn(tween(duration)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(duration)) { it / 6 }
    }
    val exit: AnimatedContentTransitionScope<*>.() -> ExitTransition = { if (reducedMotion) ExitTransition.None else fadeOut(tween(duration)) }
    val popEnter: AnimatedContentTransitionScope<*>.() -> EnterTransition = { if (reducedMotion) EnterTransition.None else fadeIn(tween(duration)) }
    val popExit: AnimatedContentTransitionScope<*>.() -> ExitTransition = {
        if (reducedMotion) ExitTransition.None
        else fadeOut(tween(duration)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(duration)) { it / 6 }
    }

    fun back() { navController.popBackStack() }
    fun home() { navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true }; launchSingleTop = true } }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = { enter() },
        exitTransition = { exit() },
        popEnterTransition = { popEnter() },
        popExitTransition = { popExit() },
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(onFinished = { onboarded ->
                navController.navigate(if (onboarded) Routes.HOME else Routes.ONBOARDING) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            })
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onDone = {
                navController.navigate(Routes.game(GameMode.CLASSIC, level = 1)) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.HOME) {
            HomeScreen(
                onPlay = { level, resume -> navController.navigate(Routes.game(GameMode.CLASSIC, level, resume)) },
                onMode = { mode, resume, size -> navController.navigate(Routes.game(mode, 0, resume, size)) },
                onNavigate = { route -> navController.navigate(route) },
            )
        }
        composable(Routes.LEVELS) {
            LevelMapScreen(
                onBack = ::back,
                onLevel = { level, resume -> navController.navigate(Routes.game(GameMode.CLASSIC, level, resume)) },
            )
        }
        composable(
            Routes.GAME,
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType },
                navArgument("level") { type = NavType.IntType; defaultValue = 0 },
                navArgument("resume") { type = NavType.BoolType; defaultValue = false },
                navArgument("size") { type = NavType.StringType; defaultValue = "MEDIUM" },
            ),
        ) { entry ->
            val args = entry.arguments
            val mode = runCatching { GameMode.valueOf(args?.getString("mode").orEmpty()) }.getOrDefault(GameMode.CLASSIC)
            GameRoute(
                mode = mode,
                level = args?.getInt("level") ?: 0,
                resume = args?.getBoolean("resume") ?: false,
                relaxSize = args?.getString("size") ?: "MEDIUM",
                onExit = {
                    if (!navController.popBackStack(Routes.HOME, inclusive = false)) home()
                },
                onPlayLevel = { next ->
                    navController.navigate(Routes.game(GameMode.CLASSIC, next)) {
                        popUpTo(Routes.GAME) { inclusive = true }
                    }
                },
                onRestart = { m, lvl, size ->
                    navController.navigate(Routes.game(m, lvl, false, size)) { popUpTo(Routes.GAME) { inclusive = true } }
                },
                onOpenShop = { navController.navigate(Routes.SHOP) },
            )
        }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = ::back, onReplayTutorial = { navController.navigate(Routes.game(GameMode.CLASSIC, 1)) }) }
        composable(Routes.SHOP) { ShopScreen(onBack = ::back, onPremium = { navController.navigate(Routes.PREMIUM) }) }
        composable(Routes.PREMIUM) { PremiumScreen(onBack = ::back) }
        composable(Routes.COLLECTION) { CollectionScreen(onBack = ::back, onShop = { navController.navigate(Routes.SHOP) }, onPremium = { navController.navigate(Routes.PREMIUM) }) }
        composable(Routes.ACHIEVEMENTS) { AchievementsScreen(onBack = ::back) }
        composable(Routes.MISSIONS) {
            MissionsScreen(onBack = ::back, onPlayDaily = { navController.navigate(Routes.game(GameMode.DAILY)) })
        }
        composable(Routes.STATS) { StatisticsScreen(onBack = ::back, onPremium = { navController.navigate(Routes.PREMIUM) }) }
    }
}
