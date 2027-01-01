package com.spacecuriosity.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.ModelGroup
import com.spacecuriosity.app.data.SpaceModels

/** A picture of the model behind each 3D page. */
internal fun modelPicture(key: String): Int = when (key) {
    "webb" -> R.drawable.model_webb
    "hubble" -> R.drawable.model_hubble
    "voyager" -> R.drawable.model_voyager
    "tiangong" -> R.drawable.model_tiangong
    "roman" -> R.drawable.model_roman
    "chandra" -> R.drawable.model_chandra
    "xmm-newton" -> R.drawable.model_xmm_newton
    "gaia" -> R.drawable.model_gaia
    "tess" -> R.drawable.model_tess
    "perseverance" -> R.drawable.model_perseverance
    "curiosity" -> R.drawable.model_curiosity
    "ingenuity" -> R.drawable.model_ingenuity
    "mro" -> R.drawable.model_mro
    "maven" -> R.drawable.model_maven
    "mars-odyssey" -> R.drawable.model_mars_odyssey
    "mars-express" -> R.drawable.model_mars_express
    "trace-gas-orbiter" -> R.drawable.model_trace_gas_orbiter
    "hope" -> R.drawable.model_hope
    "escapade" -> R.drawable.model_escapade
    "mmx" -> R.drawable.model_mmx
    "orion" -> R.drawable.model_orion
    "lro" -> R.drawable.model_lro
    "chandrayaan-3" -> R.drawable.model_chandrayaan_3
    "chandrayaan-2" -> R.drawable.model_chandrayaan_2
    "danuri" -> R.drawable.model_danuri
    "capstone" -> R.drawable.model_capstone
    "juno" -> R.drawable.model_juno
    "europa-clipper" -> R.drawable.model_europa_clipper
    "cassini" -> R.drawable.model_cassini
    "bepicolombo" -> R.drawable.model_bepicolombo
    "parker" -> R.drawable.model_parker
    "soho" -> R.drawable.model_soho
    "stereo" -> R.drawable.model_stereo
    "ace" -> R.drawable.model_ace
    "wind" -> R.drawable.model_wind
    "dscovr" -> R.drawable.model_dscovr
    "imap" -> R.drawable.model_imap
    "swfo-l1" -> R.drawable.model_swfo_l1
    "carruthers" -> R.drawable.model_carruthers
    "mms" -> R.drawable.model_mms
    "themis" -> R.drawable.model_themis
    "biosentinel" -> R.drawable.model_biosentinel
    "psyche" -> R.drawable.model_psyche
    "lucy" -> R.drawable.model_lucy
    "osiris-apex" -> R.drawable.model_osiris_apex
    "hayabusa2" -> R.drawable.model_hayabusa2
    "new-horizons" -> R.drawable.model_new_horizons
    else -> shipPicture(key) ?: R.drawable.model_iss
}

/** One card in the 3D list. */
internal data class ModelEntry(val key: String, val name: String, val detail: String, val group: ModelGroup, val rover: Boolean = false)

/** The chosen filter and how far the lists are scrolled, kept while a model is open so Back returns to the same place. */
internal class ModelListState(val list: LazyListState = LazyListState(), var grid: LazyGridState = LazyGridState()) {
    var filter by mutableStateOf(ModelList.ALL)
        private set

    fun choose(name: String) {
        filter = name
        grid = LazyGridState()
    }
}

internal object ModelList {
    val all: List<ModelEntry> = listOf(
        ModelEntry("iss", "ISS", "Every docked ship", ModelGroup.STATIONS),
        ModelEntry("tiangong", "Tiangong", "Every docked ship", ModelGroup.STATIONS)
    ) + SpaceModels.all.map { ModelEntry(it.key, it.listName, it.summary, it.group, it.kind == "Rover") }

    const val ALL = "All"
    const val ROVERS = "Rovers"

    /** The filter chips: everything, then each kind and each place. */
    val filters: List<String> = listOf(ALL, ModelGroup.TELESCOPES.label, ROVERS) + (ModelGroup.entries - ModelGroup.TELESCOPES).map { it.label }

    fun of(filter: String): List<ModelEntry> = when (filter) {
        ALL -> all
        ROVERS -> all.filter { it.rover }
        else -> all.filter { it.group.label == filter }
    }
}

