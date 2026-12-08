package com.mcserverone.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.documentfile.provider.DocumentFile

@Composable
internal fun ShellScreen(
    instanceId: String,
    instanceName: String,
    defaultTreeUri: Uri?,
    defaultFolderName: String,
    preferences: android.content.SharedPreferences,
    onWorkspaceChanged: () -> Unit
) {
    val context = LocalContext.current
    var customTreeUri by remember(instanceId) {
        mutableStateOf(preferences.getString("instance_workspace_uri_$instanceId", null)?.let(Uri::parse))
    }
    var customTreeName by remember(instanceId) {
        mutableStateOf(preferences.getString("instance_workspace_name_$instanceId", null).orEmpty())
    }
    val effectiveTreeUri = customTreeUri ?: defaultTreeUri
    val rootSegments = if (customTreeUri != null) emptyList() else
        listOf("MC Server One", "servers", defaultFolderName).filter { it.isNotBlank() }
    val session = remember(context, instanceId, effectiveTreeUri, rootSegments) {
        if (instanceId.isBlank()) null else ShellSession(context, instanceId, effectiveTreeUri, rootSegments)
    }
    var command by remember(instanceId, customTreeUri) { mutableStateOf("") }
    var output by remember(instanceId, customTreeUri, defaultTreeUri) {
        mutableStateOf(
            listOf(
                "MC Server One 实例终端",
                if (instanceId.isBlank()) "请先创建或选择一个实例。"
                else "当前实例：$instanceName（$instanceId）",
                session?.execute("pwd")?.output ?: "请先选择存储位置或绑定服务器文件夹。"
            )
        )
    }
    var bindingMessage by remember(instanceId) { mutableStateOf("") }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val folder = DocumentFile.fromTreeUri(context, uri)
                    ?: throw IllegalStateException("无法读取所选文件夹")
                if (!folder.isDirectory || !folder.canRead()) throw IllegalStateException("所选位置不是可读取的文件夹")
                if (uri == defaultTreeUri) throw IllegalStateException("不能把存储总目录绑定为服务器目录，请选择具体的实例文件夹")
                val children = folder.listFiles()
                val knownInstanceFolders = preferences.getStringSet("instance_ids", emptySet()).orEmpty()
                    .filter { it != instanceId }
                    .map { preferences.getString("instance_folder_$it", it) ?: it }
                    .toSet()
                if (children.any { it.name == "MC Server One" || it.name == "servers" || it.name in knownInstanceFolders }) {
                    throw IllegalStateException("请选择具体的服务器实例文件夹，不要选择包含多个实例的上级目录")
                }
                val alreadyBoundElsewhere = preferences.getStringSet("instance_ids", emptySet()).orEmpty()
                    .filter { it != instanceId }
                    .any { preferences.getString("instance_workspace_uri_$it", null) == uri.toString() }
                if (alreadyBoundElsewhere) {
                    throw IllegalStateException("这个文件夹已经绑定给其他实例，请为每个实例选择独立目录")
                }
                customTreeUri = uri
                customTreeName = folder.name ?: "已选择的服务器文件夹"
                preferences.edit()
                    .putString("instance_workspace_uri_$instanceId", uri.toString())
                    .putString("instance_workspace_name_$instanceId", customTreeName)
                    .apply()
                bindingMessage = "已将所选文件夹绑定到当前实例。原文件不会移动或复制。"
                onWorkspaceChanged()
                output = listOf(
                    "MC Server One 实例终端",
                    "当前实例：$instanceName（$instanceId）",
                    "已绑定目录：$customTreeName",
                    "绑定已更新；执行 pwd 查看目录。"
                )
            } catch (error: Exception) {
                bindingMessage = "绑定失败：${error.message ?: "无法取得文件夹访问权限"}"
            }
        }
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
                "终端已绑定当前选中的实例。所有命令只能访问该实例的服务器目录及其子目录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("当前实例：$instanceName", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (customTreeUri != null) "自定义绑定目录：$customTreeName"
                        else if (defaultTreeUri != null) "默认实例目录：MC Server One/servers/$defaultFolderName"
                        else "尚未设置默认存储位置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                            Text("绑定服务器文件夹")
                        }
                        if (customTreeUri != null) {
                            OutlinedButton(
                                onClick = {
                                    preferences.edit().remove("instance_workspace_uri_$instanceId")
                                        .remove("instance_workspace_name_$instanceId").apply()
                                    customTreeUri = null
                                    customTreeName = ""
                                    onWorkspaceChanged()
                                    bindingMessage = "已恢复使用应用默认实例目录。"
                                    output = listOf(
                                        "MC Server One 实例终端",
                                        "当前实例：$instanceName（$instanceId）",
                                        "已恢复默认实例目录。"
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("恢复默认") }
                        }
                    }
                    if (bindingMessage.isNotBlank()) Text(bindingMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(
            "当前目录：${session?.currentDirectoryDisplay ?: "未绑定"}",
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
