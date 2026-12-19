package com.sciencekadard.rvmm.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

object RVMMMotion {
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    const val TabEnterMs = 200
    const val TabExitMs = 140

    fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f)

    fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.8f)

    fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy)

    fun <T> heroSpring(): FiniteAnimationSpec<T> =
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioLowBouncy)

    fun <T> accordionEnterSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)

    fun <T> accordionExitSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)

    fun accordionEnter(expressive: Boolean = true): EnterTransition =
        if (expressive) expandVertically(accordionEnterSpec()) + fadeIn(defaultEffectsSpec())
        else fadeIn(calmFadeSpec())

    fun accordionExit(expressive: Boolean = true): ExitTransition =
        if (expressive) shrinkVertically(accordionExitSpec()) + fadeOut(defaultEffectsSpec())
        else fadeOut(calmFadeSpec())

    fun <T> tabEnterSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = TabEnterMs, easing = EmphasizedDecelerate)

    fun <T> tabExitSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = TabExitMs, easing = EmphasizedAccelerate)

    fun <T> calmFadeSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = 180, easing = Emphasized)
}

val LocalExpressiveMotionEnabled = compositionLocalOf { true }

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(isSystemReduceMotion(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = isSystemReduceMotion(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return enabled
}

private fun isSystemReduceMotion(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