/**
 * Everything that can be explored in 3D. "All" has one row for each group, which slides sideways, so sixty models
 * stay easy to look through; a filter, or "See all", shows one group as a grid.
 */
@Composable
internal fun ModelsScreen(onBack: () -> Unit, open: (String) -> Unit, state: ModelListState = remember { ModelListState() }) {
    val filter = state.filter
    val back: () -> Unit = { if (filter == ModelList.ALL) onBack() else state.choose(ModelList.ALL) }
    BackHandler(enabled = filter != ModelList.ALL, onBack = back)
    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Explore in 3D", back)
        PillRow(ModelList.filters.map { it to it }, filter, state::choose)
        if (filter == ModelList.ALL) {
            LazyColumn(Modifier.fillMaxSize(), state.list, contentPadding = PaddingValues(bottom = 28.dp)) {
                ModelGroup.entries.forEach { group ->
                    val entries = ModelList.of(group.label)
                    item(key = group.name, contentType = "group") {
                        Column {
                            if (entries.size > 2) SectionTitle(group.label, "See all ${entries.size}") { state.choose(group.label) }
                            else SectionTitle(group.label)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(entries, key = { it.key }, contentType = { "model" }) { entry ->
                                    ModelCard(entry.key, entry.name, entry.detail, 176.dp, Modifier.width(178.dp), oneLine = true) { open(entry.key) }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), state.grid,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ModelList.of(filter), key = { it.key }, contentType = { "model" }) { entry ->
                    ModelCard(entry.key, entry.name, entry.detail, 176.dp, oneLine = true) { open(entry.key) }
                }
            }
        }
    }
}

/** A model's picture above its name. The text never sits on the picture. */
@Composable
internal fun ModelCard(
    key: String,
    title: String,
    detail: String,
    height: Dp,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 16.sp,
    shape: Shape = RoundedCornerShape(28.dp),
    badge: Boolean = false,
    /** Keeps the cards of a row the same height. */
    oneLine: Boolean = false,
    onClick: () -> Unit
) {
    Box(modifier.clip(shape).background(SpacePalette.Surface).border(1.dp, SpacePalette.High, shape).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth()) {
            // Read off the main thread, at the size it is shown, so sliding past many models stays smooth.
            AsyncImage(
                modelPicture(key), contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(height - 70.dp).padding(start = 14.dp, end = 14.dp, top = 14.dp)
            )
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
                Text(title, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = titleSize, lineHeight = titleSize * 1.25f, fontWeight = FontWeight.Bold, maxLines = if (oneLine) 1 else 2, overflow = TextOverflow.Ellipsis)
                Text(
                    detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                    maxLines = if (oneLine) 1 else 3, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (badge) Badge3d(Modifier.align(Alignment.TopEnd).padding(12.dp))
    }
}

/** A wide, low card with the picture beside the name. */
@Composable
internal fun ModelRowCard(
    key: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    onClick: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).border(1.dp, SpacePalette.High, shape)
            .clickable(onClick = onClick).padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1.35f)) {
            Text(title, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Image(painterResource(modelPicture(key)), contentDescription = null, modifier = Modifier.weight(1f).height(92.dp))
    }
}

@Composable
private fun Badge3d(modifier: Modifier = Modifier) {
    Text(
        "3D",
        modifier.clip(RoundedCornerShape(14.dp)).background(SpacePalette.Accent).padding(horizontal = 12.dp, vertical = 5.dp),
        color = SpacePalette.OnAccent, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold
    )
}

/** A row of pills with one chosen, sliding to keep it in view. [options] are keys and labels. */
@Composable
internal fun PillRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val at = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (at - 1).coerceAtLeast(0))
    LaunchedEffect(at) { state.animateScrollToItem((at - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        items(options, key = { it.first }) { (key, name) ->
            val on = key == selected
            val shape = RoundedCornerShape(if (on) 22.dp else 10.dp)
            Box(
                Modifier.height(44.dp).clip(shape).background(if (on) SpacePalette.Accent else SpacePalette.High)
                    .selectable(selected = on, role = Role.Tab) { onSelect(key) }.padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name, color = if (on) SpacePalette.OnAccent else SpacePalette.Secondary,
                    fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1
                )
            }
        }
    }
}
