/*
 * Liquid-glass bottom chrome: a folding tab bar with an integrated "now playing"
 * pill and a standalone search circle that morphs into a search field.
 *
 * Behaviour ported from cosmictaserdev-creator/Convx (FloatingTabBar +
 * AppFloatingNavBar + NavBarSearchInputBar) and re-skinned to its iOS-26 glass
 * tokens. The press/drag physics live in GlassMotion.kt and follow Convx's
 * `LiquidBottomTabs`: a floating selection puck whose own lens grows under the
 * finger (chromatic aberration included), a whole-pill swell, and horizontal
 * drag to throw the puck between tabs.
 *
 * Self-contained: only depends on the vendored Kyant0/backdrop engine in
 * com.fuwanime.ui.glass.backdrop.
 *
 * Fold = 0 expanded:
 *   [ now-playing pill ...................... ]
 *   [ Beranda  Jelajah  Manga  Jadwal  Koleksi ] ( cari )
 * Fold = 1 collapsed (scrolled down):
 *   [ Beranda ] [ ...... now-playing ...... ]
 * Search open:
 *   [ Beranda ] [ <  cari anime ........  x ]
 */
package com.fuwanime.ui.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.fuwanime.ui.glass.backdrop.Backdrop
import com.fuwanime.ui.glass.backdrop.drawBackdrop
import com.fuwanime.ui.glass.backdrop.effects.blur
import com.fuwanime.ui.glass.backdrop.effects.lens
import com.fuwanime.ui.glass.backdrop.effects.vibrancy
import com.fuwanime.ui.glass.backdrop.highlight.Highlight
import com.fuwanime.ui.glass.backdrop.shadow.InnerShadow
import com.fuwanime.ui.glass.backdrop.shadow.Shadow

private val Capsule = RoundedCornerShape(percent = 50)
private val RowHeight = 56.dp
private val ChromeGap = 8.dp

/** Space the chrome occupies: one row expanded (now-playing hidden), two rows with a player. */
private val SingleRowHeight = RowHeight

data class GlassTab(
    val label: String,
    val icon: ImageVector,
)

data class NowPlaying(
    val title: String,
    val subtitle: String,
    /** 0f..1f playback progress drawn along the bottom of the pill. */
    val progress: Float,
    val thumbnail: List<Color>,
)

/**
 * Glass tint over the page background. The demo hardcoded a white lift for a near-black page;
 * here it is derived from the scheme so light mode does not end up as white text on white glass.
 */
@Composable
private fun glassFill(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0x29FFFFFF) else Color(0x66FFFFFF)
}

@Composable
private fun glassStroke(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0x26FFFFFF) else Color(0x1F000000)
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Foreground that stays readable on the tinted glass in both themes. */
@Composable
private fun onGlass(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White else Color(0xFF0A1120)
}

/** A frosted pill that samples [backdrop] with Convx's white-lift + hairline rim. */
@Composable
private fun GlassPill(
    backdrop: Backdrop,
    shape: Shape,
    modifier: Modifier,
    containerColor: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(shape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(18f.dp.toPx())
                    lens(20f.dp.toPx(), 18f.dp.toPx())
                },
                onDrawSurface = { drawRect(containerColor) },
            )
            .border(1.dp, glassStroke(), shape),
        content = content,
    )
}

/** Padding between the chrome's glass rows and the window edge / system gesture bar. */
val GlassChromeInset = 8.dp

/** Height the chrome wants: two rows when a now-playing pill is present and expanded, else one. */
fun glassChromeHeight(hasNowPlaying: Boolean, collapsed: Boolean): Dp =
    if (hasNowPlaying && !collapsed) RowHeight * 2 + ChromeGap else SingleRowHeight

/** Total vertical space the chrome occupies on screen, including its own inset. */
fun glassChromeOuterHeight(hasNowPlaying: Boolean, collapsed: Boolean): Dp =
    glassChromeHeight(hasNowPlaying, collapsed) + GlassChromeInset * 2

