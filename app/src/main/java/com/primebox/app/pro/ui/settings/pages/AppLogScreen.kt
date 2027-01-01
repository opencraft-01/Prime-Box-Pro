package com.primebox.app.pro.ui.settings.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SaveAlt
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
import com.primebox.app.pro.data.AdminGate
import com.primebox.app.pro.data.logging.AppLog
import com.primebox.app.pro.data.logging.AppLogEntry

private val LEVELS = listOf("V", "D", "I", "W", "E", "F")
private const val MAX_CLIP_CHARS = 200_000

/**
 * Live developer log (admin only). Streams logcat tail-style with level filters,
 * search, pause, clear and copy.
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
    // Non-null while paused: a frozen copy, so the list does not move under the reader.
    var frozen by remember { mutableStateOf<List<AppLogEntry>?>(null) }
    val paused = frozen != null
    var minLevel by remember { mutableStateOf("V") }
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val source = frozen ?: entries
    val filtered = remember(source, minLevel, query) {
        val minRank = LEVELS.indexOf(minLevel)
        source.filter { e ->
            LEVELS.indexOf(e.level) >= minRank &&
                (query.isBlank() ||
                    e.message.contains(query, ignoreCase = true) ||
                    e.tag.contains(query, ignoreCase = true))
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)!!.use {
                    it.write(AppLog.asText().toByteArray())
                }
            }.isSuccess
            Toast.makeText(context, if (saved) "Log saved" else "Save failed", Toast.LENGTH_SHORT).show()
        }
    }

    // tail -f: keep the newest line in view unless paused
    LaunchedEffect(filtered, paused) {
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
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { frozen = if (paused) null else entries }) {
                Icon(
                    imageVector = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (paused) "Resume" else "Pause",
                    tint = Color.White
                )
            }
            IconButton(onClick = {
                AppLog.clear()
                if (paused) frozen = emptyList()
            }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear", tint = Color.White)
            }
            IconButton(onClick = {
                // Android rejects very large clipboard payloads, so copy the newest part only.
                val full = AppLog.asText()
                val copied = runCatching {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("PrimeBox log", full.takeLast(MAX_CLIP_CHARS)))
                }.isSuccess
                val note = when {
                    !copied -> "Copy failed"
                    full.length > MAX_CLIP_CHARS -> "Copied the latest part. Use Save for the full log"
                    else -> "Log copied"
                }
                Toast.makeText(context, note, Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = Color.White)
            }
            IconButton(onClick = {
                runCatching { saveLauncher.launch("primebox-log.txt") }
                    .onFailure { Toast.makeText(context, "Save not available", Toast.LENGTH_SHORT).show() }
            }) {
                Icon(Icons.Outlined.SaveAlt, contentDescription = "Save to file", tint = Color.White)
            }
        }

        // Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogChip(label = "All", selected = minLevel == "V") { minLevel = "V" }
            LEVELS.drop(1).forEach { level ->
                LogChip(label = "$level+", selected = minLevel == level) { minLevel = level }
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
                Text("Search tag or message", color = Color(0xFF7A7F8A), fontSize = 13.sp)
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

        Text(
            text = "${filtered.size} lines" + if (paused) " · paused" else " · live",
            color = Color(0xFF7A7F8A),
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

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

@Composable
private fun LogChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                if (selected) Color(0xFF3A4A6B) else Color(0xFF17191F),
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFB6B8C0),
            fontSize = 12.sp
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
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "${entry.time}  ${entry.level}/${entry.tag}",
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
