package com.mcserverone.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun ShellScreen() {
    val context = LocalContext.current
    val session = remember { ShellSession(context) }
    var command by remember { mutableStateOf("") }
    var externalAccess by remember { mutableStateOf(session.hasExternalAccess()) }
    var output by remember {
        mutableStateOf(
            listOf(
                "MC Server One 轻量终端",
                "默认目录：应用私有目录",
                "输入 help 查看命令。"
            )
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        externalAccess = session.hasExternalAccess()
        output = output + if (externalAccess) {
            "已获得外部存储访问权限。"
        } else {
            "尚未获得外部存储访问权限。"
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                externalAccess = session.hasExternalAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun runCommand() {
        val entered = command.trim()
        if (entered.isEmpty()) return
        val result = session.execute(entered)
        output = if (result.clearScreen) {
            listOf("终端已清空。")
        } else {
            (output + "$ ${entered}" + result.output).takeLast(160)
        }
        command = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("轻量终端", style = MaterialTheme.typography.titleLarge)
        Text(
            "可以在应用私有目录和已授权的 Android 共享存储目录之间切换。这里的命令由应用内置处理，不会执行任意系统程序。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (externalAccess) "外部存储：已授权" else "外部存储：未授权",
                    style = MaterialTheme.typography.titleSmall
                )
                when {
                    Build.VERSION.SDK_INT >= 30 && !externalAccess -> {
                        Text("Android 11 及以上需要在系统设置中单独授予“所有文件访问”权限。")
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("前往授权外部存储") }
                    }
                    Build.VERSION.SDK_INT <= 28 && !externalAccess -> {
                        Text("Android 8/9 需要授予读取和写入共享存储权限。")
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_EXTERNAL_STORAGE,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("申请外部存储权限") }
                    }
                    Build.VERSION.SDK_INT == 29 -> {
                        Text("Android 10 的分区存储限制了直接路径访问。当前版本可使用私有目录；SAF 导入功能仍可作为备用方式。")
                    }
                    else -> {
                        Text("外部目录可通过绝对路径访问，例如 /storage/emulated/0/Minecraft。")
                    }
                }
            }
        }
        Text(
            "当前目录：${session.currentDirectory.canonicalPath}",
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
                placeholder = { Text("例如 cd /storage/emulated/0") }
            )
            Button(onClick = { runCommand() }, modifier = Modifier.padding(top = 8.dp)) {
                Text("执行")
            }
        }
        Text(
            "目前支持 pwd、cd、ls、mkdir、touch、cat、clear、help。暂不支持任意 Shell 脚本或命令执行。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
