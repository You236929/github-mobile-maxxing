package dev.maxxing.github.network

import dev.maxxing.github.model.IssueForm
import dev.maxxing.github.model.IssueFormCheckbox
import dev.maxxing.github.model.IssueFormField
import dev.maxxing.github.model.IssueTemplate

/**
 * Parser for the two formats GitHub accepts under `.github/ISSUE_TEMPLATE/`:
 *
 * - `*.md`: YAML front matter (`name`, `about`, `title`, `labels`) followed by the body.
 * - `*.yml` / `*.yaml` (except `config.yml`): an issue form with a `body:` list of field maps.
 *
 * The YAML subset used by templates is small (maps, lists, scalars, quoted strings), so this
 * implements a focused reader instead of pulling a full YAML library into the common source set.
 * Unknown field types are reported as unsupported rather than silently dropped.
 */
object IssueTemplateParser {

    private const val CONFIG_FILE = "config"

    fun parse(fileName: String, text: String): IssueTemplate? {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".md") -> parseMarkdownTemplate(fileName, text)
            (lower.endsWith(".yml") || lower.endsWith(".yaml")) &&
                !lower.removeSuffix(".yml").removeSuffix(".yaml").endsWith(CONFIG_FILE) ->
                parseFormTemplate(fileName, text)
            else -> null
        }
    }

    private fun parseMarkdownTemplate(fileName: String, text: String): IssueTemplate? {
        val normalized = text.replace("\r\n", "\n")
        if (!normalized.startsWith("---")) return null
        val end = normalized.indexOf("\n---", startIndex = 3)
        if (end < 0) return null
        val frontMatter = normalized.substring(3, end).removePrefix("\n")
        val bodyStart = normalized.indexOf('\n', end + 4)
        val body = if (bodyStart < 0) "" else normalized.substring(bodyStart + 1).trimStart('\n')
        return try {
            val root = parseYaml(frontMatter)
            val map = root as? YMap ?: return null
            IssueTemplate(
                fileName = fileName,
                name = map.string("name")?.takeIf { it.isNotBlank() } ?: fileName,
                about = map.string("about"),
                title = map.string("title").orEmpty(),
                body = body,
                labels = map.labels("labels")
            )
        } catch (_: IssueTemplateParseException) {
            IssueTemplate(fileName = fileName, name = fileName, supported = false)
        }
    }

    private fun parseFormTemplate(fileName: String, text: String): IssueTemplate {
        val root = try {
            parseYaml(text)
        } catch (_: IssueTemplateParseException) {
            return IssueTemplate(fileName = fileName, name = formName(text) ?: fileName, supported = false)
        }
        val map = root as? YMap
            ?: return IssueTemplate(fileName = fileName, name = formName(text) ?: fileName, supported = false)
        val name = map.string("name")?.takeIf { it.isNotBlank() } ?: fileName
        val bodyItems = (map["body"] as? YList)?.items.orEmpty()
        val fields = bodyItems.mapNotNull { item -> fieldOf(item as? YMap) }
        val declaredFields = bodyItems.map { item ->
            (item as? YMap)?.string("type")?.lowercase()
        }
        val unsupported = declaredFields.any { type ->
            type != null && type !in setOf("markdown", "input", "textarea", "dropdown", "checkboxes")
        }
        return IssueTemplate(
            fileName = fileName,
            name = name,
            about = map.string("description"),
            title = map.string("title").orEmpty(),
            labels = map.labels("labels"),
            form = IssueForm(description = map.string("description"), fields = fields),
            supported = !unsupported
        )
    }

    /** Best-effort name for a form whose YAML is malformed, so the picker can still list it. */
    private fun formName(text: String): String? = text.lineSequence()
        .firstOrNull { it.trimStart().startsWith("name:") }
        ?.substringAfter("name:")
        ?.trim()
        ?.unquote()

    private fun fieldOf(element: YMap?): IssueFormField? {
        if (element == null) return null
        val type = element.string("type")?.lowercase() ?: return null
        val attributes = element["attributes"] as? YMap ?: YMap(emptyMap())
        val validations = element["validations"] as? YMap
        val required = validations?.boolean("required") == true
        val id = element.string("id") ?: "$type-${element.hashCode()}"
        val label = attributes.string("label").orEmpty().takeIf { it.isNotBlank() } ?: id
        val description = attributes.string("description")
        val placeholder = attributes.string("placeholder")
        return when (type) {
            "markdown" -> IssueFormField.Markdown(attributes.string("value").orEmpty())
            "input" -> IssueFormField.Input(
                id = id,
                label = label,
                description = description,
                placeholder = placeholder,
                initialValue = attributes.string("value").orEmpty(),
                required = required
            )
            "textarea" -> IssueFormField.Textarea(
                id = id,
                label = label,
                description = description,
                placeholder = placeholder,
                initialValue = attributes.string("value").orEmpty(),
                required = required,
                render = attributes.string("render")
            )
            "dropdown" -> {
                val options = (attributes["options"] as? YList)?.items
                    ?.mapNotNull { (it as? YScalar)?.value }
                    .orEmpty()
                val defaultIndex = (attributes["default"] as? YScalar)?.value?.toIntOrNull()
                IssueFormField.Dropdown(
                    id = id,
                    label = label,
                    description = description,
                    options = options,
                    defaultOption = defaultIndex?.let { options.getOrNull(it) },
                    multiple = attributes.boolean("multiple") == true,
                    required = required
                )
            }
            "checkboxes" -> {
                val options = (attributes["options"] as? YList)?.items.orEmpty().mapNotNull { item ->
                    val optionMap = item as? YMap ?: return@mapNotNull null
                    val optionLabel = optionMap.string("label") ?: return@mapNotNull null
                    IssueFormCheckbox(label = optionLabel, required = optionMap.boolean("required") == true)
                }
                IssueFormField.Checkboxes(
                    id = id,
                    label = label,
                    description = description,
                    options = options
                )
            }
            else -> null
        }
    }

    // ---------------------------------------------------------------------------------------
    // YAML subset reader
    // ---------------------------------------------------------------------------------------

    private sealed interface YValue

    private data class YScalar(val value: String) : YValue

    private data class YMap(val entries: Map<String, YValue>) : YValue {
        operator fun get(key: String): YValue? = entries[key]

        fun string(key: String): String? = when (val value = entries[key]) {
            is YScalar -> value.value
            else -> null
        }

        fun boolean(key: String): Boolean? = when (val value = string(key)?.lowercase()) {
            "true", "yes", "on" -> true
            "false", "no", "off" -> false
            else -> null
        }

        fun labels(key: String): List<String> {
            val value = entries[key] ?: return emptyList()
            val raw = when (value) {
                is YList -> value.items.mapNotNull { (it as? YScalar)?.value }
                is YScalar -> splitInlineList(value.value)
                else -> emptyList()
            }
            return raw.map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    private data class YList(val items: List<YValue>) : YValue

    private class IssueTemplateParseException(message: String) : Exception(message)

    private data class Line(val indent: Int, val content: String)

    private fun parseYaml(text: String): YValue {
        val lines = text.replace("\r\n", "\n").split('\n')
            .map { it.replace("\t", "  ") }
            .mapNotNull { raw ->
                if (raw.isBlank()) return@mapNotNull null
                val trimmed = raw.trimStart()
                if (trimmed.startsWith("#")) return@mapNotNull null
                Line(indent = raw.length - trimmed.length, content = trimmed.trimEnd())
            }
        if (lines.isEmpty()) return YMap(emptyMap())
        val (value, next) = parseBlock(lines, 0, lines.first().indent)
        if (next != lines.size) throw IssueTemplateParseException("Unexpected trailing YAML at line $next")
        return value
    }

    private fun parseBlock(lines: List<Line>, start: Int, indent: Int): Pair<YValue, Int> {
        if (start >= lines.size) return YMap(emptyMap()) to start
        val first = lines[start]
        if (first.indent != indent) throw IssueTemplateParseException("Bad indentation at line $start")
        return if (first.content.startsWith("- ") || first.content == "-") {
            parseList(lines, start, indent)
        } else {
            parseMap(lines, start, indent)
        }
    }

    /** `|`, `|-`, `|+`, `>`, `>-`, `>+`: the block scalar markers used by issue forms. */
    private fun isBlockScalarIndicator(value: String): Boolean =
        value == "|" || value == "|-" || value == "|+" ||
            value == ">" || value == ">-" || value == ">+"

    /**
     * Collects the indented body of a block scalar (`value: |`, `description: |`, …).
     * Relative indentation is preserved; folded (`>`) scalars join their lines with a space.
     */
    private fun collectBlockScalar(
        lines: List<Line>,
        start: Int,
        parentIndent: Int,
        folded: Boolean
    ): Pair<String, Int> {
        var index = start
        var base: Int? = null
        val collected = mutableListOf<Pair<Int, String>>()
        while (index < lines.size && lines[index].indent > parentIndent) {
            val line = lines[index]
            if (base == null) base = line.indent
            collected += line.indent to line.content
            index++
        }
        val minimum = base ?: (parentIndent + 1)
        val text = collected.joinToString(if (folded) " " else "\n") { (indent, content) ->
            " ".repeat((indent - minimum).coerceAtLeast(0)) + content
        }
        return (if (text.isEmpty()) text else text + "\n") to index
    }

    private fun parseList(lines: List<Line>, start: Int, indent: Int): Pair<YValue, Int> {
        val items = mutableListOf<YValue>()
        var index = start
        while (index < lines.size) {
            val line = lines[index]
            if (line.indent < indent || (line.indent == indent && !line.content.startsWith("-"))) break
            if (line.indent > indent) throw IssueTemplateParseException("Bad list indentation at line $index")
            val rest = line.content.removePrefix("-").trimStart()
            if (rest.isEmpty()) {
                val (child, next) = parseBlock(lines, index + 1, lines.getOrNull(index + 1)?.indent ?: indent)
                items += child
                index = next
                continue
            }
            val colon = keySeparator(rest)
            if (colon >= 0 && !rest.startsWith("\"") && !rest.startsWith("'")) {
                // Sequence item that is a map: `- key: value` plus following `key: value` lines.
                val firstEntry = entryOf(rest, colon)
                val entries = linkedMapOf<String, YValue>()
                val inlineValue = firstEntry.second
                val rawValue = rest.substring(colon + 1).trim()
                val keyIndent = indent + line.content.indexOf(rest)
                if (isBlockScalarIndicator(rawValue)) {
                    val (blockValue, next) = collectBlockScalar(
                        lines, index + 1, keyIndent, rawValue.startsWith(">")
                    )
                    entries[firstEntry.first] = YScalar(blockValue)
                    index = next
                    if (index < lines.size && lines[index].indent > indent) {
                        val (child, nextIndex) = parseBlock(lines, index, lines[index].indent)
                        val childMap = child as? YMap
                            ?: throw IssueTemplateParseException("Expected map after ${firstEntry.first}")
                        entries.putAll(childMap.entries)
                        index = nextIndex
                    }
                    items += YMap(entries)
                    continue
                }
                if (inlineValue == null) {
                    // `- key:` with the value on more indented lines (nested map or list).
                    val nestedIndent = lines.getOrNull(index + 1)?.indent
                    if (nestedIndent != null && nestedIndent > indent) {
                        val (child, next) = parseBlock(lines, index + 1, nestedIndent)
                        entries[firstEntry.first] = child
                        index = next
                    } else {
                        throw IssueTemplateParseException("Missing value for ${firstEntry.first}")
                    }
                } else {
                    entries[firstEntry.first] = inlineValue
                    index++
                    if (index < lines.size && lines[index].indent > indent) {
                        val (child, next) = parseBlock(lines, index, lines[index].indent)
                        val childMap = child as? YMap
                            ?: throw IssueTemplateParseException("Expected map after ${firstEntry.first}")
                        entries.putAll(childMap.entries)
                        index = next
                    }
                }
                items += YMap(entries)
            } else {
                items += YScalar(rest.unquote())
                index++
                if (index < lines.size && lines[index].indent > indent) {
                    throw IssueTemplateParseException("Scalar cannot have children at line $index")
                }
            }
        }
        return YList(items) to index
    }

    private fun parseMap(lines: List<Line>, start: Int, indent: Int): Pair<YValue, Int> {
        val entries = linkedMapOf<String, YValue>()
        var index = start
        while (index < lines.size) {
            val line = lines[index]
            if (line.indent < indent) break
            if (line.indent > indent) throw IssueTemplateParseException("Bad map indentation at line $index")
            if (line.content.startsWith("-")) break
            val colon = keySeparator(line.content)
            if (colon < 0) throw IssueTemplateParseException("Missing ':' at line $index")
            val key = line.content.substring(0, colon).trim().unquote()
            val rest = line.content.substring(colon + 1).trim()
            if (rest.isEmpty()) {
                val nextLine = lines.getOrNull(index + 1)
                if (nextLine != null && nextLine.indent > indent) {
                    val (child, next) = parseBlock(lines, index + 1, nextLine.indent)
                    entries[key] = child
                    index = next
                } else {
                    entries[key] = YScalar("")
                    index++
                }
            } else if (isBlockScalarIndicator(rest)) {
                val (blockValue, next) = collectBlockScalar(lines, index + 1, indent, rest.startsWith(">"))
                entries[key] = YScalar(blockValue)
                index = next
            } else {
                entries[key] = scalarOf(rest)
                index++
            }
        }
        return YMap(entries) to index
    }

    private fun entryOf(content: String, colon: Int): Pair<String, YValue?> {
        val key = content.substring(0, colon).trim().unquote()
        val rest = content.substring(colon + 1).trim()
        return key to if (rest.isEmpty()) null else scalarOf(rest)
    }

    private fun scalarOf(rest: String): YValue {
        if (rest.startsWith("[")) {
            val close = rest.lastIndexOf(']')
            if (close < 0) throw IssueTemplateParseException("Unclosed inline list: $rest")
            return YList(splitInlineList(rest.substring(1, close)).map { YScalar(it) })
        }
        return YScalar(rest.unquote())
    }

    /** Index of the `:` that separates a key from its value, ignoring quoted text. */
    private fun keySeparator(text: String): Int {
        var quote: Char? = null
        text.forEachIndexed { index, char ->
            when {
                quote != null && char == quote -> quote = null
                quote == null && (char == '"' || char == '\'') -> quote = char
                quote == null && char == ':' -> return index
            }
        }
        return -1
    }

    private fun splitInlineList(value: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        value.forEach { char ->
            when {
                quote != null && char == quote -> {
                    quote = null
                    current.append(char)
                }
                quote == null && (char == '"' || char == '\'') -> {
                    quote = char
                    current.append(char)
                }
                quote == null && char == ',' -> {
                    out += current.toString()
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        if (current.isNotBlank()) out += current.toString()
        return out.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun String.unquote(): String {
        val trimmed = trim()
        if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
            return trimmed.substring(1, trimmed.length - 1)
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
        }
        if (trimmed.length >= 2 && trimmed.first() == '\'' && trimmed.last() == '\'') {
            return trimmed.substring(1, trimmed.length - 1).replace("''", "'")
        }
        return trimmed
    }
}