@Composable
fun LiquidGlassChrome(
    backdrop: Backdrop,
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    collapsed: Boolean,
    onExpandRequest: () -> Unit,
    modifier: Modifier = Modifier,
    nowPlaying: NowPlaying? = null,
    onNowPlayingClick: () -> Unit = {},
    onNowPlayingToggle: () -> Unit = {},
    onNowPlayingClose: () -> Unit = {},
    /**
     * Real video surface for the mini player. When null the pill falls back to a gradient
     * placeholder, so the chrome can be previewed without an ExoPlayer behind it.
     */
    nowPlayingVideo: (@Composable (Modifier) -> Unit)? = null,
    searchPlaceholder: String = "Cari anime...",
    onSearchQuery: (String) -> Unit = {},
    onSubmitSearch: (String) -> Unit = {},
) {
    val fold by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "chromeFold",
    )

    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val search by animateFloatAsState(
        targetValue = if (searchActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "chromeSearch",
    )

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    // Opening search always brings the chrome back to its expanded row.
    LaunchedEffect(searchActive) {
        if (searchActive) {
            onExpandRequest()
            focusRequester.requestFocus()
        }
    }
    BackHandler(enabled = searchActive) {
        focusManager.clearFocus()
        keyboard?.hide()
        searchActive = false
    }

    val s = search.coerceIn(0f, 1f)
    val p = fold.coerceIn(0f, 1f)
    // Search collapses the row exactly like the fold does.
    val q = maxOf(p, s)
    val selected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    val scope = rememberCoroutineScope()
    val press = remember(scope, tabs.size) {
        GlassPress(
            scope = scope,
            initialValue = selected.toFloat(),
            range = 0f..(tabs.size - 1).coerceAtLeast(0).toFloat(),
        )
    }
    press.onSettled = { index -> onSelect(index.toInt().coerceIn(0, tabs.size - 1)) }
    press.onTap = { index -> onSelect(index.coerceIn(0, tabs.size - 1)) }
    // External selection (tap, or a change from elsewhere) drives the puck.
    LaunchedEffect(selected) {
        press.animateToValue(selected.toFloat())
    }

    val fill = glassFill()

    BoxWithConstraints(modifier.imePadding()) {
        val fullWidth = maxWidth
        val circle = RowHeight
        val navExpandedWidth = (fullWidth - circle - ChromeGap).coerceAtLeast(circle)

        val playerWidth = lerp(fullWidth, navExpandedWidth, q)
        val playerX = lerp(0.dp, circle + ChromeGap, q)
        val navWidth = lerp(navExpandedWidth, circle, q)
        val navY = lerp(RowHeight + ChromeGap, 0.dp, q)
        val totalHeight = lerp(RowHeight * 2 + ChromeGap, RowHeight, q)

        val circleX = fullWidth - circle
        val searchWidth = lerp(circle, navExpandedWidth, s)
        val searchX = lerp(circleX, circle + ChromeGap, s)

        // Tab slot width feeds the drag's pixels-per-tab mapping.
        val density = LocalDensity.current
        val tabCount = tabs.size.coerceAtLeast(1)
        val slotPx = with(density) { ((navExpandedWidth - 8.dp) / tabCount).toPx() }
        LaunchedEffect(slotPx) { press.pxPerTab = slotPx }
        LaunchedEffect(p, s) { press.enabled = p < 0.5f && s < 0.5f }

        Box(Modifier.fillMaxWidth().height(totalHeight)) {
            if (nowPlaying != null) {
                NowPlayingPill(
                    backdrop = backdrop,
                    nowPlaying = nowPlaying,
                    fill = fill,
                    onClick = onNowPlayingClick,
                    onToggle = onNowPlayingToggle,
                    onClose = onNowPlayingClose,
                    video = nowPlayingVideo,
                    modifier = Modifier
                        .offset(x = playerX, y = 0.dp)
                        .width(playerWidth)
                        .height(RowHeight)
                        .alpha((1f - s).coerceIn(0f, 1f)),
                )
            }

            NavPill(
                backdrop = backdrop,
                tabs = tabs,
                selectedIndex = selected,
                fold = q,
                expandedWidth = navExpandedWidth,
                press = press,
                onExpandRequest = onExpandRequest,
                fill = fill,
                modifier = Modifier
                    .offset(x = 0.dp, y = navY)
                    .width(navWidth)
                    .height(RowHeight),
            )

            // Standalone search circle (Convx keeps search out of the tab group).
            SearchCircle(
                backdrop = backdrop,
                fill = fill,
                onClick = { searchActive = true },
                modifier = Modifier
                    .offset(x = circleX, y = navY)
                    .size(circle)
                    .alpha(((1f - s) * (1f - p)).coerceIn(0f, 1f)),
            )

            // Search field grows out of the search circle into the row.
            if (s > 0.01f) {
                SearchField(
                    backdrop = backdrop,
                    query = query,
                    onQueryChange = {
                        query = it
                        onSearchQuery(it)
                    },
                    placeholder = searchPlaceholder,
                    focusRequester = focusRequester,
                    onSubmit = {
                        onSubmitSearch(query)
                        // Handing the query to the results screen also puts the chrome back
                        // into its normal pill: the field is a launcher, not a filter itself.
                        focusManager.clearFocus()
                        keyboard?.hide()
                        searchActive = false
                    },
                    onClose = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        searchActive = false
                    },
                    fill = fill,
                    modifier = Modifier
                        .offset(x = searchX, y = 0.dp)
                        .width(searchWidth)
                        .height(RowHeight)
                        .alpha(s),
                )
            }
        }
    }
}

