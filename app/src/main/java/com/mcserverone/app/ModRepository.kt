package com.mcserverone.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

internal enum class ModSource(val label: String) { MODRINTH("Modrinth"), CURSEFORGE("CurseForge") }

internal enum class DepKind { REQUIRED, OPTIONAL, INCOMPATIBLE, OTHER }

internal data class ModProject(
    val source: ModSource,
    val id: String,
    val title: String,
    val summary: String,
    val downloads: Long,
    val iconUrl: String?
)

internal data class ModDependency(val projectId: String?, val versionId: String?, val kind: DepKind)

internal data class ModFileVersion(
    val source: ModSource,
    val projectId: String,
    val versionId: String,
    val versionNumber: String,
    /** "release", "beta" or "alpha". */
    val channel: String,
    val fileName: String,
    val downloadUrl: String?,
    val sha1: String?,
    val sha512: String?,
    val dependencies: List<ModDependency>,
    val published: String
)

internal data class ModCategory(val id: String, val label: String)

internal data class ModUpdate(val record: InstalledModRecord, val latest: ModFileVersion)

private val MODRINTH_CATEGORY_LABELS = mapOf(
    "adventure" to tr(R.string.mod_repository_001), "cursed" to tr(R.string.mod_repository_002), "decoration" to tr(R.string.mod_repository_003), "economy" to tr(R.string.mod_repository_004), "equipment" to tr(R.string.mod_repository_005),
    "food" to tr(R.string.mod_repository_006), "game-mechanics" to tr(R.string.mod_repository_007), "library" to tr(R.string.mod_repository_008), "magic" to tr(R.string.mod_repository_009), "management" to tr(R.string.mod_repository_010),
    "minigame" to tr(R.string.mod_repository_011), "mobs" to tr(R.string.mod_repository_012), "optimization" to tr(R.string.mod_repository_013), "social" to tr(R.string.mod_repository_014), "storage" to tr(R.string.mod_repository_015),
    "technology" to tr(R.string.mod_repository_016), "transportation" to tr(R.string.mod_repository_017), "utility" to tr(R.string.mod_repository_018), "worldgen" to tr(R.string.mod_repository_019)
)

internal data class ModPlanEntry(val project: ModProject?, val version: ModFileVersion)

internal data class ModPlan(
    val main: ModFileVersion,
    val required: List<ModPlanEntry>,
    val optional: List<ModPlanEntry>,
    val warnings: List<String>
)

internal data class InstalledModRecord(
    val source: String,
    val projectId: String,
    val versionId: String,
    val title: String,
    val fileName: String
)

/**
 * Loader tags a mod must declare for this server core, or null when the core cannot load mods.
 * CatServer is Forge-based; Quilt also loads Fabric mods.
 */
internal fun modLoadersFor(core: String?, loaderVersion: String? = null): List<String>? = when (core) {
    // Arclight variants are named "<loader>-<version>"; unknown variant accepts every loader it can host.
    "Arclight" -> listOf("forge", "neoforge", "fabric").let { all ->
        all.firstOrNull { loaderVersion?.startsWith("$it-") == true }?.let { listOf(it) } ?: all
    }
    "Forge", "CatServer" -> listOf("forge")
    "NeoForge" -> listOf("neoforge")
    "Fabric" -> listOf("fabric")
    "Quilt" -> listOf("fabric", "quilt")
    else -> null
}

internal fun coreSupportsMods(core: String?): Boolean = modLoadersFor(core) != null

private fun modKey(source: ModSource, projectId: String) = "${source.name}:$projectId"

private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun jsonList(values: List<String>): String = JSONArray(values).toString()

internal class ModRepository(private val curseForgeKey: String) {
    val curseForgeAvailable: Boolean get() = curseForgeKey.isNotBlank()

    /** "auto" (mirror first, official as fallback), "mirror" (mirror only) or "official". */
    @Volatile var downloadMode: String = "auto"

