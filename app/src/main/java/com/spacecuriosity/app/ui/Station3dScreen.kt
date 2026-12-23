package com.spacecuriosity.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.SpaceModel
import com.spacecuriosity.app.data.SpaceModels
import com.spacecuriosity.app.data.StationModules
import com.spacecuriosity.app.data.StationRepository
import com.spacecuriosity.app.data.StationStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.time.ZoneId

/** What the 3D viewer in `assets/station3d` is given, and which of the app's own files it may read. */
internal object Station3d {
    /** Google keeps this host for files inside an app, so it never leads to a real site. */
    private const val ORIGIN = "https://appassets.androidplatform.net/"
    private const val FOLDER = "station3d/"
    const val PAGE_URL = ORIGIN + FOLDER + "index.html"

    private const val ISS_CREDIT = "ISS model: NASA, modified by Space Curiosity. Spacecraft: Space Curiosity, CC BY 4.0."
    private const val TIANGONG_CREDIT =
        "Based on “tianGong” by w29572227, CC BY 4.0, modified by Tiangong Explorer and Space Curiosity."

    /** The asset a request asks for, or null for anything outside the viewer's folder. */
    fun assetPath(url: String): String? = url.substringBefore('?').substringBefore('#')
        .takeIf { it.startsWith(ORIGIN + FOLDER) && ".." !in it && '%' !in it }?.removePrefix(ORIGIN)

    fun mimeType(path: String): String = when (path.substringAfterLast('.')) {
        "html" -> "text/html"
        "js" -> "text/javascript"
        "glb" -> "model/gltf-binary"
        else -> "application/octet-stream"
    }

    /** The station, then each docked ship, then Tiangong's three modules. [select] is the port to open on. */
    fun sceneJson(focus: String, status: StationStatus?, crewCount: Int?, select: String?, nowMillis: Long, zone: ZoneId): JSONObject {
        val items = JSONArray()
        val name = if (focus == "iss") "International Space Station" else "Tiangong"
        items.put(
            item("station", name, name, "Station", listOfNotNull(
                stationLine(focus, status, crewCount).ifEmpty { null },
                when {
                    status == null -> "Docking data is unavailable right now"
                    status.isLate(nowMillis) -> "The docked list may be out of date"
                    else -> null
                }
            ))
        )
        status?.occupied.orEmpty().forEach { port ->
            val ship = port.vehicle ?: return@forEach
            items.put(
                item(port.name, ship.name, ship.name.substringBefore(" · "), ship.kind, listOfNotNull(
                    listOfNotNull(ship.kind, ship.operator, port.name).joinToString(" · "),
                    dockedText(ship, nowMillis, zone)
                )).put("port", port.name).put("model", ship.model ?: JSONObject.NULL)
            )
        }
        if (focus == "tiangong") {
            StationModules.of(focus).forEach {
                items.put(item(it.name, it.name, it.name, "Station", listOf(it.role)).put("module", it.name))
            }
        }
        return JSONObject().put("station", focus).put("select", select ?: JSONObject.NULL)
            .put("credit", if (focus == "iss") ISS_CREDIT else TIANGONG_CREDIT).put("items", items)
    }

    /** What the viewer shows for a telescope or probe: itself, then each part. */
    fun modelJson(model: SpaceModel): JSONObject {
        val items = JSONArray().put(item("station", model.title, model.name, model.kind, model.lines))
        model.parts.forEach { items.put(item(it.name, it.name, it.name, model.kind, listOf(it.fact)).put("module", it.name)) }
        return JSONObject().put("station", model.key).put("select", JSONObject.NULL).put("credit", model.credit).put("items", items)
    }

    /** What the viewer can show, in the order of the switch above it. */
    val CHOICES = listOf("iss" to "ISS", "tiangong" to "Tiangong") + SpaceModels.all.map { it.key to it.name }

    private fun item(id: String, title: String, tag: String, kind: String, lines: List<String>) = JSONObject()
        .put("id", id).put("title", title).put("tag", tag).put("kind", kind).put("lines", JSONArray(lines))
}

/** A station in 3D with the ships docked now, each at its real port, or a telescope or probe and its parts. Works offline. */
@Composable
internal fun Station3dScreen(station: String, port: String?, onBack: () -> Unit) {
    var focus by rememberSaveable { mutableStateOf(station.takeIf { key -> Station3d.CHOICES.any { it.first == key } } ?: "iss") }
    var stations by remember { mutableStateOf(StationRepository.peek()) }
    var failed by remember { mutableStateOf(false) }
    var crew by remember { mutableStateOf(CrewRepository.peek()) }
    val model = SpaceModels.of(focus)
    // Only the stations need live data.
    LaunchedEffect(model == null) {
        if (model != null) return@LaunchedEffect
        if (stations == null) StationRepository.saved()?.let { stations = it }
        StationRepository.latest().onSuccess { stations = it }.onFailure { failed = true }
    }
    LaunchedEffect(model == null) {
        if (model == null && crew == null) CrewRepository.saved()?.let { crew = it }
    }
    val status = stations?.get(focus)
    val scene = remember(focus, stations, failed, crew) {
        if (model != null) Station3d.modelJson(model).toString()
        else if (stations == null && !failed) null
        else Station3d.sceneJson(
            focus, status, stationCrewCount(focus, status, crew), port, System.currentTimeMillis(), ZoneId.systemDefault()
        ).toString()
    }
    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Explore in 3D", onBack)
        ModelSwitch(focus) { focus = it }
        StationViewer(scene, Modifier.weight(1f).fillMaxWidth())
    }
}

@Composable
private fun ModelSwitch(selected: String, onSelect: (String) -> Unit) {
    val first = Station3d.CHOICES.indexOfFirst { it.first == selected }
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (first - 1).coerceAtLeast(0)),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        items(Station3d.CHOICES, key = { it.first }) { (key, name) ->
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

@Composable
private fun StationViewer(scene: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var stopped by remember { mutableStateOf(false) }
    val webView = remember { viewerWebView(context, onReady = { ready = true }, onStopped = { stopped = true }) }
    LaunchedEffect(scene, ready, stopped) {
        if (scene != null && ready && !stopped) {
            webView.evaluateJavascript("window.stationData=$scene;window.showStation&&window.showStation(window.stationData);", null)
        }
    }
    DisposableEffect(webView) {
        onDispose {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }
    Box(modifier) {
        if (stopped) MessageCard("The 3D view stopped", "The phone may be low on memory. Go back and open it again.")
        else AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
    }
}

/** A web view that can read only the viewer's files inside the app. Every other request is refused. */
@SuppressLint("SetJavaScriptEnabled")
private fun viewerWebView(context: Context, onReady: () -> Unit, onStopped: () -> Unit) = WebView(context).apply {
    // Without this a web view in Compose counts as wrap-content, and the page gets a height of zero.
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    setBackgroundColor(android.graphics.Color.BLACK)
    settings.javaScriptEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    val assets = context.applicationContext.assets
    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse {
            val path = request?.url?.toString()?.let(Station3d::assetPath)
            val file = path?.let { try { assets.open(it) } catch (_: IOException) { null } }
                ?: return WebResourceResponse("text/plain", "utf-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            return WebResourceResponse(Station3d.mimeType(path), if (path.endsWith(".glb")) null else "utf-8", file)
        }

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true

        override fun onPageFinished(view: WebView?, url: String?) = onReady()

        /** Without this, a phone short of memory would close the whole app and not only the 3D view. */
        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            onStopped()
            return true
        }
    }
    loadUrl(Station3d.PAGE_URL)
}