@Composable
private fun NavPill(
    backdrop: Backdrop,
    tabs: List<GlassTab>,
    selectedIndex: Int,
    fold: Float,
    expandedWidth: Dp,
    press: GlassPress,
    onExpandRequest: () -> Unit,
    fill: Color,
    modifier: Modifier,
) {
    val tabsAlpha = (1f - fold * 1.6f).coerceIn(0f, 1f)
    val leftAlpha = ((fold - 0.42f) * 1.7f).coerceIn(0f, 1f)
    val noRipple = remember { MutableInteractionSource() }
    val tabCount = tabs.size.coerceAtLeast(1)
    val slot = (expandedWidth - 8.dp) / tabCount
    val fg = onGlass()

    // The puck is a SIBLING of the glass, not a child: GlassPill clips to the
    // capsule, and a clipped puck cannot swell past the bar edge. That spill is
    // exactly the "bar grows while you hold it" read in the reference.
    Box(
        modifier.graphicsLayer {
            // Whole-bar swell, Convx's layerBlock: +16dp of width at full press.
            val p = press.pressProgress
            val w = size.width.coerceAtLeast(1f)
            val grow = 1f + (16.dp.toPx() / w) * p
            scaleX = grow
            scaleY = 1f + (grow - 1f) * 0.5f
        },
    ) {
        GlassPill(backdrop, Capsule, Modifier.fillMaxSize(), fill) {
            Row(
                Modifier
                    .width(expandedWidth)
                    .fillMaxHeight()
                    .alpha(tabsAlpha)
                    .padding(horizontal = 4.dp)
                    .then(press.modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    ChromeTab(
                        tab = tab,
                        selected = index == selectedIndex,
                        tint = fg,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            // Collapsed / searching: only the selected tab, centred in the capsule.
            val leftTab = tabs.getOrNull(selectedIndex) ?: tabs.firstOrNull()
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(leftAlpha)
                    .clickable(
                        interactionSource = noRipple,
                        indication = null,
                        enabled = fold > 0.5f,
                        onClick = onExpandRequest,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (leftTab != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(leftTab.icon, leftTab.label, tint = fg, modifier = Modifier.size(24.dp))
                        Text(leftTab.label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Puck over the labels: its fill is ~10% white so the selected glyph
        // stays readable through it, as in Convx.
        Box(
            Modifier
                .fillMaxSize()
                .alpha(tabsAlpha)
                .padding(horizontal = 4.dp, vertical = 5.dp),
        ) {
            SelectionPuck(
                backdrop = backdrop,
                press = press,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(slot)
                    .graphicsLayer {
                        translationX = (slot * press.value).toPx()
                        scaleX = press.scaleX
                        scaleY = press.scaleY
                    },
            )
        }
    }
}

/**
 * The selection puck: its own glass layer so it can grow a *lens* under the
 * finger, exactly like Convx's LiquidBottomTabs indicator — refraction plus
 * chromatic aberration, both scaled by press progress, plus a soft shadow and
 * an inner shadow that only exist while pressed.
 */
@Composable
private fun SelectionPuck(
    backdrop: Backdrop,
    press: GlassPress,
    modifier: Modifier,
) {
    val fg = onGlass()
    Box(
        modifier
            .clip(Capsule)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule },
                effects = {
                    val progress = press.pressProgress
                    vibrancy()
                    // The lens itself only exists while pressed: at rest the puck
                    // is a plain tinted lozenge, on touch it turns into glass.
                    lens(
                        refractionHeight = 12f.dp.toPx() * progress,
                        refractionAmount = 16f.dp.toPx() * progress,
                        chromaticAberration = true,
                    )
                },
                highlight = {
                    Highlight.Default.copy(alpha = 0.35f + 0.65f * press.pressProgress)
                },
                shadow = {
                    Shadow(radius = 10.dp, alpha = 0.35f * press.pressProgress)
                },
                innerShadow = {
                    InnerShadow(radius = 6.dp, alpha = 0.5f * press.pressProgress)
                },
                onDrawSurface = {
                    // Tint fades as the lens takes over, so the pressed puck reads
                    // as glass rather than a grey pill on top of glass.
                    drawRect(fg.copy(alpha = 0.10f * (1f - press.pressProgress)))
                    drawRect(Color.Black.copy(alpha = 0.06f * press.pressProgress))
                },
            ),
    )
}

@Composable
private fun ChromeTab(
    tab: GlassTab,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) tint else tint.copy(alpha = 0.62f)
    Column(
        modifier = modifier.padding(vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, tab.label, tint = color, modifier = Modifier.size(22.dp))
        Text(
            text = tab.label,
            color = color,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchCircle(
    backdrop: Backdrop,
    fill: Color,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val fg = onGlass()
    GlassPill(backdrop, Capsule, modifier, fill) {
        Box(
            Modifier.fillMaxSize().clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Search, "Cari", tint = fg, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun SearchField(
    backdrop: Backdrop,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    fill: Color,
    modifier: Modifier,
) {
    val fg = onGlass()
    GlassPill(backdrop, Capsule, modifier, fill) {
        Row(
            Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(Capsule)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Tutup pencarian", tint = fg)
            }
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(placeholder, color = fg.copy(alpha = 0.55f), fontSize = 16.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = 16.sp),
                    cursorBrush = SolidColor(fg),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(Capsule)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "Bersihkan", tint = fg.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
private fun NowPlayingPill(
    backdrop: Backdrop,
    nowPlaying: NowPlaying,
    fill: Color,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    video: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier,
) {
    val fg = onGlass()
    val accent = MaterialTheme.colorScheme.primary
    GlassPill(backdrop, Capsule, modifier, fill) {
        Row(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(nowPlaying.thumbnail)),
            ) {
                // The live PlayerView sits on top of the gradient, which then only shows
                // through while the surface is still black on the first frame.
                video?.invoke(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)))
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    nowPlaying.title,
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    nowPlaying.subtitle,
                    color = fg.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.size(36.dp).clip(Capsule).clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                PlayPauseGlyph(tint = fg, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(36.dp).clip(Capsule).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, "Tutup pemutar", tint = fg.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
            }
        }

        if (nowPlaying.progress > 0f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(3.dp)
                    .background(fg.copy(alpha = 0.16f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(nowPlaying.progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accent),
                )
            }
        }
    }
}

/** Two triangles + a bar, drawn locally (material-icons-core has no SkipNext). */
@Composable
private fun PlayPauseGlyph(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.16f, 0f)
            lineTo(w * 0.84f, h * 0.5f)
            lineTo(w * 0.16f, h)
            close()
        }
        drawPath(path, color = tint)
    }
}