    /** Address on the MCIM mirror (mod.mcimirror.top) for an official Modrinth / CurseForge address, or null. */
    private fun mirrorOf(address: String): String? = when {
        address.startsWith("https://api.modrinth.com/") -> "https://mod.mcimirror.top/modrinth/" + address.removePrefix("https://api.modrinth.com/")
        address.startsWith("https://api.curseforge.com/") -> "https://mod.mcimirror.top/curseforge/" + address.removePrefix("https://api.curseforge.com/")
        else -> listOf("https://cdn.modrinth.com/", "https://edge.forgecdn.net/", "https://media.forgecdn.net/", "https://mediafilez.forgecdn.net/")
            .firstOrNull { address.startsWith(it) }?.let { "https://mod.mcimirror.top/" + address.removePrefix(it) }
    }

    private fun candidates(address: String): List<String> {
        val mirror = mirrorOf(address) ?: return listOf(address)
        return when (downloadMode) {
            "official" -> listOf(address)
            "mirror" -> listOf(mirror)
            else -> listOf(mirror, address)
        }
    }

    private val pool = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()

    private fun <T> async(block: () -> T): java.util.concurrent.Future<T> = pool.submit(java.util.concurrent.Callable { block() })

    private fun <T> java.util.concurrent.Future<T>.await(): T =
        try { get() } catch (e: java.util.concurrent.ExecutionException) { throw (e.cause as? Exception) ?: e }

    /**
     * Mirror and official address are asked at the same time and the first good answer wins, so a slow or
     * unreachable mirror (or a VPN that only helps one of them) no longer costs a full timeout. Answers are
     * cached briefly because the detail page asks for the same project several times.
     */
    private fun get(address: String, headers: Map<String, String> = emptyMap()): String {
        val key = address + "|" + headers.hashCode()
        val now = System.currentTimeMillis()
        cache[key]?.let { if (now - it.first < 300_000) return it.second }
        val list = candidates(address)
        val text = if (list.size == 1) getOnce(list[0], headers) else {
            val tasks = list.map { c -> java.util.concurrent.Callable { getOnce(c, headers) } }
            try {
                pool.invokeAny(tasks, 25, java.util.concurrent.TimeUnit.SECONDS)
            } catch (e: java.util.concurrent.ExecutionException) {
                throw (e.cause as? Exception) ?: e
            } catch (e: java.util.concurrent.TimeoutException) {
                throw IOException(tr(R.string.mod_repository_020))
            }
        }
        if (cache.size > 200) cache.clear()
        cache[key] = now to text
        return text
    }

    private fun getOnce(address: String, headers: Map<String, String>): String =
        httpGetText(address, headers + ("Accept" to "application/json"), connectMs = 8000, readMs = 15000, errorPrefix = tr(R.string.mod_repository_021))

    private fun cfGet(path: String): JSONObject {
        if (!curseForgeAvailable) throw IOException(tr(R.string.mod_repository_022))
        return JSONObject(get("https://api.curseforge.com/v1$path", mapOf("x-api-key" to curseForgeKey)))
    }

    private fun cfLoaderType(loader: String): Int? = when (loader) {
        "forge" -> 1
        "fabric" -> 4
        "quilt" -> 5
        "neoforge" -> 6
        else -> null
    }

    // ---------- search ----------

