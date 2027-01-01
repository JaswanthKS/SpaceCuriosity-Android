package com.spacecuriosity.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * The current time, ticking on each second while the app is on screen. Pass the state itself down and read it
 * only where a countdown is drawn: a screen that reads it at the top redraws everything on it every second.
 */
@Composable
internal fun rememberClock(): LongState {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(1_000L - System.currentTimeMillis() % 1_000L)
            }
        }
    }
    return now
}

/** The start of the current minute, for lists that change only when a launch passes. */
@Composable
internal fun minuteOf(now: LongState): Long {
    val minute by remember(now) { derivedStateOf { now.longValue / 60_000L * 60_000L } }
    return minute
}
