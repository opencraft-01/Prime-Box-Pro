package com.primebox.app.pro.ui.settings.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lagradost.api.CloudStreamManager
import com.lagradost.api.CloudStreamProviders
import com.lagradost.api.CloudStreamSettings
import com.lagradost.api.CloudStreamStartup
import com.lagradost.api.RepoPipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The CloudStream section of Settings: the on/off switch, the repository link, what is
 * installed, and a button to fetch it again.
 *
 * This page only adds itself to Settings. Nothing else in the app is changed.
 */
@Composable
fun CloudStreamSettingsPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(CloudStreamSettings.isEnabled(context)) }
    var repo by remember { mutableStateOf(CloudStreamSettings.repoUrl(context) ?: CloudStreamStartup.savedRepo(context) ?: "") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var failures by remember { mutableStateOf(emptyList<String>()) }
    var installed by remember { mutableStateOf(CloudStreamManager.installed(context)) }
    var loaded by remember { mutableStateOf(CloudStreamProviders.names()) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CloudStream extensions", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${installed.size} installed · ${loaded.size} loaded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                CloudStreamSettings.setEnabled(context, it)
            })
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = repo,
            onValueChange = { repo = it },
            label = { Text("Repository link") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            enabled = !busy && repo.isNotBlank(),
            onClick = {
                busy = true
                status = "Fetching…"
                scope.launch {
                    val report = withContext(Dispatchers.IO) {
                        runCatching {
                            CloudStreamSettings.setRepoUrl(context, repo)
                            CloudStreamStartup.setRepo(context, repo)
                            RepoPipeline.installAll(context, repo)
                        }.getOrNull()
                    }
                    installed = CloudStreamManager.installed(context)
                    loaded = CloudStreamProviders.names()
                    busy = false
                    failures = report?.failed ?: emptyList()
                    status = when {
                        report == null -> "Could not reach the repository"
                        else -> "${report.installed} of ${report.found} installed" +
                            if (report.failed.isEmpty()) "" else " · ${report.failed.size} failed"
                    }
                }
            }
        ) { Text(if (busy) "Working…" else "Fetch extensions", color = MaterialTheme.colorScheme.onSurface) }

        if (status.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(status, style = MaterialTheme.typography.bodySmall)
        }

        if (failures.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Why they failed", style = MaterialTheme.typography.titleSmall)
            failures.take(10).forEach { why ->
                Text(
                    "• $why",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("Installed", style = MaterialTheme.typography.titleSmall)
        if (installed.isEmpty()) {
            Text(
                "Nothing installed yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            installed.forEach { name ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                        val working = loaded.any { it.equals(name, true) || it.contains(name, true) }
                        Text(
                            if (working) "Working" else "Not loaded",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (working) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(onClick = {
                        CloudStreamManager.uninstall(context, name)
                        installed = CloudStreamManager.installed(context)
                        loaded = CloudStreamProviders.names()
                    }) { Text("Remove", color = MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
    }
}
