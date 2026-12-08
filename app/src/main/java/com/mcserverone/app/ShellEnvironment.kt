package com.mcserverone.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.IOException

internal data class ShellCommandResult(
    val output: String,
    val clearScreen: Boolean = false
)

/**
 * Small command environment for navigating the app-private directory and, when Android grants
 * direct shared-storage access, the primary shared-storage volume.
 *
 * This is deliberately not a general-purpose Unix shell: it never executes arbitrary programs.
 */
internal class ShellSession(private val context: Context) {
    private val privateRoot = context.filesDir.canonicalFile
    private val externalRoot = Environment.getExternalStorageDirectory().canonicalFile

    var currentDirectory: File = privateRoot
        private set

    fun hasExternalAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= 30 -> Environment.isExternalStorageManager()
        Build.VERSION.SDK_INT <= 28 -> {
            context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
        else -> false
    }

    fun execute(input: String): ShellCommandResult {
        val args = tokenize(input)
        if (args.isEmpty()) return ShellCommandResult("")
        return try {
            when (args[0]) {
                "help" -> ShellCommandResult(
                    "可用命令：\npwd              显示当前目录\ncd <路径>       切换目录（cd ~ 返回私有目录）\nls [路径]        列出文件\nmkdir <路径>     创建目录\ntouch <文件>     创建空文件\ncat <文件>       查看小型文本文件\nclear            清空终端\nhelp             显示帮助\n\n当前版本不会执行任意系统命令。"
                )
                "pwd" -> ShellCommandResult(currentDirectory.canonicalPath)
                "cd" -> {
                    val target = if (args.size == 1) privateRoot else resolve(args[1])
                    val checked = requireAllowed(target)
                    if (!checked.exists()) throw IOException("目录不存在：${checked.path}")
                    if (!checked.isDirectory) throw IOException("目标不是目录：${checked.path}")
                    if (!checked.canRead()) throw IOException("没有读取权限：${checked.path}")
                    currentDirectory = checked
                    ShellCommandResult(currentDirectory.canonicalPath)
                }
                "ls" -> {
                    if (args.size > 2) throw IOException("用法：ls [路径]")
                    val target = requireAllowed(if (args.size == 1) currentDirectory else resolve(args[1]))
                    if (!target.exists()) throw IOException("路径不存在：${target.path}")
                    if (target.isFile) ShellCommandResult(target.name)
                    else {
                        val entries = target.listFiles()
                            ?: throw IOException("无法读取目录：${target.path}")
                        val lines = entries.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                            .map { it.name + if (it.isDirectory) "/" else "" }
                        ShellCommandResult(if (lines.isEmpty()) "（空目录）" else lines.joinToString("\n"))
                    }
                }
                "mkdir" -> {
                    if (args.size != 2) throw IOException("用法：mkdir <路径>")
                    val target = requireAllowed(resolve(args[1]))
                    if (target.exists()) throw IOException("目标已存在：${target.path}")
                    if (!target.mkdirs()) throw IOException("创建目录失败：${target.path}")
                    ShellCommandResult("已创建：${target.path}")
                }
                "touch" -> {
                    if (args.size != 2) throw IOException("用法：touch <文件>")
                    val target = requireAllowed(resolve(args[1]))
                    if (target.exists()) {
                        if (!target.isFile) throw IOException("目标不是文件：${target.path}")
                        ShellCommandResult("文件已存在：${target.name}")
                    } else {
                        target.parentFile?.let {
                            if (!it.exists() || !it.isDirectory) throw IOException("父目录不存在：${it.path}")
                        }
                        if (!target.createNewFile()) throw IOException("创建文件失败：${target.path}")
                        ShellCommandResult("已创建：${target.path}")
                    }
                }
                "cat" -> {
                    if (args.size != 2) throw IOException("用法：cat <文件>")
                    val target = requireAllowed(resolve(args[1]))
                    if (!target.isFile || !target.canRead()) throw IOException("无法读取文件：${target.path}")
                    if (target.length() > 32 * 1024) throw IOException("为避免占用过多内存，cat 目前只显示不超过 32 KiB 的文件")
                    ShellCommandResult(target.readText(Charsets.UTF_8))
                }
                "clear" -> ShellCommandResult("", clearScreen = true)
                else -> ShellCommandResult("未知命令：${args[0]}\n输入 help 查看可用命令。")
            }
        } catch (error: Exception) {
            ShellCommandResult("错误：${error.message ?: "操作失败"}")
        }
    }

    private fun resolve(path: String): File {
        val expanded = when {
            path == "~" -> privateRoot.path
            path.startsWith("~/") -> File(privateRoot, path.removePrefix("~/")).path
            else -> path
        }
        return if (File(expanded).isAbsolute) File(expanded) else File(currentDirectory, expanded)
    }

    private fun requireAllowed(candidate: File): File {
        val canonical = candidate.canonicalFile
        val inPrivate = isWithin(canonical, privateRoot)
        val inExternal = isWithin(canonical, externalRoot)
        if (!inPrivate && !inExternal) {
            throw IOException("当前终端只允许访问应用私有目录和已授权的共享存储目录")
        }
        if (inExternal && !hasExternalAccess()) {
            throw IOException(
                if (Build.VERSION.SDK_INT == 29) {
                    "Android 10 的分区存储限制了直接路径访问。请使用应用私有目录；SAF 导入仍可作为备用方式。"
                } else {
                    "尚未获得外部存储访问权限。请先授予“所有文件访问”权限。"
                }
            )
        }
        return canonical
    }

    private fun isWithin(candidate: File, root: File): Boolean {
        val path = candidate.path
        val rootPath = root.path
        return path == rootPath || path.startsWith(rootPath + File.separator)
    }

    private fun tokenize(input: String): List<String> {
        val result = ArrayList<String>()
        val token = StringBuilder()
        var quote: Char? = null
        var escaping = false
        var tokenStarted = false
        for (char in input.trim()) {
            when {
                escaping -> {
                    token.append(char)
                    escaping = false
                    tokenStarted = true
                }
                char == '\\' && quote != '\'' -> escaping = true
                quote != null && char == quote -> quote = null
                quote == null && (char == '"' || char == '\'') -> {
                    quote = char
                    tokenStarted = true
                }
                quote == null && char.isWhitespace() -> {
                    if (tokenStarted) {
                        result += token.toString()
                        token.setLength(0)
                        tokenStarted = false
                    }
                }
                else -> {
                    token.append(char)
                    tokenStarted = true
                }
            }
        }
        if (escaping) token.append('\\')
        if (quote != null) throw IOException("引号没有闭合")
        if (tokenStarted) result += token.toString()
        return result
    }
}