    /** Mod types the user can filter by (Modrinth categories / CurseForge sub-categories of "Mods"). */
    fun categories(source: ModSource): List<ModCategory> = try {
        when (source) {
            ModSource.MODRINTH -> {
                val array = JSONArray(get("https://api.modrinth.com/v2/tag/category"))
                (0 until array.length()).map { array.getJSONObject(it) }
                    .filter { it.optString("project_type") == "mod" }
                    .map { ModCategory(it.getString("name"), MODRINTH_CATEGORY_LABELS[it.getString("name")] ?: it.getString("name")) }
            }
            ModSource.CURSEFORGE -> {
                val data = cfGet("/categories?gameId=432&classId=6").optJSONArray("data")
                (0 until (data?.length() ?: 0)).map { data!!.getJSONObject(it) }
                    .filter { !it.optBoolean("isClass") }
                    .map { ModCategory(it.get("id").toString(), it.optString("name")) }
                    .sortedBy { it.label }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun search(source: ModSource, query: String, mcVersion: String, loaders: List<String>, offset: Int, category: String? = null, limit: Int = 20): List<ModProject> =
        when (source) {
            ModSource.MODRINTH -> searchModrinth(query, mcVersion, loaders, offset, limit, category)
            ModSource.CURSEFORGE -> searchCurseForge(query, mcVersion, loaders, offset, limit, category)
        }

    private fun searchModrinth(query: String, mcVersion: String, loaders: List<String>, offset: Int, limit: Int, category: String?): List<ModProject> {
        val facets = JSONArray()
            .put(JSONArray().put("project_type:mod"))
            .put(JSONArray().put("versions:$mcVersion"))
            .put(JSONArray(loaders.map { "categories:$it" }))
            // Server-side support must not be "unsupported", so client-only mods are hidden.
            .put(JSONArray().put("server_side:required").put("server_side:optional"))
        if (category != null) facets.put(JSONArray().put("categories:$category"))
        val index = if (query.isBlank()) "downloads" else "relevance"
        val url = "https://api.modrinth.com/v2/search?query=${enc(query)}&limit=$limit&offset=$offset&index=$index&facets=${enc(facets.toString())}"
        val hits = JSONObject(get(url)).optJSONArray("hits") ?: return emptyList()
        return (0 until hits.length()).map { i ->
            val h = hits.getJSONObject(i)
            ModProject(ModSource.MODRINTH, h.getString("project_id"), h.optString("title"), h.optString("description"), h.optLong("downloads"), h.str("icon_url"))
        }
    }

    private fun searchCurseForge(query: String, mcVersion: String, loaders: List<String>, offset: Int, limit: Int, category: String?): List<ModProject> {
        val result = LinkedHashMap<String, ModProject>()
        for (loader in loaders) {
            val type = cfLoaderType(loader) ?: continue
            val path = "/mods/search?gameId=432&classId=6&gameVersion=${enc(mcVersion)}&modLoaderType=$type" +
                "&searchFilter=${enc(query)}&sortField=2&sortOrder=desc&index=$offset&pageSize=$limit" + (category?.let { "&categoryId=$it" } ?: "")
            val data = cfGet(path).optJSONArray("data") ?: continue
            for (i in 0 until data.length()) {
                val m = data.getJSONObject(i)
                val id = m.get("id").toString()
                result.getOrPut(id) {
                    ModProject(ModSource.CURSEFORGE, id, m.optString("name"), m.optString("summary"), m.optLong("downloadCount"), m.optJSONObject("logo")?.str("thumbnailUrl"))
                }
            }
        }
        return result.values.toList()
    }

    fun projectInfo(source: ModSource, id: String): ModProject? = try {
        when (source) {
            ModSource.MODRINTH -> JSONObject(get("https://api.modrinth.com/v2/project/${enc(id)}")).let {
                ModProject(source, id, it.optString("title"), it.optString("description"), it.optLong("downloads"), it.str("icon_url"))
            }
            ModSource.CURSEFORGE -> cfGet("/mods/${enc(id)}").getJSONObject("data").let {
                ModProject(source, id, it.optString("name"), it.optString("summary"), it.optLong("downloadCount"), it.optJSONObject("logo")?.str("thumbnailUrl"))
            }
        }
    } catch (_: Exception) {
        null
    }

    /** Long description, screenshots and page link of a project; null when it cannot be read. */
    fun details(source: ModSource, id: String): ModDetails? = try {
        when (source) {
            ModSource.MODRINTH -> {
                val o = JSONObject(get("https://api.modrinth.com/v2/project/${enc(id)}"))
                val gallery = o.optJSONArray("gallery")
                val shots = (0 until (gallery?.length() ?: 0)).map { gallery!!.getJSONObject(it) }
                    .sortedWith(compareByDescending<JSONObject> { it.optBoolean("featured") }.thenBy { it.optInt("ordering") })
                    .mapNotNull { it.str("url") }
                val cats = o.optJSONArray("categories")
                val labels = (0 until (cats?.length() ?: 0)).mapNotNull { MODRINTH_CATEGORY_LABELS[cats!!.getString(it)] }
                ModDetails(markdownToPlain(o.optString("body")), shots, o.str("slug")?.let { "https://modrinth.com/mod/$it" }, labels)
            }
            ModSource.CURSEFORGE -> {
                val d = cfGet("/mods/${enc(id)}").getJSONObject("data")
                val arr = d.optJSONArray("screenshots")
                val shots = (0 until (arr?.length() ?: 0)).mapNotNull { arr!!.getJSONObject(it).str("url") }
                val html = runCatching { cfGet("/mods/${enc(id)}/description").optString("data") }.getOrDefault("")
                val text = if (html.isBlank()) d.optString("summary") else htmlToPlain(html)
                ModDetails(text, shots, d.optJSONObject("links")?.str("websiteUrl"), emptyList())
            }
        }
    } catch (_: Exception) {
        null
    }

    // ---------- versions (strict: exact Minecraft version AND loader) ----------

    fun versionsFor(source: ModSource, projectId: String, mcVersion: String, loaders: List<String>): List<ModFileVersion> =
        when (source) {
            ModSource.MODRINTH -> modrinthVersions(projectId, mcVersion, loaders)
            ModSource.CURSEFORGE -> curseForgeVersions(projectId, mcVersion, loaders)
        }.sortedByDescending { it.published }

    private fun modrinthVersions(projectId: String, mcVersion: String, loaders: List<String>): List<ModFileVersion> {
        val url = "https://api.modrinth.com/v2/project/${enc(projectId)}/version?game_versions=${enc(jsonList(listOf(mcVersion)))}&loaders=${enc(jsonList(loaders))}"
        val array = JSONArray(get(url))
        return (0 until array.length()).mapNotNull { parseModrinthVersion(array.getJSONObject(it)) }
    }

    private fun parseModrinthVersion(o: JSONObject): ModFileVersion? {
        val files = o.optJSONArray("files") ?: return null
        var chosen: JSONObject? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (chosen == null) chosen = f
            if (f.optBoolean("primary")) { chosen = f; break }
        }
        val file = chosen ?: return null
        val hashes = file.optJSONObject("hashes")
        val deps = o.optJSONArray("dependencies")
        val dependencies = (0 until (deps?.length() ?: 0)).map { i ->
            val d = deps!!.getJSONObject(i)
            val kind = when (d.optString("dependency_type")) {
                "required" -> DepKind.REQUIRED
                "optional" -> DepKind.OPTIONAL
                "incompatible" -> DepKind.INCOMPATIBLE
                else -> DepKind.OTHER
            }
            ModDependency(d.str("project_id"), d.str("version_id"), kind)
        }
        return ModFileVersion(
            ModSource.MODRINTH, o.getString("project_id"), o.getString("id"),
            o.optString("version_number"), o.optString("version_type", "release"),
            file.getString("filename"), file.str("url"),
            hashes?.str("sha1"), hashes?.str("sha512"), dependencies, o.optString("date_published")
        )
    }

    private fun curseForgeVersions(projectId: String, mcVersion: String, loaders: List<String>): List<ModFileVersion> {
        val out = LinkedHashMap<String, ModFileVersion>()
        for (loader in loaders) {
            val type = cfLoaderType(loader) ?: continue
            val data = cfGet("/mods/${enc(projectId)}/files?gameVersion=${enc(mcVersion)}&modLoaderType=$type&pageSize=50").optJSONArray("data") ?: continue
            for (i in 0 until data.length()) {
                val f = data.getJSONObject(i)
                val versions = f.optJSONArray("gameVersions")
                // Strict: the file itself must list this exact Minecraft version.
                val exact = (0 until (versions?.length() ?: 0)).any { versions!!.optString(it) == mcVersion }
                if (!exact) continue
                val id = f.get("id").toString()
                var sha1: String? = null
                f.optJSONArray("hashes")?.let { hs ->
                    for (h in 0 until hs.length()) if (hs.getJSONObject(h).optInt("algo") == 1) sha1 = hs.getJSONObject(h).optString("value")
                }
                val deps = f.optJSONArray("dependencies")
                val dependencies = (0 until (deps?.length() ?: 0)).map { d ->
                    val o = deps!!.getJSONObject(d)
                    val kind = when (o.optInt("relationType")) {
                        3 -> DepKind.REQUIRED
                        2 -> DepKind.OPTIONAL
                        5 -> DepKind.INCOMPATIBLE
                        else -> DepKind.OTHER
                    }
                    ModDependency(o.get("modId").toString(), null, kind)
                }
                out.getOrPut(id) {
                    ModFileVersion(
                        ModSource.CURSEFORGE, projectId, id, f.optString("displayName"),
                        when (f.optInt("releaseType")) { 1 -> "release"; 2 -> "beta"; else -> "alpha" },
                        f.getString("fileName"), f.str("downloadUrl"), sha1, null, dependencies, f.optString("fileDate")
                    )
                }
            }
        }
        return out.values.toList()
    }

    /** The newest stable release; beta, then alpha, only when nothing stable exists. */
    fun recommended(versions: List<ModFileVersion>): ModFileVersion? =
        versions.firstOrNull { it.channel == "release" }
            ?: versions.firstOrNull { it.channel == "beta" }
            ?: versions.firstOrNull()

    private fun resolveDownloadUrl(v: ModFileVersion): String? {
        v.downloadUrl?.let { return it }
        if (v.source != ModSource.CURSEFORGE) return null
        return try { cfGet("/mods/${enc(v.projectId)}/files/${enc(v.versionId)}/download-url").str("data") } catch (_: Exception) { null }
    }

    private fun dependencyProjectId(source: ModSource, dep: ModDependency): String? {
        dep.projectId?.let { return it }
        val versionId = dep.versionId ?: return null
        if (source != ModSource.MODRINTH) return null
        return try { JSONObject(get("https://api.modrinth.com/v2/version/${enc(versionId)}")).str("project_id") } catch (_: Exception) { null }
    }

    // ---------- dependency planning ----------

    /**
     * Required dependencies are resolved automatically (recursively) to their recommended matching version.
     * Optional dependencies of the chosen mod are returned separately as suggestions.
     */
    fun buildPlan(main: ModFileVersion, mcVersion: String, loaders: List<String>, installedKeys: Set<String>, serverDir: File? = null): ModPlan {
        val source = main.source
        val seen = HashSet<String>(installedKeys)
        seen.add(modKey(source, main.projectId))
        fun norm(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        // Mods can be installed by hand or from the other source, so also match by file name / title.
        val installedFiles = serverDir?.let { d -> File(d, "mods").listFiles()?.map { it.name.lowercase().removeSuffix(".disabled") } }.orEmpty()
        val installedNorm = installedFiles.map { norm(it) }
        val recordTitles = serverDir?.let { d -> readInstalledMods(d).map { norm(it.title) } }.orEmpty().filter { it.isNotEmpty() }.toSet()
        fun alreadyHave(title: String?, fileName: String): Boolean {
            if (installedFiles.contains(fileName.lowercase())) return true
            val t = title?.let { norm(it) }.orEmpty()
            if (t.length < 3) return false
            return t in recordTitles || installedNorm.any { it.startsWith(t) }
        }
        val required = mutableListOf<ModPlanEntry>()
        val optional = mutableListOf<ModPlanEntry>()
        val warnings = mutableListOf<String>()
        val queue = ArrayDeque<Pair<ModFileVersion, Int>>()
        queue.add(main to 0)
        while (queue.isNotEmpty()) {
            val (current, depth) = queue.removeFirst()
            // Look the required dependencies up in parallel instead of one after another.
            val prefetch = current.dependencies.filter { it.kind == DepKind.REQUIRED }
                .mapNotNull { d -> dependencyProjectId(source, d) }.distinct().filter { modKey(source, it) !in seen }
                .associateWith { id -> async { projectInfo(source, id) } to async { recommended(versionsFor(source, id, mcVersion, loaders)) } }
            for (dep in current.dependencies) {
                val depId = dependencyProjectId(source, dep) ?: continue
                val key = modKey(source, depId)
                when (dep.kind) {
                    DepKind.INCOMPATIBLE -> if (key in installedKeys) {
                        warnings.add(tr(R.string.mod_repository_023, projectInfo(source, depId)?.title ?: depId, current.fileName))
                    }
                    DepKind.REQUIRED -> if (seen.add(key)) {
                        val pre = prefetch[depId]
                        val info = if (pre != null) pre.first.await() else projectInfo(source, depId)
                        val rec = if (pre != null) pre.second.await() else recommended(versionsFor(source, depId, mcVersion, loaders))
                        if (rec != null && alreadyHave(info?.title, rec.fileName)) {
                            // present already: do not offer it again, but still check its own dependencies
                            if (depth < 3) queue.add(rec to depth + 1)
                        } else if (rec == null) warnings.add(tr(R.string.mod_repository_024, info?.title ?: depId, mcVersion))
                        else {
                            required.add(ModPlanEntry(info, rec))
                            if (depth < 3) queue.add(rec to depth + 1)
                        }
                    }
                    else -> Unit
                }
            }
        }
        // Most Fabric mods need Fabric API but many do not declare it, so add it when it is not installed yet.
        if (loaders.any { it.equals("fabric", ignoreCase = true) } && !main.fileName.lowercase().startsWith("fabric-api")) {
            val apiId = if (source == ModSource.MODRINTH) "P7dR8mSH" else "306612"
            val hasFile = installedNorm.any { it.startsWith("fabricapi") } || recordTitles.any { it.startsWith("fabricapi") }
            if (main.projectId != apiId && !hasFile && seen.add(modKey(source, apiId))) {
                val rec = try { recommended(versionsFor(source, apiId, mcVersion, loaders)) } catch (_: Exception) { null }
                if (rec != null) required.add(ModPlanEntry(projectInfo(source, apiId), rec))
                else warnings.add(tr(R.string.mod_repository_025, mcVersion))
            }
        }
        val optionalPre = main.dependencies.filter { it.kind == DepKind.OPTIONAL }
            .mapNotNull { d -> dependencyProjectId(source, d) }.distinct().filter { modKey(source, it) !in seen }
            .associateWith { id -> async { recommended(versionsFor(source, id, mcVersion, loaders)) } to async { projectInfo(source, id) } }
        for (dep in main.dependencies) {
            if (dep.kind != DepKind.OPTIONAL) continue
            val depId = dependencyProjectId(source, dep) ?: continue
            if (!seen.add(modKey(source, depId))) continue
            val pre = optionalPre[depId]
            val rec = (if (pre != null) pre.first.await() else recommended(versionsFor(source, depId, mcVersion, loaders))) ?: continue
            val info = if (pre != null) pre.second.await() else projectInfo(source, depId)
            if (alreadyHave(info?.title, rec.fileName)) continue
            optional.add(ModPlanEntry(info, rec))
        }
        return ModPlan(main, required, optional, warnings)
    }

    // ---------- updates ----------

    /** Newer recommended file for an installed mod, or null when it is current or cannot be checked. */
    fun checkUpdate(record: InstalledModRecord, mcVersion: String, loaders: List<String>): ModUpdate? {
        val source = ModSource.values().firstOrNull { it.name == record.source } ?: return null
        if (source == ModSource.CURSEFORGE && !curseForgeAvailable) return null
        val list = versionsFor(source, record.projectId, mcVersion, loaders)
        val latest = recommended(list) ?: return null
        if (latest.versionId == record.versionId) return null
        val installedIndex = list.indexOfFirst { it.versionId == record.versionId }
        val latestIndex = list.indexOf(latest)
        return if (installedIndex < 0 || latestIndex < installedIndex) ModUpdate(record, latest) else null
    }

    /** Installs the new file (plus any new required dependencies), then removes the old file. */
    fun applyUpdate(update: ModUpdate, serverDir: File, mcVersion: String, loaders: List<String>, onProgress: (String, Float) -> Unit) {
        val plan = buildPlan(update.latest, mcVersion, loaders, installedModKeys(serverDir), serverDir)
        val queue = listOf(ModPlanEntry(null, update.latest)) + plan.required
        val modsDir = File(serverDir, "mods")
        queue.forEachIndexed { index, entry ->
            onProgress(tr(R.string.mod_repository_026, index + 1, queue.size, entry.version.fileName), 0f)
            download(entry.version, modsDir) { onProgress(tr(R.string.mod_repository_026, index + 1, queue.size, entry.version.fileName), it) }
            val title = if (index == 0) update.record.title else (entry.project?.title ?: entry.version.fileName)
            recordInstalledMod(serverDir, InstalledModRecord(entry.version.source.name, entry.version.projectId, entry.version.versionId, title, entry.version.fileName))
        }
        if (update.record.fileName != update.latest.fileName) {
            File(modsDir, File(update.record.fileName).name).delete()
            File(modsDir, File(update.record.fileName).name + DISABLED_SUFFIX).delete()
        }
    }

    // ---------- download ----------

    fun download(version: ModFileVersion, modsDir: File, onProgress: (Float) -> Unit) {
        val url = resolveDownloadUrl(version)
            ?: throw IOException(tr(R.string.mod_repository_027, version.fileName, version.source.label))
        var last: Exception? = null
        for (candidate in candidates(url)) {
            try { downloadOnce(version, candidate, modsDir, onProgress); return } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { last = e }
        }
        throw last ?: IOException(tr(R.string.mod_repository_028))
    }

    private fun downloadOnce(version: ModFileVersion, url: String, modsDir: File, onProgress: (Float) -> Unit) {
        if (!modsDir.isDirectory && !modsDir.mkdirs()) throw IOException(tr(R.string.mod_repository_029))
        val safeName = File(version.fileName).name
        if (safeName.isBlank() || !safeName.endsWith(".jar", ignoreCase = true)) throw IOException(tr(R.string.mod_repository_030, version.fileName))
        val target = File(modsDir, safeName)
        val part = File(modsDir, "$safeName.part")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MinaseShiu/McServerOne (https://github.com/MinaseShiu/McServerOne)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException(tr(R.string.mod_repository_031, code))
            val total = connection.contentLengthLong
            val digest = when {
                version.sha512 != null -> MessageDigest.getInstance("SHA-512")
                version.sha1 != null -> MessageDigest.getInstance("SHA-1")
                else -> null
            }
            var done = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest?.update(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (digest != null) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                val expected = (version.sha512 ?: version.sha1).orEmpty()
                if (!actual.equals(expected, ignoreCase = true)) {
                    part.delete()
                    throw IOException(tr(R.string.mod_repository_032, version.fileName))
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw IOException(tr(R.string.mod_repository_033, version.fileName))
            onProgress(1f)
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }
}

// ---------- installed mods record (kept next to the server files) ----------

private const val MOD_RECORD_NAME = "mc-server-one-mods.json"

internal fun readInstalledMods(serverDir: File): List<InstalledModRecord> {
    val file = File(serverDir, MOD_RECORD_NAME)
    if (!file.isFile) return emptyList()
    return try {
        val array = JSONArray(file.readText(Charsets.UTF_8))
        (0 until array.length()).map {
            val o = array.getJSONObject(it)
            InstalledModRecord(o.optString("source"), o.optString("projectId"), o.optString("versionId"), o.optString("title"), o.optString("fileName"))
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun writeInstalledMods(serverDir: File, records: List<InstalledModRecord>) {
    val array = JSONArray()
    records.forEach {
        array.put(JSONObject().put("source", it.source).put("projectId", it.projectId).put("versionId", it.versionId).put("title", it.title).put("fileName", it.fileName))
    }
    File(serverDir, MOD_RECORD_NAME).writeText(array.toString(2), Charsets.UTF_8)
}

internal fun recordInstalledMod(serverDir: File, record: InstalledModRecord) {
    val kept = readInstalledMods(serverDir).filterNot { it.source == record.source && it.projectId == record.projectId }
    writeInstalledMods(serverDir, kept + record)
}

internal const val DISABLED_SUFFIX = ".disabled"

/** Disabled mods keep their file but with ".disabled" appended, so loaders skip them. */
internal fun setModEnabled(serverDir: File, fileName: String, enabled: Boolean): Boolean {
    val dir = File(serverDir, "mods")
    val on = File(dir, File(fileName).name)
    val off = File(dir, on.name + DISABLED_SUFFIX)
    return if (enabled) (!off.exists() || off.renameTo(on)) else (!on.exists() || on.renameTo(off))
}

internal fun removeInstalledMod(serverDir: File, fileName: String) {
    File(File(serverDir, "mods"), File(fileName).name).delete()
    File(File(serverDir, "mods"), File(fileName).name + DISABLED_SUFFIX).delete()
    writeInstalledMods(serverDir, readInstalledMods(serverDir).filterNot { it.fileName == fileName })
}

internal fun installedModKeys(serverDir: File): Set<String> =
    readInstalledMods(serverDir).mapNotNull { r ->
        ModSource.values().firstOrNull { it.name == r.source }?.let { modKey(it, r.projectId) }
    }.toSet()

internal data class ModDetails(val description: String, val screenshots: List<String>, val pageUrl: String?, val categories: List<String>)

private const val DESCRIPTION_LIMIT = 2000

/** Modrinth descriptions are Markdown (often with images and HTML); keep only readable text. */
internal fun markdownToPlain(src: String): String {
    var s = src.replace("\r", "")
    s = Regex("(?s)```.*?```").replace(s, "")
    s = Regex("(?s)<!--.*?-->").replace(s, "")
    s = Regex("!\\[[^\\]]*\\]\\([^)]*\\)").replace(s, "")
    s = Regex("\\[([^\\]]*)\\]\\([^)]*\\)").replace(s) { it.groupValues[1] }
    s = Regex("<[^>]+>").replace(s, "")
    s = Regex("(?m)^\\s{0,3}#{1,6}\\s*").replace(s, "")
    s = Regex("(?m)^\\s*[-*+]\\s+").replace(s, "• ")
    s = s.replace("**", "").replace("__", "").replace("`", "").replace("&nbsp;", " ").replace("&amp;", "&")
    return tidyDescription(s)
}

internal fun htmlToPlain(html: String): String =
    tidyDescription(androidx.core.text.HtmlCompat.fromHtml(html, androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY).toString().replace("\uFFFC", ""))

private fun tidyDescription(text: String): String {
    val t = Regex("[ \\t]+\\n").replace(text, "\n").let { Regex("\\n{3,}").replace(it, "\n\n") }.trim()
    return if (t.length > DESCRIPTION_LIMIT) t.take(DESCRIPTION_LIMIT).trimEnd() + "…" else t
}

/** Installed mods of one server, loaded once so lists can mark entries without touching the disk per row. */
internal class InstalledIndex(private val records: List<InstalledModRecord>, files: List<String>) {
    private fun norm(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
    private val fileNorms = files.map { norm(it) }

    fun find(project: ModProject): InstalledModRecord? {
        records.firstOrNull { it.source == project.source.name && it.projectId == project.id }?.let { return it }
        val t = norm(project.title)
        if (t.length < 3) return null
        records.firstOrNull { norm(it.title) == t }?.let { return it }
        val hit = fileNorms.indexOfFirst { it.startsWith(t) }
        return if (hit >= 0) InstalledModRecord("", "", "", project.title, "") else null
    }
}

internal fun loadInstalledIndex(serverDir: File): InstalledIndex =
    InstalledIndex(
        readInstalledMods(serverDir),
        File(serverDir, "mods").listFiles()?.filter { it.isFile }?.map { it.name.removeSuffix(DISABLED_SUFFIX) }.orEmpty()
    )
