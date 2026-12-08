package com.mcserverone.app

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun ShellScreen(
    instanceId: String,
    instanceName: String,
    defaultTreeUri: Uri?,
    defaultFolderName: String,
    preferences: android.content.SharedPreferences
) {
    val context = LocalContext.current
    val customTreeUri = remember(instanceId) {
        preferences.getString("instance_workspace_uri_$instanceId", null)?.let(Uri::parse)
    }
    val customTreeName = remember(instanceId) {
        preferences.getString("instance_workspace_name_$instanceId", null).orEmpty()
    }
    val effectiveTreeUri = customTreeUri ?: defaultTreeUri
    val rootSegments = if (customTreeUri != null) emptyList() else
        listOf("MC Server One", "servers", defaultFolderName).filter { it.isNotBlank() }
    val session = remember(context, instanceId, effectiveTreeUri, rootSegments) {
        if (instanceId.isBlank()) null else ShellSession(context, instanceId, effectiveTreeUri, rootSegments)
    }
    var command by remember(instanceId) { mutableStateOf("") }
    var output by remember(instanceId, customTreeUri, defaultTreeUri) {
        mutableStateOf(
            listOf(
                "MC Server One 实例终端",
                if (instanceId.isBlank()) "请先创建或选择一个实例。"
                else "当前实例：" + instanceName + "（" + instanceId + "）",
                session?.execute("pwd")?.output ?: "请先在实例详情中绑定服务器文件夹。"
            )
        )
    }

    fun runCommand() {
        val entered = command.trim()
        if (entered.isEmpty()) return
        val result = session?.execute(entered) ?: ShellCommandResult("请先创建或选择一个实例。")
        output = if (result.clearScreen) listOf("终端已清空。")
        else (output + "$ $entered" + result.output).takeLast(160)
        command = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("实例终端", style = MaterialTheme.typography.titleLarge)
        if (instanceId.isBlank()) {
            Text("请先创建或选择服务器实例。", color = MaterialTheme.colorScheme.error)
        } else {
            Text(
                "当前实例：" + instanceName + "（" + instanceId + "）",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                if (customTreeUri != null) "服务器目录：" + customTreeName
                else if (defaultTreeUri != null) "服务器目录：MC Server One/servers/" + defaultFolderName
                else "尚未设置服务器目录",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "终端只允许访问当前实例绑定的服务器目录及其子目录。目录绑定请在实例详情中设置。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "当前目录：" + (session?.currentDirectoryDisplay ?: "未绑定"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                output.joinToString("\n"),
                modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 340.dp)
                    .verticalScroll(rememberScrollState()).padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("输入命令") },
                placeholder = { Text("例如 cd world") },
                enabled = session != null && effectiveTreeUri != null
            )
            Button(
                onClick = { runCommand() },
                modifier = Modifier.padding(top = 8.dp),
                enabled = session != null && effectiveTreeUri != null
            ) { Text("执行") }
        }
        Text(
            "支持 pwd、cd、ls、mkdir、touch、cat、clear、help。终端不会执行任意系统命令；cd 无法离开当前实例根目录。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
