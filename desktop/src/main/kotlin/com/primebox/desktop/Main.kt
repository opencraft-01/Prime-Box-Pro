package com.primebox.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

/** The same palette the Android app uses. */
object Brand {
    val Background = Color(0xFF07070A)
    val Surface = Color(0xFF101018)
    val Glass = Color(0x14FFFFFF)
    val Accent = Color(0xFFE040FB)
    val AccentSoft = Color(0xFFFF6EE7)
    val TextPrimary = Color(0xF2FFFFFF)
    val TextMuted = Color(0x8AFFFFFF)
}

fun main() = application {
    val state = rememberWindowState(width = 1280.dp, height = 800.dp)
    Window(
        onCloseRequest = ::exitApplication,
        title = "PrimeBox Pro",
        state = state,
    ) {
        MaterialTheme(colorScheme = darkColorScheme(background = Brand.Background, surface = Brand.Surface)) {
            Surface(color = Brand.Background, modifier = Modifier.fillMaxSize()) {
                DesktopShell()
            }
        }
    }
}

@Composable
private fun DesktopShell() {
    Row(Modifier.fillMaxSize()) {
        SideRail()
        Column(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Brand.Background, Color(0xFF0B0B12))
                    )
                )
                .padding(28.dp)
        ) {
            TopBar()
            Spacer(Modifier.height(24.dp))
            WelcomeCard()
            Spacer(Modifier.height(20.dp))
            Text(
                "Desktop build — the Android app's screens are being ported one by one.",
                color = Brand.TextMuted,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun SideRail() {
    Column(
        Modifier
            .width(84.dp)
            .fillMaxHeight()
            .background(Brand.Surface)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Brand.Accent, Brand.AccentSoft)))
        )
        Spacer(Modifier.height(28.dp))
        listOf("Home", "Search", "Library", "Downloads", "Settings").forEach { label ->
            Text(
                label.take(1),
                color = Brand.TextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun TopBar() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("PrimeBox", color = Brand.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(listOf(Brand.Accent, Brand.AccentSoft)))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text("PRO", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WelcomeCard() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brand.Glass)
            .padding(24.dp)
    ) {
        Text("Welcome back", color = Brand.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "This is the first desktop build of PrimeBox Pro. The window, theme and layout are in place; " +
                "the catalogue, player and downloads are the next pieces to bring across.",
            color = Brand.TextMuted,
            fontSize = 13.sp,
        )
    }
}
