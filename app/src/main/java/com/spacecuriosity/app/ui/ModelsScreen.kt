package com.spacecuriosity.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.SpaceModels

/** A picture of the model behind each 3D page. */
internal fun modelPicture(key: String): Int = when (key) {
    "webb" -> R.drawable.model_webb
    "hubble" -> R.drawable.model_hubble
    "voyager" -> R.drawable.model_voyager
    "tiangong" -> R.drawable.model_tiangong
    else -> R.drawable.model_iss
}

/** Everything that can be explored in 3D. */
@Composable
internal fun ModelsScreen(onBack: () -> Unit, open: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Explore in 3D", onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val webb = SpaceModels.all.first()
            ModelCard(webb.key, "James Webb", webb.summary, 250.dp, titleSize = 21.sp) { open(webb.key) }
            val rest = SpaceModels.all.drop(1).map { Triple(it.key, it.name, it.summary) } +
                Triple("iss", "ISS", "Every docked ship") + Triple("tiangong", "Tiangong", "Every docked ship")
            rest.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (key, name, detail) ->
                        ModelCard(key, name, detail, 176.dp, Modifier.weight(1f)) { open(key) }
                    }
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
    onClick: () -> Unit
) {
    Box(modifier.clip(shape).background(SpacePalette.Surface).border(1.dp, SpacePalette.High, shape).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth()) {
            Image(
                painterResource(modelPicture(key)), contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(height - 70.dp).padding(start = 14.dp, end = 14.dp, top = 14.dp)
            )
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
                Text(title, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = titleSize, lineHeight = titleSize * 1.25f, fontWeight = FontWeight.Bold)
                Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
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
        Column(Modifier.weight(1f)) {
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
