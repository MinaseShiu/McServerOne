package com.mcserverone.app

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayOutputStream
import java.io.IOException

internal data class ShellCommandResult(val output: String, val clearScreen: Boolean = false)

/** Instance-scoped SAF shell. All paths are resolved below the pinned instance root. */
internal class ShellSession(
    private val context: Context,
    private val instanceId: String,
    private val treeUri: Uri?,
    private val rootSegments: List<String>
) {
    private var currentSegments: List<String> = emptyList()
    val currentDirectoryDisplay: String
        get() = "/instance/$instanceId" + if (currentSegments.isEmpty()) "/" else "/" + currentSegments.joinToString("/")

    fun execute(input: String): ShellCommandResult {
        val args = try { tokenize(input) } catch (error: Exception) {
            return ShellCommandResult("错误：${error.message ?: "命令解析失败"}")
        }
        if (args.isEmpty()) return ShellCommandResult("")
        return try {
            when (args[0]) {
                "help" -> ShellCommandResult(
                    "当前实例专属终端：\npwd                 显示当前目录\ncd [路径]          切换目录（cd / 返回实例根目录）\nls [路径]           列出文件\nmkdir <路径>        创建目录\ntouch <文件>        创建空文件\ncat <文件>          查看不超过 32 KiB 的文本文件\nclear               清空终端\nhelp                显示帮助\n\n所有路径都限制在当前实例绑定的服务器目录内；不支持任意系统命令。"
                )
                "pwd" -> {
                    requireArgs(args, 1, "用法：pwd")
                    ShellCommandResult(currentDirectoryDisplay)
                }
                "cd" -> {
                    if (args.size > 2) throw IOException("用法：cd [路径]")
                    val segments = if (args.size == 1) emptyList() else resolveSegments(args[1])
                    val target = resolveDocument(segments)
                    if (!target.isDirectory) throw IOException("目标不是目录")
                    if (!target.canRead()) throw IOException("没有读取该目录的权限")
                    currentSegments = segments
                    ShellCommandResult(currentDirectoryDisplay)
                }
                "ls" -> {
                    if (args.size > 2) throw IOException("用法：ls [路径]")
                    val segments = if (args.size == 1) currentSegments else resolveSegments(args[1])
                    val target = resolveDocument(segments)
                    if (target.isFile) ShellCommandResult(target.name ?: "（未命名文件）")
                    else {
                        val entries = target.listFiles().sortedWith(
                            compareBy<DocumentFile>({ !it.isDirectory }, { (it.name ?: "").lowercase() })
                        )
                        val lines = entries.map { (it.name ?: "（未命名项目）") + if (it.isDirectory) "/" else "" }
                        ShellCommandResult(if (lines.isEmpty()) "（空目录）" else lines.joinToString("\n"))
                    }
                }
                "mkdir" -> {
                    requireArgs(args, 2, "用法：mkdir <路径>")
                    val segments = resolveSegments(args[1])
                    if (segments.isEmpty()) throw IOException("不能覆盖实例根目录")
                    val name = segments.last()
                    val parent = resolveDocument(segments.dropLast(1))
                    if (!parent.isDirectory) throw IOException("父路径不是目录")
                    if (parent.findFile(name) != null) throw IOException("目标已存在：$name")
                    if (parent.createDirectory(name) == null) throw IOException("创建目录失败：$name")
                    ShellCommandResult("已创建目录：$name")
                }
                "touch" -> {
                    requireArgs(args, 2, "用法：touch <文件>")
                    val segments = resolveSegments(args[1])
                    if (segments.isEmpty()) throw IOException("请指定文件名")
                    val name = segments.last()
                    val parent = resolveDocument(segments.dropLast(1))
                    if (!parent.isDirectory) throw IOException("父路径不是目录")
                    val existing = parent.findFile(name)
                    if (existing != null) {
                        if (!existing.isFile) throw IOException("目标不是文件：$name")
                        ShellCommandResult("文件已存在：$name")
                    } else {
                        if (parent.createFile("text/plain", name) == null) throw IOException("创建文件失败：$name")
                        ShellCommandResult("已创建文件：$name")
                    }
                }
                "cat" -> {
                    requireArgs(args, 2, "用法：cat <文件>")
                    val target = resolveDocument(resolveSegments(args[1]))
                    if (!target.isFile || !target.canRead()) throw IOException("无法读取文件")
                    val stream = context.contentResolver.openInputStream(target.uri) ?: throw IOException("无法打开文件")
                    val bytes = stream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > 32 * 1024) throw IOException("为避免占用过多内存，cat 目前只显示不超过 32 KiB 的文件")
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    ShellCommandResult(bytes.toString(Charsets.UTF_8.name()))
                }
                "clear" -> {
                    requireArgs(args, 1, "用法：clear")
                    ShellCommandResult("", clearScreen = true)
                }
                else -> ShellCommandResult("未知命令：${args[0]}\n输入 help 查看可用命令。")
            }
        } catch (error: Exception) {
            ShellCommandResult("错误：${error.message ?: "操作失败"}")
        }
    }

    private fun resolveDocument(segments: List<String>): DocumentFile {
        val uri = treeUri ?: throw IOException("尚未绑定服务器目录")
        var current = DocumentFile.fromTreeUri(context, uri) ?: throw IOException("无法打开已绑定的文件夹，请重新绑定")
        if (!current.isDirectory || !current.canRead()) throw IOException("已绑定的文件夹不可读取，请重新授权")
        for (segment in rootSegments + segments) {
            current = current.findFile(segment) ?: throw IOException("服务器目录中找不到：$segment")
        }
        return current
    }

    private fun resolveSegments(path: String): List<String> {
        if (path.isBlank()) return currentSegments
        val normalized = when (path) {
            "~", "/" -> ""
            else -> path.removePrefix("~/").removePrefix("/")
        }
        val startsAtRoot = path.startsWith("/") || path == "~" || path.startsWith("~/")
        val result = (if (startsAtRoot) emptyList() else currentSegments).toMutableList()
        if (normalized.isEmpty()) return result
        for (part in normalized.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> {
                    if (result.isEmpty()) throw IOException("不能离开当前实例的服务器根目录")
                    result.removeAt(result.lastIndex)
                }
                else -> {
                    if (part.any { it.code < 32 }) throw IOException("路径包含不支持的字符")
                    result += part
                }
            }
        }
        return result
    }

    private fun requireArgs(args: List<String>, count: Int, usage: String) {
        if (args.size != count) throw IOException(usage)
    }

    private fun tokenize(input: String): List<String> {
        val result = ArrayList<String>()
        val token = StringBuilder()
        var quote: Char? = null
        var escaping = false
        var tokenStarted = false
        for (char in input.trim()) {
            when {
                escaping -> { token.append(char); escaping = false; tokenStarted = true }
                char == '\\' && quote != '\'' -> escaping = true
                quote != null && char == quote -> quote = null
                quote == null && (char == '"' || char == '\'') -> { quote = char; tokenStarted = true }
                quote == null && char.isWhitespace() -> {
                    if (tokenStarted) { result += token.toString(); token.setLength(0); tokenStarted = false }
                }
                else -> { token.append(char); tokenStarted = true }
            }
        }
        if (escaping) token.append('\\')
        if (quote != null) throw IOException("引号没有闭合")
        if (tokenStarted) result += token.toString()
        return result
    }
}
