package com.spacecuriosity.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.data.Astronaut
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import java.time.ZoneId

/** Everyone in orbit now, grouped by station. */
@Composable
internal fun CrewScreen(onBack: () -> Unit, openPage: (SitePage) -> Unit, openStation: (String) -> Unit) {
    var crew by remember { mutableStateOf(CrewRepository.peek()) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (crew == null) CrewRepository.saved()?.let { crew = it }
        CrewRepository.latest().onSuccess { crew = it }
        finished = true
    }
    CrewContent(crew, loading = !finished, onBack, openPage, openStation)
}

@Composable
internal fun CrewContent(
    crew: CrewSummary?,
    loading: Boolean,
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    openStation: (String) -> Unit
) {
    val sitePage = SitePages.all.first { it.path == "/who-is-in-space/" }
    val people = crew?.people.orEmpty()
    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Who is in space", onBack) {
            RoundIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Open this page on SpaceCuriosity", square = true) { openPage(sitePage) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            if (crew != null) {
                item(key = "header") {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                        Text(
                            "${crew.count}", color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 64.sp,
                            lineHeight = 68.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (crew.count == 1) "person in orbit now" else "people in orbit now",
                            color = SpacePalette.Text, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold
                        )
                        crewSplit(crew)?.let { Text(it, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp) }
                    }
                }
            }
            when {
                people.isNotEmpty() -> {
                    crewGroup("International Space Station", people.filter { it.onIss }, "View station") { openStation("iss") }
                    crewGroup("Tiangong", people.filter { it.onTiangong }, "View station") { openStation("tiangong") }
                    crewGroup("Elsewhere in orbit", people.filterNot { it.onIss || it.onTiangong }, null, null)
                    item(key = "source") {
                        Text(
                            "Crew data: The Space Devs. Updated " +
                                formatAt(crew!!.fetchedAtMillis, ZoneId.systemDefault(), "MMM d, h:mm a") + ".",
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
                            color = SpacePalette.Muted, fontSize = 12.sp, lineHeight = 17.sp
                        )
                    }
                }
                loading -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SpacePalette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
                else -> item(key = "error") {
                    MessageCard("The crew list is unavailable right now", "Check your connection and open the page again.")
                }
            }
        }
    }
}

private fun LazyListScope.crewGroup(title: String, people: List<Astronaut>, action: String?, onAction: (() -> Unit)?) {
    if (people.isEmpty()) return
    item(key = "title-$title") { SectionTitle(title, action, onAction) }
    itemsIndexed(people, key = { _, person -> "person-${person.name}" }) { index, person ->
        CrewRow(person, groupShape(index, people.size), GroupItem)
    }
}
