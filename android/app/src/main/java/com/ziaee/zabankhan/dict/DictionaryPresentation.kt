package com.ziaee.zabankhan.dict

internal enum class MeaningTarget(val storedValue: String) {
    PERSIAN("fa"), ENGLISH("en"), NATIVE("native");

    fun resolve(lang: LanguageSpec): String = when (this) {
        NATIVE -> if (lang.monolingualPackId != null) lang.code else PERSIAN.storedValue
        else -> storedValue
    }

    companion object {
        fun fromPreference(value: String?): MeaningTarget =
            entries.firstOrNull { it.storedValue == value }
                ?: if (Languages.learnable.any { it.code == value }) NATIVE else PERSIAN
    }
}

internal fun parseSenseTagNames(rows: Array<String>): Map<String, String> = buildMap {
    for (row in rows) {
        val key = row.substringBefore('|').trim()
        val name = row.substringAfter('|', "").trim()
        if (key.isNotEmpty() && name.isNotEmpty()) put(key.lowercase(), name)
    }
}

internal fun translateSenseTags(tags: List<String>, names: Map<String, String>, separator: String): String =
    tags.joinToString(separator) { names[it.lowercase()] ?: it }

// Give each required stage a fixed share. A later pack's shard count is unknown until it starts.
internal fun packProgress(stage: Int, stages: Int, done: Int, total: Int): Float =
    (stage + if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f) / stages
