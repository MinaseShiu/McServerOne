package com.mcserverone.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private fun isServerInstanceLocked(instanceId: String): Boolean =
    ServerRuntimeState.activeInstanceId == instanceId &&
        (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.process?.isAlive == true)

private fun locateInstanceFolder(context: Context, treeUri: Uri, folderName: String): DocumentFile {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw IOException("无法访问服务器存储位置")
    val app = root.findFile("MC Server One") ?: throw IOException("找不到 MC Server One 目录")
    val servers = app.findFile("servers") ?: throw IOException("找不到 servers 目录")
    return servers.findFile(folderName)?.takeIf { it.isDirectory }
        ?: throw IOException("找不到服务器实例目录：$folderName")
}

private fun resolveChildDirectory(root: DocumentFile, segments: List<String>): DocumentFile {
    var current = root
    segments.forEach { segment ->
        current = current.findFile(segment)?.takeIf { it.isDirectory }
            ?: throw IOException("目录不存在：$segment")
    }
    return current
}

private fun isEditableTextFile(name: String?): Boolean =
    name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("txt", "properties", "json", "yml", "yaml", "conf", "cfg", "log", "md", "xml") } == true

private fun readDocumentText(context: Context, file: DocumentFile): String {
    if (file.length() > 1024L * 1024L) throw IOException("文件超过 1 MB，暂不支持在应用内编辑")
    return context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: throw IOException("无法读取文件")
}

private fun writeDocumentText(context: Context, file: DocumentFile, text: String) {
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(text.toByteArray(Charsets.UTF_8))
        it.flush()
    } ?: throw IOException("无法打开文件进行写入")
}

private fun documentDisplayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) return cursor.getString(0) ?: "imported-file"
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "imported-file"
}

@Composable
internal fun ServerFileManagerScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var root by remember(treeUri, folderName) { mutableStateOf<DocumentFile?>(null) }
    var path by remember(treeUri, folderName) { mutableStateOf<List<String>>(emptyList()) }
    var entries by remember { mutableStateOf<List<Pair<DocumentFile, Pair<String, Long>>>>(emptyList()) }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var preview by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var exportFile by remember { mutableStateOf<DocumentFile?>(null) }

    LaunchedEffect(treeUri, folderName) {
        root = null; path = emptyList(); selected = null; preview = null
        if (treeUri != null) {
            try { root = withContext(Dispatchers.IO) { locateInstanceFolder(context, treeUri, folderName) }; error = null }
            catch (e: Exception) { error = e.message ?: "无法打开实例目录" }
        } else error = "请先选择服务器存储位置"
    }
    LaunchedEffect(root, path) {
        val base = root ?: return@LaunchedEffect
        try {
            entries = withContext(Dispatchers.IO) {
                resolveChildDirectory(base, path).listFiles().map { file ->
                    file to (file.name.orEmpty() to if (file.isFile) file.length() else 0L)
                }.sortedWith(compareBy({ !it.first.isDirectory }, { it.second.first.lowercase() }))
            }
            error = null
        } catch (e: Exception) { error = e.message ?: "读取目录失败" }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = exportFile
        if (uri != null && source != null) {
            try {
                context.contentResolver.openInputStream(source.uri)?.use { input ->
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output -> input.copyTo(output) }
                        ?: throw IOException("无法写入导出目标")
                } ?: throw IOException("无法读取源文件")
                error = "已导出：§{source.name}"
            } catch (e: Exception) { error = e.message ?: "导出失败" }
        }
        exportFile = null
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (selected == null) "文件管理器（只读）" else selected?.name ?: "文件预览", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = {
                if (selected != null) { selected = null; preview = null }
                else if (path.isNotEmpty()) path = path.dropLast(1)
                else onBack()
            }) { Text(if (selected != null || path.isNotEmpty()) "返回" else "关闭") }
        }
        Text("路径：/§{path.joinToString("/")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("只读模式：仅支持浏览、文本预览和导出，不会修改服务器文件。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (selected == null) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(entries, key = { it.first.uri.toString() }) { entry ->
                    val file = entry.first
                    val name = entry.second.first
                    val size = entry.second.second
                    Card(Modifier.fillMaxWidth().clickable {
                        if (file.isDirectory) path = path + name
                        else selected = file
                    }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text((if (file.isDirectory) "📁 " else "📄 ") + name, fontWeight = FontWeight.Medium)
                                Text(if (file.isDirectory) "文件夹" else "§{size} 字节", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!file.isDirectory) TextButton(onClick = { exportFile = file; exportLauncher.launch(name) }) { Text("导出") }
                        }
                    }
                }
            }
        } else {
            LaunchedEffect(selected) {
                val file = selected ?: return@LaunchedEffect
                val extension = file.name?.substringAfterLast('.', "")?.lowercase()
                preview = if (extension in setOf("txt", "properties", "json", "yml", "yaml", "conf", "cfg", "log", "md", "xml") && file.length() <= 1024L * 1024L) {
                    try { withContext(Dispatchers.IO) { readDocumentText(context, file) } }
                    catch (e: Exception) { error = e.message ?: "读取失败"; null }
                } else null
            }
            if (preview != null) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    item { Text(preview.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp)) }
                }
            } else Text("此文件类型不支持预览，或文件超过 1 MB。可导出后使用其他应用查看。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { exportFile = selected; exportLauncher.launch(selected?.name ?: "server-file") }, modifier = Modifier.fillMaxWidth()) {
                Text("导出文件")
            }
        }
    }
}

