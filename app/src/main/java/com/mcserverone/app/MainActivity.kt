package com.mcserverone.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MCServerOneHome()
                }
            }
        }
    }
}

@Composable
private fun MCServerOneHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTreeUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("欢迎使用 MC Server One。先选择服务器文件的保存位置。") }
    var isReady by remember { mutableStateOf(false) }
    var core by remember { mutableStateOf("Vanilla") }
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                selectedTreeUri = uri
                isReady = true
                status = "保存位置已选择。服务器文件将保存到 MC Server One/servers/server-001。"
            } catch (error: SecurityException) {
                selectedTreeUri = uri
                isReady = true
                status = "文件夹已选择，但系统未能保存长期访问权限。"
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("MC Server One", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Minecraft Java 服务器一站式管理器",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("服务器存储位置", fontWeight = FontWeight.SemiBold)
                Text("选择一个公共文件夹，应用会在其中创建服务器目录。")
                OutlinedButton(onClick = { folderPicker.launch(null) }) {
                    Text(if (isReady) "重新选择位置" else "选择保存位置")
                }
                Text(if (isReady) "已选择保存位置" else "尚未选择保存位置")
                Button(
                    onClick = {
                        val uri = selectedTreeUri
                        if (uri == null) {
                            status = "请先选择保存位置。"
                            Toast.makeText(context, "请先选择服务器保存位置", Toast.LENGTH_SHORT).show()
                        } else {
                            status = try {
                                createServerSkeleton(context, uri)
                                Toast.makeText(context, "服务器目录检查完成，已准备就绪", Toast.LENGTH_SHORT).show()
                                "服务器目录已准备好。eula.txt 默认是 false，不会自动同意 EULA。"
                            } catch (error: Exception) {
                                val message = "创建失败：${error.message ?: "未知错误"}"
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                message
                            }
                        }
                    },
                    enabled = isReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("创建 / 检查 server-001")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("第二阶段：下载服务端核心", fontWeight = FontWeight.SemiBold)
                Text("选择核心后，应用会从官方服务获取最新稳定版本，并下载到 server-001。")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected = core == "Vanilla", onClick = { core = "Vanilla" }, enabled = !isDownloading)
                    Text("Vanilla（Mojang 官方）")
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected = core == "Paper", onClick = { core = "Paper" }, enabled = !isDownloading)
                    Text("Paper（PaperMC 官方）")
                }
                Button(
                    onClick = {
                        val uri = selectedTreeUri
                        if (uri == null) {
                            status = "请先选择保存位置。"
                        } else {
                            scope.launch {
                                isDownloading = true
                                progress = 0f
                                status = "正在查询 ${core} 最新稳定版本……"
                                try {
                                    val result = downloadLatestServer(context, uri, core) { value, message ->
                                        progress = value
                                        status = message
                                    }
                                    progress = 1f
                                    status = "下载完成：${result}。文件已保存到 server-001。"
                                } catch (error: Exception) {
                                    status = "下载失败：${error.message ?: "网络或存储错误"}"
                                } finally {
                                    isDownloading = false
                                }
                            }
                        }
                    },
                    enabled = isReady && !isDownloading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isDownloading) "正在下载…" else "下载所选核心的最新稳定版")
                }
                if (isDownloading) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("${(progress * 100).toInt()}%")
                }
                Text(
                    "提示：下载需要网络连接和足够的存储空间。此功能只下载服务端 JAR，不会启动服务器，也不会自动同意 EULA。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("操作状态", fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "后续开发目标：Java 运行环境、启动与停止、实时控制台、插件/模组管理和世界备份。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class ServerDownload(val url: String, val fileName: String, val versionLabel: String)

private suspend fun downloadLatestServer(
    context: Context,
    treeUri: Uri,
    selectedCore: String,
    onProgress: suspend (Float, String) -> Unit
): String {
    val info = withContext(Dispatchers.IO) {
        if (selectedCore == "Vanilla") getLatestVanillaDownload() else getLatestPaperDownload()
    }
    onProgress(0f, "已找到 ${info.versionLabel}，正在下载……")
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw IOException("无法访问所选文件夹")
    val appFolder = getOrCreateDirectory(root, "MC Server One")
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val serverFolder = getOrCreateDirectory(serversFolder, "server-001")
    downloadFileToDocument(context, serverFolder, info, onProgress)
    return "${info.fileName}（${info.versionLabel}）"
}

private fun getLatestVanillaDownload(): ServerDownload {
    val manifest = JSONObject(httpGet("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
    val latestId = manifest.getJSONObject("latest").getString("release")
    val versions = manifest.getJSONArray("versions")
    var versionUrl: String? = null
    for (i in 0 until versions.length()) {
        val item = versions.getJSONObject(i)
        if (item.getString("id") == latestId) {
            versionUrl = item.getString("url")
            break
        }
    }
    val metadataUrl = versionUrl ?: throw IOException("版本清单中找不到 ${latestId}")
    val metadata = JSONObject(httpGet(metadataUrl))
    val downloadUrl = metadata.getJSONObject("downloads").getJSONObject("server").getString("url")
    return ServerDownload(downloadUrl, "server-${latestId}.jar", "Vanilla ${latestId}")
}

private fun getLatestPaperDownload(): ServerDownload {
    val project = JSONObject(
        httpGet("https://fill.papermc.io/v3/projects/paper")
    )
    val versionGroups = project.getJSONObject("versions")
    val groupNames = versionGroups.keys()
    while (groupNames.hasNext()) {
        val groupName = groupNames.next()
        val versions = versionGroups.getJSONArray(groupName)
        for (index in 0 until versions.length()) {
            val version = versions.getString(index)
            val builds = org.json.JSONArray(
                httpGet("https://fill.papermc.io/v3/projects/paper/versions/${version}/builds")
            )
            for (buildIndex in 0 until builds.length()) {
                val build = builds.getJSONObject(buildIndex)
                if (build.optString("channel") != "STABLE") continue
                val download = build.optJSONObject("downloads")
                    ?.optJSONObject("server:default")
                    ?: continue
                val downloadUrl = download.optString("url")
                val fileName = download.optString("name")
                if (downloadUrl.isBlank() || fileName.isBlank()) continue
                val buildNumber = build.optInt("id", build.optInt("build", -1))
                val label = if (buildNumber >= 0) {
                    "Paper ${version} build ${buildNumber}"
                } else {
                    "Paper ${version}"
                }
                return ServerDownload(downloadUrl, fileName, label)
            }
        }
    }
    throw IOException("Paper 暂无可用的稳定版构建")
}

private fun httpGet(address: String): String {
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("User-Agent", "MCServerOne/0.3 (https://github.com/MinaseShiu/McServerOne)")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("服务器返回 HTTP ${code}")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private suspend fun downloadFileToDocument(
    context: Context,
    parent: DocumentFile,
    info: ServerDownload,
    onProgress: suspend (Float, String) -> Unit
) {
    withContext(Dispatchers.IO) {
        parent.findFile(info.fileName)?.delete()
        val target = parent.createFile("application/java-archive", info.fileName)
            ?: throw IOException("无法在 server-001 创建文件")
        val connection = (URL(info.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("User-Agent", "MCServerOne/0.3 (https://github.com/MinaseShiu/McServerOne)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("下载服务器返回 HTTP ${code}")
            val total = connection.contentLengthLong
            var downloaded = 0L
            context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var count: Int
                    while (input.read(buffer).also { count = it } >= 0) {
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        downloaded += count
                        if (total > 0L) {
                            val value = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                            onProgress(value, "正在下载 ${info.fileName}……")
                        }
                    }
                    output.flush()
                }
            } ?: throw IOException("无法打开目标文件进行写入")
            if (downloaded == 0L) throw IOException("下载文件为空")
        } catch (error: Exception) {
            target.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }
}

@Throws(IOException::class)
private fun createServerSkeleton(context: Context, treeUri: Uri) {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw IOException("无法访问所选文件夹")
    val appFolder = getOrCreateDirectory(root, "MC Server One")
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val serverFolder = getOrCreateDirectory(serversFolder, "server-001")
    listOf("plugins", "mods", "logs", "world").forEach { getOrCreateDirectory(serverFolder, it) }
    writeTextFile(context, serverFolder, "eula.txt",
        "# 请阅读 Minecraft EULA：https://aka.ms/MinecraftEULA\neula=false\n")
    writeTextFile(context, serverFolder, "server.properties",
        "motd=MC Server One\nserver-port=25565\nmax-players=20\nonline-mode=true\n")
}

private fun getOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile {
    val existing = parent.findFile(name)
    if (existing != null && existing.isDirectory) return existing
    return parent.createDirectory(name) ?: throw IOException("无法创建文件夹：${name}")
}

@Throws(IOException::class)
private fun writeTextFile(context: Context, parent: DocumentFile, name: String, content: String) {
    val file = parent.findFile(name) ?: parent.createFile("text/plain", name)
        ?: throw IOException("无法创建文件：${name}")
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(content.toByteArray(Charsets.UTF_8))
    } ?: throw IOException("无法写入文件：${name}")
}
