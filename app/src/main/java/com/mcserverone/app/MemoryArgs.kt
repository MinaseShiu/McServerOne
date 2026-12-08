package com.mcserverone.app

/** Parses values such as "512M" or "2G" into megabytes. Returns null for invalid or overflowing input. */
internal fun parseMemoryMb(value: String): Int? {
    val match = Regex("^(\\d+)([mMgG])$").matchEntire(value.trim()) ?: return null
    val amount = match.groupValues[1].toIntOrNull() ?: return null
    val multiplier = if (match.groupValues[2].equals("G", true)) 1024 else 1
    return (amount.toLong() * multiplier).takeIf { it <= Int.MAX_VALUE }?.toInt()
}
