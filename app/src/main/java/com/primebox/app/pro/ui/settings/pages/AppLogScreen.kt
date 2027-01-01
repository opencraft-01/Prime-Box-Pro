package com.primebox.app.pro.ui.settings.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.primebox.app.pro.core.logging.LogArea
import com.primebox.app.pro.data.AdminGate
import com.primebox.app.pro.data.logging.AppLog
import com.primebox.app.pro.data.logging.AppLogEntry
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LOG_LEVEL_CHIPS = listOf("All", "V", "D", "I", "W", "E", "F")

private data class LogHealthCounts(
    val errors: Int,
    val warns: Int,
    val sources: Int,
    val downloads: Int,
    val player: Int,
    val network: Int,
    val plugins: Int
)

/**
 * Live developer log (admin only). Streams logcat + structured DiagLog events tail-style
 * with live error/warning/area health counters, level filters, area filters, search,
 * pause, clear, copy, export, and share (with full device/app diagnostic header).
 */
@Composable
fun AppLogScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = remember { AdminGate.isAdmin(context) }

    if (!isAdmin) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    LaunchedEffect(Unit) { AppLog.start(context) }

    val entries by AppLog.entries.collectAsState()
    var paused by remember { mutableStateOf(false) }
    var selectedLevel by remember { mutableStateOf("All") }
    var selectedArea by remember { mutableStateOf<LogArea?>(null) }
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val counts = remember(entries) {
        var errors = 0
        var warns = 0
        var sources = 0
        var downloads = 0
        var player = 0
        var network = 0
        var plugins = 0
        for (e in entries) {
            if (e.level == "E" || e.level == "F") errors++
            else if (e.level == "W") warns++
            when (e.area) {
                LogArea.SOURCES -> sources++
                LogArea.DOWNLOAD -> downloads++
                LogArea.PLAYER -> player++
                LogArea.NETWORK -> network++
                LogArea.PLUGIN -> plugins++
                else -> {}
            }
        }
        LogHealthCounts(errors, warns, sources, downloads, player, network, plugins)
    }

    val filtered = remember(entries, selectedLevel, selectedArea, query) {
        entries.filter { e ->
            val levelOk = selectedLevel == "All" || e.level == selectedLevel
            val areaOk = selectedArea == null || e.area == selectedArea
            val queryOk = query.isBlank() ||
                e.message.contains(query, ignoreCase = true) ||
                e.tag.contains(query, ignoreCase = true) ||
                (e.area?.name?.contains(query, ignoreCase = true) == true)
            levelOk && areaOk && queryOk
        }
    }

    // tail -f: keep the newest line in view unless paused
    LaunchedEffect(filtered.size, paused) {
        if (!paused && filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0F))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "App log",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { paused = !paused }) {
                Icon(
                    imageVector = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (paused) "Resume" else "Pause",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { AppLog.clear() }) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Clear",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = {
                try {
                    val text = AppLog.formatReport(context, filtered)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("PrimeBox log", text))
                    Toast.makeText(context, "Copied ${filtered.size} lines + report header", Toast.LENGTH_SHORT).show()
                } catch (_: Throwable) {
                    Toast.makeText(context, "Copy failed", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(
                    Icons.Outlined.ContentCopy,
                    contentDescription = "Copy",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = {
                exportLogToFile(context, AppLog.formatReport(context, filtered))
            }) {
                Icon(
                    Icons.Outlined.SaveAlt,
                    contentDescription = "Export",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = {
                shareLogFile(context, AppLog.formatReport(context, filtered))
            }) {
                Icon(
                    Icons.Outlined.Share,
                    contentDescription = "Share",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Level Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LOG_LEVEL_CHIPS.forEach { lvl ->
                LogChip(label = lvl, selected = selectedLevel == lvl) {
                    selectedLevel = lvl
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Area Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogChip(label = "All areas", selected = selectedArea == null) {
                selectedArea = null
            }
            LogArea.entries.forEach { area ->
                LogChip(label = area.name, selected = selectedArea == area) {
                    selectedArea = area
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Search
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .background(Color(0xFF17191F), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (query.isEmpty()) {
                Text("Search area, tag, or message", color = Color(0xFF7A7F8A), fontSize = 13.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live health summary badges (tap to jump to filter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HealthBadge("E:${counts.errors}", Color(0xFFFF6B6B), selectedLevel == "E") {
                selectedLevel = if (selectedLevel == "E") "All" else "E"
            }
            HealthBadge("W:${counts.warns}", Color(0xFFFFB86B), selectedLevel == "W") {
                selectedLevel = if (selectedLevel == "W") "All" else "W"
            }
            HealthBadge("SRC:${counts.sources}", Color(0xFF7EC8E3), selectedArea == LogArea.SOURCES) {
                selectedArea = if (selectedArea == LogArea.SOURCES) null else LogArea.SOURCES
            }
            HealthBadge("DL:${counts.downloads}", Color(0xFF8BD5A0), selectedArea == LogArea.DOWNLOAD) {
                selectedArea = if (selectedArea == LogArea.DOWNLOAD) null else LogArea.DOWNLOAD
            }
            HealthBadge("PLR:${counts.player}", Color(0xFFC3A6FF), selectedArea == LogArea.PLAYER) {
                selectedArea = if (selectedArea == LogArea.PLAYER) null else LogArea.PLAYER
            }
            HealthBadge("NET:${counts.network}", Color(0xFFF5D76E), selectedArea == LogArea.NETWORK) {
                selectedArea = if (selectedArea == LogArea.NETWORK) null else LogArea.NETWORK
            }
            HealthBadge("PLG:${counts.plugins}", Color(0xFF9AA3B2), selectedArea == LogArea.PLUGIN) {
                selectedArea = if (selectedArea == LogArea.PLUGIN) null else LogArea.PLUGIN
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val countLabel = if (filtered.size == entries.size) {
            "${filtered.size} lines"
        } else {
            "${filtered.size}/${entries.size} lines"
        }
        Text(
            text = countLabel + if (paused) " · paused" else " · live",
            color = Color(0xFF7A7F8A),
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (entries.isEmpty()) "Waiting for log entries..." else "No log lines match the current filter",
                    color = Color(0xFF7A7F8A),
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                itemsIndexed(filtered) { _, entry ->
                    AppLogRow(entry)
                }
            }
        }
    }
}

private fun makeLogFileName(): String {
    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    return "primebox_log_$ts.txt"
}

private fun exportLogToFile(context: Context, text: String) {
    val fileName = makeLogFileName()
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PrimeBox")
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Saved Downloads/PrimeBox/$fileName", Toast.LENGTH_LONG).show()
                return
            }
        }
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "logs")
        val dir = File(baseDir, "PrimeBox")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        file.writeText(text, Charsets.UTF_8)
        Toast.makeText(context, "Saved ${file.name}", Toast.LENGTH_LONG).show()
    } catch (_: Throwable) {
        Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
    }
}

private fun shareLogFile(context: Context, text: String) {
    try {
        val dir = File(context.cacheDir, "logs")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, makeLogFileName())
        file.writeText(text, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PrimeBox Pro App Log")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share App Log"))
    } catch (_: Throwable) {
        Toast.makeText(context, "Share failed", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun HealthBadge(label: String, accent: Color, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                if (active) accent.copy(alpha = 0.25f) else Color(0xFF17191F),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun LogChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                if (selected) Color(0xFF3A4A6B) else Color(0xFF17191F),
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFB6B8C0),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AppLogRow(entry: AppLogEntry) {
    val color = when (entry.level) {
        "E", "F" -> Color(0xFFFF6B6B)
        "W" -> Color(0xFFFFB86B)
        "I" -> Color(0xFF8BD5A0)
        "D" -> Color(0xFF9AA3B2)
        else -> Color(0xFF6E7686)
    }
    val areaLabel = entry.area?.let { " [${it.name}]" }.orEmpty()
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "${entry.time}  ${entry.level}/${entry.tag}$areaLabel",
            color = color,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = entry.message,
            color = Color(0xFFE3E6EC),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}
