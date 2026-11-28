package com.fuwanime.ui.source

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fuwanime.data.source.SourcePack

/**
 * Pemilih sumber di beranda (Anime / Hentai).
 *
 * [visible] diatur dari layar yang sedang tampil: turun = sembunyi, naik = muncul,
 * berhenti = tetap seperti sebelumnya, dan kembali ke item pertama = muncul lagi.
 */
class SourceSwitchState {
    var hentai by mutableStateOf(false)
    var visible by mutableStateOf(true)
}

@Composable
fun SourceSwitchBar(
    state: SourceSwitchState,
    packs: List<SourcePack>,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit = {},
) {
    val labels = listOf("Anime") + packs.map { it.name }
    val selected = if (state.hentai) 1 else 0
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            val active = i == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else androidx.compose.ui.graphics.Color.Transparent,
                    )
                    .clickable(enabled = !active) {
                        onChange(i == 1)
                        state.visible = true
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Animasi masuk/keluar untuk bar di atas bottom navigation. */
@Composable
fun SourceSwitchSlot(
    state: SourceSwitchState,
    packs: List<SourcePack>,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit = {},
) {
    // Panggil overload unscoped: di dalam Row, AnimatedVisibility milik RowScope bikin salah overload.
    androidx.compose.animation.AnimatedVisibility(
        visible = state.visible && packs.isNotEmpty(),
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        SourceSwitchBar(state, packs, onChange = onChange)
    }
}