/*
 * Fold state for the glass chrome.
 *
 * The demo read a single LazyListState, but this app has a different scroll
 * container per tab (Beranda, Jelajah, Manga, Jadwal, Koleksi) and several of
 * them are pagers inside lists. Touching each one would mean threading a
 * LazyListState through a dozen screens and would still miss nested scrollers.
 *
 * Instead the chrome listens to nested-scroll deltas on the content container:
 * scrolling down folds the bar away, scrolling back up brings it out, and the
 * bar always re-expands near the top. Works for every screen, including nested
 * horizontal pagers, because those consume horizontal drags before this sees them.
 */
package com.fuwanime.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/** Pixels of downward scroll before the bar folds away. */
private const val FoldThresholdPx = 120f

/** Pixels of upward scroll before a folded bar comes back. */
private const val UnfoldThresholdPx = 40f

@Stable
class GlassFoldState internal constructor() {

    var collapsed by mutableStateOf(false)
        private set

    private var accumulated = 0f

    internal fun onScroll(delta: Float) {
        if (delta == 0f) return
        // Reset the counter when the direction flips, so a long slow drag in one
        // direction still crosses the threshold instead of cancelling itself out.
        if (delta > 0f && accumulated < 0f) accumulated = 0f
        if (delta < 0f && accumulated > 0f) accumulated = 0f
        accumulated += delta
        if (!collapsed && accumulated > FoldThresholdPx) {
            collapsed = true
            accumulated = 0f
        } else if (collapsed && accumulated < -UnfoldThresholdPx) {
            collapsed = false
            accumulated = 0f
        }
    }

    /** Explicit expand, e.g. tapping the collapsed pill or opening search. */
    fun expand() {
        collapsed = false
        accumulated = 0f
    }
}

@Composable
fun rememberGlassFoldState(): GlassFoldState = remember { GlassFoldState() }

/**
 * Feeds vertical scroll deltas into [state]. Never consumes anything, so the
 * list underneath scrolls exactly as before.
 *
 * Only the post-scroll `consumed` delta is counted: the pre-scroll `available`
 * value is the same travel offered to the list, so counting both would fold the
 * bar at half the intended distance.
 */
fun Modifier.glassFold(state: GlassFoldState): Modifier = nestedScroll(
    object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // Only user drags fold the bar; fling deltas would fold it mid-air.
            if (source == NestedScrollSource.UserInput && consumed.y != 0f) state.onScroll(consumed.y)
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero
    },
)
