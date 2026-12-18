package com.souvikdutta.expensetracker.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val HOME = "home"
    const val ADD = "add"
    const val EXPENSE_ID = "expenseId"
    const val ADD_PATTERN = "add?$EXPENSE_ID={$EXPENSE_ID}"
    const val REVIEW = "review"
    const val MANAGE = "manage"
    const val IMPORT = "import"
    const val DASHBOARD = "dashboard"
    const val LEGAL = "legal"
    const val MONTH = "month"
    const val DASHBOARD_PATTERN = "dashboard?$MONTH={$MONTH}"
    const val INCOME = "income"
    const val INCOME_ID = "incomeId"
    const val INCOME_PATTERN = "income?$INCOME_ID={$INCOME_ID}"

    fun add(expenseId: Long? = null) = if (expenseId == null) ADD else "add?$EXPENSE_ID=$expenseId"
    /** The month is written as yyyy-MM, for example 2026-05. */
    fun dashboard(month: java.time.YearMonth) = "dashboard?$MONTH=$month"
    fun income(incomeId: Long? = null) = if (incomeId == null) INCOME else "income?$INCOME_ID=$incomeId"
}

private const val TRANSITION_MS = 260

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    home: @Composable (NavHostController) -> Unit,
    add: @Composable (NavHostController, Long?) -> Unit,
    review: @Composable (NavHostController) -> Unit,
    manage: @Composable (NavHostController) -> Unit,
    import: @Composable (NavHostController) -> Unit,
    income: @Composable (NavHostController, Long?) -> Unit,
    dashboard: @Composable (NavHostController) -> Unit,
    legal: @Composable (NavHostController) -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
        enterTransition = { fadeIn(tween(TRANSITION_MS)) + slideIn(AnimatedContentTransitionScope.SlideDirection.Up) },
        exitTransition = { fadeOut(tween(TRANSITION_MS)) },
        popEnterTransition = { fadeIn(tween(TRANSITION_MS)) },
        popExitTransition = { fadeOut(tween(TRANSITION_MS)) + slideOut(AnimatedContentTransitionScope.SlideDirection.Down) },
    ) {
        composable(Routes.HOME) { home(navController) }
        composable(
            route = Routes.ADD_PATTERN,
            arguments = listOf(navArgument(Routes.EXPENSE_ID) { type = NavType.LongType; defaultValue = -1L }),
        ) { entry ->
            val id = entry.arguments?.getLong(Routes.EXPENSE_ID)?.takeIf { it > 0 }
            add(navController, id)
        }
        composable(Routes.REVIEW) { review(navController) }
        composable(Routes.MANAGE) { manage(navController) }
        composable(Routes.IMPORT) { import(navController) }
        composable(Routes.LEGAL) { legal(navController) }
        composable(
            route = Routes.DASHBOARD_PATTERN,
            arguments = listOf(navArgument(Routes.MONTH) { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { dashboard(navController) }
        composable(
            route = Routes.INCOME_PATTERN,
            arguments = listOf(navArgument(Routes.INCOME_ID) { type = NavType.LongType; defaultValue = -1L }),
        ) { entry ->
            val id = entry.arguments?.getLong(Routes.INCOME_ID)?.takeIf { it > 0 }
            income(navController, id)
        }
    }
}

private fun AnimatedContentTransitionScope<*>.slideIn(direction: AnimatedContentTransitionScope.SlideDirection) =
    slideIntoContainer(direction, tween(TRANSITION_MS), initialOffset = { it / 12 })

private fun AnimatedContentTransitionScope<*>.slideOut(direction: AnimatedContentTransitionScope.SlideDirection) =
    slideOutOfContainer(direction, tween(TRANSITION_MS), targetOffset = { it / 12 })