@Composable
internal fun ServerSettingsScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var root by remember(treeUri, folderName) { mutableStateOf<DocumentFile?>(null) }
    var files by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var draft by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    val locked = isServerInstanceLocked(instanceId)

    LaunchedEffect(treeUri, folderName) {
        root = null
        if (treeUri != null) {
            try { root = withContext(Dispatchers.IO) { locateInstanceFolder(context, treeUri, folderName) } }
            catch (e: Exception) { message = e.message ?: "无法读取实例目录" }
        } else message = "请先选择服务器存储位置"
    }
    LaunchedEffect(root, refresh) {
        val base = root
        if (base != null) {
            files = withContext(Dispatchers.IO) {
                val result = mutableListOf<DocumentFile>()
                fun walk(dir: DocumentFile, depth: Int) {
                    dir.listFiles().forEach { file ->
                        if (file.isDirectory && depth < 3 && file.name !in setOf("world", "logs", "libraries", "cache")) walk(file, depth + 1)
                        else if (file.isFile && file.name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("properties", "yml", "yaml", "json", "txt", "conf", "cfg") } == true) result.add(file)
                    }
                }
                walk(base, 0)
                result.sortedBy { it.name?.lowercase().orEmpty() }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (selected == null) "服务器设置" else selected?.name ?: "配置编辑", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = { if (selected != null) selected = null else onBack() }) { Text("返回") }
        }
        Text("配置直接读写当前实例目录中的文件；修改后必须手动保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (locked) Text("当前服务器正在启动或在线，配置已锁定为只读。停止服务器后才能修改。", color = MaterialTheme.colorScheme.error)
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (selected == null) {
            if (files.isEmpty()) Text("尚未发现可编辑的配置文件。安装服务端核心后，server.properties 等文件会显示在这里。")
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(files, key = { it.uri.toString() }) { file ->
                    Card(Modifier.fillMaxWidth().clickable {
                        try {
                            draft = readDocumentText(context, file)
                            selected = file
                            message = null
                        } catch (e: Exception) { message = e.message ?: "读取失败" }
                    }) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(file.name ?: "未命名配置", fontWeight = FontWeight.SemiBold)
                            Text(file.uri.path ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("刷新配置文件") }
        } else {
            if (selected?.name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("properties", "yml", "yaml", "conf", "cfg", "txt", "json") } == true) {
                val lines = draft.split("\n")
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(lines.indices.toList(), key = { it }) { index ->
                        val line = lines[index]
                        val trimmed = line.trim()
                        val separator = listOf(line.indexOf('='), line.indexOf(':')).filter { it >= 0 }.minOrNull() ?: -1
                        val rawValue = if (separator >= 0) line.substring(separator + 1).trim() else ""
                        val value = rawValue.removeSuffix(",").trim()
                        if (separator >= 0 && (value.equals("true", true) || value.equals("false", true))) {
                            var checked by remember(draft, index) { mutableStateOf(value.equals("true", true)) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(line.substring(0, separator).trim(), modifier = Modifier.weight(1f))
                                Switch(checked = checked, enabled = !locked, onCheckedChange = { next ->
                                    checked = next
                                    val updated = lines.toMutableList()
                                    val comma = if (rawValue.endsWith(",")) "," else ""
                                    updated[index] = line.substring(0, separator + 1) + " " + next.toString() + comma
                                    draft = updated.joinToString("\n")
                                })
                            }
                        } else if (trimmed.startsWith("#") || trimmed.isBlank()) {
                            OutlinedTextField(value = line, onValueChange = { next ->
                                val updated = lines.toMutableList(); updated[index] = next; draft = updated.joinToString("\n")
                            }, enabled = !locked, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        } else {
                            OutlinedTextField(value = line, onValueChange = { next ->
                                val updated = lines.toMutableList(); updated[index] = next; draft = updated.joinToString("\n")
                            }, enabled = !locked, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    enabled = !locked, modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = { Text("配置文件内容") }, minLines = 10
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !locked, onClick = {
                    try {
                        if (isServerInstanceLocked(instanceId)) throw IOException("服务器已启动或在线，禁止修改配置")
                        writeDocumentText(context, selected!!, draft)
                        message = "已保存到 ${selected?.name}"
                    } catch (e: Exception) { message = e.message ?: "保存失败" }
                }) { Text("保存") }
                OutlinedButton(onClick = {
                    try { draft = readDocumentText(context, selected!!); message = "已重新载入磁盘内容" }
                    catch (e: Exception) { message = e.message }
                }) { Text("重新载入") }
            }
        }
    }
}
