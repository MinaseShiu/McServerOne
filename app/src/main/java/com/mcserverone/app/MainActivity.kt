package com.mcserverone.app

import android.content.Context
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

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
    var selectedTreeUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember {
        mutableStateOf("欢迎使用 MC Server One。先选择服务器文件的保存位置。")
    }
    var isReady by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                selectedTreeUri = uri
                isReady = true
                status = "保存位置已选择。下一步可以创建服务器文件夹。"
            } catch (error: SecurityException) {
                selectedTreeUri = uri
                isReady = true
                status = "文件夹已选择，但系统未能保存长期访问权限。"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "MC Server One",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Minecraft Java 服务器一站式管理器",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("第一阶段：文件夹管理", fontWeight = FontWeight.SemiBold)
                Text(
                    "当前版本可以选择公共存储位置，并建立服务器目录结构。" +
                        "真正下载和启动 Minecraft 服务端、安装 Java 的功能还在后续开发中。",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { folderPicker.launch(null) }) {
                        Text(if (isReady) "重新选择位置" else "选择保存位置")
                    }
                }
                Text(
                    text = if (isReady) "已选择保存位置" else "尚未选择保存位置",
                    color = if (isReady) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("创建服务器目录", fontWeight = FontWeight.SemiBold)
                Text(
                    "将创建 MC Server One/servers/server-001，并准备 plugins、mods、logs、world 等文件夹。",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        val uri = selectedTreeUri
                        if (uri == null) {
                            status = "请先选择保存位置。"
                        } else {
                            status = try {
                                createServerSkeleton(context, uri)
                                "服务器目录结构创建完成。eula.txt 默认是 false，需要你阅读并同意 Minecraft EULA 后自行修改。"
                            } catch (error: Exception) {
                                "创建失败：${error.message ?: "未知错误"}"
                            }
                        }
                    },
                    enabled = isReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("创建 server-001")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("操作状态", fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "后续开发目标：服务端核心下载、Java 环境管理、启动与停止、实时控制台、插件/模组管理和世界备份。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Throws(IOException::class)
private fun createServerSkeleton(context: Context, treeUri: Uri) {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: throw IOException("无法访问所选文件夹")

    val appFolder = getOrCreateDirectory(root, "MC Server One")
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val serverFolder = getOrCreateDirectory(serversFolder, "server-001")

    listOf("plugins", "mods", "logs", "world").forEach { name ->
        getOrCreateDirectory(serverFolder, name)
    }

    writeTextFile(
        context,
        serverFolder,
        "eula.txt",
        "# 请阅读 Minecraft EULA：https://aka.ms/MinecraftEULA\neula=false\n"
    )
    writeTextFile(
        context,
        serverFolder,
        "server.properties",
        "motd=MC Server One\nserver-port=25565\nmax-players=20\nonline-mode=true\n"
    )
}

private fun getOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile {
    val existing = parent.findFile(name)
    if (existing != null && existing.isDirectory) return existing
    return parent.createDirectory(name)
        ?: throw IOException("无法创建文件夹：$name")
}

@Throws(IOException::class)
private fun writeTextFile(
    context: Context,
    parent: DocumentFile,
    name: String,
    content: String
) {
    val file = parent.findFile(name)
        ?: parent.createFile("text/plain", name)
        ?: throw IOException("无法创建文件：$name")

    context.contentResolver.openOutputStream(file.uri, "wt")?.use { output ->
        output.write(content.toByteArray(Charsets.UTF_8))
    } ?: throw IOException("无法写入文件：$name")
}
