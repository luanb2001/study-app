package com.example.myapplication.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

private const val TAB_SLIDE_MILLIS = 250
private const val TAB_FADE_MILLIS = 180
internal const val BOOK_FADE_MILLIS = 180
internal const val PUSH_MILLIS = 260
internal const val BACK_START_ALPHA = 0.6f

internal enum class NavigationMotion { TAB, BOOK, PUSH }

private fun tabPosition(route: String?): Int? = when (route) {
    Routes.HOME -> 0
    Routes.CALENDAR -> 1
    Routes.SUBJECTS, Routes.SUBJECT_DETAIL -> 2
    Routes.PROFILE -> 3
    else -> null
}

private fun tabDirection(initialRoute: String?, targetRoute: String?): Int =
    if ((tabPosition(targetRoute) ?: 0) > (tabPosition(initialRoute) ?: 0)) 1 else -1

internal fun tabEnter(initialRoute: String?, targetRoute: String?): EnterTransition {
    val direction = tabDirection(initialRoute, targetRoute)

    return slideInHorizontally(tween(TAB_SLIDE_MILLIS)) { direction * it } + fadeIn(tween(TAB_FADE_MILLIS))
}

internal fun tabExit(initialRoute: String?, targetRoute: String?): ExitTransition {
    val direction = tabDirection(initialRoute, targetRoute)

    return slideOutHorizontally(tween(TAB_SLIDE_MILLIS)) { -direction * it } + fadeOut(tween(TAB_FADE_MILLIS))
}

private val bookRoutes = setOf(Routes.HOME to Routes.REVIEW_MODE, Routes.SUBJECTS to Routes.SUBJECT_DETAIL)

private fun isTabChange(initialRoute: String?, targetRoute: String?): Boolean {
    val initialPosition = tabPosition(initialRoute) ?: return false
    val targetPosition = tabPosition(targetRoute) ?: return false

    return initialPosition != targetPosition
}

internal fun navigationMotion(initialRoute: String?, targetRoute: String?): NavigationMotion = when {
    (initialRoute to targetRoute) in bookRoutes || (targetRoute to initialRoute) in bookRoutes -> NavigationMotion.BOOK
    isTabChange(initialRoute, targetRoute) -> NavigationMotion.TAB
    else -> NavigationMotion.PUSH
}
