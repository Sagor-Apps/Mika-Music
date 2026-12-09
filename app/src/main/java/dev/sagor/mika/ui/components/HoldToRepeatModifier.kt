package dev.sagor.mika.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Reusable gesture modifier supporting both single tap and press-and-hold repeating actions.
 * Guarantees that releasing or cancelling after a long press invokes [onHoldEnd] cleanly
 * and never triggers [onTap].
 */
@Composable
fun Modifier.holdToRepeat(
    enabled: Boolean = true,
    boundedRipple: Boolean = false,
    longPressTimeoutMs: Long? = null,
    repeatIntervalMs: Long = 160L,
    onTap: () -> Unit,
    onHoldStart: () -> Unit = {},
    onRepeat: (tickIndex: Int) -> Unit = {},
    onHoldEnd: () -> Unit = {}
): Modifier = composed {
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnHoldStart by rememberUpdatedState(onHoldStart)
    val latestOnRepeat by rememberUpdatedState(onRepeat)
    val latestOnHoldEnd by rememberUpdatedState(onHoldEnd)
    val interactionSource = remember { MutableInteractionSource() }
    val repeatScope = rememberCoroutineScope()

    this
        .indication(interactionSource, ripple(bounded = boundedRipple))
        .semantics {
            if (enabled) {
                onClick(action = {
                    latestOnTap()
                    true
                })
            }
        }
        .pointerInput(enabled, longPressTimeoutMs, repeatIntervalMs) {
            if (!enabled) return@pointerInput
            val holdThreshold = longPressTimeoutMs ?: viewConfiguration.longPressTimeoutMillis
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                repeatScope.launch { interactionSource.emit(press) }
                var holdStarted = false
                var holdEnded = false
                var repeatJob: Job? = null
                try {
                    var resolvedBeforeTimeout = false
                    val upOrCancel = withTimeoutOrNull(holdThreshold) {
                        waitForUpOrCancellation().also { resolvedBeforeTimeout = true }
                    }
                    if (resolvedBeforeTimeout) {
                        if (upOrCancel != null && !upOrCancel.isConsumed && !upOrCancel.pressed) {
                            upOrCancel.consume()
                            latestOnTap()
                            repeatScope.launch { interactionSource.emit(PressInteraction.Release(press)) }
                        } else {
                            repeatScope.launch { interactionSource.emit(PressInteraction.Cancel(press)) }
                        }
                    } else {
                        holdStarted = true
                        latestOnHoldStart()
                        repeatJob = repeatScope.launch {
                            var tick = 0
                            while (isActive) {
                                latestOnRepeat(tick)
                                tick++
                                delay(repeatIntervalMs)
                            }
                        }
                        val finalEvent = waitForUpOrCancellation()
                        repeatJob.cancel()
                        holdEnded = true
                        latestOnHoldEnd()
                        if (finalEvent != null) {
                            finalEvent.consume()
                            repeatScope.launch { interactionSource.emit(PressInteraction.Release(press)) }
                        } else {
                            repeatScope.launch { interactionSource.emit(PressInteraction.Cancel(press)) }
                        }
                    }
                } finally {
                    repeatJob?.cancel()
                    if (holdStarted && !holdEnded) {
                        latestOnHoldEnd()
                    }
                }
            }
        }
}
