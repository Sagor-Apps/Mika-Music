package dev.sagor.mika.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.ui.navigation.MikaRoute
import kotlin.math.roundToInt

/**
 * Centralized Material 3 emphasized motion system for Mika Player.
 *
 * Separates lateral top-level tab switches (directional horizontal glide + crisp crossfade,
 * no jarring full-screen scaling) from hierarchical push/pop navigation (shared-axis-X parallax)
 * and utility/overlay routes (subtle upward reveal).
 */
object MikaMotion {
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    val TabIndicatorSpring: SpringSpec<Dp> = spring(
        dampingRatio = 0.82f,
        stiffness = 520f
    )
    val PillScaleSpring: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 560f
    )
    val PagerScrollSpec: TweenSpec<Float> = tween(
        durationMillis = 300,
        easing = EmphasizedDecelerate
    )

    fun destinationToBottomNav(destination: NavDestination?): BottomNavDest? {
        if (destination == null) return null
        return when {
            destination.hasRoute<MikaRoute.Home>() -> BottomNavDest.HOME
            destination.hasRoute<MikaRoute.Folders>() -> BottomNavDest.FOLDERS
            destination.hasRoute<MikaRoute.Library>() -> BottomNavDest.LIBRARY
            destination.hasRoute<MikaRoute.Playlists>() -> BottomNavDest.PLAYLISTS
            destination.hasRoute<MikaRoute.Videos>() -> BottomNavDest.VIDEOS
            destination.hasRoute<MikaRoute.YouTube>() -> BottomNavDest.YOUTUBE
            destination.hasRoute<MikaRoute.Genres>() -> BottomNavDest.GENRES
            destination.hasRoute<MikaRoute.Statistics>() -> BottomNavDest.STATISTICS
            else -> null
        }
    }

    private fun isVerticalSheetRoute(destination: NavDestination?): Boolean {
        if (destination == null) return false
        return destination.hasRoute<MikaRoute.Search>() ||
            destination.hasRoute<MikaRoute.SoundControl>() ||
            destination.hasRoute<MikaRoute.Lyrics>()
    }

    private fun tabDirection(
        initial: NavDestination?,
        target: NavDestination?,
        order: List<BottomNavDest>
    ): Int? {
        val from = destinationToBottomNav(initial) ?: return null
        val to = destinationToBottomNav(target) ?: return null
        if (from == to) return 0
        val effectiveOrder = if (order.isNotEmpty()) order else BottomNavDest.entries
        val fromIdx = effectiveOrder.indexOf(from).takeIf { it >= 0 } ?: BottomNavDest.entries.indexOf(from)
        val toIdx = effectiveOrder.indexOf(to).takeIf { it >= 0 } ?: BottomNavDest.entries.indexOf(to)
        return if (toIdx >= fromIdx) 1 else -1
    }

    fun navEnterTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        bottomNavOrder: List<BottomNavDest>
    ): EnterTransition {
        val dir = tabDirection(scope.initialState.destination, scope.targetState.destination, bottomNavOrder)
        if (dir != null) {
            if (dir == 0) return EnterTransition.None
            return slideInHorizontally(
                animationSpec = tween(durationMillis = 270, easing = EmphasizedDecelerate)
            ) { (it * 0.085f * dir).roundToInt() } + fadeIn(
                animationSpec = tween(durationMillis = 200, delayMillis = 25, easing = LinearOutSlowInEasing)
            )
        }
        if (isVerticalSheetRoute(scope.targetState.destination)) {
            return slideInVertically(
                animationSpec = tween(durationMillis = 310, easing = EmphasizedDecelerate)
            ) { (it * 0.06f).roundToInt() } + fadeIn(
                animationSpec = tween(durationMillis = 210, easing = EmphasizedDecelerate)
            )
        }
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 330, easing = EmphasizedDecelerate)
        ) { (it * 0.20f).roundToInt() } + fadeIn(
            animationSpec = tween(durationMillis = 210, delayMillis = 25, easing = LinearOutSlowInEasing)
        )
    }

    fun navExitTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        bottomNavOrder: List<BottomNavDest>
    ): ExitTransition {
        val dir = tabDirection(scope.initialState.destination, scope.targetState.destination, bottomNavOrder)
        if (dir != null) {
            if (dir == 0) return ExitTransition.None
            return slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = EmphasizedAccelerate)
            ) { (-it * 0.055f * dir).roundToInt() } + fadeOut(
                animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing)
            )
        }
        if (isVerticalSheetRoute(scope.targetState.destination)) {
            return fadeOut(
                animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
            )
        }
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 290, easing = EmphasizedDecelerate)
        ) { (-it * 0.08f).roundToInt() } + fadeOut(
            animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing)
        )
    }

    fun navPopEnterTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        bottomNavOrder: List<BottomNavDest>
    ): EnterTransition {
        val dir = tabDirection(scope.initialState.destination, scope.targetState.destination, bottomNavOrder)
        if (dir != null) {
            if (dir == 0) return EnterTransition.None
            return slideInHorizontally(
                animationSpec = tween(durationMillis = 270, easing = EmphasizedDecelerate)
            ) { (it * 0.085f * dir).roundToInt() } + fadeIn(
                animationSpec = tween(durationMillis = 200, delayMillis = 25, easing = LinearOutSlowInEasing)
            )
        }
        if (isVerticalSheetRoute(scope.initialState.destination)) {
            return fadeIn(
                animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing)
            )
        }
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 310, easing = EmphasizedDecelerate)
        ) { (-it * 0.08f).roundToInt() } + fadeIn(
            animationSpec = tween(durationMillis = 190, delayMillis = 20, easing = LinearOutSlowInEasing)
        )
    }

    fun navPopExitTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        bottomNavOrder: List<BottomNavDest>
    ): ExitTransition {
        val dir = tabDirection(scope.initialState.destination, scope.targetState.destination, bottomNavOrder)
        if (dir != null) {
            if (dir == 0) return ExitTransition.None
            return slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = EmphasizedAccelerate)
            ) { (-it * 0.055f * dir).roundToInt() } + fadeOut(
                animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing)
            )
        }
        if (isVerticalSheetRoute(scope.initialState.destination)) {
            return slideOutVertically(
                animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate)
            ) { (it * 0.05f).roundToInt() } + fadeOut(
                animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
            )
        }
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 270, easing = EmphasizedAccelerate)
        ) { (it * 0.20f).roundToInt() } + fadeOut(
            animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
        )
    }

    fun settingsTransition(isForward: Boolean): ContentTransform {
        val enter = if (isForward) {
            slideInHorizontally(tween(300, easing = EmphasizedDecelerate)) { (it * 0.18f).roundToInt() } +
                fadeIn(tween(190, delayMillis = 25, easing = LinearOutSlowInEasing))
        } else {
            slideInHorizontally(tween(290, easing = EmphasizedDecelerate)) { (-it * 0.08f).roundToInt() } +
                fadeIn(tween(180, delayMillis = 20, easing = LinearOutSlowInEasing))
        }
        val exit = if (isForward) {
            slideOutHorizontally(tween(260, easing = EmphasizedDecelerate)) { (-it * 0.07f).roundToInt() } +
                fadeOut(tween(140, easing = FastOutLinearInEasing))
        } else {
            slideOutHorizontally(tween(250, easing = EmphasizedAccelerate)) { (it * 0.18f).roundToInt() } +
                fadeOut(tween(130, easing = FastOutLinearInEasing))
        }
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            targetContentZIndex = if (isForward) 1f else 0f,
            sizeTransform = SizeTransform(clip = false)
        )
    }
}
