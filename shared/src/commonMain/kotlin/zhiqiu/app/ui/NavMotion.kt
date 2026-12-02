package zhiqiu.app.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private object M3Motion {
    const val PageDurationMillis = 300
    val EnterEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val ExitEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

@Composable
fun rememberRouteSlideDistance(): Int {
    val density = LocalDensity.current
    return remember(density) { with(density) { 30.dp.toPx().toInt() } }
}

/** M3 Shared axis X：入场只做不透明位移，出场淡出 + 位移，前进/回退方向相反。 */
fun routeTransition(forward: Boolean, distancePx: Int): ContentTransform {
    val enter = slideInHorizontally(
        animationSpec = tween(M3Motion.PageDurationMillis, easing = M3Motion.EnterEasing),
    ) { if (forward) distancePx else -distancePx }
    val exit = fadeOut(animationSpec = tween(M3Motion.PageDurationMillis, easing = M3Motion.ExitEasing)) +
        slideOutHorizontally(
            animationSpec = tween(M3Motion.PageDurationMillis, easing = M3Motion.ExitEasing),
        ) { if (forward) -distancePx else distancePx }
    return enter togetherWith exit
}
