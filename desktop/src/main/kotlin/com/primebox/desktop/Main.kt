package com.primebox.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.net.URI

object Brand {
    val Background = Color(0xFF07070A)
    val Surface = Color(0xFF101018)
    val Glass = Color(0x14FFFFFF)
    val Accent = Color(0xFFE040FB)
    val AccentSoft = Color(0xFFFF6EE7)
    val TextPrimary = Color(0xF2FFFFFF)
    val TextMuted = Color(0x8AFFFFFF)
}

enum class Tab { Home, Search, Library, Settings }

fun main() = application {
    val state = rememberWindowState(width = 1280.dp, height = 820.dp)
    Window(onCloseRequest = ::exitApplication, title = "PrimeBox Pro $DESKTOP_VERSION", state = state) {
        MaterialTheme(colorScheme = darkColorScheme(background = Brand.Background, surface = Brand.Surface)) {
            Surface(color = Brand.Background, modifier = Modifier.fillMaxSize()) { Shell() }
        }
    }
}

@Composable
private fun Shell() {
    var tab by remember { mutableStateOf(Tab.Home) }
    var selected by remember { mutableStateOf<Title?>(null) }
    var playing by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var update by remember { mutableStateOf<UpdateOffer?>(null) }
    var updateDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        update = runCatching { DesktopUpdater.check() }.getOrNull()
    }
    val scope = rememberCoroutineScope()

    Row(Modifier.fillMaxSize()) {
        // side rail
        Column(
            Modifier.width(90.dp).fillMaxHeight().background(Brand.Surface).padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Brand.Accent, Brand.AccentSoft)))
            )
            Spacer(Modifier.height(26.dp))
            Tab.entries.forEach { t ->
                Text(
                    t.name,
                    color = if (tab == t) Brand.TextPrimary else Brand.TextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (tab == t) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { tab = t; selected = null }
                        .padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Column(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Brand.Background, Color(0xFF0B0B12)))
            ).padding(28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PrimeBox", color = Brand.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(Brand.Accent, Brand.AccentSoft)))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) { Text("PRO", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(16.dp))

            val offer = update
            if (offer != null && !updateDismissed) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Brand.Glass).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Update ${offer.version} is available", color = Brand.TextPrimary, fontSize = 13.sp)
                        if (offer.notes.isNotBlank()) {
                            Text(offer.notes, color = Brand.TextMuted, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Button(onClick = {
                        runCatching { Desktop.getDesktop().browse(URI(offer.url)) }
                    }) { Text("Download") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { updateDismissed = true }) { Text("Later") }
                }
                Spacer(Modifier.height(16.dp))
            }

            when {
                playing != null -> PlayerPane(
                    source = playing!!.first,
                    isFile = playing!!.second,
                    onClose = { playing = null }
                )
                selected != null -> DetailsPane(selected!!) { selected = null }
                tab == Tab.Home -> HomePane(scope) { selected = it }
                tab == Tab.Search -> SearchPane(scope) { selected = it }
                tab == Tab.Library -> LibraryPane(scope) { file -> playing = file to true }
                else -> MessagePane("Settings", "PrimeBox Pro desktop 1.0.0")
            }
        }
    }
}

@Composable
private fun MessagePane(title: String, body: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.Glass).padding(24.dp)) {
        Text(title, color = Brand.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(body, color = Brand.TextMuted, fontSize = 13.sp)
    }
}

