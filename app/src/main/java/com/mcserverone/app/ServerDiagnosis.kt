package com.mcserverone.app

/**
 * Turns the tail of a crashed server's console into a short plain-language reason, so people who cannot read a
 * Java stack trace still learn what to do. Checked from the most specific cause to the most general one.
 */
internal fun diagnoseServerFailure(lines: List<String>, exitCode: Int): String {
    val text = lines.takeLast(400).joinToString("\n")
    fun has(vararg parts: String) = parts.any { text.contains(it, ignoreCase = true) }
    Regex("class file version (\\d+)\\.\\d+").find(text)?.let { m ->
        val java = (m.groupValues[1].toIntOrNull() ?: 0) - 44
        if (has("UnsupportedClassVersionError")) return tr(R.string.diag_java_version, java)
    }
    return when {
        has("Missing required librar") -> tr(R.string.diag_missing_libs)
        has("Address already in use", "FAILED TO BIND TO PORT", "Failed to bind to port") -> tr(R.string.diag_port)
        has("OutOfMemoryError", "Java heap space", "GC overhead limit") -> tr(R.string.diag_memory)
        has("Bad escape") -> tr(R.string.diag_forge_path)
        has("Unable to access jarfile", "Could not find or load main class", "ClassNotFoundException: net.minecraftforge") -> tr(R.string.diag_core_missing)
        has("agree to the EULA", "eula.txt") -> tr(R.string.diag_eula)
        has("Missing or unsupported mandatory dependencies", "requires any version of", "Incompatible mod set", "Mod resolution failed", "ModResolutionException") -> tr(R.string.diag_mods)
        has("Module ", " not found, required by") -> tr(R.string.diag_module)
        has("Failed to load level", "level.dat", "Failed to read level data", "Exception reading") && has("Exception") -> tr(R.string.diag_world)
        has("Mixin apply failed", "Mixin transformation", "InjectionError") -> tr(R.string.diag_mixin)
        exitCode == 137 || has("Killed") -> tr(R.string.diag_killed)
        else -> tr(R.string.diag_unknown, exitCode)
    }
}
