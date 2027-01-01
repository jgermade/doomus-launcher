package com.doomus.launcher.model

data class PackageUserKey(
    val packageName: String,
    val userSerial: Long,
)

data class AppFilterIndex(
    val byComponent: Map<String, String> = emptyMap(),
    val byPackage: Map<String, String> = emptyMap(),
) {
    fun resolveDrawableName(key: ComponentKey): String? {
        val exact = "${key.packageName}/${key.className}"
        byComponent[exact]?.let { return it }
        if (key.className.startsWith(key.packageName)) {
            val shortName = key.className.removePrefix(key.packageName)
            byComponent["${key.packageName}/$shortName"]?.let { return it }
        }
        return byPackage[key.packageName]
    }
}

/**
 * Pure Kotlin parser for standard Android icon pack `appfilter.xml` files.
 */
object AppFilterParser {

    private val ITEM_TAG_REGEX = Regex("""<item\b([^>]*?)/?>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val COMPONENT_ATTR_REGEX = Regex("""component\s*=\s*"ComponentInfo\{([^/}]+)/([^}]+)\}"""")
    private val DRAWABLE_ATTR_REGEX = Regex("""drawable\s*=\s*"([^"]+)"""")

    fun parse(xmlContent: String): AppFilterIndex {
        if (xmlContent.isBlank()) return AppFilterIndex()
        val byComponent = linkedMapOf<String, String>()
        val byPackage = linkedMapOf<String, String>()

        for (match in ITEM_TAG_REGEX.findAll(xmlContent)) {
            val attrs = match.groupValues[1]
            val compMatch = COMPONENT_ATTR_REGEX.find(attrs) ?: continue
            val drawableMatch = DRAWABLE_ATTR_REGEX.find(attrs) ?: continue
            val pkg = compMatch.groupValues[1].trim()
            val rawCls = compMatch.groupValues[2].trim()
            val drawable = drawableMatch.groupValues[1].trim()
            if (pkg.isEmpty() || rawCls.isEmpty() || drawable.isEmpty()) continue

            val fullCls = if (rawCls.startsWith('.')) pkg + rawCls else rawCls
            byComponent.putIfAbsent("$pkg/$fullCls", drawable)
            if (rawCls != fullCls) {
                byComponent.putIfAbsent("$pkg/$rawCls", drawable)
            }
            byPackage.putIfAbsent(pkg, drawable)
        }
        return AppFilterIndex(byComponent = byComponent, byPackage = byPackage)
    }
}