@Composable
private fun HomePane(scope: kotlinx.coroutines.CoroutineScope, onOpen: (Title) -> Unit) {
    var rows by remember { mutableStateOf<List<Row>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        val r = Catalog.home()
        rows = r
        error = if (r.isEmpty()) "The catalogue could not be loaded. Check your connection." else null
        loading = false
    }

    if (loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Brand.Accent)
            Spacer(Modifier.width(12.dp))
            Text("Loading the catalogue...", color = Brand.TextMuted, fontSize = 13.sp)
        }
        return
    }
    error?.let { MessagePane("Nothing to show", it); return }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        items(rows) { row ->
            Column {
                Text(row.title, color = Brand.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(row.items) { t -> PosterCard(t, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun SearchPane(scope: kotlinx.coroutines.CoroutineScope, onOpen: (Title) -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Title>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }

    fun run() {
        if (query.isBlank()) return
        loading = true; searched = true
        scope.launch {
            results = Catalog.search(query)
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search movies and series") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { run() }),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { run() }) { Text("Search") }
        Spacer(Modifier.height(18.dp))
        when {
            loading -> Text("Searching...", color = Brand.TextMuted, fontSize = 13.sp)
            searched && results.isEmpty() -> Text("No results.", color = Brand.TextMuted, fontSize = 13.sp)
            else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(results) { t -> PosterCard(t, onOpen) }
            }
        }
    }
}

@Composable
private fun PosterCard(t: Title, onOpen: (Title) -> Unit) {
    Column(
        Modifier.width(132.dp).clip(RoundedCornerShape(14.dp)).background(Brand.Glass)
            .clickable { onOpen(t) }.padding(10.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF241432), Color(0xFF120A1C))))
        )
        Spacer(Modifier.height(8.dp))
        Text(t.name, color = Brand.TextPrimary, fontSize = 12.sp, maxLines = 2)
        t.year?.let { Text(it, color = Brand.TextMuted, fontSize = 10.sp) }
    }
}

@Composable
private fun DetailsPane(t: Title, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.Glass).padding(24.dp)) {
        Text(t.name, color = Brand.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(listOfNotNull(t.year, t.language).joinToString(" · "), color = Brand.TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        t.overview?.let { Text(it, color = Brand.TextMuted, fontSize = 13.sp) }
        Spacer(Modifier.height(20.dp))
        var link by remember { mutableStateOf("") }
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            label = { Text("Play a video link (MP4)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row {
            Button(onClick = {
                // No in-app player on desktop yet: hand the title to the system browser.
                runCatching {
                    Desktop.getDesktop().browse(URI("https://www.themoviedb.org/search?query=${t.name.replace(" ", "+")}"))
                }
            }) { Text("Open in browser") }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
    }
}

@Composable
private fun LibraryPane(
    scope: kotlinx.coroutines.CoroutineScope,
    onPlayFile: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    val items = remember { mutableStateListOf<DesktopDownload>() }

    Column(Modifier.fillMaxSize()) {
        Text("Downloads", color = Brand.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text(
            "Paste a direct video link (MP4 or HLS) to download it. Files go to your Downloads/PrimeBox Pro folder.",
            color = Brand.TextMuted, fontSize = 12.sp
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url, onValueChange = { url = it },
            label = { Text("Video link") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = url.isNotBlank(),
            onClick = {
                val item = DesktopDownloads.newDownload(title.ifBlank { "video_${System.currentTimeMillis()}" }, url)
                items.add(item)
                val idx = items.lastIndex
                scope.launch {
                    items[idx] = items[idx].copy(state = DesktopDownload.State.RUNNING)
                    val finished = DesktopDownloads.run(items[idx]) { done, total ->
                        items[idx] = items[idx].copy(doneBytes = done, totalBytes = total, state = DesktopDownload.State.RUNNING)
                    }
                    items[idx] = finished
                }
                url = ""; title = ""
            }
        ) { Text("Download") }

        Spacer(Modifier.height(20.dp))
        if (items.isEmpty()) {
            Text("No downloads yet.", color = Brand.TextMuted, fontSize = 12.sp)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items.toList()) { d ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Glass).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(d.title, color = Brand.TextPrimary, fontSize = 13.sp, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when (d.state) {
                                DesktopDownload.State.DONE -> "Saved to ${d.file.absolutePath}"
                                DesktopDownload.State.FAILED -> d.error ?: "Failed"
                                DesktopDownload.State.RUNNING -> "${d.percent}%  (${d.doneBytes / 1048576} MB)"
                                else -> d.state.name.lowercase()
                            },
                            color = Brand.TextMuted, fontSize = 11.sp, maxLines = 1
                        )
                        if (d.state == DesktopDownload.State.RUNNING) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { d.percent / 100f },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = Brand.Accent
                            )
                        }
                    }
                    if (d.state == DesktopDownload.State.DONE) {
                        Spacer(Modifier.width(10.dp))
                        Button(onClick = { onPlayFile(d.file.absolutePath) }) { Text("Play") }
                    }
                }
            }
        }
    }
}
